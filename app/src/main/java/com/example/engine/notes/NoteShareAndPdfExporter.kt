package com.example.engine.notes

import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TextSnippet
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.model.EsFormat
import com.example.model.notes.NoteAttachmentKind
import com.example.model.notes.NoteModel
import com.example.model.notes.NoteType
import com.example.ui.theme.NexoOrange
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

enum class NoteSendFormat {
    TEXT,
    PDF
}

object NoteShareAndPdfExporter {

    fun omittedAttachmentsWarning(note: NoteModel, format: NoteSendFormat): String? {
        val photos = note.attachments.count { it.kind == NoteAttachmentKind.PHOTO }
        val drawings = note.attachments.count { it.kind == NoteAttachmentKind.DRAWING }
        val audio = note.attachments.count { it.kind == NoteAttachmentKind.AUDIO }

        val omittedParts = mutableListOf<String>()
        when (format) {
            NoteSendFormat.TEXT -> {
                if (photos > 0) omittedParts += if (photos == 1) "1 fotografía" else "$photos fotografías"
                if (drawings > 0) omittedParts += if (drawings == 1) "1 dibujo" else "$drawings dibujos"
                if (audio > 0) omittedParts += if (audio == 1) "1 nota de audio" else "$audio notas de audio"
                if (omittedParts.isEmpty()) return null
                return "En formato texto solo se enviará el contenido escrito. No se incluirán: ${omittedParts.joinToString(", ")}."
            }
            NoteSendFormat.PDF -> {
                if (audio > 0) {
                    omittedParts += if (audio == 1) "1 nota de audio" else "$audio notas de audio"
                    return "El PDF incluirá texto, listas, fotos y dibujos, pero no puede reproducir ni incluir: ${omittedParts.joinToString(", ")}."
                }
                return null
            }
        }
    }

    fun buildPlainTextContent(
        note: NoteModel,
        folderName: String?,
        labelNames: List<String>
    ): String = buildString {
        if (note.title.isNotBlank()) {
            appendLine(note.title.trim())
            appendLine()
        }
        if (note.type == NoteType.CHECKLIST && note.checklist.isNotEmpty()) {
            note.checklist.sortedBy { it.orderIndex }.forEach { item ->
                val mark = if (item.checked) "[x]" else "[ ]"
                appendLine("$mark ${item.text}")
            }
        } else if (note.body.isNotBlank()) {
            appendLine(note.body.trimEnd())
        }
        if (!folderName.isNullOrBlank() || labelNames.isNotEmpty()) {
            appendLine()
            if (!folderName.isNullOrBlank()) appendLine("Carpeta: $folderName")
            if (labelNames.isNotEmpty()) appendLine("Etiquetas: ${labelNames.joinToString(", ")}")
        }
    }.trim()

