package com.example.data

import android.content.ContentValues
import android.content.Context
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import android.provider.OpenableColumns
import com.example.engine.CalcCodec
import com.example.engine.ImpressCodec
import com.example.engine.OfficeFormatSniffer
import com.example.engine.PdfAddedImageItem
import com.example.engine.PdfAddedTextItem
import com.example.engine.PdfComparisonReport
import com.example.engine.PdfCompressionLevel
import com.example.engine.PdfCompressionStats
import com.example.engine.PdfDocumentMetadata
import com.example.engine.PdfEditEngine
import com.example.engine.PdfExporter
import com.example.engine.PdfImageExportFormat
import com.example.engine.PdfInkAnnotation
import com.example.engine.PdfPageSpec
import com.example.engine.PdfSignaturePlacement
import com.example.engine.PdfSplitMode
import com.example.engine.PdfTextModification
import com.example.engine.PdfTextStampAnnotation
import com.example.engine.PdfToolboxEngine
import com.example.engine.PdfWatermarkOptions
import com.example.engine.ScannedPage
import com.example.engine.ScannerEngine
import com.example.engine.WriterCodec
import com.example.model.CalcWorkbook
import com.example.model.DocumentFormat
import com.example.model.ImpressPresentation
import com.example.model.OfficeModule
import com.example.model.WriterDocument
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.UUID

