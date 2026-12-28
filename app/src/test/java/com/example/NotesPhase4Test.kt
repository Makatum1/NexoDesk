package com.example

import android.content.Context
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.engine.notes.NoteMediaAndAudioEngine
import com.example.model.notes.NoteReminder
import com.example.model.notes.NoteReminderRepeat
import com.example.notes.NoteReminderScheduler
import com.example.notes.widgets.NexoNotesWidgetContract
import com.example.ui.notes.NoteDrawingCanvasScreen
import com.example.ui.notes.NoteReminderDialog
import com.example.ui.notes.renderStrokePointsToBitmap
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.NexoDeskTheme
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NotesPhase4Test {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
    }

    @Test
    fun `reminder repeat computation handles none daily weekly and monthly accurately`() {
        val now = System.currentTimeMillis()
        val futureBase = now + 60_000L

        assertNull(NoteReminderScheduler.computeNextRepeatTime(futureBase, NoteReminderRepeat.NONE))

        val nextDaily = NoteReminderScheduler.computeNextRepeatTime(futureBase, NoteReminderRepeat.DAILY)
        assertNotNull(nextDaily)
        assertTrue(nextDaily!! > futureBase)
        assertEquals(86_400_000L, nextDaily - futureBase)

        val nextWeekly = NoteReminderScheduler.computeNextRepeatTime(futureBase, NoteReminderRepeat.WEEKLY)
        assertNotNull(nextWeekly)
        assertEquals(7 * 86_400_000L, nextWeekly!! - futureBase)

        val nextMonthly = NoteReminderScheduler.computeNextRepeatTime(futureBase, NoteReminderRepeat.MONTHLY)
        assertNotNull(nextMonthly)
        assertTrue(nextMonthly!! > nextWeekly)
    }

    @Test
    fun `drawing bitmap renders cleanly and saves to private note PNG file`() = runTest {
        val bmp = renderStrokePointsToBitmap(
            width = 400,
            height = 400,
            existingBg = null,
            strokePoints = listOf(
                listOf(Offset(20f, 20f), Offset(200f, 180f)) to (android.graphics.Color.BLACK to 8f)
            )
        )
        assertEquals(400, bmp.width)
        assertEquals(400, bmp.height)

        val saved = NoteMediaAndAudioEngine.saveDrawingBitmap(context, "draw-test-note", bmp).getOrThrow()
        val outFile = File(saved.localPath)
        assertTrue(outFile.exists())
        assertTrue(outFile.length() > 100L)
        assertEquals("image/png", saved.mimeType)
    }

    @Test
    fun `widget intents generate unique launch configuration without error`() {
        val pi = NexoNotesWidgetContract.buildMainActivityPendingIntent(
            context,
            9991,
            NexoNotesWidgetContract.ACTION_NEW_DRAWING
        )
        assertNotNull(pi)
        NexoNotesWidgetContract.notifyAllWidgetsChanged(context)
    }

    @Test
    fun `drawing canvas screen renders palette and saves bitmap on button tap`() {
        var savedCount = 0
        composeRule.setContent {
            NexoDeskTheme(themeMode = AppThemeMode.LIGHT) {
                NoteDrawingCanvasScreen(
                    existingFilePath = null,
                    onBack = {},
                    onSaveBitmap = { savedCount++ }
                )
            }
        }
        composeRule.onNodeWithText("Bolígrafo").assertIsDisplayed()
        composeRule.onNodeWithTag("drawing_save_button").performClick()
        assertEquals(1, savedCount)
    }

    @Test
    fun `reminder dialog allows time and location mode switching and save`() {
        var savedReminder: NoteReminder? = null
        composeRule.setContent {
            NexoDeskTheme(themeMode = AppThemeMode.LIGHT) {
                NoteReminderDialog(
                    initialReminder = null,
                    onDismiss = {},
                    onRequestPermissionsAndSave = { savedReminder = it },
                    onRemoveReminder = {}
                )
            }
        }
        composeRule.onNodeWithText("Fecha y hora").assertIsDisplayed()
        composeRule.onNodeWithText("Por lugar").performClick()
        composeRule.onNodeWithText("Usar mi ubicación actual").assertIsDisplayed()
        composeRule.onNodeWithText("Fecha y hora").performClick()
        composeRule.onNodeWithText("Guardar").performClick()
        assertNotNull(savedReminder)
        assertTrue(savedReminder?.enabled == true)
    }
}
