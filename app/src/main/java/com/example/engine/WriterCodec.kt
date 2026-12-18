package com.example.engine

import android.util.Xml
import com.example.BuildConfig
import com.example.model.DocumentFormat
import com.example.model.PageOrientation
import com.example.model.PageSizeOption
import com.example.model.ParagraphKind
import com.example.model.TextAlignOption
import com.example.model.WriterBlock
import com.example.model.WriterCharacterSpan
import com.example.model.WriterDocument
import com.example.model.WriterTextStyle
import org.xmlpull.v1.XmlPullParser
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.nio.charset.StandardCharsets
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

object WriterCodec {

    fun read(file: File, format: DocumentFormat, mediaDir: File? = null): WriterDocument {
        FileInputStream(file).use { input ->
            return read(input, file.nameWithoutExtension, format, mediaDir)
        }
    }

    fun read(input: InputStream, title: String, format: DocumentFormat, mediaDir: File? = null): WriterDocument {
        val bytes = input.readBytes()
        return when (format) {
            DocumentFormat.DOCX, DocumentFormat.DOCM, DocumentFormat.DOTX, DocumentFormat.DOTM -> {
                if (OfficeFormatSniffer.isZipSignature(bytes)) {
                    readDocx(ByteArrayInputStream(bytes), title, mediaDir).copy(format = format)
                } else {
                    LegacyWordDocCodec.read(bytes, title, format, mediaDir)
                }
            }
            DocumentFormat.ODT, DocumentFormat.OTT -> readOdt(ByteArrayInputStream(bytes), title).copy(format = format)
            DocumentFormat.DOC, DocumentFormat.DOT -> LegacyWordDocCodec.read(bytes, title, format, mediaDir)
            DocumentFormat.RTF -> RtfCodec.read(bytes, title, format)
            DocumentFormat.HTML, DocumentFormat.HTM, DocumentFormat.MHT ->
                HtmlMhtAndMarkdownCodec.readHtmlOrMht(bytes, title, format)
            DocumentFormat.MD -> HtmlMhtAndMarkdownCodec.readMarkdown(bytes, title, format)
            DocumentFormat.XML -> HtmlMhtAndMarkdownCodec.readWordOrGenericXml(
                OfficeFormatSniffer.decodeTextSmart(bytes), title, format
            )
            else -> readPlainTextBytes(bytes, title, format)
        }
    }

    fun write(document: WriterDocument, file: File) {
        file.parentFile?.mkdirs()
        FileOutputStream(file).use { output ->
            write(document, output)
        }
    }

    fun write(document: WriterDocument, output: OutputStream) {
        when (document.format) {
            DocumentFormat.DOCX, DocumentFormat.DOCM, DocumentFormat.DOTX, DocumentFormat.DOTM ->
                writeDocx(document, output)
            DocumentFormat.ODT, DocumentFormat.OTT -> writeOdt(document, output)
            DocumentFormat.RTF -> RtfCodec.write(document, output)
            DocumentFormat.HTML, DocumentFormat.HTM -> HtmlMhtAndMarkdownCodec.writeHtml(document, output)
            DocumentFormat.MD -> HtmlMhtAndMarkdownCodec.writeMarkdown(document, output)
            else -> writePlainText(document, output)
        }
    }

    // ==================== PLAIN TEXT ====================

    private fun readPlainTextBytes(bytes: ByteArray, title: String, format: DocumentFormat): WriterDocument {
        val content = OfficeFormatSniffer.decodeTextSmart(bytes)
        val lines = content.split("\n")
        val blocks = lines.map { line ->
            WriterBlock.Paragraph(text = line.trimEnd('\r'))
        }.ifEmpty { listOf(WriterBlock.Paragraph(text = "")) }
        return WriterDocument(title = title, format = format, blocks = blocks)
    }

    private fun writePlainText(document: WriterDocument, output: OutputStream) {
        val sb = StringBuilder()
        document.blocks.forEach { block ->
            when (block) {
                is WriterBlock.Paragraph -> {
                    val prefix = when (block.kind) {
                        ParagraphKind.BULLET -> "• "
                        ParagraphKind.NUMBERED -> "- "
                        else -> ""
                    }
                    sb.append(prefix).append(block.text).append('\n')
                }
                is WriterBlock.Table -> {
                    block.rows.forEach { row ->
                        sb.append(row.joinToString("\t")).append('\n')
                    }
                }
                is WriterBlock.HorizontalRule -> sb.append("----------------------------------------\n")
                is WriterBlock.Image -> {
                    if (block.caption.isNotBlank()) sb.append("[Imagen: ${block.caption}]\n")
                }
            }
        }
        output.write(sb.toString().toByteArray(StandardCharsets.UTF_8))
    }

    // ==================== DOCX (OOXML) ====================

    private fun parseDocxRels(relsBytes: ByteArray?): Map<String, String> {
        if (relsBytes == null) return emptyMap()
        val map = mutableMapOf<String, String>()
        runCatching {
            val parser = Xml.newPullParser()
            parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
            parser.setInput(ByteArrayInputStream(relsBytes), "UTF-8")
            var evt = parser.eventType
            while (evt != XmlPullParser.END_DOCUMENT) {
                if (evt == XmlPullParser.START_TAG && localName(parser.name) == "Relationship") {
                    val id = attrValue(parser, "Id")
                    val target = attrValue(parser, "Target")
                    if (id.isNotEmpty() && target.isNotEmpty()) {
                        map[id] = target
                    }
                }
                evt = parser.next()
            }
        }
        return map
    }