class DocumentRepository(
    private val context: Context,
    private val dao: DocumentDao
) {
    private val docsDir: File
        get() = File(context.filesDir, "NexoDeskDocuments").apply { mkdirs() }

    private val exportsDir: File
        get() = File(context.cacheDir, "exports").apply { mkdirs() }

    val mediaDir: File
        get() = File(context.filesDir, "NexoDeskMedia").apply { mkdirs() }

    val documentsFlow: Flow<List<DocumentEntity>> = dao.observeAll()

    suspend fun ensureStarterDocuments(author: String) = withContext(Dispatchers.IO) {
        if (dao.count() > 0) return@withContext

        createFromTemplate(
            templateId = "writer_minutes",
            title = "Bienvenida y Acta NexoDesk",
            format = DocumentFormat.DOCX,
            author = author
        )
        createFromTemplate(
            templateId = "calc_budget",
            title = "Presupuesto Trimestral",
            format = DocumentFormat.XLSX,
            author = author
        )
        createFromTemplate(
            templateId = "impress_corp",
            title = "Presentación Corporativa",
            format = DocumentFormat.PPTX,
            author = author
        )
        createStarterPdfDocument(author)
    }

    private suspend fun createStarterPdfDocument(author: String) {
        runCatching {
            val id = UUID.randomUUID().toString()
            val title = "Guía Rápida NexoDesk"
            val fileName = "${sanitizeFileName(title)}_${id.take(6)}.pdf"
            val pdfFile = File(docsDir, fileName)
            val sourceDoc = TemplateCatalog.createWriterFromTemplate(
                templateId = "writer_minutes",
                title = title,
                format = DocumentFormat.DOCX,
                author = author
            )
            PdfExporter.exportWriterToPdf(sourceDoc, pdfFile)
            val entity = DocumentEntity(
                id = id,
                title = title,
                fileName = fileName,
                filePath = pdfFile.absolutePath,
                formatExtension = DocumentFormat.PDF.extension,
                moduleName = OfficeModule.WRITER.name,
                sizeBytes = pdfFile.length(),
                lastModified = System.currentTimeMillis(),
                isFavorite = false,
                previewSnippet = "Documento PDF • Abre, busca texto o expórtalo a DOCX editable"
            )
            dao.upsert(entity)
        }
    }

    suspend fun getDocumentById(id: String): DocumentEntity? = withContext(Dispatchers.IO) {
        dao.getById(id)
    }

    suspend fun createFromTemplate(
        templateId: String,
        title: String,
        format: DocumentFormat,
        author: String
    ): DocumentEntity = withContext(Dispatchers.IO) {
        val id = UUID.randomUUID().toString()
        val safeTitle = title.trim().ifEmpty { "Sin título" }
        val fileName = "${sanitizeFileName(safeTitle)}_${id.take(6)}.${format.extension}"
        val file = File(docsDir, fileName)

        val snippet: String = when (format.module) {
            OfficeModule.WRITER -> {
                val doc = TemplateCatalog.createWriterFromTemplate(templateId, safeTitle, format, author)
                WriterCodec.write(doc, file)
                doc.previewSnippet()
            }
            OfficeModule.CALC -> {
                val wb = TemplateCatalog.createCalcFromTemplate(templateId, safeTitle, format, author)
                CalcCodec.write(wb, file)
                wb.previewSnippet()
            }
            OfficeModule.IMPRESS -> {
                val pres = TemplateCatalog.createImpressFromTemplate(templateId, safeTitle, format, author)
                ImpressCodec.write(pres, file)
                pres.previewSnippet()
            }
        }

        val entity = DocumentEntity(
            id = id,
            title = safeTitle,
            fileName = fileName,
            filePath = file.absolutePath,
            formatExtension = format.extension,
            moduleName = format.module.name,
            sizeBytes = file.length(),
            lastModified = System.currentTimeMillis(),
            isFavorite = false,
            previewSnippet = snippet
        )
        dao.upsert(entity)
        entity
    }

    suspend fun importFromUri(uri: Uri, expectedModule: OfficeModule? = null): DocumentEntity =
        withContext(Dispatchers.IO) {
            val originalName = resolveDisplayName(uri) ?: "Documento_importado"
            val mime = context.contentResolver.getType(uri).orEmpty().lowercase()
            val ext = originalName.substringAfterLast('.', "").lowercase()
            val isImage = mime.startsWith("image/") ||
                ext in setOf("jpg", "jpeg", "png", "webp", "bmp", "gif", "heic", "heif")
            if (isImage) {
                val imgTitle = originalName.substringBeforeLast('.').ifBlank { "Imagen escaneada" }
                return@withContext createPdfFromImages(
                    uris = listOf(uri),
                    title = imgTitle,
                    makeSearchableWithOcr = true
                )
            }

            val id = UUID.randomUUID().toString()
            val tempFile = File(docsDir, "import_tmp_$id")
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(tempFile).use { output ->
                    input.copyTo(output)
                }
            } ?: throw IllegalStateException("No se pudo leer el archivo seleccionado.")

            val format = try {
                val headBytes = ByteArray(16)
                val headLen = tempFile.inputStream().use { it.read(headBytes) }.coerceAtLeast(0)
                val isPdfMagic = headLen >= 4 &&
                    headBytes[0] == '%'.code.toByte() &&
                    headBytes[1] == 'P'.code.toByte() &&
                    headBytes[2] == 'D'.code.toByte() &&
                    headBytes[3] == 'F'.code.toByte()
                if (isPdfMagic || (ext == "pdf" && mime == "application/pdf")) {
                    DocumentFormat.PDF
                } else {
                    val fileBytes = tempFile.readBytes()
                    OfficeFormatSniffer.detectImportedFormat(
                        bytes = fileBytes,
                        fileName = originalName,
                        mimeType = mime,
                        expectedModule = expectedModule
                    )
                }
            } catch (err: Throwable) {
                runCatching { tempFile.delete() }
                throw err
            }

            val title = originalName.substringBeforeLast('.').ifBlank { "Documento importado" }
            val tempSize = tempFile.length()
            val tempHash = computeFileSha256(tempFile)
            val existingDuplicate = dao.getNonTrashed()
                .filter {
                    it.formatExtension.equals(format.extension, ignoreCase = true) &&
                        it.sizeBytes == tempSize &&
                        File(it.filePath).exists()
                }
                .maxByOrNull { maxOf(it.lastModified, it.lastOpenedAt) }
                ?.takeIf { candidate -> computeFileSha256(File(candidate.filePath)) == tempHash }

            if (existingDuplicate != null) {
                runCatching { tempFile.delete() }
                val now = System.currentTimeMillis()
                dao.setLastOpenedAt(existingDuplicate.id, now)
                return@withContext existingDuplicate.copy(lastOpenedAt = now, hiddenFromPreview = false)
            }

            val fileName = "${sanitizeFileName(title)}_${id.take(6)}.${format.extension}"
            val destFile = File(docsDir, fileName)
            if (destFile.exists()) destFile.delete()
            if (!tempFile.renameTo(destFile)) {
                tempFile.copyTo(destFile, overwrite = true)
                tempFile.delete()
            }

            val snippet = if (format == DocumentFormat.PDF) {
                probePdfSnippet(destFile)
            } else {
                runCatching {
                    when (format.module) {
                        OfficeModule.WRITER -> WriterCodec.read(destFile, format, mediaDir).previewSnippet()
                        OfficeModule.CALC -> CalcCodec.read(destFile, format).previewSnippet()
                        OfficeModule.IMPRESS -> ImpressCodec.read(destFile, format).previewSnippet()
                    }
                }.getOrDefault("")
            }

            val now = System.currentTimeMillis()
            val entity = DocumentEntity(
                id = id,
                title = title,
                fileName = fileName,
                filePath = destFile.absolutePath,
                formatExtension = format.extension,
                moduleName = format.module.name,
                sizeBytes = destFile.length(),
                lastModified = now,
                lastOpenedAt = now,
                isFavorite = false,
                previewSnippet = snippet
            )
            dao.upsert(entity)
            entity
        }

    suspend fun markDocumentOpened(id: String) = withContext(Dispatchers.IO) {
        dao.setLastOpenedAt(id, System.currentTimeMillis())
    }

    private fun computeFileSha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buf = ByteArray(8192)
        file.inputStream().use { input ->
            var read = input.read(buf)
            while (read > 0) {
                digest.update(buf, 0, read)
                read = input.read(buf)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun probePdfSnippet(pdfFile: File): String {
        return try {
            ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    val pages = renderer.pageCount
                    if (pages == 1) "Documento PDF • 1 página" else "Documento PDF • $pages páginas"
                }
            }
        } catch (_: SecurityException) {
            "Documento PDF protegido con contraseña"
        } catch (_: Throwable) {
            "Documento PDF"
        }
    }

    suspend fun loadWriterDocument(entity: DocumentEntity): WriterDocument = withContext(Dispatchers.IO) {
        val file = File(entity.filePath)
        if (!file.exists()) {
            WriterDocument(entity.title, entity.format, emptyList())
        } else {
            WriterCodec.read(file, entity.format, mediaDir).copy(title = entity.title, format = entity.format)
        }
    }

    suspend fun saveConvertedDocxDocument(
        sourcePdfEntity: DocumentEntity,
        writerDoc: WriterDocument
    ): DocumentEntity = withContext(Dispatchers.IO) {
        val id = UUID.randomUUID().toString()
        val safeTitle = writerDoc.title.trim().ifEmpty { sourcePdfEntity.title }
        val fileName = "${sanitizeFileName(safeTitle)}_${id.take(6)}.docx"
        val destFile = File(docsDir, fileName)
        val finalDoc = writerDoc.copy(title = safeTitle, format = DocumentFormat.DOCX)
        WriterCodec.write(finalDoc, destFile)

        val entity = DocumentEntity(
            id = id,
            title = safeTitle,
            fileName = fileName,
            filePath = destFile.absolutePath,
            formatExtension = DocumentFormat.DOCX.extension,
            moduleName = OfficeModule.WRITER.name,
            sizeBytes = destFile.length(),
            lastModified = System.currentTimeMillis(),
            isFavorite = false,
            previewSnippet = finalDoc.previewSnippet()
        )
        dao.upsert(entity)
        entity
    }

    suspend fun saveScannedPdfDocument(
        title: String,
        pages: List<ScannedPage>,
        makeSearchableWithOcr: Boolean = true,
        onProgress: (current: Int, total: Int) -> Unit = { _, _ -> }
    ): DocumentEntity = withContext(Dispatchers.IO) {
        val id = UUID.randomUUID().toString()
        val safeTitle = title.trim().ifEmpty { "Documento escaneado" }
        val fileName = "${sanitizeFileName(safeTitle)}_${id.take(6)}.pdf"
        val destFile = File(docsDir, fileName)

        ScannerEngine.exportScannedPagesToPdf(
            context = context,
            pages = pages,
            outputFile = destFile,
            makeSearchableWithOcr = makeSearchableWithOcr,
            onProgress = onProgress
        )

        val pageLabel = if (pages.size == 1) "1 página escaneada" else "${pages.size} páginas escaneadas"
        val ocrTag = if (makeSearchableWithOcr) " • OCR buscable" else ""
        val entity = DocumentEntity(
            id = id,
            title = safeTitle,
            fileName = fileName,
            filePath = destFile.absolutePath,
            formatExtension = DocumentFormat.PDF.extension,
            moduleName = OfficeModule.WRITER.name,
            sizeBytes = destFile.length(),
            lastModified = System.currentTimeMillis(),
            isFavorite = false,
            previewSnippet = "Documento PDF • $pageLabel$ocrTag"
        )
        dao.upsert(entity)
        entity
    }

    suspend fun saveWriterDocument(
        entity: DocumentEntity,
        document: WriterDocument,
        targetFormat: DocumentFormat = entity.format
    ): DocumentEntity =
        withContext(Dispatchers.IO) {
            val oldFile = File(entity.filePath)
            val upgraded = targetFormat != entity.format
            val destFile = if (upgraded) {
                File(docsDir, "${sanitizeFileName(document.title)}_${entity.id.take(6)}.${targetFormat.extension}")
            } else {
                oldFile
            }
            WriterCodec.write(document.copy(format = targetFormat), destFile)
            if (upgraded && oldFile.absolutePath != destFile.absolutePath) {
                runCatching { oldFile.delete() }
            }
            val updated = entity.copy(
                title = document.title,
                fileName = destFile.name,
                filePath = destFile.absolutePath,
                formatExtension = targetFormat.extension,
                moduleName = targetFormat.module.name,
                sizeBytes = destFile.length(),
                lastModified = System.currentTimeMillis(),
                hiddenFromPreview = false,
                previewSnippet = document.previewSnippet()
            )
            dao.upsert(updated)
            updated
        }

    suspend fun loadCalcWorkbook(entity: DocumentEntity): CalcWorkbook = withContext(Dispatchers.IO) {
        val file = File(entity.filePath)
        if (!file.exists()) {
            CalcWorkbook(entity.title, entity.format, emptyList())
        } else {
            CalcCodec.read(file, entity.format).copy(title = entity.title, format = entity.format)
        }
    }

    suspend fun saveCalcWorkbook(
        entity: DocumentEntity,
        workbook: CalcWorkbook,
        targetFormat: DocumentFormat = entity.format
    ): DocumentEntity =
        withContext(Dispatchers.IO) {
            val oldFile = File(entity.filePath)
            val upgraded = targetFormat != entity.format
            val destFile = if (upgraded) {
                File(docsDir, "${sanitizeFileName(workbook.title)}_${entity.id.take(6)}.${targetFormat.extension}")
            } else {
                oldFile
            }
            CalcCodec.write(workbook.copy(format = targetFormat), destFile)
            if (upgraded && oldFile.absolutePath != destFile.absolutePath) {
                runCatching { oldFile.delete() }
            }
            val updated = entity.copy(
                title = workbook.title,
                fileName = destFile.name,
                filePath = destFile.absolutePath,
                formatExtension = targetFormat.extension,
                moduleName = targetFormat.module.name,
                sizeBytes = destFile.length(),
                lastModified = System.currentTimeMillis(),
                previewSnippet = workbook.previewSnippet()
            )
            dao.upsert(updated)
            updated
        }

    suspend fun loadImpressPresentation(entity: DocumentEntity): ImpressPresentation = withContext(Dispatchers.IO) {
        val file = File(entity.filePath)
        if (!file.exists()) {
            ImpressPresentation(entity.title, entity.format, slides = emptyList())
        } else {
            ImpressCodec.read(file, entity.format).copy(title = entity.title, format = entity.format)
        }
    }

    suspend fun saveImpressPresentation(
        entity: DocumentEntity,
        presentation: ImpressPresentation,
        targetFormat: DocumentFormat = entity.format
    ): DocumentEntity =
        withContext(Dispatchers.IO) {
            val oldFile = File(entity.filePath)
            val upgraded = targetFormat != entity.format
            val destFile = if (upgraded) {
                File(docsDir, "${sanitizeFileName(presentation.title)}_${entity.id.take(6)}.${targetFormat.extension}")
            } else {
                oldFile
            }
            ImpressCodec.write(presentation.copy(format = targetFormat), destFile)
            if (upgraded && oldFile.absolutePath != destFile.absolutePath) {
                runCatching { oldFile.delete() }
            }
            val updated = entity.copy(
                title = presentation.title,
                fileName = destFile.name,
                filePath = destFile.absolutePath,
                formatExtension = targetFormat.extension,
                moduleName = targetFormat.module.name,
                sizeBytes = destFile.length(),
                lastModified = System.currentTimeMillis(),
                previewSnippet = presentation.previewSnippet()
            )
            dao.upsert(updated)
            updated
        }

    suspend fun convertDocumentFormat(entity: DocumentEntity, targetFormat: DocumentFormat): DocumentEntity =
        withContext(Dispatchers.IO) {
            val newId = UUID.randomUUID().toString()
            val newTitle = entity.title
            val newFileName = "${sanitizeFileName(newTitle)}_${newId.take(6)}.${targetFormat.extension}"
            val newFile = File(docsDir, newFileName)

            val snippet = when (entity.module) {
                OfficeModule.WRITER -> {
                    val doc = loadWriterDocument(entity).copy(format = targetFormat)
                    WriterCodec.write(doc, newFile)
                    doc.previewSnippet()
                }
                OfficeModule.CALC -> {
                    val wb = loadCalcWorkbook(entity).copy(format = targetFormat)
                    CalcCodec.write(wb, newFile)
                    wb.previewSnippet()
                }
                OfficeModule.IMPRESS -> {
                    val pres = loadImpressPresentation(entity).copy(format = targetFormat)
                    ImpressCodec.write(pres, newFile)
                    pres.previewSnippet()
                }
            }

            val converted = DocumentEntity(
                id = newId,
                title = newTitle,
                fileName = newFileName,
                filePath = newFile.absolutePath,
                formatExtension = targetFormat.extension,
                moduleName = targetFormat.module.name,
                sizeBytes = newFile.length(),
                lastModified = System.currentTimeMillis(),
                isFavorite = false,
                previewSnippet = snippet
            )
            dao.upsert(converted)
            converted
        }

    suspend fun exportToUri(entity: DocumentEntity, targetUri: Uri) = withContext(Dispatchers.IO) {
        val srcFile = File(entity.filePath)
        if (!srcFile.exists()) throw IllegalStateException("El archivo fuente no existe.")
        context.contentResolver.openOutputStream(targetUri)?.use { out ->
            srcFile.inputStream().use { inp -> inp.copyTo(out) }
        } ?: throw IllegalStateException("No se pudo abrir el destino para guardar.")
    }

    suspend fun exportWriterToUri(
        format: DocumentFormat,
        document: WriterDocument,
        targetUri: Uri
    ) = withContext(Dispatchers.IO) {
        val temp = File.createTempFile("nexodesk_copy_", ".${format.extension}", context.cacheDir)
        try {
            WriterCodec.write(document.copy(format = format), temp)
            context.contentResolver.openOutputStream(targetUri)?.use { out ->
                temp.inputStream().use { inp -> inp.copyTo(out) }
            } ?: throw IllegalStateException("No se pudo abrir el destino para guardar.")
        } finally {
            runCatching { temp.delete() }
        }
    }

    suspend fun exportCalcToUri(
        format: DocumentFormat,
        workbook: CalcWorkbook,
        targetUri: Uri
    ) = withContext(Dispatchers.IO) {
        val temp = File.createTempFile("nexodesk_copy_", ".${format.extension}", context.cacheDir)
        try {
            CalcCodec.write(workbook.copy(format = format), temp)
            context.contentResolver.openOutputStream(targetUri)?.use { out ->
                temp.inputStream().use { inp -> inp.copyTo(out) }
            } ?: throw IllegalStateException("No se pudo abrir el destino para guardar.")
        } finally {
            runCatching { temp.delete() }
        }
    }

    suspend fun exportImpressToUri(
        format: DocumentFormat,
        presentation: ImpressPresentation,
        targetUri: Uri
    ) = withContext(Dispatchers.IO) {
        val temp = File.createTempFile("nexodesk_copy_", ".${format.extension}", context.cacheDir)
        try {
            ImpressCodec.write(presentation.copy(format = format), temp)
            context.contentResolver.openOutputStream(targetUri)?.use { out ->
                temp.inputStream().use { inp -> inp.copyTo(out) }
            } ?: throw IllegalStateException("No se pudo abrir el destino para guardar.")
        } finally {
            runCatching { temp.delete() }
        }
    }

    suspend fun exportPdfFile(
        entity: DocumentEntity,
        writerSnapshot: WriterDocument? = null,
        calcSnapshot: CalcWorkbook? = null,
        impressSnapshot: ImpressPresentation? = null
    ): File = withContext(Dispatchers.IO) {
        val pdfFile = File(exportsDir, "${sanitizeFileName(entity.title)}.pdf")
        if (entity.format == DocumentFormat.PDF) {
            val src = File(entity.filePath)
            if (!src.exists()) throw IllegalStateException("El archivo PDF no existe.")
            src.copyTo(pdfFile, overwrite = true)
            return@withContext pdfFile
        }
        when (entity.module) {
            OfficeModule.WRITER -> PdfExporter.exportWriterToPdf(writerSnapshot ?: loadWriterDocument(entity), pdfFile)
            OfficeModule.CALC -> PdfExporter.exportCalcToPdf(calcSnapshot ?: loadCalcWorkbook(entity), pdfFile)
            OfficeModule.IMPRESS -> PdfExporter.exportImpressToPdf(impressSnapshot ?: loadImpressPresentation(entity), pdfFile)
        }
        pdfFile
    }

    suspend fun exportPdfToUri(
        entity: DocumentEntity,
        targetUri: Uri,
        writerSnapshot: WriterDocument? = null,
        calcSnapshot: CalcWorkbook? = null,
        impressSnapshot: ImpressPresentation? = null
    ) = withContext(Dispatchers.IO) {
        val pdfFile = exportPdfFile(entity, writerSnapshot, calcSnapshot, impressSnapshot)
        context.contentResolver.openOutputStream(targetUri)?.use { out ->
            pdfFile.inputStream().use { inp -> inp.copyTo(out) }
        } ?: throw IllegalStateException("No se pudo escribir el PDF.")
    }

    suspend fun toggleFavorite(entity: DocumentEntity) = withContext(Dispatchers.IO) {
        dao.setFavorite(entity.id, !entity.isFavorite)
    }

    suspend fun renameDocument(entity: DocumentEntity, newTitle: String) = withContext(Dispatchers.IO) {
        val clean = newTitle.trim()
        if (clean.isEmpty()) return@withContext
        dao.upsert(entity.copy(title = clean, lastModified = System.currentTimeMillis()))
    }

    suspend fun duplicateDocument(entity: DocumentEntity): DocumentEntity = withContext(Dispatchers.IO) {
        val newId = UUID.randomUUID().toString()
        val copyTitle = "${entity.title} (copia)"
        val newFileName = "${sanitizeFileName(copyTitle)}_${newId.take(6)}.${entity.formatExtension}"
        val srcFile = File(entity.filePath)
        val dstFile = File(docsDir, newFileName)
        if (srcFile.exists()) {
            srcFile.copyTo(dstFile, overwrite = true)
        }
        val copyEntity = entity.copy(
            id = newId,
            title = copyTitle,
            fileName = newFileName,
            filePath = dstFile.absolutePath,
            lastModified = System.currentTimeMillis(),
            lastOpenedAt = System.currentTimeMillis(),
            hiddenFromPreview = false,
            isFavorite = false
        )
        dao.upsert(copyEntity)
        copyEntity
    }

    suspend fun removeFromPreview(entity: DocumentEntity) = withContext(Dispatchers.IO) {
        dao.hideFromPreview(entity.id)
        dao.hideGroupFromPreview(entity.title, entity.formatExtension)
    }

    suspend fun togglePinInPreview(entity: DocumentEntity, nextOrderOverride: Int? = null) = withContext(Dispatchers.IO) {
        val nextPinned = !entity.isPinnedInPreview
        val nextOrder = if (nextPinned) {
            nextOrderOverride ?: ((dao.getNonTrashed().filter { it.isPinnedInPreview }.maxOfOrNull { it.previewManualOrder } ?: -1) + 1)
        } else {
            0
        }
        dao.setPinnedInPreview(entity.id, nextPinned, nextOrder)
    }

    suspend fun setPreviewOrder(docId: String, manualOrder: Int) = withContext(Dispatchers.IO) {
        dao.setPreviewManualOrder(docId, manualOrder)
    }

    suspend fun moveToTrash(entity: DocumentEntity) = withContext(Dispatchers.IO) {
        dao.moveToTrash(entity.id, System.currentTimeMillis())
    }

    suspend fun restoreFromTrash(entity: DocumentEntity) = withContext(Dispatchers.IO) {
        dao.restoreFromTrash(entity.id)
    }

    suspend fun emptyTrash(): Int = withContext(Dispatchers.IO) {
        val trashed = dao.getTrashed()
        trashed.forEach { doc ->
            runCatching { File(doc.filePath).delete() }
            dao.deleteById(doc.id)
        }
        trashed.size
    }

    suspend fun moveDocumentToFolder(entity: DocumentEntity, folderName: String) = withContext(Dispatchers.IO) {
        dao.setFolder(entity.id, folderName.trim(), System.currentTimeMillis())
    }

    suspend fun clearFolderFromDocuments(folderName: String) = withContext(Dispatchers.IO) {
        dao.clearFolderName(folderName)
    }

    suspend fun deleteDocument(entity: DocumentEntity) = withContext(Dispatchers.IO) {
        runCatching { File(entity.filePath).delete() }
        dao.deleteById(entity.id)
    }

    private fun allocatePdfTarget(title: String, defaultTitle: String): Triple<String, String, File> {
        val id = UUID.randomUUID().toString()
        val safeTitle = title.trim().ifEmpty { defaultTitle }
        val fileName = "${sanitizeFileName(safeTitle)}_${id.take(6)}.pdf"
        return Triple(id, safeTitle, File(docsDir, fileName))
    }

    private suspend fun upsertNewPdfEntity(
        id: String,
        title: String,
        destFile: File,
        snippet: String = probePdfSnippet(destFile)
    ): DocumentEntity {
        val entity = DocumentEntity(
            id = id,
            title = title,
            fileName = destFile.name,
            filePath = destFile.absolutePath,
            formatExtension = DocumentFormat.PDF.extension,
            moduleName = OfficeModule.WRITER.name,
            sizeBytes = destFile.length(),
            lastModified = System.currentTimeMillis(),
            isFavorite = false,
            previewSnippet = snippet
        )
        dao.upsert(entity)
        return entity
    }

    suspend fun mergePdfDocuments(
        sources: List<DocumentEntity>,
        outputTitle: String,
        onProgress: (current: Int, total: Int) -> Unit = { _, _ -> }
    ): DocumentEntity = withContext(Dispatchers.IO) {
        val (id, safeTitle, destFile) = allocatePdfTarget(outputTitle, "PDF_Unido")
        val totalPages = PdfToolboxEngine.mergePdfs(
            context = context,
            sourceFiles = sources.map { File(it.filePath) },
            outputFile = destFile,
            onProgress = onProgress
        ).getOrThrow()

        val pageLabel = if (totalPages == 1) "1 página" else "$totalPages páginas"
        upsertNewPdfEntity(id, safeTitle, destFile, "Documento PDF unido • $pageLabel")
    }

    suspend fun splitPdfDocument(
        source: DocumentEntity,
        mode: PdfSplitMode,
        outputBaseTitle: String,
        onProgress: (current: Int, total: Int) -> Unit = { _, _ -> }
    ): List<DocumentEntity> = withContext(Dispatchers.IO) {
        val tempDir = File(exportsDir, "split_${UUID.randomUUID().toString().take(8)}").apply { mkdirs() }
        try {
            val items = PdfToolboxEngine.splitPdf(
                context = context,
                sourceFile = File(source.filePath),
                mode = mode,
                outputDir = tempDir,
                baseTitle = outputBaseTitle.trim().ifEmpty { source.title },
                onProgress = onProgress
            ).getOrThrow()

            items.map { item ->
                val (id, safeTitle, destFile) = allocatePdfTarget(item.title, source.title)
                item.file.copyTo(destFile, overwrite = true)
                upsertNewPdfEntity(id, safeTitle, destFile, "Documento PDF • ${item.rangeLabel} (${item.pageCount} pág.)")
            }
        } finally {
            runCatching { tempDir.deleteRecursively() }
        }
    }

    suspend fun organizePdfDocument(
        source: DocumentEntity,
        pageSpecs: List<PdfPageSpec>,
        overwriteExisting: Boolean,
        newTitle: String? = null
    ): DocumentEntity = withContext(Dispatchers.IO) {
        if (overwriteExisting) {
            val targetFile = File(source.filePath)
            val totalPages = PdfToolboxEngine.organizePdfPages(context, pageSpecs, targetFile).getOrThrow()
            val updated = source.copy(
                sizeBytes = targetFile.length(),
                lastModified = System.currentTimeMillis(),
                previewSnippet = probePdfSnippet(targetFile).ifBlank { "Documento PDF • $totalPages páginas" }
            )
            dao.upsert(updated)
            updated
        } else {
            val (id, safeTitle, destFile) = allocatePdfTarget(newTitle.orEmpty(), "${source.title} (organizado)")
            PdfToolboxEngine.organizePdfPages(context, pageSpecs, destFile).getOrThrow()
            upsertNewPdfEntity(id, safeTitle, destFile)
        }
    }

    suspend fun annotateOrMarkPdfDocument(
        source: DocumentEntity,
        inkStrokes: List<PdfInkAnnotation>,
        textStamps: List<PdfTextStampAnnotation>,
        signatures: List<PdfSignaturePlacement> = emptyList(),
        watermark: PdfWatermarkOptions?,
        overwriteExisting: Boolean,
        newTitle: String? = null
    ): DocumentEntity = withContext(Dispatchers.IO) {
        val combinedInk = inkStrokes + PdfToolboxEngine.expandSignaturesToInk(signatures)
        if (overwriteExisting) {
            val targetFile = File(source.filePath)
            PdfToolboxEngine.applyAnnotationsAndMarks(
                context = context,
                sourceFile = targetFile,
                inkStrokes = combinedInk,
                textStamps = textStamps,
                watermark = watermark,
                outputFile = targetFile
            ).getOrThrow()
            val updated = source.copy(
                sizeBytes = targetFile.length(),
                lastModified = System.currentTimeMillis(),
                previewSnippet = probePdfSnippet(targetFile)
            )
            dao.upsert(updated)
            updated
        } else {
            val (id, safeTitle, destFile) = allocatePdfTarget(newTitle.orEmpty(), "${source.title} (anotado)")
            PdfToolboxEngine.applyAnnotationsAndMarks(
                context = context,
                sourceFile = File(source.filePath),
                inkStrokes = combinedInk,
                textStamps = textStamps,
                watermark = watermark,
                outputFile = destFile
            ).getOrThrow()
            upsertNewPdfEntity(id, safeTitle, destFile)
        }
    }

    suspend fun editPdfDocument(
        source: DocumentEntity,
        modifications: List<PdfTextModification>,
        addedTexts: List<PdfAddedTextItem>,
        addedImages: List<PdfAddedImageItem>,
        metadataUpdate: PdfDocumentMetadata?,
        overwriteExisting: Boolean,
        newTitle: String? = null
    ): DocumentEntity = withContext(Dispatchers.IO) {
        if (overwriteExisting) {
            val targetFile = File(source.filePath)
            PdfEditEngine.applyPdfEdits(
                context = context,
                sourceFile = targetFile,
                modifications = modifications,
                addedTexts = addedTexts,
                addedImages = addedImages,
                metadataUpdate = metadataUpdate,
                outputFile = targetFile
            ).getOrThrow()
            val now = System.currentTimeMillis()
            val updated = source.copy(
                sizeBytes = targetFile.length(),
                lastModified = now,
                lastOpenedAt = now,
                previewSnippet = probePdfSnippet(targetFile)
            )
            dao.upsert(updated)
            updated
        } else {
            val (id, safeTitle, destFile) = allocatePdfTarget(newTitle.orEmpty(), "${source.title} (editado)")
            PdfEditEngine.applyPdfEdits(
                context = context,
                sourceFile = File(source.filePath),
                modifications = modifications,
                addedTexts = addedTexts,
                addedImages = addedImages,
                metadataUpdate = metadataUpdate,
                outputFile = destFile
            ).getOrThrow()
            upsertNewPdfEntity(id, safeTitle, destFile)
        }
    }

    suspend fun createPdfFromImages(
        uris: List<Uri>,
        title: String,
        makeSearchableWithOcr: Boolean = false,
        onProgress: (current: Int, total: Int) -> Unit = { _, _ -> }
    ): DocumentEntity = withContext(Dispatchers.IO) {
        val (id, safeTitle, destFile) = allocatePdfTarget(title, "Imágenes a PDF")
        val pages = PdfToolboxEngine.imagesToPdf(
            context = context,
            imageUris = uris,
            outputFile = destFile,
            makeSearchableWithOcr = makeSearchableWithOcr,
            onProgress = onProgress
        ).getOrThrow()
        val label = if (pages == 1) "1 página" else "$pages páginas"
        upsertNewPdfEntity(id, safeTitle, destFile, "PDF desde imágenes • $label")
    }

    suspend fun exportPdfPagesToGalleryImages(
        source: DocumentEntity,
        pageIndices0Based: List<Int>?,
        format: PdfImageExportFormat,
        onProgress: (current: Int, total: Int) -> Unit = { _, _ -> }
    ): Pair<List<File>, Int> = withContext(Dispatchers.IO) {
        val outDir = File(exportsDir, "pdf_imgs_${UUID.randomUUID().toString().take(8)}").apply { mkdirs() }
        val files = PdfToolboxEngine.exportPdfPagesToImages(
            context = context,
            sourceFile = File(source.filePath),
            pageIndices0Based = pageIndices0Based,
            format = format,
            outputDir = outDir,
            baseName = source.title,
            onProgress = onProgress
        ).getOrThrow()

        var savedToGallery = 0
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val mime = if (format == PdfImageExportFormat.PNG) "image/png" else "image/jpeg"
            files.forEach { file ->
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, file.name)
                    put(MediaStore.Images.Media.MIME_TYPE, mime)
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/NexoDesk")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                val itemUri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                if (itemUri != null) {
                    runCatching {
                        context.contentResolver.openOutputStream(itemUri)?.use { out ->
                            file.inputStream().use { inp -> inp.copyTo(out) }
                        }
                        values.clear()
                        values.put(MediaStore.Images.Media.IS_PENDING, 0)
                        context.contentResolver.update(itemUri, values, null, null)
                        savedToGallery++
                    }
                }
            }
        }
        files to savedToGallery
    }

    suspend fun makePdfSearchableWithOcr(
        source: DocumentEntity,
        overwriteExisting: Boolean,
        newTitle: String? = null,
        onProgress: (current: Int, total: Int) -> Unit = { _, _ -> }
    ): Pair<DocumentEntity, Int> = withContext(Dispatchers.IO) {
        if (overwriteExisting) {
            val targetFile = File(source.filePath)
            val lines = PdfToolboxEngine.makePdfSearchableWithOcr(
                context = context,
                sourceFile = targetFile,
                outputFile = targetFile,
                onProgress = onProgress
            ).getOrThrow()
            val updated = source.copy(
                sizeBytes = targetFile.length(),
                lastModified = System.currentTimeMillis(),
                previewSnippet = "${probePdfSnippet(targetFile)} • OCR buscable"
            )
            dao.upsert(updated)
            updated to lines
        } else {
            val (id, safeTitle, destFile) = allocatePdfTarget(newTitle.orEmpty(), "${source.title}_OCR")
            val lines = PdfToolboxEngine.makePdfSearchableWithOcr(
                context = context,
                sourceFile = File(source.filePath),
                outputFile = destFile,
                onProgress = onProgress
            ).getOrThrow()
            upsertNewPdfEntity(id, safeTitle, destFile, "${probePdfSnippet(destFile)} • OCR buscable") to lines
        }
    }

    suspend fun fillPdfAcroForm(
        source: DocumentEntity,
        textValues: Map<String, String>,
        checkValues: Map<String, Boolean>,
        flatten: Boolean,
        overwriteExisting: Boolean,
        newTitle: String? = null
    ): DocumentEntity = withContext(Dispatchers.IO) {
        if (overwriteExisting) {
            val targetFile = File(source.filePath)
            PdfToolboxEngine.fillAcroFormFields(
                context = context,
                sourceFile = targetFile,
                textValues = textValues,
                checkValues = checkValues,
                flattenForm = flatten,
                outputFile = targetFile
            ).getOrThrow()
            val updated = source.copy(
                sizeBytes = targetFile.length(),
                lastModified = System.currentTimeMillis(),
                previewSnippet = probePdfSnippet(targetFile)
            )
            dao.upsert(updated)
            updated
        } else {
            val (id, safeTitle, destFile) = allocatePdfTarget(newTitle.orEmpty(), "${source.title}_rellenado")
            PdfToolboxEngine.fillAcroFormFields(
                context = context,
                sourceFile = File(source.filePath),
                textValues = textValues,
                checkValues = checkValues,
                flattenForm = flatten,
                outputFile = destFile
            ).getOrThrow()
            upsertNewPdfEntity(id, safeTitle, destFile)
        }
    }

    suspend fun comparePdfDocuments(docA: DocumentEntity, docB: DocumentEntity): PdfComparisonReport =
        withContext(Dispatchers.IO) {
            PdfToolboxEngine.comparePdfs(context, File(docA.filePath), File(docB.filePath)).getOrThrow()
        }

    suspend fun compressPdfDocument(
        source: DocumentEntity,
        level: PdfCompressionLevel,
        outputTitle: String
    ): Pair<DocumentEntity, PdfCompressionStats> = withContext(Dispatchers.IO) {
        val (id, safeTitle, destFile) = allocatePdfTarget(outputTitle, "${source.title} (comprimido)")
        val stats = PdfToolboxEngine.compressPdf(
            context = context,
            sourceFile = File(source.filePath),
            level = level,
            outputFile = destFile
        ).getOrThrow()
        upsertNewPdfEntity(id, safeTitle, destFile) to stats
    }

    suspend fun protectPdfDocument(
        source: DocumentEntity,
        password: String,
        allowPrinting: Boolean,
        allowCopying: Boolean,
        outputTitle: String
    ): DocumentEntity = withContext(Dispatchers.IO) {
        val (id, safeTitle, destFile) = allocatePdfTarget(outputTitle, "${source.title} (protegido)")
        PdfToolboxEngine.protectPdf(
            context = context,
            sourceFile = File(source.filePath),
            userPassword = password,
            allowPrinting = allowPrinting,
            allowCopying = allowCopying,
            outputFile = destFile
        ).getOrThrow()
        upsertNewPdfEntity(id, safeTitle, destFile, "Documento PDF protegido con contraseña")
    }

    suspend fun unlockPdfDocument(
        source: DocumentEntity,
        password: String,
        outputTitle: String
    ): DocumentEntity = withContext(Dispatchers.IO) {
        val (id, safeTitle, destFile) = allocatePdfTarget(outputTitle, "${source.title} (desbloqueado)")
        PdfToolboxEngine.unlockPdf(
            context = context,
            sourceFile = File(source.filePath),
            password = password,
            outputFile = destFile
        ).getOrThrow()
        upsertNewPdfEntity(id, safeTitle, destFile)
    }

    suspend fun saveOfficeDocumentAsPdfInLibrary(source: DocumentEntity): DocumentEntity =
        withContext(Dispatchers.IO) {
            val exported = exportPdfFile(source)
            val (id, safeTitle, destFile) = allocatePdfTarget(source.title, "Documento")
            exported.copyTo(destFile, overwrite = true)
            upsertNewPdfEntity(id, safeTitle, destFile)
        }

    private fun resolveDisplayName(uri: Uri): String? {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) return cursor.getString(idx)
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/')
    }

    private fun sanitizeFileName(name: String): String {
        return name.replace(Regex("[^a-zA-Z0-9áéíóúÁÉÍÓÚñÑ_-]"), "_").take(40).ifBlank { "documento" }
    }
}
