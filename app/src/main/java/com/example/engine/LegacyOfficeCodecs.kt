package com.example.engine

import android.util.Base64
import android.util.Xml
import com.example.model.CalcCell
import com.example.model.CalcSheet
import com.example.model.CalcWorkbook
import com.example.model.CellCoord
import com.example.model.CellNumberFormat
import com.example.model.CellStyle
import com.example.model.DocumentFormat
import com.example.model.EsFormat
import com.example.model.ImpressPresentation
import com.example.model.ParagraphKind
import com.example.model.SlideElement
import com.example.model.SlideElementKind
import com.example.model.SlideItem
import com.example.model.SlideLayoutType
import com.example.model.TextAlignOption
import com.example.model.WriterBlock
import com.example.model.WriterCharacterSpan
import com.example.model.WriterDocument
import com.example.model.WriterTextStyle
import org.xmlpull.v1.XmlPullParser
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.OutputStream
import java.nio.charset.Charset
import java.nio.charset.StandardCharsets
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.roundToLong

// ==================== WORD CLÁSICO (.DOC / .DOT) ====================

object LegacyWordDocCodec {

    fun read(
        bytes: ByteArray,
        title: String,
        format: DocumentFormat,
        mediaDir: java.io.File? = null
    ): WriterDocument {
        // Autodetectar por contenido real por si un .doc es en realidad DOCX, RTF, HTML, MHT o XML
        if (OfficeFormatSniffer.isZipSignature(bytes)) {
            return WriterCodec.read(ByteArrayInputStream(bytes), title, DocumentFormat.DOCX, mediaDir)
                .copy(format = format)
        }
        val head = OfficeFormatSniffer.decodeTextSmart(bytes.copyOfRange(0, minOf(bytes.size, 2048))).trimStart()
        val headLower = head.lowercase()
        when {
            headLower.startsWith("{\\rtf") ->
                return RtfCodec.read(bytes, title, format)
            headLower.startsWith("mime-version:") || headLower.startsWith("<!doctype html") || headLower.startsWith("<html") ->
                return HtmlMhtAndMarkdownCodec.readHtmlOrMht(bytes, title, format)
            headLower.startsWith("<?xml") || headLower.startsWith("<w:worddocument") || headLower.startsWith("<worddocument") ->
                return HtmlMhtAndMarkdownCodec.readWordOrGenericXml(OfficeFormatSniffer.decodeTextSmart(bytes), title, format)
        }

        val ole = Ole2CompoundReader.parse(bytes)
        if (ole != null) {
            val wordDoc = ole.readStream("WordDocument")
            if (wordDoc != null && wordDoc.size >= 68) {
                val flags = Ole2CompoundReader.u16(wordDoc, 0x0A)
                val fEncrypted = (flags and 0x0100) != 0
                if (fEncrypted) {
                    return WriterDocument(
                        title = title,
                        format = format,
                        blocks = listOf(
                            WriterBlock.Paragraph(
                                text = "Este documento de Word (.${format.extension}) está cifrado o protegido con contraseña y no puede mostrarse sin desbloquearlo previamente en Microsoft Word."
                            )
                        )
                    )
                }

                val useTable1 = (flags and 0x0200) != 0
                val tableStream = ole.readStream(if (useTable1) "1Table" else "0Table")
                    ?: ole.readStream(if (useTable1) "0Table" else "1Table")

                val rawText = extractDocTextFromFib(wordDoc, tableStream)
                if (rawText.isNotBlank()) {
                    val blocks = parseWordRawTextIntoBlocks(rawText)
                    if (blocks.isNotEmpty()) {
                        return WriterDocument(title = title, format = format, blocks = blocks)
                    }
                }
            }
        }

        // Respaldo de texto limpio en documentos muy antiguos o dañados
        val fallbackText = extractPrintableRunsFallback(bytes)
        val blocks = parseWordRawTextIntoBlocks(fallbackText).ifEmpty {
            listOf(WriterBlock.Paragraph(text = ""))
        }
        return WriterDocument(title = title, format = format, blocks = blocks)
    }

    private fun extractDocTextFromFib(wordDoc: ByteArray, tableStream: ByteArray?): String {
        val nFib = Ole2CompoundReader.u16(wordDoc, 0x02)
        val fcMin = Ole2CompoundReader.i32(wordDoc, 0x18).coerceAtLeast(0)
        val fcMac = Ole2CompoundReader.i32(wordDoc, 0x1C).coerceIn(fcMin, wordDoc.size)
        val ccpText = Ole2CompoundReader.i32(wordDoc, 0x4C)

        // Word 97-2003 (nFib >= 0x00C1): usar Piece Table (PlcPcd dentro de Clx)
        if (tableStream != null && nFib >= 0x00C1 && wordDoc.size > 0x01AA) {
            val fcClx = Ole2CompoundReader.i32(wordDoc, 0x01A2)
            val lcbClx = Ole2CompoundReader.i32(wordDoc, 0x01A6)
            if (fcClx >= 0 && lcbClx > 0 && fcClx + lcbClx <= tableStream.size) {
                val parsed = parseClxPieceTable(wordDoc, tableStream, fcClx, lcbClx, ccpText)
                if (parsed.isNotBlank()) return parsed
            }
        }

        // Word 6/95 o ausencia de Piece Table: texto directo entre fcMin y fcMac
        if (fcMac > fcMin && fcMac <= wordDoc.size) {
            val slice = wordDoc.copyOfRange(fcMin, fcMac)
            return String(slice, OfficeFormatSniffer.windows1252Charset)
        }
        return ""
    }

    private fun parseClxPieceTable(
        wordDoc: ByteArray,
        tableStream: ByteArray,
        fcClx: Int,
        lcbClx: Int,
        ccpText: Int
    ): String {
        var pos = fcClx
        val end = minOf(tableStream.size, fcClx + lcbClx)

        // Saltar posibles bloques Prc (clxt = 0x01)
        var prcGuard = 0
        while (pos < end && (tableStream[pos].toInt() and 0xFF) == 0x01 && prcGuard < 256) {
            val cbGrpprl = Ole2CompoundReader.u16(tableStream, pos + 1)
            pos += 3 + cbGrpprl
            prcGuard++
        }

        if (pos + 5 > end || (tableStream[pos].toInt() and 0xFF) != 0x02) return ""
        pos++
        val lcbPcd = Ole2CompoundReader.i32(tableStream, pos)
        pos += 4
        if (lcbPcd < 16 || pos + lcbPcd > tableStream.size) return ""

        val pieceCount = (lcbPcd - 4) / 12
        if (pieceCount <= 0) return ""

        val cpArrayStart = pos
        val pcdArrayStart = pos + (pieceCount + 1) * 4
        if (pcdArrayStart + pieceCount * 8 > tableStream.size) return ""

        val sb = StringBuilder()
        val maxBodyChars = if (ccpText > 0) ccpText else Int.MAX_VALUE

        for (i in 0 until pieceCount) {
            val cpStart = Ole2CompoundReader.i32(tableStream, cpArrayStart + i * 4)
            val cpEnd = Ole2CompoundReader.i32(tableStream, cpArrayStart + (i + 1) * 4)
            val charLen = cpEnd - cpStart
            if (charLen <= 0) continue

            val pcdOffset = pcdArrayStart + i * 8
            val fcValue = Ole2CompoundReader.i32(tableStream, pcdOffset + 2)
            val isCompressed = (fcValue and 0x40000000) != 0

            val chunk = if (isCompressed) {
                val byteOffset = (fcValue and 0x3FFFFFFF) ushr 1
                if (byteOffset in 0 until wordDoc.size) {
                    val avail = minOf(charLen, wordDoc.size - byteOffset)
                    String(wordDoc, byteOffset, avail, OfficeFormatSniffer.windows1252Charset)
                } else ""
            } else {
                val byteOffset = fcValue
                if (byteOffset in 0 until wordDoc.size) {
                    val byteLen = minOf(charLen * 2, wordDoc.size - byteOffset) and 0x7FFFFFFE
                    String(wordDoc, byteOffset, byteLen, StandardCharsets.UTF_16LE)
                } else ""
            }

            if (sb.length + chunk.length >= maxBodyChars) {
                val need = (maxBodyChars - sb.length).coerceAtLeast(0)
                if (need > 0 && need <= chunk.length) sb.append(chunk, 0, need)
                break
            } else {
                sb.append(chunk)
            }
        }
        return sb.toString()
    }

    private fun parseWordRawTextIntoBlocks(raw: String): List<WriterBlock> {
        // Limpiar códigos de campo MS Word (\u0013 instrucciones \u0014 texto visible \u0015)
        val cleaned = StringBuilder(raw.length)
        var inFieldCode = false
        var fieldDepth = 0
        for (ch in raw) {
            when (ch.code) {
                0x13 -> {
                    fieldDepth++
                    inFieldCode = true
                }
                0x14 -> {
                    inFieldCode = false
                }
                0x15 -> {
                    if (fieldDepth > 0) fieldDepth--
                    inFieldCode = false
                }
                0x0B -> if (!inFieldCode) cleaned.append('\n')
                0x0C -> if (!inFieldCode) cleaned.append("\r\r")
                0x0D -> if (!inFieldCode) cleaned.append('\r')
                0x07 -> if (!inFieldCode) cleaned.append('\u0007')
                0x01, 0x02, 0x03, 0x04, 0x05, 0x08 -> Unit // marcadores internos de nota/objeto
                else -> if (!inFieldCode && (ch.code >= 0x20 || ch == '\t' || ch == '\n')) cleaned.append(ch)
            }
        }

        val paragraphs = cleaned.toString().split('\r')
        val blocks = mutableListOf<WriterBlock>()
        val pendingTableRows = mutableListOf<List<String>>()
        val currentTableCells = mutableListOf<String>()

        fun flushTable() {
            if (pendingTableRows.isNotEmpty()) {
                val maxCols = pendingTableRows.maxOfOrNull { it.size }?.coerceAtLeast(1) ?: 1
                val normalized = pendingTableRows.map { row ->
                    if (row.size == maxCols) row else row + List(maxCols - row.size) { "" }
                }
                blocks.add(WriterBlock.Table(rows = normalized))
                pendingTableRows.clear()
            }
        }

        for (para in paragraphs) {
            if (para.endsWith('\u0007')) {
                val cellVal = para.trimEnd('\u0007').trim()
                // La última celda de una fila en MS Word lleva marca de fin de fila (\u0007 vacía tras las celdas)
                if (para == "\u0007" && currentTableCells.isNotEmpty()) {
                    pendingTableRows.add(currentTableCells.toList())
                    currentTableCells.clear()
                } else {
                    currentTableCells.add(cellVal)
                }
            } else {
                if (currentTableCells.isNotEmpty()) {
                    pendingTableRows.add(currentTableCells.toList())
                    currentTableCells.clear()
                }
                flushTable()
                val trimmed = para.trimEnd()
                if (trimmed.isNotEmpty() || (blocks.lastOrNull() as? WriterBlock.Paragraph)?.text?.isNotEmpty() == true) {
                    blocks.add(WriterBlock.Paragraph(text = trimmed))
                }
            }
        }
        if (currentTableCells.isNotEmpty()) {
            pendingTableRows.add(currentTableCells.toList())
        }
        flushTable()

        return blocks.ifEmpty { listOf(WriterBlock.Paragraph(text = "")) }
    }

