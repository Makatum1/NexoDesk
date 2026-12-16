package com.example.ui.editors

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Matrix
import android.graphics.pdf.PdfRenderer
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.engine.PdfInkAnnotation
import com.example.engine.PdfSearchMatch
import com.example.engine.PdfSignaturePlacement
import com.example.engine.PdfTextStampAnnotation
import com.example.ui.theme.PdfRed
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

internal enum class PdfViewOrientation(val spanishLabel: String) {
    VERTICAL("Vertical"),
    HORIZONTAL("Horizontal")
}

internal enum class PdfAnnotationTool {
    NONE,
    PEN,
    HIGHLIGHTER,
    TEXT_STAMP_PLACE,
    SIGNATURE_PLACE
}

internal val PDF_NIGHT_INVERT_COLOR_MATRIX = ColorMatrix(
    floatArrayOf(
        -1f, 0f, 0f, 0f, 255f,
        0f, -1f, 0f, 0f, 255f,
        0f, 0f, -1f, 0f, 255f,
        0f, 0f, 0f, 1f, 0f
    )
)

@Composable
internal fun PdfHeaderPill(
    label: String,
    selected: Boolean,
    color: Color,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(7.dp),
        color = if (selected) color else MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, if (selected) color else MaterialTheme.colorScheme.outlineVariant)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
        )
    }
}

/**
 * Renderiza una página individual del PdfRenderer bajo demanda en Dispatchers.IO protegiendo el
 * acceso concurrente con un Mutex y dibujando anotaciones y subrayados del buscador alineados.
 */
