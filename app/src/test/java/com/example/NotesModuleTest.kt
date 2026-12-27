package com.example

import android.content.Context
import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.DocumentEntity
import com.example.data.NexoDeskDatabase
import com.example.data.notes.NotesRepository
import com.example.model.notes.Note
import com.example.model.notes.NoteChecklistItem
import com.example.model.notes.NoteColor
import com.example.model.notes.NoteDrawingPoint
import com.example.model.notes.NoteDrawingStroke
import com.example.model.notes.NoteExternalFormat
import com.example.model.notes.NoteFolder
import com.example.model.notes.NoteSection
import com.example.model.notes.NoteSortOrder
import com.example.model.notes.NoteType
import com.example.model.notes.NotesDomainRules
import com.example.viewmodel.BrowserHomeItem
import com.example.viewmodel.DocumentBrowserListRules
import com.example.viewmodel.DocumentFilter
import com.example.viewmodel.DocumentSortOrder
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
class NotesModuleTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
    }

    @Test
    fun `notes domain rules validate folders labels search normalization and pinned sorting`() {
        val fWork = NoteFolder(id = "f-work", name = "Trabajo", parentId = null)
        val fProj = NoteFolder(id = "f-proj", name = "Proyectos", parentId = "f-work")
        val folders = listOf(fWork, fProj)

        assertTrue(NotesDomainRules.validateFolderName("", null, folders).isFailure)
        assertTrue(NotesDomainRules.validateFolderName("Archivadas", null, folders).isFailure)
        assertTrue(NotesDomainRules.validateFolderName("trabajo", null, folders).isFailure)
        assertTrue(NotesDomainRules.validateFolderName("Proyectos", null, folders).isSuccess)

        val chain = NotesDomainRules.buildBreadcrumbChain("f-proj", folders)
        assertEquals(listOf("Trabajo", "Proyectos"), chain.map { it.name })
        assertEquals("Trabajo / Proyectos", NotesDomainRules.formatFolderPath("f-proj", folders))
        assertEquals(NotesDomainRules.ROOT_FOLDER_LABEL, NotesDomainRules.formatFolderPath(null, folders))

        val nOldPinned = Note(
            id = "n1",
            title = "Claves del servidor",
            body = "Revisión anual",
            color = NoteColor.SAND,
            isPinned = true,
            updatedAt = 1_000L
        )
        val nUnpinnedRoot = Note(
            id = "n0",
            title = "Lista semanal",
            body = "Notas raíz",
            isPinned = false,
            updatedAt = 9_500L
        )
        val nNewAccent = Note(
            id = "n2",
            title = "Reunión urgente",
            body = "Agenda del lunes",
            checklistItems = listOf(NoteChecklistItem(text = "Comprar café")),
            color = NoteColor.CORAL,
            folderId = "f-proj",
            labelIds = listOf("lbl-1"),
            isPinned = false,
            updatedAt = 9_000L
        )
        val nArchived = Note(
            id = "n3",
            title = "Reunión pasada",
            body = "Ya cerrada",
            isArchived = true,
            updatedAt = 8_000L
        )
        val all = listOf(nOldPinned, nUnpinnedRoot, nNewAccent, nArchived)

        // Anclada va primero aunque sea más antigua; notas dentro de subcarpeta no se mezclan en raíz sin búsqueda
        val activeDefault = NotesDomainRules.computeVisibleNotes(
            allNotes = all,
            section = NoteSection.ACTIVE,
            activeFolderId = null,
            activeLabelId = null,
            query = "",
            sortOrder = NoteSortOrder.PINNED_FIRST
        )
        assertEquals(listOf("n1", "n0"), activeDefault.map { it.id })

        // Al entrar en la subcarpeta f-proj muestra exactamente su nota
        val insideSubfolder = NotesDomainRules.computeVisibleNotes(
            allNotes = all,
            section = NoteSection.ACTIVE,
            activeFolderId = "f-proj",
            activeLabelId = null,
            query = "",
            sortOrder = NoteSortOrder.PINNED_FIRST
        )
        assertEquals(listOf("n2"), insideSubfolder.map { it.id })

        // Búsqueda ignora tildes/mayúsculas en título y checklist y excluye archivadas en sección ACTIVE
        val searchedRoot = NotesDomainRules.computeVisibleNotes(
            allNotes = all,
            section = NoteSection.ACTIVE,
            activeFolderId = null,
            activeLabelId = null,
            query = "cafe",
            sortOrder = NoteSortOrder.UPDATED_DESC
        )
        assertEquals(listOf("n2"), searchedRoot.map { it.id })

        val archivedList = NotesDomainRules.computeVisibleNotes(
            allNotes = all,
            section = NoteSection.ARCHIVED,
            activeFolderId = null,
            activeLabelId = null,
            query = "reunion",
            sortOrder = NoteSortOrder.UPDATED_DESC
        )
        assertEquals(listOf("n3"), archivedList.map { it.id })
    }

    @Test
    fun `notes repository persists notes drawing folders labels and moves content cleanly on folder delete`() = runTest {
        val db = Room.inMemoryDatabaseBuilder(context, NexoDeskDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = NotesRepository(context, db.notesDao())

            val parentFolder = repo.createFolder("Personal", null).getOrThrow()
            val childFolder = repo.createFolder("Viajes", parentFolder.id).getOrThrow()
            val label = repo.createLabel("Urgente", NoteColor.CORAL).getOrThrow()

            val strokes = listOf(
                NoteDrawingStroke(
                    colorArgb = android.graphics.Color.BLUE,
                    strokeWidthPx = 6f,
                    points = listOf(NoteDrawingPoint(0.1f, 0.2f), NoteDrawingPoint(0.8f, 0.7f))
                )
            )
            val pngPath = repo.renderDrawingToPngFile(strokes).getOrThrow()
            assertTrue(File(pngPath).exists())

            val created = repo.createQuickNote(
                title = "Billete tren",
                body = "Salida 14:30",
                checklistItems = listOf(NoteChecklistItem(text = "DNI", isChecked = true)),
                noteType = NoteType.DRAWING,
                color = NoteColor.MINT,
                folderId = parentFolder.id,
                labelIds = listOf(label.id),
                attachmentPath = pngPath,
                drawingStrokes = strokes
            ).getOrThrow()

            val reloaded = repo.getNoteById(created.id)!!
            assertEquals("Billete tren", reloaded.title)
            assertEquals(NoteColor.MINT, reloaded.color)
            assertEquals(1, reloaded.checklistItems.size)
            assertTrue(reloaded.checklistItems.first().isChecked)
            assertEquals(1, reloaded.drawingStrokes.size)
            assertEquals(listOf(label.id), reloaded.labelIds)

            // Al archivar pasa a Archivadas y se desancla
            repo.togglePin(created.id, true)
            repo.setArchived(created.id, true)
            assertTrue(repo.getNoteById(created.id)!!.isArchived)
            assertFalse(repo.getNoteById(created.id)!!.isPinned)
            repo.setArchived(created.id, false)

            // Eliminar carpeta con contenido mueve la nota y subcarpeta a la raíz sin borrarlas
            val (nCount, sCount) = repo.folderContentCount(parentFolder.id)
            assertEquals(1, nCount)
            assertEquals(1, sCount)
            repo.deleteFolder(parentFolder.id, moveContentsToRoot = true).getOrThrow()

            val foldersAfter = db.notesDao().getAllFoldersSnapshot()
            assertFalse(foldersAfter.any { it.id == parentFolder.id })
            val childAfter = foldersAfter.first { it.id == childFolder.id }
            assertNull(childAfter.parentId)
            val noteAfterFolderDelete = repo.getNoteById(created.id)!!
            assertNull(noteAfterFolderDelete.folderId)

            // Exportación para compartir como .txt y .md
            val txtFile = repo.exportNoteShareFile(noteAfterFolderDelete, NotesDomainRules.ROOT_FOLDER_LABEL, asMarkdown = false)
            assertTrue(txtFile.exists() && txtFile.readText().contains("Billete tren"))
            val mdFile = repo.exportNoteShareFile(noteAfterFolderDelete, NotesDomainRules.ROOT_FOLDER_LABEL, asMarkdown = true)
            assertTrue(mdFile.exists() && mdFile.readText().contains("[x] DNI"))
        } finally {
            db.close()
        }
    }

    @Test
    fun `unified home keeps pinned files and notes fixed on top supports manual order and isolates category filters`() {
        val fPinnedOld = sampleDoc("f1", "Contrato Fijo", "pdf", lastModified = 500L, isPinned = true, manualOrder = 2)
        val fNew = sampleDoc("f2", "Informe Nuevo", "docx", lastModified = 9_000L, isPinned = false, manualOrder = 0)
        val nPinned = Note(id = "n1", title = "Nota Fija", body = "Clave", isPinned = true, manualOrder = 0, updatedAt = 600L)
        val nUnpinned = Note(id = "n2", title = "Nota Suelta", body = "Lista", isPinned = false, manualOrder = 1, updatedAt = 8_000L)
        val nArchived = Note(id = "n3", title = "Nota Archivada", body = "Oculta", isArchived = true, updatedAt = 10_000L)

        val docs = listOf(fPinnedOld, fNew)
        val notes = listOf(nPinned, nUnpinned, nArchived)

        // Por fecha descendente: los anclados (nPinned, fPinnedOld) quedan arriba pese a ser antiguos
        val homeByDate = DocumentBrowserListRules.computeUnifiedHomeItems(
            visibleDocs = docs,
            allNotes = notes,
            query = "",
            filter = DocumentFilter.ALL,
            folder = null,
            sort = DocumentSortOrder.MODIFIED_DESC,
            isGridView = true
        )
        assertEquals(listOf("note:n1", "doc:f1", "doc:f2", "note:n2"), homeByDate.map { it.stableKey })

        // Orden manual: anclados arriba en orden manual, seguido de no anclados en orden manual (f2=0 antes que n2=1)
        val homeManual = DocumentBrowserListRules.computeUnifiedHomeItems(
            visibleDocs = docs,
            allNotes = notes,
            query = "",
            filter = DocumentFilter.ALL,
            folder = null,
            sort = DocumentSortOrder.MANUAL,
            isGridView = false
        )
        assertEquals(listOf("note:n1", "doc:f1", "doc:f2", "note:n2"), homeManual.map { it.stableKey })

        // Filtros específicos de archivo (p. ej. PDF) NO mezclan notas
        val pdfOnly = DocumentBrowserListRules.computeUnifiedHomeItems(
            visibleDocs = listOf(fPinnedOld),
            allNotes = notes,
            query = "",
            filter = DocumentFilter.PDF,
            folder = null,
            sort = DocumentSortOrder.MODIFIED_DESC,
            isGridView = false
        )
        assertTrue(pdfOnly.all { it is BrowserHomeItem.FileItem })
        assertEquals(listOf("doc:f1"), pdfOnly.map { it.stableKey })

        // La pantalla principal en Vista Previa limita a 15 elementos mientras Notas muestra todas las creadas
        val manyDocs = (1..10).map { idx ->
            sampleDoc("m-doc-$idx", "Doc $idx", "docx", lastModified = 100L + idx)
        }
        val manyNotes = (1..20).map { idx ->
            Note(id = "m-note-$idx", title = "Nota $idx", body = "Cuerpo $idx", updatedAt = 200L + idx)
        }
        val previewUnified = DocumentBrowserListRules.computeUnifiedHomeItems(
            visibleDocs = manyDocs,
            allNotes = manyNotes,
            query = "",
            filter = DocumentFilter.ALL,
            folder = null,
            sort = DocumentSortOrder.MODIFIED_DESC,
            isGridView = true
        )
        assertEquals(15, previewUnified.size)

        val allNotesInModule = NotesDomainRules.computeVisibleNotes(
            allNotes = manyNotes,
            section = NoteSection.ACTIVE,
            activeFolderId = null,
            activeLabelId = null,
            query = "",
            sortOrder = NoteSortOrder.PINNED_FIRST
        )
        assertEquals(20, allNotesInModule.size)
    }

    @Test
    fun `drag drop resolution respects pinned and unpinned zones and reorders freely`() {
        val items = listOf(
            BrowserHomeItem.FileItem(sampleDoc("p1", "Anclado 1", "pdf", 100L, isPinned = true)),
            BrowserHomeItem.NoteItem(Note(id = "np1", title = "Anclada 2", isPinned = true)),
            BrowserHomeItem.FileItem(sampleDoc("u1", "Libre 1", "docx", 200L, isPinned = false)),
            BrowserHomeItem.NoteItem(Note(id = "nu1", title = "Libre 2", isPinned = false)),
            BrowserHomeItem.FileItem(sampleDoc("u2", "Libre 3", "xlsx", 300L, isPinned = false))
        )
        val slots = items.indices.map { i ->
            val col = i % 3
            val row = i / 3
            DocumentBrowserListRules.VisibleSlotBounds(
                index = i,
                left = col * 100f,
                top = row * 120f,
                right = (col + 1) * 100f,
                bottom = (row + 1) * 120f
            )
        }

        // Arrastrar Libre 3 (índice 4) sobre Libre 1 (índice 2) lo mueve a posición 2 sin cruzar zona
        val validDrop = DocumentBrowserListRules.resolveDropTarget(
            items = items,
            startIndex = 4,
            dragCenterX = 250f,
            dragCenterY = 60f,
            visibleSlots = slots
        )
        assertEquals(2, validDrop.targetIndex)
        assertFalse(validDrop.crossedPinnedBoundary)

        val reorderedKeys = DocumentBrowserListRules.reorderKeysMovingIndex(
            keys = items.map { it.stableKey },
            fromIndex = 4,
            toIndex = validDrop.targetIndex
        )
        assertEquals(listOf("doc:p1", "note:np1", "doc:u2", "doc:u1", "note:nu1"), reorderedKeys)

        // Intentar arrastrar un elemento sin anclar (índice 4) hacia arriba de Anclado 1 (índice 0)
        val clampedDrop = DocumentBrowserListRules.resolveDropTarget(
            items = items,
            startIndex = 4,
            dragCenterX = 50f,
            dragCenterY = 50f,
            visibleSlots = slots
        )
        assertEquals(2, clampedDrop.targetIndex)
        assertTrue(clampedDrop.crossedPinnedBoundary)

        // Arrastrar un anclado (índice 0) sobre la zona sin anclar queda limitado al último anclado (índice 1)
        val pinnedDrop = DocumentBrowserListRules.resolveDropTarget(
            items = items,
            startIndex = 0,
            dragCenterX = 150f,
            dragCenterY = 180f,
            visibleSlots = slots
        )
        assertEquals(1, pinnedDrop.targetIndex)
        assertTrue(pinnedDrop.crossedPinnedBoundary)
    }

    @Test
    fun `notes external disk formats persist cleanly sync md txt png and clear link on duplicate`() = runTest {
        assertEquals(NoteExternalFormat.MD, NoteType.TEXT.defaultExternalFormat())
        assertEquals(NoteExternalFormat.MD, NoteType.CHECKLIST.defaultExternalFormat())
        assertEquals(NoteExternalFormat.MD, NoteType.VOICE.defaultExternalFormat())
        assertEquals(NoteExternalFormat.PNG, NoteType.DRAWING.defaultExternalFormat())
        assertEquals(NoteExternalFormat.PNG, NoteType.IMAGE.defaultExternalFormat())

        val suggestedDoc = NotesDomainRules.buildSuggestedExternalFileName(NoteType.TEXT, "Apuntes Clase", NoteExternalFormat.MD)
        assertEquals("Apuntes Clase.md", suggestedDoc)
        val suggestedDraw = NotesDomainRules.buildSuggestedExternalFileName(NoteType.DRAWING, "", NoteExternalFormat.PNG, 1_798_405_200_000L)
        assertTrue(suggestedDraw.startsWith("Dibujo_") && suggestedDraw.endsWith(".png"))

        val db = Room.inMemoryDatabaseBuilder(context, NexoDeskDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = NotesRepository(context, db.notesDao())
            val outMdFile = File(tempFolder.root, "nota_disco.md")
            val outPngFile = File(tempFolder.root, "dibujo_disco.png")

            val mdNote = repo.createQuickNote(
                title = "Compra",
                body = "Supermercado",
                checklistItems = listOf(NoteChecklistItem(text = "Pan", isChecked = true)),
                noteType = NoteType.CHECKLIST,
                externalUri = Uri.fromFile(outMdFile).toString(),
                externalFormat = "md",
                externalDisplayName = outMdFile.name
            ).getOrThrow()

            val syncedName = repo.syncNoteToExternalUri(mdNote, NotesDomainRules.ROOT_FOLDER_LABEL).getOrThrow()
            assertEquals("nota_disco.md", syncedName)
            val diskText = outMdFile.readText(Charsets.UTF_8)
            assertTrue(diskText.contains("# Compra"))
            assertTrue(diskText.contains("- [x] Pan"))

            val reloaded = repo.getNoteById(mdNote.id)!!
            assertEquals(Uri.fromFile(outMdFile).toString(), reloaded.externalUri)
            assertEquals("md", reloaded.externalFormat)

            // Al duplicar NO debe heredar la URI externa para no sobrescribir el archivo original
            val copy = repo.duplicateNote(reloaded).getOrThrow()
            assertNull(copy.externalUri)
            assertNull(copy.externalDisplayName)

            val drawNote = repo.createQuickNote(
                title = "Boceto",
                noteType = NoteType.DRAWING,
                drawingStrokes = listOf(
                    NoteDrawingStroke(
                        colorArgb = android.graphics.Color.RED,
                        strokeWidthPx = 8f,
                        points = listOf(NoteDrawingPoint(0.2f, 0.2f), NoteDrawingPoint(0.8f, 0.8f))
                    )
                ),
                externalUri = Uri.fromFile(outPngFile).toString(),
                externalFormat = "png",
                externalDisplayName = outPngFile.name
            ).getOrThrow()
            repo.syncNoteToExternalUri(drawNote, NotesDomainRules.ROOT_FOLDER_LABEL).getOrThrow()
            assertTrue(outPngFile.exists() && outPngFile.length() > 100L)
            val header = outPngFile.inputStream().use { ins -> ByteArray(4).also { ins.read(it) } }
            assertEquals(0x89.toByte(), header[0])
            assertEquals('P'.code.toByte(), header[1])
            assertEquals('N'.code.toByte(), header[2])
            assertEquals('G'.code.toByte(), header[3])
        } finally {
            db.close()
        }
    }

    private fun sampleDoc(
        id: String,
        title: String,
        ext: String,
        lastModified: Long,
        isPinned: Boolean = false,
        manualOrder: Int = 0
    ): DocumentEntity {
        val file = File(tempFolder.root, "$id.$ext")
        return DocumentEntity(
            id = id,
            title = title,
            fileName = "$id.$ext",
            filePath = file.absolutePath,
            formatExtension = ext,
            moduleName = "WRITER",
            sizeBytes = 1024L,
            lastModified = lastModified,
            isPinned = isPinned,
            manualOrder = manualOrder
        )
    }
}
