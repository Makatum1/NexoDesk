package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.DocumentViewMode
import com.example.data.UserSettings
import com.example.engine.CalcSheetOperations
import com.example.engine.FormulaEngine
import com.example.engine.PaginatedPageElement
import com.example.engine.PdfNormalizedRect
import com.example.engine.PdfSearchEngine
import com.example.engine.WriterPaginator
import com.example.engine.WriterTextAndTableEngine
import com.example.ui.components.formatCompactGridFileSizeSpanish
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import kotlinx.coroutines.runBlocking
import java.io.File
import com.example.model.CalcCell
import com.example.model.CalcSheet
import com.example.model.CellCoord
import com.example.model.CellNumberFormat
import com.example.model.CellStyle
import com.example.model.DocumentFormat
import com.example.model.EsFormat
import com.example.model.OfficeModule
import com.example.model.PageOrientation
import com.example.model.PageSizeOption
import com.example.model.Units
import com.example.model.WriterBlock
import com.example.model.WriterDocument
import com.example.model.WriterTextStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar
import java.util.TimeZone

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NexoDeskRequirementsTest {

    @Test
    fun `versioning uses YY MM DD format and monotonic integer versionCode`() {
        assertTrue(
            "Expected YY.MM.DD format but got ${BuildConfig.VERSION_NAME}",
            Regex("""^\d{2}\.\d{2}\.\d{2}$""").matches(BuildConfig.VERSION_NAME)
        )
        assertTrue(BuildConfig.VERSION_CODE >= 261214)
    }

    @Test
    fun `default settings disable ODF and default browser to LIST view with Microsoft formats`() {
        val defaults = UserSettings()
        assertFalse(defaults.preferOdfFormat)
        assertEquals(DocumentViewMode.LIST, defaults.viewMode)
        assertFalse(defaults.isGridView)

        assertEquals(DocumentFormat.DOCX, DocumentFormat.defaultFormatFor(OfficeModule.WRITER, false))
        assertEquals(DocumentFormat.XLSX, DocumentFormat.defaultFormatFor(OfficeModule.CALC, false))
        assertEquals(DocumentFormat.PPTX, DocumentFormat.defaultFormatFor(OfficeModule.IMPRESS, false))

        assertEquals("docx", DocumentFormat.defaultExtensionFor(OfficeModule.WRITER, false))
        assertEquals("odt", DocumentFormat.defaultExtensionFor(OfficeModule.WRITER, true))
        assertEquals(DocumentFormat.DOCX, DocumentFormat.fromExtension(""))

        assertFalse(WriterDocument(title = "Vacío", format = DocumentFormat.DOCX, blocks = emptyList()).showPageNumbers)
    }

    @Test
    fun `spanish locale metric formatting and Calc formula separators work consistently`() {
        assertEquals("1.500,5", EsFormat.formatNumber(1500.5, decimals = 2))
        assertEquals("1.500,50", EsFormat.formatNumber(1500.5, decimals = 2, fixedDecimals = true))
        assertEquals("12,50 €", EsFormat.formatCurrency(12.5))
        assertEquals("20 %", EsFormat.formatPercent(0.20))
        assertEquals("5 kg", EsFormat.formatQuantity(5.0, Units.KILOGRAM))
        assertEquals("12 km/h", EsFormat.formatQuantity(12.0, Units.KM_PER_HOUR))
        assertEquals("20 °C", EsFormat.formatQuantity(20.0, Units.CELSIUS))

        assertEquals(1500.5, EsFormat.parseNumber("1.500,50")!!, 1e-6)
        assertEquals(1.5, EsFormat.parseNumber("1.5")!!, 1e-6)
        assertEquals(0.2, EsFormat.parseNumber("20 %")!!, 1e-6)

        assertEquals(
            "Pesa 5 kg, recorre 12 km/h a 20 °C con 2 L",
            EsFormat.normalizeMetricUnitSpacing("Pesa 5kg, recorre 12km/h a 20°C con 2l")
        )

        val cal = Calendar.getInstance(TimeZone.getTimeZone("Europe/Madrid"), EsFormat.spanishLocale).apply {
            set(2026, Calendar.DECEMBER, 14, 14, 30, 0)
            set(Calendar.MILLISECOND, 0)
        }
        assertEquals("14/12/2026", EsFormat.formatShortDate(cal.timeInMillis))
        assertEquals("14:30", EsFormat.formatTime24h(cal.timeInMillis))
        assertTrue(EsFormat.formatLongDate(cal.timeInMillis).contains("14 de diciembre de 2026"))

        val sheet = CalcSheet(
            name = "Prueba",
            rowCount = 5,
            colCount = 4,
            cells = mapOf(
                CellCoord(0, 0) to CalcCell("1.500,50"),
                CellCoord(0, 1) to CalcCell("250.25"),
                CellCoord(0, 2) to CalcCell("=SUMA(A1;B1)", CellStyle(numberFormat = CellNumberFormat.CURRENCY)),
                CellCoord(0, 3) to CalcCell("0,25", CellStyle(numberFormat = CellNumberFormat.PERCENT))
            )
        )
        val sumEval = FormulaEngine.evaluateCell(sheet, CellCoord(0, 2))
        assertEquals(1750.75, sumEval.numericValue!!, 1e-6)
        assertEquals("1.750,75 €", sumEval.displayValue)

        val pctEval = FormulaEngine.evaluateCell(sheet, CellCoord(0, 3))
        assertEquals("25 %", pctEval.displayValue)
    }

    @Test
    fun `writer paginator splits long documents across multiple pages without losing or duplicating text`() {
        val longParagraphText = (1..260).joinToString(" ") { idx ->
            "PalabraNumero$idx con longitud media para comprobar paginación real."
        }
        val blocks = listOf(
            WriterBlock.Paragraph(text = "Título inicial", style = WriterTextStyle(fontSizeSp = 18f, bold = true)),
            WriterBlock.Paragraph(text = longParagraphText),
            WriterBlock.Paragraph(text = "Párrafo final completo de verificación.")
        )

        val a4Doc = WriterDocument(
            title = "Paginado",
            format = DocumentFormat.DOCX,
            blocks = blocks,
            pageSize = PageSizeOption.A4,
            orientation = PageOrientation.PORTRAIT
        )
        val a4Result = WriterPaginator.paginate(a4Doc)
        assertTrue("Expected A4 multi-page output, got ${a4Result.pageCount}", a4Result.pageCount >= 2)

        // Verificar reconstrucción exacta de los párrafos sin duplicados ni cortes de palabras
        val reconstructedByBlock = mutableMapOf<Int, StringBuilder>()
        a4Result.pages.forEach { page ->
            page.elements.filterIsInstance<PaginatedPageElement.ParagraphSlice>().forEach { slice ->
                val part = slice.paragraph.text.substring(slice.sliceStartInParagraph, slice.sliceEndInParagraph)
                reconstructedByBlock.getOrPut(slice.blockIndex) { StringBuilder() }.append(part)
                if (slice.continuesToNextPage) {
                    val lastChar = slice.paragraph.text.getOrNull(slice.sliceEndInParagraph - 1)
                    val nextChar = slice.paragraph.text.getOrNull(slice.sliceEndInParagraph)
                    val endsAtWordBoundary = lastChar == null || lastChar.isWhitespace() ||
                        nextChar == null || nextChar.isWhitespace()
                    assertTrue("Word split across page break at offset ${slice.sliceEndInParagraph}", endsAtWordBoundary)
                }
            }
        }
        blocks.forEachIndexed { idx, p ->
            assertEquals("Block $idx text mismatch after pagination", p.text, reconstructedByBlock[idx]?.toString())
        }

        // A5 tiene menor altura útil que A4 -> igual o mayor número de páginas
        val a5Result = WriterPaginator.paginate(a4Doc.copy(pageSize = PageSizeOption.A5))
        assertTrue("Expected A5 (${a5Result.pageCount}) > A4 (${a4Result.pageCount})", a5Result.pageCount > a4Result.pageCount)

        // Verificar proporciones de hoja para todos los formatos requeridos
        assertEquals(210f / 297f, PageSizeOption.A4.widthMm(PageOrientation.PORTRAIT) / PageSizeOption.A4.heightMm(PageOrientation.PORTRAIT), 0.01f)
        assertEquals(297f / 210f, PageSizeOption.A4.widthMm(PageOrientation.LANDSCAPE) / PageSizeOption.A4.heightMm(PageOrientation.LANDSCAPE), 0.01f)
        assertTrue(PageSizeOption.entries.containsAll(listOf(
            PageSizeOption.A4, PageSizeOption.A5, PageSizeOption.LETTER,
            PageSizeOption.OFICIO, PageSizeOption.LEGAL, PageSizeOption.EXECUTIVE
        )))
    }

    @Test
    fun `writer inline formatting applies strictly to selection range and tables enforce row column bounds`() {
        val p = WriterBlock.Paragraph(text = "Hola mundo nuevo")
        val styled = WriterTextAndTableEngine.applyStyleToRange(p, 5, 10) { it.copy(bold = true, textColorHex = "#0066CC") }

        assertFalse(WriterTextAndTableEngine.styleAtChar(styled, 0).bold)
        assertTrue(WriterTextAndTableEngine.styleAtChar(styled, 5).bold)
        assertTrue(WriterTextAndTableEngine.styleAtChar(styled, 9).bold)
        assertEquals("#0066CC", WriterTextAndTableEngine.styleAtChar(styled, 7).textColorHex)
        assertFalse(WriterTextAndTableEngine.styleAtChar(styled, 11).bold)

        val cleared = WriterTextAndTableEngine.clearFormatInRange(styled, 5, 8)
        assertFalse(WriterTextAndTableEngine.styleAtChar(cleared, 5).bold)
        assertTrue(WriterTextAndTableEngine.styleAtChar(cleared, 8).bold)

        val table = WriterBlock.Table(rows = listOf(listOf("A1", "B1"), listOf("A2", "B2")))
        val withRow = WriterTextAndTableEngine.insertTableRow(table, rowIndex = 0, above = false)
        assertEquals(3, withRow.rows.size)
        assertTrue(WriterTextAndTableEngine.tableRowHasContent(table, 1))

        val deletedRow = WriterTextAndTableEngine.deleteTableRow(table, 0).getOrThrow()
        assertEquals(1, deletedRow.rows.size)
        assertEquals("A2", deletedRow.rows[0][0])
        assertTrue(WriterTextAndTableEngine.deleteTableRow(deletedRow, 0).isFailure)

        val deletedCol = WriterTextAndTableEngine.deleteTableColumn(deletedRow, 0).getOrThrow()
        assertEquals(1, deletedCol.rows[0].size)
        assertEquals("B2", deletedCol.rows[0][0])
        assertTrue(WriterTextAndTableEngine.deleteTableColumn(deletedCol, 0).isFailure)
    }

    @Test
    fun `calc row and column insert and delete compact cells and safely shift formulas`() {
        val sheet = CalcSheet(
            name = "Datos",
            rowCount = 5,
            colCount = 4,
            cells = mapOf(
                CellCoord(0, 0) to CalcCell("10"),
                CellCoord(1, 0) to CalcCell("20"),
                CellCoord(2, 0) to CalcCell("30"),
                CellCoord(3, 0) to CalcCell("=SUMA(A1:A3)"),
                CellCoord(3, 1) to CalcCell("=\$A\$2*2"),
                CellCoord(1, 2) to CalcCell("Derecha")
            ),
            numericValidationCol = 2,
            columnWidthsDp = mapOf(2 to 120)
        )

        // Insertar fila encima de fila 1 (A2) -> A2 y A3 bajan, =SUMA(A1:A3) -> =SUMA(A1:A4), =$A$2*2 -> =$A$3*2
        val afterInsertRow = CalcSheetOperations.insertRowAbove(sheet, rowIndex = 1, selectedCol = 0)
        assertEquals(6, afterInsertRow.sheet.rowCount)
        assertEquals("20", afterInsertRow.sheet.cells[CellCoord(2, 0)]?.rawInput)
        assertEquals("=SUMA(A1:A4)", afterInsertRow.sheet.cells[CellCoord(4, 0)]?.rawInput)
        assertEquals("=\$A\$3*2", afterInsertRow.sheet.cells[CellCoord(4, 1)]?.rawInput)

        // Eliminar fila 1 de `afterInsertRow` (la fila vacía insertada) -> vuelve exactamente al rango original
        val deleteEmptyImpact = CalcSheetOperations.analyzeDeleteRow(afterInsertRow.sheet, 1)
        assertTrue(deleteEmptyImpact.canDelete)
        assertFalse(deleteEmptyImpact.hasData)
        assertTrue(deleteEmptyImpact.brokenOrUnsafeFormulaCells.isEmpty())

        val afterDeleteInsertedRow = CalcSheetOperations.deleteRow(afterInsertRow.sheet, rowIndex = 1, selectedCol = 0)!!
        assertEquals(5, afterDeleteInsertedRow.sheet.rowCount)
        assertEquals("=SUMA(A1:A3)", afterDeleteInsertedRow.sheet.cells[CellCoord(3, 0)]?.rawInput)

        // Eliminar fila 1 en `sheet` (A2 = 20): =$A$2*2 se marca como referencia rota (#¡REF!)
        val directRefImpact = CalcSheetOperations.analyzeDeleteRow(sheet, 1)
        assertTrue(directRefImpact.hasData)
        assertEquals(listOf(CellCoord(3, 1)), directRefImpact.brokenOrUnsafeFormulaCells)

        // Eliminar columna 1 (B) en `sheet`: la columna C se desplaza hacia la izquierda a B y validationCol pasa a 1
        val afterDeleteCol = CalcSheetOperations.deleteColumn(sheet, colIndex = 1, selectedRow = 0)!!
        assertEquals(3, afterDeleteCol.sheet.colCount)
        assertEquals("Derecha", afterDeleteCol.sheet.cells[CellCoord(1, 1)]?.rawInput)
        assertEquals(1, afterDeleteCol.sheet.numericValidationCol)
        assertEquals(120, afterDeleteCol.sheet.columnWidthsDp[1])

        // Impedir borrar si solo queda una fila o una columna
        val singleCellSheet = CalcSheet(name = "Única", rowCount = 1, colCount = 1)
        assertFalse(CalcSheetOperations.analyzeDeleteRow(singleCellSheet, 0).canDelete)
        assertFalse(CalcSheetOperations.analyzeDeleteColumn(singleCellSheet, 0).canDelete)
        assertNull(CalcSheetOperations.deleteRow(singleCellSheet, 0, 0))
        assertNull(CalcSheetOperations.deleteColumn(singleCellSheet, 0, 0))
    }

    @Test
    fun `grid compact metadata uses DD MM yy date and spanish decimal sizes`() {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("Europe/Madrid"), EsFormat.spanishLocale).apply {
            set(2026, Calendar.NOVEMBER, 18, 9, 15, 0)
            set(Calendar.MILLISECOND, 0)
        }
        assertEquals("18/11/26", EsFormat.formatShortDateTwoDigitYear(cal.timeInMillis))
        assertEquals("18/11/2026", EsFormat.formatShortDate(cal.timeInMillis))

        assertEquals("10,1 MB", formatCompactGridFileSizeSpanish((10.1 * 1024 * 1024).toLong()))
        assertEquals("2,2 MB", formatCompactGridFileSizeSpanish((2.2 * 1024 * 1024).toLong()))
        assertEquals("500 KB", formatCompactGridFileSizeSpanish(500L * 1024L))
    }

    @Test
    fun `pdf search engine normalizes accents and case finds all occurrences merges rects and extracts from pdf`() = runBlocking {
        // 1. Prueba unitaria pura de normalización de tildes/mayúsculas, saltos de línea y rotación de coordenadas
        val rawPage0 = "El camión azul pasó\njunto al CAMION verde y camión final."
        val boxes0 = rawPage0.mapIndexed { idx, ch ->
            if (ch.isWhitespace()) null
            else {
                val col = (idx % 20)
                val row = idx / 20
                PdfNormalizedRect(
                    left = (0.05f + col * 0.03f).coerceIn(0f, 0.95f),
                    top = (0.10f + row * 0.06f).coerceIn(0f, 0.90f),
                    right = (0.075f + col * 0.03f).coerceIn(0f, 0.98f),
                    bottom = (0.14f + row * 0.06f).coerceIn(0f, 0.95f)
                )
            }
        }
        val pageIdx0 = PdfSearchEngine.buildPageIndexFromText(0, rawPage0, boxes0)
        val allMatches = PdfSearchEngine.search(listOf(pageIdx0), "  camion  ")
        assertEquals(3, allMatches.size)
        assertTrue(allMatches.all { it.rects.isNotEmpty() && it.pageIndex == 0 })

        val crossLineMatches = PdfSearchEngine.search(listOf(pageIdx0), "paso junto")
        assertEquals(1, crossLineMatches.size)
        assertTrue(crossLineMatches.first().rects.size >= 2)

        val richRaw = "La adminis-\ntración del ediﬁcio «N.I.F. 123» en España: Hola, mundo; Art. 14 — pingüino y e\u00ADmail 1,50 y 1 50."
        val richBoxes = richRaw.mapIndexed { idx, ch ->
            if (ch.isWhitespace()) null
            else PdfNormalizedRect(
                left = (0.04f + (idx % 30) * 0.03f).coerceIn(0f, 0.94f),
                top = (0.08f + (idx / 30) * 0.08f).coerceIn(0f, 0.90f),
                right = (0.065f + (idx % 30) * 0.03f).coerceIn(0f, 0.98f),
                bottom = (0.13f + (idx / 30) * 0.08f).coerceIn(0f, 0.95f)
            )
        }
        val richPage = PdfSearchEngine.buildPageIndexFromText(0, richRaw, richBoxes)
        assertEquals(1, PdfSearchEngine.search(listOf(richPage), "ADMINISTRACION").size)
        assertEquals(1, PdfSearchEngine.search(listOf(richPage), "EDIFICIO").size)
        assertEquals(1, PdfSearchEngine.search(listOf(richPage), "espana").size)
        assertEquals(1, PdfSearchEngine.search(listOf(richPage), "hola mundo").size)
        assertEquals(1, PdfSearchEngine.search(listOf(richPage), "art 14").size)
        assertEquals(1, PdfSearchEngine.search(listOf(richPage), "nif").size)
        assertEquals(1, PdfSearchEngine.search(listOf(richPage), "PINGUINO").size)
        assertEquals(1, PdfSearchEngine.search(listOf(richPage), "email").size)
        // Una consulta con puntuación numérica explícita respeta esa puntuación sin falsos positivos
        assertEquals(1, PdfSearchEngine.search(listOf(richPage), "1,50").size)

        val r0 = PdfNormalizedRect(0.12f, 0.25f, 0.42f, 0.31f)
        val r360 = r0.rotatedClockwise(90).rotatedClockwise(90).rotatedClockwise(90).rotatedClockwise(90)
        assertEquals(r0.left, r360.left, 1e-4f)
        assertEquals(r0.top, r360.top, 1e-4f)
        assertEquals(r0.right, r360.right, 1e-4f)
        assertEquals(r0.bottom, r360.bottom, 1e-4f)

        // 2. Prueba real con PDFBox: múltiples coincidencias en varias páginas y PDF escaneado sin texto
        val context = ApplicationProvider.getApplicationContext<Context>()
        PDFBoxResourceLoader.init(context)

        val textPdf = File.createTempFile("search_real_", ".pdf", context.cacheDir)
        val scannedPdf = File.createTempFile("search_scanned_", ".pdf", context.cacheDir)
        try {
            PDDocument().use { doc ->
                val p1 = PDPage()
                doc.addPage(p1)
                PDPageContentStream(doc, p1).use { cs ->
                    cs.beginText()
                    cs.setFont(PDType1Font.HELVETICA, 12f)
                    cs.newLineAtOffset(72f, 700f)
                    cs.showText("Primer camion en pagina uno y segundo CAMION aqui.")
                    cs.endText()
                }
                val p2 = PDPage()
                doc.addPage(p2)
                PDPageContentStream(doc, p2).use { cs ->
                    cs.beginText()
                    cs.setFont(PDType1Font.HELVETICA, 12f)
                    cs.newLineAtOffset(72f, 650f)
                    cs.showText("Tercera aparicion de camion en pagina dos.")
                    cs.endText()
                }
                doc.save(textPdf)
            }

            val indexRes = PdfSearchEngine.extractSearchIndex(context, textPdf).getOrThrow()
            assertTrue(indexRes.hasSearchableText)
            val realMatches = PdfSearchEngine.search(indexRes.pages, "camión")
            assertEquals(3, realMatches.size)
            assertEquals(0, realMatches[0].pageIndex)
            assertEquals(0, realMatches[1].pageIndex)
            assertEquals(1, realMatches[2].pageIndex)
            assertTrue(realMatches.all { it.rects.isNotEmpty() })

            // PDF sin texto buscable (página en blanco / solo gráfico)
            PDDocument().use { doc ->
                doc.addPage(PDPage())
                doc.save(scannedPdf)
            }
            val emptyRes = PdfSearchEngine.extractSearchIndex(context, scannedPdf).getOrThrow()
            assertFalse(emptyRes.hasSearchableText)
            assertTrue(PdfSearchEngine.search(emptyRes.pages, "camion").isEmpty())
        } finally {
            textPdf.delete()
            scannedPdf.delete()
        }
    }
}
