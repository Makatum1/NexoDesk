package com.example.engine

import android.graphics.BitmapFactory
import android.graphics.Typeface
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.StaticLayout
import android.text.TextPaint
import android.text.style.AbsoluteSizeSpan
import android.text.style.StyleSpan
import android.text.style.TypefaceSpan
import com.example.model.PageOrientation
import com.example.model.PageSizeOption
import com.example.model.ParagraphKind
import com.example.model.WriterBlock
import com.example.model.WriterDocument
import kotlin.math.roundToInt

/**
 * Elemento maquetado dentro de una página concreta del documento de Writer.
 */
sealed interface PaginatedPageElement {
    data class ParagraphSlice(
        val blockIndex: Int,
        val paragraph: WriterBlock.Paragraph,
        val sliceStartInParagraph: Int,
        val sliceEndInParagraph: Int,
        val isContinuationFromPrevPage: Boolean,
        val continuesToNextPage: Boolean,
        val measuredHeightPt: Float
    ) : PaginatedPageElement

    data class TableElement(
        val blockIndex: Int,
        val table: WriterBlock.Table,
        val measuredHeightPt: Float
    ) : PaginatedPageElement

    data class ImageElement(
        val blockIndex: Int,
        val image: WriterBlock.Image,
        val measuredHeightPt: Float
    ) : PaginatedPageElement

    data class ExplicitPageBreakMarker(
        val blockIndex: Int
    ) : PaginatedPageElement
}

/**
 * Un trozo continuo de texto (`ParagraphSlice` contiguos) dentro de una única página visual.
 */
sealed interface PageFlowItem {
    data class EditableTextRun(
        val slices: List<PaginatedPageElement.ParagraphSlice>,
        val firstBlockIndex: Int,
        val lastBlockIndex: Int,
        val sliceKey: String
    ) : PageFlowItem {
        val joinedSliceText: String = slices.joinToString("\n") { slice ->
            slice.paragraph.text.substring(
                slice.sliceStartInParagraph.coerceIn(0, slice.paragraph.text.length),
                slice.sliceEndInParagraph.coerceIn(
                    slice.sliceStartInParagraph.coerceIn(0, slice.paragraph.text.length),
                    slice.paragraph.text.length
                )
            )
        }
    }

    data class TableBlockItem(
        val blockIndex: Int,
        val table: WriterBlock.Table
    ) : PageFlowItem

    data class ImageBlockItem(
        val blockIndex: Int,
        val image: WriterBlock.Image
    ) : PageFlowItem

    data class PageBreakMarkerItem(
        val blockIndex: Int
    ) : PageFlowItem
}

data class PaginatedWriterPage(
    val pageIndex: Int,
    val elements: List<PaginatedPageElement>,
    val flowItems: List<PageFlowItem>,
    val blockIndices: Set<Int>
)

data class PaginatedDocumentResult(
    val sourceBlocks: List<WriterBlock>,
    val pages: List<PaginatedWriterPage>,
    val pageWidthPt: Float,
    val pageHeightPt: Float,
    val marginPt: Float,
    val contentWidthPt: Float,
    val contentHeightPt: Float,
    val pageSize: PageSizeOption,
    val orientation: PageOrientation
) {
    val pageCount: Int get() = pages.size.coerceAtLeast(1)

    fun pageIndexForBlockAndChar(blockIndex: Int, charOffsetInBlock: Int): Int {
        pages.forEachIndexed { pIdx, page ->
            val matchingSlice = page.elements
                .filterIsInstance<PaginatedPageElement.ParagraphSlice>()
                .firstOrNull { it.blockIndex == blockIndex && charOffsetInBlock in it.sliceStartInParagraph..it.sliceEndInParagraph }
            if (matchingSlice != null) return pIdx
            if (blockIndex in page.blockIndices) return pIdx
        }
        return 0
    }
}

/**
 * Motor de paginación real basado únicamente en el tamaño lógico al 100 % del formato seleccionado
 * (A4, A5, Carta, Oficio, Legal, Ejecutivo) y su orientación (Vertical u Horizontal).
 * Totalmente independiente del nivel de zoom visual.
 */
object WriterPaginator {

