package com.example.model

import java.util.UUID

enum class OfficeModule(
    val spanishName: String,
    val shortSpanishName: String
) {
    WRITER("Documento de texto", "Texto"),
    CALC("Hoja de cálculo", "Cálculo"),
    IMPRESS("Presentación", "Presentación");

    val defaultOdfFormat: DocumentFormat
        get() = when (this) {
            WRITER -> DocumentFormat.ODT
            CALC -> DocumentFormat.ODS
            IMPRESS -> DocumentFormat.ODP
        }

    val defaultMsFormat: DocumentFormat
        get() = when (this) {
            WRITER -> DocumentFormat.DOCX
            CALC -> DocumentFormat.XLSX
            IMPRESS -> DocumentFormat.PPTX
        }
}

enum class DocumentFormat(
    val extension: String,
    val mimeType: String,
    val module: OfficeModule,
    val spanishDescription: String,
    val isOdf: Boolean,
    val supportsDirectWrite: Boolean = false,
    val showInCreateDialog: Boolean = false,
    val showInSaveAsDialog: Boolean = false
) {
    // ==================== WRITER (Word / Texto / OpenDocument) ====================
    DOCX(
        extension = "docx",
        mimeType = "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
        module = OfficeModule.WRITER,
        spanishDescription = "Documento de Word (.docx)",
        isOdf = false,
        supportsDirectWrite = true,
        showInCreateDialog = true,
        showInSaveAsDialog = true
    ),
    DOCM(
        extension = "docm",
        mimeType = "application/vnd.ms-word.document.macroenabled.12",
        module = OfficeModule.WRITER,
        spanishDescription = "Word habilitado para macros (.docm)",
        isOdf = false
    ),
    DOTX(
        extension = "dotx",
        mimeType = "application/vnd.openxmlformats-officedocument.wordprocessingml.template",
        module = OfficeModule.WRITER,
        spanishDescription = "Plantilla de Word (.dotx)",
        isOdf = false
    ),
    DOTM(
        extension = "dotm",
        mimeType = "application/vnd.ms-word.template.macroenabled.12",
        module = OfficeModule.WRITER,
        spanishDescription = "Plantilla de Word con macros (.dotm)",
        isOdf = false
    ),
    DOC(
        extension = "doc",
        mimeType = "application/msword",
        module = OfficeModule.WRITER,
        spanishDescription = "Documento de Word 97-2003 (.doc)",
        isOdf = false
    ),
    DOT(
        extension = "dot",
        mimeType = "application/msword",
        module = OfficeModule.WRITER,
        spanishDescription = "Plantilla de Word 97-2003 (.dot)",
        isOdf = false
    ),
    ODT(
        extension = "odt",
        mimeType = "application/vnd.oasis.opendocument.text",
        module = OfficeModule.WRITER,
        spanishDescription = "Texto OpenDocument (.odt)",
        isOdf = true,
        supportsDirectWrite = true,
        showInCreateDialog = true,
        showInSaveAsDialog = true
    ),
    OTT(
        extension = "ott",
        mimeType = "application/vnd.oasis.opendocument.text-template",
        module = OfficeModule.WRITER,
        spanishDescription = "Plantilla OpenDocument (.ott)",
        isOdf = true
    ),
    RTF(
        extension = "rtf",
        mimeType = "application/rtf",
        module = OfficeModule.WRITER,
        spanishDescription = "Texto enriquecido (.rtf)",
        isOdf = false,
        supportsDirectWrite = true,
        showInCreateDialog = true,
        showInSaveAsDialog = true
    ),
    TXT(
        extension = "txt",
        mimeType = "text/plain",
        module = OfficeModule.WRITER,
        spanishDescription = "Texto sin formato (.txt)",
        isOdf = false,
        supportsDirectWrite = true,
        showInCreateDialog = true,
        showInSaveAsDialog = true
    ),
    LOG(
        extension = "log",
        mimeType = "text/plain",
        module = OfficeModule.WRITER,
        spanishDescription = "Archivo de texto (.log)",
        isOdf = false,
        supportsDirectWrite = true
    ),
    MD(
        extension = "md",
        mimeType = "text/markdown",
        module = OfficeModule.WRITER,
        spanishDescription = "Documento Markdown (.md)",
        isOdf = false,
        supportsDirectWrite = true,
        showInSaveAsDialog = true
    ),
    HTML(
        extension = "html",
        mimeType = "text/html",
        module = OfficeModule.WRITER,
        spanishDescription = "Documento HTML (.html)",
        isOdf = false,
        supportsDirectWrite = true,
        showInSaveAsDialog = true
    ),
    HTM(
        extension = "htm",
        mimeType = "text/html",
        module = OfficeModule.WRITER,
        spanishDescription = "Documento HTML (.htm)",
        isOdf = false,
        supportsDirectWrite = true
    ),
    MHT(
        extension = "mht",
        mimeType = "message/rfc822",
        module = OfficeModule.WRITER,
        spanishDescription = "Archivo web MHTML (.mht)",
        isOdf = false
    ),
    XML(
        extension = "xml",
        mimeType = "application/xml",
        module = OfficeModule.WRITER,
        spanishDescription = "Documento XML (.xml)",
        isOdf = false
    ),

    // ==================== CALC (Excel / Hojas de cálculo / OpenDocument) ====================
    XLSX(
        extension = "xlsx",
        mimeType = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
        module = OfficeModule.CALC,
        spanishDescription = "Libro de Excel (.xlsx)",
        isOdf = false,
        supportsDirectWrite = true,
        showInCreateDialog = true,
        showInSaveAsDialog = true
    ),
    XLSM(
        extension = "xlsm",
        mimeType = "application/vnd.ms-excel.sheet.macroenabled.12",
        module = OfficeModule.CALC,
        spanishDescription = "Excel habilitado para macros (.xlsm)",
        isOdf = false
    ),
    XLTX(
        extension = "xltx",
        mimeType = "application/vnd.openxmlformats-officedocument.spreadsheetml.template",
        module = OfficeModule.CALC,
        spanishDescription = "Plantilla de Excel (.xltx)",
        isOdf = false
    ),
    XLTM(
        extension = "xltm",
        mimeType = "application/vnd.ms-excel.template.macroenabled.12",
        module = OfficeModule.CALC,
        spanishDescription = "Plantilla de Excel con macros (.xltm)",
        isOdf = false
    ),
    XLSB(
        extension = "xlsb",
        mimeType = "application/vnd.ms-excel.sheet.binary.macroenabled.12",
        module = OfficeModule.CALC,
        spanishDescription = "Libro binario de Excel (.xlsb)",
        isOdf = false
    ),
    XLS(
        extension = "xls",
        mimeType = "application/vnd.ms-excel",
        module = OfficeModule.CALC,
        spanishDescription = "Libro de Excel 97-2003 (.xls)",
        isOdf = false
    ),
    XLT(
        extension = "xlt",
        mimeType = "application/vnd.ms-excel",
        module = OfficeModule.CALC,
        spanishDescription = "Plantilla de Excel 97-2003 (.xlt)",
        isOdf = false
    ),
    ODS(
        extension = "ods",
        mimeType = "application/vnd.oasis.opendocument.spreadsheet",
        module = OfficeModule.CALC,
        spanishDescription = "Hoja de cálculo OpenDocument (.ods)",
        isOdf = true,
        supportsDirectWrite = true,
        showInCreateDialog = true,
        showInSaveAsDialog = true
    ),
    OTS(
        extension = "ots",
        mimeType = "application/vnd.oasis.opendocument.spreadsheet-template",
        module = OfficeModule.CALC,
        spanishDescription = "Plantilla OpenDocument (.ots)",
        isOdf = true
    ),
    CSV(
        extension = "csv",
        mimeType = "text/csv",
        module = OfficeModule.CALC,
        spanishDescription = "Valores separados por comas (.csv)",
        isOdf = false,
        supportsDirectWrite = true,
        showInCreateDialog = true,
        showInSaveAsDialog = true
    ),
    TSV(
        extension = "tsv",
        mimeType = "text/tab-separated-values",
        module = OfficeModule.CALC,
        spanishDescription = "Valores separados por tabulaciones (.tsv)",
        isOdf = false,
        supportsDirectWrite = true,
        showInSaveAsDialog = true
    ),

    // ==================== IMPRESS (PowerPoint / Presentaciones / OpenDocument) ====================
    PPTX(
        extension = "pptx",
        mimeType = "application/vnd.openxmlformats-officedocument.presentationml.presentation",
        module = OfficeModule.IMPRESS,
        spanishDescription = "Presentación de PowerPoint (.pptx)",
        isOdf = false,
        supportsDirectWrite = true,
        showInCreateDialog = true,
        showInSaveAsDialog = true
    ),
    PPTM(
        extension = "pptm",
        mimeType = "application/vnd.ms-powerpoint.presentation.macroenabled.12",
        module = OfficeModule.IMPRESS,
        spanishDescription = "PowerPoint con macros (.pptm)",
        isOdf = false
    ),
    POTX(
        extension = "potx",
        mimeType = "application/vnd.openxmlformats-officedocument.presentationml.template",
        module = OfficeModule.IMPRESS,
        spanishDescription = "Plantilla de PowerPoint (.potx)",
        isOdf = false
    ),
    POTM(
        extension = "potm",
        mimeType = "application/vnd.ms-powerpoint.template.macroenabled.12",
        module = OfficeModule.IMPRESS,
        spanishDescription = "Plantilla PowerPoint con macros (.potm)",
        isOdf = false
    ),
    PPSX(
        extension = "ppsx",
        mimeType = "application/vnd.openxmlformats-officedocument.presentationml.slideshow",
        module = OfficeModule.IMPRESS,
        spanishDescription = "Pase de diapositivas PowerPoint (.ppsx)",
        isOdf = false,
        supportsDirectWrite = true,
        showInSaveAsDialog = true
    ),
    PPSM(
        extension = "ppsm",
        mimeType = "application/vnd.ms-powerpoint.slideshow.macroenabled.12",
        module = OfficeModule.IMPRESS,
        spanishDescription = "Pase de diapositivas con macros (.ppsm)",
        isOdf = false
    ),
    PPT(
        extension = "ppt",
        mimeType = "application/vnd.ms-powerpoint",
        module = OfficeModule.IMPRESS,
        spanishDescription = "Presentación PowerPoint 97-2003 (.ppt)",
        isOdf = false
    ),
    POT(
        extension = "pot",
        mimeType = "application/vnd.ms-powerpoint",
        module = OfficeModule.IMPRESS,
        spanishDescription = "Plantilla PowerPoint 97-2003 (.pot)",
        isOdf = false
    ),
    PPS(
        extension = "pps",
        mimeType = "application/vnd.ms-powerpoint",
        module = OfficeModule.IMPRESS,
        spanishDescription = "Pase PowerPoint 97-2003 (.pps)",
        isOdf = false
    ),
    ODP(
        extension = "odp",
        mimeType = "application/vnd.oasis.opendocument.presentation",
        module = OfficeModule.IMPRESS,
        spanishDescription = "Presentación OpenDocument (.odp)",
        isOdf = true,
        supportsDirectWrite = true,
        showInCreateDialog = true,
        showInSaveAsDialog = true
    ),
    OTP(
        extension = "otp",
        mimeType = "application/vnd.oasis.opendocument.presentation-template",
        module = OfficeModule.IMPRESS,
        spanishDescription = "Plantilla OpenDocument (.otp)",
        isOdf = true
    ),

    // ==================== PDF ====================
    PDF(
        extension = "pdf",
        mimeType = "application/pdf",
        module = OfficeModule.WRITER,
        spanishDescription = "Documento PDF (.pdf)",
        isOdf = false
    );

    companion object {
        private val extensionAliases = mapOf(
            "mhtml" to MHT,
            "markdown" to MD,
            "mdown" to MD,
            "xhtml" to HTML,
            "text" to TXT,
            "asc" to TXT,
            "wps" to DOC,
            "wpt" to DOT,
            "xlam" to XLSM,
            "xla" to XLT,
            "slk" to CSV,
            "prn" to TXT,
            "ppam" to PPTM,
            "ppa" to PPT,
            "fodt" to ODT,
            "fods" to ODS,
            "fodp" to ODP
        )

        fun defaultFormatFor(module: OfficeModule, useOdfByDefault: Boolean): DocumentFormat =
            if (useOdfByDefault) module.defaultOdfFormat else module.defaultMsFormat

        fun defaultExtensionFor(module: OfficeModule, useOdfByDefault: Boolean): String =
            defaultFormatFor(module, useOdfByDefault).extension

        fun creatableFormatsFor(module: OfficeModule): List<DocumentFormat> =
            entries.filter { it.module == module && it != PDF && it.showInCreateDialog }

        fun writableFormatsFor(module: OfficeModule): List<DocumentFormat> =
            entries.filter { it.module == module && it != PDF && it.showInSaveAsDialog }

        fun fromExtensionOrNull(ext: String): DocumentFormat? {
            val clean = ext.trim().lowercase().removePrefix(".")
            if (clean.isEmpty()) return null
            return entries.firstOrNull { it.extension == clean } ?: extensionAliases[clean]
        }

        fun fromExtension(ext: String): DocumentFormat {
            return fromExtensionOrNull(ext) ?: DOCX
        }

        fun fromFileNameOrNull(fileName: String): DocumentFormat? {
            val ext = fileName.substringAfterLast('.', "")
            if (ext == fileName || ext.isBlank()) return null
            return fromExtensionOrNull(ext)
        }

        fun fromFileName(fileName: String): DocumentFormat {
            val ext = fileName.substringAfterLast('.', "")
            return fromExtension(ext)
        }

        fun fromMimeTypeOrNull(mime: String, expectedModule: OfficeModule? = null): DocumentFormat? {
            val clean = mime.substringBefore(';').trim().lowercase()
            if (clean.isBlank() || clean == "application/octet-stream" || clean == "*/*") return null
            return when (clean) {
                "text/rtf", "application/x-rtf", "application/rtf" -> RTF
                "text/comma-separated-values", "application/csv", "application/x-csv", "text/csv" -> CSV
                "text/tab-separated-values", "application/tab-separated-values" -> TSV
                "text/markdown", "text/x-markdown" -> MD
                "text/html", "application/xhtml+xml" -> HTML
                "message/rfc822", "multipart/related", "application/x-mimearchive" -> MHT
                "text/xml", "application/xml" -> XML
                "application/vnd.ms-excel" -> XLS
                "application/vnd.ms-powerpoint" -> PPT
                "application/msword" -> DOC
                "text/plain" -> if (expectedModule == OfficeModule.CALC) CSV else TXT
                else -> entries.firstOrNull { it.mimeType.equals(clean, ignoreCase = true) }
            }
        }

        fun supportedMimeTypesFor(module: OfficeModule): Array<String> = when (module) {
            OfficeModule.WRITER -> arrayOf(
                DOCX.mimeType,
                DOCM.mimeType,
                DOTX.mimeType,
                DOTM.mimeType,
                DOC.mimeType,
                ODT.mimeType,
                OTT.mimeType,
                RTF.mimeType,
                "text/rtf",
                "application/x-rtf",
                TXT.mimeType,
                MD.mimeType,
                "text/x-markdown",
                HTML.mimeType,
                "application/xhtml+xml",
                MHT.mimeType,
                "multipart/related",
                XML.mimeType,
                "text/xml",
                "application/octet-stream"
            )
            OfficeModule.CALC -> arrayOf(
                XLSX.mimeType,
                XLSM.mimeType,
                XLTX.mimeType,
                XLTM.mimeType,
                XLSB.mimeType,
                XLS.mimeType,
                "application/x-excel",
                "application/x-msexcel",
                ODS.mimeType,
                OTS.mimeType,
                CSV.mimeType,
                "text/comma-separated-values",
                "application/csv",
                TSV.mimeType,
                "text/xml",
                XML.mimeType,
                "application/octet-stream"
            )
            OfficeModule.IMPRESS -> arrayOf(
                PPTX.mimeType,
                PPTM.mimeType,
                POTX.mimeType,
                POTM.mimeType,
                PPSX.mimeType,
                PPSM.mimeType,
                PPT.mimeType,
                "application/mspowerpoint",
                "application/powerpoint",
                "application/x-mspowerpoint",
                ODP.mimeType,
                OTP.mimeType,
                "application/octet-stream"
            )
        }

        fun supportedMimeTypes(): Array<String> = (
            listOf(PDF.mimeType, "image/*") +
                supportedMimeTypesFor(OfficeModule.WRITER) +
                supportedMimeTypesFor(OfficeModule.CALC) +
                supportedMimeTypesFor(OfficeModule.IMPRESS)
            ).distinct().toTypedArray()
    }
}

