package com.example

import android.content.Context
import android.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.NexoDeskDatabase
import com.example.data.notes.NoteEntity
import com.example.data.notes.NoteFolderEntity
import com.example.data.notes.NoteLabelEntity
import com.example.engine.notes.NoteMediaAndAudioEngine
import com.example.engine.notes.NoteSendFormat
import com.example.engine.notes.NoteShareAndPdfExporter
import com.example.engine.notes.NotesBackupEngine
import com.example.engine.notes.NotesSearchEngine
import com.example.engine.notes.SendNoteFormatDialog
import com.example.model.notes.NoteAttachment
import com.example.model.notes.NoteAttachmentKind
import com.example.model.notes.NoteColorOption
import com.example.model.notes.NoteFolder
import com.example.model.notes.NoteLabel
import com.example.model.notes.NoteModel
import com.example.ui.notes.NoteEditorScreen
import com.example.ui.notes.renderStrokePointsToBitmap
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.NexoDeskTheme
import com.tom_roush.pdfbox.pdmodel.PDDocument
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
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
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NotesPhase5Test {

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
    fun `search ignores accents and case and extracts contextual snippet from deep line`() {
        val longBody = (1..15).joinToString("\n") { idx ->
            if (idx == 14) "Revisar documentación del CAMIÓN eléctrico mañana"
            else "Línea de ejemplo número $idx"
        }
        val note = NoteModel(id = "s1", title = "Logística", body = longBody)
        val ranges = NotesSearchEngine.findMatchRanges(longBody, "camion")
        assertEquals(1, ranges.size)
        assertEquals("CAMIÓN", longBody.substring(ranges[0].start, ranges[0].endExclusive))

        val snippet = NotesSearchEngine.extractSnippetAroundFirstMatch(note, "camion", "default")
        assertTrue(snippet.contains("CAMIÓN"))
    }

    @Test
    fun `send warnings distinguish text omissions vs pdf audio omission and exports valid pdf`() = runTest {
        val bmp = renderStrokePointsToBitmap(
            width = 300,
            height = 200,
            existingBg = null,
            strokePoints = listOf(
                listOf(Offset(10f, 10f), Offset(120f, 120f)) to (Color.BLUE to 6f)
            )
        )
        val drawAtt = NoteMediaAndAudioEngine.saveDrawingBitmap(context, "pdf-note-1", bmp).getOrThrow()
        val audioFile = tempFolder.newFile("nota_audio.m4a").apply { writeBytes(byteArrayOf(1, 2, 3)) }
        val audioAtt = NoteAttachment(
            id = "aud1",
            kind = NoteAttachmentKind.AUDIO,
            localPath = audioFile.absolutePath,
            displayName = "nota_audio.m4a"
        )

        val note = NoteModel(
            id = "pdf-note-1",
            title = "Resumen de reunión",
            body = "Acuerdos cerrados en Madrid.",
            attachments = listOf(drawAtt, audioAtt)
        )

        val textWarn = NoteShareAndPdfExporter.omittedAttachmentsWarning(note, NoteSendFormat.TEXT)
        assertNotNull(textWarn)
        assertTrue(textWarn!!.contains("dibujo"))
        assertTrue(textWarn.contains("audio"))

        val pdfWarn = NoteShareAndPdfExporter.omittedAttachmentsWarning(note, NoteSendFormat.PDF)
        assertNotNull(pdfWarn)
        assertTrue(pdfWarn!!.contains("audio"))
        assertTrue(!pdfWarn.contains("No se incluirán"))

        val pdfOut = tempFolder.newFile("nota_exportada.pdf")
        NoteShareAndPdfExporter.exportNoteToPdfFile(
            context = context,
            note = note,
            outputFile = pdfOut,
            folderName = "Trabajo",
            labelNames = listOf("Urgente")
        ).getOrThrow()

        assertTrue(pdfOut.exists() && pdfOut.length() > 500L)
        PDDocument.load(pdfOut).use { doc ->
            assertTrue(doc.numberOfPages >= 1)
        }

        // Sin adjuntos no muestra aviso en ninguna opción
        val plainNote = NoteModel(id = "plain", title = "Simple", body = "Solo texto")
        assertNull(NoteShareAndPdfExporter.omittedAttachmentsWarning(plainNote, NoteSendFormat.TEXT))
        assertNull(NoteShareAndPdfExporter.omittedAttachmentsWarning(plainNote, NoteSendFormat.PDF))
    }

    @Test
    fun `backup export and merge import keeps existing newer notes and adds missing with attachments`() = runTest {
        val dbSource = Room.inMemoryDatabaseBuilder(context, NexoDeskDatabase::class.java)
            .allowMainThreadQueries().build()
        val dbTarget = Room.inMemoryDatabaseBuilder(context, NexoDeskDatabase::class.java)
            .allowMainThreadQueries().build()
        try {
            val imgFile = tempFolder.newFile("backup_img.png").apply { writeBytes(byteArrayOf(7, 7, 7, 7)) }
            val folder = NoteFolder(id = "fld-1", name = "Viajes")
            val label = NoteLabel(id = "lbl-1", name = "Importante")

            val noteNew = NoteModel(
                id = "n-new",
                title = "Nueva del backup",
                body = "Contenido recuperado",
                color = NoteColorOption.AMBER,
                folderId = folder.id,
                labelIds = listOf(label.id),
                attachments = listOf(NoteAttachment("att-b", NoteAttachmentKind.PHOTO, imgFile.absolutePath, "img.png")),
                updatedAt = 20_000L
            )
            val noteOlderInBackup = NoteModel(
                id = "n-conflict",
                title = "Versión vieja del backup",
                body = "No debe pisar la nueva local",
                updatedAt = 5_000L
            )

            dbSource.notesDao().upsertFolder(NoteFolderEntity(folder.id, folder.name))
            dbSource.notesDao().upsertLabel(NoteLabelEntity(label.id, label.name))
            dbSource.notesDao().upsertNote(NoteEntity.fromModel(noteNew))
            dbSource.notesDao().upsertNote(NoteEntity.fromModel(noteOlderInBackup))

            val backupBytes = NotesBackupEngine.buildBackupBytes(
                notes = dbSource.notesDao().getAllNotesSnapshot().map { it.toModel() },
                folders = dbSource.notesDao().getAllFoldersSnapshot().map { it.toModel() },
                labels = dbSource.notesDao().getAllLabelsSnapshot().map { it.toModel() }
            )

            // En target ya existe una nota local independiente y una versión más reciente de n-conflict
            dbTarget.notesDao().upsertNote(
                NoteEntity.fromModel(
                    NoteModel(id = "n-local-only", title = "Solo local", body = "No se borra", updatedAt = 9_000L)
                )
            )
            dbTarget.notesDao().upsertNote(
                NoteEntity.fromModel(
                    NoteModel(id = "n-conflict", title = "Versión más reciente local", body = "Conservada", updatedAt = 15_000L)
                )
            )

            val summary = NotesBackupEngine.importBackupBytes(context, dbTarget.notesDao(), backupBytes).getOrThrow()
            assertEquals(1, summary.importedFolders)
            assertEquals(1, summary.importedLabels)
            assertEquals(1, summary.addedNotes)
            assertEquals(0, summary.updatedNewerNotes)
            assertEquals(1, summary.keptExistingNotes)

            val targetNotes = dbTarget.notesDao().getAllNotesSnapshot().associateBy { it.id }
            assertEquals(3, targetNotes.size)
            assertTrue("n-local-only" in targetNotes)
            assertEquals("Versión más reciente local", targetNotes["n-conflict"]?.title)
            val restoredNew = targetNotes["n-new"]!!.toModel()
            assertEquals(folder.id, restoredNew.folderId)
            assertEquals(listOf(label.id), restoredNew.labelIds)
            assertTrue(File(restoredNew.attachments.first().localPath).exists())
        } finally {
            dbSource.close()
            dbTarget.close()
        }
    }

    @Test
    fun `editor search counter steps between matches and send dialog switches warning cleanly`() {
        val sample = NoteModel(
            id = "s-ui",
            title = "Reunión camión",
            body = "El camión llegó a tiempo.\nOtro camión mañana."
        )
        composeRule.setContent {
            NexoDeskTheme(themeMode = AppThemeMode.LIGHT) {
                NoteEditorScreen(
                    note = sample,
                    folders = emptyList(),
                    labels = emptyList(),
                    canUndo = false,
                    canRedo = false,
                    isDarkTheme = false,
                    initialSearchQuery = "camion",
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
        composeRule.onNodeWithTag("note_editor_search_prev").performClick()
        composeRule.onNodeWithTag("note_editor_search_counter").assertTextContains("1 de 3")
    }

    @Test
    fun `send note format dialog shows exact omitted warnings for text vs pdf`() {
        val noteWithMedia = NoteModel(
            id = "m-send",
            title = "Nota multimedia",
            body = "Texto base",
            attachments = listOf(
                NoteAttachment("p1", NoteAttachmentKind.PHOTO, "/tmp/f.jpg", "f.jpg"),
                NoteAttachment("a1", NoteAttachmentKind.AUDIO, "/tmp/a.m4a", "a.m4a")
            )
        )
        var sentFormat: NoteSendFormat? = null
        composeRule.setContent {
            NexoDeskTheme(themeMode = AppThemeMode.LIGHT) {
                SendNoteFormatDialog(
                    note = noteWithMedia,
                    onDismiss = {},
                    onConfirmSend = { sentFormat = it }
                )
            }
        }

        composeRule.onNodeWithText("No se incluirán:", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("PDF (con texto, listas, fotos y dibujos)").performClick()
        composeRule.onNodeWithText("no puede reproducir ni incluir:", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("Enviar").performClick()
        assertEquals(NoteSendFormat.PDF, sentFormat)
    }
}
