package com.example

import android.content.Context
import android.graphics.Color
import androidx.test.core.app.ApplicationProvider
import com.example.engine.PdfCompressionLevel
import com.example.engine.PdfInkAnnotation
import com.example.engine.PdfPageSpec
import com.example.engine.PdfSplitMode
import com.example.engine.PdfTextStampAnnotation
import com.example.engine.PdfToolboxEngine
import com.example.engine.PdfWatermarkOptions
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
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PdfToolboxEngineTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        PDFBoxResourceLoader.init(context)
    }

    private fun createSamplePdf(name: String, pageLabels: List<String>): File {
        val file = tempFolder.newFile(name)
        PDDocument().use { doc ->
            pageLabels.forEach { label ->
                val page = PDPage(PDRectangle.A4)
                doc.addPage(page)
                PDPageContentStream(doc, page).use { cs ->
                    cs.beginText()
                    cs.setFont(PDType1Font.HELVETICA_BOLD, 14f)
                    cs.newLineAtOffset(72f, 700f)
                    cs.showText(label)
                    cs.endText()
                }
            }
            doc.save(file)
        }
        return file
    }

    private fun extractPageText(file: File, oneBasedPage: Int): String {
        PDDocument.load(file).use { doc ->
            val stripper = PDFTextStripper().apply {
                startPage = oneBasedPage
                endPage = oneBasedPage
            }
            return stripper.getText(doc).trim()
        }
    }

    @Test
    fun `parsePageRanges parses single pages ranges and deduplicates`() {
        val parsed = PdfToolboxEngine.parsePageRanges("1-3, 5, 2, 7-6", 8).getOrThrow()
        assertEquals(listOf(0, 1, 2, 4, 6, 5), parsed)
    }

    @Test
    fun `parsePageRanges rejects out of range and blank inputs`() {
        assertTrue(PdfToolboxEngine.parsePageRanges("", 5).isFailure)
        assertTrue(PdfToolboxEngine.parsePageRanges("0", 5).isFailure)
        assertTrue(PdfToolboxEngine.parsePageRanges("2-7", 5).isFailure)
        assertTrue(PdfToolboxEngine.parsePageRanges("abc", 5).isFailure)
    }

    @Test
    fun `buildSplitChunks splits every N pages cleanly`() {
        val chunks = PdfToolboxEngine.buildSplitChunks(PdfSplitMode.EveryNPages(2), 5).getOrThrow()
        assertEquals(3, chunks.size)
        assertEquals(listOf(0, 1), chunks[0].pageIndices0Based)
        assertEquals(listOf(2, 3), chunks[1].pageIndices0Based)
        assertEquals(listOf(4), chunks[2].pageIndices0Based)
    }

    @Test
    fun `normalizedScreenToPdfPoint maps all four rotations accurately`() {
        val box = PDRectangle(0f, 0f, 600f, 800f)

        val (x0, y0) = PdfToolboxEngine.normalizedScreenToPdfPoint(0.25f, 0.25f, box, 0)
        assertEquals(150f, x0, 0.01f)
        assertEquals(600f, y0, 0.01f)

        val (x90, y90) = PdfToolboxEngine.normalizedScreenToPdfPoint(0f, 0f, box, 90)
        assertEquals(0f, x90, 0.01f)
        assertEquals(0f, y90, 0.01f)

        val (x180, y180) = PdfToolboxEngine.normalizedScreenToPdfPoint(0f, 0f, box, 180)
        assertEquals(600f, x180, 0.01f)
        assertEquals(0f, y180, 0.01f)

        val (x270, y270) = PdfToolboxEngine.normalizedScreenToPdfPoint(0f, 0f, box, 270)
        assertEquals(600f, x270, 0.01f)
        assertEquals(800f, y270, 0.01f)
    }

    @Test
    fun `mergePdfs combines multiple PDFs preserving vector text order`() = runTest {
        val pdfA = createSamplePdf("a.pdf", listOf("DocA Page1", "DocA Page2"))
        val pdfB = createSamplePdf("b.pdf", listOf("DocB Page1"))
        val merged = File(tempFolder.root, "merged.pdf")

        val totalPages = PdfToolboxEngine.mergePdfs(context, listOf(pdfA, pdfB), merged).getOrThrow()
        assertEquals(3, totalPages)
        assertTrue(extractPageText(merged, 1).contains("DocA Page1"))
        assertTrue(extractPageText(merged, 2).contains("DocA Page2"))
        assertTrue(extractPageText(merged, 3).contains("DocB Page1"))
    }

    @Test
    fun `splitPdf extracts single range and splits every page`() = runTest {
        val src = createSamplePdf("multi.pdf", listOf("Alpha", "Beta", "Gamma", "Delta"))
        val outDir = tempFolder.newFolder("split_out")

        val single = PdfToolboxEngine.splitPdf(
            context = context,
            sourceFile = src,
            mode = PdfSplitMode.ExtractRangesSingle("2-3"),
            outputDir = outDir,
            baseTitle = "Informe"
        ).getOrThrow()
        assertEquals(1, single.size)
        assertEquals(2, single[0].pageCount)
        assertTrue(extractPageText(single[0].file, 1).contains("Beta"))
        assertTrue(extractPageText(single[0].file, 2).contains("Gamma"))

        val perPage = PdfToolboxEngine.splitPdf(
            context = context,
            sourceFile = src,
            mode = PdfSplitMode.EveryNPages(1),
            outputDir = outDir,
            baseTitle = "Hoja"
        ).getOrThrow()
        assertEquals(4, perPage.size)
        assertTrue(extractPageText(perPage[3].file, 1).contains("Delta"))
    }

    @Test
    fun `organizePdfPages reorders rotates and removes pages`() = runTest {
        val src = createSamplePdf("org.pdf", listOf("First", "Second", "Third"))
        val out = File(tempFolder.root, "organized.pdf")

        val specs = listOf(
            PdfPageSpec(src, sourcePageIndex = 2, extraRotationDegrees = 90),
            PdfPageSpec(src, sourcePageIndex = 0, extraRotationDegrees = 180)
        )
        val count = PdfToolboxEngine.organizePdfPages(context, specs, out).getOrThrow()
        assertEquals(2, count)

        PDDocument.load(out).use { doc ->
            assertEquals(2, doc.numberOfPages)
            assertEquals(90, doc.getPage(0).rotation)
            assertEquals(180, doc.getPage(1).rotation)
        }
        assertTrue(extractPageText(out, 1).replace(Regex("\\s+"), "").contains("Third"))
        assertTrue(extractPageText(out, 2).replace(Regex("\\s+"), "").contains("First"))
    }

    @Test
    fun `applyAnnotationsAndMarks draws ink stamps watermark and page numbers`() = runTest {
        val src = createSamplePdf("ann.pdf", listOf("Contrato Base", "Anexo Uno"))
        val out = File(tempFolder.root, "annotated.pdf")

        val pages = PdfToolboxEngine.applyAnnotationsAndMarks(
            context = context,
            sourceFile = src,
            inkStrokes = listOf(
                PdfInkAnnotation(
                    pageIndex = 0,
                    points = listOf(0.2f to 0.3f, 0.4f to 0.35f, 0.6f to 0.3f),
                    colorArgb = Color.RED
                )
            ),
            textStamps = listOf(
                PdfTextStampAnnotation(
                    pageIndex = 0,
                    xFraction = 0.2f,
                    yFraction = 0.5f,
                    text = "APROBADO",
                    colorArgb = Color.BLUE,
                    isBoxedStamp = true
                )
            ),
            watermark = PdfWatermarkOptions(text = "CONFIDENCIAL", addPageNumbers = true),
            outputFile = out
        ).getOrThrow()

        assertEquals(2, pages)
        val page1Text = extractPageText(out, 1)
        assertTrue(page1Text.contains("Contrato Base"))
        assertTrue(page1Text.contains("APROBADO"))
        assertTrue(page1Text.contains("CONFIDENCIAL"))
        assertTrue(page1Text.contains("1 de 2"))
    }

    @Test
    fun `protectPdf and unlockPdf enforce and remove encryption`() = runTest {
        val src = createSamplePdf("secret.pdf", listOf("Contenido Privado"))
        val protectedFile = File(tempFolder.root, "protected.pdf")
        val unlockedFile = File(tempFolder.root, "unlocked.pdf")

        PdfToolboxEngine.protectPdf(
            context = context,
            sourceFile = src,
            userPassword = "clave123",
            allowPrinting = true,
            allowCopying = false,
            outputFile = protectedFile
        ).getOrThrow()

        val summary = PdfToolboxEngine.probePdfSummary(context, protectedFile).getOrThrow()
        assertTrue(summary.isEncrypted)

        val wrongUnlock = PdfToolboxEngine.unlockPdf(context, protectedFile, "incorrecta", unlockedFile)
        assertTrue(wrongUnlock.isFailure)

        val okCount = PdfToolboxEngine.unlockPdf(context, protectedFile, "clave123", unlockedFile).getOrThrow()
        assertEquals(1, okCount)

        val unlockedSummary = PdfToolboxEngine.probePdfSummary(context, unlockedFile).getOrThrow()
        assertFalse(unlockedSummary.isEncrypted)
        assertTrue(extractPageText(unlockedFile, 1).contains("Contenido Privado"))
    }

    @Test
    fun `compressPdf handles vector PDF cleanly without inflation`() = runTest {
        val src = createSamplePdf("vec.pdf", listOf("Solo texto vectorial"))
        val out = File(tempFolder.root, "compressed.pdf")

        val stats = PdfToolboxEngine.compressPdf(
            context = context,
            sourceFile = src,
            level = PdfCompressionLevel.BALANCED,
            outputFile = out
        ).getOrThrow()

        assertEquals(1, stats.pageCount)
        assertTrue(out.exists())
        assertTrue(stats.compressedBytes <= stats.originalBytes)
    }
}
