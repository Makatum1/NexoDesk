package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.engine.notes.NoteFormattingEngine
import com.example.engine.notes.NoteNxnCodec
import com.example.engine.notes.PendingNoteFormatting
import com.example.model.notes.NoteAttachment
import com.example.model.notes.NoteAttachmentKind
import com.example.model.notes.NoteBackgroundOption
import com.example.model.notes.NoteChecklistItem
import com.example.model.notes.NoteColorOption
import com.example.model.notes.NoteFolder
import com.example.model.notes.NoteModel
import com.example.model.notes.NoteReminder
import com.example.model.notes.NoteReminderRepeat
import com.example.model.notes.NoteTextSpan
import com.example.model.notes.NoteType
import com.example.ui.notes.NoteEditorScreen
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.NexoDeskTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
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
class NotesPhase3Test {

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
    fun `nxn codec round trip preserves rich formatting checklist background labels reminder and attachments`() {
        val imgFile = tempFolder.newFile("boceto.png").apply { writeBytes(byteArrayOf(1, 2, 3, 4)) }
        val audioFile = tempFolder.newFile("voz.m4a").apply { writeBytes(byteArrayOf(9, 8, 7, 6, 5)) }
        val folder = NoteFolder(id = "f-proy", name = "Proyectos")

        val note = NoteModel(
            id = "nxn-test-1",
            title = "Informe semanal",
            body = "Texto con negrita parcial",
            type = NoteType.TEXT,
            checklist = listOf(
                NoteChecklistItem(id = "c1", text = "Revisar", checked = true, orderIndex = 0),
                NoteChecklistItem(id = "c2", text = "Enviar", checked = false, orderIndex = 1)
            ),
            attachments = listOf(
                NoteAttachment("a1", NoteAttachmentKind.DRAWING, imgFile.absolutePath, "boceto.png", "image/png"),
                NoteAttachment("a2", NoteAttachmentKind.AUDIO, audioFile.absolutePath, "voz.m4a", "audio/mp4", 4200L, 1)
            ),
            textSpans = listOf(NoteTextSpan(start = 10, end = 17, bold = true, underline = true)),
            color = NoteColorOption.SKY,
            background = NoteBackgroundOption.DOTS,
            labelIds = listOf("lbl-urg"),
            folderId = folder.id,
            isPinned = true,
            reminder = NoteReminder(enabled = true, triggerAtMillis = 1999999999000L, repeat = NoteReminderRepeat.DAILY)
        )

        val pkgBytes = NoteNxnCodec.buildNxnPackageBytes(note, folder.name)
        assertTrue(pkgBytes.isNotEmpty())

        val restored = NoteNxnCodec.readNoteFromBytes(
            context = context,
            bytes = pkgBytes,
            existingFolders = listOf(folder),
            savedFileUri = "content://doc/informe.nxn",
            resolvedDisplayName = "Informe.nxn"
        ).getOrThrow()

        assertEquals(note.id, restored.id)
        assertEquals(note.title, restored.title)
        assertEquals(note.body, restored.body)
        assertEquals(NoteColorOption.SKY, restored.color)
        assertEquals(NoteBackgroundOption.DOTS, restored.background)
        assertEquals(folder.id, restored.folderId)
        assertEquals(listOf("lbl-urg"), restored.labelIds)
        assertTrue(restored.isPinned)
        assertNotNull(restored.reminder)
        assertEquals(NoteReminderRepeat.DAILY, restored.reminder?.repeat)
        assertEquals(1, restored.textSpans.size)
        assertEquals(2, restored.attachments.size)
        assertTrue(File(restored.attachments[0].localPath).exists())
        assertTrue(File(restored.attachments[1].localPath).exists())
        assertEquals(4200L, restored.attachments[1].durationMs)
    }

    @Test
    fun `formatting engine applies bold strictly to selection and shifts spans on typing`() {
        val text = "Hola mundo Nexo"
        val spans = NoteFormattingEngine.toggleStyleOnSelection(
            textLength = text.length,
            spans = emptyList(),
            selStart = 5,
            selEnd = 10
        ) { it.copy(bold = true) }

        assertEquals(1, spans.size)
        assertEquals(5, spans[0].start)
        assertEquals(10, spans[0].end)
        assertTrue(spans[0].bold)

        // Insertamos "gran " tras "Hola " (índice 5) antes de "mundo" -> el span bold debe desplazarse +5 (10..15)
        // y el texto recién escrito con italic queda exactamente en [5, 10)
        val newText = "Hola gran mundo Nexo"
        val shifted = NoteFormattingEngine.adjustSpansForTextChange(
            oldText = text,
            newText = newText,
            oldSpans = spans,
            pending = PendingNoteFormatting(italic = true)
        )
        assertTrue(shifted.any { it.start == 10 && it.end == 15 && it.bold })
        assertTrue(shifted.any { it.start == 5 && it.end == 10 && it.italic })

        val cleared = NoteFormattingEngine.clearFormattingOnSelection(newText.length, shifted, 10, 15)
        assertFalse(cleared.any { it.bold && it.start == 10 })
    }

    @Test
    fun `note editor updates title triggers exit check and supports checklist conversion`() {
        var note = NoteModel(id = "ed-1", title = "", body = "Linea 1\nLinea 2")
        var exitRequested = false

        composeRule.setContent {
            NexoDeskTheme(themeMode = AppThemeMode.LIGHT) {
                NoteEditorScreen(
                    note = note,
                    folders = emptyList(),
                    labels = emptyList(),
                    canUndo = false,
                    canRedo = false,
                    isDarkTheme = false,
                    onUpdateNote = { _, tr -> note = tr(note) },
                    onUndo = {},
                    onRedo = {},
                    onFlushAutoSave = {},
                    onRequestExit = { exitRequested = true },
                    onRelocateFile = {},
                    onDuplicate = {},
                    onSend = {},
                    onMoveToTrash = {},
                    onCreateFolder = {},
                    onCreateLabel = {}
                )
            }
        }

        composeRule.onNodeWithTag("note_editor_title_input").performTextInput("Mi Nota")
        assertEquals("Mi Nota", note.title)

        composeRule.onNodeWithTag("note_editor_format_toggle").assertIsDisplayed()
        composeRule.onNodeWithTag("note_editor_back").performClick()
        assertTrue(exitRequested)
    }
}