    private fun extractPrintableRunsFallback(bytes: ByteArray): String {
        val runs = mutableListOf<String>()
        // Intentar cadenas UTF-16LE legibles de >= 8 caracteres
        val cur16 = StringBuilder()
        var i = 0
        while (i + 1 < bytes.size) {
            val lo = bytes[i].toInt() and 0xFF
            val hi = bytes[i + 1].toInt() and 0xFF
            val code = lo or (hi shl 8)
            val isText = (code in 0x20..0x7E) || (code in 0xA0..0x024F) || code == 0x20AC || code == 0x0D || code == 0x0A
            if (isText) {
                cur16.append(if (code == 0x0D) '\r' else code.toChar())
            } else {
                if (cur16.length >= 10) runs.add(cur16.toString())
                cur16.clear()
            }
            i += 2
        }
        if (cur16.length >= 10) runs.add(cur16.toString())
        if (runs.sumOf { it.length } >= 24) return runs.joinToString("\r")

        // Intentar texto Windows-1252 limpio
        val cur8 = StringBuilder()
        for (b in bytes) {
            val v = b.toInt() and 0xFF
            val isPrintable = (v in 0x20..0x7E) || (v in 0xA0..0xFF) || v == 0x0D || v == 0x0A || v == 0x09
            if (isPrintable) {
                cur8.append(if (v == 0x0D) '\r' else b.toInt().toChar())
            } else {
                if (cur8.length >= 12) runs.add(cur8.toString())
                cur8.clear()
            }
        }
        if (cur8.length >= 12) runs.add(cur8.toString())
        return runs.joinToString("\r")
    }
}

// ==================== RTF (RICH TEXT FORMAT) ====================

object RtfCodec {

    private val SKIP_DESTINATIONS = setOf(
        "fonttbl", "colortbl", "stylesheet", "info", "pict", "object",
        "header", "headerl", "headerr", "headerf", "footer", "footerl", "footerr", "footerf",
        "footnote", "listtable", "listoverridetable", "revtbl", "rsidtbl",
        "generator", "xmlopen", "fldinst", "latentstyles", "datastore", "themedata",
        "colorschememapping", "pgdsctbl", "mmathPr"
    )

    private data class RtfGroupState(
        var uc: Int = 1,
        var skip: Boolean = false,
        var bold: Boolean = false,
        var italic: Boolean = false,
        var underline: Boolean = false,
        var strike: Boolean = false,
        var fontSizeSp: Float = 14f,
        var inTable: Boolean = false
    )

    fun read(bytes: ByteArray, title: String, format: DocumentFormat): WriterDocument {
        val text = String(bytes, OfficeFormatSniffer.windows1252Charset)
        val stack = ArrayDeque<RtfGroupState>()
        var state = RtfGroupState()

        val blocks = mutableListOf<WriterBlock>()
        val paraText = StringBuilder()
        val paraSpans = mutableListOf<WriterCharacterSpan>()
        val pendingTableRows = mutableListOf<List<String>>()
        val currentRowCells = mutableListOf<String>()
        var paraStyle = WriterTextStyle()

        val hexBuf = ByteArrayOutputStream()

        fun flushHex() {
            if (hexBuf.size() > 0) {
                if (!state.skip) {
                    val decoded = String(hexBuf.toByteArray(), OfficeFormatSniffer.windows1252Charset)
                    val start = paraText.length
                    paraText.append(decoded)
                    if (state.bold || state.italic || state.underline || state.strike) {
                        paraSpans.add(
                            WriterCharacterSpan(
                                start = start,
                                end = paraText.length,
                                style = WriterTextStyle(
                                    bold = state.bold,
                                    italic = state.italic,
                                    underline = state.underline,
                                    strikethrough = state.strike,
                                    fontSizeSp = state.fontSizeSp
                                )
                            )
                        )
                    }
                }
                hexBuf.reset()
            }
        }

        fun appendVisibleText(str: String) {
            flushHex()
            if (state.skip || str.isEmpty()) return
            val start = paraText.length
            paraText.append(str)
            if (state.bold || state.italic || state.underline || state.strike) {
                paraSpans.add(
                    WriterCharacterSpan(
                        start = start,
                        end = paraText.length,
                        style = WriterTextStyle(
                            bold = state.bold,
                            italic = state.italic,
                            underline = state.underline,
                            strikethrough = state.strike,
                            fontSizeSp = state.fontSizeSp
                        )
                    )
                )
            }
        }

        fun flushTableIfAny() {
            if (pendingTableRows.isNotEmpty()) {
                val maxCols = pendingTableRows.maxOfOrNull { it.size }?.coerceAtLeast(1) ?: 1
                val normalized = pendingTableRows.map { row ->
                    if (row.size == maxCols) row else row + List(maxCols - row.size) { "" }
                }
                blocks.add(WriterBlock.Table(rows = normalized))
                pendingTableRows.clear()
            }
        }

        fun flushParagraph() {
            flushHex()
            val content = paraText.toString().trimEnd()
            val kind = when {
                paraStyle.fontSizeSp >= 21f -> ParagraphKind.HEADING_1
                paraStyle.fontSizeSp >= 17f -> ParagraphKind.HEADING_2
                else -> ParagraphKind.NORMAL
            }
            if (content.isNotEmpty() || blocks.isNotEmpty()) {
                flushTableIfAny()
                blocks.add(
                    WriterBlock.Paragraph(
                        text = content,
                        kind = kind,
                        style = paraStyle,
                        spans = paraSpans.toList()
                    )
                )
            }
            paraText.clear()
            paraSpans.clear()
            paraStyle = WriterTextStyle(fontSizeSp = state.fontSizeSp)
        }

        var i = 0
        val len = text.length
        while (i < len) {
            val ch = text[i]
            when (ch) {
                '{' -> {
                    flushHex()
                    stack.addLast(state.copy())
                    i++
                }
                '}' -> {
                    flushHex()
                    state = if (stack.isNotEmpty()) stack.removeLast() else RtfGroupState()
                    i++
                }
                '\r', '\n' -> {
                    i++
                }
                '\\' -> {
                    i++
                    if (i >= len) break
                    val next = text[i]
                    when (next) {
                        '\\', '{', '}' -> {
                            appendVisibleText(next.toString())
                            i++
                        }
                        '*' -> {
                            flushHex()
                            state.skip = true
                            i++
                        }
                        '\'' -> {
                            if (i + 2 < len) {
                                val hexVal = text.substring(i + 1, i + 3).toIntOrNull(16)
                                if (hexVal != null) {
                                    hexBuf.write(hexVal)
                                }
                                i += 3
                            } else i++
                        }
                        '~' -> {
                            appendVisibleText(" ")
                            i++
                        }
                        '_', '-' -> {
                            if (next == '-') appendVisibleText("-")
                            i++
                        }
                        '\r', '\n' -> {
                            flushParagraph()
                            i++
                        }
                        else -> {
                            flushHex()
                            val wordStart = i
                            while (i < len && (text[i] in 'a'..'z' || text[i] in 'A'..'Z')) {
                                i++
                            }
                            val word = text.substring(wordStart, i)
                            var param: Int? = null
                            if (i < len && (text[i] == '-' || text[i].isDigit())) {
                                val numStart = i
                                if (text[i] == '-') i++
                                while (i < len && text[i].isDigit()) i++
                                param = text.substring(numStart, i).toIntOrNull()
                            }
                            // Espacio delimitador tras palabra de control RTF
                            if (i < len && text[i] == ' ') i++

                            if (word in SKIP_DESTINATIONS) {
                                state.skip = true
                            } else when (word) {
                                "uc" -> state.uc = (param ?: 1).coerceIn(0, 8)
                                "u" -> {
                                    if (!state.skip && param != null) {
                                        val codeUnit = if (param < 0) (param + 65536) else param
                                        appendVisibleText(codeUnit.toChar().toString())
                                    }
                                    // Saltar caracteres de respaldo uc
                                    var skipped = 0
                                    while (skipped < state.uc && i < len) {
                                        val c = text[i]
                                        if (c == '\\' && i + 3 < len && text[i + 1] == '\'') {
                                            i += 4
                                            skipped++
                                        } else if (c != '{' && c != '}') {
                                            i++
                                            skipped++
                                        } else break
                                    }
                                }
                                "par" -> {
                                    if (!state.skip) {
                                        if (state.inTable) {
                                            appendVisibleText("\n")
                                        } else {
                                            flushParagraph()
                                        }
                                    }
                                }
                                "line" -> appendVisibleText("\n")
                                "tab" -> appendVisibleText("\t")
                                "emdash" -> appendVisibleText("—")
                                "endash" -> appendVisibleText("–")
                                "lquote" -> appendVisibleText("‘")
                                "rquote" -> appendVisibleText("’")
                                "ldblquote" -> appendVisibleText("“")
                                "rdblquote" -> appendVisibleText("”")
                                "bullet" -> appendVisibleText("• ")
                                "b" -> state.bold = (param ?: 1) != 0
                                "i" -> state.italic = (param ?: 1) != 0
                                "ul" -> state.underline = (param ?: 1) != 0
                                "ulnone" -> state.underline = false
                                "strike" -> state.strike = (param ?: 1) != 0
                                "plain" -> {
                                    state.bold = false
                                    state.italic = false
                                    state.underline = false
                                    state.strike = false
                                    state.fontSizeSp = 14f
                                }
                                "fs" -> if (param != null && param in 12..144) {
                                    state.fontSizeSp = (param / 2f).coerceIn(10f, 36f)
                                    if (paraText.isEmpty()) {
                                        paraStyle = paraStyle.copy(fontSizeSp = state.fontSizeSp)
                                    }
                                }
                                "intbl" -> if (!state.skip) state.inTable = true
                                "trowd" -> if (!state.skip) {
                                    if (paraText.isNotEmpty()) flushParagraph()
                                    state.inTable = true
                                    currentRowCells.clear()
                                }
                                "cell" -> if (!state.skip) {
                                    flushHex()
                                    currentRowCells.add(paraText.toString().trim())
                                    paraText.clear()
                                    paraSpans.clear()
                                }
                                "row" -> if (!state.skip) {
                                    if (currentRowCells.isNotEmpty()) {
                                        pendingTableRows.add(currentRowCells.toList())
                                        currentRowCells.clear()
                                    }
                                    state.inTable = false
                                }
                                "pard" -> {
                                    state.inTable = false
                                }
                            }
                        }
                    }
                }
                else -> {
                    if (hexBuf.size() > 0) flushHex()
                    if (!state.skip) {
                        appendVisibleText(ch.toString())
                    }
                    i++
                }
            }
        }

        if (currentRowCells.isNotEmpty()) pendingTableRows.add(currentRowCells.toList())
        flushTableIfAny()
        if (paraText.isNotEmpty()) flushParagraph()

        return WriterDocument(
            title = title,
            format = format,
            blocks = blocks.ifEmpty { listOf(WriterBlock.Paragraph(text = "")) }
        )
    }