    fun buildTextShareChooser(
        context: Context,
        note: NoteModel,
        folderName: String?,
        labelNames: List<String>
    ): Intent {
        val text = buildPlainTextContent(note, folderName, labelNames)
            .ifBlank { note.effectiveTitle() }
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, note.effectiveTitle())
            putExtra(Intent.EXTRA_TEXT, text)
        }
        return Intent.createChooser(sendIntent, "Enviar nota como texto")
    }

    suspend fun exportNoteToPdfFile(
        context: Context,
        note: NoteModel,
        outputFile: File,
        folderName: String?,
        labelNames: List<String>
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            runCatching { PDFBoxResourceLoader.init(context.applicationContext) }
            outputFile.parentFile?.mkdirs()

            PDDocument().use { document ->
                val pageSize = PDRectangle.A4
                val margin = 48f
                val contentWidth = pageSize.width - margin * 2f
                val titleFont = PDType1Font.HELVETICA_BOLD
                val bodyFont = PDType1Font.HELVETICA
                val metaFont = PDType1Font.HELVETICA_OBLIQUE

                var page = PDPage(pageSize)
                document.addPage(page)
                var cs = PDPageContentStream(document, page)
                var y = pageSize.height - margin

                fun ensureSpace(neededHeight: Float) {
                    if (y - neededHeight < margin) {
                        cs.close()
                        page = PDPage(pageSize)
                        document.addPage(page)
                        cs = PDPageContentStream(document, page)
                        y = pageSize.height - margin
                    }
                }

                fun drawTextLine(text: String, font: PDType1Font, size: Float, gray: Float = 0.08f) {
                    val safe = sanitizePdfText(text)
                    ensureSpace(size * 1.4f)
                    cs.beginText()
                    cs.setFont(font, size)
                    cs.setNonStrokingColor(gray, gray, gray)
                    cs.newLineAtOffset(margin, y)
                    cs.showText(safe)
                    cs.endText()
                    y -= size * 1.45f
                }

                fun drawWrappedLines(rawText: String, font: PDType1Font, size: Float, gray: Float = 0.1f) {
                    rawText.lines().forEach { paragraph ->
                        if (paragraph.isBlank()) {
                            y -= size * 0.7f
                        } else {
                            val words = paragraph.split(Regex("\\s+"))
                            val lineBuf = StringBuilder()
                            words.forEach { w ->
                                val candidate = if (lineBuf.isEmpty()) w else "$lineBuf $w"
                                val wPt = runCatching {
                                    font.getStringWidth(sanitizePdfText(candidate)) / 1000f * size
                                }.getOrDefault(candidate.length * size * 0.52f)
                                if (wPt > contentWidth && lineBuf.isNotEmpty()) {
                                    drawTextLine(lineBuf.toString(), font, size, gray)
                                    lineBuf.clear().append(w)
                                } else {
                                    lineBuf.clear().append(candidate)
                                }
                            }
                            if (lineBuf.isNotEmpty()) {
                                drawTextLine(lineBuf.toString(), font, size, gray)
                            }
                        }
                    }
                }

                // Título
                drawWrappedLines(note.effectiveTitle(), titleFont, 18f, 0.05f)
                y -= 4f

                // Metadatos
                val metaParts = buildList {
                    add("Nexo Notas • ${EsFormat.formatShortDateTime(note.updatedAt)}")
                    if (!folderName.isNullOrBlank()) add("Carpeta: $folderName")
                    if (labelNames.isNotEmpty()) add("Etiquetas: ${labelNames.joinToString(", ")}")
                }
                drawWrappedLines(metaParts.joinToString("  |  "), metaFont, 9.5f, 0.42f)
                y -= 10f

                // Contenido
                if (note.type == NoteType.CHECKLIST && note.checklist.isNotEmpty()) {
                    note.checklist.sortedBy { it.orderIndex }.forEach { item ->
                        val prefix = if (item.checked) "[X] " else "[ ] "
                        drawWrappedLines(prefix + item.text, bodyFont, 12f, if (item.checked) 0.45f else 0.1f)
                    }
                } else if (note.body.isNotBlank()) {
                    drawWrappedLines(note.body, bodyFont, 12f, 0.1f)
                }

                // Fotos y dibujos
                val visuals = note.attachments.filter {
                    it.kind == NoteAttachmentKind.PHOTO || it.kind == NoteAttachmentKind.DRAWING
                }
                visuals.forEach { att ->
                    val f = File(att.localPath)
                    if (f.exists()) {
                        val bmp = BitmapFactory.decodeFile(f.absolutePath)
                        if (bmp != null) {
                            val maxImgW = contentWidth
                            val maxImgH = 260f
                            val scale = minOf(maxImgW / bmp.width.toFloat(), maxImgH / bmp.height.toFloat(), 1f)
                            val drawW = bmp.width * scale
                            val drawH = bmp.height * scale
                            ensureSpace(drawH + 20f)
                            y -= 8f
                            val pdImg = JPEGFactory.createFromImage(document, bmp, 0.88f)
                            cs.drawImage(pdImg, margin, y - drawH, drawW, drawH)
                            y -= drawH + 10f
                            bmp.recycle()
                        }
                    }
                }

                cs.close()
                document.save(outputFile)
            }
            outputFile
        }
    }

    suspend fun buildPdfShareChooser(
        context: Context,
        note: NoteModel,
        folderName: String?,
        labelNames: List<String>
    ): Result<Intent> {
        val exportsDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeTitle = note.effectiveTitle()
            .replace(Regex("[\\\\/:*?\"<>|]"), "_")
            .ifBlank { "Nota_Nexo" }
            .take(40)
        val outFile = File(exportsDir, "$safeTitle.pdf")
        val exported = exportNoteToPdfFile(context, note, outFile, folderName, labelNames)
        return exported.map { pdfFile ->
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", pdfFile)
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, note.effectiveTitle())
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            Intent.createChooser(sendIntent, "Enviar nota como PDF")
        }
    }

    private fun sanitizePdfText(raw: String): String {
        val sb = StringBuilder(raw.length)
        for (ch in raw) {
            when {
                ch.code in 32..255 -> sb.append(ch)
                ch == '€' -> sb.append("EUR")
                ch == '–' || ch == '—' -> sb.append('-')
                ch == '“' || ch == '”' -> sb.append('"')
                ch == '‘' || ch == '’' -> sb.append('\'')
                ch == '…' -> sb.append("...")
                ch == '•' -> sb.append('*')
                ch == '☐' -> sb.append("[ ]")
                ch == '☑' -> sb.append("[x]")
                ch == '→' -> sb.append("->")
                ch == '←' -> sb.append("<-")
                ch == '↑' -> sb.append('^')
                ch == '↓' -> sb.append('v')
                Character.isSurrogate(ch) -> Unit
                else -> sb.append(' ')
            }
        }
        return sb.toString()
    }
}

@Composable
fun SendNoteFormatDialog(
    note: NoteModel,
    onDismiss: () -> Unit,
    onConfirmSend: (NoteSendFormat) -> Unit
) {
    var selectedFormat by remember { mutableStateOf(NoteSendFormat.TEXT) }
    val warningText = remember(note, selectedFormat) {
        NoteShareAndPdfExporter.omittedAttachmentsWarning(note, selectedFormat)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Enviar nota «${note.effectiveTitle()}»") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Elige cómo quieres enviar esta nota a otras apps (WhatsApp, correo, etc.):",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                listOf(
                    Triple(NoteSendFormat.TEXT, Icons.AutoMirrored.Filled.TextSnippet, "Texto (mensaje directo)"),
                    Triple(NoteSendFormat.PDF, Icons.Filled.PictureAsPdf, "PDF (con texto, listas, fotos y dibujos)")
                ).forEach { (fmt, icon, label) ->
                    val active = selectedFormat == fmt
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(
                            if (active) 1.6.dp else 1.dp,
                            if (active) NexoOrange else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedFormat = fmt }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(10.dp)
                        ) {
                            RadioButton(selected = active, onClick = { selectedFormat = fmt })
                            Icon(icon, null, tint = NexoOrange, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                        }
                    }
                }

                if (warningText != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.Top,
                            modifier = Modifier.padding(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Filled.WarningAmber,
                                null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = warningText,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirmSend(selectedFormat) },
                colors = ButtonDefaults.buttonColors(containerColor = NexoOrange)
            ) { Text("Enviar") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}
