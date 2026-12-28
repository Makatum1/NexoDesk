package com.example.ui.notes

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Paint as AndroidPaint
import android.graphics.Path as AndroidPath
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Highlight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.NexoOrange
import java.io.File

private enum class DrawingBrushTool(val label: String) {
    PEN("Bolígrafo"),
    MARKER("Rotulador"),
    HIGHLIGHTER("Subrayador"),
    ERASER("Borrador")
}

private data class CanvasStroke(
    val points: List<Offset>,
    val colorArgb: Int,
    val widthPx: Float,
    val alpha: Float,
    val isEraser: Boolean
)

/**
 * Lienzo de dibujo a mano alzada para Notas Nexo.
 * Permite editar un dibujo existente o crear uno nuevo exportado a PNG de alta resolución.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoteDrawingCanvasScreen(
    existingFilePath: String?,
    onBack: () -> Unit,
    onSaveBitmap: (Bitmap) -> Unit
) {
    BackHandler(onBack = onBack)

    val existingBitmap = remember(existingFilePath) {
        existingFilePath?.let { path ->
            val f = File(path)
            if (f.exists()) runCatching { BitmapFactory.decodeFile(f.absolutePath) }.getOrNull() else null
        }
    }

    var selectedTool by remember { mutableStateOf(DrawingBrushTool.PEN) }
    var selectedColor by remember { mutableStateOf(Color(0xFF1C1B1F)) }
    var brushSizePx by remember { mutableFloatStateOf(9f) }
    var canvasSize by remember { mutableStateOf(IntSize(1080, 1440)) }

    val strokes = remember { mutableStateListOf<CanvasStroke>() }
    val redoStack = remember { mutableStateListOf<CanvasStroke>() }
    var activePoints by remember { mutableStateOf<List<Offset>>(emptyList()) }

    val inkColors = remember {
        listOf(
            Color(0xFF1C1B1F),
            Color(0xFFE85A1B),
            Color(0xFF1976D2),
            Color(0xFF2E7D32),
            Color(0xFFD32F2F),
            Color(0xFF7B1FA2),
            Color(0xFF795548)
        )
    }

    val effectiveWidth = when (selectedTool) {
        DrawingBrushTool.PEN -> brushSizePx
        DrawingBrushTool.MARKER -> brushSizePx * 2.2f
        DrawingBrushTool.HIGHLIGHTER -> brushSizePx * 3.4f
        DrawingBrushTool.ERASER -> brushSizePx * 3.2f
    }
    val effectiveAlpha = when (selectedTool) {
        DrawingBrushTool.HIGHLIGHTER -> 0.42f
        else -> 1f
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("drawing_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.cd_back))
                    }
                },
                title = { Text("Dibujo Nexo", fontWeight = FontWeight.Bold) },
                actions = {
                    IconButton(
                        onClick = {
                            if (strokes.isNotEmpty()) {
                                val last = strokes.removeAt(strokes.lastIndex)
                                redoStack.add(last)
                            }
                        },
                        enabled = strokes.isNotEmpty(),
                        modifier = Modifier.testTag("drawing_undo")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Undo, "Deshacer trazo")
                    }
                    IconButton(
                        onClick = {
                            if (redoStack.isNotEmpty()) {
                                val restored = redoStack.removeAt(redoStack.lastIndex)
                                strokes.add(restored)
                            }
                        },
                        enabled = redoStack.isNotEmpty(),
                        modifier = Modifier.testTag("drawing_redo")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Redo, "Rehacer trazo")
                    }
                    IconButton(
                        onClick = {
                            strokes.clear()
                            redoStack.clear()
                        },
                        enabled = strokes.isNotEmpty()
                    ) {
                        Icon(Icons.Filled.DeleteSweep, "Limpiar lienzo")
                    }
                    Button(
                        onClick = {
                            val bmp = renderDrawingBitmap(
                                width = canvasSize.width.coerceAtLeast(800),
                                height = canvasSize.height.coerceAtLeast(1000),
                                existingBg = existingBitmap,
                                strokes = strokes.toList()
                            )
                            onSaveBitmap(bmp)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = NexoOrange),
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .testTag("drawing_save_button")
                    ) {
                        Icon(Icons.Filled.Check, null, modifier = Modifier.size(16.dp))
                        Text(" Guardar", modifier = Modifier.padding(start = 2.dp))
                    }
                }
            )
        },
        bottomBar = {
            Surface(
                tonalElevation = 3.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        DrawingBrushTool.entries.forEach { tool ->
                            FilterChip(
                                selected = selectedTool == tool,
                                onClick = { selectedTool = tool },
                                leadingIcon = {
                                    when (tool) {
                                        DrawingBrushTool.PEN -> Icon(Icons.Filled.Create, null, modifier = Modifier.size(16.dp))
                                        DrawingBrushTool.MARKER -> Icon(Icons.Filled.Brush, null, modifier = Modifier.size(16.dp))
                                        DrawingBrushTool.HIGHLIGHTER -> Icon(Icons.Filled.Highlight, null, modifier = Modifier.size(16.dp))
                                        DrawingBrushTool.ERASER -> Icon(painterResource(id = R.drawable.ic_eraser), null, modifier = Modifier.size(16.dp))
                                    }
                                },
                                label = { Text(tool.label) }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            inkColors.forEach { col ->
                                val active = selectedColor == col && selectedTool != DrawingBrushTool.ERASER
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(col)
                                        .border(
                                            width = if (active) 2.5.dp else 1.dp,
                                            color = if (active) NexoOrange else MaterialTheme.colorScheme.outlineVariant,
                                            shape = CircleShape
                                        )
                                        .clickable {
                                            selectedColor = col
                                            if (selectedTool == DrawingBrushTool.ERASER) {
                                                selectedTool = DrawingBrushTool.PEN
                                            }
                                        }
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("Fino" to 5f, "Medio" to 10f, "Grueso" to 18f).forEach { (lbl, sizePx) ->
                                Surface(
                                    onClick = { brushSizePx = sizePx },
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (brushSizePx == sizePx) NexoOrange.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceContainerHigh,
                                    border = if (brushSizePx == sizePx) BorderStroke(1.dp, NexoOrange) else null
                                ) {
                                    Text(
                                        text = lbl,
                                        style = MaterialTheme.typography.labelSmall,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(12.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Color.White)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                .clipToBounds()
                .onSizeChanged { if (it.width > 0 && it.height > 0) canvasSize = it }
        ) {
            if (existingBitmap != null && !existingBitmap.isRecycled) {
                Image(
                    bitmap = existingBitmap.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.FillBounds,
                    modifier = Modifier.fillMaxSize()
                )
            }

            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(selectedTool, selectedColor, effectiveWidth) {
                        detectDragGestures(
                            onDragStart = { offset ->
                                activePoints = listOf(offset)
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                activePoints = activePoints + change.position
                            },
                            onDragEnd = {
                                if (activePoints.isNotEmpty()) {
                                    val cArgb = if (selectedTool == DrawingBrushTool.ERASER) {
                                        android.graphics.Color.WHITE
                                    } else {
                                        selectedColor.toArgb()
                                    }
                                    strokes.add(
                                        CanvasStroke(
                                            points = activePoints,
                                            colorArgb = cArgb,
                                            widthPx = effectiveWidth,
                                            alpha = effectiveAlpha,
                                            isEraser = selectedTool == DrawingBrushTool.ERASER
                                        )
                                    )
                                    redoStack.clear()
                                    activePoints = emptyList()
                                }
                            },
                            onDragCancel = { activePoints = emptyList() }
                        )
                    }
            ) {
                strokes.forEach { st -> drawStrokeOnCompose(st) }
                if (activePoints.isNotEmpty()) {
                    drawStrokeOnCompose(
                        CanvasStroke(
                            points = activePoints,
                            colorArgb = if (selectedTool == DrawingBrushTool.ERASER) android.graphics.Color.WHITE else selectedColor.toArgb(),
                            widthPx = effectiveWidth,
                            alpha = effectiveAlpha,
                            isEraser = selectedTool == DrawingBrushTool.ERASER
                        )
                    )
                }
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawStrokeOnCompose(stroke: CanvasStroke) {
    val pts = stroke.points
    if (pts.isEmpty()) return
    val color = Color(stroke.colorArgb).copy(alpha = stroke.alpha)
    if (pts.size == 1) {
        drawCircle(color = color, radius = stroke.widthPx / 2f, center = pts.first())
        return
    }
    val path = Path().apply {
        moveTo(pts.first().x, pts.first().y)
        for (i in 1 until pts.size) {
            lineTo(pts[i].x, pts[i].y)
        }
    }
    drawPath(
        path = path,
        color = color,
        style = Stroke(
            width = stroke.widthPx,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )
    )
}

fun renderStrokePointsToBitmap(
    width: Int,
    height: Int,
    existingBg: Bitmap?,
    strokePoints: List<Pair<List<Offset>, Pair<Int, Float>>>
): Bitmap {
    val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(bmp)
    canvas.drawColor(android.graphics.Color.WHITE)
    if (existingBg != null && !existingBg.isRecycled) {
        canvas.drawBitmap(
            existingBg,
            null,
            android.graphics.Rect(0, 0, width, height),
            null
        )
    }
    strokePoints.forEach { (pts, style) ->
        if (pts.isNotEmpty()) {
            val paint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
                color = style.first
                strokeWidth = style.second
                this.style = AndroidPaint.Style.STROKE
                strokeCap = AndroidPaint.Cap.ROUND
                strokeJoin = AndroidPaint.Join.ROUND
            }
            val p = AndroidPath().apply {
                moveTo(pts.first().x, pts.first().y)
                for (i in 1 until pts.size) lineTo(pts[i].x, pts[i].y)
            }
            canvas.drawPath(p, paint)
        }
    }
    return bmp
}

private fun renderDrawingBitmap(
    width: Int,
    height: Int,
    existingBg: Bitmap?,
    strokes: List<CanvasStroke>
): Bitmap {
    val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(bmp)
    canvas.drawColor(android.graphics.Color.WHITE)
    if (existingBg != null && !existingBg.isRecycled) {
        canvas.drawBitmap(existingBg, null, android.graphics.Rect(0, 0, width, height), null)
    }
    strokes.forEach { st ->
        if (st.points.isNotEmpty()) {
            val paint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
                val baseColor = Color(st.colorArgb).copy(alpha = st.alpha).toArgb()
                color = baseColor
                strokeWidth = st.widthPx
                style = AndroidPaint.Style.STROKE
                strokeCap = AndroidPaint.Cap.ROUND
                strokeJoin = AndroidPaint.Join.ROUND
            }
            val path = AndroidPath().apply {
                moveTo(st.points.first().x, st.points.first().y)
                for (i in 1 until st.points.size) {
                    lineTo(st.points[i].x, st.points[i].y)
                }
            }
            canvas.drawPath(path, paint)
        }
    }
    return bmp
}