    fun write(document: WriterDocument, output: OutputStream) {
        val paperW = document.pageSize.widthTwips(document.orientation)
        val paperH = document.pageSize.heightTwips(document.orientation)
        val sb = StringBuilder()
        sb.append("{\\rtf1\\ansi\\ansicpg1252\\deff0")
        sb.append("{\\fonttbl{\\f0\\fnil\\fcharset0 Roboto;}{\\f1\\froman Georgia;}{\\f2\\fmodern Courier New;}}")
        sb.append("{\\colortbl;\\red23\\green28\\blue36;\\red0\\green102\\blue204;\\red210\\green71\\blue38;}")
        sb.append("\\paperw$paperW\\paperh$paperH")
        if (document.orientation.name == "LANDSCAPE") sb.append("\\landscape")
        sb.append("\\viewkind1 ")

        document.blocks.forEach { block ->
            when (block) {
                is WriterBlock.Paragraph -> {
                    val alignCmd = when (block.style.align) {
                        TextAlignOption.CENTER -> "\\qc"
                        TextAlignOption.RIGHT -> "\\qr"
                        TextAlignOption.JUSTIFY -> "\\qj"
                        TextAlignOption.LEFT -> "\\ql"
                    }
                    val fontSizeHalfPt = (when (block.kind) {
                        ParagraphKind.HEADING_1 -> 22f
                        ParagraphKind.HEADING_2 -> 18f
                        ParagraphKind.HEADING_3 -> 15f
                        else -> block.style.fontSizeSp
                    } * 2).toInt().coerceIn(16, 96)
                    sb.append("\\pard$alignCmd\\fs$fontSizeHalfPt ")
                    val prefix = when (block.kind) {
                        ParagraphKind.BULLET -> "\\bullet  "
                        ParagraphKind.NUMBERED -> "- "
                        else -> ""
                    }
                    sb.append(prefix)
                    if (block.spans.isEmpty()) {
                        if (block.style.bold) sb.append("\\b ")
                        if (block.style.italic) sb.append("\\i ")
                        if (block.style.underline) sb.append("\\ul ")
                        if (block.style.strikethrough) sb.append("\\strike ")
                        sb.append(escapeRtfText(block.text))
                        if (block.style.strikethrough) sb.append("\\strike0 ")
                        if (block.style.underline) sb.append("\\ulnone ")
                        if (block.style.italic) sb.append("\\i0 ")
                        if (block.style.bold) sb.append("\\b0 ")
                    } else {
                        for (idx in block.text.indices) {
                            val st = WriterTextAndTableEngine.styleAtChar(block, idx)
                            sb.append("{")
                            if (st.bold) sb.append("\\b ")
                            if (st.italic) sb.append("\\i ")
                            if (st.underline) sb.append("\\ul ")
                            if (st.strikethrough) sb.append("\\strike ")
                            sb.append(escapeRtfText(block.text[idx].toString()))
                            sb.append("}")
                        }
                    }
                    sb.append("\\par\n")
                }
                is WriterBlock.Table -> {
                    val colCount = block.rows.maxOfOrNull { it.size }?.coerceAtLeast(1) ?: 1
                    val colWidth = (9000 / colCount).coerceAtLeast(1200)
                    block.rows.forEach { row ->
                        sb.append("\\trowd\\trgaph108")
                        for (c in 0 until colCount) {
                            sb.append("\\cellx${(c + 1) * colWidth}")
                        }
                        for (c in 0 until colCount) {
                            sb.append("\\pard\\intbl ")
                            sb.append(escapeRtfText(row.getOrElse(c) { "" }))
                            sb.append("\\cell")
                        }
                        sb.append("\\row\n")
                    }
                    sb.append("\\pard\\par\n")
                }
                is WriterBlock.HorizontalRule -> sb.append("\\pard ----------------------------------------\\par\n")
                is WriterBlock.Image -> {
                    if (block.caption.isNotBlank()) {
                        sb.append("\\pard [Imagen: ${escapeRtfText(block.caption)}]\\par\n")
                    }
                }
            }
        }
        sb.append("}")
        output.write(sb.toString().toByteArray(StandardCharsets.US_ASCII))
    }

    private fun escapeRtfText(text: String): String = buildString(text.length * 2) {
        for (ch in text) {
            when {
                ch == '\\' -> append("\\\\")
                ch == '{' -> append("\\{")
                ch == '}' -> append("\\}")
                ch == '\n' -> append("\\line ")
                ch == '\t' -> append("\\tab ")
                ch.code in 0x20..0x7E -> append(ch)
                else -> {
                    val signed16 = ch.code.toShort().toInt()
                    append("\\u$signed16?")
                }
            }
        }
    }
}

// ==================== HTML / MHT / MARKDOWN / XML ====================

object HtmlMhtAndMarkdownCodec {

    private val HTML_ENTITIES = mapOf(
        "nbsp" to " ", "amp" to "&", "lt" to "<", "gt" to ">", "quot" to "\"", "apos" to "'",
        "euro" to "€", "copy" to "©", "reg" to "®", "trade" to "™",
        "aacute" to "á", "eacute" to "é", "iacute" to "í", "oacute" to "ó", "uacute" to "ú",
        "Aacute" to "Á", "Eacute" to "É", "Iacute" to "Í", "Oacute" to "Ó", "Uacute" to "Ú",
        "ntilde" to "ñ", "Ntilde" to "Ñ", "uuml" to "ü", "Uuml" to "Ü",
        "iquest" to "¿", "iexcl" to "¡", "deg" to "°", "ordm" to "º", "ordf" to "ª",
        "ndash" to "–", "mdash" to "—", "laquo" to "«", "raquo" to "»", "bull" to "•"
    )

    fun decodeHtmlEntities(input: String): String {
        if (!input.contains('&')) return input
        return Regex("&(#x?[0-9a-fA-F]+|[a-zA-Z]+);").replace(input) { match ->
            val key = match.groupValues[1]
            when {
                key.startsWith("#x", ignoreCase = true) -> {
                    key.substring(2).toIntOrNull(16)?.toChar()?.toString() ?: match.value
                }
                key.startsWith("#") -> {
                    key.substring(1).toIntOrNull()?.toChar()?.toString() ?: match.value
                }
                else -> HTML_ENTITIES[key] ?: match.value
            }
        }
    }

    fun stripTagsAndDecode(htmlFragment: String): String {
        val withBreaks = htmlFragment
            .replace(Regex("(?is)<br\\s*/?>"), "\n")
            .replace(Regex("(?is)</(p|div|li|tr|h[1-6])>"), "\n")
        val noTags = withBreaks.replace(Regex("<[^>]+>"), "")
        return decodeHtmlEntities(noTags)
            .replace('\u00A0', ' ')
            .replace(Regex("[ \\t\\x0B\\f]+"), " ")
            .replace(Regex("\\n{3,}"), "\n\n")
            .trim()
    }

    fun readHtmlOrMht(bytes: ByteArray, title: String, format: DocumentFormat): WriterDocument {
        val raw = OfficeFormatSniffer.decodeTextSmart(bytes)
        val html = if (format == DocumentFormat.MHT || raw.trimStart().startsWith("MIME-Version:", ignoreCase = true)) {
            extractHtmlFromMht(raw)
        } else raw

        val cleanedHtml = html
            .replace(Regex("(?is)<head\\b.*?</head>"), " ")
            .replace(Regex("(?is)<script\\b.*?</script>"), " ")
            .replace(Regex("(?is)<style\\b.*?</style>"), " ")
            .replace(Regex("(?is)<!--.*?-->"), " ")

        val blocks = mutableListOf<WriterBlock>()
        // Dividir primero por tablas vs contenido previo/posterior
        val tableRegex = Regex("(?is)<table\\b[^>]*>(.*?)</table>")
        var cursor = 0
        for (tableMatch in tableRegex.findAll(cleanedHtml)) {
            if (tableMatch.range.first > cursor) {
                parseHtmlTextBlocks(cleanedHtml.substring(cursor, tableMatch.range.first), blocks)
            }
            val rows = parseHtmlTableRows(tableMatch.groupValues[1])
            if (rows.isNotEmpty()) {
                blocks.add(WriterBlock.Table(rows = rows))
            }
            cursor = tableMatch.range.last + 1
        }
        if (cursor < cleanedHtml.length) {
            parseHtmlTextBlocks(cleanedHtml.substring(cursor), blocks)
        }

        return WriterDocument(
            title = title,
            format = format,
            blocks = blocks.ifEmpty { listOf(WriterBlock.Paragraph(text = "")) }
        )
    }

    private fun extractHtmlFromMht(mhtText: String): String {
        val boundaryMatch = Regex("boundary=\"?([^\"\\s;]+)\"?", RegexOption.IGNORE_CASE).find(mhtText)
            ?: return mhtText
        val boundary = "--${boundaryMatch.groupValues[1]}"
        val parts = mhtText.split(boundary)
        val htmlPart = parts.firstOrNull {
            it.contains("Content-Type:", ignoreCase = true) && it.contains("text/html", ignoreCase = true)
        } ?: return mhtText

        val splitIdx = htmlPart.indexOf("\r\n\r\n").takeIf { it >= 0 } ?: htmlPart.indexOf("\n\n")
        if (splitIdx < 0) return htmlPart
        val headers = htmlPart.substring(0, splitIdx).lowercase()
        val body = htmlPart.substring(splitIdx).trimStart('\r', '\n')

        return when {
            headers.contains("base64") -> runCatching {
                val cleaned = body.replace(Regex("\\s+"), "")
                OfficeFormatSniffer.decodeTextSmart(Base64.decode(cleaned, Base64.DEFAULT))
            }.getOrDefault(body)
            headers.contains("quoted-printable") -> decodeQuotedPrintable(body, headers)
            else -> body
        }
    }

    private fun decodeQuotedPrintable(text: String, headersLower: String): String {
        val normalized = text.replace("=\r\n", "").replace("=\n", "")
        val baos = ByteArrayOutputStream()
        var i = 0
        while (i < normalized.length) {
            val ch = normalized[i]
            if (ch == '=' && i + 2 < normalized.length) {
                val hex = normalized.substring(i + 1, i + 3).toIntOrNull(16)
                if (hex != null) {
                    baos.write(hex)
                    i += 3
                    continue
                }
            }
            baos.write(ch.code and 0xFF)
            i++
        }
        val charset = if (headersLower.contains("windows-1252") || headersLower.contains("iso-8859")) {
            OfficeFormatSniffer.windows1252Charset
        } else StandardCharsets.UTF_8
        return String(baos.toByteArray(), charset)
    }

    private fun parseHtmlTextBlocks(fragment: String, out: MutableList<WriterBlock>) {
        val blockRegex = Regex("(?is)<(h[1-6]|p|li|blockquote|pre|hr)\\b[^>]*>(.*?)</\\1>|<hr\\s*/?>")
        var lastIdx = 0
        for (m in blockRegex.findAll(fragment)) {
            val between = stripTagsAndDecode(fragment.substring(lastIdx, m.range.first))
            between.lines().map { it.trim() }.filter { it.isNotEmpty() }.forEach { line ->
                out.add(WriterBlock.Paragraph(text = line))
            }
            val rawTag = m.groupValues[1].lowercase()
            if (rawTag.isEmpty() || rawTag == "hr") {
                out.add(WriterBlock.HorizontalRule())
            } else {
                val inner = m.groupValues[2]
                val kind = when (rawTag) {
                    "h1" -> ParagraphKind.HEADING_1
                    "h2" -> ParagraphKind.HEADING_2
                    "h3", "h4", "h5", "h6" -> ParagraphKind.HEADING_3
                    "li" -> ParagraphKind.BULLET
                    "blockquote" -> ParagraphKind.QUOTE
                    "pre" -> ParagraphKind.CODE
                    else -> ParagraphKind.NORMAL
                }
                val (plain, spans) = extractInlineHtmlSpans(inner, kind.defaultFontSizeSp)
                if (plain.isNotBlank()) {
                    out.add(WriterBlock.Paragraph(text = plain, kind = kind, spans = spans))
                }
            }
            lastIdx = m.range.last + 1
        }
        if (lastIdx < fragment.length) {
            stripTagsAndDecode(fragment.substring(lastIdx))
                .lines()
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .forEach { line -> out.add(WriterBlock.Paragraph(text = line)) }
        }
    }

