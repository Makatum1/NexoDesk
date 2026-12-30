package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.notes.NoteViewMode
import com.example.ui.theme.AppThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.util.UUID

private val Context.nexoDeskDataStore by preferencesDataStore(name = "nexodesk_prefs")

data class SavedSignature(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val strokes: List<List<Pair<Float, Float>>>,
    val colorArgb: Int
)

enum class DocumentViewMode {
    LIST,
    GRID
}

enum class RecentItemKind {
    DOCUMENT,
    NOTE
}

data class RecentDocumentEntry(
    val id: String,
    val kind: RecentItemKind,
    val title: String,
    val moduleName: String? = null,
    val formatExtension: String? = null,
    val folderId: String? = null,
    val openedAt: Long = System.currentTimeMillis()
)

data class UserSettings(
    val themeMode: AppThemeMode = AppThemeMode.LIGHT,
    val preferOdfFormat: Boolean = false,
    val autoSaveEnabled: Boolean = true,
    val authorName: String = "Usuario de NexoDesk",
    val viewMode: DocumentViewMode = DocumentViewMode.LIST,
    val showFormattingMarks: Boolean = false,
    val noteViewMode: NoteViewMode = NoteViewMode.GRID,
    val customFolders: List<String> = emptyList(),
    val savedSignatures: List<SavedSignature> = emptyList(),
    val appLockEnabled: Boolean = false,
    val appLockPinHash: String = "",
    val useBiometricUnlock: Boolean = true,
    val dismissedNoteLocationIds: Set<String> = emptySet(),
    val defaultNotesFolderUri: String? = null,
    val defaultNotesFolderName: String? = null,
    val recentDocuments: List<RecentDocumentEntry> = emptyList(),
    val privateNotesPinHash: String = ""
) {
    val isGridView: Boolean
        get() = viewMode == DocumentViewMode.GRID
}

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val USE_ODF_BY_DEFAULT = booleanPreferencesKey("use_odf_by_default")
        val AUTO_SAVE = booleanPreferencesKey("auto_save")
        val AUTHOR_NAME = stringPreferencesKey("author_name")
        val VIEW_MODE = stringPreferencesKey("view_mode")
        val SHOW_FORMATTING_MARKS = booleanPreferencesKey("show_formatting_marks")
        val NOTE_VIEW_MODE = stringPreferencesKey("note_view_mode")
        val CUSTOM_FOLDERS_JSON = stringPreferencesKey("custom_folders_json")
        val SAVED_SIGNATURES_JSON = stringPreferencesKey("saved_signatures_json")
        val APP_LOCK_ENABLED = booleanPreferencesKey("app_lock_enabled")
        val APP_LOCK_PIN_HASH = stringPreferencesKey("app_lock_pin_hash")
        val USE_BIOMETRIC_UNLOCK = booleanPreferencesKey("use_biometric_unlock")
        val DISMISSED_NOTE_LOC_IDS_JSON = stringPreferencesKey("dismissed_note_loc_ids_json")
        val DEFAULT_NOTES_FOLDER_URI = stringPreferencesKey("default_notes_folder_uri")
        val DEFAULT_NOTES_FOLDER_NAME = stringPreferencesKey("default_notes_folder_name")
        val RECENT_DOCUMENTS_JSON = stringPreferencesKey("recent_documents_json")
        val PRIVATE_NOTES_PIN_HASH = stringPreferencesKey("private_notes_pin_hash")
    }

    val settings: Flow<UserSettings> = context.nexoDeskDataStore.data.map { prefs ->
        val mode = prefs[Keys.THEME_MODE]?.let { raw ->
            runCatching { AppThemeMode.valueOf(raw) }.getOrNull()
        } ?: AppThemeMode.LIGHT
        val viewMode = prefs[Keys.VIEW_MODE]?.let { raw ->
            runCatching { DocumentViewMode.valueOf(raw) }.getOrNull()
        } ?: DocumentViewMode.LIST
        val noteViewMode = prefs[Keys.NOTE_VIEW_MODE]?.let { raw ->
            runCatching { NoteViewMode.valueOf(raw) }.getOrNull()
        } ?: NoteViewMode.GRID
        UserSettings(
            themeMode = mode,
            preferOdfFormat = prefs[Keys.USE_ODF_BY_DEFAULT] ?: false,
            autoSaveEnabled = prefs[Keys.AUTO_SAVE] ?: true,
            authorName = prefs[Keys.AUTHOR_NAME] ?: "Usuario de NexoDesk",
            viewMode = viewMode,
            showFormattingMarks = prefs[Keys.SHOW_FORMATTING_MARKS] ?: false,
            noteViewMode = noteViewMode,
            customFolders = decodeStringList(prefs[Keys.CUSTOM_FOLDERS_JSON]),
            savedSignatures = decodeSignatures(prefs[Keys.SAVED_SIGNATURES_JSON]),
            appLockEnabled = prefs[Keys.APP_LOCK_ENABLED] ?: false,
            appLockPinHash = prefs[Keys.APP_LOCK_PIN_HASH] ?: "",
            useBiometricUnlock = prefs[Keys.USE_BIOMETRIC_UNLOCK] ?: true,
            dismissedNoteLocationIds = decodeStringList(prefs[Keys.DISMISSED_NOTE_LOC_IDS_JSON]).toSet(),
            defaultNotesFolderUri = prefs[Keys.DEFAULT_NOTES_FOLDER_URI]?.takeIf { it.isNotBlank() },
            defaultNotesFolderName = prefs[Keys.DEFAULT_NOTES_FOLDER_NAME]?.takeIf { it.isNotBlank() },
            recentDocuments = decodeRecentDocuments(prefs[Keys.RECENT_DOCUMENTS_JSON]),
            privateNotesPinHash = prefs[Keys.PRIVATE_NOTES_PIN_HASH] ?: ""
        )
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.nexoDeskDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setPreferOdfFormat(preferOdf: Boolean) {
        context.nexoDeskDataStore.edit { it[Keys.USE_ODF_BY_DEFAULT] = preferOdf }
    }

    suspend fun setAutoSaveEnabled(enabled: Boolean) {
        context.nexoDeskDataStore.edit { it[Keys.AUTO_SAVE] = enabled }
    }

    suspend fun setAuthorName(name: String) {
        context.nexoDeskDataStore.edit { it[Keys.AUTHOR_NAME] = name.ifBlank { "Usuario de NexoDesk" } }
    }

    suspend fun setViewMode(mode: DocumentViewMode) {
        context.nexoDeskDataStore.edit { it[Keys.VIEW_MODE] = mode.name }
    }

    suspend fun setGridView(isGrid: Boolean) {
        setViewMode(if (isGrid) DocumentViewMode.GRID else DocumentViewMode.LIST)
    }

    suspend fun setShowFormattingMarks(show: Boolean) {
        context.nexoDeskDataStore.edit { it[Keys.SHOW_FORMATTING_MARKS] = show }
    }

    suspend fun setNoteViewMode(mode: NoteViewMode) {
        context.nexoDeskDataStore.edit { it[Keys.NOTE_VIEW_MODE] = mode.name }
    }

    suspend fun markNoteLocationPromptDismissed(noteId: String) {
        context.nexoDeskDataStore.edit { prefs ->
            val current = decodeStringList(prefs[Keys.DISMISSED_NOTE_LOC_IDS_JSON]).toMutableList()
            if (noteId !in current) {
                current.add(noteId)
                prefs[Keys.DISMISSED_NOTE_LOC_IDS_JSON] = encodeStringList(current)
            }
        }
    }

    suspend fun setDefaultNotesFolder(uri: String?, name: String?) {
        context.nexoDeskDataStore.edit { prefs ->
            if (uri.isNullOrBlank()) {
                prefs.remove(Keys.DEFAULT_NOTES_FOLDER_URI)
                prefs.remove(Keys.DEFAULT_NOTES_FOLDER_NAME)
            } else {
                prefs[Keys.DEFAULT_NOTES_FOLDER_URI] = uri
                prefs[Keys.DEFAULT_NOTES_FOLDER_NAME] = name?.takeIf { it.isNotBlank() } ?: "Carpeta seleccionada"
            }
        }
    }

    suspend fun recordRecentDocument(entry: RecentDocumentEntry) {
        context.nexoDeskDataStore.edit { prefs ->
            val current = decodeRecentDocuments(prefs[Keys.RECENT_DOCUMENTS_JSON]).toMutableList()
            current.removeAll { it.id == entry.id && it.kind == entry.kind }
            current.add(0, entry)
            prefs[Keys.RECENT_DOCUMENTS_JSON] = encodeRecentDocuments(current.take(MAX_RECENT_DOCUMENTS))
        }
    }

    suspend fun setPrivateNotesPin(pin: String) {
        val clean = pin.trim()
        require(clean.length >= 4) { "El PIN debe tener al menos 4 dígitos." }
        context.nexoDeskDataStore.edit { prefs ->
            prefs[Keys.PRIVATE_NOTES_PIN_HASH] = hashPin(clean)
        }
    }

    suspend fun removeRecentDocument(id: String, kind: RecentItemKind) {
        context.nexoDeskDataStore.edit { prefs ->
            val current = decodeRecentDocuments(prefs[Keys.RECENT_DOCUMENTS_JSON])
                .filterNot { it.id == id && it.kind == kind }
            prefs[Keys.RECENT_DOCUMENTS_JSON] = encodeRecentDocuments(current)
        }
    }

    suspend fun addCustomFolder(folderName: String) {
        val clean = folderName.trim()
        if (clean.isEmpty()) return
        context.nexoDeskDataStore.edit { prefs ->
            val current = decodeStringList(prefs[Keys.CUSTOM_FOLDERS_JSON]).toMutableList()
            if (current.none { it.equals(clean, ignoreCase = true) }) {
                current.add(clean)
                prefs[Keys.CUSTOM_FOLDERS_JSON] = encodeStringList(current)
            }
        }
    }

    suspend fun removeCustomFolder(folderName: String) {
        context.nexoDeskDataStore.edit { prefs ->
            val updated = decodeStringList(prefs[Keys.CUSTOM_FOLDERS_JSON])
                .filterNot { it.equals(folderName, ignoreCase = true) }
            prefs[Keys.CUSTOM_FOLDERS_JSON] = encodeStringList(updated)
        }
    }

    suspend fun saveSignature(signature: SavedSignature) {
        context.nexoDeskDataStore.edit { prefs ->
            val list = decodeSignatures(prefs[Keys.SAVED_SIGNATURES_JSON]).toMutableList()
            list.removeAll { it.id == signature.id }
            list.add(0, signature)
            prefs[Keys.SAVED_SIGNATURES_JSON] = encodeSignatures(list.take(6))
        }
    }

    suspend fun deleteSignature(signatureId: String) {
        context.nexoDeskDataStore.edit { prefs ->
            val list = decodeSignatures(prefs[Keys.SAVED_SIGNATURES_JSON])
                .filterNot { it.id == signatureId }
            prefs[Keys.SAVED_SIGNATURES_JSON] = encodeSignatures(list)
        }
    }

    suspend fun configureAppLock(enabled: Boolean, newPin: String?, useBiometric: Boolean) {
        context.nexoDeskDataStore.edit { prefs ->
            prefs[Keys.APP_LOCK_ENABLED] = enabled
            prefs[Keys.USE_BIOMETRIC_UNLOCK] = useBiometric
            if (!newPin.isNullOrBlank()) {
                prefs[Keys.APP_LOCK_PIN_HASH] = hashPin(newPin.trim())
            } else if (!enabled) {
                prefs[Keys.APP_LOCK_PIN_HASH] = ""
            }
        }
    }

    companion object {
        fun hashPin(pin: String): String {
            val digest = MessageDigest.getInstance("SHA-256")
                .digest(("nexodesk_lock_v1:${pin.trim()}").toByteArray(Charsets.UTF_8))
            return digest.joinToString("") { "%02x".format(it) }
        }

        fun verifyPin(pin: String, storedHash: String): Boolean {
            if (storedHash.isBlank()) return false
            return hashPin(pin) == storedHash
        }

        private fun encodeStringList(items: List<String>): String {
            val arr = JSONArray()
            items.forEach { arr.put(it) }
            return arr.toString()
        }

        private fun decodeStringList(raw: String?): List<String> {
            if (raw.isNullOrBlank()) return emptyList()
            return runCatching {
                val arr = JSONArray(raw)
                (0 until arr.length()).mapNotNull { arr.optString(it).takeIf { s -> s.isNotBlank() } }
            }.getOrDefault(emptyList())
        }

        private fun encodeSignatures(items: List<SavedSignature>): String {
            val arr = JSONArray()
            items.forEach { sig ->
                val strokesArr = JSONArray()
                sig.strokes.forEach { stroke ->
                    val ptsArr = JSONArray()
                    stroke.forEach { (x, y) ->
                        ptsArr.put(JSONArray().put(x.toDouble()).put(y.toDouble()))
                    }
                    strokesArr.put(ptsArr)
                }
                arr.put(
                    JSONObject()
                        .put("id", sig.id)
                        .put("name", sig.name)
                        .put("colorArgb", sig.colorArgb)
                        .put("strokes", strokesArr)
                )
            }
            return arr.toString()
        }

        private fun decodeSignatures(raw: String?): List<SavedSignature> {
            if (raw.isNullOrBlank()) return emptyList()
            return runCatching {
                val arr = JSONArray(raw)
                val out = mutableListOf<SavedSignature>()
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val strokesArr = obj.optJSONArray("strokes") ?: continue
                    val strokes = mutableListOf<List<Pair<Float, Float>>>()
                    for (s in 0 until strokesArr.length()) {
                        val ptsArr = strokesArr.optJSONArray(s) ?: continue
                        val pts = mutableListOf<Pair<Float, Float>>()
                        for (p in 0 until ptsArr.length()) {
                            val pt = ptsArr.optJSONArray(p) ?: continue
                            pts.add(pt.optDouble(0, 0.0).toFloat() to pt.optDouble(1, 0.0).toFloat())
                        }
                        if (pts.size >= 2) strokes.add(pts)
                    }
                    if (strokes.isNotEmpty()) {
                        out.add(
                            SavedSignature(
                                id = obj.optString("id"),
                                name = obj.optString("name", "Firma"),
                                strokes = strokes,
                                colorArgb = obj.optInt("colorArgb", android.graphics.Color.BLACK)
                            )
                        )
                    }
                }
                out
            }.getOrDefault(emptyList())
        }

        private const val MAX_RECENT_DOCUMENTS = 3

        private fun encodeRecentDocuments(items: List<RecentDocumentEntry>): String {
            val arr = JSONArray()
            items.take(MAX_RECENT_DOCUMENTS).forEach { item ->
                arr.put(
                    JSONObject()
                        .put("id", item.id)
                        .put("kind", item.kind.name)
                        .put("title", item.title)
                        .put("moduleName", item.moduleName ?: "")
                        .put("formatExtension", item.formatExtension ?: "")
                        .put("folderId", item.folderId ?: "")
                        .put("openedAt", item.openedAt)
                )
            }
            return arr.toString()
        }

        private fun decodeRecentDocuments(raw: String?): List<RecentDocumentEntry> {
            if (raw.isNullOrBlank()) return emptyList()
            return runCatching {
                val arr = JSONArray(raw)
                val out = mutableListOf<RecentDocumentEntry>()
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id").takeIf { it.isNotBlank() } ?: continue
                    val kind = runCatching { RecentItemKind.valueOf(obj.optString("kind")) }
                        .getOrNull() ?: continue
                    out.add(
                        RecentDocumentEntry(
                            id = id,
                            kind = kind,
                            title = obj.optString("title", "Sin título").ifBlank { "Sin título" },
                            moduleName = obj.optString("moduleName", "").takeIf { it.isNotBlank() },
                            formatExtension = obj.optString("formatExtension", "").takeIf { it.isNotBlank() },
                            folderId = obj.optString("folderId", "").takeIf { it.isNotBlank() },
                            openedAt = obj.optLong("openedAt", 0L)
                        )
                    )
                }
                out.take(MAX_RECENT_DOCUMENTS)
            }.getOrDefault(emptyList())
        }
    }
}
