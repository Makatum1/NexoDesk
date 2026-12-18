package com.example.engine

import android.util.Xml
import com.example.model.CalcCell
import com.example.model.CalcSheet
import com.example.model.CalcWorkbook
import com.example.model.CellCoord
import com.example.model.CellNumberFormat
import com.example.model.CellStyle
import com.example.model.DocumentFormat
import com.example.model.TextAlignOption
import org.xmlpull.v1.XmlPullParser
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.nio.charset.StandardCharsets
import java.util.zip.ZipOutputStream

object CalcCodec {

    fun read(file: File, format: DocumentFormat): CalcWorkbook {
        FileInputStream(file).use { input ->
            return read(input, file.nameWithoutExtension, format)
        }
    }

    fun read(input: InputStream, title: String, format: DocumentFormat): CalcWorkbook {
        val bytes = input.readBytes()
        return when (format) {
            DocumentFormat.XLSX, DocumentFormat.XLSM, DocumentFormat.XLTX, DocumentFormat.XLTM -> {
                if (OfficeFormatSniffer.isZipSignature(bytes)) {
                    readXlsx(ByteArrayInputStream(bytes), title).copy(format = format)
                } else {
                    LegacyExcelCodec.readLegacyXls(bytes, title, format)
                }
            }
            DocumentFormat.XLSB -> {
                if (OfficeFormatSniffer.isZipSignature(bytes)) {
                    val entries = WriterCodec.readZipEntries(ByteArrayInputStream(bytes))
                    LegacyExcelCodec.readXlsb(entries, title, format)
                } else {
                    LegacyExcelCodec.readLegacyXls(bytes, title, format)
                }
            }
            DocumentFormat.XLS, DocumentFormat.XLT -> LegacyExcelCodec.readLegacyXls(bytes, title, format)
            DocumentFormat.ODS, DocumentFormat.OTS -> readOds(ByteArrayInputStream(bytes), title).copy(format = format)
            DocumentFormat.XML -> {
                val xml = OfficeFormatSniffer.decodeTextSmart(bytes)
                HtmlMhtAndMarkdownCodec.readSpreadsheetMlXml(xml, title, format)
                    ?: readCsvBytes(bytes, title, format)
            }
            else -> readCsvBytes(bytes, title, format)
        }
    }

    fun write(workbook: CalcWorkbook, file: File) {
        file.parentFile?.mkdirs()
        FileOutputStream(file).use { output ->
            write(workbook, output)
        }
    }

    fun write(workbook: CalcWorkbook, output: OutputStream) {
        when (workbook.format) {
            DocumentFormat.XLSX, DocumentFormat.XLSM, DocumentFormat.XLTX, DocumentFormat.XLTM -> writeXlsx(workbook, output)
            DocumentFormat.ODS, DocumentFormat.OTS -> writeOds(workbook, output)
            DocumentFormat.TSV -> writeDelimited(workbook, output, '\t')
            else -> writeDelimited(workbook, output, ';')
        }
    }

    // ==================== CSV / TSV ====================

    private fun readCsvBytes(bytes: ByteArray, title: String, format: DocumentFormat): CalcWorkbook {
        val text = OfficeFormatSniffer.decodeTextSmart(bytes)
        val lines = text.lines().filter { it.isNotEmpty() }
        val firstLine = lines.firstOrNull().orEmpty()
        val delimiter = when {
            format == DocumentFormat.TSV -> '\t'
            firstLine.contains('\t') && !firstLine.contains(';') && !firstLine.contains(',') -> '\t'
            firstLine.contains(';') && !firstLine.contains(',') -> ';'
            else -> ','
        }
        val cells = mutableMapOf<CellCoord, CalcCell>()
        var maxCol = 10
        lines.forEachIndexed { r, line ->
            val values = parseCsvLine(line, delimiter)
            maxCol = maxOf(maxCol, values.size + 2)
            values.forEachIndexed { c, value ->
                if (value.isNotEmpty()) {
                    cells[CellCoord(r, c)] = CalcCell(
                        rawInput = value,
                        style = CellStyle(bold = r == 0 && FormulaEngine.parseNumber(value) == null)
                    )
                }
            }
        }
        return CalcWorkbook(
            title = title,
            format = format,
            sheets = listOf(
                CalcSheet(
                    name = "Hoja 1",
                    rowCount = maxOf(32, lines.size + 10),
                    colCount = maxCol,
                    cells = cells
                )
            )
        )
    }

