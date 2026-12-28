package com.example.notes

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Geocoder
import android.os.Build
import androidx.core.content.ContextCompat
import com.example.model.notes.NoteModel
import com.example.model.notes.NoteReminder
import com.example.model.notes.NoteReminderRepeat
import com.google.android.gms.location.Geofence
import com.google.android.gms.location.GeofencingRequest
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.util.Calendar
import java.util.Locale
import kotlin.coroutines.resume

data class ResolvedAddressPoint(
    val displayLabel: String,
    val latitude: Double,
    val longitude: Double
)

/**
 * Planificador local de recordatorios de Notas Nexo:
 * - Hora / fecha y repetición diaria/semanal/mensual con AlarmManager.
 * - Ubicación mediante Geocoder + Play Services Location Geofencing (sin cuenta Google).
 */
object NoteReminderScheduler {

    const val CHANNEL_ID = "nexodesk_notes_reminders"
    const val ACTION_NOTE_ALARM = "com.example.nexodesk.NOTE_REMINDER_ALARM"
    const val ACTION_NOTE_GEOFENCE = "com.example.nexodesk.NOTE_REMINDER_GEOFENCE"
    const val EXTRA_NOTE_ID = "extra_note_id"
    const val EXTRA_NOTE_TITLE = "extra_note_title"
    const val EXTRA_NOTE_BODY = "extra_note_body"

