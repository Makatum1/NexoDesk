package com.example.ui.notes

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.withTimeoutOrNull
import com.example.model.notes.NoteBackgroundOption
import com.example.model.notes.NoteColorOption
import com.example.ui.theme.NexoOrange

/**
 * Fondo visual combinado (color + textura/motivo) reutilizado en tarjetas y en el editor de Notas Nexo.
 */
@Composable
fun NoteBackgroundSurfaceCanvas(
    colorOption: NoteColorOption,
    backgroundOption: NoteBackgroundOption,
    isDarkTheme: Boolean,
    modifier: Modifier = Modifier
) {
    val baseColor = Color(if (isDarkTheme) colorOption.darkColorArgb else colorOption.lightColorArgb)
    val patternTint = if (isDarkTheme) {
        Color.White.copy(alpha = 0.08f)
    } else {
        Color.Black.copy(alpha = 0.065f)
    }

    Box(modifier = modifier.background(baseColor)) {
        if (backgroundOption != NoteBackgroundOption.NONE) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                when (backgroundOption) {
                    NoteBackgroundOption.NONE -> Unit
                    NoteBackgroundOption.DOTS -> {
                        val step = 20.dp.toPx()
                        val r = 1.3.dp.toPx()
                        var y = step * 0.6f
                        while (y < size.height) {
                            var x = step * 0.6f
                            while (x < size.width) {
                                drawCircle(color = patternTint, radius = r, center = Offset(x, y))
                                x += step
                            }
                            y += step
                        }
                    }
                    NoteBackgroundOption.GRID -> {
                        val step = 22.dp.toPx()
                        val stroke = 0.8.dp.toPx()
                        var x = step
                        while (x < size.width) {
                            drawLine(patternTint, Offset(x, 0f), Offset(x, size.height), strokeWidth = stroke)
                            x += step
                        }
                        var y = step
                        while (y < size.height) {
                            drawLine(patternTint, Offset(0f, y), Offset(size.width, y), strokeWidth = stroke)
                            y += step
                        }
                    }
                    NoteBackgroundOption.LINED -> {
                        val step = 26.dp.toPx()
                        val stroke = 0.9.dp.toPx()
                        var y = step
                        while (y < size.height) {
                            drawLine(patternTint, Offset(0f, y), Offset(size.width, y), strokeWidth = stroke)
                            y += step
                        }
                    }
                    NoteBackgroundOption.WAVES -> {
                        val stepY = 34.dp.toPx()
                        val amp = 6.dp.toPx()
                        val waveLen = 44.dp.toPx()
                        var baseY = stepY
                        while (baseY < size.height) {
                            val path = Path().apply {
                                moveTo(0f, baseY)
                                var x = 0f
                                var up = true
                                while (x < size.width + waveLen) {
                                    val mid = x + waveLen / 2f
                                    val end = x + waveLen
                                    quadraticTo(mid, baseY + if (up) -amp else amp, end, baseY)
                                    x = end
                                    up = !up
                                }
                            }
                            drawPath(path, color = patternTint, style = Stroke(width = 1.2.dp.toPx()))
                            baseY += stepY
                        }
                    }
                    NoteBackgroundOption.SOFT_GRADIENT -> {
                        val accent = if (isDarkTheme) {
                            NexoOrange.copy(alpha = 0.14f)
                        } else {
                            NexoOrange.copy(alpha = 0.11f)
                        }
                        drawRect(
                            brush = Brush.linearGradient(
                                colors = listOf(Color.Transparent, accent),
                                start = Offset.Zero,
                                end = Offset(size.width, size.height)
                            )
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NoteAppearancePickerDialog(
    initialColor: NoteColorOption,
    initialBackground: NoteBackgroundOption,
    isDarkTheme: Boolean,
    textColorSection: (@Composable () -> Unit)? = null,
    onDismiss: () -> Unit,
    onApply: (NoteColorOption, NoteBackgroundOption) -> Unit
) {
    var selectedColor by remember { mutableStateOf(initialColor) }
    var selectedBg by remember { mutableStateOf(initialBackground) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Color y fondo") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                textColorSection?.invoke()
                Text("Color de tarjeta", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    NoteColorOption.entries.forEach { option ->
                        val active = option == selectedColor
                        val chipColor = Color(if (isDarkTheme) option.darkColorArgb else option.lightColorArgb)
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(chipColor)
                                .border(
                                    width = if (active) 2.5.dp else 1.dp,
                                    color = if (active) NexoOrange else MaterialTheme.colorScheme.outline,
                                    shape = CircleShape
                                )
                                .clickable { selectedColor = option },
                            contentAlignment = Alignment.Center
                        ) {
                            if (active) {
                                Icon(Icons.Filled.Check, contentDescription = option.spanishLabel, tint = NexoOrange, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
                Text("Fondo / textura", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    NoteBackgroundOption.entries.forEach { bg ->
                        val active = bg == selectedBg
                        FilterChip(
                            selected = active,
                            onClick = { selectedBg = bg },
                            label = { Text(bg.spanishLabel) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = NexoOrange.copy(alpha = 0.16f),
                                selectedLabelColor = NexoOrange
                            )
                        )
                    }
                }
                // Mini vista previa en directo
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp))
                ) {
                    NoteBackgroundSurfaceCanvas(
                        colorOption = selectedColor,
                        backgroundOption = selectedBg,
                        isDarkTheme = isDarkTheme,
                        modifier = Modifier.fillMaxSize()
                    )
                    Text(
                        text = "${selectedColor.spanishLabel} • ${selectedBg.spanishLabel}",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .padding(horizontal = 12.dp)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onApply(selectedColor, selectedBg) },
                colors = ButtonDefaults.buttonColors(containerColor = NexoOrange)
            ) { Text("Aplicar") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

/**
 * Unifica tap corto, scroll normal de lista/cuadrícula, long-press (selección/menú)
 * y arrastrar después de long-press en un único detector sin conflictos de consumo.
 */
fun Modifier.keepCardGesture(
    key1: Any?,
    key2: Any? = Unit,
    enableDragAndLongPress: Boolean = true,
    onTap: () -> Unit,
    onDragStart: (Offset) -> Unit = {},
    onDragMove: (localPosition: Offset, delta: Offset, movedBeyondSlop: Boolean) -> Unit = { _, _, _ -> },
    onDragEnd: (movedBeyondSlop: Boolean) -> Unit = {},
    onDragCancel: () -> Unit = {}
): Modifier = this
    .semantics {
        onClick {
            onTap()
            true
        }
    }
    .pointerInput(key1, key2, enableDragAndLongPress) {
        val touchSlop = viewConfiguration.touchSlop
        val longPressTimeout = viewConfiguration.longPressTimeoutMillis
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            var accum = Offset.Zero
            val preOutcome = withTimeoutOrNull(longPressTimeout) {
                while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.id == down.id }
                        ?: return@withTimeoutOrNull "CANCEL"
                    if (!change.pressed) {
                        return@withTimeoutOrNull if (accum.getDistance() <= touchSlop) "TAP" else "SCROLL"
                    }
                    accum += change.positionChange()
                    if (accum.getDistance() > touchSlop) {
                        return@withTimeoutOrNull "SCROLL"
                    }
                }
            }

            if (preOutcome == "TAP") {
                onTap()
                return@awaitEachGesture
            }
            if (preOutcome == "SCROLL" || preOutcome == "CANCEL" || !enableDragAndLongPress) {
                return@awaitEachGesture
            }

            var dragActive = true
            var movedBeyondSlop = false
            var endedCleanly = false
            try {
                onDragStart(down.position)
                accum = Offset.Zero
                while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.id == down.id }
                    if (change == null) {
                        endedCleanly = true
                        onDragCancel()
                        break
                    }
                    if (!change.pressed) {
                        endedCleanly = true
                        onDragEnd(movedBeyondSlop)
                        break
                    }
                    val delta = change.positionChange()
                    if (delta != Offset.Zero) {
                        accum += delta
                        if (!movedBeyondSlop && accum.getDistance() > touchSlop) {
                            movedBeyondSlop = true
                        }
                        change.consume()
                        onDragMove(change.position, delta, movedBeyondSlop)
                    }
                }
            } finally {
                if (dragActive && !endedCleanly) {
                    onDragCancel()
                }
            }
        }
    }