    private fun extractInlineHtmlSpans(innerHtml: String, baseSizeSp: Float): Pair<String, List<WriterCharacterSpan>> {
        val tokenRegex = Regex("(?is)<(/?)(b|strong|i|em|u|s|del|strike|br)\\b[^>]*>|([^<]+)")
        val textSb = StringBuilder()
        val spans = mutableListOf<WriterCharacterSpan>()
        var bold = 0
        var italic = 0
        var underline = 0
        var strike = 0

        for (m in tokenRegex.findAll(innerHtml)) {
            val rawText = m.groupValues[3]
            if (rawText.isNotEmpty()) {
                val decoded = decodeHtmlEntities(rawText).replace('\u00A0', ' ').replace(Regex("[ \\t\\r\\n]+"), " ")
                val start = textSb.length
                textSb.append(decoded)
                if (bold > 0 || italic > 0 || underline > 0 || strike > 0) {
                    spans.add(
                        WriterCharacterSpan(
                            start = start,
                            end = textSb.length,
                            style = WriterTextStyle(
                                bold = bold > 0,
                                italic = italic > 0,
                                underline = underline > 0,
                                strikethrough = strike > 0,
                                fontSizeSp = baseSizeSp
                            )
                        )
                    )
                }
            } else {
                val closing = m.groupValues[1] == "/"
                when (m.groupValues[2].lowercase()) {
                    "b", "strong" -> bold = (bold + if (closing) -1 else 1).coerceAtLeast(0)
                    "i", "em" -> italic = (italic + if (closing) -1 else 1).coerceAtLeast(0)
                    "u" -> underline = (underline + if (closing) -1 else 1).coerceAtLeast(0)
                    "s", "del", "strike" -> strike = (strike + if (closing) -1 else 1).coerceAtLeast(0)
                    "br" -> textSb.append('\n')
                }
            }
        }
        return textSb.toString().trim() to spans
    }

    private fun parseHtmlTableRows(tableInnerHtml: String): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        val trRegex = Regex("(?is)<tr\\b[^>]*>(.*?)</tr>")
        val tdRegex = Regex("(?is)<(td|th)\\b[^>]*>(.*?)</\\1>")
        for (trMatch in trRegex.findAll(tableInnerHtml)) {
            val cells = tdRegex.findAll(trMatch.groupValues[1])
                .map { stripTagsAndDecode(it.groupValues[2]) }
                .toList()
            if (cells.isNotEmpty()) rows.add(cells)
        }
        if (rows.isEmpty()) return emptyList()
        val maxCols = rows.maxOf { it.size }.coerceAtLeast(1)
        return rows.map { if (it.size == maxCols) it else it + List(maxCols - it.size) { "" } }
    }

    fun parseHtmlTablesForCalc(htmlText: String, title: String, format: DocumentFormat): CalcWorkbook? {
        val tableRegex = Regex("(?is)<table\\b[^>]*>(.*?)</table>")
        val tables = tableRegex.findAll(htmlText).toList()
        if (tables.isEmpty()) return null

        val sheets = mutableListOf<CalcSheet>()
        tables.forEachIndexed { idx, match ->
            val rows = parseHtmlTableRows(match.groupValues[1])
            if (rows.isNotEmpty()) {
                val cells = mutableMapOf<CellCoord, CalcCell>()
                rows.forEachIndexed { r, rowVals ->
                    rowVals.forEachIndexed { c, rawVal ->
                        if (rawVal.isNotEmpty()) {
                            cells[CellCoord(r, c)] = CalcCell(
                                rawInput = rawVal,
                                style = CellStyle(bold = r == 0 && FormulaEngine.parseNumber(rawVal) == null)
                            )
                        }
                    }
                }
                sheets.add(
                    CalcSheet(
                        name = if (tables.size == 1) "Hoja 1" else "Tabla ${idx + 1}",
                        rowCount = maxOf(32, rows.size + 10),
                        colCount = maxOf(10, (rows.maxOfOrNull { it.size } ?: 0) + 4),
                        cells = cells
                    )
                )
            }
        }
        if (sheets.isEmpty()) return null
        return CalcWorkbook(title = title, format = format, sheets = sheets)
    }

    fun writeHtml(document: WriterDocument, output: OutputStream) {
        val sb = StringBuilder()
        sb.append("<!DOCTYPE html><html lang=\"es\"><head><meta charset=\"UTF-8\">")
        sb.append("<title>${WriterCodec.escapeXml(document.title)}</title>")
        sb.append("<style>body{font-family:Roboto,Arial,sans-serif;max-width:780px;margin:28px auto;line-height:1.5;color:#171C24;padding:0 18px;}")
        sb.append("table{border-collapse:collapse;width:100%;margin:12px 0;}td,th{border:1px solid #CBD5E1;padding:6px 10px;text-align:left;}")
        sb.append("blockquote{border-left:4px solid #0066CC;padding-left:12px;color:#475569;}pre{background:#F1F5F9;padding:12px;border-radius:6px;overflow:auto;}</style>")
        sb.append("</head><body>\n")

        document.blocks.forEach { block ->
            when (block) {
                is WriterBlock.Paragraph -> {
                    val escaped = WriterCodec.escapeXml(block.text).replace("\n", "<br>")
                    when (block.kind) {
                        ParagraphKind.HEADING_1 -> sb.append("<h1>$escaped</h1>\n")
                        ParagraphKind.HEADING_2 -> sb.append("<h2>$escaped</h2>\n")
                        ParagraphKind.HEADING_3 -> sb.append("<h3>$escaped</h3>\n")
                        ParagraphKind.BULLET -> sb.append("<ul><li>$escaped</li></ul>\n")
                        ParagraphKind.NUMBERED -> sb.append("<ol><li>$escaped</li></ol>\n")
                        ParagraphKind.QUOTE -> sb.append("<blockquote>$escaped</blockquote>\n")
                        ParagraphKind.CODE -> sb.append("<pre><code>$escaped</code></pre>\n")
                        else -> sb.append("<p>$escaped</p>\n")
                    }
                }
                is WriterBlock.Table -> {
                    sb.append("<table>")
                    block.rows.forEachIndexed { rIdx, row ->
                        val cellTag = if (rIdx == 0 && block.hasHeaderRow) "th" else "td"
                        sb.append("<tr>")
                        row.forEach { cell -> sb.append("<$cellTag>${WriterCodec.escapeXml(cell)}</$cellTag>") }
                        sb.append("</tr>")
                    }
                    sb.append("</table>\n")
                }
                is WriterBlock.HorizontalRule -> sb.append("<hr/>\n")
                is WriterBlock.Image -> {
                    if (block.caption.isNotBlank()) {
                        sb.append("<p><em>[Imagen: ${WriterCodec.escapeXml(block.caption)}]</em></p>\n")
                    }
                }
            }
        }
        sb.append("</body></html>")
        output.write(sb.toString().toByteArray(StandardCharsets.UTF_8))
    }

    fun readMarkdown(bytes: ByteArray, title: String, format: DocumentFormat): WriterDocument {
        val text = OfficeFormatSniffer.decodeTextSmart(bytes)
        val lines = text.split("\n").map { it.trimEnd('\r') }
        val blocks = mutableListOf<WriterBlock>()
        var inCodeBlock = false
        val codeLines = mutableListOf<String>()
        val tableLines = mutableListOf<String>()

        fun flushTable() {
            if (tableLines.isNotEmpty()) {
                val parsedRows = tableLines
                    .filterNot { Regex("^\\|?[\\s:-]+(\\|[\\s:-]+)*\\|?$").matches(it.trim()) }
                    .map { line ->
                        line.trim().trim('|').split('|').map { it.trim() }
                    }
                if (parsedRows.isNotEmpty()) {
                    val cols = parsedRows.maxOf { it.size }.coerceAtLeast(1)
                    blocks.add(WriterBlock.Table(rows = parsedRows.map { r -> r + List(cols - r.size) { "" } }))
                }
                tableLines.clear()
            }
        }

        for (line in lines) {
            val trimmed = line.trim()
            if (trimmed.startsWith("```")) {
                flushTable()
                if (inCodeBlock) {
                    blocks.add(WriterBlock.Paragraph(text = codeLines.joinToString("\n"), kind = ParagraphKind.CODE))
                    codeLines.clear()
                    inCodeBlock = false
                } else {
                    inCodeBlock = true
                }
                continue
            }
            if (inCodeBlock) {
                codeLines.add(line)
                continue
            }
            if (trimmed.startsWith("|") && trimmed.contains('|')) {
                tableLines.add(trimmed)
                continue
            }
            flushTable()

            when {
                Regex("^(-{3,}|\\*{3,}|_{3,})$").matches(trimmed) -> blocks.add(WriterBlock.HorizontalRule())
                trimmed.startsWith("### ") -> blocks.add(WriterBlock.Paragraph(text = trimmed.removePrefix("### ").trim(), kind = ParagraphKind.HEADING_3))
                trimmed.startsWith("## ") -> blocks.add(WriterBlock.Paragraph(text = trimmed.removePrefix("## ").trim(), kind = ParagraphKind.HEADING_2))
                trimmed.startsWith("# ") -> blocks.add(WriterBlock.Paragraph(text = trimmed.removePrefix("# ").trim(), kind = ParagraphKind.HEADING_1))
                trimmed.startsWith("> ") -> blocks.add(WriterBlock.Paragraph(text = trimmed.removePrefix("> ").trim(), kind = ParagraphKind.QUOTE))
                Regex("^[-*+]\\s+.*").matches(trimmed) ->
                    blocks.add(WriterBlock.Paragraph(text = trimmed.drop(2).trim(), kind = ParagraphKind.BULLET))
                Regex("^\\d+\\.\\s+.*").matches(trimmed) ->
                    blocks.add(WriterBlock.Paragraph(text = trimmed.replaceFirst(Regex("^\\d+\\.\\s+"), "").trim(), kind = ParagraphKind.NUMBERED))
                else -> {
                    val cleaned = trimmed
                        .replace("**", "")
                        .replace("~~", "")
                    blocks.add(WriterBlock.Paragraph(text = cleaned))
                }
            }
        }
        flushTable()
        if (inCodeBlock && codeLines.isNotEmpty()) {
            blocks.add(WriterBlock.Paragraph(text = codeLines.joinToString("\n"), kind = ParagraphKind.CODE))
        }
        return WriterDocument(
            title = title,
            format = format,
            blocks = blocks.ifEmpty { listOf(WriterBlock.Paragraph(text = "")) }
        )
    }

    fun writeMarkdown(document: WriterDocument, output: OutputStream) {
        val sb = StringBuilder()
        document.blocks.forEachIndexed { idx, block ->
            when (block) {
                is WriterBlock.Paragraph -> when (block.kind) {
                    ParagraphKind.HEADING_1 -> sb.append("# ${block.text}\n\n")
                    ParagraphKind.HEADING_2 -> sb.append("## ${block.text}\n\n")
                    ParagraphKind.HEADING_3 -> sb.append("### ${block.text}\n\n")
                    ParagraphKind.BULLET -> sb.append("- ${block.text}\n")
                    ParagraphKind.NUMBERED -> sb.append("1. ${block.text}\n")
                    ParagraphKind.QUOTE -> sb.append("> ${block.text}\n\n")
                    ParagraphKind.CODE -> sb.append("```\n${block.text}\n```\n\n")
                    else -> sb.append("${block.text}\n\n")
                }
                is WriterBlock.Table -> {
                    block.rows.forEachIndexed { rIdx, row ->
                        sb.append("| ").append(row.joinToString(" | ")).append(" |\n")
                        if (rIdx == 0) {
                            sb.append("| ").append(row.joinToString(" | ") { "---" }).append(" |\n")
                        }
                    }
                    sb.append('\n')
                }
                is WriterBlock.HorizontalRule -> sb.append("---\n\n")
                is WriterBlock.Image -> if (block.caption.isNotBlank()) sb.append("![${block.caption}]()\n\n")
            }
            if (idx == document.blocks.lastIndex && sb.isNotEmpty() && !sb.endsWith("\n")) sb.append('\n')
        }
        output.write(sb.toString().toByteArray(StandardCharsets.UTF_8))
    }

    fun readWordOrGenericXml(xmlText: String, title: String, format: DocumentFormat): WriterDocument {
        val lower = xmlText.lowercase()
        if (lower.contains("worddocument") || lower.contains("<w:p")) {
            val blocks = mutableListOf<WriterBlock>()
            runCatching {
                val parser = Xml.newPullParser()
                parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
                parser.setInput(ByteArrayInputStream(xmlText.toByteArray(StandardCharsets.UTF_8)), "UTF-8")

                var inTable = false
                var inCell = false
                var inPara = false
                val paraSb = StringBuilder()
                val cellSb = StringBuilder()
                val currentRow = mutableListOf<String>()
                val tableRows = mutableListOf<List<String>>()
                var evt = parser.eventType
                while (evt != XmlPullParser.END_DOCUMENT) {
                    when (evt) {
                        XmlPullParser.START_TAG -> when (WriterCodec.localName(parser.name)) {
                            "tbl" -> { inTable = true; tableRows.clear() }
                            "tr" -> if (inTable) currentRow.clear()
                            "tc" -> if (inTable) { inCell = true; cellSb.clear() }
                            "p" -> if (!inTable) { inPara = true; paraSb.clear() }
                            "t", "instrText" -> {
                                val t = parser.nextText()
                                if (inCell) cellSb.append(t) else if (inPara) paraSb.append(t)
                            }
                            "br", "cr" -> if (inPara) paraSb.append('\n') else if (inCell) cellSb.append('\n')
                        }
                        XmlPullParser.END_TAG -> when (WriterCodec.localName(parser.name)) {
                            "p" -> if (inPara) {
                                inPara = false
                                val txt = paraSb.toString().trimEnd()
                                if (txt.isNotEmpty() || blocks.isNotEmpty()) blocks.add(WriterBlock.Paragraph(text = txt))
                            }
                            "tc" -> if (inCell) {
                                inCell = false
                                currentRow.add(cellSb.toString().trim())
                            }
                            "tr" -> if (inTable && currentRow.isNotEmpty()) {
                                tableRows.add(currentRow.toList())
                                currentRow.clear()
                            }
                            "tbl" -> if (inTable) {
                                inTable = false
                                if (tableRows.isNotEmpty()) {
                                    val cols = tableRows.maxOf { it.size }.coerceAtLeast(1)
                                    blocks.add(WriterBlock.Table(rows = tableRows.map { it + List(cols - it.size) { "" } }))
                                }
                            }
                        }
                    }
                    evt = parser.next()
                }
            }
            if (blocks.isNotEmpty()) return WriterDocument(title = title, format = format, blocks = blocks)
        }

        // XML genérico: mostrar por líneas limpias
        val lines = xmlText.split("\n").map { it.trimEnd('\r') }
        val blocks = lines.map { WriterBlock.Paragraph(text = it, kind = ParagraphKind.CODE) }
            .ifEmpty { listOf(WriterBlock.Paragraph(text = "")) }
        return WriterDocument(title = title, format = format, blocks = blocks)
    }

    fun readSpreadsheetMlXml(xmlText: String, title: String, format: DocumentFormat): CalcWorkbook? {
        val sheets = mutableListOf<CalcSheet>()
        runCatching {
            val parser = Xml.newPullParser()
            parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
            parser.setInput(ByteArrayInputStream(xmlText.toByteArray(StandardCharsets.UTF_8)), "UTF-8")

            var currentSheetName: String? = null
            var cells = mutableMapOf<CellCoord, CalcCell>()
            var rowIdx = 0
            var colIdx = 0
            var inData = false
            val dataSb = StringBuilder()

            var evt = parser.eventType
            while (evt != XmlPullParser.END_DOCUMENT) {
                when (evt) {
                    XmlPullParser.START_TAG -> when (WriterCodec.localName(parser.name)) {
                        "Worksheet" -> {
                            currentSheetName = WriterCodec.attrValue(parser, "Name").ifEmpty { "Hoja ${sheets.size + 1}" }
                            cells = mutableMapOf()
                            rowIdx = 0
                        }
                        "Row" -> {
                            val explicitRow = WriterCodec.attrValue(parser, "Index").toIntOrNull()
                            if (explicitRow != null && explicitRow >= 1) rowIdx = explicitRow - 1
                            colIdx = 0
                        }
                        "Cell" -> {
                            val explicitCol = WriterCodec.attrValue(parser, "Index").toIntOrNull()
                            if (explicitCol != null && explicitCol >= 1) colIdx = explicitCol - 1
                            val formula = WriterCodec.attrValue(parser, "Formula")
                            if (formula.isNotBlank()) {
                                val normalizedFormula = normalizeSpreadsheetMlFormula(formula)
                                if (normalizedFormula.isNotEmpty()) {
                                    cells[CellCoord(rowIdx, colIdx)] = CalcCell(rawInput = normalizedFormula)
                                }
                            }
                        }
                        "Data" -> {
                            inData = true
                            dataSb.clear()
                        }
                    }
                    XmlPullParser.TEXT -> if (inData) dataSb.append(parser.text ?: "")
                    XmlPullParser.END_TAG -> when (WriterCodec.localName(parser.name)) {
                        "Data" -> if (inData) {
                            inData = false
                            val v = dataSb.toString().trim()
                            val coord = CellCoord(rowIdx, colIdx)
                            if (v.isNotEmpty() && !cells.containsKey(coord)) {
                                cells[coord] = CalcCell(
                                    rawInput = v,
                                    style = CellStyle(bold = rowIdx == 0 && FormulaEngine.parseNumber(v) == null)
                                )
                            }
                        }
                        "Cell" -> colIdx++
                        "Row" -> rowIdx++
                        "Worksheet" -> {
                            val maxRow = maxOf(50, (cells.keys.maxOfOrNull { it.row } ?: 0) + 12)
                            val maxCol = maxOf(26, (cells.keys.maxOfOrNull { it.col } ?: 0) + 4)
                            sheets.add(
                                CalcSheet(
                                    name = currentSheetName ?: "Hoja ${sheets.size + 1}",
                                    rowCount = maxRow,
                                    colCount = maxCol,
                                    cells = cells
                                )
                            )
                            currentSheetName = null
                        }
                    }
                }
                evt = parser.next()
            }
        }
        if (sheets.isEmpty()) return null
        return CalcWorkbook(title = title, format = format, sheets = sheets)
    }

    private fun normalizeSpreadsheetMlFormula(formula: String): String {
        val f = formula.trim()
        if (!f.startsWith("=")) return ""
        // Si usa sintaxis R1C1 compleja sin A1, devolver vacío para conservar el valor calculado en <Data>
        return if (Regex("R(\\[-?\\d+\\]|\\d+)?C(\\[-?\\d+\\]|\\d+)?").containsMatchIn(f)) "" else f
    }
}

