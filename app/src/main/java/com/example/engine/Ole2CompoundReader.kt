package com.example.engine

import com.example.model.DocumentFormat
import com.example.model.OfficeModule
import java.io.ByteArrayInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets
import java.util.zip.ZipInputStream

/**
 * Lector nativo ligero para contenedores binarios OLE2 (Compound File Binary Format)
 * usados por Microsoft Office 97-2003 (.doc, .dot, .xls, .xlt, .ppt, .pot, .pps).
 */
class Ole2CompoundReader private constructor(
    private val data: ByteArray,
    private val sectorSize: Int,
    private val miniSectorSize: Int,
    private val miniStreamCutoff: Int,
    private val fat: IntArray,
    private val miniFat: IntArray,
    private val miniStream: ByteArray,
    private val entries: List<DirectoryEntry>
) {
    data class DirectoryEntry(
        val name: String,
        val objectType: Int,
        val startSector: Int,
        val streamSize: Long
    )

    fun listStreamNames(): List<String> = entries.filter { it.objectType == TYPE_STREAM }.map { it.name }

    fun hasStream(name: String): Boolean = findStream(name) != null

    fun readStream(name: String): ByteArray? {
        val entry = findStream(name) ?: return null
        if (entry.streamSize <= 0L) return ByteArray(0)
        val clampedSize = entry.streamSize.coerceAtMost(MAX_STREAM_BYTES).toInt()
        if (entry.startSector < 0) return null

        return if (clampedSize < miniStreamCutoff && miniStream.isNotEmpty() && entry.objectType != TYPE_ROOT) {
            readChainFromBuffer(
                source = miniStream,
                startSector = entry.startSector,
                blockSize = miniSectorSize,
                allocTable = miniFat,
                targetSize = clampedSize,
                sectorOffsetBase = 0
            )
        } else {
            readChainFromBuffer(
                source = data,
                startSector = entry.startSector,
                blockSize = sectorSize,
                allocTable = fat,
                targetSize = clampedSize,
                sectorOffsetBase = sectorSize
            )
        }
    }

    private fun findStream(name: String): DirectoryEntry? =
        entries.firstOrNull { it.objectType == TYPE_STREAM && it.name.equals(name, ignoreCase = true) }

    companion object {
        private val MAGIC = byteArrayOf(
            0xD0.toByte(), 0xCF.toByte(), 0x11, 0xE0.toByte(),
            0xA1.toByte(), 0xB1.toByte(), 0x1A, 0xE1.toByte()
        )
        private const val TYPE_STORAGE = 1
        private const val TYPE_STREAM = 2
        private const val TYPE_ROOT = 5
        private const val ENDOFCHAIN = -2
        private const val MAX_STREAM_BYTES = 48L * 1024L * 1024L

        fun isOle2(bytes: ByteArray): Boolean {
            if (bytes.size < 512) return false
            for (i in MAGIC.indices) {
                if (bytes[i] != MAGIC[i]) return false
            }
            return true
        }

        fun parse(bytes: ByteArray): Ole2CompoundReader? {
            if (!isOle2(bytes)) return null
            val sectorShift = u16(bytes, 0x1E).coerceIn(9, 12)
            val miniSectorShift = u16(bytes, 0x20).coerceIn(5, sectorShift)
            val sectorSize = 1 shl sectorShift
            val miniSectorSize = 1 shl miniSectorShift
            val firstDirSector = i32(bytes, 0x30)
            val miniStreamCutoff = i32(bytes, 0x38).coerceIn(512, 8192)
            val firstMiniFatSector = i32(bytes, 0x3C)
            val numMiniFatSectors = i32(bytes, 0x40).coerceIn(0, 65536)
            val firstDifatSector = i32(bytes, 0x44)
            val numDifatSectors = i32(bytes, 0x48).coerceIn(0, 4096)

            val fatSectors = mutableListOf<Int>()
            for (i in 0 until 109) {
                val sec = i32(bytes, 0x4C + i * 4)
                if (sec >= 0) fatSectors.add(sec)
            }

            var difatSec = firstDifatSector
            var difatGuard = 0
            val maxSectorIndex = ((bytes.size - sectorSize) / sectorSize).coerceAtLeast(1)
            while (difatSec >= 0 && difatSec <= maxSectorIndex && difatGuard < numDifatSectors + 4) {
                val offset = sectorFileOffset(difatSec, sectorSize)
                if (offset + sectorSize > bytes.size) break
                val entriesInSector = (sectorSize / 4) - 1
                for (i in 0 until entriesInSector) {
                    val s = i32(bytes, offset + i * 4)
                    if (s >= 0) fatSectors.add(s)
                }
                difatSec = i32(bytes, offset + entriesInSector * 4)
                difatGuard++
            }

            val intsPerSector = sectorSize / 4
            val fat = IntArray(fatSectors.size * intsPerSector) { ENDOFCHAIN }
            fatSectors.forEachIndexed { fIdx, secId ->
                val offset = sectorFileOffset(secId, sectorSize)
                if (offset >= 0 && offset + sectorSize <= bytes.size) {
                    for (j in 0 until intsPerSector) {
                        fat[fIdx * intsPerSector + j] = i32(bytes, offset + j * 4)
                    }
                }
            }

            val dirBytes = readChainFromBuffer(
                source = bytes,
                startSector = firstDirSector,
                blockSize = sectorSize,
                allocTable = fat,
                targetSize = Int.MAX_VALUE,
                sectorOffsetBase = sectorSize
            )

            val entries = mutableListOf<DirectoryEntry>()
            val entryCount = dirBytes.size / 128
            for (idx in 0 until entryCount) {
                val base = idx * 128
                val objType = u8(dirBytes, base + 66)
                if (objType == TYPE_ROOT || objType == TYPE_STREAM || objType == TYPE_STORAGE) {
                    val nameByteLen = u16(dirBytes, base + 64).coerceIn(0, 64)
                    val cleanLen = (nameByteLen - 2).coerceAtLeast(0)
                    val name = if (cleanLen > 0) {
                        String(dirBytes, base, cleanLen, StandardCharsets.UTF_16LE).trimEnd('\u0000')
                    } else ""
                    val startSec = i32(dirBytes, base + 116)
                    val streamSize = u32(dirBytes, base + 120)
                    entries.add(DirectoryEntry(name, objType, startSec, streamSize))
                }
            }

            val rootEntry = entries.firstOrNull { it.objectType == TYPE_ROOT }
            val miniFatBytes = if (firstMiniFatSector >= 0 && numMiniFatSectors > 0) {
                readChainFromBuffer(
                    source = bytes,
                    startSector = firstMiniFatSector,
                    blockSize = sectorSize,
                    allocTable = fat,
                    targetSize = numMiniFatSectors * sectorSize,
                    sectorOffsetBase = sectorSize
                )
            } else ByteArray(0)

            val miniFat = IntArray(miniFatBytes.size / 4) { idx -> i32(miniFatBytes, idx * 4) }

            val miniStream = if (rootEntry != null && rootEntry.startSector >= 0 && rootEntry.streamSize > 0L) {
                readChainFromBuffer(
                    source = bytes,
                    startSector = rootEntry.startSector,
                    blockSize = sectorSize,
                    allocTable = fat,
                    targetSize = rootEntry.streamSize.coerceAtMost(MAX_STREAM_BYTES).toInt(),
                    sectorOffsetBase = sectorSize
                )
            } else ByteArray(0)

            return Ole2CompoundReader(
                data = bytes,
                sectorSize = sectorSize,
                miniSectorSize = miniSectorSize,
                miniStreamCutoff = miniStreamCutoff,
                fat = fat,
                miniFat = miniFat,
                miniStream = miniStream,
                entries = entries
            )
        }

        private fun sectorFileOffset(sector: Int, sectorSize: Int): Int = (sector + 1) * sectorSize

        private fun readChainFromBuffer(
            source: ByteArray,
            startSector: Int,
            blockSize: Int,
            allocTable: IntArray,
            targetSize: Int,
            sectorOffsetBase: Int
        ): ByteArray {
            if (startSector < 0 || blockSize <= 0) return ByteArray(0)
            val collected = mutableListOf<ByteArray>()
            var totalBytes = 0
            var current = startSector
            val maxBlocks = (allocTable.size.coerceAtLeast(1) + 8).coerceAtMost(200_000)
            val visited = HashSet<Int>()
            var steps = 0

            while (current >= 0 && steps < maxBlocks && totalBytes < targetSize) {
                if (!visited.add(current)) break
                val offset = sectorOffsetBase + current * blockSize
                if (offset < 0 || offset >= source.size) break
                val avail = minOf(blockSize, source.size - offset, targetSize - totalBytes)
                if (avail <= 0) break
                collected.add(source.copyOfRange(offset, offset + avail))
                totalBytes += avail
                current = if (current < allocTable.size) allocTable[current] else ENDOFCHAIN
                steps++
            }

            val out = ByteArray(totalBytes)
            var cursor = 0
            for (chunk in collected) {
                System.arraycopy(chunk, 0, out, cursor, chunk.size)
                cursor += chunk.size
            }
            return out
        }

        internal fun u8(b: ByteArray, off: Int): Int =
            if (off in b.indices) (b[off].toInt() and 0xFF) else 0

        internal fun u16(b: ByteArray, off: Int): Int =
            if (off >= 0 && off + 1 < b.size) (u8(b, off) or (u8(b, off + 1) shl 8)) else 0

        internal fun i16(b: ByteArray, off: Int): Int = u16(b, off).toShort().toInt()

        internal fun i32(b: ByteArray, off: Int): Int =
            if (off >= 0 && off + 3 < b.size) {
                u8(b, off) or (u8(b, off + 1) shl 8) or (u8(b, off + 2) shl 16) or (u8(b, off + 3) shl 24)
            } else -1

        internal fun u32(b: ByteArray, off: Int): Long = i32(b, off).toLong() and 0xFFFFFFFFL

        internal fun f64(b: ByteArray, off: Int): Double =
            if (off >= 0 && off + 7 < b.size) {
                ByteBuffer.wrap(b, off, 8).order(ByteOrder.LITTLE_ENDIAN).double
            } else 0.0
    }
}