    private fun parseCsvLine(line: String, delimiter: Char): List<String> {
        val result = mutableListOf<String>()
        val cur = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val c = line[i]
            if (c == '"') {
                if (inQuotes && i + 1 < line.length && line[i + 1] == '"') {
                    cur.append('"')
                    i++
                } else {
                    inQuotes = !inQuotes
                }
            } else if (c == delimiter && !inQuotes) {
                result.add(cur.toString())
                cur.clear()
            } else {
                cur.append(c)
            }
            i++
        }
        result.add(cur.toString())
        return result
    }

    private fun writeDelimited(workbook: CalcWorkbook, output: OutputStream, delimiter: Char) {
        val sheet = workbook.sheets.getOrNull(workbook.activeSheetIndex) ?: workbook.sheets.firstOrNull() ?: return
        val maxRow = sheet.cells.keys.maxOfOrNull { it.row } ?: 0
        val maxCol = sheet.cells.keys.maxOfOrNull { it.col } ?: 0
        val sb = StringBuilder()
        for (r in 0..maxRow) {
            val rowVals = (0..maxCol).map { c ->
                val v = FormulaEngine.evaluateCell(sheet, CellCoord(r, c)).displayValue
                if (v.contains(delimiter) || v.contains(';') || v.contains(',') || v.contains('"') || v.contains('\n')) {
                    "\"${v.replace("\"", "\"\"")}\""
                } else v
            }
            sb.append(rowVals.joinToString(delimiter.toString())).append('\n')
        }
        output.write(sb.toString().toByteArray(StandardCharsets.UTF_8))
    }

    // ==================== XLSX (OOXML) ====================

    private fun readXlsx(input: InputStream, title: String): CalcWorkbook {
        val entries = WriterCodec.readZipEntries(input)
        val sharedStrings = entries["xl/sharedStrings.xml"]?.let { parseSharedStrings(it) } ?: emptyList()

        val sheetMeta = entries["xl/workbook.xml"]?.let { parseWorkbookSheetNames(it) }
            ?: listOf("Hoja 1" to "rId1")
        val relTargets = entries["xl/_rels/workbook.xml.rels"]?.let { parseRelTargets(it) } ?: emptyMap()

        val sheets = mutableListOf<CalcSheet>()
        sheetMeta.forEachIndexed { idx, (name, rId) ->
            val target = (relTargets[rId] ?: "worksheets/sheet${idx + 1}.xml").removePrefix("/")
            val fullPath = if (target.startsWith("xl/")) target else "xl/$target"
            val sheetBytes = entries[fullPath] ?: entries["xl/worksheets/sheet${idx + 1}.xml"]
            val cells = if (sheetBytes != null) parseXlsxSheet(sheetBytes, sharedStrings) else emptyMap()
            val maxRow = maxOf(50, (cells.keys.maxOfOrNull { it.row } ?: 0) + 12)
            val maxCol = maxOf(26, (cells.keys.maxOfOrNull { it.col } ?: 0) + 4)
            sheets.add(CalcSheet(name = name, rowCount = maxRow, colCount = maxCol, cells = cells))
        }

        return CalcWorkbook(
            title = title,
            format = DocumentFormat.XLSX,
            sheets = sheets.ifEmpty { listOf(CalcSheet(name = "Hoja 1")) }
        )
    }

    private fun parseSharedStrings(bytes: ByteArray): List<String> {
        val list = mutableListOf<String>()
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(ByteArrayInputStream(bytes), "UTF-8")
        var inSi = false
        var inRPh = false
        val cur = StringBuilder()
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    when (WriterCodec.localName(parser.name)) {
                        "si" -> { inSi = true; inRPh = false; cur.clear() }
                        "rPh" -> inRPh = true
                        "t" -> if (inSi && !inRPh) cur.append(parser.nextText())
                    }
                }
                XmlPullParser.END_TAG -> {
                    when (WriterCodec.localName(parser.name)) {
                        "rPh" -> inRPh = false
                        "si" -> {
                            list.add(cur.toString())
                            inSi = false
                        }
                    }
                }
            }
            event = parser.next()
        }
        return list
    }

    private fun parseWorkbookSheetNames(bytes: ByteArray): List<Pair<String, String>> {
        val result = mutableListOf<Pair<String, String>>()
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(ByteArrayInputStream(bytes), "UTF-8")
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG && WriterCodec.localName(parser.name) == "sheet") {
                val name = WriterCodec.attrValue(parser, "name").ifEmpty { "Hoja ${result.size + 1}" }
                val rId = WriterCodec.attrValue(parser, "id")
                result.add(name to rId)
            }
            event = parser.next()
        }
        return result
    }

    private fun parseRelTargets(bytes: ByteArray): Map<String, String> {
        val map = mutableMapOf<String, String>()
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(ByteArrayInputStream(bytes), "UTF-8")
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG && WriterCodec.localName(parser.name) == "Relationship") {
                val id = WriterCodec.attrValue(parser, "Id")
                val target = WriterCodec.attrValue(parser, "Target")
                if (id.isNotEmpty() && target.isNotEmpty()) map[id] = target
            }
            event = parser.next()
        }
        return map
    }

    private fun parseXlsxSheet(bytes: ByteArray, sharedStrings: List<String>): Map<CellCoord, CalcCell> {
        val cells = mutableMapOf<CellCoord, CalcCell>()
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(ByteArrayInputStream(bytes), "UTF-8")

        var currentRowIdx = 0
        var sequentialCol = 0
        var currentCoord: CellCoord? = null
        var cellType = ""
        var styleIdx = 0
        var formulaText: String? = null
        var valueText: String? = null
        var inlineStr = StringBuilder()

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    when (WriterCodec.localName(parser.name)) {
                        "row" -> {
                            currentRowIdx = WriterCodec.attrValue(parser, "r").toIntOrNull()?.minus(1)?.coerceAtLeast(0)
                                ?: currentRowIdx
                            sequentialCol = 0
                        }
                        "c" -> {
                            val explicitRef = WriterCodec.attrValue(parser, "r")
                            val coord = CellCoord.parseA1(explicitRef) ?: CellCoord(currentRowIdx, sequentialCol)
                            currentCoord = coord
                            sequentialCol = coord.col + 1
                            cellType = WriterCodec.attrValue(parser, "t")
                            styleIdx = WriterCodec.attrValue(parser, "s").toIntOrNull() ?: 0
                            formulaText = null
                            valueText = null
                            inlineStr = StringBuilder()
                        }
                        "f" -> formulaText = parser.nextText()
                        "v" -> valueText = parser.nextText()
                        "t" -> if (currentCoord != null) inlineStr.append(parser.nextText())
                    }
                }
                XmlPullParser.END_TAG -> {
                    when (WriterCodec.localName(parser.name)) {
                        "row" -> currentRowIdx++
                        "c" -> {
                            val coord = currentCoord
                            if (coord != null) {
                                val raw = when {
                                    !formulaText.isNullOrBlank() -> "=${formulaText.removePrefix("=")}"
                                    cellType == "s" -> {
                                        val idx = valueText?.toIntOrNull()
                                        if (idx != null && idx in sharedStrings.indices) sharedStrings[idx] else ""
                                    }
                                    cellType == "inlineStr" -> inlineStr.toString()
                                    cellType == "b" -> when (valueText?.trim()) {
                                        "1" -> "VERDADERO"
                                        "0" -> "FALSO"
                                        else -> valueText ?: ""
                                    }
                                    else -> valueText ?: ""
                                }
                                if (raw.isNotEmpty()) {
                                    val style = when (styleIdx) {
                                        1 -> CellStyle(bold = true, backgroundColorHex = "#E0F5E9")
                                        2 -> CellStyle(numberFormat = CellNumberFormat.CURRENCY, align = TextAlignOption.RIGHT)
                                        3 -> CellStyle(numberFormat = CellNumberFormat.PERCENT, align = TextAlignOption.RIGHT)
                                        4 -> CellStyle(bold = true, numberFormat = CellNumberFormat.CURRENCY, align = TextAlignOption.RIGHT, backgroundColorHex = "#F0F5F2")
                                        else -> CellStyle(bold = coord.row == 0 && FormulaEngine.parseNumber(raw) == null)
                                    }
                                    cells[coord] = CalcCell(rawInput = raw, style = style)
                                }
                            }
                            currentCoord = null
                        }
                    }
                }
            }
            event = parser.next()
        }
        return cells
    }

    private fun writeXlsx(workbook: CalcWorkbook, output: OutputStream) {
        val sheets = workbook.sheets.ifEmpty { listOf(CalcSheet(name = "Hoja 1")) }
        val sharedStrings = mutableListOf<String>()
        val sharedMap = mutableMapOf<String, Int>()

        fun internString(s: String): Int {
            return sharedMap.getOrPut(s) {
                val idx = sharedStrings.size
                sharedStrings.add(s)
                idx
            }
        }

        val sheetXmls = sheets.map { sheet ->
            val rowsMap = sheet.cells.entries
                .filter { it.value.rawInput.isNotBlank() }
                .groupBy { it.key.row }
                .toSortedMap()

            val rowsXml = StringBuilder()
            rowsMap.forEach { (r, entries) ->
                rowsXml.append("<row r=\"${r + 1}\">")
                entries.sortedBy { it.key.col }.forEach { (coord, cell) ->
                    val ref = coord.toA1()
                    val styleIdx = when {
                        cell.style.bold && cell.style.numberFormat == CellNumberFormat.CURRENCY -> 4
                        cell.style.bold -> 1
                        cell.style.numberFormat == CellNumberFormat.CURRENCY -> 2
                        cell.style.numberFormat == CellNumberFormat.PERCENT -> 3
                        else -> 0
                    }
                    val raw = cell.rawInput.trim()
                    if (raw.startsWith("=")) {
                        val evaluated = FormulaEngine.evaluateCell(sheet, coord)
                        val fXml = WriterCodec.escapeXml(raw.substring(1))
                        rowsXml.append("<c r=\"$ref\" s=\"$styleIdx\"><f>$fXml</f>")
                        if (evaluated.numericValue != null) {
                            rowsXml.append("<v>${evaluated.numericValue}</v>")
                        }
                        rowsXml.append("</c>")
                    } else {
                        val num = FormulaEngine.parseNumber(raw)
                        if (num != null && !raw.any { it.isLetter() }) {
                            rowsXml.append("<c r=\"$ref\" s=\"$styleIdx\"><v>$num</v></c>")
                        } else {
                            val idx = internString(raw)
                            rowsXml.append("<c r=\"$ref\" t=\"s\" s=\"$styleIdx\"><v>$idx</v></c>")
                        }
                    }
                }
                rowsXml.append("</row>")
            }

            """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <sheetData>$rowsXml</sheetData>
</worksheet>"""
        }

        val sharedStringsXml = buildString {
            append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
            append("""<sst xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" count="${sharedStrings.size}" uniqueCount="${sharedStrings.size}">""")
            sharedStrings.forEach { s ->
                append("<si><t xml:space=\"preserve\">${WriterCodec.escapeXml(s)}</t></si>")
            }
            append("</sst>")
        }

        val sheetsXml = sheets.mapIndexed { idx, s ->
            """<sheet name="${WriterCodec.escapeXml(s.name)}" sheetId="${idx + 1}" r:id="rId${idx + 1}"/>"""
        }.joinToString("")

        val workbookXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets>$sheetsXml</sheets>
</workbook>"""

        val workbookRels = buildString {
            append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
            append("""<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""")
            sheets.indices.forEach { idx ->
                append("""<Relationship Id="rId${idx + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet${idx + 1}.xml"/>""")
            }
            append("""<Relationship Id="rId${sheets.size + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/sharedStrings" Target="sharedStrings.xml"/>""")
            append("""<Relationship Id="rId${sheets.size + 2}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>""")
            append("</Relationships>")
        }

        val contentTypes = buildString {
            append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
            append("""<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">""")
            append("""<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>""")
            append("""<Default Extension="xml" ContentType="application/xml"/>""")
            append("""<Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>""")
            append("""<Override PartName="/xl/sharedStrings.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sharedStrings+xml"/>""")
            append("""<Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>""")
            sheets.indices.forEach { idx ->
                append("""<Override PartName="/xl/worksheets/sheet${idx + 1}.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>""")
            }
            append("</Types>")
        }

        val rootRels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""

        val stylesXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <fonts count="2"><font><sz val="11"/><name val="Inter"/></font><font><b/><sz val="11"/><name val="Inter"/></font></fonts>
  <fills count="3"><fill><patternFill patternType="none"/></fill><fill><patternFill patternType="gray125"/></fill><fill><patternFill patternType="solid"><fgColor rgb="FFE0F5E9"/></patternFill></fill></fills>
  <borders count="1"><border><left/><right/><top/><bottom/><diagonal/></border></borders>
  <cellXfs count="5">
    <xf numFmtId="0" fontId="0" fillId="0" borderId="0"/>
    <xf numFmtId="0" fontId="1" fillId="2" borderId="0" applyFont="1" applyFill="1"/>
    <xf numFmtId="164" fontId="0" fillId="0" borderId="0" applyNumberFormat="1"/>
    <xf numFmtId="10" fontId="0" fillId="0" borderId="0" applyNumberFormat="1"/>
    <xf numFmtId="164" fontId="1" fillId="2" borderId="0" applyFont="1" applyFill="1" applyNumberFormat="1"/>
  </cellXfs>
