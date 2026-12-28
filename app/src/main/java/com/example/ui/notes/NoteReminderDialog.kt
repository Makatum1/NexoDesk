package com.example.ui.notes

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.EsFormat
import com.example.model.notes.NoteReminder
import com.example.model.notes.NoteReminderRepeat
import com.example.notes.NoteReminderScheduler
import com.example.notes.ResolvedAddressPoint
import com.example.ui.theme.NexoOrange
import kotlinx.coroutines.launch
import java.util.Calendar

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NoteReminderDialog(
    initialReminder: NoteReminder?,
    onDismiss: () -> Unit,
    onRequestPermissionsAndSave: (NoteReminder) -> Unit,
    onRequestLocationPermission: (() -> Unit)? = null,
    onRemoveReminder: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val defaultTrigger = remember(initialReminder) {
        initialReminder?.triggerAtMillis ?: (System.currentTimeMillis() + 3_600_000L)
    }
    var useTimeReminder by remember {
        mutableStateOf(initialReminder == null || initialReminder.triggerAtMillis != null)
    }
    var triggerMillis by remember { mutableStateOf(defaultTrigger) }
    var repeat by remember { mutableStateOf(initialReminder?.repeat ?: NoteReminderRepeat.NONE) }

    var locationQuery by remember { mutableStateOf(initialReminder?.locationLabel.orEmpty()) }
    var locationLabel by remember { mutableStateOf(initialReminder?.locationLabel.orEmpty()) }
    var latitude by remember { mutableStateOf(initialReminder?.latitude) }
    var longitude by remember { mutableStateOf(initialReminder?.longitude) }
    var searchingGeo by remember { mutableStateOf(false) }
    var geoError by remember { mutableStateOf<String?>(null) }
    var geoCandidates by remember { mutableStateOf<List<ResolvedAddressPoint>>(emptyList()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Recordatorio de nota") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = useTimeReminder,
                        onClick = { useTimeReminder = true },
                        leadingIcon = { Icon(Icons.Filled.CalendarMonth, null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Fecha y hora") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = NexoOrange.copy(alpha = 0.16f),
                            selectedLabelColor = NexoOrange
                        )
                    )
                    FilterChip(
                        selected = !useTimeReminder,
                        onClick = { useTimeReminder = false },
                        leadingIcon = { Icon(Icons.Filled.LocationOn, null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Por lugar") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = NexoOrange.copy(alpha = 0.16f),
                            selectedLabelColor = NexoOrange
                        )
                    )
                }

                if (useTimeReminder) {
                    Surface(
                        onClick = {
                            val cal = Calendar.getInstance().apply { timeInMillis = triggerMillis }
                            DatePickerDialog(
                                context,
                                { _, y, m, d ->
                                    val updated = Calendar.getInstance().apply {
                                        timeInMillis = triggerMillis
                                        set(Calendar.YEAR, y)
                                        set(Calendar.MONTH, m)
                                        set(Calendar.DAY_OF_MONTH, d)
                                    }
                                    triggerMillis = updated.timeInMillis
                                },
                                cal.get(Calendar.YEAR),
                                cal.get(Calendar.MONTH),
                                cal.get(Calendar.DAY_OF_MONTH)
                            ).show()
                        },
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(12.dp)
                        ) {
                            Icon(Icons.Filled.CalendarMonth, null, tint = NexoOrange)
                            Spacer(Modifier.width(10.dp))
                            Text("Fecha: ${EsFormat.formatShortDate(triggerMillis)}")
                        }
                    }

                    Surface(
                        onClick = {
                            val cal = Calendar.getInstance().apply { timeInMillis = triggerMillis }
                            TimePickerDialog(
                                context,
                                { _, hour, min ->
                                    val updated = Calendar.getInstance().apply {
                                        timeInMillis = triggerMillis
                                        set(Calendar.HOUR_OF_DAY, hour)
                                        set(Calendar.MINUTE, min)
                                        set(Calendar.SECOND, 0)
                                    }
                                    triggerMillis = updated.timeInMillis
                                },
                                cal.get(Calendar.HOUR_OF_DAY),
                                cal.get(Calendar.MINUTE),
                                true
                            ).show()
                        },
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(12.dp)
                        ) {
                            Icon(Icons.Filled.AccessTime, null, tint = NexoOrange)
                            Spacer(Modifier.width(10.dp))
                            Text("Hora: ${EsFormat.formatTime24h(triggerMillis)}")
                        }
                    }

                    Text("Repetir", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NoteReminderRepeat.entries.forEach { rep ->
                            FilterChip(
                                selected = repeat == rep,
                                onClick = { repeat = rep },
                                label = { Text(rep.spanishLabel) }
                            )
                        }
                    }
                } else {
                    Text(
                        text = "Recibe una notificación al llegar al lugar (usa internet para buscar la dirección).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = locationQuery,
                        onValueChange = { locationQuery = it },
                        label = { Text("Buscar dirección o lugar") },
                        singleLine = true,
                        trailingIcon = {
                            IconButton(
                                onClick = {
                                    searchingGeo = true
                                    geoError = null
                                    scope.launch {
                                        NoteReminderScheduler.searchAddressCoordinates(context, locationQuery)
                                            .onSuccess { pts ->
                                                geoCandidates = pts
                                                if (pts.isEmpty()) geoError = "No se encontraron resultados"
                                            }
                                            .onFailure { ex ->
                                                geoError = ex.localizedMessage ?: "Error buscando dirección"
                                            }
                                        searchingGeo = false
                                    }
                                }
                            ) {
                                Icon(Icons.Filled.Search, contentDescription = "Buscar dirección")
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedButton(
                        onClick = {
                            onRequestLocationPermission?.invoke()
                            searchingGeo = true
                            geoError = null
                            scope.launch {
                                NoteReminderScheduler.fetchCurrentCoordinates(context)
                                    .onSuccess { pt ->
                                        locationLabel = pt.displayLabel
                                        locationQuery = pt.displayLabel
                                        latitude = pt.latitude
                                        longitude = pt.longitude
                                        geoCandidates = emptyList()
                                    }
                                    .onFailure { ex ->
                                        geoError = ex.localizedMessage ?: "Activa ubicación o permiso de GPS"
                                    }
                                searchingGeo = false
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.MyLocation, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Usar mi ubicación actual")
                    }

                    if (searchingGeo) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp))
                    }
                    geoError?.let { err ->
                        Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                    geoCandidates.forEach { candidate ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    locationLabel = candidate.displayLabel
                                    locationQuery = candidate.displayLabel
                                    latitude = candidate.latitude
                                    longitude = candidate.longitude
                                    geoCandidates = emptyList()
                                }
                        ) {
                            Text(
                                text = candidate.displayLabel,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                    if (latitude != null && longitude != null) {
                        Surface(
                            color = NexoOrange.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Lugar elegido: ${locationLabel.ifBlank { locationQuery }}",
                                style = MaterialTheme.typography.bodySmall,
                                color = NexoOrange,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val reminder = if (useTimeReminder) {
                        NoteReminder(
                            enabled = true,
                            triggerAtMillis = triggerMillis,
                            repeat = repeat,
                            locationLabel = locationLabel,
                            latitude = latitude,
                            longitude = longitude
                        )
                    } else {
                        NoteReminder(
                            enabled = true,
                            triggerAtMillis = null,
                            repeat = NoteReminderRepeat.NONE,
                            locationLabel = locationLabel.ifBlank { locationQuery },
                            latitude = latitude,
                            longitude = longitude
                        )
                    }
                    onRequestPermissionsAndSave(reminder)
                },
                enabled = useTimeReminder || (latitude != null && longitude != null),
                colors = ButtonDefaults.buttonColors(containerColor = NexoOrange)
            ) { Text("Guardar") }
        },
        dismissButton = {
            Row {
                if (initialReminder?.enabled == true) {
                    TextButton(onClick = onRemoveReminder) {
                        Text("Quitar", color = MaterialTheme.colorScheme.error)
                    }
                }
                TextButton(onClick = onDismiss) { Text("Cancelar") }
            }
        }
    )
}
