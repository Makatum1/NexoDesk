package com.example.engine.notes

import android.content.Context
import android.net.Uri
import com.example.data.notes.NoteEntity
import com.example.data.notes.NoteFolderEntity
import com.example.data.notes.NoteLabelEntity
import com.example.data.notes.NotesDao
import com.example.model.notes.NoteAttachment
import com.example.model.notes.NoteAttachmentKind
import com.example.model.notes.NoteBackgroundOption
import com.example.model.notes.NoteColorOption
import com.example.model.notes.NoteModel
import com.example.model.notes.NoteType
import com.example.model.notes.NotesJsonSerializer
import com.example.notes.NoteReminderScheduler
import com.example.notes.widgets.NexoNotesWidgetContract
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

data class NotesBackupImportSummary(
    val importedFolders: Int,
    val importedLabels: Int,
    val addedNotes: Int,
    val updatedNewerNotes: Int,
    val keptExistingNotes: Int
)

/**
 * Motor de copia de seguridad en un único archivo `.nxbackup` para Notas Nexo.
 * Incluye TODAS las notas (activas, archivadas, papelera), carpetas, etiquetas y adjuntos binarios.
 * Al importar, combina limpio por fecha de modificación más reciente sin borrar notas existentes.
 */
object NotesBackupEngine {

    const val MIME_NXBACKUP = "application/octet-stream"
    const val EXTENSION_NXBACKUP = "nxbackup"