// ====================== WRITER (TEXTO) ======================

enum class ParagraphKind(val spanishLabel: String, val defaultFontSizeSp: Float) {
    NORMAL("Normal", 14f),
    HEADING_1("Título 1", 24f),
    HEADING_2("Título 2", 19f),
    HEADING_3("Subtítulo", 16f),
    BULLET("Lista con viñetas", 14f),
    NUMBERED("Lista numerada", 14f),
    QUOTE("Cita", 14f),
    CODE("Código", 13f)
}

enum class TextAlignOption(val spanishLabel: String) {
    LEFT("Izquierda"),
    CENTER("Centro"),
    RIGHT("Derecha"),
    JUSTIFY("Justificado")
}

enum class PageOrientation(val spanishLabel: String) {
    PORTRAIT("Vertical"),
    LANDSCAPE("Horizontal")
}

enum class PageSizeOption(
    val shortLabel: String,
    val spanishLabel: String,
    val portraitWidthMm: Float,
    val portraitHeightMm: Float
) {
    A4("A4", "A4 (21 × 29,7 cm)", 210f, 297f),
    A5("A5", "A5 (14,8 × 21 cm)", 148f, 210f),
    LETTER("Carta", "Carta (21,6 × 27,9 cm)", 215.9f, 279.4f),
    OFICIO("Oficio", "Oficio (21,6 × 33 cm)", 215.9f, 330f),
    LEGAL("Legal", "Legal (21,6 × 35,6 cm)", 215.9f, 355.6f),
    EXECUTIVE("Ejecutivo", "Ejecutivo (18,4 × 26,7 cm)", 184.1f, 266.7f);

    fun widthMm(orientation: PageOrientation): Float =
        if (orientation == PageOrientation.PORTRAIT) portraitWidthMm else portraitHeightMm

    fun heightMm(orientation: PageOrientation): Float =
        if (orientation == PageOrientation.PORTRAIT) portraitHeightMm else portraitWidthMm

    fun widthPt(orientation: PageOrientation): Float = widthMm(orientation) * 72f / 25.4f

    fun heightPt(orientation: PageOrientation): Float = heightMm(orientation) * 72f / 25.4f

    fun widthTwips(orientation: PageOrientation): Int = (widthMm(orientation) * 1440f / 25.4f).toInt()

    fun heightTwips(orientation: PageOrientation): Int = (heightMm(orientation) * 1440f / 25.4f).toInt()

    fun aspectRatio(orientation: PageOrientation): Float =
        widthMm(orientation) / heightMm(orientation).coerceAtLeast(1f)
}

