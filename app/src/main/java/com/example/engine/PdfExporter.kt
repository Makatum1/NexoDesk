package com.example.engine

import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.example.model.CalcWorkbook
import com.example.model.CellCoord
import com.example.model.ImpressPresentation
import com.example.model.ParagraphKind
import com.example.model.SlideElementKind
import com.example.model.TextAlignOption
import com.example.model.WriterBlock
import com.example.model.WriterCharacterSpan
import com.example.model.WriterDocument
import java.io.File
import java.io.FileOutputStream
import kotlin.math.roundToInt

object PdfExporter {

    private fun typefaceFor(fontFamilyName: String, bold: Boolean, italic: Boolean): Typeface {
        val tfStyle = when {
            bold && italic -> Typeface.BOLD_ITALIC
            bold -> Typeface.BOLD
            italic -> Typeface.ITALIC
            else -> Typeface.NORMAL
        }
        val base = when (fontFamilyName) {
            "Times New Roman", "Georgia", "Serif", "Source Serif", "Liberation Serif" -> Typeface.SERIF
            "JetBrains Mono", "Monospace", "Courier New", "Liberation Mono" -> Typeface.MONOSPACE
            else -> Typeface.SANS_SERIF
        }
        return Typeface.create(base, tfStyle)
    }

    private data class StyledPiece(
        val text: String,
        val paint: Paint,
        val highlightColor: Int?
    )

    fun exportWriterToPdf(document: WriterDocument, outFile: File) {
        val paginated = WriterPaginator.paginate(document)
        val pdf = PdfDocument()
        val pageWidth = paginated.pageWidthPt.roundToInt().coerceAtLeast(240)
        val pageHeight = paginated.pageHeightPt.roundToInt().coerceAtLeast(240)
        val margin = paginated.marginPt
        val maxWidth = paginated.contentWidthPt
        var numberedIdx = 1

        paginated.pages.forEachIndexed { pIdx, pageData ->
            val page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pIdx + 1).create())
            val canvas = page.canvas
            var y = margin + 14f

            pageData.elements.forEach { el ->
                when (el) {
                    is PaginatedPageElement.ParagraphSlice -> {
                        val block = el.paragraph
                        val prefix = if (!el.isContinuationFromPrevPage) {
                            when (block.kind) {
                                ParagraphKind.BULLET -> "• "
                                ParagraphKind.NUMBERED -> "${numberedIdx++}. "
                                ParagraphKind.QUOTE -> "│ "
                                else -> { numberedIdx = 1; "" }
                            }
                        } else ""

                        val sliceStart = el.sliceStartInParagraph.coerceIn(0, block.text.length)
                        val sliceEnd = el.sliceEndInParagraph.coerceIn(sliceStart, block.text.length)
                        val runs = WriterTextAndTableEngine.resolveContinuousRuns(block)

                        val slicePieces = mutableListOf<StyledPiece>()
                        if (prefix.isNotEmpty()) {
                            slicePieces.add(
                                StyledPiece(
                                    text = prefix,
                                    paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                        textSize = block.style.fontSizeSp.coerceIn(9f, 40f)
                                        color = Color.parseColor("#0066CC")
                                        typeface = typefaceFor(block.style.fontFamilyName, bold = true, italic = false)
                                    },
                                    highlightColor = null
                                )
                            )
                        }
                        runs.forEach { r ->
                            val ovS = maxOf(sliceStart, r.start)
                            val ovE = minOf(sliceEnd, r.end)
                            if (ovE > ovS) {
                                val st = r.style
                                val isItalic = st.italic || block.kind == ParagraphKind.QUOTE
                                val pnt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                    textSize = st.fontSizeSp.coerceIn(8f, 40f)
                                    color = runCatching { Color.parseColor(st.textColorHex) }.getOrDefault(Color.DKGRAY)
                                    typeface = typefaceFor(
                                        if (block.kind == ParagraphKind.CODE) "Courier New" else st.fontFamilyName,
                                        bold = st.bold,
                                        italic = isItalic
                                    )
                                    isUnderlineText = st.underline
                                    isStrikeThruText = st.strikethrough
                                }
                                val hl = st.highlightColorHex?.let { hex ->
                                    runCatching { Color.parseColor(hex) }.getOrNull()
                                }
                                slicePieces.add(StyledPiece(block.text.substring(ovS, ovE), pnt, hl))
                            }
                        }

                        if (slicePieces.isEmpty()) {
                            y += block.style.fontSizeSp * block.style.lineSpacingMultiplier
                        } else {
                            val wrappedLines = wrapStyledPieces(slicePieces, maxWidth)
                            val maxLineSp = slicePieces.maxOfOrNull { it.paint.textSize } ?: block.style.fontSizeSp
                            val lineHeight = maxLineSp * block.style.lineSpacingMultiplier.coerceIn(1.0f, 2.5f)
                            wrappedLines.forEach { linePieces ->
                                if (y > pageHeight - margin + 4f) return@forEach
                                val totalLineW = linePieces.sumOf { it.paint.measureText(it.text).toDouble() }.toFloat()
                                var x = when (block.style.align) {
                                    TextAlignOption.CENTER -> margin + ((maxWidth - totalLineW) / 2f).coerceAtLeast(0f)
                                    TextAlignOption.RIGHT -> margin + (maxWidth - totalLineW).coerceAtLeast(0f)
                                    else -> margin
                                }
                                linePieces.forEach { piece ->
                                    val w = piece.paint.measureText(piece.text)
                                    piece.highlightColor?.let { bgCol ->
                                        val hlPaint = Paint().apply { color = bgCol; style = Paint.Style.FILL }
                                        canvas.drawRect(x, y - piece.paint.textSize * 0.9f, x + w, y + piece.paint.textSize * 0.25f, hlPaint)
                                    }
                                    canvas.drawText(piece.text, x, y, piece.paint)
                                    x += w
                                }
                                y += lineHeight
                            }
                        }
                        if (!el.continuesToNextPage) {
                            y += if (block.kind == ParagraphKind.HEADING_1) 12f else 6f
                        }
                    }

