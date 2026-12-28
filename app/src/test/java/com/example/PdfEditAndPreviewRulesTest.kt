package com.example

import android.content.Context
import android.graphics.Color
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.DocumentEntity
import com.example.data.DocumentRepository
import com.example.data.NexoDeskDatabase
import com.example.engine.PdfAddedTextItem
import com.example.engine.PdfConversionResult
import com.example.engine.PdfDocumentMetadata
import com.example.engine.PdfEditEngine
import com.example.engine.PdfEditFontFamily
import com.example.engine.PdfTextModification
import com.example.engine.PdfToDocxConverter
import com.example.engine.WriterCodec
import com.example.model.DocumentFormat
import com.example.model.PageOrientation
import com.example.model.PageSizeOption
import com.example.model.ParagraphKind
import com.example.model.TextAlignOption
import com.example.model.WriterBlock
import com.example.model.WriterCharacterSpan
import com.example.model.WriterDocument
import com.example.model.WriterTextStyle
import com.example.viewmodel.DocumentBrowserListRules
import com.example.viewmodel.DocumentFilter
import com.example.viewmodel.DocumentSortOrder
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PdfEditAndPreviewRulesTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        PDFBoxResourceLoader.init(context)
    }

    @Test
    fun `docx write and read preserves rich styles spans tables page geometry and headers`() {
        val baseStyle = WriterTextStyle(
            fontSizeSp = 12f,
            fontFamilyName = "Georgia",
            textColorHex = "#1E293B",
            align = TextAlignOption.CENTER,
            lineSpacingMultiplier = 1.5f,
            indentLevel = 1
        )
        val styledParagraph = WriterBlock.Paragraph(
            text = "Texto normal y negrita roja resaltada.",
            kind = ParagraphKind.NORMAL,
            style = baseStyle,
            spans = listOf(
                WriterCharacterSpan(
                    start = 15,
                    end = 27,
                    style = baseStyle.copy(
                        bold = true,
                        italic = true,
                        underline = true,
                        textColorHex = "#B91C1C",
                        highlightColorHex = "#FEF08A"
                    )
                )
            )
        )
        val heading = WriterBlock.Paragraph(
            text = "Informe Anual",
            kind = ParagraphKind.HEADING_1,
            style = WriterTextStyle(bold = true, fontSizeSp = 22f, fontFamilyName = "Roboto", align = TextAlignOption.LEFT)
        )
        val table = WriterBlock.Table(
            rows = listOf(
                listOf("Concepto", "Importe"),
                listOf("Licencia", "120,50 €")
            ),
            hasHeaderRow = true
        )

        val original = WriterDocument(
            title = "Fidelidad",
            format = DocumentFormat.DOCX,
            blocks = listOf(heading, styledParagraph, table),
            orientation = PageOrientation.LANDSCAPE,
            pageSize = PageSizeOption.LETTER,
            pageMarginDp = 32,
            headerText = "Encabezado Oficial",
            footerText = "Pie Confidencial",
            showPageNumbers = true
        )

        val out = ByteArrayOutputStream()
        WriterCodec.write(original, out)
        val roundTrip = WriterCodec.read(ByteArrayInputStream(out.toByteArray()), "Fidelidad", DocumentFormat.DOCX)

        assertEquals(PageOrientation.LANDSCAPE, roundTrip.orientation)
        assertEquals(PageSizeOption.LETTER, roundTrip.pageSize)
        assertTrue(roundTrip.headerText.contains("Encabezado Oficial"))
        assertTrue(roundTrip.footerText.contains("Pie Confidencial"))
        assertTrue(roundTrip.showPageNumbers)

        val parsedHeading = roundTrip.blocks[0] as WriterBlock.Paragraph
        assertEquals(ParagraphKind.HEADING_1, parsedHeading.kind)
        assertEquals("Informe Anual", parsedHeading.text)

        val parsedPara = roundTrip.blocks[1] as WriterBlock.Paragraph
        assertEquals(TextAlignOption.CENTER, parsedPara.style.align)
        assertEquals(1, parsedPara.style.indentLevel)
        assertEquals("Georgia", parsedPara.style.fontFamilyName)
        assertTrue(parsedPara.spans.isNotEmpty())
        val matchedSpan = parsedPara.spans.firstOrNull { parsedPara.text.substring(it.start, it.end).contains("negrita roja") }
        assertTrue("Expected formatted span to be preserved, spans=${parsedPara.spans}", matchedSpan != null)
        assertTrue(matchedSpan!!.style.bold)
        assertTrue(matchedSpan.style.italic)
        assertTrue(matchedSpan.style.underline)
        assertEquals("#B91C1C", matchedSpan.style.textColorHex.uppercase())

        val parsedTable = roundTrip.blocks.filterIsInstance<WriterBlock.Table>().first()
        assertEquals(2, parsedTable.rows.size)
        assertEquals("120,50 €", parsedTable.rows[1][1])
    }

    @Test
    fun `pdf to docx conversion preserves heading color alignment and exports valid docx`() = runTest {
        val pdfFile = tempFolder.newFile("styled_source.pdf")
        PDDocument().use { doc ->
            val page = PDPage(PDRectangle.A4)
            doc.addPage(page)
            PDPageContentStream(doc, page).use { cs ->
                cs.beginText()
                cs.setFont(PDType1Font.HELVETICA_BOLD, 20f)
                cs.setNonStrokingColor(0.75f, 0.10f, 0.15f)
                cs.newLineAtOffset(210f, 760f)
                cs.showText("Informe Ejecutivo")
                cs.endText()

                cs.beginText()
                cs.setFont(PDType1Font.TIMES_ROMAN, 12f)
                cs.setNonStrokingColor(0.05f, 0.10f, 0.25f)
                cs.newLineAtOffset(72f, 710f)
                cs.showText("Parrafo con tipografia Times normal en el cuerpo del documento.")
                cs.endText()
            }
            doc.save(pdfFile)
        }

        val mediaDir = tempFolder.newFolder("docx_media")
        val result = PdfToDocxConverter.convertPdfToWriterDocument(
            context = context,
            pdfFile = pdfFile,
            title = "Informe Ejecutivo",
            author = "NexoDesk",
            mediaDir = mediaDir,
            onProgress = {}
        )
        assertTrue("Expected Success but got $result", result is PdfConversionResult.Success)
        val writerDoc = (result as PdfConversionResult.Success).document
        val paragraphs = writerDoc.blocks.filterIsInstance<WriterBlock.Paragraph>()
        assertTrue(paragraphs.size >= 2)
        val heading = paragraphs.first { it.text.contains("Informe Ejecutivo") }
        assertTrue(heading.style.bold)
        assertEquals(TextAlignOption.CENTER, heading.style.align)
        assertTrue(heading.style.textColorHex != "#171C24")

        val outDocx = tempFolder.newFile("converted.docx")
        WriterCodec.write(writerDoc, outDocx)
        assertTrue(outDocx.length() > 1000L)
        val reRead = WriterCodec.read(outDocx, DocumentFormat.DOCX, mediaDir)
        assertTrue(reRead.blocks.filterIsInstance<WriterBlock.Paragraph>().any { it.text.contains("Informe Ejecutivo") })
    }

    @Test
    fun `pdf edit engine modifies text adds unicode text and updates document metadata`() = runTest {
        val pdfFile = tempFolder.newFile("editable.pdf")
        PDDocument().use { doc ->
            val page = PDPage(PDRectangle.A4)
            doc.addPage(page)
            PDPageContentStream(doc, page).use { cs ->
                cs.beginText()
                cs.setFont(PDType1Font.HELVETICA_BOLD, 16f)
                cs.newLineAtOffset(72f, 720f)
                cs.showText("Linea original editable")
                cs.endText()
            }
            doc.documentInformation.apply {
                title = "Titulo Viejo"
                author = "Autor Viejo"
            }
            doc.save(pdfFile)
        }

        val blocksResult = PdfEditEngine.extractEditableTextBlocks(context, pdfFile, 0)
        assertTrue(blocksResult.isSuccess)
        val blocks = blocksResult.getOrThrow()
        assertFalse("Expected at least one extracted editable block", blocks.isEmpty())
        val targetBlock = blocks.first { it.originalText.contains("Linea original") }
        assertTrue(targetBlock.leftNorm < targetBlock.rightNorm)
        assertTrue(targetBlock.topNorm < targetBlock.bottomNorm)

        val editedFile = tempFolder.newFile("edited_out.pdf")
        val modification = PdfTextModification(
            pageIndex = 0,
            originalBlock = targetBlock,
            newText = "Texto corregido €",
            fontSizePt = targetBlock.fontSizePt,
            fontFamily = PdfEditFontFamily.SANS,
            isBold = true,
            isItalic = false,
            textColorArgb = Color.rgb(15, 23, 42),
            backgroundColorArgb = Color.WHITE
        )
        val addedText = PdfAddedTextItem(
            pageIndex = 0,
            xFraction = 0.15f,
            yFraction = 0.35f,
            text = "Nota añil 99 €",
            fontSizePt = 13f,
            fontFamily = PdfEditFontFamily.SERIF,
            isBold = false,
            isItalic = true,
            colorArgb = Color.rgb(29, 78, 216)
        )
        val newMeta = PdfDocumentMetadata(
            title = "Contrato 2026",
            author = "María Pérez",
            subject = "Revisión legal",
            keywords = "nexodesk, pdf",
            creator = "NexoDesk Editor PDF"
        )

        val applyResult = PdfEditEngine.applyPdfEdits(
            context = context,
            sourceFile = pdfFile,
            modifications = listOf(modification),
            addedTexts = listOf(addedText),
            addedImages = emptyList(),
            metadataUpdate = newMeta,
            outputFile = editedFile
        )
        assertTrue("Expected applyPdfEdits success: ${applyResult.exceptionOrNull()}", applyResult.isSuccess)
        assertEquals(3, applyResult.getOrNull())

        val readMeta = PdfEditEngine.readPdfMetadata(context, editedFile).getOrThrow()
        assertEquals("Contrato 2026", readMeta.title)
        assertEquals("María Pérez", readMeta.author)
        assertEquals("Revisión legal", readMeta.subject)
        assertEquals("nexodesk, pdf", readMeta.keywords)
        assertEquals("NexoDesk Editor PDF", readMeta.creator)

        val extractedAfter = PDDocument.load(editedFile).use { doc ->
            PDFTextStripper().getText(doc)
        }
        assertTrue("Expected updated text in $extractedAfter", extractedAfter.contains("Texto corregido"))
        assertTrue("Expected added Unicode text in $extractedAfter", extractedAfter.contains("Nota"))
    }

    @Test
    fun `vista previa caps to 10 items deduplicates repeats and places most recently opened first`() {
        val docs = mutableListOf<DocumentEntity>()
        // 7 copias repetidas del mismo documento con distintos IDs y fechas
        for (i in 1..7) {
            docs += sampleDoc(
                id = "dup-$i",
                title = "Factura Proveedor",
                ext = "pdf",
                lastModified = 1_000L + i * 100L,
                lastOpenedAt = if (i == 7) 9_999L else 0L
            )
        }
        // Otros 12 documentos distintos
        for (k in 1..12) {
            docs += sampleDoc(
                id = "other-$k",
                title = "Documento $k",
                ext = "docx",
                lastModified = 2_000L + k * 50L,
                lastOpenedAt = 0L
            )
        }

        val vistaPrevia = DocumentBrowserListRules.computeVisibleDocuments(
            allDocs = docs,
            query = "",
            filter = DocumentFilter.ALL,
            folder = null,
            sort = DocumentSortOrder.MODIFIED_DESC,
            isGridView = true
        )

        assertEquals(10, vistaPrevia.size)
        assertEquals(1, vistaPrevia.count { it.title == "Factura Proveedor" && it.formatExtension == "pdf" })
        assertEquals("dup-7", vistaPrevia.first().id)

        // Al abrir un documento antiguo sin modificarlo, pasa a ser el #1 en Vista Previa y Recientes
        val withOpenedOld = docs.map {
            if (it.id == "other-1") it.copy(lastOpenedAt = 20_000L) else it
        }
        val afterOpenPreview = DocumentBrowserListRules.computeVisibleDocuments(
            allDocs = withOpenedOld,
            query = "",
            filter = DocumentFilter.ALL,
            folder = null,
            sort = DocumentSortOrder.MODIFIED_DESC,
            isGridView = true
        )
        assertEquals(10, afterOpenPreview.size)
        assertEquals("other-1", afterOpenPreview.first().id)

        val recent = DocumentBrowserListRules.computeVisibleDocuments(
            allDocs = withOpenedOld,
            query = "",
            filter = DocumentFilter.RECENT,
            folder = null,
            sort = DocumentSortOrder.MODIFIED_DESC,
            isGridView = false
        )
        assertEquals(10, recent.size)
        assertEquals("other-1", recent.first().id)
        assertEquals(1, recent.count { it.title == "Factura Proveedor" && it.formatExtension == "pdf" })
    }

    @Test
    fun `removeFromPreview hides document only from vista previa without trashing or touching destination file`() = runTest {
        val db = Room.inMemoryDatabaseBuilder(context, NexoDeskDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = db.documentDao()
            val repo = DocumentRepository(context, dao)
            val diskFile = tempFolder.newFile("contrato_externo.pdf").apply {
                writeText("contenido original intacto")
            }
            val entityNewest = DocumentEntity(
                id = "doc-new",
                title = "Contrato Externo",
                fileName = diskFile.name,
                filePath = diskFile.absolutePath,
                formatExtension = "pdf",
                moduleName = "WRITER",
                sizeBytes = diskFile.length(),
                lastModified = 10_000L,
                lastOpenedAt = 12_000L
            )
            val entityOldDup = entityNewest.copy(
                id = "doc-old-dup",
                lastModified = 5_000L,
                lastOpenedAt = 0L
            )
            val otherDoc = sampleDoc(
                id = "other-keep",
                title = "Nota Suelta",
                ext = "txt",
                lastModified = 8_000L,
                lastOpenedAt = 0L
            )
            dao.upsert(entityNewest)
            dao.upsert(entityOldDup)
            dao.upsert(otherDoc)

            repo.removeFromPreview(entityNewest)

            // El archivo físico en disco no se ha borrado ni alterado
            assertTrue(diskFile.exists())
            assertEquals("contenido original intacto", diskFile.readText())

            // No está en la papelera, solo marcado como oculto de Vista Previa
            val stored = dao.getById("doc-new")!!
            assertFalse(stored.isTrashed)
            assertTrue(stored.hiddenFromPreview)

            val allDocs = dao.getNonTrashed()
            assertEquals(3, allDocs.size)

            // Desaparece de Vista Previa (ni la copia principal ni la duplicada reaparecen)
            val previewDocs = DocumentBrowserListRules.computeVisibleDocuments(
                allDocs = allDocs,
                query = "",
                filter = DocumentFilter.ALL,
                folder = null,
                sort = DocumentSortOrder.MODIFIED_DESC,
                isGridView = true
            )
            assertFalse(previewDocs.any { it.title == "Contrato Externo" })
            assertTrue(previewDocs.any { it.id == "other-keep" })

            // Sigue apareciendo en Listado y filtro PDF sin moverse a papelera
            val listDocs = DocumentBrowserListRules.computeVisibleDocuments(
                allDocs = allDocs,
                query = "",
                filter = DocumentFilter.ALL,
                folder = null,
                sort = DocumentSortOrder.MODIFIED_DESC,
                isGridView = false
            )
            assertTrue(listDocs.any { it.id == "doc-new" })

            val pdfFilterGridDocs = DocumentBrowserListRules.computeVisibleDocuments(
                allDocs = allDocs,
                query = "",
                filter = DocumentFilter.PDF,
                folder = null,
                sort = DocumentSortOrder.MODIFIED_DESC,
                isGridView = true
            )
            assertTrue(pdfFilterGridDocs.any { it.id == "doc-new" })

            // Si el usuario vuelve a abrirlo explícitamente más adelante, reaparece en Vista Previa primero
            repo.markDocumentOpened("doc-new")
            val previewAfterReopen = DocumentBrowserListRules.computeVisibleDocuments(
                allDocs = dao.getNonTrashed(),
                query = "",
                filter = DocumentFilter.ALL,
                folder = null,
                sort = DocumentSortOrder.MODIFIED_DESC,
                isGridView = true
            )
            assertEquals("doc-new", previewAfterReopen.first().id)
        } finally {
            db.close()
        }
    }

    @Test
    fun `database downgrades cleanly from v6 notes build to v4 preserving all documents`() = runTest {
        val dbFile = tempFolder.newFile("downgrade_v6.db")
        dbFile.delete()
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbFile.absolutePath)
                .callback(object : SupportSQLiteOpenHelper.Callback(6) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS documents (
                                id TEXT NOT NULL PRIMARY KEY,
                                title TEXT NOT NULL,
                                fileName TEXT NOT NULL,
                                filePath TEXT NOT NULL,
                                formatExtension TEXT NOT NULL,
                                moduleName TEXT NOT NULL,
                                sizeBytes INTEGER NOT NULL,
                                lastModified INTEGER NOT NULL,
                                isFavorite INTEGER NOT NULL,
                                previewSnippet TEXT NOT NULL,
                                folderName TEXT NOT NULL,
                                isTrashed INTEGER NOT NULL,
                                trashedAt INTEGER,
                                lastOpenedAt INTEGER NOT NULL,
                                hiddenFromPreview INTEGER NOT NULL,
                                isPinned INTEGER NOT NULL,
                                manualOrder INTEGER NOT NULL
                            )
                            """.trimIndent()
                        )
                        db.execSQL("CREATE TABLE IF NOT EXISTS notes (id TEXT NOT NULL PRIMARY KEY, title TEXT NOT NULL)")
                        db.execSQL("CREATE TABLE IF NOT EXISTS note_folders (id TEXT NOT NULL PRIMARY KEY, name TEXT NOT NULL)")
                        db.execSQL("CREATE TABLE IF NOT EXISTS note_labels (id TEXT NOT NULL PRIMARY KEY, name TEXT NOT NULL)")
                        db.execSQL(
                            """
                            INSERT INTO documents VALUES (
                                'doc-v6', 'Acta Guardada', 'acta.docx', '/tmp/acta.docx', 'docx', 'WRITER',
                                2048, 1700000000000, 1, 'Resumen', 'Trabajo', 0, NULL, 1700000005000, 0, 1, 3
                            )
                            """.trimIndent()
                        )
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()
        )
        helper.writableDatabase.close()
        helper.close()

        val migratedDb = Room.databaseBuilder(context, NexoDeskDatabase::class.java, dbFile.absolutePath)
            .addMigrations(*NexoDeskDatabase.ALL_MIGRATIONS)
            .setJournalMode(RoomDatabase.JournalMode.TRUNCATE)
            .allowMainThreadQueries()
            .build()
        try {
            val doc = migratedDb.documentDao().getById("doc-v6")
            assertTrue(doc != null)
            assertEquals("Acta Guardada", doc!!.title)
            assertEquals("Trabajo", doc.folderName)
            assertTrue(doc.isFavorite)
            assertEquals(1700000005000L, doc.lastOpenedAt)

            migratedDb.openHelper.writableDatabase.query(
                "SELECT name FROM sqlite_master WHERE type='table' AND name IN ('notes','note_folders','note_labels')"
            ).use { cursor ->
                assertEquals(0, cursor.count)
            }
        } finally {
            migratedDb.close()
            dbFile.delete()
        }
    }

    private fun sampleDoc(
        id: String,
        title: String,
        ext: String,
        lastModified: Long,
        lastOpenedAt: Long
    ): DocumentEntity {
        val file = File(tempFolder.root, "$id.$ext")
        return DocumentEntity(
            id = id,
            title = title,
            fileName = "$id.$ext",
            filePath = file.absolutePath,
            formatExtension = ext,
            moduleName = if (ext == "pdf") "WRITER" else "WRITER",
            sizeBytes = 1024L,
            lastModified = lastModified,
            lastOpenedAt = lastOpenedAt
        )
    }
}