    private fun readDocx(input: InputStream, title: String, mediaDir: File? = null): WriterDocument {
        val entries = readZipEntries(input)
        val docXml = entries["word/document.xml"]
            ?: return WriterDocument(title, DocumentFormat.DOCX, listOf(WriterBlock.Paragraph(text = "")))

        val relsMap = parseDocxRels(entries["word/_rels/document.xml.rels"])
        val resolvedMediaDir = (mediaDir ?: File(System.getProperty("java.io.tmpdir") ?: ".", "nexodesk_media")).apply {
            mkdirs()
        }

        val blocks = mutableListOf<WriterBlock>()
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(ByteArrayInputStream(docXml), "UTF-8")

        var inParagraph = false
        var inParagraphProps = false
        var inRun = false
        var inRunProps = false
        var inTable = false
        var inTableRow = false
        var inTableCell = false
        var currentText = StringBuilder()
        var currentRunText = StringBuilder()
        val currentRunSegments = mutableListOf<Pair<String, WriterTextStyle>>()
        var currentKind = ParagraphKind.NORMAL
        var currentAlign = TextAlignOption.LEFT
        var pBold = false
        var pItalic = false
        var pUnderline = false
        var pStrike = false
        var pColor = "#171C24"
        var pHighlight: String? = null
        var pFontSize = 14f
        var pFontName = "Roboto"
        var rBold = false
        var rItalic = false
        var rUnderline = false
        var rStrike = false
        var rColor: String? = null
        var rHighlight: String? = null
        var rFontSize: Float? = null
        var rFontName: String? = null
        var docPageSize = PageSizeOption.A4
        var docOrientation = PageOrientation.PORTRAIT
        val pendingParagraphImages = mutableListOf<WriterBlock.Image>()

        val currentTableRows = mutableListOf<MutableList<String>>()
        var currentRow = mutableListOf<String>()
        var currentCellText = StringBuilder()

        var eventType = parser.eventType
        while (eventType != XmlPullParser.END_DOCUMENT) {
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    when (localName(parser.name)) {
                        "pgSz" -> {
                            val wTwips = attrValue(parser, "w").toIntOrNull()
                            val hTwips = attrValue(parser, "h").toIntOrNull()
                            val orientAttr = attrValue(parser, "orient").lowercase()
                            if (orientAttr == "landscape" || (wTwips != null && hTwips != null && wTwips > hTwips)) {
                                docOrientation = PageOrientation.LANDSCAPE
                            }
                            if (wTwips != null && hTwips != null) {
                                val shortTwips = minOf(wTwips, hTwips)
                                val longTwips = maxOf(wTwips, hTwips)
                                docPageSize = PageSizeOption.entries.minByOrNull { opt ->
                                    val ow = opt.widthTwips(PageOrientation.PORTRAIT)
                                    val oh = opt.heightTwips(PageOrientation.PORTRAIT)
                                    kotlin.math.abs(ow - shortTwips) + kotlin.math.abs(oh - longTwips)
                                } ?: PageSizeOption.A4
                            }
                        }
                        "tbl" -> {
                            inTable = true
                            currentTableRows.clear()
                        }
                        "tr" -> if (inTable) {
                            inTableRow = true
                            currentRow = mutableListOf()
                        }
                        "tc" -> if (inTableRow) {
                            inTableCell = true
                            currentCellText = StringBuilder()
                        }
                        "p" -> if (!inTableCell) {
                            inParagraph = true
                            inParagraphProps = false
                            currentText = StringBuilder()
                            currentRunSegments.clear()
                            currentKind = ParagraphKind.NORMAL
                            currentAlign = TextAlignOption.LEFT
                            pBold = false
                            pItalic = false
                            pUnderline = false
                            pStrike = false
                            pColor = "#171C24"
                            pHighlight = null
                            pFontSize = 14f
                            pFontName = "Roboto"
                        }
                        "pPr" -> if (inParagraph) inParagraphProps = true
                        "r" -> if (inParagraph && !inTableCell) {
                            inRun = true
                            inRunProps = false
                            currentRunText = StringBuilder()
                            rBold = false
                            rItalic = false
                            rUnderline = false
                            rStrike = false
                            rColor = null
                            rHighlight = null
                            rFontSize = null
                            rFontName = null
                        }
                        "rPr" -> if (inRun || inParagraphProps) inRunProps = true
                        "pStyle" -> if (inParagraph) {
                            val v = attrValue(parser, "val").lowercase()
                            currentKind = when {
                                v.contains("heading1") || v.contains("titulo1") || v == "1" -> ParagraphKind.HEADING_1
                                v.contains("heading2") || v.contains("titulo2") || v == "2" -> ParagraphKind.HEADING_2
                                v.contains("heading3") || v.contains("titulo3") || v == "3" -> ParagraphKind.HEADING_3
                                v.contains("quote") || v.contains("cita") -> ParagraphKind.QUOTE
                                v.contains("code") || v.contains("codigo") -> ParagraphKind.CODE
                                v.contains("listbullet") -> ParagraphKind.BULLET
                                v.contains("listnumber") -> ParagraphKind.NUMBERED
                                else -> currentKind
                            }
                            pFontSize = currentKind.defaultFontSizeSp
                        }
                        "numPr" -> if (inParagraph && currentKind == ParagraphKind.NORMAL) {
                            currentKind = ParagraphKind.BULLET
                        }
                        "jc" -> if (inParagraph) {
                            currentAlign = when (attrValue(parser, "val").lowercase()) {
                                "center" -> TextAlignOption.CENTER
                                "right", "end" -> TextAlignOption.RIGHT
                                "both", "justify" -> TextAlignOption.JUSTIFY
                                else -> TextAlignOption.LEFT
                            }
                        }
                        "rFonts" -> if (inParagraph) {
                            val fontVal = attrValue(parser, "ascii").ifEmpty { attrValue(parser, "hAnsi") }
                            if (fontVal.isNotBlank()) {
                                if (inRun && !inParagraphProps) rFontName = fontVal else pFontName = fontVal
                            }
                        }
                        "b" -> if (inParagraph && attrValue(parser, "val") != "0" && attrValue(parser, "val") != "false") {
                            if (inRun && !inParagraphProps) rBold = true else pBold = true
                        }
                        "i" -> if (inParagraph && attrValue(parser, "val") != "0" && attrValue(parser, "val") != "false") {
                            if (inRun && !inParagraphProps) rItalic = true else pItalic = true
                        }
                        "u" -> if (inParagraph && attrValue(parser, "val") != "none") {
                            if (inRun && !inParagraphProps) rUnderline = true else pUnderline = true
                        }
                        "strike" -> if (inParagraph && attrValue(parser, "val") != "0" && attrValue(parser, "val") != "false") {
                            if (inRun && !inParagraphProps) rStrike = true else pStrike = true
                        }
                        "color" -> if (inParagraph) {
                            val hex = attrValue(parser, "val")
                            if (hex.length == 6 && hex != "auto") {
                                if (inRun && !inParagraphProps) rColor = "#$hex" else pColor = "#$hex"
                            }
                        }
                        "highlight" -> if (inParagraph) {
                            val rawH = attrValue(parser, "val").lowercase()
                            val mappedHex = when (rawH) {
                                "yellow" -> "#FEF08A"
                                "green" -> "#BBF7D0"
                                "cyan", "blue" -> "#BFDBFE"
                                "magenta", "pink" -> "#FBCFE8"
                                else -> if (rawH.startsWith("#")) rawH else null
                            }
                            if (mappedHex != null) {
                                if (inRun && !inParagraphProps) rHighlight = mappedHex else pHighlight = mappedHex
                            }
                        }
                        "sz" -> if (inParagraph) {
                            val halfPts = attrValue(parser, "val").toFloatOrNull()
                            if (halfPts != null && halfPts > 0f) {
                                val sz = (halfPts / 2f).coerceIn(8f, 48f)
                                if (inRun && !inParagraphProps) rFontSize = sz else pFontSize = sz
                            }
                        }
                        "t" -> {
                            val textVal = parser.nextText()
                            if (inTableCell) {
                                currentCellText.append(textVal)
                            } else if (inRun) {
                                currentRunText.append(textVal)
                                currentText.append(textVal)
                            } else if (inParagraph) {
                                currentText.append(textVal)
                            }
                        }
                        "br" -> {
                            if (attrValue(parser, "type").equals("page", ignoreCase = true)) {
                                blocks.add(WriterBlock.HorizontalRule())
                            } else if (inRun) {
                                currentRunText.append('\n')
                                currentText.append('\n')
                            } else if (inParagraph) {
                                currentText.append('\n')
                            }
                        }
                        "blip" -> if (inParagraph && !inTableCell) {
                            val embedId = attrValue(parser, "embed")
                            val relTarget = relsMap[embedId]
                            if (!relTarget.isNullOrEmpty()) {
                                val normalizedPath = if (relTarget.startsWith("word/")) relTarget else "word/${relTarget.removePrefix("/")}"
                                val imgBytes = entries[normalizedPath]
                                if (imgBytes != null && imgBytes.isNotEmpty()) {
                                    val ext = normalizedPath.substringAfterLast('.', "png")
                                    val outFile = File(resolvedMediaDir, "docx_${java.util.UUID.randomUUID().toString().take(8)}.$ext")
                                    runCatching {
                                        FileOutputStream(outFile).use { it.write(imgBytes) }
                                        val opts = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
                                        android.graphics.BitmapFactory.decodeFile(outFile.absolutePath, opts)
                                        pendingParagraphImages.add(
                                            WriterBlock.Image(
                                                imagePath = outFile.absolutePath,
                                                widthPx = opts.outWidth.coerceAtLeast(0),
                                                heightPx = opts.outHeight.coerceAtLeast(0)
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    when (localName(parser.name)) {
                        "rPr" -> inRunProps = false
                        "pPr" -> inParagraphProps = false
                        "r" -> if (inRun && !inTableCell) {
                            inRun = false
                            val runStr = currentRunText.toString()
                            if (runStr.isNotEmpty()) {
                                val resolvedStyle = WriterTextStyle(
                                    bold = rBold || pBold || currentKind == ParagraphKind.HEADING_1 || currentKind == ParagraphKind.HEADING_2,
                                    italic = rItalic || pItalic || currentKind == ParagraphKind.QUOTE,
                                    underline = rUnderline || pUnderline,
                                    strikethrough = rStrike || pStrike,
                                    fontSizeSp = rFontSize ?: pFontSize,
                                    fontFamilyName = rFontName ?: pFontName,
                                    textColorHex = rColor ?: pColor,
                                    highlightColorHex = rHighlight ?: pHighlight,
                                    align = currentAlign
                                )
                                currentRunSegments.add(runStr to resolvedStyle)
                            }
                        }
                        "p" -> if (inParagraph && !inTableCell) {
                            inParagraph = false
                            val str = currentText.toString()
                            if (str.isNotEmpty() || pendingParagraphImages.isEmpty()) {
                                if (str == "---") {
                                    blocks.add(WriterBlock.HorizontalRule())
                                } else {
                                    val firstStyle = currentRunSegments.firstOrNull()?.second ?: WriterTextStyle(
                                        bold = pBold || currentKind == ParagraphKind.HEADING_1 || currentKind == ParagraphKind.HEADING_2,
                                        italic = pItalic || currentKind == ParagraphKind.QUOTE,
                                        underline = pUnderline,
                                        strikethrough = pStrike,
                                        fontSizeSp = pFontSize,
                                        fontFamilyName = pFontName,
                                        textColorHex = pColor,
                                        highlightColorHex = pHighlight,
                                        align = currentAlign
                                    )
                                    val spans = mutableListOf<WriterCharacterSpan>()
                                    var posAcc = 0
                                    currentRunSegments.forEach { (segStr, segStyle) ->
                                        val segEnd = posAcc + segStr.length
                                        if (segStyle != firstStyle && segEnd > posAcc) {
                                            spans.add(WriterCharacterSpan(posAcc, segEnd, segStyle))
                                        }
                                        posAcc = segEnd
                                    }
                                    blocks.add(
                                        WriterBlock.Paragraph(
                                            text = str,
                                            kind = currentKind,
                                            style = firstStyle,
                                            spans = WriterTextAndTableEngine.normalizeSpans(str.length, firstStyle, spans)
                                        )
                                    )
                                }
                            }
                            if (pendingParagraphImages.isNotEmpty()) {
                                blocks.addAll(pendingParagraphImages)
                                pendingParagraphImages.clear()
                            }
                        }
                        "tc" -> if (inTableCell) {
                            inTableCell = false
                            currentRow.add(currentCellText.toString().trim())
                        }
                        "tr" -> if (inTableRow) {
                            inTableRow = false
                            if (currentRow.isNotEmpty()) currentTableRows.add(currentRow)
                        }
                        "tbl" -> if (inTable) {
                            inTable = false
                            if (currentTableRows.isNotEmpty()) {
                                val maxCols = currentTableRows.maxOf { it.size }.coerceAtLeast(1)
                                val normalized = currentTableRows.map { row ->
                                    if (row.size < maxCols) row + List(maxCols - row.size) { "" } else row
                                }
                                blocks.add(WriterBlock.Table(rows = normalized))
                            }
                        }
                    }
                }
            }
            eventType = parser.next()
        }

        return WriterDocument(
            title = title,
            format = DocumentFormat.DOCX,
            blocks = blocks.ifEmpty { listOf(WriterBlock.Paragraph(text = "")) },
            orientation = docOrientation,
            pageSize = docPageSize
        )
    }

    private data class EmbeddedMediaEntry(
        val rId: String,
        val zipPath: String,
        val targetPath: String,
        val bytes: ByteArray
    )

    private fun writeDocx(document: WriterDocument, output: OutputStream) {
        val bodyXml = StringBuilder()
        val mediaEntries = mutableListOf<EmbeddedMediaEntry>()
        var numberedCounter = 1
        var nextImageIndex = 1

        document.blocks.forEach { block ->
            when (block) {
                is WriterBlock.Paragraph -> {
                    val styleId = when (block.kind) {
                        ParagraphKind.HEADING_1 -> "Heading1"
                        ParagraphKind.HEADING_2 -> "Heading2"
                        ParagraphKind.HEADING_3 -> "Heading3"
                        ParagraphKind.QUOTE -> "Quote"
                        ParagraphKind.CODE -> "Code"
                        ParagraphKind.BULLET -> "ListBullet"
                        ParagraphKind.NUMBERED -> "ListNumber"
                        ParagraphKind.NORMAL -> null
                    }
                    val jc = when (block.style.align) {
                        TextAlignOption.LEFT -> "left"
                        TextAlignOption.CENTER -> "center"
                        TextAlignOption.RIGHT -> "right"
                        TextAlignOption.JUSTIFY -> "both"
                    }
                    val prefix = when (block.kind) {
                        ParagraphKind.BULLET -> "• "
                        ParagraphKind.NUMBERED -> "${numberedCounter++}. "
                        else -> { numberedCounter = 1; "" }
                    }
                    fun appendRunPropsXml(st: WriterTextStyle) {
                        val colorHex = st.textColorHex.removePrefix("#").take(6).ifEmpty { "171C24" }
                        val halfPts = (st.fontSizeSp * 2).toInt().coerceIn(16, 96)
                        bodyXml.append("<w:rPr>")
                        bodyXml.append("<w:rFonts w:ascii=\"${escapeXml(st.fontFamilyName)}\" w:hAnsi=\"${escapeXml(st.fontFamilyName)}\"/>")
                        if (st.bold) bodyXml.append("<w:b/>")
                        if (st.italic) bodyXml.append("<w:i/>")
                        if (st.underline) bodyXml.append("<w:u w:val=\"single\"/>")
                        if (st.strikethrough) bodyXml.append("<w:strike/>")
                        bodyXml.append("<w:color w:val=\"$colorHex\"/>")
                        st.highlightColorHex?.let { hl ->
                            val hlVal = when (hl.uppercase()) {
                                "#FEF08A" -> "yellow"
                                "#BBF7D0" -> "green"
                                "#BFDBFE" -> "cyan"
                                "#FBCFE8" -> "magenta"
                                else -> "yellow"
                            }
                            bodyXml.append("<w:highlight w:val=\"$hlVal\"/>")
                        }
                        bodyXml.append("<w:sz w:val=\"$halfPts\"/>")
                        bodyXml.append("</w:rPr>")
                    }
                    bodyXml.append("<w:p><w:pPr>")
                    if (styleId != null) bodyXml.append("<w:pStyle w:val=\"$styleId\"/>")
                    bodyXml.append("<w:jc w:val=\"$jc\"/>")
                    bodyXml.append("</w:pPr>")
                    if (prefix.isNotEmpty()) {
                        bodyXml.append("<w:r>")
                        appendRunPropsXml(block.style)
                        bodyXml.append("<w:t xml:space=\"preserve\">${escapeXml(prefix)}</w:t></w:r>")
                    }
                    val runs = WriterTextAndTableEngine.resolveContinuousRuns(block)
                    if (runs.isEmpty()) {
                        bodyXml.append("<w:r>")
                        appendRunPropsXml(block.style)
                        bodyXml.append("<w:t xml:space=\"preserve\"></w:t></w:r>")
                    } else {
                        runs.forEach { run ->
                            bodyXml.append("<w:r>")
                            appendRunPropsXml(run.style)
                            bodyXml.append("<w:t xml:space=\"preserve\">${escapeXml(block.text.substring(run.start, run.end))}</w:t></w:r>")
                        }
                    }
                    bodyXml.append("</w:p>")
                }
                is WriterBlock.Table -> {
                    numberedCounter = 1
                    bodyXml.append("<w:tbl><w:tblPr><w:tblBorders>")
                    bodyXml.append("<w:top w:val=\"single\" w:sz=\"4\" w:space=\"0\" w:color=\"B8C0CC\"/>")
                    bodyXml.append("<w:left w:val=\"single\" w:sz=\"4\" w:space=\"0\" w:color=\"B8C0CC\"/>")
                    bodyXml.append("<w:bottom w:val=\"single\" w:sz=\"4\" w:space=\"0\" w:color=\"B8C0CC\"/>")
                    bodyXml.append("<w:right w:val=\"single\" w:sz=\"4\" w:space=\"0\" w:color=\"B8C0CC\"/>")
                    bodyXml.append("<w:insideH w:val=\"single\" w:sz=\"4\" w:space=\"0\" w:color=\"D5DBE3\"/>")
                    bodyXml.append("<w:insideV w:val=\"single\" w:sz=\"4\" w:space=\"0\" w:color=\"D5DBE3\"/>")
                    bodyXml.append("</w:tblBorders></w:tblPr>")
                    block.rows.forEachIndexed { rowIdx, row ->
                        bodyXml.append("<w:tr>")
                        row.forEach { cell ->
                            bodyXml.append("<w:tc><w:p><w:r>")
                            if (rowIdx == 0 && block.hasHeaderRow) {
                                bodyXml.append("<w:rPr><w:b/></w:rPr>")
                            }
                            bodyXml.append("<w:t xml:space=\"preserve\">${escapeXml(cell)}</w:t></w:r></w:p></w:tc>")
                        }
                        bodyXml.append("</w:tr>")
                    }
                    bodyXml.append("</w:tbl>")
                }
                is WriterBlock.HorizontalRule -> {
                    numberedCounter = 1
                    bodyXml.append("<w:p><w:r><w:br w:type=\"page\"/></w:r></w:p>")
                }
                is WriterBlock.Image -> {
                    numberedCounter = 1
                    val imgFile = File(block.imagePath)
                    if (imgFile.exists() && imgFile.length() > 0L) {
                        val imgBytes = runCatching { imgFile.readBytes() }.getOrNull()
                        if (imgBytes != null && imgBytes.isNotEmpty()) {
                            val idx = nextImageIndex++
                            val ext = imgFile.extension.lowercase().takeIf { it in listOf("png", "jpg", "jpeg") } ?: "png"
                            val rId = "rId${idx + 1}"
                            val targetPath = "media/image$idx.$ext"
                            mediaEntries.add(EmbeddedMediaEntry(rId, "word/$targetPath", targetPath, imgBytes))

                            val wPx = if (block.widthPx > 0) block.widthPx else 800
                            val hPx = if (block.heightPx > 0) block.heightPx else 480
                            val cx = (wPx.toLong() * 9525L).coerceIn(1_400_000L, 5_400_000L)
                            val cy = ((cx * hPx.toLong()) / wPx.toLong().coerceAtLeast(1L)).coerceIn(600_000L, 6_600_000L)

                            bodyXml.append(
                                """<w:p><w:pPr><w:jc w:val="center"/></w:pPr><w:r><w:drawing>""" +
                                    """<wp:inline distT="0" distB="0" distL="0" distR="0">""" +
                                    """<wp:extent cx="$cx" cy="$cy"/>""" +
                                    """<wp:docPr id="$idx" name="Imagen $idx"/>""" +
                                    """<a:graphic><a:graphicData uri="http://schemas.openxmlformats.org/drawingml/2006/picture">""" +
                                    """<pic:pic><pic:nvPicPr><pic:cNvPr id="$idx" name="image$idx.$ext"/><pic:cNvPicPr/></pic:nvPicPr>""" +
                                    """<pic:blipFill><a:blip r:embed="$rId"/><a:stretch><a:fillRect/></a:stretch></pic:blipFill>""" +
                                    """<pic:spPr><a:xfrm><a:off x="0" y="0"/><a:ext cx="$cx" cy="$cy"/></a:xfrm>""" +
                                    """<a:prstGeom prst="rect"><a:avLst/></a:prstGeom></pic:spPr>""" +
                                    """</pic:pic></a:graphicData></a:graphic></wp:inline></w:drawing></w:r></w:p>"""
                            )
                            if (block.caption.isNotBlank()) {
                                bodyXml.append(
                                    """<w:p><w:pPr><w:jc w:val="center"/></w:pPr><w:r><w:rPr><w:i/><w:color w:val="515B6B"/><w:sz w:val="20"/></w:rPr>""" +
                                        """<w:t xml:space="preserve">${escapeXml(block.caption)}</w:t></w:r></w:p>"""
                                )
                            }
                        }
                    }
                }
            }
        }

    val pgW = document.pageSize.widthTwips(document.orientation)
    val pgH = document.pageSize.heightTwips(document.orientation)
    val orientAttr = if (document.orientation == PageOrientation.LANDSCAPE) " w:orient=\"landscape\"" else ""
    val marginTwips = (WriterPaginator.marginPtFromDp(document.pageMarginDp) * 20).toInt().coerceIn(400, 2880)
    val documentXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main"
  xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"
  xmlns:wp="http://schemas.openxmlformats.org/drawingml/2006/wordprocessingDrawing"
  xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main"
  xmlns:pic="http://schemas.openxmlformats.org/drawingml/2006/picture">
  <w:body>
    $bodyXml
    <w:sectPr><w:pgSz w:w="$pgW" w:h="$pgH"$orientAttr/><w:pgMar w:top="$marginTwips" w:right="$marginTwips" w:bottom="$marginTwips" w:left="$marginTwips"/></w:sectPr>
  </w:body>
</w:document>"""

        val contentTypes = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Default Extension="png" ContentType="image/png"/>
  <Default Extension="jpg" ContentType="image/jpeg"/>
  <Default Extension="jpeg" ContentType="image/jpeg"/>
  <Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>
  <Override PartName="/word/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.styles+xml"/>
</Types>"""

        val rels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/>
</Relationships>"""

        val extraImageRels = mediaEntries.joinToString("\n  ") { m ->
            """<Relationship Id="${m.rId}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/image" Target="${m.targetPath}"/>"""
        }

        val docRels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
  $extraImageRels
</Relationships>"""

        val stylesXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:styles xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
  <w:style w:type="paragraph" w:styleId="Heading1"><w:name w:val="Heading 1"/><w:rPr><w:b/><w:sz w:val="48"/></w:rPr></w:style>
  <w:style w:type="paragraph" w:styleId="Heading2"><w:name w:val="Heading 2"/><w:rPr><w:b/><w:sz w:val="38"/></w:rPr></w:style>
  <w:style w:type="paragraph" w:styleId="Heading3"><w:name w:val="Heading 3"/><w:rPr><w:b/><w:sz w:val="32"/></w:rPr></w:style>
</w:styles>"""

        ZipOutputStream(output).use { zos ->
            putZipEntry(zos, "[Content_Types].xml", contentTypes)
            putZipEntry(zos, "_rels/.rels", rels)
            putZipEntry(zos, "word/_rels/document.xml.rels", docRels)
            putZipEntry(zos, "word/styles.xml", stylesXml)
            putZipEntry(zos, "word/document.xml", documentXml)
            mediaEntries.forEach { m ->
                zos.putNextEntry(ZipEntry(m.zipPath))
                zos.write(m.bytes)
                zos.closeEntry()
            }
        }
    }

    // ==================== ODT (OpenDocument Text) ====================

    private fun readOdt(input: InputStream, title: String): WriterDocument {
        val entries = readZipEntries(input)
        val contentXml = entries["content.xml"]
            ?: return WriterDocument(title, DocumentFormat.ODT, listOf(WriterBlock.Paragraph(text = "")))

        val blocks = mutableListOf<WriterBlock>()
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(ByteArrayInputStream(contentXml), "UTF-8")

        val stylesMap = mutableMapOf<String, WriterTextStyle>()
        var currentStyleName: String? = null
        var currentStyleBuilder = WriterTextStyle()

        var inBody = false
        var inTable = false
        var inTableRow = false
        var inTableCell = false
        var inList = false
        var inParagraph = false

        var currentText = StringBuilder()
        var currentKind = ParagraphKind.NORMAL
        var currentParagraphStyle = WriterTextStyle()
        val currentTableRows = mutableListOf<MutableList<String>>()
        var currentRow = mutableListOf<String>()
        var currentCellText = StringBuilder()

        var eventType = parser.eventType
        while (eventType != XmlPullParser.END_DOCUMENT) {
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    val tag = localName(parser.name)
                    when (tag) {
                        "style" -> {
                            currentStyleName = attrValue(parser, "name")
                            currentStyleBuilder = WriterTextStyle()
                        }
                        "paragraph-properties" -> if (currentStyleName != null) {
                            val align = when (attrValue(parser, "text-align").lowercase()) {
                                "center" -> TextAlignOption.CENTER
                                "end", "right" -> TextAlignOption.RIGHT
                                "justify" -> TextAlignOption.JUSTIFY
                                else -> TextAlignOption.LEFT
                            }
                            currentStyleBuilder = currentStyleBuilder.copy(align = align)
                        }
                        "text-properties" -> if (currentStyleName != null) {
                            val bold = attrValue(parser, "font-weight").equals("bold", ignoreCase = true)
                            val italic = attrValue(parser, "font-style").equals("italic", ignoreCase = true)
                            val underline = attrValue(parser, "text-underline-style").let { it.isNotEmpty() && it != "none" }
                            val strike = attrValue(parser, "text-line-through-style").let { it.isNotEmpty() && it != "none" }
                            val color = attrValue(parser, "color").takeIf { it.startsWith("#") } ?: currentStyleBuilder.textColorHex
                            val sizePt = attrValue(parser, "font-size").removeSuffix("pt").toFloatOrNull()
                            currentStyleBuilder = currentStyleBuilder.copy(
                                bold = bold || currentStyleBuilder.bold,
                                italic = italic || currentStyleBuilder.italic,
                                underline = underline || currentStyleBuilder.underline,
                                strikethrough = strike || currentStyleBuilder.strikethrough,
                                textColorHex = color,
                                fontSizeSp = sizePt?.coerceIn(10f, 36f) ?: currentStyleBuilder.fontSizeSp
                            )
                        }
                        "text" -> if (parser.name == "office:text") inBody = true
                        "table" -> if (inBody) {
                            inTable = true
                            currentTableRows.clear()
                        }
                        "table-row" -> if (inTable) {
                            inTableRow = true
                            currentRow = mutableListOf()
                        }
                        "table-cell" -> if (inTableRow) {
                            inTableCell = true
                            currentCellText = StringBuilder()
                        }
                        "list" -> if (inBody && !inTable) inList = true
                        "h" -> if (inBody && !inTableCell) {
                            inParagraph = true
                            currentText = StringBuilder()
                            val level = attrValue(parser, "outline-level").toIntOrNull() ?: 1
                            currentKind = when (level) {
                                1 -> ParagraphKind.HEADING_1
                                2 -> ParagraphKind.HEADING_2
                                else -> ParagraphKind.HEADING_3
                            }
                            val styleName = attrValue(parser, "style-name")
                            currentParagraphStyle = (stylesMap[styleName] ?: WriterTextStyle()).copy(
                                bold = true,
                                fontSizeSp = currentKind.defaultFontSizeSp
                            )
                        }
                        "p" -> if (inBody && !inTableCell) {
                            inParagraph = true
                            currentText = StringBuilder()
                            val styleName = attrValue(parser, "style-name")
                            currentKind = when {
                                inList -> ParagraphKind.BULLET
                                styleName.contains("Quote", ignoreCase = true) -> ParagraphKind.QUOTE
                                styleName.contains("Code", ignoreCase = true) -> ParagraphKind.CODE
                                styleName.contains("Number", ignoreCase = true) -> ParagraphKind.NUMBERED
                                else -> ParagraphKind.NORMAL
                            }
                            currentParagraphStyle = stylesMap[styleName] ?: WriterTextStyle(
                                italic = currentKind == ParagraphKind.QUOTE,
                                fontFamilyName = if (currentKind == ParagraphKind.CODE) "Monospace" else "Inter",
                                fontSizeSp = currentKind.defaultFontSizeSp
                            )
                        }
                        "s" -> {
                            val count = attrValue(parser, "c").toIntOrNull() ?: 1
                            val spaces = " ".repeat(count)
                            if (inTableCell) currentCellText.append(spaces) else if (inParagraph) currentText.append(spaces)
                        }
                        "tab" -> {
                            if (inTableCell) currentCellText.append(" ") else if (inParagraph) currentText.append("    ")
                        }
                        "line-break" -> {
                            if (inParagraph) currentText.append('\n')
                        }
                    }
                }
                XmlPullParser.TEXT -> {
                    val txt = parser.text ?: ""
                    if (inTableCell) {
                        currentCellText.append(txt)
                    } else if (inParagraph) {
                        currentText.append(txt)
                    }
                }
                XmlPullParser.END_TAG -> {
                    when (localName(parser.name)) {
                        "style" -> {
                            currentStyleName?.let { stylesMap[it] = currentStyleBuilder }
                            currentStyleName = null
                        }
                        "h", "p" -> if (inParagraph && !inTableCell) {
                            inParagraph = false
                            val str = currentText.toString()
                            if (str == "---") {
                                blocks.add(WriterBlock.HorizontalRule())
                            } else {
                                blocks.add(
                                    WriterBlock.Paragraph(
                                        text = str,
                                        kind = currentKind,
                                        style = currentParagraphStyle
                                    )
                                )
                            }
                        }
                        "list" -> inList = false
                        "table-cell" -> if (inTableCell) {
                            inTableCell = false
                            currentRow.add(currentCellText.toString().trim())
                        }
                        "table-row" -> if (inTableRow) {
                            inTableRow = false
                            if (currentRow.isNotEmpty()) currentTableRows.add(currentRow)
                        }
                        "table" -> if (inTable) {
                            inTable = false
                            if (currentTableRows.isNotEmpty()) {
                                val maxCols = currentTableRows.maxOf { it.size }.coerceAtLeast(1)
                                val normalized = currentTableRows.map { row ->
                                    if (row.size < maxCols) row + List(maxCols - row.size) { "" } else row
                                }
                                blocks.add(WriterBlock.Table(rows = normalized))
                            }
                        }
                    }
                }
            }
            eventType = parser.next()
        }

        return WriterDocument(
            title = title,
            format = DocumentFormat.ODT,
            blocks = blocks.ifEmpty { listOf(WriterBlock.Paragraph(text = "")) }
        )
    }

    private fun writeOdt(document: WriterDocument, output: OutputStream) {
        val autoStyles = StringBuilder()
        val bodyXml = StringBuilder()

        document.blocks.forEachIndexed { idx, block ->
            when (block) {
                is WriterBlock.Paragraph -> {
                    val styleName = when (block.kind) {
                        ParagraphKind.QUOTE -> "P_Quote_$idx"
                        ParagraphKind.CODE -> "P_Code_$idx"
                        ParagraphKind.NUMBERED -> "P_Number_$idx"
                        else -> "P_$idx"
                    }
                    val align = when (block.style.align) {
                        TextAlignOption.LEFT -> "start"
                        TextAlignOption.CENTER -> "center"
                        TextAlignOption.RIGHT -> "end"
                        TextAlignOption.JUSTIFY -> "justify"
                    }
                    autoStyles.append("<style:style style:name=\"$styleName\" style:family=\"paragraph\">")
                    autoStyles.append("<style:paragraph-properties fo:text-align=\"$align\"/>")
                    autoStyles.append("<style:text-properties ")
                    if (block.style.bold) autoStyles.append("fo:font-weight=\"bold\" ")
                    if (block.style.italic) autoStyles.append("fo:font-style=\"italic\" ")
                    if (block.style.underline) autoStyles.append("style:text-underline-style=\"solid\" ")
                    if (block.style.strikethrough) autoStyles.append("style:text-line-through-style=\"solid\" ")
                    autoStyles.append("fo:color=\"${block.style.textColorHex}\" fo:font-size=\"${block.style.fontSizeSp}pt\"/>")
                    autoStyles.append("</style:style>")

                    when (block.kind) {
                        ParagraphKind.HEADING_1 -> bodyXml.append("<text:h text:style-name=\"$styleName\" text:outline-level=\"1\">${escapeXml(block.text)}</text:h>")
                        ParagraphKind.HEADING_2 -> bodyXml.append("<text:h text:style-name=\"$styleName\" text:outline-level=\"2\">${escapeXml(block.text)}</text:h>")
                        ParagraphKind.HEADING_3 -> bodyXml.append("<text:h text:style-name=\"$styleName\" text:outline-level=\"3\">${escapeXml(block.text)}</text:h>")
                        ParagraphKind.BULLET -> bodyXml.append("<text:list><text:list-item><text:p text:style-name=\"$styleName\">${escapeXml(block.text)}</text:p></text:list-item></text:list>")
                        else -> bodyXml.append("<text:p text:style-name=\"$styleName\">${escapeXml(block.text)}</text:p>")
                    }
                }
                is WriterBlock.Table -> {
                    bodyXml.append("<table:table table:name=\"Tabla$idx\">")
                    val colCount = block.rows.maxOfOrNull { it.size } ?: 1
                    repeat(colCount) { bodyXml.append("<table:table-column/>") }
                    block.rows.forEach { row ->
                        bodyXml.append("<table:table-row>")
                        row.forEach { cell ->
                            bodyXml.append("<table:table-cell office:value-type=\"string\"><text:p>${escapeXml(cell)}</text:p></table:table-cell>")
                        }
                        bodyXml.append("</table:table-row>")
                    }
                    bodyXml.append("</table:table>")
                }
                is WriterBlock.HorizontalRule -> {
                    bodyXml.append("<text:p>---</text:p>")
                }
                is WriterBlock.Image -> {
                    val captionText = block.caption.ifBlank { "[Imagen adjunta]" }
                    bodyXml.append("<text:p>${escapeXml(captionText)}</text:p>")
                }
            }
        }

        val contentXml = """<?xml version="1.0" encoding="UTF-8"?>
<office:document-content xmlns:office="urn:oasis:names:tc:opendocument:xmlns:office:1.0"
  xmlns:style="urn:oasis:names:tc:opendocument:xmlns:style:1.0"
  xmlns:text="urn:oasis:names:tc:opendocument:xmlns:text:1.0"
  xmlns:table="urn:oasis:names:tc:opendocument:xmlns:table:1.0"
  xmlns:fo="urn:oasis:names:tc:opendocument:xmlns:xsl-fo-compatible:1.0"
  office:version="1.3">
  <office:automatic-styles>$autoStyles</office:automatic-styles>
  <office:body><office:text>$bodyXml</office:text></office:body>
</office:document-content>"""

        val manifestXml = """<?xml version="1.0" encoding="UTF-8"?>
<manifest:manifest xmlns:manifest="urn:oasis:names:tc:opendocument:xmlns:manifest:1.0" manifest:version="1.3">
  <manifest:file-entry manifest:full-path="/" manifest:media-type="application/vnd.oasis.opendocument.text"/>
  <manifest:file-entry manifest:full-path="content.xml" manifest:media-type="text/xml"/>
  <manifest:file-entry manifest:full-path="meta.xml" manifest:media-type="text/xml"/>
</manifest:manifest>"""

        val metaXml = """<?xml version="1.0" encoding="UTF-8"?>
<office:document-meta xmlns:office="urn:oasis:names:tc:opendocument:xmlns:office:1.0"
  xmlns:dc="http://purl.org/dc/elements/1.1/"
  xmlns:meta="urn:oasis:names:tc:opendocument:xmlns:meta:1.0" office:version="1.3">
  <office:meta>
    <meta:generator>NexoDesk/${BuildConfig.VERSION_NAME} (Android)</meta:generator>
    <dc:creator>${escapeXml(document.author)}</dc:creator>
    <dc:title>${escapeXml(document.title)}</dc:title>
  </office:meta>
</office:document-meta>"""

        ZipOutputStream(output).use { zos ->
            putStoredMimetype(zos, DocumentFormat.ODT.mimeType)
            putZipEntry(zos, "META-INF/manifest.xml", manifestXml)
            putZipEntry(zos, "meta.xml", metaXml)
            putZipEntry(zos, "content.xml", contentXml)
        }
    }

    // ==================== SHARED ZIP/XML HELPERS ====================

    internal fun readZipEntries(input: InputStream): Map<String, ByteArray> {
        val result = mutableMapOf<String, ByteArray>()
        ZipInputStream(input).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    val baos = ByteArrayOutputStream()
                    val buffer = ByteArray(4096)
                    var len = zis.read(buffer)
                    while (len > 0) {
                        baos.write(buffer, 0, len)
                        len = zis.read(buffer)
                    }
                    result[entry.name.replace('\\', '/')] = baos.toByteArray()
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        return result
    }

    internal fun putStoredMimetype(zos: ZipOutputStream, mimeType: String) {
        val bytes = mimeType.toByteArray(StandardCharsets.UTF_8)
        val entry = ZipEntry("mimetype").apply {
            method = ZipEntry.STORED
            size = bytes.size.toLong()
            compressedSize = bytes.size.toLong()
            val crc = CRC32()
            crc.update(bytes)
            this.crc = crc.value
        }
        zos.putNextEntry(entry)
        zos.write(bytes)
        zos.closeEntry()
    }

    internal fun putZipEntry(zos: ZipOutputStream, path: String, content: String) {
        val entry = ZipEntry(path)
        zos.putNextEntry(entry)
        zos.write(content.toByteArray(StandardCharsets.UTF_8))
        zos.closeEntry()
    }

    internal fun escapeXml(text: String): String = buildString(text.length) {
        for (ch in text) {
            when (ch) {
                '&' -> append("&amp;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                '"' -> append("&quot;")
                '\'' -> append("&apos;")
                else -> append(ch)
            }
        }
    }

    internal fun localName(rawName: String?): String {
        if (rawName == null) return ""
        val idx = rawName.indexOf(':')
        return if (idx >= 0) rawName.substring(idx + 1) else rawName
    }

    internal fun attrValue(parser: XmlPullParser, localAttr: String): String {
        for (i in 0 until parser.attributeCount) {
            if (localName(parser.getAttributeName(i)) == localAttr) {
                return parser.getAttributeValue(i) ?: ""
            }
        }
        return ""
    }
}
