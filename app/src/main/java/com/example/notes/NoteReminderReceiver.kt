package com.example.notes

import android.Manifest
import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.NexoDeskDatabase
import com.example.data.notes.NoteEntity
import com.example.model.notes.NoteReminderRepeat
import com.google.android.gms.location.GeofencingEvent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class NoteReminderReceiver : BroadcastReceiver() {

    companion object {
        const val EXTRA_OPEN_NOTE_ID = "extra_open_note_id"
    }

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED -> {
                val pending = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val dao = NexoDeskDatabase.getInstance(context).notesDao()
                        dao.getAllNotesSnapshot().forEach { entity ->
                            val model = entity.toModel()
                            if (!model.isTrashed && model.reminder?.enabled == true) {
                                NoteReminderScheduler.scheduleNoteReminder(context, model)
                            }
                        }
                    } finally {
                        pending.finish()
                    }
                }
            }

            NoteReminderScheduler.ACTION_NOTE_ALARM -> {
                val noteId = intent.getStringExtra(NoteReminderScheduler.EXTRA_NOTE_ID) ?: return
                val pending = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val dao = NexoDeskDatabase.getInstance(context).notesDao()
                        val model = dao.getNoteById(noteId)?.toModel() ?: return@launch
                        if (!model.isTrashed) {
                            showNoteNotification(
                                context = context,
                                noteId = model.id,
                                title = model.effectiveTitle(),
                                content = model.previewSnippet(maxLines = 2).ifBlank { "Recordatorio de Nota Nexo" }
                            )
                            val rem = model.reminder
                            if (rem != null && rem.enabled) {
                                val base = rem.triggerAtMillis ?: System.currentTimeMillis()
                                val nextAt = NoteReminderScheduler.computeNextRepeatTime(base, rem.repeat)
                                val updatedModel = if (nextAt != null) {
                                    model.copy(reminder = rem.copy(triggerAtMillis = nextAt))
                                } else if (rem.latitude != null) {
                                    model.copy(reminder = rem.copy(triggerAtMillis = null))
                                } else {
                                    model.copy(reminder = rem.copy(enabled = false))
                                }
                                dao.upsertNote(NoteEntity.fromModel(updatedModel))
                                if (nextAt != null) {
                                    NoteReminderScheduler.scheduleNoteReminder(context, updatedModel)
                                }
                            }
                        }
                    } finally {
                        pending.finish()
                    }
                }
            }

            NoteReminderScheduler.ACTION_NOTE_GEOFENCE -> {
                val event = GeofencingEvent.fromIntent(intent) ?: return
                if (event.hasError()) return
                val triggeringIds = event.triggeringGeofences
                    ?.mapNotNull { it.requestId.removePrefix("nexo_note_geo_").takeIf { id -> id.isNotBlank() } }
                    .orEmpty()
                if (triggeringIds.isEmpty()) return

                val pending = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val dao = NexoDeskDatabase.getInstance(context).notesDao()
                        triggeringIds.forEach { noteId ->
                            val model = dao.getNoteById(noteId)?.toModel() ?: return@forEach
                            if (!model.isTrashed) {
                                val loc = model.reminder?.locationLabel.orEmpty()
                                val text = if (loc.isNotBlank()) "Has llegado a: $loc" else model.previewSnippet(maxLines = 2)
                                showNoteNotification(
                                    context = context,
                                    noteId = model.id,
                                    title = model.effectiveTitle(),
                                    content = text.ifBlank { "Recordatorio por lugar" }
                                )
                            }
                        }
                    } finally {
                        pending.finish()
                    }
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    internal fun showNoteNotification(
        context: Context,
        noteId: String,
        title: String,
        content: String
    ) {
        NoteReminderScheduler.ensureNotificationChannel(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_OPEN_NOTE_ID, noteId)
        }
        val contentPi = PendingIntent.getActivity(
            context,
            noteId.hashCode(),
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notif = NotificationCompat.Builder(context, NoteReminderScheduler.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_nexo_note)
            .setContentTitle(title)
            .setContentText(content)
            .setStyle(NotificationCompat.BigTextStyle().bigText(content))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(contentPi)
            .build()

        NotificationManagerCompat.from(context).notify(noteId.hashCode(), notif)
    }
}