                    is PaginatedPageElement.TableElement -> {
                        numberedIdx = 1
                        val block = el.table
                        val colCount = block.rows.maxOfOrNull { it.size }?.coerceAtLeast(1) ?: 1
                        val colWidth = maxWidth / colCount
                        val cellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 11f; color = Color.DKGRAY }
                        val borderPaint = Paint().apply { style = Paint.Style.STROKE; color = Color.LTGRAY; strokeWidth = 1f }
                        val headerBg = Paint().apply { style = Paint.Style.FILL; color = Color.parseColor("#E8EFF8") }

                        block.rows.forEachIndexed { rIdx, row ->
                            val rowHeight = 24f
                            if (rIdx == 0 && block.hasHeaderRow) {
                                canvas.drawRect(margin, y - 16f, margin + maxWidth, y - 16f + rowHeight, headerBg)
                                cellPaint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                            } else {
                                cellPaint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                            }
                            row.forEachIndexed { cIdx, cellText ->
                                val x = margin + cIdx * colWidth
                                canvas.drawRect(x, y - 16f, x + colWidth, y - 16f + rowHeight, borderPaint)
                                canvas.drawText(cellText.take(28), x + 4f, y, cellPaint)
                            }
                            y += rowHeight
                        }
                        y += 10f
                    }

                    is PaginatedPageElement.ImageElement -> {
                        numberedIdx = 1
                        val block = el.image
                        val bmp = runCatching { android.graphics.BitmapFactory.decodeFile(block.imagePath) }.getOrNull()
                        if (bmp != null) {
                            val scale = (maxWidth / bmp.width.coerceAtLeast(1)).coerceAtMost(1f)
                            val drawW = (bmp.width * scale).coerceAtMost(maxWidth)
                            val drawH = (bmp.height * scale).coerceAtMost((pageHeight - margin - y).coerceAtLeast(40f))
                            val dst = android.graphics.RectF(margin, y, margin + drawW, y + drawH)
                            canvas.drawBitmap(bmp, null, dst, null)
                            y += drawH + 12f
                            bmp.recycle()
                        }
                    }

                    is PaginatedPageElement.ExplicitPageBreakMarker -> {
                        numberedIdx = 1
                    }
                }
            }
            pdf.finishPage(page)
        }

        outFile.parentFile?.mkdirs()
        FileOutputStream(outFile).use { pdf.writeTo(it) }
        pdf.close()
    }

    private fun wrapStyledPieces(pieces: List<StyledPiece>, maxWidth: Float): List<List<StyledPiece>> {
        val lines = mutableListOf<MutableList<StyledPiece>>()
        var currentLine = mutableListOf<StyledPiece>()
        var currentW = 0f

        pieces.forEach { piece ->
            val words = Regex("""(\S+\s*|\s+)""").findAll(piece.text).map { it.value }.toList()
            if (words.isEmpty()) return@forEach
            val buf = StringBuilder()
            words.forEach { token ->
                val tokenW = piece.paint.measureText(token)
                if (currentW + piece.paint.measureText(buf.toString()) + tokenW > maxWidth && (currentLine.isNotEmpty() || buf.isNotEmpty())) {
                    if (buf.isNotEmpty()) {
                        currentLine.add(piece.copy(text = buf.toString()))
                        buf.clear()
                    }
                    lines.add(currentLine)
                    currentLine = mutableListOf()
                    currentW = 0f
                    val trimmedLeft = token.trimStart()
                    if (trimmedLeft.isNotEmpty()) {
                        buf.append(trimmedLeft)
                    }
                } else {
                    buf.append(token)
                }
            }
            if (buf.isNotEmpty()) {
                currentLine.add(piece.copy(text = buf.toString()))
                currentW += piece.paint.measureText(buf.toString())
            }
        }
        if (currentLine.isNotEmpty() || lines.isEmpty()) {
            lines.add(currentLine)
        }
        return lines
    }

    fun exportCalcToPdf(workbook: CalcWorkbook, outFile: File) {
        val pdf = PdfDocument()
        val pageWidth = 842 // A4 Landscape
        val pageHeight = 595
        val margin = 36f
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 16f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            color = Color.parseColor("#1D7F47")
        }
        val cellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 10f; color = Color.DKGRAY }
        val borderPaint = Paint().apply { style = Paint.Style.STROKE; color = Color.LTGRAY; strokeWidth = 0.8f }
        val headerBg = Paint().apply { style = Paint.Style.FILL; color = Color.parseColor("#E0F5E9") }

        workbook.sheets.forEachIndexed { sheetIdx, sheet ->
            val page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, sheetIdx + 1).create())
            val canvas = page.canvas
            canvas.drawText("${workbook.title} — ${sheet.name}", margin, margin + 12f, titlePaint)

            val maxRow = (sheet.cells.keys.maxOfOrNull { it.row } ?: 5).coerceAtMost(24)
            val maxCol = (sheet.cells.keys.maxOfOrNull { it.col } ?: 4).coerceIn(3, 8)
            val colWidth = (pageWidth - margin * 2) / (maxCol + 1)
            val rowHeight = 20f
            var y = margin + 36f

            for (r in 0..maxRow) {
                for (c in 0..maxCol) {
                    val x = margin + c * colWidth
                    if (r == 0) {
                        canvas.drawRect(x, y, x + colWidth, y + rowHeight, headerBg)
                        cellPaint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                    } else {
                        cellPaint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                    }
                    canvas.drawRect(x, y, x + colWidth, y + rowHeight, borderPaint)
                    val value = FormulaEngine.evaluateCell(sheet, CellCoord(r, c)).displayValue
                    canvas.drawText(value.take(22), x + 4f, y + 14f, cellPaint)
                }
                y += rowHeight
            }
            pdf.finishPage(page)
        }

        outFile.parentFile?.mkdirs()
        FileOutputStream(outFile).use { pdf.writeTo(it) }
        pdf.close()
    }

    fun exportImpressToPdf(presentation: ImpressPresentation, outFile: File) {
        val pdf = PdfDocument()
        val pageWidth = 842
        val pageHeight = 474 // 16:9 widescreen
        val bgColor = runCatching { Color.parseColor(presentation.theme.backgroundHex) }.getOrDefault(Color.WHITE)
        val accentColor = runCatching { Color.parseColor(presentation.theme.accentHex) }.getOrDefault(Color.parseColor("#D4531A"))
        val titleColor = runCatching { Color.parseColor(presentation.theme.titleColorHex) }.getOrDefault(Color.BLACK)
        val bodyColor = runCatching { Color.parseColor(presentation.theme.bodyColorHex) }.getOrDefault(Color.DKGRAY)

        presentation.slides.forEachIndexed { idx, slide ->
            val page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, idx + 1).create())
            val canvas = page.canvas
            canvas.drawColor(bgColor)
            val accentPaint = Paint().apply { color = accentColor }
            canvas.drawRect(0f, 0f, pageWidth.toFloat(), 12f, accentPaint)

            var y = 76f
            slide.elements.forEach { el ->
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    textSize = (el.fontSizeSp * 1.1f).coerceIn(13f, 34f)
                    color = if (el.kind == SlideElementKind.TITLE) titleColor else bodyColor
                    typeface = Typeface.create(
                        Typeface.SANS_SERIF,
                        if (el.bold) Typeface.BOLD else Typeface.NORMAL
                    )
                }
                el.text.lines().forEach { line ->
                    val prefix = if (el.kind == SlideElementKind.BULLETS) "• " else ""
                    wrapText(prefix + line, paint, pageWidth - 112f).forEach { wrapped ->
                        canvas.drawText(wrapped, 56f, y, paint)
                        y += paint.textSize * 1.4f
                    }
                }
                y += 16f
            }

            val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 11f; color = bodyColor }
            canvas.drawText("NexoDesk • ${idx + 1} / ${presentation.slides.size}", pageWidth - 140f, pageHeight - 20f, footerPaint)
            pdf.finishPage(page)
        }

        outFile.parentFile?.mkdirs()
        FileOutputStream(outFile).use { pdf.writeTo(it) }
        pdf.close()
    }

    private fun wrapText(text: String, paint: Paint, maxWidth: Float): List<String> {
        if (text.isEmpty()) return listOf("")
        val result = mutableListOf<String>()
        text.split('\n').forEach { paragraph ->
            val words = paragraph.split(' ')
            val line = StringBuilder()
            words.forEach { word ->
                val candidate = if (line.isEmpty()) word else "$line $word"
                if (paint.measureText(candidate) <= maxWidth) {
                    line.clear()
                    line.append(candidate)
                } else {
                    if (line.isNotEmpty()) result.add(line.toString())
                    line.clear()
                    line.append(word)
                }
            }
            result.add(line.toString())
        }
        return result
    }
}