data class WriterTextStyle(
    val bold: Boolean = false,
    val italic: Boolean = false,
    val underline: Boolean = false,
    val strikethrough: Boolean = false,
    val fontSizeSp: Float = 14f,
    val fontFamilyName: String = "Roboto",
    val textColorHex: String = "#171C24",
    val highlightColorHex: String? = null,
    val align: TextAlignOption = TextAlignOption.LEFT,
    val lineSpacingMultiplier: Float = 1.35f,
    val indentLevel: Int = 0
)

/**
 * Intervalo de formato de carácter exacto dentro de un párrafo [start, end).
 */
data class WriterCharacterSpan(
    val start: Int,
    val end: Int,
    val style: WriterTextStyle
)

sealed interface WriterBlock {
    val id: String

    data class Paragraph(
        override val id: String = UUID.randomUUID().toString(),
        val text: String = "",
        val kind: ParagraphKind = ParagraphKind.NORMAL,
        val style: WriterTextStyle = WriterTextStyle(),
        val spans: List<WriterCharacterSpan> = emptyList()
    ) : WriterBlock

    data class Table(
        override val id: String = UUID.randomUUID().toString(),
        val rows: List<List<String>> = listOf(
            listOf("Columna 1", "Columna 2", "Columna 3"),
            listOf("", "", ""),
            listOf("", "", "")
        ),
        val hasHeaderRow: Boolean = true
    ) : WriterBlock