</styleSheet>"""

        ZipOutputStream(output).use { zos ->
            WriterCodec.putZipEntry(zos, "[Content_Types].xml", contentTypes)
            WriterCodec.putZipEntry(zos, "_rels/.rels", rootRels)
            WriterCodec.putZipEntry(zos, "xl/workbook.xml", workbookXml)
            WriterCodec.putZipEntry(zos, "xl/_rels/workbook.xml.rels", workbookRels)
            WriterCodec.putZipEntry(zos, "xl/sharedStrings.xml", sharedStringsXml)
            WriterCodec.putZipEntry(zos, "xl/styles.xml", stylesXml)
            sheetXmls.forEachIndexed { idx, xml ->
                WriterCodec.putZipEntry(zos, "xl/worksheets/sheet${idx + 1}.xml", xml)
            }
        }
    }

    // ==================== ODS (OpenDocument Spreadsheet) ====================

    private fun readOds(input: InputStream, title: String): CalcWorkbook {
        val entries = WriterCodec.readZipEntries(input)
        val contentXml = entries["content.xml"]
            ?: return CalcWorkbook(title, DocumentFormat.ODS, listOf(CalcSheet(name = "Hoja 1")))

        val sheets = mutableListOf<CalcSheet>()
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(ByteArrayInputStream(contentXml), "UTF-8")

        var currentSheetName: String? = null
        val currentCells = mutableMapOf<CellCoord, CalcCell>()
        var rowIndex = 0
        var colIndex = 0
        var inCell = false
        var cellRepeat = 1
        var cellFormula = ""
        var cellValueAttr = ""
        var cellValueType = ""
        val cellText = StringBuilder()

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    when (WriterCodec.localName(parser.name)) {
                        "table" -> {
                            currentSheetName = WriterCodec.attrValue(parser, "name").ifEmpty { "Hoja ${sheets.size + 1}" }
                            currentCells.clear()
                            rowIndex = 0
                        }
                        "table-row" -> {
                            colIndex = 0
                        }
                        "table-cell" -> {
                            inCell = true
                            cellRepeat = WriterCodec.attrValue(parser, "number-columns-repeated").toIntOrNull()?.coerceAtMost(24) ?: 1
                            cellFormula = WriterCodec.attrValue(parser, "formula")
                            cellValueType = WriterCodec.attrValue(parser, "value-type")
                            cellValueAttr = WriterCodec.attrValue(parser, "value")
                            cellText.clear()
                        }
                        "p" -> if (inCell) {
                            if (cellText.isNotEmpty()) cellText.append('\n')
                        }
                    }
                }
                XmlPullParser.TEXT -> {
                    if (inCell) cellText.append(parser.text ?: "")
                }
                XmlPullParser.END_TAG -> {
                    when (WriterCodec.localName(parser.name)) {
                        "table-cell" -> {
                            if (inCell) {
                                val normalizedFormula = normalizeOdfFormula(cellFormula)
                                val raw = when {
                                    normalizedFormula.isNotEmpty() -> normalizedFormula
                                    cellValueType == "float" || cellValueType == "currency" || cellValueType == "percentage" -> {
                                        cellValueAttr.ifEmpty { cellText.toString().trim() }
                                    }
                                    else -> cellText.toString().trim()
                                }
                                val numFormat = when (cellValueType) {
                                    "currency" -> CellNumberFormat.CURRENCY
                                    "percentage" -> CellNumberFormat.PERCENT
                                    else -> CellNumberFormat.GENERAL
                                }
                                if (raw.isNotEmpty()) {
                                    val repeatsToStore = cellRepeat.coerceAtMost(8)
                                    for (i in 0 until repeatsToStore) {
                                        val coord = CellCoord(rowIndex, colIndex + i)
                                        currentCells[coord] = CalcCell(
                                            rawInput = raw,
                                            style = CellStyle(
                                                bold = rowIndex == 0 && FormulaEngine.parseNumber(raw) == null,
                                                numberFormat = numFormat,
                                                align = if (numFormat != CellNumberFormat.GENERAL) TextAlignOption.RIGHT else TextAlignOption.LEFT
                                            )
                                        )
                                    }
                                }
                                colIndex += cellRepeat
                                inCell = false
                            }
                        }
                        "table-row" -> rowIndex++
                        "table" -> {
                            val name = currentSheetName ?: "Hoja ${sheets.size + 1}"
                            val maxRow = maxOf(32, (currentCells.keys.maxOfOrNull { it.row } ?: 0) + 12)
                            val maxCol = maxOf(12, (currentCells.keys.maxOfOrNull { it.col } ?: 0) + 4)
                            sheets.add(CalcSheet(name = name, rowCount = maxRow, colCount = maxCol, cells = currentCells.toMap()))
                            currentSheetName = null
                        }
                    }
                }
            }
            event = parser.next()
        }

        return CalcWorkbook(
            title = title,
            format = DocumentFormat.ODS,
            sheets = sheets.ifEmpty { listOf(CalcSheet(name = "Hoja 1")) }
        )
    }

    private fun normalizeOdfFormula(odfFormula: String): String {
        if (odfFormula.isBlank()) return ""
        val stripped = odfFormula.removePrefix("of:").trim()
        if (!stripped.startsWith("=")) return ""
        // Convert ODF [.A1:.A5] references to A1:A5
        val cleaned = stripped.replace("[.", "").replace(":.", ":").replace("]", "")
        return cleaned
    }

    private fun writeOds(workbook: CalcWorkbook, output: OutputStream) {
        val tablesXml = StringBuilder()
        val sheets = workbook.sheets.ifEmpty { listOf(CalcSheet(name = "Hoja 1")) }

        sheets.forEach { sheet ->
            tablesXml.append("<table:table table:name=\"${WriterCodec.escapeXml(sheet.name)}\">")
            val maxRow = sheet.cells.keys.maxOfOrNull { it.row } ?: 0
            val maxCol = sheet.cells.keys.maxOfOrNull { it.col } ?: 0
            tablesXml.append("<table:table-column table:number-columns-repeated=\"${maxCol + 1}\"/>")
            for (r in 0..maxRow) {
                tablesXml.append("<table:table-row>")
                for (c in 0..maxCol) {
                    val coord = CellCoord(r, c)
                    val cell = sheet.cells[coord]
                    if (cell == null || cell.rawInput.isBlank()) {
                        tablesXml.append("<table:table-cell/>")
                    } else {
                        val raw = cell.rawInput.trim()
                        val evaluated = FormulaEngine.evaluateCell(sheet, coord)
                        val valueType = when (cell.style.numberFormat) {
                            CellNumberFormat.CURRENCY -> "currency"
                            CellNumberFormat.PERCENT -> "percentage"
                            else -> if (evaluated.numericValue != null) "float" else "string"
                        }
                        tablesXml.append("<table:table-cell office:value-type=\"$valueType\"")
                        if (evaluated.numericValue != null) {
                            tablesXml.append(" office:value=\"${evaluated.numericValue}\"")
                        }
                        if (raw.startsWith("=")) {
                            tablesXml.append(" table:formula=\"of:${WriterCodec.escapeXml(raw)}\"")
                        }
                        tablesXml.append("><text:p>${WriterCodec.escapeXml(evaluated.displayValue)}</text:p></table:table-cell>")
                    }
                }
                tablesXml.append("</table:table-row>")
            }
            tablesXml.append("</table:table>")
        }

        val contentXml = """<?xml version="1.0" encoding="UTF-8"?>
<office:document-content xmlns:office="urn:oasis:names:tc:opendocument:xmlns:office:1.0"
  xmlns:table="urn:oasis:names:tc:opendocument:xmlns:table:1.0"
  xmlns:text="urn:oasis:names:tc:opendocument:xmlns:text:1.0"
  office:version="1.3">
  <office:body><office:spreadsheet>$tablesXml</office:spreadsheet></office:body>
</office:document-content>"""

        val manifestXml = """<?xml version="1.0" encoding="UTF-8"?>
<manifest:manifest xmlns:manifest="urn:oasis:names:tc:opendocument:xmlns:manifest:1.0" manifest:version="1.3">
  <manifest:file-entry manifest:full-path="/" manifest:media-type="application/vnd.oasis.opendocument.spreadsheet"/>
  <manifest:file-entry manifest:full-path="content.xml" manifest:media-type="text/xml"/>
</manifest:manifest>"""

        ZipOutputStream(output).use { zos ->
            WriterCodec.putStoredMimetype(zos, DocumentFormat.ODS.mimeType)
            WriterCodec.putZipEntry(zos, "META-INF/manifest.xml", manifestXml)
            WriterCodec.putZipEntry(zos, "content.xml", contentXml)
        }
    }
}
