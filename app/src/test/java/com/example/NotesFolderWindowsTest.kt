package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.NexoDeskDatabase
import com.example.data.notes.NotesRepository
import com.example.model.notes.NoteFolder
import com.example.model.notes.NoteModel
import com.example.model.notes.NoteSection
import com.example.model.notes.NoteViewMode
import com.example.model.notes.NotesFilterRules
import com.example.ui.notes.NotesScreen
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.NexoDeskTheme
import com.example.viewmodel.NotesUiState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NotesFolderWindowsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
    }

    @Test
    fun `root view excludes folder notes even when pinned and keeps unlocated coherent`() {
        val folder = NoteFolder(id = "fld-1", name = "prueba")
        val rootPinned = NoteModel(id = "r-pin", title = "Anclada raíz", body = "A", isPinned = true, folderId = null)
        val rootNormal = NoteModel(id = "r-norm", title = "Suelta raíz", body = "B", isPinned = false, folderId = null)
        val folderPinned = NoteModel(id = "f-pin", title = "Anclada carpeta", body = "C", isPinned = true, folderId = folder.id)
        val folderNormal = NoteModel(id = "f-norm", title = "Normal carpeta", body = "D", isPinned = false, folderId = folder.id)

        val all = listOf(rootPinned, rootNormal, folderPinned, folderNormal)

        // Raíz normal: solo notas sueltas
        val rootVisible = NotesFilterRules.computeVisibleNotes(
            allNotes = all,
            folders = listOf(folder),
            labels = emptyList(),
            section = NoteSection.ACTIVE,
            selectedFolderId = null
        )
        assertEquals(setOf("r-pin", "r-norm"), rootVisible.map { it.id }.toSet())

        // Sin ubicar: solo notas sueltas sin carpeta
        val unlocatedVisible = NotesFilterRules.computeVisibleNotes(
            allNotes = all,
            folders = listOf(folder),
            labels = emptyList(),
            section = NoteSection.ACTIVE,
            onlyUnlocated = true
        )
        assertEquals(setOf("r-pin", "r-norm"), unlocatedVisible.map { it.id }.toSet())

        // Dentro de carpeta: solo las de esa carpeta, ancladas primero
        val inFolderVisible = NotesFilterRules.computeVisibleNotes(
            allNotes = all,
            folders = listOf(folder),
            labels = emptyList(),
            section = NoteSection.ACTIVE,
            selectedFolderId = folder.id
        )
        assertEquals(listOf("f-pin", "f-norm"), inFolderVisible.map { it.id })
    }

    @Test
    fun `delete folder supports both moving notes to root and deleting all`() = runTest {
        val db = Room.inMemoryDatabaseBuilder(context, NexoDeskDatabase::class.java)
            .allowMainThreadQueries().build()
        try {
            val repo = NotesRepository(context, db.notesDao())
            val f1 = repo.createFolder("Carpeta A")
            val f2 = repo.createFolder("Carpeta B")
            repo.saveNote(NoteModel(id = "n-a", title = "Nota A", body = "1", folderId = f1.id))
            repo.saveNote(NoteModel(id = "n-b", title = "Nota B", body = "2", folderId = f2.id))

            // Opción 1: mover a raíz
            repo.deleteFolder(f1.id, moveNotesToRoot = true)
            val after1 = repo.notesFlow.first().associateBy { it.id }
            assertTrue("n-a" in after1)
            assertNull(after1["n-a"]?.folderId)

            // Opción 2: eliminar todo
            repo.deleteFolder(f2.id, moveNotesToRoot = false)
            val after2 = repo.notesFlow.first().associateBy { it.id }
            assertFalse("n-b" in after2)
        } finally {
            db.close()
        }
    }

    @Test
    fun `root notes screen renders order pinned then folders then unpinned and long press opens folder sheet without entering`() {
        val folder = NoteFolder(id = "fld-p", name = "prueba")
        val rootPinned = NoteModel(id = "n-pin", title = "Anclada", body = "Top", isPinned = true, folderId = null)
        val rootUnpinned = NoteModel(id = "n-unpin", title = "Sin carpeta", body = "Bottom", isPinned = false, folderId = null)

        var enteredFolderId: String? = null

        composeRule.setContent {
            NexoDeskTheme(themeMode = AppThemeMode.LIGHT) {
                NotesScreen(
                    uiState = NotesUiState(
                        visibleNotes = listOf(rootPinned, rootUnpinned),
                        allFolders = listOf(folder),
                        folderNoteCounts = mapOf(folder.id to 2),
                        viewMode = NoteViewMode.GRID
                    ),
                    isDarkTheme = false,
                    onBack = {},
                    onSectionChange = {},
                    onFolderFilterChange = { enteredFolderId = it },
                    onLabelFilterChange = {},
                    onOnlyUnlocatedChange = {},
                    onSearchQueryChange = {},
                    onToggleViewMode = {},
                    onSaveNote = { _, _, _, _, _, _ -> },
                    onTogglePin = {},
                    onToggleArchive = {},
                    onTrashNote = {},
                    onRestoreNote = {},
                    onDeleteNotePermanently = {},
                    onEmptyTrash = {},
                    onCreateFolder = {},
                    onRenameFolder = { _, _ -> },
                    onDeleteFolder = { _, _ -> },
                    onCreateLabel = {},
                    onRenameLabel = { _, _ -> },
                    onDeleteLabel = {}
                )
            }
        }

        // Orden de bloques: Ancladas -> Carpetas -> Otras notas
        val yPinned = composeRule.onNodeWithTag("notes_section_hdr_ancladas").fetchSemanticsNode().boundsInRoot.top
        val yFolders = composeRule.onNodeWithTag("notes_section_hdr_carpetas").fetchSemanticsNode().boundsInRoot.top
        assertTrue(yPinned < yFolders)

        // Long-press en carpeta abre ModalBottomSheet sin entrar
        composeRule.onNodeWithTag("notes_grid_view").performScrollToNode(hasTestTag("notes_folder_item_fld-p"))
        composeRule.onNodeWithTag("notes_folder_item_fld-p").performTouchInput { longClick() }
        composeRule.waitForIdle()
        assertNull(enteredFolderId)
        composeRule.onNodeWithTag("folder_ctx_rename").assertExists()
        composeRule.onNodeWithTag("folder_ctx_delete").assertExists()

        // Abrir desde el sheet sí entra
        composeRule.onNodeWithTag("folder_ctx_open").performClick()
        assertEquals("fld-p", enteredFolderId)

        // El bloque "Otras notas" está debajo de las carpetas al hacer scroll
        composeRule.onNodeWithTag("notes_grid_view").performScrollToNode(hasTestTag("notes_section_hdr_otras notas"))
        composeRule.onNodeWithTag("notes_section_hdr_otras notas").assertIsDisplayed()
    }

    @Test
    fun `inside folder top bar displays full folder name and breadcrumb cleanly`() {
        val folder = NoteFolder(id = "fld-p", name = "prueba")
        composeRule.setContent {
            NexoDeskTheme(themeMode = AppThemeMode.LIGHT) {
                NotesScreen(
                    uiState = NotesUiState(
                        visibleNotes = emptyList(),
                        allFolders = listOf(folder),
                        selectedFolderId = folder.id,
                        viewMode = NoteViewMode.LIST
                    ),
                    isDarkTheme = false,
                    onBack = {},
                    onSectionChange = {},
                    onFolderFilterChange = {},
                    onLabelFilterChange = {},
                    onOnlyUnlocatedChange = {},
                    onSearchQueryChange = {},
                    onToggleViewMode = {},
                    onSaveNote = { _, _, _, _, _, _ -> },
                    onTogglePin = {},
                    onToggleArchive = {},
                    onTrashNote = {},
                    onRestoreNote = {},
                    onDeleteNotePermanently = {},
                    onEmptyTrash = {},
                    onCreateFolder = {},
                    onRenameFolder = { _, _ -> },
                    onDeleteFolder = { _, _ -> },
                    onCreateLabel = {},
                    onRenameLabel = { _, _ -> },
                    onDeleteLabel = {}
                )
            }
        }

        composeRule.onNodeWithText("Notas Nexo / prueba").assertIsDisplayed()
        composeRule.onNodeWithTag("notes_folder_breadcrumb").assertIsDisplayed()
    }
}