// ==================== EXCEL CLÁSICO (.XLS / .XLT / .XLSB) ====================

object LegacyExcelCodec {

    fun readLegacyXls(bytes: ByteArray, title: String, format: DocumentFormat): CalcWorkbook {
        // Autodetectar por contenido real: muchos archivos .xls exportados son HTML, XML SpreadsheetML, XLSX ZIP o CSV/TSV
        if (OfficeFormatSniffer.isZipSignature(bytes)) {
            return CalcCodec.read(ByteArrayInputStream(bytes), title, DocumentFormat.XLSX)
                .copy(format = format)
        }

        val headText = OfficeFormatSniffer.decodeTextSmart(bytes.copyOfRange(0, minOf(bytes.size, 4096))).trimStart()
        val headLower = headText.lowercase()
        if (headLower.contains("<html") || headLower.contains("<table")) {
            val fullText = OfficeFormatSniffer.decodeTextSmart(bytes)
            HtmlMhtAndMarkdownCodec.parseHtmlTablesForCalc(fullText, title, format)?.let { return it }
        }
        if (headLower.startsWith("<?xml") || headLower.contains("<workbook")) {
            val fullText = OfficeFormatSniffer.decodeTextSmart(bytes)
            HtmlMhtAndMarkdownCodec.readSpreadsheetMlXml(fullText, title, format)?.let { return it }
        }

        val ole = Ole2CompoundReader.parse(bytes)
        if (ole != null) {
            val stream = ole.readStream("Workbook") ?: ole.readStream("Book")
            if (stream != null && stream.isNotEmpty()) {
                val parsed = parseBiffWorkbook(stream, title, format)
                if (parsed != null) return parsed
            }
        }

        // Si el .xls realmente es CSV o texto delimitado
        return CalcCodec.read(ByteArrayInputStream(bytes), title, DocumentFormat.CSV)
            .copy(format = format)
    }

    private class BiffRecord(val id: Int, val data: ByteArray)

    private fun readBiffRecords(stream: ByteArray): List<Pair<Int, BiffRecord>> {
        val list = mutableListOf<Pair<Int, BiffRecord>>()
        var pos = 0
        while (pos + 4 <= stream.size) {
            val id = Ole2CompoundReader.u16(stream, pos)
            val len = Ole2CompoundReader.u16(stream, pos + 2)
            val payloadStart = pos + 4
            if (payloadStart > stream.size) break
            val payloadEnd = minOf(stream.size, payloadStart + len)
            list.add(pos to BiffRecord(id, stream.copyOfRange(payloadStart, payloadEnd)))
            pos = payloadEnd
        }
        return list
    }