    data class HorizontalRule(
        override val id: String = UUID.randomUUID().toString()
    ) : WriterBlock

    data class Image(
        override val id: String = UUID.randomUUID().toString(),
        val imagePath: String,
        val caption: String = "",
        val widthPx: Int = 0,
        val heightPx: Int = 0,
        val isFromOcr: Boolean = false
    ) : WriterBlock
}

data class WriterComment(
    val id: String = UUID.randomUUID().toString(),
    val author: String = "Usuario",
    val text: String,
    val blockId: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)

data class TrackedChangeEntry(
    val id: String = UUID.randomUUID().toString(),
    val author: String,
    val summary: String,
    val timestamp: Long = System.currentTimeMillis()
)

data class WriterDocument(
    val title: String,
    val format: DocumentFormat,
    val blocks: List<WriterBlock>,
    val comments: List<WriterComment> = emptyList(),
    val author: String = "Usuario de NexoDesk",
    val pageMarginDp: Int = 24,
    val orientation: PageOrientation = PageOrientation.PORTRAIT,
    val pageSize: PageSizeOption = PageSizeOption.A4,
    val columnCount: Int = 1,
    val headerText: String = "",
    val footerText: String = "",
    val showPageNumbers: Boolean = false,
    val trackChangesEnabled: Boolean = false,
    val trackedChanges: List<TrackedChangeEntry> = emptyList()
) {
    fun wordCount(): Int {
        return blocks.sumOf { block ->
            when (block) {
                is WriterBlock.Paragraph -> block.text.trim().split(Regex("\\s+")).count { it.isNotEmpty() }
                is WriterBlock.Table -> block.rows.flatten().sumOf { cell ->
                    cell.trim().split(Regex("\\s+")).count { it.isNotEmpty() }
                }
                is WriterBlock.HorizontalRule -> 0
                is WriterBlock.Image -> block.caption.trim().split(Regex("\\s+")).count { it.isNotEmpty() }
            }
        }
    }

    fun charCount(): Int = blocks.sumOf { block ->
        when (block) {
            is WriterBlock.Paragraph -> block.text.length
            is WriterBlock.Table -> block.rows.flatten().sumOf { it.length }
            is WriterBlock.HorizontalRule -> 0
            is WriterBlock.Image -> block.caption.length
        }
    }

    fun previewSnippet(): String {
        return blocks.filterIsInstance<WriterBlock.Paragraph>()
            .map { it.text.trim() }
            .filter { it.isNotEmpty() }
            .take(3)
            .joinToString(" • ")
            .take(160)
    }
}