    /**
     * Convierte `pageMarginDp` a puntos tipográficos físicos coherentes con la página.
     * Estrecho (14 dp) ≈ 34 pt (1,2 cm), Normal (24 dp) ≈ 58 pt (2,05 cm), Amplio (38 dp) ≈ 88 pt (3,1 cm).
     */
    fun marginPtFromDp(marginDp: Int): Float = (marginDp.coerceIn(10, 60) * 2.35f)

    fun marginCmFromDp(marginDp: Int): Double = marginPtFromDp(marginDp) * 2.54 / 72.0

    fun paginate(document: WriterDocument): PaginatedDocumentResult {
        val pageWidthPt = document.pageSize.widthPt(document.orientation)
        val pageHeightPt = document.pageSize.heightPt(document.orientation)
        val marginPt = marginPtFromDp(document.pageMarginDp).coerceAtMost(minOf(pageWidthPt, pageHeightPt) * 0.25f)
        val rawContentWidth = (pageWidthPt - marginPt * 2f).coerceAtLeast(120f)
        val cols = document.columnCount.coerceIn(1, 3)
        val colWidthPt = if (cols == 1) rawContentWidth else ((rawContentWidth - 14f * (cols - 1)) / cols).coerceAtLeast(80f)
        val contentHeightPt = ((pageHeightPt - marginPt * 2f) * 0.94f).coerceAtLeast(120f)

        val blocks = document.blocks.ifEmpty { listOf(WriterBlock.Paragraph(text = "")) }
        val builtPages = mutableListOf<MutableList<PaginatedPageElement>>()
        var currentPage = mutableListOf<PaginatedPageElement>()
        var currentY = 0f

        fun commitCurrentPageIfNeeded(forceCreateNext: Boolean = false) {
            if (currentPage.isNotEmpty() || forceCreateNext) {
                builtPages.add(currentPage)
                currentPage = mutableListOf()
                currentY = 0f
            }
        }

        val paragraphGapPt = 8f
        var numberedIdx = 1

        blocks.forEachIndexed { blockIndex, block ->
            when (block) {
                is WriterBlock.Paragraph -> {
                    val prefix = when (block.kind) {
                        ParagraphKind.BULLET -> "• "
                        ParagraphKind.NUMBERED -> "${numberedIdx++}. "
                        ParagraphKind.QUOTE -> "│ "
                        else -> { numberedIdx = 1; "" }
                    }

                    val indentPt = (block.style.indentLevel * 16f) +
                        if (block.kind == ParagraphKind.BULLET || block.kind == ParagraphKind.NUMBERED) 10f else 0f
                    val availW = (colWidthPt - indentPt).coerceAtLeast(60f).roundToInt()

                    val ssb = SpannableStringBuilder()
                    if (prefix.isNotEmpty()) {
                        val ps = ssb.length
                        ssb.append(prefix)
                        ssb.setSpan(AbsoluteSizeSpan(block.style.fontSizeSp.roundToInt(), false), ps, ssb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                        ssb.setSpan(StyleSpan(Typeface.BOLD), ps, ssb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    }
                    val runs = WriterTextAndTableEngine.resolveContinuousRuns(block)
                    if (runs.isEmpty()) {
                        val ps = ssb.length
                        ssb.append(" ")
                        ssb.setSpan(AbsoluteSizeSpan(block.style.fontSizeSp.roundToInt(), false), ps, ssb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    } else {
                        for (run in runs) {
                            val rStart = ssb.length
                            ssb.append(block.text.substring(run.start, run.end))
                            val rEnd = ssb.length
                            ssb.setSpan(AbsoluteSizeSpan(run.style.fontSizeSp.roundToInt().coerceIn(8, 72), false), rStart, rEnd, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                            val tfStyle = when {
                                run.style.bold && (run.style.italic || block.kind == ParagraphKind.QUOTE) -> Typeface.BOLD_ITALIC
                                run.style.bold -> Typeface.BOLD
                                run.style.italic || block.kind == ParagraphKind.QUOTE -> Typeface.ITALIC
                                else -> Typeface.NORMAL
                            }
                            if (tfStyle != Typeface.NORMAL) {
                                ssb.setSpan(StyleSpan(tfStyle), rStart, rEnd, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                            }
                            val tfFamily = when {
                                block.kind == ParagraphKind.CODE || run.style.fontFamilyName in setOf("JetBrains Mono", "Monospace", "Courier New", "Liberation Mono") -> "monospace"
                                run.style.fontFamilyName in setOf("Times New Roman", "Georgia", "Serif", "Source Serif", "Liberation Serif") -> "serif"
                                else -> "sans-serif"
                            }
                            ssb.setSpan(TypefaceSpan(tfFamily), rStart, rEnd, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                        }
                    }

                    val basePaint = TextPaint(TextPaint.ANTI_ALIAS_FLAG).apply {
                        textSize = block.style.fontSizeSp.coerceIn(8f, 72f)
                        typeface = when (block.style.fontFamilyName) {
                            "Times New Roman", "Georgia", "Serif", "Source Serif", "Liberation Serif" -> Typeface.SERIF
                            "JetBrains Mono", "Monospace", "Courier New", "Liberation Mono" -> Typeface.MONOSPACE
                            else -> Typeface.SANS_SERIF
                        }
                    }

                    val layout = StaticLayout.Builder.obtain(ssb, 0, ssb.length, basePaint, availW)
                        .setIncludePad(false)
                        .setLineSpacing(0f, block.style.lineSpacingMultiplier.coerceIn(1.0f, 2.5f))
                        .build()

                    if (block.text.isEmpty()) {
                        val lineH = (layout.height.toFloat()).coerceAtLeast(block.style.fontSizeSp * 1.35f)
                        if (currentY + lineH > contentHeightPt && currentPage.isNotEmpty()) {
                            commitCurrentPageIfNeeded(forceCreateNext = false)
                        }
                        currentPage.add(
                            PaginatedPageElement.ParagraphSlice(
                                blockIndex = blockIndex,
                                paragraph = block,
                                sliceStartInParagraph = 0,
                                sliceEndInParagraph = 0,
                                isContinuationFromPrevPage = false,
                                continuesToNextPage = false,
                                measuredHeightPt = lineH
                            )
                        )
                        currentY += lineH + paragraphGapPt
                    } else {
                        val measuredLines = measureParagraphLinesWithWordBoundaryFallback(
                            text = block.text,
                            prefixLen = prefix.length,
                            layout = layout,
                            basePaint = basePaint,
                            availWidthPt = availW.toFloat(),
                            fontSizeSp = block.style.fontSizeSp,
                            lineSpacingMult = block.style.lineSpacingMultiplier
                        )
                        var sliceCharStart = 0
                        var sliceHeightAccum = 0f
                        var isContinuation = false

                        for (idx in measuredLines.indices) {
                            val (lineStartOrig, lineEndOrig, lineH) = measuredLines[idx]

                            if (currentY + lineH > contentHeightPt && (currentPage.isNotEmpty() || lineStartOrig > sliceCharStart)) {
                                if (lineStartOrig > sliceCharStart) {
                                    currentPage.add(
                                        PaginatedPageElement.ParagraphSlice(
                                            blockIndex = blockIndex,
                                            paragraph = block,
                                            sliceStartInParagraph = sliceCharStart,
                                            sliceEndInParagraph = lineStartOrig,
                                            isContinuationFromPrevPage = isContinuation,
                                            continuesToNextPage = true,
                                            measuredHeightPt = sliceHeightAccum
                                        )
                                    )
                                    isContinuation = true
                                    sliceCharStart = lineStartOrig
                                    sliceHeightAccum = 0f
                                }
                                commitCurrentPageIfNeeded(forceCreateNext = false)
                            }
                            currentY += lineH
                            sliceHeightAccum += lineH

                            if (idx == measuredLines.lastIndex) {
                                val finalEnd = maxOf(sliceCharStart, lineEndOrig, block.text.length)
                                currentPage.add(
                                    PaginatedPageElement.ParagraphSlice(
                                        blockIndex = blockIndex,
                                        paragraph = block,
                                        sliceStartInParagraph = sliceCharStart,
                                        sliceEndInParagraph = finalEnd,
                                        isContinuationFromPrevPage = isContinuation,
                                        continuesToNextPage = false,
                                        measuredHeightPt = sliceHeightAccum
                                    )
                                )
                            }
                        }
                        currentY += if (block.kind == ParagraphKind.HEADING_1) 12f else paragraphGapPt
                    }
                }

                is WriterBlock.Table -> {
                    numberedIdx = 1
                    val rowH = 26f
                    val tableH = (block.rows.size.coerceAtLeast(1) * rowH) + 28f
                    if (currentY + tableH > contentHeightPt && currentPage.isNotEmpty()) {
                        commitCurrentPageIfNeeded(forceCreateNext = false)
                    }
                    currentPage.add(PaginatedPageElement.TableElement(blockIndex, block, tableH))
                    currentY += tableH + paragraphGapPt
                }

                is WriterBlock.HorizontalRule -> {
                    numberedIdx = 1
                    // En un bloque de salto explícito, garantizamos al menos esta página y saltamos a la siguiente
                    currentPage.add(PaginatedPageElement.ExplicitPageBreakMarker(blockIndex))
                    commitCurrentPageIfNeeded(forceCreateNext = true)
                }

                is WriterBlock.Image -> {
                    numberedIdx = 1
                    val imgH = estimateImageHeightPt(block, rawContentWidth, contentHeightPt)
                    if (currentY + imgH > contentHeightPt && currentPage.isNotEmpty()) {
                        commitCurrentPageIfNeeded(forceCreateNext = false)
                    }
                    currentPage.add(PaginatedPageElement.ImageElement(blockIndex, block, imgH))
                    currentY += imgH + paragraphGapPt
                }
            }
        }

        if (currentPage.isNotEmpty() || builtPages.isEmpty()) {
            builtPages.add(currentPage)
        }

        // Si el último bloque fue un salto de página y dejó una página vacía, mantén un marcador o párrafo editable si procede
        val finalPages = builtPages.mapIndexed { pageIdx, pageElements ->
            val flowItems = buildFlowItemsForPage(pageIdx, pageElements)
            val blockIds = pageElements.mapNotNull { el ->
                when (el) {
                    is PaginatedPageElement.ParagraphSlice -> el.blockIndex
                    is PaginatedPageElement.TableElement -> el.blockIndex
                    is PaginatedPageElement.ImageElement -> el.blockIndex
                    is PaginatedPageElement.ExplicitPageBreakMarker -> el.blockIndex
                }
            }.toSet()
            PaginatedWriterPage(
                pageIndex = pageIdx,
                elements = pageElements,
                flowItems = flowItems,
                blockIndices = blockIds
            )
        }

        return PaginatedDocumentResult(
            sourceBlocks = document.blocks,
            pages = finalPages,
            pageWidthPt = pageWidthPt,
            pageHeightPt = pageHeightPt,
            marginPt = marginPt,
            contentWidthPt = rawContentWidth,
            contentHeightPt = contentHeightPt,
            pageSize = document.pageSize,
            orientation = document.orientation
        )
    }

    private fun buildFlowItemsForPage(
        pageIndex: Int,
        elements: List<PaginatedPageElement>
    ): List<PageFlowItem> {
        val out = mutableListOf<PageFlowItem>()
        val runSlices = mutableListOf<PaginatedPageElement.ParagraphSlice>()

        fun flushRun() {
            if (runSlices.isNotEmpty()) {
                val firstIdx = runSlices.first().blockIndex
                val lastIdx = runSlices.last().blockIndex
                out.add(
                    PageFlowItem.EditableTextRun(
                        slices = runSlices.toList(),
                        firstBlockIndex = firstIdx,
                        lastBlockIndex = lastIdx,
                        sliceKey = "p${pageIndex}_b${firstIdx}_${runSlices.first().sliceStartInParagraph}"
                    )
                )
                runSlices.clear()
            }
        }

        elements.forEach { el ->
            when (el) {
                is PaginatedPageElement.ParagraphSlice -> runSlices.add(el)
                is PaginatedPageElement.TableElement -> {
                    flushRun()
                    out.add(PageFlowItem.TableBlockItem(el.blockIndex, el.table))
                }
                is PaginatedPageElement.ImageElement -> {
                    flushRun()
                    out.add(PageFlowItem.ImageBlockItem(el.blockIndex, el.image))
                }
                is PaginatedPageElement.ExplicitPageBreakMarker -> {
                    flushRun()
                    out.add(PageFlowItem.PageBreakMarkerItem(el.blockIndex))
                }
            }
        }
        flushRun()
        return out
    }

    private fun estimateImageHeightPt(
        image: WriterBlock.Image,
        maxWidthPt: Float,
        contentHeightPt: Float
    ): Float {
        var w = image.widthPx
        var h = image.heightPx
        if (w <= 0 || h <= 0) {
            runCatching {
                val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(image.imagePath, opts)
                w = opts.outWidth
                h = opts.outHeight
            }
        }
        if (w <= 0 || h <= 0) return 140f
        val scale = (maxWidthPt / w.toFloat()).coerceAtMost(1f)
        val captionExtra = if (image.caption.isNotBlank()) 22f else 0f
        return ((h * scale) + captionExtra).coerceIn(80f, (contentHeightPt * 0.72f).coerceAtLeast(120f))
    }

    private data class MeasuredLineSpan(
        val startOffset: Int,
        val endOffset: Int,
        val heightPt: Float
    )

    private fun measureParagraphLinesWithWordBoundaryFallback(
        text: String,
        prefixLen: Int,
        layout: StaticLayout,
        basePaint: TextPaint,
        availWidthPt: Float,
        fontSizeSp: Float,
        lineSpacingMult: Float
    ): List<MeasuredLineSpan> {
        val safeFontSp = fontSizeSp.coerceIn(8f, 72f)
        val minLineH = (safeFontSp * lineSpacingMult.coerceIn(1.0f, 2.5f)).coerceAtLeast(safeFontSp * 1.2f)
        val probeW = runCatching { basePaint.measureText("MMMMM") }.getOrDefault(0f)
        val approxLineChars = ((availWidthPt / (safeFontSp * 0.54f)).toInt()).coerceAtLeast(18)

        if (layout.lineCount > 1 && probeW > 1f) {
            return (0 until layout.lineCount).map { lineIdx ->
                val s = (layout.getLineStart(lineIdx) - prefixLen).coerceIn(0, text.length)
                val e = (layout.getLineEnd(lineIdx) - prefixLen).coerceIn(s, text.length)
                val h = (layout.getLineBottom(lineIdx) - layout.getLineTop(lineIdx)).toFloat().coerceAtLeast(minLineH)
                MeasuredLineSpan(s, e, h)
            }
        }

        val needsFallbackWrap = layout.lineCount <= 1 && (text.contains('\n') || text.length + prefixLen > approxLineChars)
        if (!needsFallbackWrap && layout.lineCount >= 1) {
            return (0 until layout.lineCount).map { lineIdx ->
                val s = (layout.getLineStart(lineIdx) - prefixLen).coerceIn(0, text.length)
                val e = (layout.getLineEnd(lineIdx) - prefixLen).coerceIn(s, text.length)
                val h = (layout.getLineBottom(lineIdx) - layout.getLineTop(lineIdx)).toFloat().coerceAtLeast(minLineH)
                MeasuredLineSpan(s, e, h)
            }
        }

        val usePaintWidths = probeW > safeFontSp * 1.5f
        val out = mutableListOf<MeasuredLineSpan>()
        var cursor = 0
        var firstLine = true
        while (cursor < text.length) {
            val effectiveAvail = if (firstLine) (availWidthPt - prefixLen * safeFontSp * 0.55f).coerceAtLeast(60f) else availWidthPt
            val effectiveChars = (effectiveAvail / (safeFontSp * 0.54f)).toInt().coerceAtLeast(12)
            val nlIdx = text.indexOf('\n', cursor)
            val maxByChars = if (usePaintWidths) {
                var endPos = cursor
                while (endPos < text.length && text[endPos] != '\n') {
                    val nextW = basePaint.measureText(text, cursor, endPos + 1)
                    if (nextW > effectiveAvail && endPos > cursor) break
                    endPos++
                }
                endPos
            } else {
                (cursor + effectiveChars).coerceAtMost(text.length)
            }

            val lineEnd = when {
                nlIdx in cursor..maxByChars -> (nlIdx + 1).coerceAtMost(text.length)
                maxByChars >= text.length -> text.length
                else -> {
                    var ws = maxByChars
                    while (ws > cursor && !text[ws - 1].isWhitespace()) {
                        ws--
                    }
                    if (ws > cursor) ws else maxByChars
                }
            }
            val safeEnd = lineEnd.coerceAtLeast(cursor + 1).coerceAtMost(text.length)
            out.add(MeasuredLineSpan(cursor, safeEnd, minLineH))
            cursor = safeEnd
            firstLine = false
        }
        return if (out.isEmpty()) listOf(MeasuredLineSpan(0, text.length, minLineH)) else out
    }
}