    private fun parseBiffWorkbook(stream: ByteArray, title: String, format: DocumentFormat): CalcWorkbook? {
        val records = readBiffRecords(stream)
        if (records.isEmpty()) return null

        var codepageCharset: Charset = OfficeFormatSniffer.windows1252Charset
        var date1904 = false
        var isBiff8 = true
        val sheetBounds = mutableListOf<Pair<Int, String>>() // offset -> name
        val sharedStrings = mutableListOf<String>()
        val formatsById = mutableMapOf<Int, String>()
        val xfFormatIds = mutableListOf<Int>()

        var idx = 0
        var bofDepth = 0
        while (idx < records.size) {
            val (_, rec) = records[idx]
            when (rec.id) {
                0x0809 -> { // BOF
                    if (rec.data.size >= 4) {
                        val vers = Ole2CompoundReader.u16(rec.data, 0)
                        val substreamType = Ole2CompoundReader.u16(rec.data, 2)
                        if (bofDepth == 0 && substreamType == 0x0005) {
                            isBiff8 = vers >= 0x0600
                        }
                    }
                    bofDepth++
                }
                0x000A -> { // EOF
                    bofDepth--
                    if (bofDepth <= 0 && sheetBounds.isNotEmpty()) {
                        idx++
                        break
                    }
                }
                0x0042 -> { // CODEPAGE
                    val cp = Ole2CompoundReader.u16(rec.data, 0)
                    codepageCharset = charsetForCodepage(cp)
                }
                0x0022 -> { // DATE1904
                    date1904 = Ole2CompoundReader.u16(rec.data, 0) != 0
                }
                0x041E -> { // FORMAT
                    if (rec.data.size >= 4) {
                        val fmtId = Ole2CompoundReader.u16(rec.data, 0)
                        val fmtStr = if (isBiff8 && rec.data.size >= 5) {
                            val cch = Ole2CompoundReader.u16(rec.data, 2)
                            val flags = Ole2CompoundReader.u8(rec.data, 4)
                            readFixedBiff8String(rec.data, 5, cch, (flags and 1) != 0, codepageCharset)
                        } else {
                            val cch = Ole2CompoundReader.u8(rec.data, 2)
                            readFixedBiff8String(rec.data, 3, cch, false, codepageCharset)
                        }
                        formatsById[fmtId] = fmtStr
                    }
                }
                0x00E0 -> { // XF
                    if (rec.data.size >= 4) {
                        xfFormatIds.add(Ole2CompoundReader.u16(rec.data, 2))
                    }
                }
                0x0085 -> { // BOUNDSHEET
                    if (rec.data.size >= 7) {
                        val offset = Ole2CompoundReader.i32(rec.data, 0)
                        val cch = Ole2CompoundReader.u8(rec.data, 6)
                        val name = if (isBiff8 && rec.data.size >= 8) {
                            val highByte = (Ole2CompoundReader.u8(rec.data, 7) and 0x01) != 0
                            readFixedBiff8String(rec.data, 8, cch, highByte, codepageCharset)
                        } else {
                            readFixedBiff8String(rec.data, 7, cch, false, codepageCharset)
                        }.ifBlank { "Hoja ${sheetBounds.size + 1}" }
                        sheetBounds.add(offset to name)
                    }
                }
                0x00FC -> { // SST + CONTINUE
                    val chunks = mutableListOf(rec.data)
                    var nextIdx = idx + 1
                    while (nextIdx < records.size && records[nextIdx].second.id == 0x003C) {
                        chunks.add(records[nextIdx].second.data)
                        nextIdx++
                    }
                    sharedStrings.addAll(parseBiff8Sst(chunks, codepageCharset))
                    idx = nextIdx - 1
                }
            }
            idx++
        }

        val offsetToRecordIndex = HashMap<Int, Int>(records.size)
        records.forEachIndexed { rIdx, (off, _) -> offsetToRecordIndex[off] = rIdx }

        val sheets = mutableListOf<CalcSheet>()
        if (sheetBounds.isEmpty()) {
            val singleCells = parseSingleBiffSheet(
                records, 0, sharedStrings, xfFormatIds, formatsById, isBiff8, date1904, codepageCharset
            )
            if (singleCells.isEmpty()) return null
            val maxRow = maxOf(50, (singleCells.keys.maxOfOrNull { it.row } ?: 0) + 12)
            val maxCol = maxOf(26, (singleCells.keys.maxOfOrNull { it.col } ?: 0) + 4)
            sheets.add(CalcSheet(name = "Hoja 1", rowCount = maxRow, colCount = maxCol, cells = singleCells))
        } else {
            sheetBounds.forEach { (sheetOffset, sheetName) ->
                val startRec = offsetToRecordIndex[sheetOffset] ?: return@forEach
                val cells = parseSingleBiffSheet(
                    records, startRec, sharedStrings, xfFormatIds, formatsById, isBiff8, date1904, codepageCharset
                )
                val maxRow = maxOf(50, (cells.keys.maxOfOrNull { it.row } ?: 0) + 12)
                val maxCol = maxOf(26, (cells.keys.maxOfOrNull { it.col } ?: 0) + 4)
                sheets.add(CalcSheet(name = sheetName, rowCount = maxRow, colCount = maxCol, cells = cells))
            }
        }

        return CalcWorkbook(
            title = title,
            format = format,
            sheets = sheets.ifEmpty { listOf(CalcSheet(name = "Hoja 1")) }
        )
    }

    private fun parseSingleBiffSheet(
        records: List<Pair<Int, BiffRecord>>,
        startIdx: Int,
        sharedStrings: List<String>,
        xfFormatIds: List<Int>,
        formatsById: Map<Int, String>,
        isBiff8: Boolean,
        date1904: Boolean,
        charset: Charset
    ): Map<CellCoord, CalcCell> {
        val cells = mutableMapOf<CellCoord, CalcCell>()
        var pendingFormulaCoord: CellCoord? = null
        var pendingFormulaXf = 0
        var i = startIdx
        var started = false

        while (i < records.size) {
            val rec = records[i].second
            when (rec.id) {
                0x0809 -> started = true
                0x000A -> if (started) break
                0x00FD -> if (rec.data.size >= 10) { // LABELSST
                    val row = Ole2CompoundReader.u16(rec.data, 0)
                    val col = Ole2CompoundReader.u16(rec.data, 2)
                    val sstIdx = Ole2CompoundReader.i32(rec.data, 6)
                    val str = sharedStrings.getOrElse(sstIdx) { "" }
                    if (str.isNotEmpty()) {
                        cells[CellCoord(row, col)] = CalcCell(
                            rawInput = str,
                            style = CellStyle(bold = row == 0 && FormulaEngine.parseNumber(str) == null)
                        )
                    }
                    pendingFormulaCoord = null
                }
                0x0204, 0x00D6 -> if (rec.data.size >= 8) { // LABEL / RSTRING
                    val row = Ole2CompoundReader.u16(rec.data, 0)
                    val col = Ole2CompoundReader.u16(rec.data, 2)
                    val cch = Ole2CompoundReader.u16(rec.data, 6)
                    val str = if (isBiff8 && rec.data.size >= 9) {
                        val highByte = (Ole2CompoundReader.u8(rec.data, 8) and 1) != 0
                        readFixedBiff8String(rec.data, 9, cch, highByte, charset)
                    } else {
                        readFixedBiff8String(rec.data, 8, cch, false, charset)
                    }
                    if (str.isNotEmpty()) {
                        cells[CellCoord(row, col)] = CalcCell(
                            rawInput = str,
                            style = CellStyle(bold = row == 0 && FormulaEngine.parseNumber(str) == null)
                        )
                    }
                    pendingFormulaCoord = null
                }
                0x0203 -> if (rec.data.size >= 14) { // NUMBER
                    val row = Ole2CompoundReader.u16(rec.data, 0)
                    val col = Ole2CompoundReader.u16(rec.data, 2)
                    val xf = Ole2CompoundReader.u16(rec.data, 4)
                    val num = Ole2CompoundReader.f64(rec.data, 6)
                    cells[CellCoord(row, col)] = numericToCalcCell(num, xf, xfFormatIds, formatsById, date1904)
                    pendingFormulaCoord = null
                }
                0x027E -> if (rec.data.size >= 10) { // RK
                    val row = Ole2CompoundReader.u16(rec.data, 0)
                    val col = Ole2CompoundReader.u16(rec.data, 2)
                    val xf = Ole2CompoundReader.u16(rec.data, 4)
                    val rk = Ole2CompoundReader.i32(rec.data, 6)
                    val num = decodeRk(rk)
                    cells[CellCoord(row, col)] = numericToCalcCell(num, xf, xfFormatIds, formatsById, date1904)
                    pendingFormulaCoord = null
                }
                0x00BD -> if (rec.data.size >= 10) { // MULRK
                    val row = Ole2CompoundReader.u16(rec.data, 0)
                    val colFirst = Ole2CompoundReader.u16(rec.data, 2)
                    val colLast = Ole2CompoundReader.u16(rec.data, rec.data.size - 2)
                    var pos = 4
                    for (col in colFirst..colLast) {
                        if (pos + 6 > rec.data.size - 2) break
                        val xf = Ole2CompoundReader.u16(rec.data, pos)
                        val rk = Ole2CompoundReader.i32(rec.data, pos + 2)
                        cells[CellCoord(row, col)] = numericToCalcCell(decodeRk(rk), xf, xfFormatIds, formatsById, date1904)
                        pos += 6
                    }
                    pendingFormulaCoord = null
                }
                0x0205 -> if (rec.data.size >= 8) { // BOOLERR
                    val row = Ole2CompoundReader.u16(rec.data, 0)
                    val col = Ole2CompoundReader.u16(rec.data, 2)
                    val valByte = Ole2CompoundReader.u8(rec.data, 6)
                    val isErr = Ole2CompoundReader.u8(rec.data, 7) != 0
                    val str = if (isErr) "#ERROR" else if (valByte != 0) "VERDADERO" else "FALSO"
                    cells[CellCoord(row, col)] = CalcCell(rawInput = str)
                    pendingFormulaCoord = null
                }
                0x0006 -> if (rec.data.size >= 20) { // FORMULA (valor cacheado + siguiente STRING si aplica)
                    val row = Ole2CompoundReader.u16(rec.data, 0)
                    val col = Ole2CompoundReader.u16(rec.data, 2)
                    val xf = Ole2CompoundReader.u16(rec.data, 4)
                    val coord = CellCoord(row, col)
                    val b6 = Ole2CompoundReader.u8(rec.data, 12)
                    val b7 = Ole2CompoundReader.u8(rec.data, 13)
                    if (b6 == 0xFF && b7 == 0xFF) {
                        when (Ole2CompoundReader.u8(rec.data, 6)) {
                            0 -> { // STRING siguiente en registro 0x0207
                                pendingFormulaCoord = coord
                                pendingFormulaXf = xf
                            }
                            1 -> {
                                val bVal = Ole2CompoundReader.u8(rec.data, 8)
                                cells[coord] = CalcCell(rawInput = if (bVal != 0) "VERDADERO" else "FALSO")
                                pendingFormulaCoord = null
                            }
                            2 -> {
                                cells[coord] = CalcCell(rawInput = "#ERROR")
                                pendingFormulaCoord = null
                            }
                            else -> pendingFormulaCoord = null
                        }
                    } else {
                        val cachedNum = Ole2CompoundReader.f64(rec.data, 6)
                        if (!cachedNum.isNaN() && !cachedNum.isInfinite()) {
                            cells[coord] = numericToCalcCell(cachedNum, xf, xfFormatIds, formatsById, date1904)
                        }
                        pendingFormulaCoord = null
                    }
                }
                0x0207 -> { // STRING resultado de FORMULA anterior
                    val target = pendingFormulaCoord
                    if (target != null && rec.data.size >= 2) {
                        val cch = Ole2CompoundReader.u16(rec.data, 0)
                        val str = if (isBiff8 && rec.data.size >= 3) {
                            val high = (Ole2CompoundReader.u8(rec.data, 2) and 1) != 0
                            readFixedBiff8String(rec.data, 3, cch, high, charset)
                        } else {
                            readFixedBiff8String(rec.data, 2, cch, false, charset)
                        }
                        if (str.isNotEmpty()) {
                            val numFmt = styleForXf(pendingFormulaXf, xfFormatIds, formatsById).first
                            cells[target] = CalcCell(
                                rawInput = str,
                                style = CellStyle(numberFormat = numFmt)
                            )
                        }
                    }
                    pendingFormulaCoord = null
                }
            }
            i++
        }
        return cells
    }