// ====================== CALC (HOJA DE CÁLCULO) ======================

enum class CellNumberFormat(val spanishLabel: String) {
    GENERAL("General"),
    NUMBER("Número (0,00)"),
    CURRENCY("Moneda (€)"),
    PERCENT("Porcentaje (%)")
}

enum class CalcChartType(val spanishLabel: String) {
    BAR("Barras"),
    LINE("Líneas"),
    PIE("Circular")
}

data class CalcChartSpec(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "Resumen gráfico",
    val type: CalcChartType = CalcChartType.BAR,
    val labelColumn: Int = 0,
    val valueColumn: Int = 1
)

data class CellStyle(
    val bold: Boolean = false,
    val italic: Boolean = false,
    val underline: Boolean = false,
    val fontSizeSp: Float = 12.5f,
    val textColorHex: String = "#171C24",
    val backgroundColorHex: String? = null,
    val align: TextAlignOption = TextAlignOption.LEFT,
    val numberFormat: CellNumberFormat = CellNumberFormat.GENERAL,
    val wrapText: Boolean = false,
    val hasBorder: Boolean = false,
    val isMergedHighlight: Boolean = false,
    val decimals: Int = 2
)

data class CalcCell(
    val rawInput: String = "",
    val style: CellStyle = CellStyle(),
    val comment: String? = null
)

