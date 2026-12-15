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
    val isOdf: Boolean
) {
    ODT(
        extension = "odt",
        mimeType = "application/vnd.oasis.opendocument.text",
        module = OfficeModule.WRITER,
        spanishDescription = "Texto OpenDocument (.odt)",
        isOdf = true
    ),
    DOCX(
        extension = "docx",
        mimeType = "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
        module = OfficeModule.WRITER,
        spanishDescription = "Documento de Word (.docx)",
        isOdf = false
    ),
    TXT(
        extension = "txt",
        mimeType = "text/plain",
        module = OfficeModule.WRITER,
        spanishDescription = "Texto sin formato (.txt)",
        isOdf = false
    ),
    ODS(
        extension = "ods",
        mimeType = "application/vnd.oasis.opendocument.spreadsheet",
        module = OfficeModule.CALC,
        spanishDescription = "Hoja de cálculo OpenDocument (.ods)",
        isOdf = true
    ),
    XLSX(
        extension = "xlsx",
        mimeType = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
        module = OfficeModule.CALC,
        spanishDescription = "Libro de Excel (.xlsx)",
        isOdf = false
    ),
    CSV(
        extension = "csv",
        mimeType = "text/csv",
        module = OfficeModule.CALC,
        spanishDescription = "Valores separados por comas (.csv)",
        isOdf = false
    ),
    ODP(
        extension = "odp",
        mimeType = "application/vnd.oasis.opendocument.presentation",
        module = OfficeModule.IMPRESS,
        spanishDescription = "Presentación OpenDocument (.odp)",
        isOdf = true
    ),
    PPTX(
        extension = "pptx",
        mimeType = "application/vnd.openxmlformats-officedocument.presentationml.presentation",
        module = OfficeModule.IMPRESS,
        spanishDescription = "Presentación de PowerPoint (.pptx)",
        isOdf = false
    ),
    PDF(
        extension = "pdf",
        mimeType = "application/pdf",
        module = OfficeModule.WRITER,
        spanishDescription = "Documento PDF (.pdf)",
        isOdf = false
    );

    fun counterpartFormat(): DocumentFormat = when (this) {
        ODT -> DOCX
        DOCX -> ODT
        TXT -> ODT
        ODS -> XLSX
        XLSX -> ODS
        CSV -> XLSX
        ODP -> PPTX
        PPTX -> ODP
        PDF -> DOCX
    }

    companion object {
        fun defaultFormatFor(module: OfficeModule, useOdfByDefault: Boolean): DocumentFormat =
            if (useOdfByDefault) module.defaultOdfFormat else module.defaultMsFormat

        fun defaultExtensionFor(module: OfficeModule, useOdfByDefault: Boolean): String =
            defaultFormatFor(module, useOdfByDefault).extension

        fun fromExtension(ext: String): DocumentFormat {
            val clean = ext.trim().lowercase().removePrefix(".")
            return entries.firstOrNull { it.extension == clean } ?: DOCX
        }

        fun fromFileName(fileName: String): DocumentFormat {
            val ext = fileName.substringAfterLast('.', "")
            return fromExtension(ext)
        }

        fun supportedMimeTypes(): Array<String> = arrayOf(
            PDF.mimeType,
            ODT.mimeType,
            DOCX.mimeType,
            TXT.mimeType,
            ODS.mimeType,
            XLSX.mimeType,
            CSV.mimeType,
            ODP.mimeType,
            PPTX.mimeType,
            "application/octet-stream"
        )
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