    private class BiffSstCursor(private val chunks: List<ByteArray>) {
        private var chunkIdx = 0
        private var offset = 8 // saltar cstTotal(4) y cstUnique(4)

        fun hasMore(): Boolean {
            while (chunkIdx < chunks.size && offset >= chunks[chunkIdx].size) {
                chunkIdx++
                offset = 0
            }
            return chunkIdx < chunks.size
        }

        private fun ensureChunk(): Boolean = hasMore()

        fun readByte(): Int {
            if (!ensureChunk()) return 0
            return chunks[chunkIdx][offset++].toInt() and 0xFF
        }

        fun readU16(): Int = readByte() or (readByte() shl 8)

        fun readI32(): Int = readByte() or (readByte() shl 8) or (readByte() shl 16) or (readByte() shl 24)

        fun skipBytes(count: Int) {
            var remaining = count
            while (remaining > 0 && ensureChunk()) {
                val avail = chunks[chunkIdx].size - offset
                val take = minOf(remaining, avail)
                offset += take
                remaining -= take
            }
        }

        fun readStringChars(charCount: Int, startHighByte: Boolean, charset: Charset): String {
            var isUtf16 = startHighByte
            val out = StringBuilder(charCount)
            val latinBuf = ByteArrayOutputStream()
            var remaining = charCount

            fun flushLatin() {
                if (latinBuf.size() > 0) {
                    out.append(String(latinBuf.toByteArray(), charset))
                    latinBuf.reset()
                }
            }

            while (remaining > 0 && chunkIdx < chunks.size) {
                if (offset >= chunks[chunkIdx].size) {
                    chunkIdx++
                    offset = 0
                    if (chunkIdx >= chunks.size) break
                    // Al cruzar un límite CONTINUE dentro de caracteres, el primer byte indica la codificación
                    if (offset < chunks[chunkIdx].size) {
                        flushLatin()
                        isUtf16 = (chunks[chunkIdx][offset++].toInt() and 0x01) != 0
                    }
                    continue
                }
                if (isUtf16) {
                    flushLatin()
                    val lo = readByte()
                    val hi = readByte()
                    out.append((lo or (hi shl 8)).toChar())
                } else {
                    latinBuf.write(chunks[chunkIdx][offset++].toInt() and 0xFF)
                }
                remaining--
            }
            flushLatin()
            return out.toString()
        }
    }

    private fun parseBiff8Sst(chunks: List<ByteArray>, charset: Charset): List<String> {
        if (chunks.isEmpty() || chunks[0].size < 8) return emptyList()
        val uniqueCount = Ole2CompoundReader.i32(chunks[0], 4).coerceIn(0, 200_000)
        val cursor = BiffSstCursor(chunks)
        val out = ArrayList<String>(uniqueCount.coerceAtMost(4096))

        for (i in 0 until uniqueCount) {
            if (!cursor.hasMore()) break
            val cch = cursor.readU16()
            val grbit = cursor.readByte()
            val isUtf16 = (grbit and 0x01) != 0
            val hasExt = (grbit and 0x04) != 0
            val hasRich = (grbit and 0x08) != 0
            val cRun = if (hasRich) cursor.readU16() else 0
            val cbExt = if (hasExt) cursor.readI32().coerceAtLeast(0) else 0
            val text = cursor.readStringChars(cch, isUtf16, charset)
            if (cRun > 0) cursor.skipBytes(cRun * 4)
            if (cbExt > 0) cursor.skipBytes(cbExt)
            out.add(text)
        }
        return out
    }

    private fun readFixedBiff8String(
        data: ByteArray,
        offset: Int,
        cch: Int,
        isUtf16: Boolean,
        charset: Charset
    ): String {
        if (offset < 0 || offset >= data.size || cch <= 0) return ""
        return if (isUtf16) {
            val byteLen = minOf(cch * 2, data.size - offset) and 0x7FFFFFFE
            String(data, offset, byteLen, StandardCharsets.UTF_16LE)
        } else {
            val byteLen = minOf(cch, data.size - offset)
            String(data, offset, byteLen, charset)
        }
    }

    private fun decodeRk(rk: Int): Double {
        val div100 = (rk and 0x01) != 0
        val isInt = (rk and 0x02) != 0
        val base = if (isInt) {
            (rk shr 2).toDouble()
        } else {
            java.lang.Double.longBitsToDouble((rk.toLong() and -4L) shl 32)
        }
        return if (div100) base / 100.0 else base
    }

    private fun styleForXf(
        xfIdx: Int,
        xfFormatIds: List<Int>,
        formatsById: Map<Int, String>
    ): Pair<CellNumberFormat, Boolean> {
        val fmtId = xfFormatIds.getOrElse(xfIdx) { 0 }
        val fmtStr = formatsById[fmtId].orEmpty().lowercase()
        val isDate = fmtId in 14..22 || fmtId in 45..47 ||
            (fmtStr.isNotEmpty() && (fmtStr.contains("yy") || fmtStr.contains("dd") || fmtStr.contains("mm/")))
        val numFmt = when {
            fmtId in listOf(9, 10) || fmtStr.contains('%') -> CellNumberFormat.PERCENT
            fmtId in listOf(5, 6, 7, 8, 41, 42, 43, 44) || fmtStr.contains('€') || fmtStr.contains('$') ->
                CellNumberFormat.CURRENCY
            fmtId in listOf(1, 2, 3, 4, 37, 38, 39, 40) -> CellNumberFormat.NUMBER
            else -> CellNumberFormat.GENERAL
        }
        return numFmt to isDate
    }

    private fun numericToCalcCell(
        num: Double,
        xfIdx: Int,
        xfFormatIds: List<Int>,
        formatsById: Map<Int, String>,
        date1904: Boolean
    ): CalcCell {
        val (numFmt, isDate) = styleForXf(xfIdx, xfFormatIds, formatsById)
        if (isDate && num in 1.0..100000.0) {
            return CalcCell(rawInput = formatExcelSerialDate(num, date1904))
        }
        val cleanStr = formatRawExcelNumber(num)
        return CalcCell(
            rawInput = cleanStr,
            style = CellStyle(
                numberFormat = numFmt,
                align = if (numFmt != CellNumberFormat.GENERAL) TextAlignOption.RIGHT else TextAlignOption.LEFT
            )
        )
    }

    private fun formatRawExcelNumber(num: Double): String {
        val rounded = num.roundToLong()
        return if (abs(num - rounded.toDouble()) < 1e-9) {
            rounded.toString()
        } else {
            num.toString()
        }
    }

    private fun formatExcelSerialDate(serial: Double, date1904: Boolean): String {
        var days = serial.toInt()
        if (!date1904 && days > 59) days -= 1 // bug histórico bisiesto 1900 en Excel
        val cal = Calendar.getInstance(TimeZone.getTimeZone("Europe/Madrid"), EsFormat.spanishLocale).apply {
            set(if (date1904) 1904 else 1899, Calendar.DECEMBER, if (date1904) 31 else 31, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.DAY_OF_YEAR, days)
        }
        return EsFormat.formatShortDate(cal.timeInMillis)
    }

    private fun charsetForCodepage(cp: Int): Charset = when (cp) {
        65001 -> StandardCharsets.UTF_8
        1200 -> StandardCharsets.UTF_16LE
        28591 -> StandardCharsets.ISO_8859_1
        else -> OfficeFormatSniffer.windows1252Charset
    }

    // -------------------- XLSB (BIFF12 ZIP BINARY) --------------------

    fun readXlsb(entries: Map<String, ByteArray>, title: String, format: DocumentFormat): CalcWorkbook {
        val sharedStrings = entries["xl/sharedStrings.bin"]?.let { parseXlsbSharedStrings(it) } ?: emptyList()
        val sheetNames = entries["xl/workbook.bin"]?.let { parseXlsbSheetNames(it) } ?: listOf("Hoja 1")

        val worksheetKeys = entries.keys
            .filter { Regex("^xl/worksheets/sheet\\d+\\.bin$", RegexOption.IGNORE_CASE).matches(it) }
            .sortedBy { name ->
                Regex("sheet(\\d+)\\.bin", RegexOption.IGNORE_CASE).find(name)?.groupValues?.get(1)?.toIntOrNull() ?: 0
            }

        val sheets = worksheetKeys.mapIndexed { idx, key ->
            val bytes = entries[key]
            val cells = if (bytes != null) parseXlsbSheet(bytes, sharedStrings) else emptyMap()
            val maxRow = maxOf(50, (cells.keys.maxOfOrNull { it.row } ?: 0) + 12)
            val maxCol = maxOf(26, (cells.keys.maxOfOrNull { it.col } ?: 0) + 4)
            CalcSheet(
                name = sheetNames.getOrElse(idx) { "Hoja ${idx + 1}" },
                rowCount = maxRow,
                colCount = maxCol,
                cells = cells
            )
        }

        return CalcWorkbook(
            title = title,
            format = format,
            sheets = sheets.ifEmpty { listOf(CalcSheet(name = "Hoja 1")) }
        )
    }

    private class Biff12Stream(private val data: ByteArray) {
        var pos = 0

        fun hasNext(): Boolean = pos < data.size

        fun readRecordId(): Int {
            var id = 0
            var shift = 0
            while (pos < data.size) {
                val b = data[pos++].toInt() and 0xFF
                id = id or ((b and 0x7F) shl shift)
                if ((b and 0x80) == 0) break
                shift += 7
                if (shift > 21) break
            }
            return id
        }

        fun readRecordLen(): Int {
            var len = 0
            var shift = 0
            while (pos < data.size) {
                val b = data[pos++].toInt() and 0xFF
                len = len or ((b and 0x7F) shl shift)
                if ((b and 0x80) == 0) break
                shift += 7
                if (shift > 28) break
            }
            return len.coerceAtMost(data.size - pos).coerceAtLeast(0)
        }

        fun readSlice(len: Int): ByteArray {
            val end = minOf(data.size, pos + len)
            val out = data.copyOfRange(pos, end)
            pos = end
            return out
        }
    }

    private fun readXlWideString(b: ByteArray, offset: Int): String {
        if (offset + 4 > b.size) return ""
        val cch = Ole2CompoundReader.i32(b, offset).coerceAtLeast(0)
        val byteLen = minOf(cch * 2, b.size - (offset + 4)) and 0x7FFFFFFE
        if (byteLen <= 0) return ""
        return String(b, offset + 4, byteLen, StandardCharsets.UTF_16LE)
    }