data class CellCoord(val row: Int, val col: Int) {
    fun toA1(): String = "${colIndexToLetter(col)}${row + 1}"

    companion object {
        fun colIndexToLetter(col: Int): String {
            var n = col
            val sb = StringBuilder()
            while (n >= 0) {
                sb.insert(0, ('A' + (n % 26)))
                n = n / 26 - 1
            }
            return sb.toString()
        }

        fun letterToColIndex(letters: String): Int {
            var result = 0
            for (ch in letters.uppercase()) {
                if (ch !in 'A'..'Z') return -1
                result = result * 26 + (ch - 'A' + 1)
            }
            return result - 1
        }

        fun parseA1(ref: String): CellCoord? {
            val match = Regex("^\\$?([A-Za-z]+)\\$?(\\d+)$").matchEntire(ref.trim()) ?: return null
            val col = letterToColIndex(match.groupValues[1])
            val row = match.groupValues[2].toIntOrNull()?.minus(1) ?: return null
            if (col < 0 || row < 0) return null
            return CellCoord(row, col)
        }
    }
}

data class CalcSheet(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val rowCount: Int = 50,
    val colCount: Int = 26,
    val cells: Map<CellCoord, CalcCell> = emptyMap(),
    val columnWidthsDp: Map<Int, Int> = emptyMap(),
    val autoFilterEnabled: Boolean = false,
    val activeFilterQuery: String = "",
    val numericValidationCol: Int? = null,
    val groupedRowsCollapsed: Boolean = false,
    val chart: CalcChartSpec? = null
)

