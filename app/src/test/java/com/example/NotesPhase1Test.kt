package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.DocumentViewMode
import com.example.data.NexoDeskDatabase
import com.example.data.UserSettings
import com.example.data.notes.NotesRepository
import com.example.model.notes.NoteColorOption
import com.example.model.notes.NoteFolder
import com.example.model.notes.NoteLabel
import com.example.model.notes.NoteModel
import com.example.model.notes.NoteSection
import com.example.model.notes.NotesFilterRules
import com.example.ui.browser.DocumentBrowserScreen
import com.example.ui.notes.NotesScreen
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.NexoDeskTheme
import com.example.viewmodel.BrowserUiState
import com.example.viewmodel.NotesUiState
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NotesPhase1Test {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
    }

    @Test
    fun `database migrates cleanly from v4 to v7 preserving documents and creating notes tables`() = runTest {
        val dbFile = tempFolder.newFile("mig_v4_v7.db")
        dbFile.delete()
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbFile.absolutePath)
                .callback(object : SupportSQLiteOpenHelper.Callback(4) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS documents (
                                id TEXT NOT NULL PRIMARY KEY,
                                title TEXT NOT NULL,
                                fileName TEXT NOT NULL,
                                filePath TEXT NOT NULL,
                                formatExtension TEXT NOT NULL,
                                moduleName TEXT NOT NULL,
                                sizeBytes INTEGER NOT NULL,
                                lastModified INTEGER NOT NULL,
                                isFavorite INTEGER NOT NULL,
                                previewSnippet TEXT NOT NULL,
                                folderName TEXT NOT NULL,
                                isTrashed INTEGER NOT NULL,
                                trashedAt INTEGER,
                                lastOpenedAt INTEGER NOT NULL,
                                hiddenFromPreview INTEGER NOT NULL
                            )
                            """.trimIndent()
                        )
                        db.execSQL(
                            """
                            INSERT INTO documents VALUES (
                                'doc-dec20', 'Informe 20 Dic', 'informe.docx', '/tmp/informe.docx', 'docx', 'WRITER',
                                512, 1700000000000, 1, 'Resumen', 'Trabajo', 0, NULL, 1700000001000, 0
                            )
                            """.trimIndent()
                        )
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()
        )
        helper.writableDatabase.close()
        helper.close()

        val upgraded = Room.databaseBuilder(context, NexoDeskDatabase::class.java, dbFile.absolutePath)
            .addMigrations(*NexoDeskDatabase.ALL_MIGRATIONS)
            .setJournalMode(RoomDatabase.JournalMode.TRUNCATE)
            .allowMainThreadQueries()
            .build()
        try {
            val doc = upgraded.documentDao().getById("doc-dec20")
            assertNotNull(doc)
            assertEquals("Informe 20 Dic", doc!!.title)
            assertFalse(doc.isPinnedInPreview)

            val repo = NotesRepository(context, upgraded.notesDao())
            val saved = repo.saveNote(NoteModel(title = "Primera Nota", body = "Contenido inicial"))
            assertEquals("Primera Nota", upgraded.notesDao().getNoteById(saved.id)?.title)
        } finally {
            upgraded.close()
            dbFile.delete()
        }
    }

    @Test
    fun `deleting note folder preserves notes and 7 day trash retention works cleanly`() = runTest {
        val db = Room.inMemoryDatabaseBuilder(context, NexoDeskDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = db.notesDao()
            val repo = NotesRepository(context, dao)

            val folder = repo.createFolder("Trabajo")
            val label = repo.createLabel("Urgente")

            val note1 = repo.saveNote(
                NoteModel(
                    id = "n1",
                    title = "Reunión camión",
                    body = "Revisar factura de envío",
                    folderId = folder.id,
                    labelIds = listOf(label.id),
                    color = NoteColorOption.AMBER
                )
            )
            val note2 = repo.saveNote(
                NoteModel(
                    id = "n2",
                    title = "Idea rápida",
                    body = "Comprar papel",
                    folderId = folder.id
                )
            )

            // Renombrar y luego borrar carpeta NUNCA debe borrar las notas
            repo.renameFolder(folder.id, "Proyectos")
            assertEquals("Proyectos", dao.getAllFoldersSnapshot().first().name)

            repo.deleteFolder(folder.id)
            assertTrue(dao.getAllFoldersSnapshot().isEmpty())
            val n1AfterFolderDelete = dao.getNoteById(note1.id)!!
            val n2AfterFolderDelete = dao.getNoteById(note2.id)!!
            assertNull(n1AfterFolderDelete.folderId)
            assertFalse(n1AfterFolderDelete.isTrashed)
            assertNull(n2AfterFolderDelete.folderId)

            // Borrar etiqueta quita la etiqueta sin borrar la nota
            repo.deleteLabel(label.id)
            assertTrue(dao.getAllLabelsSnapshot().isEmpty())
            assertTrue(dao.getNoteById(note1.id)!!.toModel().labelIds.isEmpty())

            // Papelera de 7 días: a los 6 días sigue recuperable; al cumplir 7 días se purga
            val t0 = 1_700_000_000_000L
            repo.moveNoteToTrash(note1.id, nowMillis = t0)
            repo.moveNoteToTrash(note2.id, nowMillis = t0 + 2 * 24L * 60L * 60L * 1000L)

            val atDay6 = t0 + 6L * 24L * 60L * 60L * 1000L
            assertEquals(1, NotesRepository.daysRemainingInTrash(t0, atDay6))
            assertEquals(0, repo.purgeExpiredTrash(nowMillis = atDay6))
            assertNotNull(dao.getNoteById(note1.id))

            val atDay7 = t0 + NotesRepository.TRASH_RETENTION_MILLIS
            assertEquals(0, NotesRepository.daysRemainingInTrash(t0, atDay7))
            val purged = repo.purgeExpiredTrash(nowMillis = atDay7)
            assertEquals(1, purged)
            assertNull(dao.getNoteById(note1.id))
            assertNotNull(dao.getNoteById(note2.id))

            // Restaurar note2 lo saca de papelera
            repo.restoreNoteFromTrash(note2.id)
            val restored = dao.getNoteById(note2.id)!!
            assertFalse(restored.isTrashed)
            assertNull(restored.trashedAt)
        } finally {
            db.close()
        }
    }

    @Test
    fun `notes search ignores accents and case across folders and labels`() {
        val folder = NoteFolder(id = "f1", name = "Logística")
        val label = NoteLabel(id = "l1", name = "Camión")
        val matchByFolderAndBody = NoteModel(
            id = "n1",
            title = "Pedido semanal",
            body = "Confirmar descarga en almacén",
            folderId = folder.id
        )
        val matchByLabel = NoteModel(
            id = "n2",
            title = "Mantenimiento",
            body = "Revisión de frenos",
            labelIds = listOf(label.id)
        )
        val nonMatch = NoteModel(id = "n3", title = "Lista compra", body = "Leche y pan")

        val byWord = NotesFilterRules.computeVisibleNotes(
            allNotes = listOf(matchByFolderAndBody, matchByLabel, nonMatch),
            folders = listOf(folder),
            labels = listOf(label),
            section = NoteSection.ACTIVE,
            query = "CAMION"
        )
        assertEquals(listOf("n2"), byWord.map { it.id })

        val byAccentless = NotesFilterRules.computeVisibleNotes(
            allNotes = listOf(matchByFolderAndBody, matchByLabel, nonMatch),
            folders = listOf(folder),
            labels = listOf(label),
            section = NoteSection.ACTIVE,
            query = "logistica"
        )
        assertEquals(listOf("n1"), byAccentless.map { it.id })
    }

    @Test
    fun `vista previa and list top bars expose Notas button`() {
        var openedFromGrid = 0

        composeRule.setContent {
            NexoDeskTheme(themeMode = AppThemeMode.LIGHT) {
                DocumentBrowserScreen(
                    uiState = BrowserUiState(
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
                    onOpenNotes = { openedFromGrid++ },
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

        composeRule.onNodeWithTag("vista_previa_notes_button").assertIsDisplayed().performClick()
        assertEquals(1, openedFromGrid)
    }

    @Test
    fun `list top bar exposes Notas button`() {
        var openedFromList = 0

        composeRule.setContent {
            NexoDeskTheme(themeMode = AppThemeMode.LIGHT) {
                DocumentBrowserScreen(
                    uiState = BrowserUiState(
                        settings = UserSettings(viewMode = DocumentViewMode.LIST)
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
                    onOpenNotes = { openedFromList++ },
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

        composeRule.onNodeWithTag("list_notes_button").assertIsDisplayed().performClick()
        assertEquals(1, openedFromList)
    }

    @Test
    fun `note cards render cleanly without three dots menu button`() {
        composeRule.setContent {
            NexoDeskTheme(themeMode = AppThemeMode.LIGHT) {
                NotesScreen(
                    uiState = NotesUiState(
                        visibleNotes = listOf(
                            NoteModel(id = "card1", title = "Nota sin 3 puntos", body = "Cuerpo limpio")
                        )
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

        composeRule.onNodeWithTag("note_card_card1").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Más opciones").assertDoesNotExist()
    }
}
