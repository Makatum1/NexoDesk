package com.example

import android.content.Context
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.DocumentEntity
import com.example.data.DocumentViewMode
import com.example.data.NexoDeskDatabase
import com.example.data.UserSettings
import com.example.data.notes.NotesRepository
import com.example.model.notes.NoteAttachment
import com.example.model.notes.NoteAttachmentKind
import com.example.model.notes.NoteColorOption
import com.example.model.notes.NoteModel
import com.example.ui.browser.DocumentBrowserScreen
import com.example.ui.notes.NotesScreen
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.NexoDeskTheme
import com.example.viewmodel.BrowserUiState
import com.example.viewmodel.DocumentBrowserListRules
import com.example.viewmodel.DocumentFilter
import com.example.viewmodel.DocumentSortOrder
import com.example.viewmodel.NotesUiState
import com.example.viewmodel.PreviewHomeItem
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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
class NotesPhase2Test {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
    }

    private fun makeDoc(
        id: String,
        title: String = "Doc $id",
        pinned: Boolean = false,
        pinOrder: Int = 0,
        lastModified: Long = 1000L
    ) = DocumentEntity(
        id = id,
        title = title,
        fileName = "$title.docx",
        filePath = "/tmp/$id.docx",
        formatExtension = "docx",
        moduleName = "WRITER",
        sizeBytes = 1024L,
        lastModified = lastModified,
        isPinnedInPreview = pinned,
        previewManualOrder = pinOrder,
        lastOpenedAt = lastModified
    )

    private fun makeNote(
        id: String,
        title: String = "Nota $id",
        body: String = "Contenido $id",
        pinnedPreview: Boolean = false,
        previewOrder: Int = 0,
        updatedAt: Long = 1000L
    ) = NoteModel(
        id = id,
        title = title,
        body = body,
        isPinnedInPreview = pinnedPreview,
        previewManualOrder = previewOrder,
        updatedAt = updatedAt,
        lastOpenedAt = updatedAt
    )

    @Test
    fun `unified preview puts pinned docs and notes first and excludes them from 10 recents cap`() {
        val docs = (1..8).map { idx ->
            makeDoc(
                id = "d$idx",
                pinned = idx <= 2,
                pinOrder = if (idx == 2) 0 else if (idx == 1) 2 else 0,
                lastModified = 10_000L + idx
            )
        }
        val notes = (1..8).map { idx ->
            makeNote(
                id = "n$idx",
                pinnedPreview = idx == 1,
                previewOrder = 1,
                updatedAt = 20_000L + idx
            )
        } + NoteModel(id = "empty_draft", title = "", body = "")

        val unified = DocumentBrowserListRules.computeUnifiedPreviewSections(
            allDocs = docs,
            allNotes = notes,
            folders = emptyList(),
            labels = emptyList(),
            query = "",
            sort = DocumentSortOrder.MODIFIED_DESC
        )

        // 2 documentos anclados + 1 nota anclada ordenados por previewManualOrder: d2 (0), n1 (1), d1 (2)
        assertEquals(listOf("doc_d2", "note_n1", "doc_d1"), unified.pinnedItems.map { it.stableKey })

        // Recientes son exactamente 10 (y NO incluyen ninguno de los 3 anclados ni la nota vacía)
        assertEquals(10, unified.recentItems.size)
        val recentKeys = unified.recentItems.map { it.stableKey }.toSet()
        assertFalse("doc_d2" in recentKeys)
        assertFalse("note_n1" in recentKeys)
        assertFalse("doc_d1" in recentKeys)
        assertFalse("note_empty_draft" in recentKeys)
        // Las 7 notas restantes (20008..20002) van primero al tener mayor actividad que los 6 docs
        assertTrue(unified.recentItems.first() is PreviewHomeItem.NoteItem)
    }

    @Test
    fun `remove note from preview keeps note in repository and duplicate clears savedFileUri`() = runTest {
        val db = Room.inMemoryDatabaseBuilder(context, NexoDeskDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = NotesRepository(context, db.notesDao())
            val srcMedia = File(context.filesDir, "NexoNotesMedia/src_dup").apply { mkdirs() }
            val photoFile = File(srcMedia, "foto.jpg").apply { writeText("imgdata") }

            val original = repo.saveNote(
                NoteModel(
                    id = "orig-note",
                    title = "Original",
                    body = "Texto",
                    savedFileUri = "content://com.android.externalstorage/doc/orig.nxn",
                    savedDisplayName = "Original.nxn",
                    attachments = listOf(
                        NoteAttachment(
                            id = "att1",
                            kind = NoteAttachmentKind.PHOTO,
                            localPath = photoFile.absolutePath,
                            displayName = "foto.jpg"
                        )
                    )
                )
            )

            repo.removeFromPreview(original.id)
            val afterHide = repo.notesFlow.first().first { it.id == original.id }
            assertTrue(afterHide.hiddenFromPreview)
            assertFalse(afterHide.isTrashed)

            val copies = repo.duplicateNotes(setOf(original.id))
            assertEquals(1, copies.size)
            val copy = copies.first()
            assertEquals("Original (copia)", copy.title)
            assertNull(copy.savedFileUri)
            assertTrue(copy.isUnlocated)
            assertTrue(File(copy.attachments.first().localPath).exists())
            assertTrue(copy.attachments.first().localPath != photoFile.absolutePath)
        } finally {
            db.close()
        }
    }

    @Test
    fun `vista previa renders pinned and recent sections and note long press menu matches contract`() {
        val pinnedDoc = makeDoc("pdoc", title = "Contrato PDF", pinned = true, pinOrder = 0)
        val recentNote = makeNote("rnote", title = "Idea rápida", body = "Apunte", pinnedPreview = false)
        val preview = DocumentBrowserListRules.computeUnifiedPreviewSections(
            allDocs = listOf(pinnedDoc),
            allNotes = listOf(recentNote),
            folders = emptyList(),
            labels = emptyList(),
            query = "",
            sort = DocumentSortOrder.MODIFIED_DESC
        )

        composeRule.setContent {
            NexoDeskTheme(themeMode = AppThemeMode.LIGHT) {
                DocumentBrowserScreen(
                    uiState = BrowserUiState(
                        documents = listOf(pinnedDoc),
                        previewData = preview,
                        filter = DocumentFilter.ALL,
                        settings = UserSettings(viewMode = DocumentViewMode.GRID)
                    ),
                    onSearchChange = {},
                    onFilterChange = {},
                    onSortChange = {},
                    onToggleGridView = {},
                    onOpenDocument = {},
                    onCreateDocument = { _, _, _ -> },
                    onOpenFromDevice = {},
                    onOpenScanner = {},
                    onOpenPdfTools = {},
                    onOpenPdfOrganizer = {},
                    onOpenPdfAnnotate = {},
                    onOpenTemplates = {},
                    onOpenSettings = {},
                    onToggleFavorite = {},
                    onRenameDocument = { _, _ -> },
                    onDuplicateDocument = {},
                    onConvertFormat = { _, _ -> },
                    onExportDocument = { _, _ -> },
                    onShareDocument = { _, _ -> },
                    onDeleteDocument = {}
                )
            }
        }

        composeRule.onNodeWithTag("preview_section_pinned").assertIsDisplayed()
        composeRule.onNodeWithTag("preview_section_recent").assertIsDisplayed()
        composeRule.onNodeWithTag("preview_note_card_rnote").performTouchInput { longClick() }

        composeRule.onNodeWithText("Anclar").assertIsDisplayed()
        composeRule.onNodeWithText("Quitar de vista previa").assertIsDisplayed()
        composeRule.onNodeWithText("Mover a carpeta").assertIsDisplayed()
        composeRule.onNodeWithText("Cambiar ubicación").assertIsDisplayed()
        composeRule.onNodeWithText("Archivar").assertIsDisplayed()
        composeRule.onNodeWithText("Mover a papelera").assertIsDisplayed()
    }

    @Test
    fun `notes cards never have three dots and long press opens selection bar`() {
        val n = makeNote("n1", title = "Lista compra", body = "Pan y leche")
        composeRule.setContent {
            NexoDeskTheme(themeMode = AppThemeMode.LIGHT) {
                NotesScreen(
                    uiState = NotesUiState(visibleNotes = listOf(n)),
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

        composeRule.onAllNodesWithContentDescription("Más opciones").assertCountEquals(0)
        composeRule.onNodeWithTag("note_card_n1").performTouchInput { longClick() }
        composeRule.onNodeWithTag("notes_selection_count").assertIsDisplayed()
        composeRule.onNodeWithTag("notes_sel_trash").assertIsDisplayed()
        composeRule.onNodeWithTag("notes_sel_pin").assertIsDisplayed()
        val trashBounds = composeRule.onNodeWithTag("notes_sel_trash").fetchSemanticsNode().boundsInRoot
        val pinBounds = composeRule.onNodeWithTag("notes_sel_pin").fetchSemanticsNode().boundsInRoot
        assertTrue(trashBounds.left < pinBounds.left)
        composeRule.onNodeWithTag("notes_sel_more").assertIsDisplayed()
        composeRule.onNodeWithTag("notes_sel_more").performClick()
        composeRule.onNodeWithText("Mover a carpeta").assertIsDisplayed()
        composeRule.onNodeWithText("Mover a papelera").assertDoesNotExist()
    }

    @Test
    fun `notes fab opens Lista and Nota speed dial options`() {
        val openedTypes = mutableListOf<com.example.model.notes.NoteType>()
        composeRule.setContent {
            NexoDeskTheme(themeMode = AppThemeMode.LIGHT) {
                NotesScreen(
                    uiState = NotesUiState(visibleNotes = emptyList()),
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
                    onDeleteLabel = {},
                    onOpenFullEditor = { _, type -> openedTypes.add(type) }
                )
            }
        }

        composeRule.onNodeWithTag("notes_create_fab").performClick()
        composeRule.onNodeWithTag("notes_create_checklist").assertIsDisplayed()
        composeRule.onNodeWithTag("notes_create_text").assertIsDisplayed()
        composeRule.onNodeWithTag("notes_create_checklist").performClick()

        composeRule.onNodeWithTag("notes_create_fab").performClick()
        composeRule.onNodeWithTag("notes_create_text").performClick()

        assertEquals(
            listOf(
                com.example.model.notes.NoteType.CHECKLIST,
                com.example.model.notes.NoteType.TEXT
            ),
            openedTypes
        )
    }

    @Test
    fun `notes top bar shows recent documents button before search icon`() {
        val recent = listOf(
            com.example.data.RecentDocumentEntry(
                id = "doc-1",
                kind = com.example.data.RecentItemKind.DOCUMENT,
                title = "Informe.docx",
                moduleName = "WRITER",
                formatExtension = "docx"
            ),
            com.example.data.RecentDocumentEntry(
                id = "note-1",
                kind = com.example.data.RecentItemKind.NOTE,
                title = "Apuntes rápidos",
                moduleName = "NOTES",
                formatExtension = "nxn"
            )
        )
        var picked: com.example.data.RecentDocumentEntry? = null
        composeRule.setContent {
            NexoDeskTheme(themeMode = AppThemeMode.LIGHT) {
                NotesScreen(
                    uiState = NotesUiState(visibleNotes = emptyList()),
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
                    onDeleteLabel = {},
                    recentDocuments = recent,
                    onSelectRecent = { picked = it }
                )
            }
        }

        composeRule.onNodeWithTag("notes_recent_documents_button").assertIsDisplayed()
        composeRule.onNodeWithTag("notes_search_toggle_button").assertIsDisplayed()
        val recentBounds = composeRule.onNodeWithTag("notes_recent_documents_button").fetchSemanticsNode().boundsInRoot
        val searchBounds = composeRule.onNodeWithTag("notes_search_toggle_button").fetchSemanticsNode().boundsInRoot
        assertTrue(recentBounds.left < searchBounds.left)

        composeRule.onNodeWithTag("notes_recent_documents_button").performClick()
        composeRule.onNodeWithText("Informe.docx").assertIsDisplayed()
        composeRule.onNodeWithText("Apuntes rápidos").performClick()
        assertEquals("note-1", picked?.id)
    }
}