/**
 * Inspector de cabecera y contenido real para identificar el formato exacto aunque la extensión
 * del archivo esté ausente o el proveedor Android devuelva `application/octet-stream`.
 */
object OfficeFormatSniffer {

    val windows1252Charset: Charset by lazy {
        runCatching { Charset.forName("windows-1252") }.getOrElse { StandardCharsets.ISO_8859_1 }
    }

    fun decodeTextSmart(bytes: ByteArray): String {
        if (bytes.isEmpty()) return ""
        // UTF-8 BOM
        if (bytes.size >= 3 && bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte()) {
            return String(bytes, 3, bytes.size - 3, StandardCharsets.UTF_8)
        }
        // UTF-16LE BOM
        if (bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte()) {
            return String(bytes, 2, bytes.size - 2, StandardCharsets.UTF_16LE)
        }
        // UTF-16BE BOM
        if (bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte()) {
            return String(bytes, 2, bytes.size - 2, StandardCharsets.UTF_16BE)
        }
        // Strict UTF-8 check, else Windows-1252 (Spanish accents/€ support)
        return try {
            val decoder = StandardCharsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
            decoder.decode(ByteBuffer.wrap(bytes)).toString()
        } catch (_: Throwable) {
            String(bytes, windows1252Charset)
        }
    }