data class CalcWorkbook(
    val title: String,
    val format: DocumentFormat,
    val sheets: List<CalcSheet>,
    val activeSheetIndex: Int = 0,
    val author: String = "Usuario de NexoDesk"
) {
    fun previewSnippet(): String {
        val firstSheet = sheets.firstOrNull() ?: return ""
        val populated = firstSheet.cells.entries
            .sortedWith(compareBy({ it.key.row }, { it.key.col }))
            .mapNotNull { it.value.rawInput.trim().takeIf { v -> v.isNotEmpty() } }
            .take(5)
        return "${sheets.size} hoja(s) • " + populated.joinToString(" | ").take(120)
    }
}

// ====================== IMPRESS (PRESENTACIONES) ======================

enum class SlideLayoutType(val spanishLabel: String) {
    TITLE_SLIDE("Diapositiva de título"),
    TITLE_AND_CONTENT("Título y contenido"),
    TWO_COLUMNS("Dos columnas"),
    SECTION_HEADER("Encabezado de sección"),
    BLANK("En blanco")
}

enum class SlideTransitionType(val spanishLabel: String) {
    NONE("Ninguna"),
    FADE("Fundido"),
    SLIDE("Deslizar")
}

enum class SlideThemePalette(
    val spanishName: String,
    val backgroundHex: String,
    val surfaceHex: String,
    val accentHex: String,
    val titleColorHex: String,
    val bodyColorHex: String
) {
    CLASSIC_LIGHT("Clásico claro", "#FFFFFF", "#F3F5F9", "#D24726", "#1A2230", "#394456"),
    EXECUTIVE_DARK("Ejecutivo oscuro", "#161B26", "#232A3B", "#FF7838", "#F4F7FC", "#CBD5E1"),
    NEXO_ORANGE("Nexo Naranja", "#FFF8F4", "#FFEADF", "#E85A1B", "#2D1206", "#543020"),
    CORPORATE_BLUE("Azul corporativo", "#F5F9FF", "#E3EEFF", "#0066CC", "#0E2A4D", "#334E6E"),
    EMERALD_MODERN("Esmeralda moderno", "#F4FBF7", "#DFF2E8", "#107C41", "#0D331E", "#2F5640")
}

enum class SlideElementKind(val spanishLabel: String) {
    TITLE("Título"),
    SUBTITLE("Subtítulo"),
    BODY("Cuadro de texto"),
    BULLETS("Lista con viñetas"),
    CALLOUT("Destacado"),
    SHAPE_RECT("Rectángulo"),
    SHAPE_CIRCLE("Círculo"),
    SHAPE_ARROW("Flecha"),
    MEDIA_CARD("Multimedia / Gráfico")
}

data class SlideElement(
    val id: String = UUID.randomUUID().toString(),
    val kind: SlideElementKind,
    val text: String,
    val bold: Boolean = kind == SlideElementKind.TITLE,
    val italic: Boolean = false,
    val underline: Boolean = false,
    val fontSizeSp: Float = when (kind) {
        SlideElementKind.TITLE -> 24f
        SlideElementKind.SUBTITLE -> 15f
        SlideElementKind.CALLOUT -> 14f
        else -> 13.5f
    },
    val fontFamilyName: String = "Inter",
    val textColorHex: String? = null,
    val fillColorHex: String? = null,
    val align: TextAlignOption = TextAlignOption.LEFT
)

data class SlideItem(
    val id: String = UUID.randomUUID().toString(),
    val layout: SlideLayoutType = SlideLayoutType.TITLE_AND_CONTENT,
    val transition: SlideTransitionType = SlideTransitionType.FADE,
    val elements: List<SlideElement>,
    val speakerNotes: String = ""
)

data class ImpressPresentation(
    val title: String,
    val format: DocumentFormat,
    val theme: SlideThemePalette = SlideThemePalette.CLASSIC_LIGHT,
    val slides: List<SlideItem>,
    val author: String = "Usuario de NexoDesk"
) {
    fun previewSnippet(): String {
        val firstTitle = slides.firstOrNull()?.elements?.firstOrNull()?.text?.trim().orEmpty()
        return "${slides.size} diapositiva(s)" + if (firstTitle.isNotEmpty()) " • $firstTitle" else ""
    }
}