    suspend fun exportBackupToUri(
        context: Context,
        dao: NotesDao,
        targetUri: Uri,
        password: String? = null
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val notes = dao.getAllNotesSnapshot().map { it.toModel() }
            val folders = dao.getAllFoldersSnapshot().map { it.toModel() }
            val labels = dao.getAllLabelsSnapshot().map { it.toModel() }
            val bytes = buildBackupBytes(notes, folders, labels, password)
            val stream = context.contentResolver.openOutputStream(targetUri, "wt")
                ?: context.contentResolver.openOutputStream(targetUri)
                ?: error("No se pudo abrir el archivo destino para guardar la copia.")
            stream.use { out ->
                out.write(bytes)
                out.flush()
            }
            notes.size
        }
    }

    fun buildBackupBytes(
        notes: List<NoteModel>,
        folders: List<com.example.model.notes.NoteFolder>,
        labels: List<com.example.model.notes.NoteLabel>,
        password: String? = null
    ): ByteArray {
        val baos = ByteArrayOutputStream()
        ZipOutputStream(BufferedOutputStream(baos)).use { zos ->
            val foldersArr = JSONArray().apply {
                folders.forEach { f ->
                    put(
                        JSONObject().apply {
                            put("id", f.id)
                            put("name", f.name)
                            put("manualOrder", f.manualOrder)
                            put("createdAt", f.createdAt)
                            put("updatedAt", f.updatedAt)
                        }
                    )
                }
            }
            val labelsArr = JSONArray().apply {
                labels.forEach { l ->
                    put(
                        JSONObject().apply {
                            put("id", l.id)
                            put("name", l.name)
                            put("createdAt", l.createdAt)
                        }
                    )
                }
            }
            val notesArr = JSONArray()
            notes.forEach { note ->
                val attEntries = JSONArray()
                note.attachments.forEachIndexed { idx, att ->
                    val srcFile = File(att.localPath)
                    val safeName = att.displayName.ifBlank { srcFile.name }.ifBlank { "adj_$idx" }
                        .replace(Regex("[^a-zA-Z0-9._-]"), "_")
                    val zipEntry = "attachments/${note.id}/${idx}_$safeName"
                    if (srcFile.exists() && srcFile.isFile) {
                        zos.putNextEntry(ZipEntry(zipEntry))
                        FileInputStream(srcFile).use { fis -> fis.copyTo(zos) }
                        zos.closeEntry()
                    }
                    attEntries.put(
                        JSONObject().apply {
                            put("id", att.id)
                            put("kind", att.kind.name)
                            put("zipEntry", if (srcFile.exists()) zipEntry else "")
                            put("displayName", att.displayName.ifBlank { safeName })
                            put("mimeType", att.mimeType)
                            put("durationMs", att.durationMs)
                            put("orderIndex", idx)
                        }
                    )
                }

                notesArr.put(
                    JSONObject().apply {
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
                        put("isPinned", note.isPinned)
                        put("isArchived", note.isArchived)
                        put("isTrashed", note.isTrashed)
                        put("trashedAt", note.trashedAt ?: JSONObject.NULL)
                        put("manualOrder", note.manualOrder)
                        put("hiddenFromPreview", note.hiddenFromPreview)
                        put("isPinnedInPreview", note.isPinnedInPreview)
                        put("previewManualOrder", note.previewManualOrder)
                        put("savedFileUri", note.savedFileUri ?: JSONObject.NULL)
                        put("savedDisplayName", note.savedDisplayName ?: JSONObject.NULL)
                        put("reminderJson", NotesJsonSerializer.encodeReminder(note.reminder))
                        put("createdAt", note.createdAt)
                        put("updatedAt", note.updatedAt)
                        put("lastOpenedAt", note.lastOpenedAt)
                        put("attachments", attEntries)
                    }
                )
            }

            val root = JSONObject().apply {
                put("backupVersion", 1)
                put("exportedAt", System.currentTimeMillis())
                put("folders", foldersArr)
                put("labels", labelsArr)
                put("notes", notesArr)
            }
            zos.putNextEntry(ZipEntry("backup_manifest.json"))
            zos.write(root.toString(2).toByteArray(Charsets.UTF_8))
            zos.closeEntry()
        }
        val plainZip = baos.toByteArray()
        return if (!password.isNullOrEmpty()) {
            NexoNotesCrypto.encrypt(plainZip, password)
        } else {
            plainZip
        }
    }

    suspend fun importBackupFromUri(
        context: Context,
        dao: NotesDao,
        sourceUri: Uri,
        password: String? = null
    ): Result<NotesBackupImportSummary> = withContext(Dispatchers.IO) {
        runCatching {
            val stream = context.contentResolver.openInputStream(sourceUri)
                ?: error("No se pudo leer el archivo de copia de seguridad.")
            val bytes = stream.use { it.readBytes() }
            importBackupBytes(context, dao, bytes, password).getOrThrow()
        }
    }

    suspend fun importBackupBytes(
        context: Context,
        dao: NotesDao,
        bytes: ByteArray,
        password: String? = null
    ): Result<NotesBackupImportSummary> = withContext(Dispatchers.IO) {
        runCatching {
            val zipBytes = if (NexoNotesCrypto.isEncryptedPayload(bytes)) {
                NexoNotesCrypto.decrypt(bytes, password)
            } else {
                bytes
            }
            var manifestText: String? = null
            val binaries = mutableMapOf<String, ByteArray>()

            ZipInputStream(BufferedInputStream(zipBytes.inputStream())).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    val safeName = NexoNotesCrypto.validateSafeZipEntryName(
                        entryName = entry.name,
                        allowedSingleFiles = setOf("backup_manifest.json"),
                        allowedDirPrefix = "attachments/"
                    )
                    if (!entry.isDirectory) {
                        val payload = zis.readBytes()
                        if (safeName == "backup_manifest.json") {
                            manifestText = payload.toString(Charsets.UTF_8)
                        } else if (safeName.startsWith("attachments/")) {
                            binaries[safeName] = payload
                        }
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }

            val jsonRaw = manifestText ?: error("El archivo no es una copia de seguridad válida de Nexo Notas.")
            val root = JSONObject(jsonRaw)

            // 1. Combinar carpetas sin duplicar ni borrar las existentes
            val existingFolders = dao.getAllFoldersSnapshot().toMutableList()
            val folderIdMap = mutableMapOf<String, String>()
            var addedFolders = 0
            val foldersArr = root.optJSONArray("folders") ?: JSONArray()
            for (i in 0 until foldersArr.length()) {
                val obj = foldersArr.optJSONObject(i) ?: continue
                val origId = obj.optString("id").ifBlank { UUID.randomUUID().toString() }
                val name = obj.optString("name", "").trim()
                if (name.isEmpty()) continue
                val match = existingFolders.firstOrNull {
                    it.id == origId || it.name.equals(name, ignoreCase = true)
                }
                if (match != null) {
                    folderIdMap[origId] = match.id
                } else {
                    val fEntity = NoteFolderEntity(
                        id = origId,
                        name = name,
                        manualOrder = obj.optInt("manualOrder", existingFolders.size),
                        createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                        updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
                    )
                    dao.upsertFolder(fEntity)
                    existingFolders += fEntity
                    folderIdMap[origId] = origId
                    addedFolders++
                }
            }

            // 2. Combinar etiquetas sin duplicar ni borrar las existentes
            val existingLabels = dao.getAllLabelsSnapshot().toMutableList()
            val labelIdMap = mutableMapOf<String, String>()
            var addedLabels = 0
            val labelsArr = root.optJSONArray("labels") ?: JSONArray()
            for (i in 0 until labelsArr.length()) {
                val obj = labelsArr.optJSONObject(i) ?: continue
                val origId = obj.optString("id").ifBlank { UUID.randomUUID().toString() }
                val name = obj.optString("name", "").trim()
                if (name.isEmpty()) continue
                val match = existingLabels.firstOrNull {
                    it.id == origId || it.name.equals(name, ignoreCase = true)
                }
                if (match != null) {
                    labelIdMap[origId] = match.id
                } else {
                    val lEntity = NoteLabelEntity(
                        id = origId,
                        name = name,
                        createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                    )
                    dao.upsertLabel(lEntity)
                    existingLabels += lEntity
                    labelIdMap[origId] = origId
                    addedLabels++
                }
            }

            // 3. Combinar notas por updatedAt más reciente sin borrar ninguna existente
            val existingById = dao.getAllNotesSnapshot().associateBy { it.id }
            val notesArr = root.optJSONArray("notes") ?: JSONArray()
            var addedNotes = 0
            var updatedNewer = 0
            var keptExisting = 0

            for (i in 0 until notesArr.length()) {
                val obj = notesArr.optJSONObject(i) ?: continue
                val noteId = obj.optString("id").ifBlank { UUID.randomUUID().toString() }
                val incomingUpdatedAt = obj.optLong("updatedAt", 0L)
                val existing = existingById[noteId]

                if (existing != null && incomingUpdatedAt <= existing.updatedAt) {
                    keptExisting++
                    continue
                }

                // Extraer adjuntos binarios a NexoNotesMedia/<noteId>/
                val mediaDir = File(context.filesDir, "NexoNotesMedia/$noteId").apply { mkdirs() }
                val attArr = obj.optJSONArray("attachments") ?: JSONArray()
                val restoredAtts = mutableListOf<NoteAttachment>()
                for (aIdx in 0 until attArr.length()) {
                    val aObj = attArr.optJSONObject(aIdx) ?: continue
                    val kind = runCatching { NoteAttachmentKind.valueOf(aObj.optString("kind")) }
                        .getOrNull() ?: continue
                    val zipEntry = aObj.optString("zipEntry", "")
                    val displayName = aObj.optString("displayName", "adj_$aIdx")
                    val bin = binaries[zipEntry]
                    if (bin != null) {
                        val safeName = displayName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
                        val dst = File(mediaDir, "${aIdx}_$safeName")
                        FileOutputStream(dst).use { it.write(bin) }
                        restoredAtts += NoteAttachment(
                            id = aObj.optString("id").ifBlank { UUID.randomUUID().toString() },
                            kind = kind,
                            localPath = dst.absolutePath,
                            displayName = displayName,
                            mimeType = aObj.optString("mimeType", "application/octet-stream"),
                            durationMs = aObj.optLong("durationMs", 0L),
                            orderIndex = aObj.optInt("orderIndex", aIdx)
                        )
                    }
                }

                val origFolderId = obj.opt("folderId")?.takeIf { it != JSONObject.NULL }?.toString()?.ifBlank { null }
                val mappedFolderId = origFolderId?.let { folderIdMap[it] ?: it }
                val origLabelIds = NotesJsonSerializer.decodeStringList(obj.optJSONArray("labelIds")?.toString() ?: "[]")
                val mappedLabelIds = origLabelIds.mapNotNull { labelIdMap[it] ?: it }.distinct()

                // Conservar URI original solo si sigue accesible en este dispositivo; si no, queda en "Sin ubicar"
                val rawSavedUri = obj.opt("savedFileUri")?.takeIf { it != JSONObject.NULL }?.toString()?.ifBlank { null }
                val usableUri = rawSavedUri?.takeIf { uriStr ->
                    runCatching {
                        val u = Uri.parse(uriStr)
                        if (u.scheme == "file") {
                            u.path?.let { p -> File(p).exists() } ?: false
                        } else {
                            context.contentResolver.openInputStream(u)?.use { true } ?: false
                        }
                    }.getOrDefault(false)
                }

                val model = NoteModel(
                    id = noteId,
                    title = obj.optString("title", ""),
                    body = obj.optString("body", ""),
                    type = runCatching { NoteType.valueOf(obj.optString("type")) }.getOrDefault(NoteType.TEXT),
                    checklist = NotesJsonSerializer.decodeChecklist(obj.optJSONArray("checklist")?.toString() ?: "[]"),
                    attachments = restoredAtts,
                    textSpans = NotesJsonSerializer.decodeSpans(obj.optJSONArray("textSpans")?.toString() ?: "[]"),
                    color = NoteColorOption.fromNameOrDefault(obj.optString("color")),
                    background = NoteBackgroundOption.fromNameOrDefault(obj.optString("background")),
                    labelIds = mappedLabelIds,
                    folderId = mappedFolderId,
                    isPinned = obj.optBoolean("isPinned", false),
                    isArchived = obj.optBoolean("isArchived", false),
                    isTrashed = obj.optBoolean("isTrashed", false),
                    trashedAt = if (obj.has("trashedAt") && obj.opt("trashedAt") != JSONObject.NULL) {
                        obj.optLong("trashedAt")
                    } else null,
                    manualOrder = obj.optInt("manualOrder", 0),
                    hiddenFromPreview = obj.optBoolean("hiddenFromPreview", false),
                    isPinnedInPreview = obj.optBoolean("isPinnedInPreview", false),
                    previewManualOrder = obj.optInt("previewManualOrder", 0),
                    savedFileUri = usableUri,
                    savedDisplayName = if (usableUri != null) {
                        obj.opt("savedDisplayName")?.takeIf { it != JSONObject.NULL }?.toString()
                    } else null,
                    reminder = NotesJsonSerializer.decodeReminder(obj.optString("reminderJson", "")),
                    createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                    updatedAt = incomingUpdatedAt.coerceAtLeast(System.currentTimeMillis()),
                    lastOpenedAt = obj.optLong("lastOpenedAt", 0L)
                )

                dao.upsertNote(NoteEntity.fromModel(model))
                runCatching {
                    if (!model.isTrashed && model.reminder?.enabled == true) {
                        NoteReminderScheduler.scheduleNoteReminder(context, model)
                    }
                }
                if (existing == null) addedNotes++ else updatedNewer++
            }

            runCatching { NexoNotesWidgetContract.notifyAllWidgetsChanged(context) }

            NotesBackupImportSummary(
                importedFolders = addedFolders,
                importedLabels = addedLabels,
                addedNotes = addedNotes,
                updatedNewerNotes = updatedNewer,
                keptExistingNotes = keptExisting
            )
        }
    }
}