@Composable
internal fun PdfRenderedPageCard(
    renderer: PdfRenderer,
    mutex: Mutex,
    pageIndex: Int,
    totalPages: Int,
    targetWidth: Dp,
    rotationDegrees: Int = 0,
    nightReadingMode: Boolean,
    pageMatches: List<PdfSearchMatch> = emptyList(),
    activeMatchGlobalIndex: Int = -1,
    activeTool: PdfAnnotationTool,
    activeInkColor: Int,
    pageInkStrokes: List<PdfInkAnnotation>,
    pageTextStamps: List<PdfTextStampAnnotation>,
    pageSignatures: List<PdfSignaturePlacement>,
    onAddInkStroke: (PdfInkAnnotation) -> Unit,
    onTapPlaceStamp: (fx: Float, fy: Float) -> Unit,
    onTapPlaceSignature: (fx: Float, fy: Float) -> Unit
) {
    val pageBitmapState = produceState<Bitmap?>(initialValue = null, renderer, pageIndex) {
        value = withContext(Dispatchers.IO) {
            mutex.withLock {
                runCatching {
                    renderer.openPage(pageIndex).use { page ->
                        val maxRenderWidth = 1240
                        val scale = (maxRenderWidth.toFloat() / page.width.coerceAtLeast(1)).coerceIn(1f, 2.2f)
                        val bmpW = (page.width * scale).roundToInt().coerceIn(240, 1440)
                        val bmpH = (page.height * scale).roundToInt().coerceIn(240, 2200)
                        val bmp = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
                        Canvas(bmp).drawColor(AndroidColor.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bmp
                    }
                }.getOrNull()
            }
        }
    }

    DisposableEffect(pageBitmapState.value) {
        val current = pageBitmapState.value
        onDispose {
            if (current != null && !current.isRecycled) {
                current.recycle()
            }
        }
    }

    val baseBmp = pageBitmapState.value
    val normRotation = ((rotationDegrees % 360) + 360) % 360
    val displayBmp = remember(baseBmp, normRotation) {
        if (baseBmp == null || baseBmp.isRecycled) {
            null
        } else if (normRotation == 0) {
            baseBmp
        } else {
            val matrix = Matrix().apply { postRotate(normRotation.toFloat()) }
            Bitmap.createBitmap(baseBmp, 0, 0, baseBmp.width, baseBmp.height, matrix, true)
        }
    }
    DisposableEffect(displayBmp, baseBmp) {
        val rotatedCopy = if (displayBmp != null && displayBmp !== baseBmp) displayBmp else null
        onDispose {
            if (rotatedCopy != null && !rotatedCopy.isRecycled) {
                rotatedCopy.recycle()
            }
        }
    }

    val hasActiveMatchOnPage = pageMatches.any { it.globalIndex == activeMatchGlobalIndex }
    val isMatched = pageMatches.isNotEmpty()
    var pageBoxSize by remember { mutableStateOf(IntSize.Zero) }
    val liveStrokePoints = remember { mutableStateListOf<Pair<Float, Float>>() }

    Surface(
        shape = RoundedCornerShape(6.dp),
        color = if (nightReadingMode) Color(0xFF0F172A) else Color.White,
        shadowElevation = 4.dp,
        border = BorderStroke(
            width = when {
                hasActiveMatchOnPage -> 2.dp
                isMatched -> 1.5.dp
                else -> 1.dp
            },
            color = when {
                hasActiveMatchOnPage -> PdfRed
                isMatched -> Color(0xFFD97706)
                nightReadingMode -> Color(0xFF334155)
                else -> Color(0xFFD0D7DE)
            }
        ),
        modifier = Modifier.width(targetWidth)
    ) {
        Column {
            val bmp = displayBmp
            if (bmp != null && !bmp.isRecycled) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .onSizeChanged { pageBoxSize = it }
                        .then(
                            when (activeTool) {
                                PdfAnnotationTool.PEN, PdfAnnotationTool.HIGHLIGHTER -> {
                                    Modifier.pointerInput(activeTool, activeInkColor, pageBoxSize) {
                                        detectDragGestures(
                                            onDragStart = { offset ->
                                                if (pageBoxSize.width > 0 && pageBoxSize.height > 0) {
                                                    liveStrokePoints.clear()
                                                    liveStrokePoints.add(
                                                        (offset.x / pageBoxSize.width).coerceIn(0f, 1f) to
                                                            (offset.y / pageBoxSize.height).coerceIn(0f, 1f)
                                                    )
                                                }
                                            },
                                            onDrag = { change, _ ->
                                                change.consume()
                                                if (pageBoxSize.width > 0 && pageBoxSize.height > 0) {
                                                    liveStrokePoints.add(
                                                        (change.position.x / pageBoxSize.width).coerceIn(0f, 1f) to
                                                            (change.position.y / pageBoxSize.height).coerceIn(0f, 1f)
                                                    )
                                                }
                                            },
                                            onDragEnd = {
                                                if (liveStrokePoints.size >= 2) {
                                                    val isHighlighter = activeTool == PdfAnnotationTool.HIGHLIGHTER
                                                    onAddInkStroke(
                                                        PdfInkAnnotation(
                                                            pageIndex = pageIndex,
                                                            points = liveStrokePoints.toList(),
                                                            colorArgb = activeInkColor,
                                                            strokeWidthFraction = if (isHighlighter) 0.024f else 0.0045f,
                                                            isHighlighter = isHighlighter
                                                        )
                                                    )
                                                }
                                                liveStrokePoints.clear()
                                            },
                                            onDragCancel = { liveStrokePoints.clear() }
                                        )
                                    }
                                }

                                PdfAnnotationTool.TEXT_STAMP_PLACE -> {
                                    Modifier.pointerInput(activeTool, pageBoxSize) {
                                        detectTapGestures { offset ->
                                            if (pageBoxSize.width > 0 && pageBoxSize.height > 0) {
                                                onTapPlaceStamp(
                                                    (offset.x / pageBoxSize.width).coerceIn(0.03f, 0.88f),
                                                    (offset.y / pageBoxSize.height).coerceIn(0.03f, 0.94f)
                                                )
                                            }
                                        }
                                    }
                                }

                                PdfAnnotationTool.SIGNATURE_PLACE -> {
                                    Modifier.pointerInput(activeTool, pageBoxSize) {
                                        detectTapGestures { offset ->
                                            if (pageBoxSize.width > 0 && pageBoxSize.height > 0) {
                                                onTapPlaceSignature(
                                                    (offset.x / pageBoxSize.width).coerceIn(0.05f, 0.95f),
                                                    (offset.y / pageBoxSize.height).coerceIn(0.05f, 0.95f)
                                                )
                                            }
                                        }
                                    }
                                }

                                PdfAnnotationTool.NONE -> Modifier
                            }
                        )
                ) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Página ${pageIndex + 1} de $totalPages",
                        contentScale = ContentScale.FillWidth,
                        colorFilter = if (nightReadingMode) ColorFilter.colorMatrix(PDF_NIGHT_INVERT_COLOR_MATRIX) else null,
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (pageInkStrokes.isNotEmpty() || liveStrokePoints.isNotEmpty() || pageSignatures.isNotEmpty()) {
                        Canvas(modifier = Modifier.matchParentSize()) {
                            fun drawNormalizedStroke(
                                pts: List<Pair<Float, Float>>,
                                colorArgb: Int,
                                widthRatio: Float,
                                isHighlighter: Boolean
                            ) {
                                if (pts.size < 2) return
                                val path = Path().apply {
                                    pts.forEachIndexed { idx, (fx, fy) ->
                                        val px = fx * size.width
                                        val py = fy * size.height
                                        if (idx == 0) moveTo(px, py) else lineTo(px, py)
                                    }
                                }
                                drawPath(
                                    path = path,
                                    color = Color(colorArgb).copy(alpha = if (isHighlighter) 0.35f else 1f),
                                    style = Stroke(
                                        width = (widthRatio * size.width).coerceIn(2f, 44f),
                                        cap = StrokeCap.Round,
                                        join = StrokeJoin.Round
                                    )
                                )
                            }

                            pageInkStrokes.forEach { st ->
                                drawNormalizedStroke(st.points, st.colorArgb, st.strokeWidthFraction, st.isHighlighter)
                            }
                            pageSignatures.forEach { sig ->
                                sig.strokes.forEach { st ->
                                    val mapped = st.map { (sx, sy) ->
                                        (sig.xFraction + sx * sig.widthFraction) to (sig.yFraction + sy * sig.heightFraction)
                                    }
                                    drawNormalizedStroke(mapped, sig.colorArgb, 0.0042f, false)
                                }
                            }
                            if (liveStrokePoints.size >= 2) {
                                val isHi = activeTool == PdfAnnotationTool.HIGHLIGHTER
                                drawNormalizedStroke(
                                    liveStrokePoints,
                                    activeInkColor,
                                    if (isHi) 0.024f else 0.0045f,
                                    isHi
                                )
                            }
                        }
                    }

                    if (pageMatches.isNotEmpty()) {
                        Canvas(
                            modifier = Modifier
                                .matchParentSize()
                                .testTag("pdf_search_highlights_page_$pageIndex")
                        ) {
                            fun drawMatchHighlight(match: PdfSearchMatch, isActive: Boolean) {
                                val fillColor = if (isActive) {
                                    Color(0xFFFF6B00).copy(alpha = 0.34f)
                                } else {
                                    Color(0xFFFACC15).copy(alpha = 0.28f)
                                }
                                val underlineColor = if (isActive) PdfRed else Color(0xFFD97706)
                                val underlineWidthPx = if (isActive) 3.5.dp.toPx() else 2.dp.toPx()

                                match.rects.forEach { rawRect ->
                                    val r = rawRect.rotatedClockwise(normRotation)
                                    val leftPx = (r.left * size.width).coerceIn(0f, size.width)
                                    val rightPx = (r.right * size.width).coerceIn(leftPx, size.width)
                                    val topPx = (r.top * size.height).coerceIn(0f, size.height)
                                    val bottomPx = (r.bottom * size.height).coerceIn(topPx, size.height)
                                    val w = (rightPx - leftPx).coerceAtLeast(4f)
                                    val h = (bottomPx - topPx).coerceAtLeast(4f)

                                    drawRect(
                                        color = fillColor,
                                        topLeft = Offset(leftPx, topPx),
                                        size = Size(w, h)
                                    )
                                    if (isActive) {
                                        drawRect(
                                            color = PdfRed.copy(alpha = 0.85f),
                                            topLeft = Offset(leftPx, topPx),
                                            size = Size(w, h),
                                            style = Stroke(width = 1.5.dp.toPx())
                                        )
                                    }
                                    drawLine(
                                        color = underlineColor,
                                        start = Offset(leftPx, topPx + h),
                                        end = Offset(leftPx + w, topPx + h),
                                        strokeWidth = underlineWidthPx,
                                        cap = StrokeCap.Round
                                    )
                                }
                            }

                            pageMatches.filter { it.globalIndex != activeMatchGlobalIndex }.forEach { match ->
                                drawMatchHighlight(match, isActive = false)
                            }
                            pageMatches.firstOrNull { it.globalIndex == activeMatchGlobalIndex }?.let { active ->
                                drawMatchHighlight(active, isActive = true)
                            }
                        }
                    }

                    if (pageBoxSize.width > 0 && pageBoxSize.height > 0) {
                        val density = LocalDensity.current
                        pageTextStamps.forEach { stamp ->
                            val xPx = (stamp.xFraction * pageBoxSize.width).roundToInt()
                            val yPx = (stamp.yFraction * pageBoxSize.height).roundToInt()
                            val color = Color(stamp.colorArgb)
                            Box(
                                modifier = Modifier
                                    .offset { IntOffset(xPx, yPx) }
                                    .then(
                                        if (stamp.isBoxedStamp) {
                                            Modifier
                                                .background(color.copy(alpha = 0.14f), RoundedCornerShape(4.dp))
                                                .border(1.5.dp, color, RoundedCornerShape(4.dp))
                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                        } else {
                                            Modifier
                                        }
                                    )
                            ) {
                                Text(
                                    text = stamp.text,
                                    color = color,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = with(density) { (stamp.fontSizePt * 0.9f).sp }
                                )
                            }
                        }
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(380.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(28.dp),
                        strokeWidth = 2.5.dp,
                        color = PdfRed
                    )
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(if (nightReadingMode) Color(0xFF1E293B) else Color(0xFFF6F8FA))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Página ${pageIndex + 1} de $totalPages",
                    fontSize = 11.sp,
                    color = if (nightReadingMode) Color(0xFFCBD5E1) else Color(0xFF57606A)
                )
                if (isMatched) {
                    Text(
                        text = if (pageMatches.size == 1) "1 coincidencia" else "${pageMatches.size} coincidencias",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (hasActiveMatchOnPage) PdfRed else Color(0xFFB45309)
                    )
                }
            }
        }
    }
}