    private fun parseXlsbSheetNames(bytes: ByteArray): List<String> {
        val names = mutableListOf<String>()
        val s = Biff12Stream(bytes)
        while (s.hasNext()) {
            val id = s.readRecordId()
            val len = s.readRecordLen()
            val payload = s.readSlice(len)
            if (id == 0x009C && payload.size >= 16) { // BrtBundleSh
                // dwHsState(4), iTabID(4), relId(wide string 4+cch*2), strName(wide string)
                val relCch = Ole2CompoundReader.i32(payload, 8).coerceAtLeast(0)
                val nameOff = 12 + (if (relCch == -1) 0 else relCch * 2)
                val sheetName = readXlWideString(payload, nameOff).ifBlank { "Hoja ${names.size + 1}" }
                names.add(sheetName)
            }
        }
        return names
    }

    private fun parseXlsbSharedStrings(bytes: ByteArray): List<String> {
        val out = mutableListOf<String>()
        val s = Biff12Stream(bytes)
        while (s.hasNext()) {
            val id = s.readRecordId()
            val len = s.readRecordLen()
            val payload = s.readSlice(len)
            if (id == 0x0013 && payload.size >= 5) { // BrtSSTItem: flags(1) + XlWideString(offset 1)
                out.add(readXlWideString(payload, 1))
            }
        }
        return out
    }

    private fun parseXlsbSheet(bytes: ByteArray, sharedStrings: List<String>): Map<CellCoord, CalcCell> {
        val cells = mutableMapOf<CellCoord, CalcCell>()
        val s = Biff12Stream(bytes)
        var currentRow = 0
        while (s.hasNext()) {
            val id = s.readRecordId()
            val len = s.readRecordLen()
            val p = s.readSlice(len)
            when (id) {
                0x0000 -> if (p.size >= 4) { // BrtRowHdr
                    currentRow = Ole2CompoundReader.i32(p, 0).coerceAtLeast(0)
                }
                0x0002 -> if (p.size >= 12) { // BrtCellRk
                    val col = Ole2CompoundReader.i32(p, 0)
                    val rk = Ole2CompoundReader.i32(p, 8)
                    if (col >= 0) cells[CellCoord(currentRow, col)] = CalcCell(rawInput = formatRawExcelNumber(decodeRk(rk)))
                }
                0x0004, 0x000A -> if (p.size >= 9) { // BrtCellBool / BrtFmlaBool
                    val col = Ole2CompoundReader.i32(p, 0)
                    val v = Ole2CompoundReader.u8(p, 8) != 0
                    if (col >= 0) cells[CellCoord(currentRow, col)] = CalcCell(rawInput = if (v) "VERDADERO" else "FALSO")
                }
                0x0005, 0x0009 -> if (p.size >= 16) { // BrtCellReal / BrtFmlaNum
                    val col = Ole2CompoundReader.i32(p, 0)
                    val num = Ole2CompoundReader.f64(p, 8)
                    if (col >= 0 && !num.isNaN()) {
                        cells[CellCoord(currentRow, col)] = CalcCell(rawInput = formatRawExcelNumber(num))
                    }
                }
                0x0006, 0x0008 -> if (p.size >= 12) { // BrtCellSt / BrtFmlaString
                    val col = Ole2CompoundReader.i32(p, 0)
                    val str = readXlWideString(p, 8)
                    if (col >= 0 && str.isNotEmpty()) cells[CellCoord(currentRow, col)] = CalcCell(rawInput = str)
                }
                0x0007 -> if (p.size >= 12) { // BrtCellIsst
                    val col = Ole2CompoundReader.i32(p, 0)
                    val sstIdx = Ole2CompoundReader.i32(p, 8)
                    val str = sharedStrings.getOrElse(sstIdx) { "" }
                    if (col >= 0 && str.isNotEmpty()) {
                        cells[CellCoord(currentRow, col)] = CalcCell(
                            rawInput = str,
                            style = CellStyle(bold = currentRow == 0 && FormulaEngine.parseNumber(str) == null)
                        )
                    }
                }
            }
        }
        return cells
    }
}

// ==================== POWERPOINT CLÁSICO (.PPT / .POT / .PPS) ====================

object LegacyPowerPointCodec {

    private const val RT_DOCUMENT = 1000
    private const val RT_SLIDE = 1006
    private const val RT_SLIDE_PERSIST_ATOM = 1011
    private const val RT_TEXT_HEADER_ATOM = 3999
    private const val RT_TEXT_CHARS_ATOM = 4000
    private const val RT_TEXT_BYTES_ATOM = 4008
    private const val RT_SLIDE_LIST_WITH_TEXT = 4080

    private data class PptRawSlide(
        val elements: MutableList<Pair<Int, String>> = mutableListOf(),
        val notes: StringBuilder = StringBuilder()
    )

    fun read(bytes: ByteArray, title: String, format: DocumentFormat): ImpressPresentation {
        if (OfficeFormatSniffer.isZipSignature(bytes)) {
            val sniffed = OfficeFormatSniffer.sniffZipFormat(bytes, format)
            if (sniffed == DocumentFormat.ODP || sniffed == DocumentFormat.OTP) {
                return ImpressCodec.read(ByteArrayInputStream(bytes), title, DocumentFormat.ODP).copy(format = format)
            }
            return ImpressCodec.read(ByteArrayInputStream(bytes), title, DocumentFormat.PPTX).copy(format = format)
        }

        val ole = Ole2CompoundReader.parse(bytes)
        val pptStream = ole?.readStream("PowerPoint Document")
        val slides = if (pptStream != null && pptStream.size >= 8) {
            parsePptDocumentStream(pptStream)
        } else emptyList()

        return ImpressPresentation(
            title = title,
            format = format,
            slides = slides.ifEmpty {
                listOf(
                    SlideItem(
                        layout = SlideLayoutType.TITLE_SLIDE,
                        elements = listOf(
                            SlideElement(kind = SlideElementKind.TITLE, text = title),
                            SlideElement(kind = SlideElementKind.SUBTITLE, text = "Presentación importada (.${format.extension})")
                        )
                    )
                )
            }
        )
    }

    private fun parsePptDocumentStream(stream: ByteArray): List<SlideItem> {
        val mainSlides = mutableListOf<PptRawSlide>()
        val notesSlides = mutableListOf<PptRawSlide>()
        val looseSlideContainers = mutableListOf<PptRawSlide>()

        fun walkRecords(start: Int, end: Int, listInstanceContext: Int, inDocument: Boolean, inSlideRecord: PptRawSlide?) {
            var pos = start
            var lastTextType = 1
            var activeListSlide: PptRawSlide? = inSlideRecord

            while (pos + 8 <= end) {
                val verInst = Ole2CompoundReader.u16(stream, pos)
                val recType = Ole2CompoundReader.u16(stream, pos + 2)
                val recLen = Ole2CompoundReader.i32(stream, pos + 4).coerceAtLeast(0)
                val payloadStart = pos + 8
                val payloadEnd = minOf(end, payloadStart + recLen)
                val isContainer = (verInst and 0x000F) == 0x000F
                val instance = (verInst ushr 4) and 0x0FFF

                if (isContainer) {
                    when (recType) {
                        RT_DOCUMENT -> {
                            walkRecords(payloadStart, payloadEnd, -1, true, null)
                        }
                        RT_SLIDE_LIST_WITH_TEXT -> {
                            walkRecords(payloadStart, payloadEnd, instance, inDocument, null)
                        }
                        RT_SLIDE -> {
                            val boxSlide = PptRawSlide()
                            walkRecords(payloadStart, payloadEnd, 99, inDocument, boxSlide)
                            if (boxSlide.elements.isNotEmpty()) {
                                looseSlideContainers.add(boxSlide)
                            }
                        }
                        else -> {
                            walkRecords(payloadStart, payloadEnd, listInstanceContext, inDocument, activeListSlide)
                        }
                    }
                } else {
                    when (recType) {
                        RT_SLIDE_PERSIST_ATOM -> {
                            if (listInstanceContext == 0) {
                                activeListSlide = PptRawSlide()
                                mainSlides.add(activeListSlide)
                            } else if (listInstanceContext == 2) {
                                activeListSlide = PptRawSlide()
                                notesSlides.add(activeListSlide)
                            }
                        }
                        RT_TEXT_HEADER_ATOM -> {
                            if (payloadStart + 4 <= payloadEnd) {
                                lastTextType = Ole2CompoundReader.i32(stream, payloadStart)
                            }
                        }
                        RT_TEXT_CHARS_ATOM, RT_TEXT_BYTES_ATOM -> {
                            val rawTxt = if (recType == RT_TEXT_CHARS_ATOM) {
                                val len = (payloadEnd - payloadStart) and 0x7FFFFFFE
                                String(stream, payloadStart, len, StandardCharsets.UTF_16LE)
                            } else {
                                String(stream, payloadStart, payloadEnd - payloadStart, OfficeFormatSniffer.windows1252Charset)
                            }
                            val clean = rawTxt.replace('\r', '\n').replace('\u000B', '\n').trim()
                            if (clean.isNotEmpty()) {
                                when {
                                    listInstanceContext == 0 && activeListSlide != null -> {
                                        activeListSlide.elements.add(lastTextType to clean)
                                    }
                                    listInstanceContext == 2 && activeListSlide != null -> {
                                        if (activeListSlide.notes.isNotEmpty()) activeListSlide.notes.append('\n')
                                        activeListSlide.notes.append(clean)
                                    }
                                    listInstanceContext == 99 && inSlideRecord != null -> {
                                        inSlideRecord.elements.add(lastTextType to clean)
                                    }
                                }
                            }
                        }
                    }
                }
                if (payloadEnd <= pos) break
                pos = payloadEnd
            }
        }

        walkRecords(0, stream.size, -1, false, null)

        val chosenSlides = when {
            mainSlides.any { it.elements.isNotEmpty() } -> mainSlides
            else -> looseSlideContainers
        }

        return chosenSlides.mapIndexed { idx, raw ->
            val elements = raw.elements.mapIndexed { elIdx, (txtType, txt) ->
                val kind = when (txtType) {
                    0, 4, 6 -> SlideElementKind.TITLE
                    else -> when {
                        elIdx == 0 -> SlideElementKind.TITLE
                        idx == 0 && elIdx == 1 -> SlideElementKind.SUBTITLE
                        txt.contains('\n') -> SlideElementKind.BULLETS
                        else -> SlideElementKind.BODY
                    }
                }
                SlideElement(kind = kind, text = txt)
            }.ifEmpty {
                listOf(SlideElement(kind = SlideElementKind.TITLE, text = "Diapositiva ${idx + 1}"))
            }

            val notes = notesSlides.getOrNull(idx)?.notes?.toString()?.trim().orEmpty()
            val layout = when {
                idx == 0 && elements.size <= 2 -> SlideLayoutType.TITLE_SLIDE
                elements.size >= 3 -> SlideLayoutType.TWO_COLUMNS
                else -> SlideLayoutType.TITLE_AND_CONTENT
            }
            SlideItem(layout = layout, elements = elements, speakerNotes = notes)
        }
    }
}
