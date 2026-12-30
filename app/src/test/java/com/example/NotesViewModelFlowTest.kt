package com.example

import android.app.Application
import android.content.Context
import android.net.Uri
import android.os.Looper
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.NexoDeskDatabase
import com.example.model.notes.NoteType
import com.example.notes.widgets.NexoNotesWidgetContract
import com.example.viewmodel.ActiveScreen
import com.example.viewmodel.NexoDeskViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.junit.After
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
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NotesViewModelFlowTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var context: Context
    private lateinit var testDb: NexoDeskDatabase

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        testDb = Room.inMemoryDatabaseBuilder(context, NexoDeskDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        NexoDeskDatabase.setInstanceForTesting(testDb)
    }

    @After
    fun tearDown() {
        NexoDeskDatabase.setInstanceForTesting(null)
        testDb.close()
    }

    private fun waitUntilMain(timeoutMs: Long = 6000L, condition: () -> Boolean) {
        val start = System.currentTimeMillis()
        while (!condition() && System.currentTimeMillis() - start < timeoutMs) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(25)
        }
        Shadows.shadowOf(Looper.getMainLooper()).idle()
    }

    @Test
    fun `AG-004 and AG-008 editor exit discards empty note opens saf once and keeps sin ubicar on cancel`() {
        val vm = NexoDeskViewModel(context.applicationContext as Application)
        val scope = CoroutineScope(Dispatchers.Main.immediate)
        val collectJob = scope.launch { vm.notesUiState.collect {} }
        val settingsJob = scope.launch { vm.settingsFlow.collect {} }
        try {
            // 1) Nota nueva: escribir, borrar todo y salir -> se descarta sin pedir SAF
            vm.openNoteEditor(null, NoteType.TEXT)
            waitUntilMain { vm.activeNote.value != null }
            val draftId = vm.activeNote.value!!.id
            vm.updateActiveNote { it.copy(title = "Borrador", body = "Texto temporal") }
            vm.flushActiveNoteAutoSave()
            waitUntilMain { vm.notesUiState.value.visibleNotes.any { it.id == draftId } }
            vm.updateActiveNote { it.copy(title = "", body = "") }

            var safPrompted = false
            vm.requestExitNoteEditor { safPrompted = true }
            waitUntilMain { vm.activeNote.value == null }
            assertFalse(safPrompted)
            waitUntilMain { vm.notesUiState.value.visibleNotes.none { it.id == draftId } }
            assertFalse(vm.notesUiState.value.visibleNotes.any { it.id == draftId })

            // 2) Nota con contenido sin ubicar -> abre SAF -> cancelar deja en Sin ubicar y no vuelve a preguntar
            vm.openNoteEditor(null, NoteType.TEXT)
            waitUntilMain { vm.activeNote.value != null }
            val unlocatedId = vm.activeNote.value!!.id
            vm.updateActiveNote { it.copy(title = "Compra", body = "Leche") }
            var safTargetId: String? = null
            vm.requestExitNoteEditor { safTargetId = it.id }
            waitUntilMain { safTargetId != null }
            assertEquals(unlocatedId, safTargetId)

            vm.onNoteSafPickerCancelled(unlocatedId, exitEditorAfterCancel = true)
            waitUntilMain {
                vm.notesUiState.value.visibleNotes.any { it.id == unlocatedId && it.isUnlocated } &&
                    unlocatedId in vm.settingsFlow.value.dismissedNoteLocationIds
            }
            assertTrue(vm.notesUiState.value.visibleNotes.any { it.id == unlocatedId && it.isUnlocated })

            // Al volver a abrir y salir sin cambiar ubicación ya no vuelve a abrir SAF
            val savedNote = vm.notesUiState.value.visibleNotes.first { it.id == unlocatedId }
            vm.openNoteEditor(savedNote, NoteType.TEXT)
            waitUntilMain { vm.activeNote.value?.id == unlocatedId }
            var safSecondExit = false
            vm.requestExitNoteEditor { safSecondExit = true }
            waitUntilMain { vm.activeNote.value == null }
            assertFalse(safSecondExit)

            // 3) Nota ubicada (con savedFileUri) se autoguarda al salir sin abrir SAF
            val locFile = tempFolder.newFile("ubicada.nxn")
            vm.openNoteEditor(null, NoteType.TEXT)
            waitUntilMain { vm.activeNote.value != null }
            val locatedId = vm.activeNote.value!!.id
            vm.updateActiveNote {
                it.copy(
                    title = "Ubicada",
                    body = "Contenido",
                    savedFileUri = Uri.fromFile(locFile).toString(),
                    savedDisplayName = "ubicada.nxn"
                )
            }
            var safLocated = false
            vm.requestExitNoteEditor { safLocated = true }
            waitUntilMain { vm.activeNote.value == null }
            assertFalse(safLocated)
            waitUntilMain { vm.notesUiState.value.visibleNotes.any { it.id == locatedId && !it.isUnlocated } }
            assertTrue(vm.notesUiState.value.visibleNotes.any { it.id == locatedId && !it.isUnlocated })
        } finally {
            collectJob.cancel()
            settingsJob.cancel()
        }
    }

    @Test
    fun `AG-010 widget ACTION_OPEN_NOTE opens exact note in editor`() {
        val vm = NexoDeskViewModel(context.applicationContext as Application)
        val scope = CoroutineScope(Dispatchers.Main.immediate)
        val collectJob = scope.launch { vm.notesUiState.collect {} }
        val settingsJob = scope.launch { vm.settingsFlow.collect {} }
        try {
            vm.openNoteEditor(null, NoteType.TEXT)
            waitUntilMain { vm.activeNote.value != null }
            val id = vm.activeNote.value!!.id
            vm.updateActiveNote { it.copy(title = "Desde widget", body = "Contenido") }
            vm.flushActiveNoteAutoSave()
            waitUntilMain { vm.notesUiState.value.visibleNotes.any { it.id == id } }
            vm.navigateToBrowser()
            waitUntilMain { vm.activeScreen.value == ActiveScreen.Browser }

            vm.handleNoteWidgetAction(NexoNotesWidgetContract.ACTION_OPEN_NOTE, id)
            waitUntilMain { vm.activeScreen.value is ActiveScreen.NoteEditor }
            val screen = vm.activeScreen.value
            assertTrue(screen is ActiveScreen.NoteEditor && screen.noteId == id)
        } finally {
            collectJob.cancel()
            settingsJob.cancel()
        }
    }

    @Test
    fun `first note has no default folder and pending location request is preserved`() {
        val vm = NexoDeskViewModel(context.applicationContext as Application)
        val scope = CoroutineScope(Dispatchers.Main.immediate)
        val settingsJob = scope.launch { vm.settingsFlow.collect {} }
        try {
            assertNull(vm.settingsFlow.value.defaultNotesFolderUri)
            vm.openNoteEditor(null, NoteType.CHECKLIST)
            waitUntilMain { vm.activeNote.value != null }
            val note = vm.activeNote.value!!
            vm.setPendingNoteLocationRequest(note, exitAfter = true)
            val consumed = vm.consumePendingNoteLocationRequest()
            assertEquals(note.id, consumed?.first?.id)
            assertEquals(true, consumed?.second)
            assertNull(vm.consumePendingNoteLocationRequest())
        } finally {
            settingsJob.cancel()
        }
    }

    @Test
    fun `recent documents caps at 3 excludes Privadas and auto saves note on switch`() {
        val vm = NexoDeskViewModel(context.applicationContext as Application)
        val scope = CoroutineScope(Dispatchers.Main.immediate)
        val recentJob = scope.launch { vm.recentDocuments.collect {} }
        val notesJob = scope.launch { vm.notesUiState.collect {} }
        try {
            // Crear 2 notas normales y guardarlas
            vm.openNoteEditor(null, NoteType.TEXT)
            waitUntilMain { vm.activeNote.value != null }
            val n1 = vm.activeNote.value!!.id
            vm.updateActiveNote { it.copy(title = "Nota Uno", body = "Cuerpo 1") }
            vm.flushActiveNoteAutoSave()
            waitUntilMain { vm.recentDocuments.value.any { it.id == n1 } }

            vm.openNoteEditor(null, NoteType.TEXT)
            waitUntilMain { vm.activeNote.value != null && vm.activeNote.value!!.id != n1 }
            val n2 = vm.activeNote.value!!.id
            vm.updateActiveNote { it.copy(title = "Nota Dos", body = "Cuerpo 2 sin guardar manual") }
            // Sin flush manual: switchToRecentDocument debe autoguardar Nota Dos y abrir Nota Uno
            val targetN1 = vm.recentDocuments.value.first { it.id == n1 }
            vm.switchToRecentDocument(targetN1)
            waitUntilMain {
                val scr = vm.activeScreen.value
                scr is ActiveScreen.NoteEditor && scr.noteId == n1
            }
            waitUntilMain { vm.notesUiState.value.visibleNotes.any { it.id == n2 && it.title == "Nota Dos" } }
            assertTrue(vm.notesUiState.value.visibleNotes.any { it.id == n2 && it.title == "Nota Dos" })

            // Crear carpeta Privadas y verificar que una nota en ella no aparece en recientes
            vm.createNoteFolder("Privadas")
            waitUntilMain { vm.notesUiState.value.allFolders.any { it.name == "Privadas" } }
            val privFolderId = vm.notesUiState.value.allFolders.first { it.name == "Privadas" }.id
            vm.openNoteEditor(null, NoteType.TEXT)
            waitUntilMain { vm.activeNote.value != null && vm.activeNote.value!!.id != n1 && vm.activeNote.value!!.id != n2 }
            val privId = vm.activeNote.value!!.id
            vm.updateActiveNote { it.copy(title = "Secreto", body = "Privado", folderId = privFolderId) }
            vm.flushActiveNoteAutoSave()
            waitUntilMain { (vm.notesUiState.value.folderNoteCounts[privFolderId] ?: 0) >= 1 }
            assertFalse(vm.recentDocuments.value.any { it.id == privId })
            assertTrue(vm.recentDocuments.value.size <= 3)
        } finally {
            recentJob.cancel()
            notesJob.cancel()
        }
    }

    @Test
    fun `private folder is created by default protected and locks on exit`() {
        val vm = NexoDeskViewModel(context.applicationContext as Application)
        val scope = CoroutineScope(Dispatchers.Main.immediate)
        val notesJob = scope.launch { vm.notesUiState.collect {} }
        val settingsJob = scope.launch { vm.settingsFlow.collect {} }
        val unlockJob = scope.launch { vm.isPrivateFolderUnlocked.collect {} }
        try {
            waitUntilMain {
                vm.notesUiState.value.allFolders.any {
                    it.id == com.example.data.notes.NotesRepository.PRIVATE_FOLDER_ID && it.name == "Privadas"
                }
            }
            val privId = com.example.data.notes.NotesRepository.PRIVATE_FOLDER_ID
            assertFalse(vm.isPrivateFolderUnlocked.value)

            // No se puede renombrar ni borrar
            vm.renameNoteFolder(privId, "Otra")
            vm.deleteNoteFolder(privId, moveNotesToRoot = true)
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(100)
            assertTrue(vm.notesUiState.value.allFolders.any { it.id == privId && it.name == "Privadas" })

            // Configurar PIN y desbloquear
            val testPin = listOf("2", "4", "6", "8").joinToString("")
            vm.configurePrivateNotesPinAndUnlock(testPin)
            waitUntilMain { vm.isPrivateFolderUnlocked.value && vm.notesUiState.value.selectedFolderId == privId }
            assertTrue(vm.isPrivateFolderUnlocked.value)

            // Al salir de Privadas se bloquea automáticamente
            vm.setNoteFolderFilter(null)
            waitUntilMain { !vm.isPrivateFolderUnlocked.value }
            assertFalse(vm.isPrivateFolderUnlocked.value)

            // PIN incorrecto falla, PIN correcto desbloquea
            assertFalse(vm.unlockPrivateFolderWithPin("0000"))
            assertFalse(vm.isPrivateFolderUnlocked.value)
            assertTrue(vm.unlockPrivateFolderWithPin(testPin))
            assertTrue(vm.isPrivateFolderUnlocked.value)

            // lockPrivateFolder vuelve a bloquear
            vm.lockPrivateFolder()
            assertFalse(vm.isPrivateFolderUnlocked.value)
        } finally {
            notesJob.cancel()
            settingsJob.cancel()
            unlockJob.cancel()
        }
    }
}
