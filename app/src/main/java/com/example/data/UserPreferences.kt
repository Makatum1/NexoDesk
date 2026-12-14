package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.AppThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.nexoDeskDataStore by preferencesDataStore(name = "nexodesk_prefs")

data class UserSettings(
    val themeMode: AppThemeMode = AppThemeMode.LIGHT,
    val preferOdfFormat: Boolean = true,
    val autoSaveEnabled: Boolean = true,
    val authorName: String = "Usuario de NexoDesk",
    val isGridView: Boolean = true,
    val showFormattingMarks: Boolean = false
)

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val PREFER_ODF = booleanPreferencesKey("prefer_odf")
        val AUTO_SAVE = booleanPreferencesKey("auto_save")
        val AUTHOR_NAME = stringPreferencesKey("author_name")
        val IS_GRID_VIEW = booleanPreferencesKey("is_grid_view")
        val SHOW_FORMATTING_MARKS = booleanPreferencesKey("show_formatting_marks")
    }

    val settings: Flow<UserSettings> = context.nexoDeskDataStore.data.map { prefs ->
        val mode = prefs[Keys.THEME_MODE]?.let { raw ->
            runCatching { AppThemeMode.valueOf(raw) }.getOrNull()
        } ?: AppThemeMode.LIGHT
        UserSettings(
            themeMode = mode,
            preferOdfFormat = prefs[Keys.PREFER_ODF] ?: true,
            autoSaveEnabled = prefs[Keys.AUTO_SAVE] ?: true,
            authorName = prefs[Keys.AUTHOR_NAME] ?: "Usuario de NexoDesk",
            isGridView = prefs[Keys.IS_GRID_VIEW] ?: true,
            showFormattingMarks = prefs[Keys.SHOW_FORMATTING_MARKS] ?: false
        )
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.nexoDeskDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setPreferOdfFormat(preferOdf: Boolean) {
        context.nexoDeskDataStore.edit { it[Keys.PREFER_ODF] = preferOdf }
    }

    suspend fun setAutoSaveEnabled(enabled: Boolean) {
        context.nexoDeskDataStore.edit { it[Keys.AUTO_SAVE] = enabled }
    }

    suspend fun setAuthorName(name: String) {
        context.nexoDeskDataStore.edit { it[Keys.AUTHOR_NAME] = name.ifBlank { "Usuario de NexoDesk" } }
    }

    suspend fun setGridView(isGrid: Boolean) {
        context.nexoDeskDataStore.edit { it[Keys.IS_GRID_VIEW] = isGrid }
    }

    suspend fun setShowFormattingMarks(show: Boolean) {
        context.nexoDeskDataStore.edit { it[Keys.SHOW_FORMATTING_MARKS] = show }
    }
}
