package com.example.engine.notes

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import com.example.model.notes.NoteAttachment
import com.example.model.notes.NoteAttachmentKind
import com.example.model.notes.NoteBackgroundOption
import com.example.model.notes.NoteColorOption
import com.example.model.notes.NoteFolder
import com.example.model.notes.NoteModel
import com.example.model.notes.NoteType
import com.example.model.notes.NotesJsonSerializer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class RelocateNxnResult(
    val success: Boolean,
    val oldDeleted: Boolean,
    val newUriString: String?,
    val displayName: String?,
    val message: String
)

/**
 * Códec del formato propio `.nxn` de Nexo Notas.
 * Es un paquete ZIP único con `note.json` + adjuntos binarios (`attachments/...`),
 * preservando 100 % el contenido, formato, listas, colores/fondos, etiquetas, carpetas,
 * fotos, dibujos, audio y recordatorios sin internet ni cuenta externa.
 */
object NoteNxnCodec {

    const val MIME_NXN = "application/octet-stream"
    const val EXTENSION_NXN = "nxn"

    suspend fun writeNoteToUri(
        context: Context,
        note: NoteModel,
        targetUri: Uri,
        folderName: String? = null,
        password: String? = null
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val bytes = buildNxnPackageBytes(note, folderName, password)
            val stream = context.contentResolver.openOutputStream(targetUri, "wt")
                ?: context.contentResolver.openOutputStream(targetUri)
                ?: error("No se pudo abrir la ubicación destino para guardar la nota.")
            stream.use { out ->
                out.write(bytes)
                out.flush()
            }
        }
    }

    fun writeNoteToFile(
        note: NoteModel,
        outputFile: File,
        folderName: String? = null,
        password: String? = null
    ): Result<Unit> = runCatching {
        outputFile.parentFile?.mkdirs()
        val bytes = buildNxnPackageBytes(note, folderName, password)
        FileOutputStream(outputFile).use { it.write(bytes) }
    }

    fun buildNxnPackageBytes(
        note: NoteModel,
        folderName: String? = null,
        password: String? = null
    ): ByteArray {
        val baos = ByteArrayOutputStream()
        ZipOutputStream(BufferedOutputStream(baos)).use { zos ->
            val attachmentEntries = JSONArray()
            note.attachments.forEachIndexed { idx, att ->
                val srcFile = File(att.localPath)
                val safeName = att.displayName
                    .ifBlank { srcFile.name }
                    .ifBlank { "adjunto_$idx" }
                    .replace(Regex("[^a-zA-Z0-9._-]"), "_")
                val zipRelPath = "attachments/${idx}_$safeName"
                if (srcFile.exists() && srcFile.isFile) {
                    zos.putNextEntry(ZipEntry(zipRelPath))
                    FileInputStream(srcFile).use { fis -> fis.copyTo(zos) }
                    zos.closeEntry()
                }
                attachmentEntries.put(
                    JSONObject().apply {
                        put("id", att.id)
                        put("kind", att.kind.name)
                        put("zipEntry", if (srcFile.exists()) zipRelPath else "")
                        put("displayName", att.displayName.ifBlank { safeName })
                        put("mimeType", att.mimeType)
                        put("durationMs", att.durationMs)
                        put("orderIndex", idx)
                    }
                )
            }

            val rootJson = JSONObject().apply {
                put("formatVersion", 1)
                put("id", note.id)
                put("title", note.title)
                put("body", note.body)
                put("type", note.type.name)
                put("checklist", JSONArray(NotesJsonSerializer.encodeChecklist(note.checklist)))
                put("textSpans", JSONArray(NotesJsonSerializer.encodeSpans(note.textSpans)))
                put("color", note.color.name)
                put("background", note.background.name)
                put("labelIds", JSONArray(NotesJsonSerializer.encodeStringList(note.labelIds)))
                put("folderId", note.folderId ?: JSONObject.NULL)
                put("folderName", folderName ?: JSONObject.NULL)
                put("isPinned", note.isPinned)
                put("isArchived", note.isArchived)
                put("isPinnedInPreview", note.isPinnedInPreview)
                put("manualOrder", note.manualOrder)
                put("previewManualOrder", note.previewManualOrder)
                put("reminderJson", NotesJsonSerializer.encodeReminder(note.reminder))
                put("createdAt", note.createdAt)
                put("updatedAt", note.updatedAt)
                put("attachments", attachmentEntries)
            }

            zos.putNextEntry(ZipEntry("note.json"))
            zos.write(rootJson.toString(2).toByteArray(Charsets.UTF_8))
            zos.closeEntry()
        }
        val plainZip = baos.toByteArray()
        return if (!password.isNullOrEmpty()) {
            NexoNotesCrypto.encrypt(plainZip, password)
        } else {
            plainZip
        }
    }

    suspend fun readNoteFromUri(
        context: Context,
        sourceUri: Uri,
        existingFolders: List<NoteFolder> = emptyList(),
        resolvedDisplayName: String? = null,
        password: String? = null
    ): Result<NoteModel> = withContext(Dispatchers.IO) {
        runCatching {
            val input = context.contentResolver.openInputStream(sourceUri)
                ?: error("No se pudo leer el archivo .nxn")
            val rawBytes = input.use { it.readBytes() }
            readNoteFromBytes(
                context = context,
                bytes = rawBytes,
                existingFolders = existingFolders,
                savedFileUri = sourceUri.toString(),
                resolvedDisplayName = resolvedDisplayName,
                password = password
            ).getOrThrow()
        }
    }

    fun readNoteFromBytes(
        context: Context,
        bytes: ByteArray,
        existingFolders: List<NoteFolder> = emptyList(),
        savedFileUri: String? = null,
        resolvedDisplayName: String? = null,
        password: String? = null
    ): Result<NoteModel> = runCatching {
        val zipBytes = if (NexoNotesCrypto.isEncryptedPayload(bytes)) {
            NexoNotesCrypto.decrypt(bytes, password)
        } else {
            bytes
        }
        var noteJsonStr: String? = null
        val attachmentBytes = mutableMapOf<String, ByteArray>()

        ZipInputStream(BufferedInputStream(zipBytes.inputStream())).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                val safeEntryName = NexoNotesCrypto.validateSafeZipEntryName(
                    entryName = entry.name,
                    allowedSingleFiles = setOf("note.json"),
                    allowedDirPrefix = "attachments/"
                )
                if (!entry.isDirectory) {
                    val data = zis.readBytes()
                    if (safeEntryName == "note.json") {
                        noteJsonStr = data.toString(Charsets.UTF_8)
                    } else if (safeEntryName.startsWith("attachments/")) {
                        attachmentBytes[safeEntryName] = data
                    }
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }

        val jsonText = noteJsonStr ?: error("El archivo .nxn no contiene note.json válido.")
        val root = JSONObject(jsonText)
        val noteId = NexoNotesCrypto.sanitizeIdSegment(root.optString("id"), UUID.randomUUID().toString())
        val mediaDir = File(context.filesDir, "NexoNotesMedia/$noteId").apply { mkdirs() }
        val mediaCanonicalPrefix = mediaDir.canonicalPath + File.separator

        val attArr = root.optJSONArray("attachments") ?: JSONArray()
        val restoredAttachments = mutableListOf<NoteAttachment>()
        for (i in 0 until attArr.length()) {
            val obj = attArr.optJSONObject(i) ?: continue
            val kind = runCatching { NoteAttachmentKind.valueOf(obj.optString("kind")) }
                .getOrNull() ?: continue
            val zipEntry = obj.optString("zipEntry", "")
            val displayName = obj.optString("displayName", "adjunto_$i")
            var localPath = ""
            if (zipEntry.isNotBlank()) {
                val safeZipKey = NexoNotesCrypto.validateSafeZipEntryName(
                    entryName = zipEntry,
                    allowedSingleFiles = emptySet(),
                    allowedDirPrefix = "attachments/"
                )
                val payload = attachmentBytes[safeZipKey]
                if (payload != null) {
                    val safeFile = displayName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
                        .ifBlank { "adjunto_$i" }
                    val dst = File(mediaDir, "${i}_$safeFile")
                    if (!dst.canonicalPath.startsWith(mediaCanonicalPrefix)) {
                        throw SecurityException("Ruta de adjunto fuera de NexoNotesMedia/")
                    }
                    FileOutputStream(dst).use { it.write(payload) }
                    localPath = dst.absolutePath
                }
            }
            if (localPath.isNotBlank()) {
                restoredAttachments += NoteAttachment(
                    id = obj.optString("id").ifBlank { UUID.randomUUID().toString() },
                    kind = kind,
                    localPath = localPath,
                    displayName = displayName,
                    mimeType = obj.optString("mimeType", "application/octet-stream"),
                    durationMs = obj.optLong("durationMs", 0L),
                    orderIndex = obj.optInt("orderIndex", i)
                )
            }
        }

        val folderIdRaw = root.opt("folderId")?.takeIf { it != JSONObject.NULL }?.toString()?.ifBlank { null }
        val folderNameRaw = root.opt("folderName")?.takeIf { it != JSONObject.NULL }?.toString()?.ifBlank { null }
        val matchedFolderId = when {
            folderIdRaw != null && existingFolders.any { it.id == folderIdRaw } -> folderIdRaw
            folderNameRaw != null -> existingFolders.firstOrNull { it.name.equals(folderNameRaw, ignoreCase = true) }?.id
            else -> null
        }

        val checklistStr = root.optJSONArray("checklist")?.toString() ?: "[]"
        val spansStr = root.optJSONArray("textSpans")?.toString() ?: "[]"
        val labelsStr = root.optJSONArray("labelIds")?.toString() ?: "[]"
        val now = System.currentTimeMillis()

        NoteModel(
            id = noteId,
            title = root.optString("title", ""),
            body = root.optString("body", ""),
            type = runCatching { NoteType.valueOf(root.optString("type")) }.getOrDefault(NoteType.TEXT),
            checklist = NotesJsonSerializer.decodeChecklist(checklistStr),
            attachments = restoredAttachments,
            textSpans = NotesJsonSerializer.decodeSpans(spansStr),
            color = NoteColorOption.fromNameOrDefault(root.optString("color")),
            background = NoteBackgroundOption.fromNameOrDefault(root.optString("background")),
            labelIds = NotesJsonSerializer.decodeStringList(labelsStr),
            folderId = matchedFolderId,
            isPinned = root.optBoolean("isPinned", false),
            isArchived = root.optBoolean("isArchived", false),
            isTrashed = false,
            trashedAt = null,
            manualOrder = root.optInt("manualOrder", 0),
            hiddenFromPreview = false,
            isPinnedInPreview = root.optBoolean("isPinnedInPreview", false),
            previewManualOrder = root.optInt("previewManualOrder", 0),
            savedFileUri = savedFileUri,
            savedDisplayName = resolvedDisplayName,
            reminder = NotesJsonSerializer.decodeReminder(root.optString("reminderJson", "")),
            createdAt = root.optLong("createdAt", now),
            updatedAt = root.optLong("updatedAt", now),
            lastOpenedAt = now
        )
    }

    suspend fun relocateNoteToNewUri(
        context: Context,
        note: NoteModel,
        oldUriString: String?,
        newUri: Uri,
        newDisplayName: String?,
        folderName: String? = null
    ): RelocateNxnResult = withContext(Dispatchers.IO) {
        val writeRes = writeNoteToUri(context, note, newUri, folderName)
        if (writeRes.isFailure) {
            return@withContext RelocateNxnResult(
                success = false,
                oldDeleted = false,
                newUriString = oldUriString,
                displayName = note.savedDisplayName,
                message = "No se pudo guardar en la nueva ubicación: ${writeRes.exceptionOrNull()?.localizedMessage ?: "error de escritura"}"
            )
        }

        val hadOld = !oldUriString.isNullOrBlank() && oldUriString != newUri.toString()
        val oldDeleted = if (hadOld) {
            runCatching {
                val oldUri = Uri.parse(oldUriString)
                when (oldUri.scheme) {
                    "file" -> oldUri.path?.let { File(it).delete() } ?: false
                    else -> DocumentsContract.deleteDocument(context.contentResolver, oldUri)
                }
            }.getOrDefault(false)
        } else {
            true
        }

        val msg = when {
            !hadOld -> "Ubicación guardada correctamente (${newDisplayName ?: "nota.nxn"})"
            oldDeleted -> "Nota movida a nueva ubicación (${newDisplayName ?: "nota.nxn"})"
            else -> "Guardada en la nueva ubicación. Android no permitió borrar automáticamente el archivo .nxn anterior."
        }

        RelocateNxnResult(
            success = true,
            oldDeleted = oldDeleted,
            newUriString = newUri.toString(),
            displayName = newDisplayName,
            message = msg
        )
    }
}
