package com.example

import com.example.engine.CalcCodec
import com.example.engine.FormulaEngine
import com.example.engine.HtmlMhtAndMarkdownCodec
import com.example.engine.ImpressCodec
import com.example.engine.LegacyExcelCodec
import com.example.engine.LegacyPowerPointCodec
import com.example.engine.LegacyWordDocCodec
import com.example.engine.OfficeFormatSniffer
import com.example.engine.Ole2CompoundReader
import com.example.engine.RtfCodec
import com.example.engine.WriterCodec
import com.example.model.CalcCell
import com.example.model.CalcSheet
import com.example.model.CalcWorkbook
import com.example.model.CellCoord
import com.example.model.DocumentFormat
import com.example.model.ImpressPresentation
import com.example.model.OfficeModule
import com.example.model.ParagraphKind
import com.example.model.SlideElement
import com.example.model.SlideElementKind
import com.example.model.SlideItem
import com.example.model.WriterBlock
import com.example.model.WriterDocument
import com.example.model.WriterTextStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.StandardCharsets
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class OfficeFormatsCompatibilityTest {

    @Test
    fun `module mime filters isolate writer calc impress and preserve defaults`() {
        val writerMimes = DocumentFormat.supportedMimeTypesFor(OfficeModule.WRITER).toSet()
        val calcMimes = DocumentFormat.supportedMimeTypesFor(OfficeModule.CALC).toSet()
        val impressMimes = DocumentFormat.supportedMimeTypesFor(OfficeModule.IMPRESS).toSet()

        assertTrue(DocumentFormat.DOC.mimeType in writerMimes)
        assertTrue(DocumentFormat.DOCX.mimeType in writerMimes)
        assertTrue(DocumentFormat.RTF.mimeType in writerMimes)
        assertTrue(DocumentFormat.TXT.mimeType in writerMimes)
        assertFalse(DocumentFormat.XLSX.mimeType in writerMimes)
        assertFalse(DocumentFormat.PPTX.mimeType in writerMimes)
        assertFalse(DocumentFormat.PDF.mimeType in writerMimes)

        assertTrue(DocumentFormat.XLS.mimeType in calcMimes)
        assertTrue(DocumentFormat.XLSX.mimeType in calcMimes)
        assertTrue(DocumentFormat.XLSB.mimeType in calcMimes)
        assertTrue(DocumentFormat.CSV.mimeType in calcMimes)
        assertTrue(DocumentFormat.TSV.mimeType in calcMimes)
        assertFalse(DocumentFormat.DOCX.mimeType in calcMimes)
        assertFalse(DocumentFormat.PPTX.mimeType in calcMimes)
        assertFalse(DocumentFormat.PDF.mimeType in calcMimes)

        assertTrue(DocumentFormat.PPT.mimeType in impressMimes)
        assertTrue(DocumentFormat.PPTX.mimeType in impressMimes)
        assertTrue(DocumentFormat.PPSX.mimeType in impressMimes)
        assertFalse(DocumentFormat.DOCX.mimeType in impressMimes)
        assertFalse(DocumentFormat.XLSX.mimeType in impressMimes)
        assertFalse(DocumentFormat.PDF.mimeType in impressMimes)

        assertEquals(DocumentFormat.DOCX, DocumentFormat.defaultFormatFor(OfficeModule.WRITER, false))
        assertEquals(DocumentFormat.XLSX, DocumentFormat.defaultFormatFor(OfficeModule.CALC, false))
        assertEquals(DocumentFormat.PPTX, DocumentFormat.defaultFormatFor(OfficeModule.IMPRESS, false))

        assertFalse(DocumentFormat.DOC.supportsDirectWrite)
        assertFalse(DocumentFormat.XLS.supportsDirectWrite)
        assertFalse(DocumentFormat.PPT.supportsDirectWrite)
        assertFalse(DocumentFormat.XLSB.supportsDirectWrite)
        assertTrue(DocumentFormat.DOCX.supportsDirectWrite)
        assertTrue(DocumentFormat.RTF.supportsDirectWrite)
        assertTrue(DocumentFormat.XLSX.supportsDirectWrite)
        assertTrue(DocumentFormat.TSV.supportsDirectWrite)
        assertTrue(DocumentFormat.PPTX.supportsDirectWrite)
        assertTrue(DocumentFormat.PPSX.supportsDirectWrite)
    }

    @Test
    fun `writer reads and writes rtf html markdown xml and decodes cp1252 txt cleanly`() {
        val sampleDoc = WriterDocument(
            title = "Informe España",
            format = DocumentFormat.RTF,
            blocks = listOf(
                WriterBlock.Paragraph(text = "Título Español €", kind = ParagraphKind.HEADING_1),
                WriterBlock.Paragraph(text = "Texto normal con acento y ñ.", style = WriterTextStyle(bold = true)),
                WriterBlock.Table(rows = listOf(listOf("Concepto", "Total"), listOf("Café", "2,50 €")))
            )
        )

        // RTF round-trip + tabla + caracteres especiales
        val rtfBytes = ByteArrayOutputStream().also { RtfCodec.write(sampleDoc, it) }.toByteArray()
        val parsedRtf = WriterCodec.read(ByteArrayInputStream(rtfBytes), "Informe", DocumentFormat.RTF)
        val rtfText = parsedRtf.blocks.filterIsInstance<WriterBlock.Paragraph>().joinToString("\n") { it.text }
        assertTrue(rtfText.contains("Título Español €"))
        assertTrue(rtfText.contains("Texto normal con acento y ñ."))
        val rtfTable = parsedRtf.blocks.filterIsInstance<WriterBlock.Table>().firstOrNull()
        assertEquals("2,50 €", rtfTable?.rows?.getOrNull(1)?.getOrNull(1))

        // HTML round-trip
        val htmlBytes = ByteArrayOutputStream().also {
            WriterCodec.write(sampleDoc.copy(format = DocumentFormat.HTML), it)
        }.toByteArray()
        val parsedHtml = WriterCodec.read(ByteArrayInputStream(htmlBytes), "Web", DocumentFormat.HTML)
        assertTrue(parsedHtml.blocks.filterIsInstance<WriterBlock.Paragraph>().any { it.text.contains("Texto normal") })
        assertTrue(parsedHtml.blocks.filterIsInstance<WriterBlock.Table>().isNotEmpty())

        // Markdown round-trip
        val mdBytes = ByteArrayOutputStream().also {
            WriterCodec.write(sampleDoc.copy(format = DocumentFormat.MD), it)
        }.toByteArray()
        val parsedMd = WriterCodec.read(ByteArrayInputStream(mdBytes), "Nota", DocumentFormat.MD)
        assertTrue(parsedMd.blocks.filterIsInstance<WriterBlock.Paragraph>().any { it.kind == ParagraphKind.HEADING_1 })
        assertTrue(parsedMd.blocks.filterIsInstance<WriterBlock.Table>().isNotEmpty())

        // TXT en codificación Windows-1252 con eñes, tildes y símbolo €
        val cp1252Txt = "Resumen: 12,50 € en España".toByteArray(OfficeFormatSniffer.windows1252Charset)
        val readTxt = WriterCodec.read(ByteArrayInputStream(cp1252Txt), "Nota", DocumentFormat.TXT)
        assertEquals("Resumen: 12,50 € en España", (readTxt.blocks.first() as WriterBlock.Paragraph).text)

        // Word 2003 XML
        val wordXml = """<?xml version="1.0"?><w:wordDocument xmlns:w="http://schemas.microsoft.com/office/word/2003/wordml"><w:body><w:p><w:r><w:t>Párrafo WordML</w:t></w:r></w:p></w:body></w:wordDocument>"""
        val readXml = WriterCodec.read(ByteArrayInputStream(wordXml.toByteArray()), "DocXML", DocumentFormat.XML)
        assertTrue((readXml.blocks.first() as WriterBlock.Paragraph).text.contains("Párrafo WordML"))
    }

    @Test
    fun `calc reads and writes tsv spreadsheetml html tables xlsm and xlsb binary`() {
        // TSV round-trip
        val wb = CalcWorkbook(
            title = "Ventas",
            format = DocumentFormat.TSV,
            sheets = listOf(
                CalcSheet(
                    name = "Datos",
                    cells = mapOf(
                        CellCoord(0, 0) to CalcCell("Producto"),
                        CellCoord(0, 1) to CalcCell("Importe"),
                        CellCoord(1, 0) to CalcCell("Teclado"),
                        CellCoord(1, 1) to CalcCell("45,50")
                    )
                )
            )
        )
        val tsvBytes = ByteArrayOutputStream().also { CalcCodec.write(wb, it) }.toByteArray()
        assertTrue(String(tsvBytes, StandardCharsets.UTF_8).contains("Producto\tImporte"))
        val readTsv = CalcCodec.read(ByteArrayInputStream(tsvBytes), "Ventas", DocumentFormat.TSV)
        assertEquals("Teclado", readTsv.sheets[0].cells[CellCoord(1, 0)]?.rawInput)

        // HTML table exportado como .xls
        val htmlXls = "<html><body><table><tr><th>Mes</th><th>Ingresos</th></tr><tr><td>Enero</td><td>1200</td></tr></table></body></html>"
        val detectedHtmlXls = OfficeFormatSniffer.detectImportedFormat(
            htmlXls.toByteArray(), "export.xls", "application/vnd.ms-excel", OfficeModule.CALC
        )
        assertEquals(DocumentFormat.XLS, detectedHtmlXls)
        val parsedHtmlWb = LegacyExcelCodec.readLegacyXls(htmlXls.toByteArray(), "export", DocumentFormat.XLS)
        assertEquals("Enero", parsedHtmlWb.sheets[0].cells[CellCoord(1, 0)]?.rawInput)
        assertEquals("1200", parsedHtmlWb.sheets[0].cells[CellCoord(1, 1)]?.rawInput)

        // SpreadsheetML 2003 (.xml)
        val ssXml = """<?xml version="1.0"?><Workbook xmlns="urn:schemas-microsoft-com:office:spreadsheet"><Worksheet Name="Balance"><Table><Row><Cell><Data>Año</Data></Cell><Cell><Data>2026</Data></Cell></Row></Table></Worksheet></Workbook>"""
        val parsedXmlWb = HtmlMhtAndMarkdownCodec.readSpreadsheetMlXml(ssXml, "Balance", DocumentFormat.XLS)!!
        assertEquals("Balance", parsedXmlWb.sheets[0].name)
        assertEquals("2026", parsedXmlWb.sheets[0].cells[CellCoord(0, 1)]?.rawInput)

        // XLSM (OOXML macro-enabled) preserva lectura como XLSX
        val xlsxBytes = ByteArrayOutputStream().also {
            CalcCodec.write(wb.copy(format = DocumentFormat.XLSX), it)
        }.toByteArray()
        val readXlsm = CalcCodec.read(ByteArrayInputStream(xlsxBytes), "Macro", DocumentFormat.XLSM)
        assertEquals(DocumentFormat.XLSM, readXlsm.format)
        assertEquals("Teclado", readXlsm.sheets[0].cells[CellCoord(1, 0)]?.rawInput)

        // XLSB binario BIFF12 sintético
        val xlsbBytes = buildSyntheticXlsb()
        val detectedXlsb = OfficeFormatSniffer.detectImportedFormat(xlsbBytes, "sin_ext", "application/octet-stream")
        assertEquals(DocumentFormat.XLSB, detectedXlsb)
        val readXlsb = CalcCodec.read(ByteArrayInputStream(xlsbBytes), "Binario", DocumentFormat.XLSB)
        assertEquals("Hoja XLSB", readXlsb.sheets[0].name)
        assertEquals("Cliente", readXlsb.sheets[0].cells[CellCoord(0, 0)]?.rawInput)
        assertEquals("42", readXlsb.sheets[0].cells[CellCoord(0, 1)]?.rawInput)
    }

    @Test
    fun `ole2 parser decodes synthetic legacy doc xls and ppt binaries reliably`() {
        // 1. DOC clásico (FIB + PieceTable en 1Table)
        val docOle2 = buildSyntheticLegacyWordDoc("Hola mundo .DOC desde NexoDesk")
        assertEquals(DocumentFormat.DOC, OfficeFormatSniffer.detectImportedFormat(docOle2, "contrato.bin", "application/octet-stream"))
        val parsedDoc = LegacyWordDocCodec.read(docOle2, "Contrato", DocumentFormat.DOC)
        val docText = parsedDoc.blocks.filterIsInstance<WriterBlock.Paragraph>().joinToString(" ") { it.text }
        assertTrue("Expected text in .doc, got: $docText", docText.contains("Hola mundo .DOC desde NexoDesk"))

        // 2. XLS clásico BIFF8 (BOF + BOUNDSHEET + SST + LABELSST + RK + NUMBER)
        val xlsOle2 = buildSyntheticLegacyExcelXls()
        assertEquals(DocumentFormat.XLS, OfficeFormatSniffer.detectImportedFormat(xlsOle2, "datos.bin", "application/octet-stream"))
        val parsedXls = LegacyExcelCodec.readLegacyXls(xlsOle2, "Libro97", DocumentFormat.XLS)
        assertEquals("Resumen", parsedXls.sheets[0].name)
        assertEquals("Artículo", parsedXls.sheets[0].cells[CellCoord(0, 0)]?.rawInput)
        assertEquals("250", parsedXls.sheets[0].cells[CellCoord(0, 1)]?.rawInput)
        assertEquals(250.0, FormulaEngine.evaluateCell(parsedXls.sheets[0], CellCoord(0, 1)).numericValue!!, 1e-6)

        // 3. PPT clásico ("PowerPoint Document" con Document -> SlideListWithText -> SlidePersistAtom + TextBytesAtom)
        val pptOle2 = buildSyntheticLegacyPowerPointPpt("Portada PPT clásica", "Detalle de diapositiva")
        assertEquals(DocumentFormat.PPT, OfficeFormatSniffer.detectImportedFormat(pptOle2, "deck.bin", "application/octet-stream"))
        val parsedPpt = LegacyPowerPointCodec.read(pptOle2, "Charla", DocumentFormat.PPT)
        assertTrue(parsedPpt.slides.isNotEmpty())
        val allSlideText = parsedPpt.slides.flatMap { it.elements }.joinToString("\n") { it.text }
        assertTrue(allSlideText.contains("Portada PPT clásica"))
        assertTrue(allSlideText.contains("Detalle de diapositiva"))

        // 4. PPSX (PowerPoint Show OOXML) conserva su orden y lectura/escritura
        val ppsxBytes = ByteArrayOutputStream().also {
            ImpressCodec.write(
                ImpressPresentation(
                    title = "Show",
                    format = DocumentFormat.PPSX,
                    slides = listOf(
                        SlideItem(elements = listOf(SlideElement(kind = SlideElementKind.TITLE, text = "Diapositiva 1"))),
                        SlideItem(elements = listOf(SlideElement(kind = SlideElementKind.TITLE, text = "Diapositiva 2")))
                    )
                ),
                it
            )
        }.toByteArray()
        val parsedPpsx = ImpressCodec.read(ByteArrayInputStream(ppsxBytes), "Show", DocumentFormat.PPSX)
        assertEquals(DocumentFormat.PPSX, parsedPpsx.format)
        assertEquals(2, parsedPpsx.slides.size)
        assertEquals("Diapositiva 2", parsedPpsx.slides[1].elements.first().text)
    }

    // ==================== GENERADORES BINARIOS PARA PRUEBAS ====================

    private fun buildSyntheticOle2(streams: List<Pair<String, ByteArray>>): ByteArray {
        val sectorSize = 512
        val dataBlocks = mutableListOf<ByteArray>()
        val fatList = mutableListOf<Int>()

        fun appendStreamToFat(bytes: ByteArray): Int {
            if (bytes.isEmpty()) return -2
            val sectorCount = (bytes.size + sectorSize - 1) / sectorSize
            val firstSec = dataBlocks.size
            for (s in 0 until sectorCount) {
                val sec = ByteArray(sectorSize)
                val from = s * sectorSize
                val len = minOf(sectorSize, bytes.size - from)
                System.arraycopy(bytes, from, sec, 0, len)
                dataBlocks.add(sec)
                fatList.add(if (s == sectorCount - 1) -2 else firstSec + s + 1)
            }
            return firstSec
        }

        val dirEntries = mutableListOf<Triple<String, Int, Pair<Int, Int>>>() // name, type, (startSec, size)
        dirEntries.add(Triple("Root Entry", 5, -2 to 0))
        streams.forEach { (name, bytes) ->
            // Garantizar >= 4096 bytes para ir directamente en FAT regular y probar lectura estándar
            val start = appendStreamToFat(bytes)
            dirEntries.add(Triple(name, 2, start to bytes.size))
        }

        val dirSectorCount = (dirEntries.size * 128 + sectorSize - 1) / sectorSize
        val dirBytes = ByteArray(dirSectorCount * sectorSize)
        dirEntries.forEachIndexed { idx, (name, objType, loc) ->
            val base = idx * 128
            val utf16 = name.toByteArray(StandardCharsets.UTF_16LE)
            System.arraycopy(utf16, 0, dirBytes, base, minOf(utf16.size, 62))
            putU16(dirBytes, base + 64, minOf(utf16.size + 2, 64))
            dirBytes[base + 66] = objType.toByte()
            putI32(dirBytes, base + 68, -1)
            putI32(dirBytes, base + 72, -1)
            putI32(dirBytes, base + 76, -1)
            putI32(dirBytes, base + 116, loc.first)
            putI32(dirBytes, base + 120, loc.second)
        }
        val firstDirSector = appendStreamToFat(dirBytes)

        val fatSectorCount = ((fatList.size + 2 + 127) / 128).coerceAtLeast(1)
        val fatSectors = IntArray(fatSectorCount) { dataBlocks.size + it }
        fatSectors.forEach { _ ->
            dataBlocks.add(ByteArray(sectorSize))
            fatList.add(-3) // FATSECT
        }
        for (f in 0 until fatSectorCount) {
            val sec = dataBlocks[fatSectors[f]]
            for (i in 0 until 128) {
                val entryIdx = f * 128 + i
                val valToWrite = if (entryIdx < fatList.size) fatList[entryIdx] else -1
                putI32(sec, i * 4, valToWrite)
            }
        }

        val header = ByteArray(512)
        val sig = byteArrayOf(0xD0.toByte(), 0xCF.toByte(), 0x11, 0xE0.toByte(), 0xA1.toByte(), 0xB1.toByte(), 0x1A, 0xE1.toByte())
        System.arraycopy(sig, 0, header, 0, 8)
        putU16(header, 0x18, 0x003E)
        putU16(header, 0x1A, 0x0003)
        putU16(header, 0x1C, 0xFFFE)
        putU16(header, 0x1E, 9) // 512
        putU16(header, 0x20, 6) // 64
        putI32(header, 0x2C, fatSectorCount)
        putI32(header, 0x30, firstDirSector)
        putI32(header, 0x38, 4096)
        putI32(header, 0x3C, -2)
        putI32(header, 0x44, -2)
        for (i in 0 until 109) {
            putI32(header, 0x4C + i * 4, if (i < fatSectors.size) fatSectors[i] else -1)
        }

        val out = ByteArrayOutputStream()
        out.write(header)
        dataBlocks.forEach { out.write(it) }
        return out.toByteArray()
    }

    private fun buildSyntheticLegacyWordDoc(text: String): ByteArray {
        val textOffset = 0x0800
        val textBytes = text.toByteArray(OfficeFormatSniffer.windows1252Charset)
        val wordDoc = ByteArray(maxOf(4096, textOffset + textBytes.size))
        System.arraycopy(textBytes, 0, wordDoc, textOffset, textBytes.size)
        putU16(wordDoc, 0x00, 0xA5EC)
        putU16(wordDoc, 0x02, 0x00C1)
        putU16(wordDoc, 0x0A, 0x0200) // fWhichTblStm = 1Table
        putI32(wordDoc, 0x18, textOffset)
        putI32(wordDoc, 0x1C, textOffset + textBytes.size)
        putI32(wordDoc, 0x4C, text.length) // ccpText

        // Clx Pcdt con 1 pieza comprimida (bit 0x40000000 | (textOffset * 2))
        val clxSize = 1 + 4 + 8 + 8 // clxt(1) + lcb(4) + cp[2](8) + pcd[1](8)
        putI32(wordDoc, 0x01A2, 0)
        putI32(wordDoc, 0x01A6, clxSize)

        val table1 = ByteArray(4096)
        table1[0] = 0x02 // Pcdt
        putI32(table1, 1, 16) // lcbPcd
        putI32(table1, 5, 0) // cp[0]
        putI32(table1, 9, text.length) // cp[1]
        putI32(table1, 15, (textOffset * 2) or 0x40000000) // fc compressed

        return buildSyntheticOle2(listOf("WordDocument" to wordDoc, "1Table" to table1))
    }

    private fun buildSyntheticLegacyExcelXls(): ByteArray {
        val stream = ByteArrayOutputStream()
        fun writeRec(id: Int, payload: ByteArray) {
            stream.write(id and 0xFF)
            stream.write((id ushr 8) and 0xFF)
            stream.write(payload.size and 0xFF)
            stream.write((payload.size ushr 8) and 0xFF)
            stream.write(payload)
        }

        // Globals BOF (BIFF8)
        writeRec(0x0809, byteArrayOf(0x00, 0x06, 0x05, 0x00, 0, 0, 0, 0))
        val boundsheetPlaceholderPos = stream.size()
        val sheetName = "Resumen"
        val bsPayload = ByteArray(8 + sheetName.length)
        bsPayload[6] = sheetName.length.toByte()
        bsPayload[7] = 0
        System.arraycopy(sheetName.toByteArray(StandardCharsets.ISO_8859_1), 0, bsPayload, 8, sheetName.length)
        writeRec(0x0085, bsPayload)

        // SST con 1 string ("Artículo")
        val sstStr = "Artículo"
        val sstUtf16 = sstStr.toByteArray(StandardCharsets.UTF_16LE)
        val sstPayload = ByteArray(8 + 3 + sstUtf16.size)
        putI32(sstPayload, 0, 1)
        putI32(sstPayload, 4, 1)
        putU16(sstPayload, 8, sstStr.length)
        sstPayload[10] = 0x01 // highByte UTF-16LE
        System.arraycopy(sstUtf16, 0, sstPayload, 11, sstUtf16.size)
        writeRec(0x00FC, sstPayload)
        writeRec(0x000A, ByteArray(0)) // EOF globals

        val sheetStartOffset = stream.size()
        // Worksheet BOF
        writeRec(0x0809, byteArrayOf(0x00, 0x06, 0x10, 0x00, 0, 0, 0, 0))
        // LABELSST (0,0) -> sst[0]
        val lblSst = ByteArray(10)
        putU16(lblSst, 0, 0)
        putU16(lblSst, 2, 0)
        putU16(lblSst, 4, 0)
        putI32(lblSst, 6, 0)
        writeRec(0x00FD, lblSst)
        // RK (0,1) -> integer 250 ((250 shl 2) or 2)
        val rkRec = ByteArray(10)
        putU16(rkRec, 0, 0)
        putU16(rkRec, 2, 1)
        putU16(rkRec, 4, 0)
        putI32(rkRec, 6, (250 shl 2) or 2)
        writeRec(0x027E, rkRec)
        writeRec(0x000A, ByteArray(0)) // EOF sheet

        // Pad to >= 4096 para FAT normal y parchear offset de BOUNDSHEET
        while (stream.size() < 4096) stream.write(0)
        val raw = stream.toByteArray()
        putI32(raw, boundsheetPlaceholderPos + 4, sheetStartOffset)
        return buildSyntheticOle2(listOf("Workbook" to raw))
    }

    private fun buildSyntheticLegacyPowerPointPpt(slideTitle: String, slideBody: String): ByteArray {
        fun record(ver: Int, inst: Int, type: Int, payload: ByteArray): ByteArray {
            val out = ByteArray(8 + payload.size)
            val verInst = (ver and 0xF) or ((inst and 0xFFF) shl 4)
            putU16(out, 0, verInst)
            putU16(out, 2, type)
            putI32(out, 4, payload.size)
            System.arraycopy(payload, 0, out, 8, payload.size)
            return out
        }

        val persist = record(0, 0, 1011, ByteArray(20))
        val hdrTitle = ByteArray(4).also { putI32(it, 0, 0) }
        val hdrRec1 = record(0, 0, 3999, hdrTitle)
        val txt1 = record(0, 0, 4008, slideTitle.toByteArray(OfficeFormatSniffer.windows1252Charset))
        val hdrBody = ByteArray(4).also { putI32(it, 0, 1) }
        val hdrRec2 = record(0, 0, 3999, hdrBody)
        val txt2 = record(0, 0, 4000, slideBody.toByteArray(StandardCharsets.UTF_16LE))

        val listInner = ByteArrayOutputStream().apply {
            write(persist)
            write(hdrRec1)
            write(txt1)
            write(hdrRec2)
            write(txt2)
        }.toByteArray()
        val slideListWithText = record(0xF, 0, 4080, listInner)
        val document = record(0xF, 0, 1000, slideListWithText)
        val padded = ByteArray(maxOf(4096, document.size))
        System.arraycopy(document, 0, padded, 0, document.size)
        return buildSyntheticOle2(listOf("PowerPoint Document" to padded))
    }

    private fun buildSyntheticXlsb(): ByteArray {
        fun biff12Rec(id: Int, payload: ByteArray): ByteArray {
            val out = ByteArrayOutputStream()
            fun writeVar(v: Int) {
                var n = v
                do {
                    var b = n and 0x7F
                    n = n ushr 7
                    if (n != 0) b = b or 0x80
                    out.write(b)
                } while (n != 0)
            }
            writeVar(id)
            writeVar(payload.size)
            out.write(payload)
            return out.toByteArray()
        }

        fun xlWideString(s: String): ByteArray {
            val utf16 = s.toByteArray(StandardCharsets.UTF_16LE)
            val b = ByteArray(4 + utf16.size)
            putI32(b, 0, s.length)
            System.arraycopy(utf16, 0, b, 4, utf16.size)
            return b
        }

        // workbook.bin -> BrtBundleSh(0x009C)
        val rel = xlWideString("rId1")
        val shName = xlWideString("Hoja XLSB")
        val wbPayload = ByteArray(8 + rel.size + shName.size)
        System.arraycopy(rel, 0, wbPayload, 8, rel.size)
        System.arraycopy(shName, 0, wbPayload, 8 + rel.size, shName.size)
        val wbBin = biff12Rec(0x009C, wbPayload)

        // sharedStrings.bin -> BrtSSTItem(0x0013)
        val strBytes = xlWideString("Cliente")
        val sstPayload = ByteArray(1 + strBytes.size)
        System.arraycopy(strBytes, 0, sstPayload, 1, strBytes.size)
        val sstBin = biff12Rec(0x0013, sstPayload)

        // sheet1.bin -> BrtRowHdr(0) + BrtCellIsst(row 0, col 0 -> 0) + BrtCellReal(row 0, col 1 -> 42.0)
        val rowHdr = ByteArray(4)
        val cellIsst = ByteArray(12)
        putI32(cellIsst, 0, 0)
        putI32(cellIsst, 8, 0)
        val cellReal = ByteArray(16)
        putI32(cellReal, 0, 1)
        ByteBuffer.wrap(cellReal, 8, 8).order(ByteOrder.LITTLE_ENDIAN).putDouble(42.0)

        val sheetBin = ByteArrayOutputStream().apply {
            write(biff12Rec(0x0000, rowHdr))
            write(biff12Rec(0x0007, cellIsst))
            write(biff12Rec(0x0005, cellReal))
        }.toByteArray()

        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            listOf(
                "xl/workbook.bin" to wbBin,
                "xl/sharedStrings.bin" to sstBin,
                "xl/worksheets/sheet1.bin" to sheetBin
            ).forEach { (name, bytes) ->
                zos.putNextEntry(ZipEntry(name))
                zos.write(bytes)
                zos.closeEntry()
            }
        }
        return baos.toByteArray()
    }

    private fun putU16(b: ByteArray, off: Int, v: Int) {
        b[off] = (v and 0xFF).toByte()
        b[off + 1] = ((v ushr 8) and 0xFF).toByte()
    }

    private fun putI32(b: ByteArray, off: Int, v: Int) {
        b[off] = (v and 0xFF).toByte()
        b[off + 1] = ((v ushr 8) and 0xFF).toByte()
        b[off + 2] = ((v ushr 16) and 0xFF).toByte()
        b[off + 3] = ((v ushr 24) and 0xFF).toByte()
    }
}