    fun ensureNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val existing = nm.getNotificationChannel(CHANNEL_ID)
            if (existing == null) {
                val ch = NotificationChannel(
                    CHANNEL_ID,
                    "Recordatorios de Notas Nexo",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Avisos programados por fecha, hora o lugar en Notas Nexo"
                }
                nm.createNotificationChannel(ch)
            }
        }
    }

    fun scheduleNoteReminder(context: Context, note: NoteModel) {
        cancelNoteReminder(context, note.id)
        val reminder = note.reminder ?: return
        if (!reminder.enabled || note.isTrashed) return

        ensureNotificationChannel(context)

        val triggerAt = reminder.triggerAtMillis
        if (triggerAt != null && triggerAt > System.currentTimeMillis()) {
            scheduleAlarm(context, note, triggerAt)
        }

        val lat = reminder.latitude
        val lon = reminder.longitude
        if (lat != null && lon != null) {
            registerLocationGeofence(context, note, lat, lon, reminder.radiusMeters)
        }
    }

    fun cancelNoteReminder(context: Context, noteId: String) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
        val intent = Intent(context, NoteReminderReceiver::class.java).apply {
            action = ACTION_NOTE_ALARM
        }
        val pi = PendingIntent.getBroadcast(
            context,
            requestCodeFor(context, "alarm:$noteId"),
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pi != null && alarmManager != null) {
            alarmManager.cancel(pi)
            pi.cancel()
        }
        runCatching {
            LocationServices.getGeofencingClient(context).removeGeofences(listOf(geofenceIdFor(noteId)))
        }
    }

    fun computeNextRepeatTime(baseMillis: Long, repeat: NoteReminderRepeat): Long? {
        if (repeat == NoteReminderRepeat.NONE) return null
        val cal = Calendar.getInstance().apply { timeInMillis = baseMillis }
        val now = System.currentTimeMillis()
        do {
            when (repeat) {
                NoteReminderRepeat.NONE -> return null
                NoteReminderRepeat.DAILY -> cal.add(Calendar.DAY_OF_YEAR, 1)
                NoteReminderRepeat.WEEKLY -> cal.add(Calendar.WEEK_OF_YEAR, 1)
                NoteReminderRepeat.MONTHLY -> cal.add(Calendar.MONTH, 1)
            }
        } while (cal.timeInMillis <= now)
        return cal.timeInMillis
    }

    private fun scheduleAlarm(context: Context, note: NoteModel, triggerAtMillis: Long) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, NoteReminderReceiver::class.java).apply {
            action = ACTION_NOTE_ALARM
            putExtra(EXTRA_NOTE_ID, note.id)
            putExtra(EXTRA_NOTE_TITLE, note.effectiveTitle())
            putExtra(EXTRA_NOTE_BODY, note.previewSnippet(maxLines = 2))
        }
        val pi = PendingIntent.getBroadcast(
            context,
            requestCodeFor(context, "alarm:${note.id}"),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) am.canScheduleExactAlarms() else true
        runCatching {
            if (canExact) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
            }
        }.onFailure {
            runCatching { am.set(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi) }
        }
    }

    @SuppressLint("MissingPermission")
    private fun registerLocationGeofence(
        context: Context,
        note: NoteModel,
        latitude: Double,
        longitude: Double,
        radiusMeters: Float
    ) {
        val fineGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        if (!fineGranted) return

        val geofence = Geofence.Builder()
            .setRequestId(geofenceIdFor(note.id))
            .setCircularRegion(latitude, longitude, radiusMeters.coerceIn(80f, 1000f))
            .setExpirationDuration(Geofence.NEVER_EXPIRE)
            .setTransitionTypes(Geofence.GEOFENCE_TRANSITION_ENTER)
            .build()

        val request = GeofencingRequest.Builder()
            .setInitialTrigger(GeofencingRequest.INITIAL_TRIGGER_ENTER)
            .addGeofence(geofence)
            .build()

        val intent = Intent(context, NoteReminderReceiver::class.java).apply {
            action = ACTION_NOTE_GEOFENCE
            putExtra(EXTRA_NOTE_ID, note.id)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            requestCodeFor(context, "geo:${note.id}"),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        runCatching {
            LocationServices.getGeofencingClient(context).addGeofences(request, pi)
        }
    }

    suspend fun searchAddressCoordinates(
        context: Context,
        query: String
    ): Result<List<ResolvedAddressPoint>> = withContext(Dispatchers.IO) {
        runCatching {
            val clean = query.trim()
            if (clean.isEmpty()) return@runCatching emptyList()
            if (!Geocoder.isPresent()) error("El servicio de direcciones no está disponible en este dispositivo.")
            val geocoder = Geocoder(context, Locale.forLanguageTag("es-ES"))
            val addresses = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                suspendCancellableCoroutine { cont ->
                    geocoder.getFromLocationName(clean, 5) { list ->
                        if (cont.isActive) cont.resume(list)
                    }
                }
            } else {
                @Suppress("DEPRECATION")
                geocoder.getFromLocationName(clean, 5).orEmpty()
            }
            addresses.mapNotNull { addr ->
                val label = (0..addr.maxAddressLineIndex)
                    .mapNotNull { idx -> addr.getAddressLine(idx)?.takeIf { s -> s.isNotBlank() } }
                    .joinToString(", ")
                    .ifBlank { clean }
                ResolvedAddressPoint(
                    displayLabel = label,
                    latitude = addr.latitude,
                    longitude = addr.longitude
                )
            }
        }
    }

    @SuppressLint("MissingPermission")
    suspend fun fetchCurrentCoordinates(context: Context): Result<ResolvedAddressPoint> =
        withContext(Dispatchers.Main) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                return@withContext Result.failure(IllegalStateException("Falta permiso de ubicación."))
            }

            suspendCancellableCoroutine { cont ->
                val client = LocationServices.getFusedLocationProviderClient(context)
                client.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, null)
                    .addOnSuccessListener { loc ->
                        if (!cont.isActive) return@addOnSuccessListener
                        if (loc != null) {
                            cont.resume(
                                Result.success(
                                    ResolvedAddressPoint(
                                        displayLabel = "Mi ubicación actual",
                                        latitude = loc.latitude,
                                        longitude = loc.longitude
                                    )
                                )
                            )
                        } else {
                            cont.resume(Result.failure(IllegalStateException("No se pudo obtener la ubicación actual.")))
                        }
                    }
                    .addOnFailureListener { ex ->
                        if (cont.isActive) cont.resume(Result.failure(ex))
                    }
            }
        }

    private fun geofenceIdFor(noteId: String): String = "nexo_note_geo_$noteId"

    @Synchronized
    fun requestCodeFor(context: Context, key: String): Int {
        val prefs = context.getSharedPreferences("nexodesk_reminder_ids", Context.MODE_PRIVATE)
        val existing = prefs.getInt(key, -1)
        if (existing >= 10_000) return existing
        val next = (prefs.getInt("__next_req_code__", 10_000)).coerceAtLeast(10_000)
        prefs.edit()
            .putInt(key, next)
            .putInt("__next_req_code__", next + 1)
            .apply()
        return next
    }
}
