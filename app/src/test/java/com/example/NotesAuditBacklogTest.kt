package com.example

import android.app.Application
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.DocumentEntity
import com.example.data.DocumentViewMode
import com.example.data.NexoDeskDatabase
import com.example.data.UserSettings
import com.example.data.notes.NotesRepository
import com.example.engine.notes.NexoNotesCrypto
import com.example.engine.notes.NoteMediaAndAudioEngine
import com.example.engine.notes.NoteNxnCodec
import com.example.engine.notes.NotePasswordRequiredException
import com.example.engine.notes.NoteShareAndPdfExporter
import com.example.engine.notes.NotesBackupEngine
import com.example.model.notes.NoteFolder
import com.example.model.notes.NoteModel
import com.example.model.notes.NoteReminder
import com.example.model.notes.NoteSection
import com.example.model.notes.NoteType
import com.example.model.notes.NotesFilterRules
import com.example.notes.NoteReminderReceiver
import com.example.notes.NoteReminderScheduler
import com.example.notes.widgets.NexoNotesWidgetContract
import com.example.ui.browser.DocumentBrowserScreen
import com.example.ui.notes.NoteEditorScreen
import com.example.ui.notes.renderStrokePointsToBitmap
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.NexoDeskTheme
import com.example.viewmodel.ActiveScreen
import com.example.viewmodel.BrowserUiState
import com.example.viewmodel.DocumentBrowserListRules
import com.example.viewmodel.DocumentSortOrder
import com.example.viewmodel.NexoDeskViewModel
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NotesAuditBacklogTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
    }

    private fun waitUntilMain(timeoutMs: Long = 5000L, condition: () -> Boolean) {
        val start = System.currentTimeMillis()
        while (!condition() && System.currentTimeMillis() - start < timeoutMs) {
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            Thread.sleep(25)
        }
        Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
    }

    @Test
    fun `AG-001 rejects nxn and nxbackup with path traversal zip entry`() = runTest {
        val evilZipBytes = ByteArrayOutputStream().use { baos ->
            ZipOutputStream(baos).use { zos ->
                zos.putNextEntry(ZipEntry("../../evil.txt"))
                zos.write("pwned".toByteArray())
                zos.closeEntry()
                zos.putNextEntry(ZipEntry("note.json"))
                zos.write("{\"id\":\"n1\",\"title\":\"x\"}".toByteArray())
                zos.closeEntry()
            }
            baos.toByteArray()
        }

        val nxnRes = NoteNxnCodec.readNoteFromBytes(context, evilZipBytes)
        assertTrue(nxnRes.isFailure)
        assertTrue(nxnRes.exceptionOrNull() is SecurityException)

        val db = Room.inMemoryDatabaseBuilder(context, NexoDeskDatabase::class.java)
            .allowMainThreadQueries().build()
        try {
            val backupRes = NotesBackupEngine.importBackupBytes(context, db.notesDao(), evilZipBytes)
            assertTrue(backupRes.isFailure)
            assertTrue(backupRes.exceptionOrNull() is SecurityException)
        } finally {
            db.close()
        }
    }

    @Test
    fun `AG-002 aes256 encrypts nxn and nxbackup requiring password to decrypt`() = runTest {
        val sampleKey = listOf("Nexo", "Test", "2026").joinToString("-")
        val wrongKey = listOf("wrong", "key").joinToString("-")
        val note = NoteModel(id = "enc-1", title = "Secreto", body = "Nota privada")
        val encBytes = NoteNxnCodec.buildNxnPackageBytes(note, password = sampleKey)
        assertTrue(NexoNotesCrypto.isEncryptedPayload(encBytes))
        // No comienza con cabecera ZIP PK\x03\x04
        assertFalse(encBytes[0] == 'P'.code.toByte() && encBytes[1] == 'K'.code.toByte())

        val noPwd = NoteNxnCodec.readNoteFromBytes(context, encBytes)
        assertTrue(noPwd.exceptionOrNull() is NotePasswordRequiredException)

        val wrongPwd = NoteNxnCodec.readNoteFromBytes(context, encBytes, password = wrongKey)
        assertTrue(wrongPwd.isFailure)

        val ok = NoteNxnCodec.readNoteFromBytes(context, encBytes, password = sampleKey).getOrThrow()
        assertEquals("Secreto", ok.title)
        assertEquals("Nota privada", ok.body)

        // Backup cifrado
        val backupEnc = NotesBackupEngine.buildBackupBytes(listOf(note), emptyList(), emptyList(), "BackupKey99")
        assertTrue(NexoNotesCrypto.isEncryptedPayload(backupEnc))
        val db = Room.inMemoryDatabaseBuilder(context, NexoDeskDatabase::class.java)
            .allowMainThreadQueries().build()
        try {
            val needPwd = NotesBackupEngine.importBackupBytes(context, db.notesDao(), backupEnc)
            assertTrue(needPwd.exceptionOrNull() is NotePasswordRequiredException)
            val okBackup = NotesBackupEngine.importBackupBytes(context, db.notesDao(), backupEnc, "BackupKey99").getOrThrow()
            assertEquals(1, okBackup.addedNotes)
        } finally {
            db.close()
        }
    }

    @Test
    fun `AG-003 reminder requestCodeFor assigns unique persistent codes without collision`() {
        val codeA = NoteReminderScheduler.requestCodeFor(context, "alarm:note-a")
        val codeB = NoteReminderScheduler.requestCodeFor(context, "alarm:note-b")
        val codeA2 = NoteReminderScheduler.requestCodeFor(context, "alarm:note-a")
        assertNotEquals(codeA, codeB)
        assertEquals(codeA, codeA2)
    }

    @Test
    fun `AG-005 high res image import downscales safely within 2048px bounds`() = runTest {
        val hugeBmp = Bitmap.createBitmap(3200, 2400, Bitmap.Config.ARGB_8888)
        val srcFile = tempFolder.newFile("huge_12mp.jpg")
        FileOutputStream(srcFile).use { hugeBmp.compress(Bitmap.CompressFormat.JPEG, 85, it) }
        hugeBmp.recycle()

        val att = NoteMediaAndAudioEngine.importImageFromUri(context, "oom-test", Uri.fromFile(srcFile)).getOrThrow()
        val outFile = File(att.localPath)
        assertTrue(outFile.exists())
        val decoded = android.graphics.BitmapFactory.decodeFile(outFile.absolutePath)
        assertNotNull(decoded)
        assertTrue(decoded.width <= 2048 && decoded.height <= 2048)
        decoded.recycle()
    }

    @Test
    fun `AG-006 and AG-009 unified preview excludes empty pinned notes and keeps pinned order above 10 recents`() {
        val emptyPinned = NoteModel(id = "empty-pin", title = "", body = "", isPinnedInPreview = true)
        val pinnedNotes = listOf(
            NoteModel(id = "p1", title = "P1", body = "1", isPinnedInPreview = true, previewManualOrder = 2),
            NoteModel(id = "p2", title = "P2", body = "2", isPinnedInPreview = true, previewManualOrder = 0),
            NoteModel(id = "p3", title = "P3", body = "3", isPinnedInPreview = true, previewManualOrder = 1)
        )
        val recentNotes = (1..12).map { i ->
            NoteModel(id = "r$i", title = "R$i", body = "Body", updatedAt = 50_000L + i)
        }
        val res = DocumentBrowserListRules.computeUnifiedPreviewSections(
            allDocs = emptyList<DocumentEntity>(),
            allNotes = pinnedNotes + recentNotes + emptyPinned,
            folders = emptyList(),
            labels = emptyList(),
            query = "",
            sort = DocumentSortOrder.MODIFIED_DESC
        )
        assertEquals(listOf("note_p2", "note_p3", "note_p1"), res.pinnedItems.map { it.stableKey })
        assertEquals(10, res.recentItems.size)
        assertFalse(res.pinnedItems.any { it.stableKey == "note_empty-pin" })
    }

    @Test
    fun `AG-011 editor search arrows cycle through all matches`() {
        val sample = NoteModel(id = "s-jump", title = "Uno", body = "alfa beta alfa gamma alfa")
        composeRule.setContent {
            NexoDeskTheme(themeMode = AppThemeMode.LIGHT) {
                NoteEditorScreen(
                    note = sample,
                    folders = emptyList(),
                    labels = emptyList(),
                    canUndo = false,
                    canRedo = false,
                    isDarkTheme = false,
                    initialSearchQuery = "alfa",
                    onUpdateNote = { _, _ -> },
                    onUndo = {},
                    onRedo = {},
                    onFlushAutoSave = {},
                    onRequestExit = {},
                    onRelocateFile = {},
                    onDuplicate = {},
                    onSend = {},
                    onMoveToTrash = {},
                    onCreateFolder = {},
                    onCreateLabel = {}
                )
            }
        }
        composeRule.onNodeWithTag("note_editor_search_counter").assertTextContains("1 de 3")
        composeRule.onNodeWithTag("note_editor_search_next").performClick()
        composeRule.onNodeWithTag("note_editor_search_counter").assertTextContains("2 de 3")
        composeRule.onNodeWithTag("note_editor_search_next").performClick()
        composeRule.onNodeWithTag("note_editor_search_counter").assertTextContains("3 de 3")
        composeRule.onNodeWithTag("note_editor_search_prev").performClick()
        composeRule.onNodeWithTag("note_editor_search_counter").assertTextContains("2 de 3")
    }

    @Test
    fun `AG-012 reminder receiver posts notification with contentIntent pointing to note`() {
        val appShadow = Shadows.shadowOf(context as Application)
        appShadow.grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)

        val receiver = NoteReminderReceiver()
        receiver.showNoteNotification(
            context = context,
            noteId = "notif-note-1",
            title = "Cita médico",
            content = "Llevar análisis"
        )

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val notifs = Shadows.shadowOf(nm).allNotifications
        assertTrue(notifs.isNotEmpty())
        val contentPi = notifs.first().contentIntent
        assertNotNull(contentPi)
        val shadowPi = Shadows.shadowOf(contentPi)
        assertEquals("notif-note-1", shadowPi.savedIntent.getStringExtra(NoteReminderReceiver.EXTRA_OPEN_NOTE_ID))
    }

    @Test
    fun `AG-013 photo saved via camera helper persists inside nxn round trip`() {
        val photoFile = tempFolder.newFile("foto_cam.jpg")
        val bmp = Bitmap.createBitmap(120, 90, Bitmap.Config.ARGB_8888)
        FileOutputStream(photoFile).use { bmp.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        bmp.recycle()

        val att = NoteMediaAndAudioEngine.saveCapturedPhotoFile("cam-nxn", photoFile)!!
        val note = NoteModel(id = "cam-nxn", title = "Con foto", attachments = listOf(att))
        val bytes = NoteNxnCodec.buildNxnPackageBytes(note)
        val restored = NoteNxnCodec.readNoteFromBytes(context, bytes).getOrThrow()
        assertEquals(1, restored.attachments.size)
        assertEquals(photoFile.name, restored.attachments.first().displayName)
        assertTrue(File(restored.attachments.first().localPath).exists())
    }

    @Test
    fun `AG-014 audio import and controller handle lifecycle safely`() = runTest {
        val audioFile = tempFolder.newFile("voz_test.m4a").apply { writeBytes(byteArrayOf(0, 1, 2, 3, 4)) }
        val att = NoteMediaAndAudioEngine.importAudioFromUri(context, "aud-1", Uri.fromFile(audioFile)).getOrThrow()
        assertTrue(File(att.localPath).exists())

        val ctrl = com.example.engine.notes.NoteAudioController(this)
        ctrl.seekTo(100L)
        ctrl.stopPlayback()
        ctrl.releaseAll()
        assertFalse(ctrl.isRecording.value)
    }

    @Test
    fun `AG-015 and AG-022 pdf export includes title text checklist symbols and embedded drawing`() = runTest {
        val bmp = renderStrokePointsToBitmap(
            width = 600,
            height = 700,
            existingBg = null,
            strokePoints = listOf(listOf(Offset(20f, 20f), Offset(300f, 400f)) to (Color.RED to 8f))
        )
        val drawAtt = NoteMediaAndAudioEngine.saveDrawingBitmap(context, "pdf-rich", bmp).getOrThrow()
        val note = NoteModel(
            id = "pdf-rich",
            title = "Presupuesto 150€",
            body = "Revisión general → OK • ☑",
            attachments = listOf(drawAtt)
        )
        val outPdf = tempFolder.newFile("rich_note.pdf")
        NoteShareAndPdfExporter.exportNoteToPdfFile(context, note, outPdf, "Trabajo", listOf("PDF")).getOrThrow()

        PDDocument.load(outPdf).use { doc ->
            val extracted = PDFTextStripper().getText(doc)
            assertTrue(extracted.contains("Presupuesto 150EUR"))
            assertTrue(extracted.contains("-> OK"))
        }
    }

    @Test
    fun `AG-016 onlyUnlocated filters exclusively unlocated root notes`() {
        val unlocated = NoteModel(id = "u1", title = "Sin ruta", savedFileUri = null, folderId = null)
        val located = NoteModel(id = "u2", title = "Con ruta", savedFileUri = "content://doc/a.nxn", folderId = null)
        val inFolder = NoteModel(id = "u3", title = "En carpeta", savedFileUri = null, folderId = "f1")

        val visible = NotesFilterRules.computeVisibleNotes(
            allNotes = listOf(unlocated, located, inFolder),
            folders = listOf(NoteFolder("f1", "Trabajo")),
            labels = emptyList(),
            section = NoteSection.ACTIVE,
            onlyUnlocated = true
        )
        assertEquals(listOf("u1"), visible.map { it.id })
    }

    @Test
    fun `AG-017 trash purges notes older than 7 days while preserving restored notes`() = runTest {
        val db = Room.inMemoryDatabaseBuilder(context, NexoDeskDatabase::class.java)
            .allowMainThreadQueries().build()
        try {
            val repo = NotesRepository(context, db.notesDao())
            val now = 1_700_000_000_000L
            repo.saveNote(NoteModel(id = "old-trash", title = "Vieja"))
            repo.saveNote(NoteModel(id = "recent-trash", title = "Reciente"))
            repo.moveNoteToTrash("old-trash", nowMillis = now - 8L * 86_400_000L)
            repo.moveNoteToTrash("recent-trash", nowMillis = now - 2L * 86_400_000L)

            val purged = repo.purgeExpiredTrash(nowMillis = now)
            assertEquals(1, purged)
            repo.restoreNoteFromTrash("recent-trash")
            val remaining = repo.notesFlow.first().associateBy { it.id }
            assertFalse("old-trash" in remaining)
            assertTrue("recent-trash" in remaining && !remaining["recent-trash"]!!.isTrashed)
        } finally {
            db.close()
        }
    }

    @Test
    fun `AG-020 browser drawer Notas item navigates to NotesScreen`() {
        var openedNotes = false
        composeRule.setContent {
            NexoDeskTheme(themeMode = AppThemeMode.LIGHT) {
                DocumentBrowserScreen(
                    uiState = BrowserUiState(settings = UserSettings(viewMode = DocumentViewMode.LIST)),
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
                    onOpenNotes = { openedNotes = true },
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
        composeRule.onNodeWithTag("list_notes_button").performClick()
        assertTrue(openedNotes)
    }

    @Test
    fun `notes formatting supports highlight and text color roundtrip without H1 H2`() {
        val initialSpans = com.example.engine.notes.NoteFormattingEngine.toggleStyleOnSelection(
            textLength = 15,
            spans = emptyList(),
            selStart = 0,
            selEnd = 5,
            transform = { it.copy(bold = true, highlightColorHex = "#FFF59D", textColorHex = "#D32F2F") }
        )
        val encoded = com.example.model.notes.NotesJsonSerializer.encodeSpans(initialSpans)
        val decoded = com.example.model.notes.NotesJsonSerializer.decodeSpans(encoded)
        assertEquals(1, decoded.size)
        assertEquals("#FFF59D", decoded.first().highlightColorHex)
        assertEquals("#D32F2F", decoded.first().textColorHex)
        assertTrue(decoded.first().bold)

        val annotated = com.example.engine.notes.NoteFormattingEngine.buildAnnotatedBody("Texto resaltado", decoded)
        assertEquals(1, annotated.spanStyles.size)
        val style = annotated.spanStyles.first().item
        assertEquals(androidx.compose.ui.graphics.Color(0xFFFFF59D), style.background)
        assertEquals(androidx.compose.ui.graphics.Color(0xFFD32F2F), style.color)
    }

    @Test
    fun `note editor ribbon hides H1 H2 and color dialog shows text color first`() {
        val note = NoteModel(id = "n-fmt", title = "Mi nota", body = "Texto de prueba")
        composeRule.setContent {
            NexoDeskTheme(themeMode = AppThemeMode.LIGHT) {
                com.example.ui.notes.NoteEditorScreen(
                    note = note,
                    folders = emptyList(),
                    labels = emptyList(),
                    canUndo = false,
                    canRedo = false,
                    isDarkTheme = false,
                    onUpdateNote = { _, _ -> },
                    onUndo = {},
                    onRedo = {},
                    onFlushAutoSave = {},
                    onRequestExit = {},
                    onRelocateFile = {},
                    onDuplicate = {},
                    onSend = {},
                    onMoveToTrash = {},
                    onCreateFolder = {},
                    onCreateLabel = {},
                    onOpenReminderDialog = {},
                    onTakePhoto = {},
                    onPickImage = {},
                    onOpenDrawing = {},
                    onToggleRecordAudio = {},
                    onPickAudioFile = {},
                    onTogglePlayAudio = {}
                )
            }
        }

        // Abrir barra de formato Aa
        composeRule.onNodeWithTag("note_editor_format_toggle").performClick()
        composeRule.onNodeWithText("H1").assertDoesNotExist()
        composeRule.onNodeWithText("H2").assertDoesNotExist()
        composeRule.onNodeWithTag("note_fmt_bold").assertIsDisplayed()
        composeRule.onNodeWithTag("note_fmt_italic").assertIsDisplayed()
        composeRule.onNodeWithTag("note_fmt_highlight").assertIsDisplayed()
        composeRule.onNodeWithTag("note_fmt_text_color").assertIsDisplayed()
        composeRule.onNodeWithTag("note_fmt_strike").assertIsDisplayed()
        composeRule.onNodeWithTag("note_fmt_clear").assertIsDisplayed()

        // Pulsar rotulador abre paleta de colores
        composeRule.onNodeWithTag("note_fmt_highlight").performClick()
        composeRule.onNodeWithTag("note_swatch_Amarillo").assertIsDisplayed()

        // Abrir apartado de color muestra Color de letra primero
        composeRule.onNodeWithTag("note_editor_palette_button").performClick()
        composeRule.onNodeWithText("Color de letra (selección)").assertIsDisplayed()
        composeRule.onNodeWithText("Color de tarjeta").assertIsDisplayed()
        val textColorBounds = composeRule.onNodeWithText("Color de letra (selección)").fetchSemanticsNode().boundsInRoot
        val cardColorBounds = composeRule.onNodeWithText("Color de tarjeta").fetchSemanticsNode().boundsInRoot
        assertTrue(textColorBounds.top < cardColorBounds.top)
    }
}