    fun isZipSignature(bytes: ByteArray): Boolean =
        bytes.size >= 4 &&
            bytes[0] == 0x50.toByte() && bytes[1] == 0x4B.toByte() &&
            (bytes[2] == 0x03.toByte() || bytes[2] == 0x05.toByte() || bytes[2] == 0x07.toByte()) &&
            (bytes[3] == 0x04.toByte() || bytes[3] == 0x06.toByte() || bytes[3] == 0x08.toByte())

    fun sniffZipFormat(bytes: ByteArray, fileNameFormat: DocumentFormat?): DocumentFormat? {
        if (!isZipSignature(bytes)) return null
        val names = mutableSetOf<String>()
        var odfMime: String? = null
        runCatching {
            ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    val lower = entry.name.lowercase()
                    names.add(lower)
                    if (lower == "mimetype") {
                        val buf = ByteArray(256)
                        val read = zis.read(buf)
                        if (read > 0) odfMime = String(buf, 0, read, StandardCharsets.UTF_8).trim().lowercase()
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
        }

        val mimeVal = odfMime
        if (mimeVal != null) {
            when {
                mimeVal.contains("opendocument.text-template") -> return DocumentFormat.OTT
                mimeVal.contains("opendocument.text") -> return DocumentFormat.ODT
                mimeVal.contains("opendocument.spreadsheet-template") -> return DocumentFormat.OTS
                mimeVal.contains("opendocument.spreadsheet") -> return DocumentFormat.ODS
                mimeVal.contains("opendocument.presentation-template") -> return DocumentFormat.OTP
                mimeVal.contains("opendocument.presentation") -> return DocumentFormat.ODP
            }
        }

        return when {
            names.any { it == "word/document.xml" || it.startsWith("word/") } ->
                if (fileNameFormat?.module == OfficeModule.WRITER && fileNameFormat.extension in setOf("docx", "docm", "dotx", "dotm")) {
                    fileNameFormat
                } else {
                    DocumentFormat.DOCX
                }
            names.any { it == "xl/workbook.bin" || it.startsWith("xl/worksheets/sheet") && it.endsWith(".bin") } ->
                DocumentFormat.XLSB
            names.any { it == "xl/workbook.xml" || it.startsWith("xl/") } ->
                if (fileNameFormat?.module == OfficeModule.CALC && fileNameFormat.extension in setOf("xlsx", "xlsm", "xltx", "xltm")) {
                    fileNameFormat
                } else {
                    DocumentFormat.XLSX
                }
            names.any { it == "ppt/presentation.xml" || it.startsWith("ppt/slides/") } ->
                if (fileNameFormat?.module == OfficeModule.IMPRESS && fileNameFormat.extension in setOf("pptx", "pptm", "potx", "potm", "ppsx", "ppsm")) {
                    fileNameFormat
                } else {
                    DocumentFormat.PPTX
                }
            else -> null
        }
    }

    fun detectImportedFormat(
        bytes: ByteArray,
        fileName: String,
        mimeType: String,
        expectedModule: OfficeModule? = null
    ): DocumentFormat {
        // 1. Firma PDF
        if (bytes.size >= 4 && bytes[0] == '%'.code.toByte() && bytes[1] == 'P'.code.toByte() &&
            bytes[2] == 'D'.code.toByte() && bytes[3] == 'F'.code.toByte()
        ) {
            return DocumentFormat.PDF
        }

        val byExt = DocumentFormat.fromFileNameOrNull(fileName)
        val byMime = DocumentFormat.fromMimeTypeOrNull(mimeType, expectedModule)

        // 2. Contenedor ZIP (OOXML / ODF): distingue .docx/.xlsm/.xlsb/.pptx/.ppsx/.odt/.ods/.odp incluso si la extensión falta o está equivocada
        if (isZipSignature(bytes)) {
            val byZip = sniffZipFormat(bytes, byExt ?: byMime)
            if (byZip != null) {
                return if (byExt != null && byExt.module == byZip.module) byExt else byZip
            }
        }

        // 3. Contenedor OLE2 (.doc/.dot/.xls/.xlt/.ppt/.pot/.pps)
        if (Ole2CompoundReader.isOle2(bytes)) {
            val ole = Ole2CompoundReader.parse(bytes)
            if (ole != null) {
                return when {
                    ole.hasStream("Workbook") || ole.hasStream("Book") ->
                        if (byExt == DocumentFormat.XLT) DocumentFormat.XLT else DocumentFormat.XLS
                    ole.hasStream("PowerPoint Document") -> when (byExt) {
                        DocumentFormat.POT -> DocumentFormat.POT
                        DocumentFormat.PPS -> DocumentFormat.PPS
                        else -> DocumentFormat.PPT
                    }
                    ole.hasStream("WordDocument") ->
                        if (byExt == DocumentFormat.DOT) DocumentFormat.DOT else DocumentFormat.DOC
                    else -> byExt ?: byMime ?: when (expectedModule) {
                        OfficeModule.CALC -> DocumentFormat.XLS
                        OfficeModule.IMPRESS -> DocumentFormat.PPT
                        else -> DocumentFormat.DOC
                    }
                }
            }
        }

        // 4. Cabeceras textuales (RTF, HTML, MHT, XML SpreadsheetML/WordML)
        val headText = decodeTextSmart(bytes.copyOfRange(0, minOf(bytes.size, 4096))).trimStart()
        val headLower = headText.lowercase()
        when {
            headLower.startsWith("{\\rtf") ->
                return if (byExt == DocumentFormat.DOC || byExt == DocumentFormat.DOT) byExt else DocumentFormat.RTF
            headLower.startsWith("mime-version:") && (headLower.contains("multipart/related") || headLower.contains("text/html")) ->
                return DocumentFormat.MHT
            headLower.startsWith("<!doctype html") || headLower.startsWith("<html") -> {
                if (expectedModule == OfficeModule.CALC || byExt == DocumentFormat.XLS || byExt == DocumentFormat.XLT) {
                    return if (byExt == DocumentFormat.XLT) DocumentFormat.XLT else DocumentFormat.XLS
                }
                return if (byExt == DocumentFormat.HTM) DocumentFormat.HTM else DocumentFormat.HTML
            }
            headLower.startsWith("<?xml") || headLower.startsWith("<workbook") || headLower.startsWith("<w:worddocument") || headLower.startsWith("<worddocument") -> {
                val isSpreadsheetMl = headLower.contains("schemas-microsoft-com:office:spreadsheet") ||
                    (headLower.contains("<workbook") && headLower.contains("<worksheet"))
                if (isSpreadsheetMl) {
                    return if (byExt == DocumentFormat.XLS) DocumentFormat.XLS else DocumentFormat.XLS
                }
                if (byExt == DocumentFormat.DOC) return DocumentFormat.DOC
                return DocumentFormat.XML
            }
        }

        if (byExt != null) return byExt
        if (byMime != null) return byMime

        return when (expectedModule) {
            OfficeModule.CALC -> if (headText.contains('\t') && !headText.contains(';')) DocumentFormat.TSV else DocumentFormat.CSV
            OfficeModule.IMPRESS -> DocumentFormat.PPTX
            else -> DocumentFormat.TXT
        }
    }
}
