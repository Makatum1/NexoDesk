package com.example.viewmodel

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.DocumentEntity
import com.example.data.DocumentRepository
import com.example.data.NexoDeskDatabase
import com.example.data.SavedSignature
import com.example.data.UserPreferencesRepository
import com.example.data.UserSettings
import com.example.data.notes.NotesRepository
import com.example.model.notes.Note
import com.example.model.notes.NoteColor
import com.example.model.notes.NoteDrawingStroke
import com.example.model.notes.NoteExternalFormat
import com.example.model.notes.NoteFolder
import com.example.model.notes.NoteLabel
import com.example.model.notes.NoteSection
import com.example.model.notes.NoteSortOrder
import com.example.model.notes.NoteType
import com.example.model.notes.NotesDomainRules
import com.example.engine.PdfAddedImageItem
import com.example.engine.PdfAddedTextItem
import com.example.engine.PdfComparisonReport
import com.example.engine.PdfCompressionLevel
import com.example.engine.PdfConversionResult
import com.example.engine.PdfDocumentMetadata
import com.example.engine.PdfErrorKind
import com.example.engine.PdfImageExportFormat
import com.example.engine.PdfInkAnnotation
import com.example.engine.PdfPageSearchIndex
import com.example.engine.PdfPageSpec
import com.example.engine.PdfSearchEngine
import com.example.engine.PdfSearchMatch
import com.example.engine.PdfSignaturePlacement
import com.example.engine.PdfSplitMode
import com.example.engine.PdfTextModification
import com.example.engine.PdfTextStampAnnotation
import com.example.engine.PdfToDocxConverter
import com.example.engine.PdfWatermarkOptions
import com.example.engine.PaginatedDocumentResult
import com.example.engine.ScannedPage
import com.example.engine.WriterPaginator
import com.example.model.CalcWorkbook
import com.example.model.DocumentFormat
import com.example.model.ImpressPresentation
import com.example.model.OfficeModule
import com.example.model.ParagraphKind
import com.example.model.WriterBlock
import com.example.model.WriterDocument
import com.example.ui.theme.AppThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

enum class DocumentFilter(val spanishLabel: String) {
    ALL("Todos"),
    RECENT("Recientes"),
    FAVORITES("Favoritos"),
    WRITER("Texto"),
    CALC("Hojas de cálculo"),
    IMPRESS("Presentaciones"),
    PDF("PDF"),
    TRASH("Papelera")
}

enum class DocumentSortOrder(val spanishLabel: String) {
    MODIFIED_DESC("Más recientes"),
    NAME_ASC("Nombre (A–Z)"),
    SIZE_DESC("Mayor tamaño"),
    FORMAT("Formato"),
    MANUAL("Orden manual")
}

sealed interface ActiveScreen {
    data object Browser : ActiveScreen
    data object Notes : ActiveScreen
    data class NoteEditor(
        val noteId: String,
        val returnTo: ActiveScreen = Notes
    ) : ActiveScreen
    data object Templates : ActiveScreen
    data object Settings : ActiveScreen
    data object Scanner : ActiveScreen
    data class PdfTools(val initialPdf: DocumentEntity? = null) : ActiveScreen
    data class PdfOrganizer(val entity: DocumentEntity) : ActiveScreen
    data class WriterEditor(val entity: DocumentEntity) : ActiveScreen
    data class CalcEditor(val entity: DocumentEntity) : ActiveScreen
    data class ImpressEditor(val entity: DocumentEntity) : ActiveScreen
    data class PdfViewer(
        val entity: DocumentEntity,
        val startInAnnotateMode: Boolean = false,
        val startInEditMode: Boolean = false
    ) : ActiveScreen
}

internal object DocumentBrowserListRules {
    /**
     * Filtra, ordena (priorizando apertura/modificación más reciente), evita mostrar copias repetidas
     * del mismo documento dejando el más reciente primero y limita Vista Previa y Recientes a 15 elementos.
     */
    const val MAIN_PREVIEW_LIMIT = 15
    fun computeVisibleDocuments(
        allDocs: List<DocumentEntity>,
        query: String,
        filter: DocumentFilter,
        folder: String?,
        sort: DocumentSortOrder,
        isGridView: Boolean
    ): List<DocumentEntity> {
        val isPreviewScreen = filter == DocumentFilter.ALL &&
            isGridView &&
            folder == null

        val filtered = allDocs.filter { doc ->
            val matchesTrashAndFolder = if (filter == DocumentFilter.TRASH) {
                doc.isTrashed
            } else {
                !doc.isTrashed && (folder == null || doc.folderName.equals(folder, ignoreCase = true))
            }
            val matchesPreview = !isPreviewScreen || !doc.hiddenFromPreview
            val matchesFilter = when (filter) {
                DocumentFilter.ALL -> true
                DocumentFilter.RECENT -> true
                DocumentFilter.FAVORITES -> doc.isFavorite
                DocumentFilter.WRITER -> doc.module == OfficeModule.WRITER && doc.format != DocumentFormat.PDF
                DocumentFilter.CALC -> doc.module == OfficeModule.CALC
                DocumentFilter.IMPRESS -> doc.module == OfficeModule.IMPRESS
                DocumentFilter.PDF -> doc.format == DocumentFormat.PDF
                DocumentFilter.TRASH -> true
            }
            val foldedQuery = PdfSearchEngine.foldForTextMatch(query)
            val matchesQuery = foldedQuery.isEmpty() ||
                PdfSearchEngine.foldForTextMatch(doc.title).contains(foldedQuery) ||
                PdfSearchEngine.foldForTextMatch(doc.formatExtension).contains(foldedQuery) ||
                PdfSearchEngine.foldForTextMatch(doc.previewSnippet).contains(foldedQuery) ||
                PdfSearchEngine.foldForTextMatch(doc.folderName).contains(foldedQuery)
            matchesTrashAndFolder && matchesPreview && matchesFilter && matchesQuery
        }

        val sorted = when (sort) {
            DocumentSortOrder.MODIFIED_DESC -> filtered.sortedWith(
                compareByDescending<DocumentEntity> { it.isPinned }
                    .thenByDescending { maxOf(it.lastModified, it.lastOpenedAt) }
            )
            DocumentSortOrder.NAME_ASC -> filtered.sortedWith(
                compareByDescending<DocumentEntity> { it.isPinned }
                    .thenBy { it.title.lowercase() }
            )
            DocumentSortOrder.SIZE_DESC -> filtered.sortedWith(
                compareByDescending<DocumentEntity> { it.isPinned }
                    .thenByDescending { it.sizeBytes }
            )
            DocumentSortOrder.FORMAT -> filtered.sortedWith(
                compareByDescending<DocumentEntity> { it.isPinned }
                    .thenBy { it.formatExtension }
            )
            DocumentSortOrder.MANUAL -> filtered.sortedWith(
                compareByDescending<DocumentEntity> { it.isPinned }
                    .thenBy { it.manualOrder }
                    .thenByDescending { maxOf(it.lastModified, it.lastOpenedAt) }
            )
        }

        val isVistaPrevia = isPreviewScreen && query.isBlank()

        val shouldDeduplicate = isVistaPrevia ||
            filter == DocumentFilter.RECENT ||
            (filter != DocumentFilter.TRASH && query.isBlank())

        val deduplicated = if (shouldDeduplicate) {
            val newestFirst = filtered.sortedByDescending { maxOf(it.lastModified, it.lastOpenedAt) }
            val winningIds = HashMap<String, String>()
            for (doc in newestFirst) {
                val key = "${doc.title.trim().lowercase()}|${doc.formatExtension.lowercase()}"
                if (key !in winningIds) {
                    winningIds[key] = doc.id
                }
            }
            val keepIds = winningIds.values.toHashSet()
            sorted.filter { it.id in keepIds }
        } else {
            sorted
        }

        return if (isVistaPrevia || filter == DocumentFilter.RECENT) {
            val pinnedCount = deduplicated.count { it.isPinned }
            deduplicated.take(maxOf(MAIN_PREVIEW_LIMIT, pinnedCount))
        } else {
            deduplicated
        }
    }

    /**
     * Combina archivos y notas en la pantalla principal (Todos / Recientes sin carpeta)
     * manteniendo siempre los elementos anclados fijados arriba y respetando el orden elegido o manual.
     */
    fun computeUnifiedHomeItems(
        visibleDocs: List<DocumentEntity>,
        allNotes: List<Note>,
        query: String,
        filter: DocumentFilter,
        folder: String?,
        sort: DocumentSortOrder,
        isGridView: Boolean
    ): List<BrowserHomeItem> {
        val showNotesAlongsideFiles = (filter == DocumentFilter.ALL || filter == DocumentFilter.RECENT) &&
            folder == null
        if (!showNotesAlongsideFiles) {
            return visibleDocs.map { BrowserHomeItem.FileItem(it) }
        }
        val foldedQuery = PdfSearchEngine.foldForTextMatch(query)
        val visibleNotes = allNotes.filter { note ->
            !note.isTrashed && !note.isArchived && NotesDomainRules.matchesSearchQuery(note, foldedQuery)
        }
        val combined: List<BrowserHomeItem> =
            visibleDocs.map { BrowserHomeItem.FileItem(it) } + visibleNotes.map { BrowserHomeItem.NoteItem(it) }

        val comparator = when (sort) {
            DocumentSortOrder.MODIFIED_DESC -> compareByDescending<BrowserHomeItem> { it.isPinned }
                .thenByDescending { it.sortTimestamp }
            DocumentSortOrder.NAME_ASC -> compareByDescending<BrowserHomeItem> { it.isPinned }
                .thenBy { it.sortTitle }
            DocumentSortOrder.SIZE_DESC -> compareByDescending<BrowserHomeItem> { it.isPinned }
                .thenByDescending { (it as? BrowserHomeItem.FileItem)?.doc?.sizeBytes ?: -1L }
                .thenByDescending { it.sortTimestamp }
            DocumentSortOrder.FORMAT -> compareByDescending<BrowserHomeItem> { it.isPinned }
                .thenBy { (it as? BrowserHomeItem.FileItem)?.doc?.formatExtension ?: "nota" }
                .thenBy { it.sortTitle }
            DocumentSortOrder.MANUAL -> compareByDescending<BrowserHomeItem> { it.isPinned }
                .thenBy { it.manualOrder }
                .thenByDescending { it.sortTimestamp }
        }
        val sorted = combined.sortedWith(comparator)
        val isVistaPrevia = filter == DocumentFilter.ALL && isGridView && query.isBlank()
        return if (isVistaPrevia || filter == DocumentFilter.RECENT) {
            val pinnedCount = sorted.count { it.isPinned }
            sorted.take(maxOf(MAIN_PREVIEW_LIMIT, pinnedCount))
        } else {
            sorted
        }
    }

    data class VisibleSlotBounds(
        val index: Int,
        val left: Float,
        val top: Float,
        val right: Float,
        val bottom: Float
    ) {
        val centerX: Float get() = (left + right) / 2f
        val centerY: Float get() = (top + bottom) / 2f
        fun contains(x: Float, y: Float): Boolean = x in left..right && y in top..bottom
    }

    data class DragDropTargetResult(
        val targetIndex: Int,
        val crossedPinnedBoundary: Boolean
    )

    fun resolveDropTarget(
        items: List<BrowserHomeItem>,
        startIndex: Int,
        dragCenterX: Float,
        dragCenterY: Float,
        visibleSlots: List<VisibleSlotBounds>
    ): DragDropTargetResult {
        if (items.isEmpty() || startIndex !in items.indices) {
            return DragDropTargetResult(startIndex.coerceAtLeast(0), false)
        }
        val directHit = visibleSlots.firstOrNull { it.contains(dragCenterX, dragCenterY) }
        val rawIndex = directHit?.index ?: visibleSlots.minByOrNull { slot ->
            val dx = slot.centerX - dragCenterX
            val dy = slot.centerY - dragCenterY
            dx * dx + dy * dy
        }?.index ?: startIndex

        val pinnedCount = items.count { it.isPinned }
        val isDraggedPinned = items[startIndex].isPinned
        val minIdx = if (isDraggedPinned) 0 else pinnedCount
        val maxIdx = if (isDraggedPinned) (pinnedCount - 1).coerceAtLeast(0) else items.lastIndex
        val clamped = if (minIdx <= maxIdx) rawIndex.coerceIn(minIdx, maxIdx) else startIndex
        return DragDropTargetResult(
            targetIndex = clamped,
            crossedPinnedBoundary = rawIndex != clamped
        )
    }

    fun reorderKeysMovingIndex(
        keys: List<String>,
        fromIndex: Int,
        toIndex: Int
    ): List<String> {
        if (fromIndex !in keys.indices || toIndex !in keys.indices || fromIndex == toIndex) return keys
        val mutable = keys.toMutableList()
        val moved = mutable.removeAt(fromIndex)
        mutable.add(toIndex, moved)
        return mutable
    }
}

sealed interface BrowserHomeItem {
    val stableKey: String
    val isPinned: Boolean
    val manualOrder: Int
    val sortTimestamp: Long
    val sortTitle: String

    data class FileItem(val doc: DocumentEntity) : BrowserHomeItem {
        override val stableKey: String get() = "doc:${doc.id}"
        override val isPinned: Boolean get() = doc.isPinned
        override val manualOrder: Int get() = doc.manualOrder
        override val sortTimestamp: Long get() = maxOf(doc.lastModified, doc.lastOpenedAt)
        override val sortTitle: String get() = doc.title.lowercase()
    }

    data class NoteItem(val note: Note) : BrowserHomeItem {
        override val stableKey: String get() = "note:${note.id}"
        override val isPinned: Boolean get() = note.isPinned
        override val manualOrder: Int get() = note.manualOrder
        override val sortTimestamp: Long get() = note.updatedAt
        override val sortTitle: String get() = note.effectiveTitle().lowercase()
    }
}

sealed interface PdfOperationUiState {
    data object Idle : PdfOperationUiState
    data class InProgress(
        val title: String,
        val message: String,
        val current: Int = 0,
        val total: Int = 0
    ) : PdfOperationUiState

    data class Error(
        val title: String,
        val message: String
    ) : PdfOperationUiState
}

sealed interface PdfConversionUiState {
    data object Idle : PdfConversionUiState
    data class InProgress(
        val currentPage: Int,
        val totalPages: Int,
        val message: String
    ) : PdfConversionUiState

    data class Error(
        val kind: PdfErrorKind,
        val message: String,
        val sourceEntity: DocumentEntity
    ) : PdfConversionUiState
}

data class PendingExport(
    val entity: DocumentEntity,
    val asPdf: Boolean,
    val targetFormat: DocumentFormat = entity.format,
    val writerSnapshot: WriterDocument? = null,
    val calcSnapshot: CalcWorkbook? = null,
    val impressSnapshot: ImpressPresentation? = null
)

data class PdfViewerSearchState(
    val isSearchActive: Boolean = false,
    val searchQuery: String = "",
    val isIndexingText: Boolean = false,
    val hasIndexedDocument: Boolean = false,
    val hasSearchableText: Boolean = true,
    val extractionError: String? = null,
    val matches: List<PdfSearchMatch> = emptyList(),
    val currentMatchIndex: Int = 0
)

data class BrowserUiState(
    val documents: List<DocumentEntity> = emptyList(),
    val homeItems: List<BrowserHomeItem> = emptyList(),
    val noteFolders: List<NoteFolder> = emptyList(),
    val noteLabels: List<NoteLabel> = emptyList(),
    val searchQuery: String = "",
    val filter: DocumentFilter = DocumentFilter.ALL,
    val selectedFolder: String? = null,
    val sortOrder: DocumentSortOrder = DocumentSortOrder.MODIFIED_DESC,
    val settings: UserSettings = UserSettings(),
    val trashedCount: Int = 0,
    val isLoading: Boolean = false
)

data class NotesUiState(
    val visibleNotes: List<Note> = emptyList(),
    val allActiveNotesCount: Int = 0,
    val archivedCount: Int = 0,
    val trashedCount: Int = 0,
    val folders: List<NoteFolder> = emptyList(),
    val childFoldersOfActive: List<NoteFolder> = emptyList(),
    val noteCountsByFolder: Map<String, Int> = emptyMap(),
    val breadcrumb: List<NoteFolder> = emptyList(),
    val labels: List<NoteLabel> = emptyList(),
    val section: NoteSection = NoteSection.ACTIVE,
    val activeFolderId: String? = null,
    val activeLabelId: String? = null,
    val searchQuery: String = "",
    val sortOrder: NoteSortOrder = NoteSortOrder.PINNED_FIRST,
    val isGridView: Boolean = true
)

class NexoDeskViewModel(application: Application) : AndroidViewModel(application) {

    private val database = NexoDeskDatabase.getInstance(application)
    private val repository = DocumentRepository(application, database.documentDao())
    private val notesRepository = NotesRepository(application, database.notesDao())
    private val preferences = UserPreferencesRepository(application)

    private val _searchQuery = MutableStateFlow("")
    private val _filter = MutableStateFlow(DocumentFilter.ALL)
    private val _selectedFolder = MutableStateFlow<String?>(null)
    private val _sortOrder = MutableStateFlow(DocumentSortOrder.MODIFIED_DESC)
    private val _isLoading = MutableStateFlow(false)

    private val _notesSection = MutableStateFlow(NoteSection.ACTIVE)
    private val _notesFolderId = MutableStateFlow<String?>(null)
    private val _notesLabelId = MutableStateFlow<String?>(null)
    private val _notesSearchQuery = MutableStateFlow("")
    private val _notesSortOrder = MutableStateFlow(NoteSortOrder.PINNED_FIRST)
    private val _notesGridView = MutableStateFlow(true)
    private val _editingNoteId = MutableStateFlow<String?>(null)

    private val _activeScreen = MutableStateFlow<ActiveScreen>(ActiveScreen.Browser)
    val activeScreen: StateFlow<ActiveScreen> = _activeScreen.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _pendingExport = MutableStateFlow<PendingExport?>(null)
    val pendingExport: StateFlow<PendingExport?> = _pendingExport.asStateFlow()

    private val _pdfConversionState = MutableStateFlow<PdfConversionUiState>(PdfConversionUiState.Idle)
    val pdfConversionState: StateFlow<PdfConversionUiState> = _pdfConversionState.asStateFlow()

    private val _pdfOperationState = MutableStateFlow<PdfOperationUiState>(PdfOperationUiState.Idle)
    val pdfOperationState: StateFlow<PdfOperationUiState> = _pdfOperationState.asStateFlow()

    private val _isSavingScanPdf = MutableStateFlow(false)
    val isSavingScanPdf: StateFlow<Boolean> = _isSavingScanPdf.asStateFlow()

    private val _scanSaveProgressText = MutableStateFlow("")
    val scanSaveProgressText: StateFlow<String> = _scanSaveProgressText.asStateFlow()

    private val _editorZoomPercent = MutableStateFlow(100f)
    val editorZoomPercent: StateFlow<Float> = _editorZoomPercent.asStateFlow()

    private val _openRibbonMenuIndex = MutableStateFlow<Int?>(null)
    val openRibbonMenuIndex: StateFlow<Int?> = _openRibbonMenuIndex.asStateFlow()

    private val _pdfSearchState = MutableStateFlow(PdfViewerSearchState())
    val pdfSearchState: StateFlow<PdfViewerSearchState> = _pdfSearchState.asStateFlow()
    private var cachedPdfSearchPages: List<PdfPageSearchIndex> = emptyList()
    private var cachedPdfSearchFileKey: String = ""

    // Active Editor States + Undo/Redo stacks
    private val _writerDoc = MutableStateFlow<WriterDocument?>(null)
    val writerDoc: StateFlow<WriterDocument?> = _writerDoc.asStateFlow()
    private val _writerPagination = MutableStateFlow<PaginatedDocumentResult?>(null)
    val writerPagination: StateFlow<PaginatedDocumentResult?> = _writerPagination.asStateFlow()
    private val writerUndoStack = ArrayDeque<WriterDocument>()
    private val writerRedoStack = ArrayDeque<WriterDocument>()

    private val _calcWorkbook = MutableStateFlow<CalcWorkbook?>(null)
    val calcWorkbook: StateFlow<CalcWorkbook?> = _calcWorkbook.asStateFlow()
    private val calcUndoStack = ArrayDeque<CalcWorkbook>()
    private val calcRedoStack = ArrayDeque<CalcWorkbook>()

    private val _impressPresentation = MutableStateFlow<ImpressPresentation?>(null)
    val impressPresentation: StateFlow<ImpressPresentation?> = _impressPresentation.asStateFlow()
    private val impressUndoStack = ArrayDeque<ImpressPresentation>()
    private val impressRedoStack = ArrayDeque<ImpressPresentation>()

    private val _hasUnsavedChanges = MutableStateFlow(false)
    val hasUnsavedChanges: StateFlow<Boolean> = _hasUnsavedChanges.asStateFlow()

    private val _canUndo = MutableStateFlow(false)
    val canUndo: StateFlow<Boolean> = _canUndo.asStateFlow()

    private val _canRedo = MutableStateFlow(false)
    val canRedo: StateFlow<Boolean> = _canRedo.asStateFlow()

    val settingsFlow: StateFlow<UserSettings> = preferences.settings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = UserSettings()
    )

    val allPdfDocuments: StateFlow<List<DocumentEntity>> = combine(
        repository.documentsFlow,
        settingsFlow
    ) { docs, _ ->
        docs.filter { !it.isTrashed && it.format == DocumentFormat.PDF }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val allOfficeDocuments: StateFlow<List<DocumentEntity>> = combine(
        repository.documentsFlow,
        settingsFlow
    ) { docs, _ ->
        docs.filter { !it.isTrashed && it.format != DocumentFormat.PDF }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    private val notesDataBundleFlow = combine(
        notesRepository.notesFlow,
        notesRepository.foldersFlow,
        notesRepository.labelsFlow
    ) { notes, folders, labels ->
        Triple(notes, folders, labels)
    }

    val browserState: StateFlow<BrowserUiState> = combine(
        repository.documentsFlow,
        _searchQuery,
        _filter,
        _selectedFolder,
        _sortOrder,
        preferences.settings,
        _isLoading,
        notesDataBundleFlow
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val allDocs = values[0] as List<DocumentEntity>
        val query = values[1] as String
        val filter = values[2] as DocumentFilter
        val folder = values[3] as String?
        val sort = values[4] as DocumentSortOrder
        val settings = values[5] as UserSettings
        val loading = values[6] as Boolean
        @Suppress("UNCHECKED_CAST")
        val notesBundle = values[7] as Triple<List<Note>, List<NoteFolder>, List<NoteLabel>>
        val allNotes = notesBundle.first

        val trashedCount = allDocs.count { it.isTrashed }

        val filteredDocs = DocumentBrowserListRules.computeVisibleDocuments(
            allDocs = allDocs,
            query = query,
            filter = filter,
            folder = folder,
            sort = sort,
            isGridView = settings.isGridView
        )

        val homeItems = DocumentBrowserListRules.computeUnifiedHomeItems(
            visibleDocs = filteredDocs,
            allNotes = allNotes,
            query = query,
            filter = filter,
            folder = folder,
            sort = sort,
            isGridView = settings.isGridView
        )

        BrowserUiState(
            documents = filteredDocs,
            homeItems = homeItems,
            noteFolders = notesBundle.second,
            noteLabels = notesBundle.third,
            searchQuery = query,
            filter = filter,
            selectedFolder = if (filter == DocumentFilter.TRASH) null else folder,
            sortOrder = sort,
            settings = settings,
            trashedCount = trashedCount,
            isLoading = loading
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = BrowserUiState(isLoading = true)
    )

    private val notesScopeFilterFlow = combine(
        _notesSection,
        _notesFolderId,
        _notesLabelId
    ) { section, folderId, labelId ->
        Triple(section, folderId, labelId)
    }

    private val notesDisplayFilterFlow = combine(
        _notesSearchQuery,
        _notesSortOrder,
        _notesGridView
    ) { query, sort, isGrid ->
        Triple(query, sort, isGrid)
    }

    val notesState: StateFlow<NotesUiState> = combine(
        notesDataBundleFlow,
        notesScopeFilterFlow,
        notesDisplayFilterFlow
    ) { bundle, scopeVals, displayVals ->
        val allNotes = bundle.first
        val allFolders = bundle.second
        val allLabels = bundle.third
        val section = scopeVals.first
        val folderId = scopeVals.second
        val labelId = scopeVals.third
        val query = displayVals.first
        val sort = displayVals.second
        val isGrid = displayVals.third

        val validFolderId = folderId?.takeIf { fid -> allFolders.any { it.id == fid } }
        val activeNotes = allNotes.filter { !it.isTrashed && !it.isArchived }
        val archivedCount = allNotes.count { !it.isTrashed && it.isArchived }
        val trashedNotesCount = allNotes.count { it.isTrashed }

        val countsByFolder = mutableMapOf<String, Int>()
        val childrenByParent = allFolders.groupBy { it.parentId }
        fun countTree(fid: String, visited: MutableSet<String>): Int {
            if (!visited.add(fid)) return 0
            val direct = activeNotes.count { it.folderId == fid }
            val sub = childrenByParent[fid].orEmpty().sumOf { child -> countTree(child.id, visited) }
            val total = direct + sub
            countsByFolder[fid] = total
            return total
        }
        allFolders.forEach { folder ->
            if (folder.id !in countsByFolder) countTree(folder.id, mutableSetOf())
        }

        val childFolders = if (section == NoteSection.ACTIVE && query.isBlank() && labelId == null) {
            allFolders.filter { it.parentId == validFolderId }.sortedBy { it.name.lowercase() }
        } else {
            emptyList()
        }

        val visibleNotes = NotesDomainRules.computeVisibleNotes(
            allNotes = allNotes,
            section = section,
            activeFolderId = validFolderId,
            activeLabelId = labelId,
            query = query,
            sortOrder = sort
        )

        NotesUiState(
            visibleNotes = visibleNotes,
            allActiveNotesCount = activeNotes.size,
            archivedCount = archivedCount,
            trashedCount = trashedNotesCount,
            folders = allFolders,
            childFoldersOfActive = childFolders,
            noteCountsByFolder = countsByFolder,
            breadcrumb = NotesDomainRules.buildBreadcrumbChain(validFolderId, allFolders),
            labels = allLabels,
            section = section,
            activeFolderId = validFolderId,
            activeLabelId = labelId,
            searchQuery = query,
            sortOrder = sort,
            isGridView = isGrid
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = NotesUiState()
    )

    val activeEditingNote: StateFlow<Note?> = combine(
        notesRepository.notesFlow,
        _editingNoteId
    ) { notes, editingId ->
        if (editingId == null) null else notes.firstOrNull { it.id == editingId }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = null
    )

    init {
        viewModelScope.launch {
            repository.ensureStarterDocuments(settingsFlow.value.authorName)
        }
        viewModelScope.launch {
            _writerDoc.collectLatest { doc ->
                if (doc == null) {
                    _writerPagination.value = null
                } else {
                    _writerPagination.value = withContext(Dispatchers.Default) {
                        WriterPaginator.paginate(doc)
                    }
                }
            }
        }
    }

    fun openPdfSearch(pdfFile: File) {
        _pdfSearchState.update { it.copy(isSearchActive = true) }
        ensurePdfSearchIndexed(pdfFile, force = false)
    }

    fun closePdfSearch() {
        _pdfSearchState.value = PdfViewerSearchState()
    }

    private fun resetPdfSearchCache() {
        cachedPdfSearchPages = emptyList()
        cachedPdfSearchFileKey = ""
        _pdfSearchState.value = PdfViewerSearchState()
    }

    fun ensurePdfSearchIndexed(pdfFile: File, force: Boolean = false) {
        val fileKey = "${pdfFile.absolutePath}|${pdfFile.length()}|${pdfFile.lastModified()}"
        if (!force && fileKey == cachedPdfSearchFileKey && _pdfSearchState.value.hasIndexedDocument) {
            val currentQ = _pdfSearchState.value.searchQuery
            val recomputed = PdfSearchEngine.search(cachedPdfSearchPages, currentQ)
            _pdfSearchState.update {
                it.copy(
                    isIndexingText = false,
                    matches = recomputed,
                    currentMatchIndex = if (recomputed.isEmpty()) 0 else it.currentMatchIndex.coerceIn(0, recomputed.lastIndex)
                )
            }
            return
        }
        viewModelScope.launch {
            _pdfSearchState.update { it.copy(isIndexingText = true, extractionError = null) }
            val result = PdfSearchEngine.extractSearchIndex(getApplication(), pdfFile)
            result.onSuccess { extracted ->
                cachedPdfSearchPages = extracted.pages
                cachedPdfSearchFileKey = fileKey
                val currentQ = _pdfSearchState.value.searchQuery
                val found = PdfSearchEngine.search(extracted.pages, currentQ)
                _pdfSearchState.update {
                    it.copy(
                        isIndexingText = false,
                        hasIndexedDocument = true,
                        hasSearchableText = extracted.hasSearchableText,
                        extractionError = null,
                        matches = found,
                        currentMatchIndex = 0
                    )
                }
            }.onFailure { err ->
                cachedPdfSearchPages = emptyList()
                cachedPdfSearchFileKey = ""
                _pdfSearchState.update {
                    it.copy(
                        isIndexingText = false,
                        hasIndexedDocument = true,
                        hasSearchableText = false,
                        extractionError = err.localizedMessage ?: "No se pudo extraer texto del PDF.",
                        matches = emptyList(),
                        currentMatchIndex = 0
                    )
                }
            }
        }
    }

    fun setPdfSearchQuery(query: String) {
        val matches = PdfSearchEngine.search(cachedPdfSearchPages, query)
        _pdfSearchState.update {
            it.copy(
                searchQuery = query,
                matches = matches,
                currentMatchIndex = 0
            )
        }
    }

    fun nextPdfSearchMatch() {
        _pdfSearchState.update { state ->
            if (state.matches.isEmpty()) state
            else state.copy(currentMatchIndex = (state.currentMatchIndex + 1) % state.matches.size)
        }
    }

    fun previousPdfSearchMatch() {
        _pdfSearchState.update { state ->
            if (state.matches.isEmpty()) state
            else {
                val prev = (state.currentMatchIndex - 1 + state.matches.size) % state.matches.size
                state.copy(currentMatchIndex = prev)
            }
        }
    }

    fun consumeSnackbar() {
        _snackbarMessage.value = null
    }

    fun postMessage(msg: String) {
        _snackbarMessage.value = msg
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setFilter(filter: DocumentFilter) {
        _filter.value = filter
        if (filter == DocumentFilter.TRASH) {
            _selectedFolder.value = null
        }
    }

    fun setSelectedFolder(folderName: String?) {
        if (_filter.value == DocumentFilter.TRASH) {
            _filter.value = DocumentFilter.ALL
        }
        _selectedFolder.value = folderName
    }

    fun createCustomFolder(name: String) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            preferences.addCustomFolder(clean)
            _selectedFolder.value = clean
            if (_filter.value == DocumentFilter.TRASH) _filter.value = DocumentFilter.ALL
            _snackbarMessage.value = "Carpeta «$clean» creada"
        }
    }

    fun deleteCustomFolder(name: String) {
        viewModelScope.launch {
            repository.clearFolderFromDocuments(name)
            preferences.removeCustomFolder(name)
            if (_selectedFolder.value.equals(name, ignoreCase = true)) {
                _selectedFolder.value = null
            }
            _snackbarMessage.value = "Carpeta «$name» eliminada (sus archivos siguen en Todos)"
        }
    }

    fun moveDocumentToFolder(entity: DocumentEntity, folderName: String) {
        viewModelScope.launch {
            val clean = folderName.trim()
            if (clean.isNotEmpty()) {
                preferences.addCustomFolder(clean)
            }
            repository.moveDocumentToFolder(entity, clean)
            _snackbarMessage.value = if (clean.isEmpty()) {
                "«${entity.title}» movido fuera de carpetas"
            } else {
                "«${entity.title}» movido a «$clean»"
            }
        }
    }

    fun saveReusableSignature(name: String, strokes: List<List<Pair<Float, Float>>>, colorArgb: Int) {
        if (strokes.isEmpty()) return
        viewModelScope.launch {
            val sig = SavedSignature(
                name = name.trim().ifEmpty { "Mi firma" },
                strokes = strokes,
                colorArgb = colorArgb
            )
            preferences.saveSignature(sig)
            _snackbarMessage.value = "Firma «${sig.name}» guardada para usar en 1 toque"
        }
    }

    fun deleteReusableSignature(signatureId: String) {
        viewModelScope.launch {
            preferences.deleteSignature(signatureId)
        }
    }

    fun configureAppLock(enabled: Boolean, newPin: String?, useBiometric: Boolean) {
        viewModelScope.launch {
            preferences.configureAppLock(enabled, newPin, useBiometric)
            _snackbarMessage.value = if (enabled) {
                "Bloqueo de seguridad activado"
            } else {
                "Bloqueo de seguridad desactivado"
            }
        }
    }

    fun verifyAppLockPin(pin: String): Boolean {
        return UserPreferencesRepository.verifyPin(pin, settingsFlow.value.appLockPinHash)
    }

    fun setSortOrder(order: DocumentSortOrder) {
        _sortOrder.value = order
    }

    fun toggleGridView() {
        viewModelScope.launch {
            preferences.setGridView(!settingsFlow.value.isGridView)
        }
    }

    fun setThemeMode(mode: AppThemeMode) {
        viewModelScope.launch { preferences.setThemeMode(mode) }
    }

    fun setPreferOdf(preferOdf: Boolean) {
        viewModelScope.launch { preferences.setPreferOdfFormat(preferOdf) }
    }

    fun setAutoSave(enabled: Boolean) {
        viewModelScope.launch { preferences.setAutoSaveEnabled(enabled) }
    }

    fun setAuthorName(name: String) {
        viewModelScope.launch { preferences.setAuthorName(name) }
    }

    fun setShowFormattingMarks(show: Boolean) {
        viewModelScope.launch { preferences.setShowFormattingMarks(show) }
    }

    fun setEditorZoomPercent(percent: Float) {
        _editorZoomPercent.value = percent.coerceIn(50f, 300f)
    }

    fun toggleRibbonMenu(index: Int) {
        _openRibbonMenuIndex.value = if (_openRibbonMenuIndex.value == index) null else index
    }

    fun closeRibbonMenu() {
        _openRibbonMenuIndex.value = null
    }

    fun navigateToBrowser() {
        viewModelScope.launch {
            if (_hasUnsavedChanges.value && settingsFlow.value.autoSaveEnabled) {
                saveActiveDocument(silent = true)
            }
            _openRibbonMenuIndex.value = null
            _activeScreen.value = ActiveScreen.Browser
            _writerDoc.value = null
            _calcWorkbook.value = null
            _impressPresentation.value = null
            _hasUnsavedChanges.value = false
            clearUndoRedo()
            resetPdfSearchCache()
        }
    }

    fun discardAndNavigateToBrowser() {
        _openRibbonMenuIndex.value = null
        _activeScreen.value = ActiveScreen.Browser
        _writerDoc.value = null
        _calcWorkbook.value = null
        _impressPresentation.value = null
        _hasUnsavedChanges.value = false
        clearUndoRedo()
        resetPdfSearchCache()
    }

    fun navigateToTemplates() {
        _activeScreen.value = ActiveScreen.Templates
    }

    fun navigateToNotes() {
        _openRibbonMenuIndex.value = null
        _activeScreen.value = ActiveScreen.Notes
    }

    fun openNoteEditor(noteId: String, returnTo: ActiveScreen = _activeScreen.value) {
        _editingNoteId.value = noteId
        val resolvedReturn = when (returnTo) {
            is ActiveScreen.NoteEditor -> returnTo.returnTo
            ActiveScreen.Browser -> ActiveScreen.Browser
            else -> ActiveScreen.Notes
        }
        _activeScreen.value = ActiveScreen.NoteEditor(noteId = noteId, returnTo = resolvedReturn)
    }

    fun navigateBackFromNoteEditor() {
        val current = _activeScreen.value
        val target = if (current is ActiveScreen.NoteEditor) current.returnTo else ActiveScreen.Notes
        _editingNoteId.value = null
        _activeScreen.value = target
    }

    fun navigateBackFromNotes() {
        val currentFolder = _notesFolderId.value
        when {
            _notesSection.value != NoteSection.ACTIVE -> _notesSection.value = NoteSection.ACTIVE
            currentFolder != null -> {
                val parentId = notesState.value.folders.firstOrNull { it.id == currentFolder }?.parentId
                _notesFolderId.value = parentId
            }
            else -> _activeScreen.value = ActiveScreen.Browser
        }
    }

    fun navigateToSettings() {
        _activeScreen.value = ActiveScreen.Settings
    }

    fun navigateToScanner() {
        _activeScreen.value = ActiveScreen.Scanner
    }

    fun navigateToPdfTools(initialPdf: DocumentEntity? = null) {
        _activeScreen.value = ActiveScreen.PdfTools(initialPdf)
    }

    fun navigateToPdfOrganizer(entity: DocumentEntity) {
        _activeScreen.value = ActiveScreen.PdfOrganizer(entity)
    }

    fun openPdfInAnnotateMode(entity: DocumentEntity) {
        clearUndoRedo()
        _hasUnsavedChanges.value = false
        _openRibbonMenuIndex.value = null
        resetPdfSearchCache()
        viewModelScope.launch { runCatching { repository.markDocumentOpened(entity.id) } }
        _activeScreen.value = ActiveScreen.PdfViewer(entity, startInAnnotateMode = true, startInEditMode = false)
    }

    fun openPdfInEditMode(entity: DocumentEntity) {
        clearUndoRedo()
        _hasUnsavedChanges.value = false
        _openRibbonMenuIndex.value = null
        resetPdfSearchCache()
        viewModelScope.launch { runCatching { repository.markDocumentOpened(entity.id) } }
        _activeScreen.value = ActiveScreen.PdfViewer(entity, startInAnnotateMode = false, startInEditMode = true)
    }

    fun dismissPdfOperationError() {
        _pdfOperationState.value = PdfOperationUiState.Idle
    }

    fun importExternalPdfForToolbox(uri: Uri, onImported: (DocumentEntity) -> Unit) {
        viewModelScope.launch {
            runCatching {
                val imported = repository.importFromUri(uri)
                if (imported.format != DocumentFormat.PDF) {
                    throw IllegalArgumentException("El archivo seleccionado no es un PDF.")
                }
                imported
            }.onSuccess { entity ->
                _snackbarMessage.value = "PDF añadido: ${entity.title}.pdf"
                onImported(entity)
            }.onFailure { err ->
                _snackbarMessage.value = err.localizedMessage ?: "No se pudo importar el PDF."
            }
        }
    }

    private fun runPdfOperation(
        title: String,
        initialMessage: String,
        block: suspend (updateProgress: (Int, Int, String) -> Unit) -> Unit
    ) {
        if (_pdfOperationState.value is PdfOperationUiState.InProgress) return
        viewModelScope.launch {
            _pdfOperationState.value = PdfOperationUiState.InProgress(title, initialMessage)
            runCatching {
                block { cur, tot, msg ->
                    _pdfOperationState.value = PdfOperationUiState.InProgress(title, msg, cur, tot)
                }
            }.onSuccess {
                _pdfOperationState.value = PdfOperationUiState.Idle
            }.onFailure { err ->
                _pdfOperationState.value = PdfOperationUiState.Error(
                    title = title,
                    message = err.localizedMessage ?: "No se pudo completar la operación sobre el PDF."
                )
            }
        }
    }

    fun mergePdfDocuments(
        sources: List<DocumentEntity>,
        outputTitle: String,
        openResult: Boolean = true
    ) {
        runPdfOperation("Uniendo archivos PDF", "Preparando ${sources.size} documentos…") { progress ->
            val merged = repository.mergePdfDocuments(sources, outputTitle) { cur, tot ->
                progress(cur, tot, "Combinando archivo $cur de $tot…")
            }
            _snackbarMessage.value = "PDF unido creado: ${merged.title}.pdf"
            if (openResult) openDocument(merged)
        }
    }

    fun splitPdfDocument(
        source: DocumentEntity,
        mode: PdfSplitMode,
        outputBaseTitle: String,
        openFirstResult: Boolean = true
    ) {
        runPdfOperation("Dividiendo PDF", "Extrayendo páginas de «${source.title}»…") { progress ->
            val parts = repository.splitPdfDocument(source, mode, outputBaseTitle) { cur, tot ->
                progress(cur, tot, "Generando archivo $cur de $tot…")
            }
            _snackbarMessage.value = if (parts.size == 1) {
                "PDF extraído guardado: ${parts.first().title}.pdf"
            } else {
                "PDF dividido en ${parts.size} archivos guardados en NexoDesk"
            }
            if (openFirstResult && parts.isNotEmpty()) {
                openDocument(parts.first())
            }
        }
    }

    fun organizePdfDocument(
        source: DocumentEntity,
        pageSpecs: List<PdfPageSpec>,
        overwriteExisting: Boolean,
        newTitle: String? = null
    ) {
        runPdfOperation("Organizando páginas", "Aplicando cambios de orden y rotación…") { _ ->
            val saved = repository.organizePdfDocument(source, pageSpecs, overwriteExisting, newTitle)
            _snackbarMessage.value = "Páginas actualizadas en «${saved.title}.pdf» (${pageSpecs.size} págs.)"
            _activeScreen.value = ActiveScreen.PdfViewer(saved, startInAnnotateMode = false)
        }
    }

    fun annotateOrMarkPdfDocument(
        source: DocumentEntity,
        inkStrokes: List<PdfInkAnnotation>,
        textStamps: List<PdfTextStampAnnotation>,
        signatures: List<PdfSignaturePlacement> = emptyList(),
        watermark: PdfWatermarkOptions?,
        overwriteExisting: Boolean,
        newTitle: String? = null
    ) {
        runPdfOperation("Guardando cambios en PDF", "Incrustando trazos, firmas, textos y marcas…") { _ ->
            val saved = repository.annotateOrMarkPdfDocument(
                source = source,
                inkStrokes = inkStrokes,
                textStamps = textStamps,
                signatures = signatures,
                watermark = watermark,
                overwriteExisting = overwriteExisting,
                newTitle = newTitle
            )
            _snackbarMessage.value = "PDF guardado: ${saved.title}.pdf"
            resetPdfSearchCache()
            _activeScreen.value = ActiveScreen.PdfViewer(saved, startInAnnotateMode = false, startInEditMode = false)
        }
    }

    fun editPdfDocument(
        source: DocumentEntity,
        modifications: List<PdfTextModification>,
        addedTexts: List<PdfAddedTextItem>,
        addedImages: List<PdfAddedImageItem>,
        metadataUpdate: PdfDocumentMetadata?,
        overwriteExisting: Boolean,
        newTitle: String? = null
    ) {
        runPdfOperation("Editando documento PDF", "Aplicando cambios de texto, imágenes e información…") { _ ->
            val saved = repository.editPdfDocument(
                source = source,
                modifications = modifications,
                addedTexts = addedTexts,
                addedImages = addedImages,
                metadataUpdate = metadataUpdate,
                overwriteExisting = overwriteExisting,
                newTitle = newTitle
            )
            _snackbarMessage.value = "PDF actualizado: ${saved.title}.pdf"
            resetPdfSearchCache()
            _activeScreen.value = ActiveScreen.PdfViewer(saved, startInAnnotateMode = false, startInEditMode = false)
        }
    }

    fun createPdfFromImages(
        uris: List<Uri>,
        title: String,
        makeSearchableWithOcr: Boolean = true
    ) {
        runPdfOperation("Creando PDF desde imágenes", "Procesando ${uris.size} imagen(es)…") { progress ->
            val created = repository.createPdfFromImages(uris, title, makeSearchableWithOcr) { cur, tot ->
                progress(cur, tot, "Convirtiendo imagen $cur de $tot…")
            }
            _snackbarMessage.value = "PDF creado: ${created.title}.pdf"
            openDocument(created)
        }
    }

    fun exportPdfToImages(
        source: DocumentEntity,
        pageIndices0Based: List<Int>?,
        format: PdfImageExportFormat,
        onReadyToShareIfNeeded: (Intent) -> Unit
    ) {
        runPdfOperation("Exportando páginas a ${format.extension.uppercase()}", "Renderizando páginas…") { progress ->
            val (files, galleryCount) = repository.exportPdfPagesToGalleryImages(source, pageIndices0Based, format) { cur, tot ->
                progress(cur, tot, "Exportando imagen $cur de $tot…")
            }
            if (galleryCount > 0) {
                _snackbarMessage.value = "Guardadas $galleryCount imagen(es) en Imágenes/NexoDesk"
            } else if (files.isNotEmpty()) {
                val ctx = getApplication<Application>()
                val uris = ArrayList<Uri>(files.map {
                    FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", it)
                })
                val shareIntent = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                    type = if (format == PdfImageExportFormat.PNG) "image/png" else "image/jpeg"
                    putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                onReadyToShareIfNeeded(Intent.createChooser(shareIntent, "Guardar o compartir imágenes"))
                _snackbarMessage.value = "Exportadas ${files.size} imagen(es)"
            }
        }
    }

    fun makePdfSearchableWithOcr(
        source: DocumentEntity,
        overwriteExisting: Boolean,
        newTitle: String? = null
    ) {
        runPdfOperation("Aplicando OCR buscable", "Reconociendo texto en páginas…") { progress ->
            val (saved, lineCount) = repository.makePdfSearchableWithOcr(source, overwriteExisting, newTitle) { cur, tot ->
                progress(cur, tot, "Analizando página $cur de $tot…")
            }
            _snackbarMessage.value = "OCR aplicado ($lineCount líneas detectadas): ${saved.title}.pdf"
            _activeScreen.value = ActiveScreen.PdfViewer(saved, startInAnnotateMode = false)
        }
    }

    fun fillPdfAcroForm(
        source: DocumentEntity,
        textValues: Map<String, String>,
        checkValues: Map<String, Boolean>,
        flatten: Boolean,
        overwriteExisting: Boolean,
        newTitle: String? = null
    ) {
        runPdfOperation("Guardando formulario PDF", "Rellenando campos interactivos…") { _ ->
            val saved = repository.fillPdfAcroForm(
                source = source,
                textValues = textValues,
                checkValues = checkValues,
                flatten = flatten,
                overwriteExisting = overwriteExisting,
                newTitle = newTitle
            )
            _snackbarMessage.value = "Formulario guardado en «${saved.title}.pdf»"
            _activeScreen.value = ActiveScreen.PdfViewer(saved, startInAnnotateMode = false)
        }
    }

    fun comparePdfDocuments(
        docA: DocumentEntity,
        docB: DocumentEntity,
        onResult: (PdfComparisonReport) -> Unit
    ) {
        runPdfOperation("Comparando PDFs", "Analizando diferencias entre «${docA.title}» y «${docB.title}»…") { _ ->
            val report = repository.comparePdfDocuments(docA, docB)
            onResult(report)
        }
    }

    fun saveAiTextAsWriterDocument(title: String, bodyText: String) {
        viewModelScope.launch {
            runCatching {
                val fmt = if (settingsFlow.value.preferOdfFormat) DocumentFormat.ODT else DocumentFormat.DOCX
                val created = repository.createFromTemplate(
                    templateId = "writer_blank",
                    title = title.ifBlank { "Resumen IA" },
                    format = fmt,
                    author = settingsFlow.value.authorName
                )
                val blocks = listOf(
                    WriterBlock.Paragraph(
                        text = title.ifBlank { "Resumen IA" },
                        kind = ParagraphKind.HEADING_1
                    )
                ) + bodyText.lines().map { line ->
                    WriterBlock.Paragraph(text = line)
                }
                val saved = repository.saveWriterDocument(
                    created,
                    WriterDocument(title = created.title, format = fmt, blocks = blocks)
                )
                openDocument(saved)
            }.onFailure {
                _snackbarMessage.value = "No se pudo guardar el documento: ${it.localizedMessage}"
            }
        }
    }

    fun compressPdfDocument(
        source: DocumentEntity,
        level: PdfCompressionLevel,
        outputTitle: String,
        openResult: Boolean = true
    ) {
        runPdfOperation("Comprimiendo PDF", "Optimizando imágenes del documento…") { _ ->
            val (created, stats) = repository.compressPdfDocument(source, level, outputTitle)
            val savedPct = if (stats.originalBytes > 0L) {
                (((stats.originalBytes - stats.compressedBytes).coerceAtLeast(0L) * 100.0) / stats.originalBytes).toInt()
            } else 0
            _snackbarMessage.value = if (savedPct > 0) {
                "PDF comprimido guardado (-$savedPct%): ${created.title}.pdf"
            } else {
                "PDF optimizado guardado: ${created.title}.pdf"
            }
            if (openResult) openDocument(created)
        }
    }

    fun protectPdfDocument(
        source: DocumentEntity,
        password: String,
        allowPrinting: Boolean,
        allowCopying: Boolean,
        outputTitle: String
    ) {
        runPdfOperation("Protegiendo PDF", "Aplicando cifrado AES-128…") { _ ->
            val protectedEntity = repository.protectPdfDocument(
                source = source,
                password = password,
                allowPrinting = allowPrinting,
                allowCopying = allowCopying,
                outputTitle = outputTitle
            )
            _snackbarMessage.value = "PDF protegido creado: ${protectedEntity.title}.pdf"
        }
    }

    fun unlockPdfDocument(
        source: DocumentEntity,
        password: String,
        outputTitle: String,
        openResult: Boolean = true
    ) {
        runPdfOperation("Desbloqueando PDF", "Verificando contraseña…") { _ ->
            val unlocked = repository.unlockPdfDocument(source, password, outputTitle)
            _snackbarMessage.value = "PDF desbloqueado: ${unlocked.title}.pdf"
            if (openResult) openDocument(unlocked)
        }
    }

    fun convertOfficeToPdfInLibrary(source: DocumentEntity) {
        runPdfOperation("Convirtiendo a PDF", "Exportando «${source.title}»…") { _ ->
            val pdfEntity = repository.saveOfficeDocumentAsPdfInLibrary(source)
            _snackbarMessage.value = "PDF generado: ${pdfEntity.title}.pdf"
            openDocument(pdfEntity)
        }
    }

    fun saveScannedPdf(
        title: String,
        pages: List<ScannedPage>,
        convertToDocxAfter: Boolean,
        makeSearchableWithOcr: Boolean = true
    ) {
        if (pages.isEmpty() || _isSavingScanPdf.value) return
        viewModelScope.launch {
            _isSavingScanPdf.value = true
            _scanSaveProgressText.value = "Preparando páginas escaneadas…"
            runCatching {
                repository.saveScannedPdfDocument(title, pages, makeSearchableWithOcr) { current, total ->
                    _scanSaveProgressText.value = "Procesando página $current de $total…"
                }
            }.onSuccess { savedPdf ->
                _isSavingScanPdf.value = false
                _scanSaveProgressText.value = ""
                _snackbarMessage.value = "PDF escaneado guardado: ${savedPdf.title}.pdf"
                openDocument(savedPdf)
                if (convertToDocxAfter) {
                    convertPdfToDocx(savedPdf)
                }
            }.onFailure { err ->
                _isSavingScanPdf.value = false
                _scanSaveProgressText.value = ""
                _snackbarMessage.value = "Error al guardar el escaneo: ${err.localizedMessage ?: "error inesperado"}"
            }
        }
    }

    fun switchToModule(module: OfficeModule) {
        viewModelScope.launch {
            if (_hasUnsavedChanges.value && settingsFlow.value.autoSaveEnabled) {
                saveActiveDocument(silent = true)
            }
            val existing = browserState.value.documents
                .filter { it.module == module && it.format != DocumentFormat.PDF }
                .maxByOrNull { it.lastModified }
            if (existing != null) {
                openDocument(existing)
            } else {
                val preferOdf = settingsFlow.value.preferOdfFormat
                val fmt = if (preferOdf) module.defaultOdfFormat else module.defaultMsFormat
                val defaultTitle = when (module) {
                    OfficeModule.WRITER -> "Documento sin título"
                    OfficeModule.CALC -> "Hoja de cálculo"
                    OfficeModule.IMPRESS -> "Presentación sin título"
                }
                createNewDocument(module, defaultTitle, fmt)
            }
        }
    }

    fun updateActiveTitle(newTitle: String) {
        val clean = newTitle.ifBlank { "Sin título" }
        when (val screen = _activeScreen.value) {
            is ActiveScreen.WriterEditor -> {
                _writerDoc.update { it?.copy(title = clean) }
                _activeScreen.value = ActiveScreen.WriterEditor(screen.entity.copy(title = clean))
                _hasUnsavedChanges.value = true
            }
            is ActiveScreen.CalcEditor -> {
                _calcWorkbook.update { it?.copy(title = clean) }
                _activeScreen.value = ActiveScreen.CalcEditor(screen.entity.copy(title = clean))
                _hasUnsavedChanges.value = true
            }
            is ActiveScreen.ImpressEditor -> {
                _impressPresentation.update { it?.copy(title = clean) }
                _activeScreen.value = ActiveScreen.ImpressEditor(screen.entity.copy(title = clean))
                _hasUnsavedChanges.value = true
            }
            else -> Unit
        }
    }

    fun createNewDocument(
        module: OfficeModule,
        title: String,
        format: DocumentFormat,
        templateId: String = defaultTemplateFor(module)
    ) {
        viewModelScope.launch {
            _isLoading.value = true
            runCatching {
                val created = repository.createFromTemplate(
                    templateId = templateId,
                    title = title,
                    format = format,
                    author = settingsFlow.value.authorName
                )
                openDocument(created)
            }.onFailure {
                _snackbarMessage.value = "Error al crear el documento: ${it.localizedMessage}"
            }
            _isLoading.value = false
        }
    }

    fun openDocument(entity: DocumentEntity) {
        viewModelScope.launch {
            _isLoading.value = true
            clearUndoRedo()
            _hasUnsavedChanges.value = false
            _openRibbonMenuIndex.value = null
            resetPdfSearchCache()
            runCatching {
                repository.markDocumentOpened(entity.id)
                val openedEntity = entity.copy(lastOpenedAt = System.currentTimeMillis())
                if (openedEntity.format == DocumentFormat.PDF) {
                    _activeScreen.value = ActiveScreen.PdfViewer(openedEntity)
                } else {
                    when (openedEntity.module) {
                        OfficeModule.WRITER -> {
                            val loaded = repository.loadWriterDocument(openedEntity)
                            _writerPagination.value = withContext(Dispatchers.Default) {
                                WriterPaginator.paginate(loaded)
                            }
                            _writerDoc.value = loaded
                            _activeScreen.value = ActiveScreen.WriterEditor(openedEntity)
                        }
                        OfficeModule.CALC -> {
                            _calcWorkbook.value = repository.loadCalcWorkbook(openedEntity)
                            _activeScreen.value = ActiveScreen.CalcEditor(openedEntity)
                        }
                        OfficeModule.IMPRESS -> {
                            _impressPresentation.value = repository.loadImpressPresentation(openedEntity)
                            _activeScreen.value = ActiveScreen.ImpressEditor(openedEntity)
                        }
                    }
                }
            }.onFailure {
                _snackbarMessage.value = "No se pudo abrir «${entity.title}»: ${it.localizedMessage}"
            }
            _isLoading.value = false
        }
    }

    fun importExternalUri(uri: Uri, expectedModule: OfficeModule? = null) {
        viewModelScope.launch {
            _isLoading.value = true
            runCatching {
                val imported = repository.importFromUri(uri, expectedModule)
                _snackbarMessage.value = "Archivo importado: ${imported.title}.${imported.formatExtension}"
                openDocument(imported)
            }.onFailure {
                _snackbarMessage.value = "No se pudo abrir el archivo: ${it.localizedMessage}"
            }
            _isLoading.value = false
        }
    }

    // ==================== WRITER MUTATIONS ====================

    fun updateWriterDocument(transform: (WriterDocument) -> WriterDocument) {
        val current = _writerDoc.value ?: return
        val next = transform(current)
        if (next == current) return
        if (writerUndoStack.size >= 40) writerUndoStack.removeFirst()
        writerUndoStack.addLast(current)
        writerRedoStack.clear()
        _writerDoc.value = next
        _hasUnsavedChanges.value = true
        syncUndoRedoFlags()
    }

    // ==================== CALC MUTATIONS ====================

    fun updateCalcWorkbook(transform: (CalcWorkbook) -> CalcWorkbook) {
        val current = _calcWorkbook.value ?: return
        val next = transform(current)
        if (next == current) return
        if (calcUndoStack.size >= 40) calcUndoStack.removeFirst()
        calcUndoStack.addLast(current)
        calcRedoStack.clear()
        _calcWorkbook.value = next
        _hasUnsavedChanges.value = true
        syncUndoRedoFlags()
    }

    // ==================== IMPRESS MUTATIONS ====================

    fun updateImpressPresentation(transform: (ImpressPresentation) -> ImpressPresentation) {
        val current = _impressPresentation.value ?: return
        val next = transform(current)
        if (next == current) return
        if (impressUndoStack.size >= 40) impressUndoStack.removeFirst()
        impressUndoStack.addLast(current)
        impressRedoStack.clear()
        _impressPresentation.value = next
        _hasUnsavedChanges.value = true
        syncUndoRedoFlags()
    }

    fun undo() {
        when (_activeScreen.value) {
            is ActiveScreen.WriterEditor -> {
                val prev = writerUndoStack.removeLastOrNull() ?: return
                _writerDoc.value?.let { writerRedoStack.addLast(it) }
                _writerDoc.value = prev
                _hasUnsavedChanges.value = true
            }
            is ActiveScreen.CalcEditor -> {
                val prev = calcUndoStack.removeLastOrNull() ?: return
                _calcWorkbook.value?.let { calcRedoStack.addLast(it) }
                _calcWorkbook.value = prev
                _hasUnsavedChanges.value = true
            }
            is ActiveScreen.ImpressEditor -> {
                val prev = impressUndoStack.removeLastOrNull() ?: return
                _impressPresentation.value?.let { impressRedoStack.addLast(it) }
                _impressPresentation.value = prev
                _hasUnsavedChanges.value = true
            }
            else -> Unit
        }
        syncUndoRedoFlags()
    }

    fun redo() {
        when (_activeScreen.value) {
            is ActiveScreen.WriterEditor -> {
                val next = writerRedoStack.removeLastOrNull() ?: return
                _writerDoc.value?.let { writerUndoStack.addLast(it) }
                _writerDoc.value = next
                _hasUnsavedChanges.value = true
            }
            is ActiveScreen.CalcEditor -> {
                val next = calcRedoStack.removeLastOrNull() ?: return
                _calcWorkbook.value?.let { calcUndoStack.addLast(it) }
                _calcWorkbook.value = next
                _hasUnsavedChanges.value = true
            }
            is ActiveScreen.ImpressEditor -> {
                val next = impressRedoStack.removeLastOrNull() ?: return
                _impressPresentation.value?.let { impressUndoStack.addLast(it) }
                _impressPresentation.value = next
                _hasUnsavedChanges.value = true
            }
            else -> Unit
        }
        syncUndoRedoFlags()
    }

    fun saveActiveDocument(silent: Boolean = false) {
        viewModelScope.launch {
            runCatching {
                val preferOdf = settingsFlow.value.preferOdfFormat
                var upgradedFromExt: String? = null
                var upgradedToExt: String? = null
                when (val screen = _activeScreen.value) {
                    is ActiveScreen.WriterEditor -> {
                        val doc = _writerDoc.value ?: return@launch
                        val targetFmt = if (screen.entity.format.supportsDirectWrite) {
                            screen.entity.format
                        } else {
                            upgradedFromExt = screen.entity.formatExtension
                            DocumentFormat.defaultFormatFor(OfficeModule.WRITER, preferOdf).also {
                                upgradedToExt = it.extension
                            }
                        }
                        val updated = repository.saveWriterDocument(screen.entity, doc.copy(format = targetFmt), targetFmt)
                        _writerDoc.value = doc.copy(format = targetFmt)
                        _activeScreen.value = ActiveScreen.WriterEditor(updated)
                    }
                    is ActiveScreen.CalcEditor -> {
                        val wb = _calcWorkbook.value ?: return@launch
                        val targetFmt = if (screen.entity.format.supportsDirectWrite) {
                            screen.entity.format
                        } else {
                            upgradedFromExt = screen.entity.formatExtension
                            DocumentFormat.defaultFormatFor(OfficeModule.CALC, preferOdf).also {
                                upgradedToExt = it.extension
                            }
                        }
                        val updated = repository.saveCalcWorkbook(screen.entity, wb.copy(format = targetFmt), targetFmt)
                        _calcWorkbook.value = wb.copy(format = targetFmt)
                        _activeScreen.value = ActiveScreen.CalcEditor(updated)
                    }
                    is ActiveScreen.ImpressEditor -> {
                        val pres = _impressPresentation.value ?: return@launch
                        val targetFmt = if (screen.entity.format.supportsDirectWrite) {
                            screen.entity.format
                        } else {
                            upgradedFromExt = screen.entity.formatExtension
                            DocumentFormat.defaultFormatFor(OfficeModule.IMPRESS, preferOdf).also {
                                upgradedToExt = it.extension
                            }
                        }
                        val updated = repository.saveImpressPresentation(screen.entity, pres.copy(format = targetFmt), targetFmt)
                        _impressPresentation.value = pres.copy(format = targetFmt)
                        _activeScreen.value = ActiveScreen.ImpressEditor(updated)
                    }
                    else -> return@launch
                }
                _hasUnsavedChanges.value = false
                if (!silent) {
                    val fromExt = upgradedFromExt
                    val toExt = upgradedToExt
                    _snackbarMessage.value = if (fromExt != null && toExt != null) {
                        "Guardado en formato editable .${toExt.uppercase()} (desde .${fromExt.uppercase()})"
                    } else {
                        "Documento guardado correctamente"
                    }
                }
            }.onFailure {
                _snackbarMessage.value = "Error al guardar: ${it.localizedMessage}"
            }
        }
    }

    fun convertActiveOrSelectedDocument(entity: DocumentEntity, targetFormat: DocumentFormat, openConverted: Boolean = false) {
        if (entity.format == DocumentFormat.PDF && targetFormat == DocumentFormat.DOCX) {
            convertPdfToDocx(entity)
            return
        }
        viewModelScope.launch {
            runCatching {
                if (_hasUnsavedChanges.value) saveActiveDocument(silent = true)
                val converted = repository.convertDocumentFormat(entity, targetFormat)
                _snackbarMessage.value = "Convertido a .${targetFormat.extension.uppercase()}: ${converted.title}"
                if (openConverted) openDocument(converted)
            }.onFailure {
                _snackbarMessage.value = "No se pudo convertir el formato: ${it.localizedMessage}"
            }
        }
    }

    fun convertPdfToDocx(entity: DocumentEntity) {
        if (_pdfConversionState.value is PdfConversionUiState.InProgress) return
        viewModelScope.launch {
            _pdfConversionState.value = PdfConversionUiState.InProgress(
                currentPage = 0,
                totalPages = 0,
                message = "Preparando documento PDF…"
            )
            val result = PdfToDocxConverter.convertPdfToWriterDocument(
                context = getApplication(),
                pdfFile = File(entity.filePath),
                title = entity.title,
                author = settingsFlow.value.authorName,
                mediaDir = repository.mediaDir,
                onProgress = { prog ->
                    _pdfConversionState.value = PdfConversionUiState.InProgress(
                        currentPage = prog.currentPage,
                        totalPages = prog.totalPages,
                        message = prog.message
                    )
                }
            )
            when (result) {
                is PdfConversionResult.Success -> {
                    runCatching {
                        val savedDocx = repository.saveConvertedDocxDocument(entity, result.document)
                        _pdfConversionState.value = PdfConversionUiState.Idle
                        val ocrNote = if (result.ocrPages > 0) " • ${result.ocrPages} pág. OCR" else ""
                        _snackbarMessage.value =
                            "Exportado a DOCX (${result.pageCount} págs., ${result.imageCount} imág.$ocrNote)"
                        openDocument(savedDocx)
                    }.onFailure { err ->
                        _pdfConversionState.value = PdfConversionUiState.Error(
                            kind = PdfErrorKind.UNKNOWN,
                            message = "No se pudo guardar el archivo DOCX: ${err.localizedMessage ?: "error de escritura"}",
                            sourceEntity = entity
                        )
                    }
                }

                is PdfConversionResult.Error -> {
                    _pdfConversionState.value = PdfConversionUiState.Error(
                        kind = result.kind,
                        message = result.message,
                        sourceEntity = entity
                    )
                }
            }
        }
    }

    fun dismissPdfConversionError() {
        _pdfConversionState.value = PdfConversionUiState.Idle
    }

    fun renameActivePdf(entity: DocumentEntity, newTitle: String) {
        val clean = newTitle.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            repository.renameDocument(entity, clean)
            val screen = _activeScreen.value
            if (screen is ActiveScreen.PdfViewer && screen.entity.id == entity.id) {
                _activeScreen.value = ActiveScreen.PdfViewer(screen.entity.copy(title = clean))
            }
            _snackbarMessage.value = "Renombrado a «$clean»"
        }
    }

    fun requestExport(
        entity: DocumentEntity,
        asPdf: Boolean,
        targetFormat: DocumentFormat = entity.format
    ) {
        val activeScreenVal = _activeScreen.value
        val activeMatchesEntity = when (activeScreenVal) {
            is ActiveScreen.WriterEditor -> activeScreenVal.entity.id == entity.id
            is ActiveScreen.CalcEditor -> activeScreenVal.entity.id == entity.id
            is ActiveScreen.ImpressEditor -> activeScreenVal.entity.id == entity.id
            else -> false
        }
        _pendingExport.value = PendingExport(
            entity = entity,
            asPdf = asPdf,
            targetFormat = targetFormat,
            writerSnapshot = if (activeMatchesEntity && entity.module == OfficeModule.WRITER) _writerDoc.value else null,
            calcSnapshot = if (activeMatchesEntity && entity.module == OfficeModule.CALC) _calcWorkbook.value else null,
            impressSnapshot = if (activeMatchesEntity && entity.module == OfficeModule.IMPRESS) _impressPresentation.value else null
        )
    }

    fun clearPendingExport(userCancelled: Boolean = false) {
        val hadPending = _pendingExport.value != null
        _pendingExport.value = null
        if (userCancelled && hadPending) {
            _snackbarMessage.value = "Guardado como cancelado"
        }
    }

    fun completeExportToUri(uri: Uri) {
        val pending = _pendingExport.value ?: return
        _pendingExport.value = null
        viewModelScope.launch {
            runCatching {
                when {
                    pending.asPdf -> {
                        repository.exportPdfToUri(
                            entity = pending.entity,
                            targetUri = uri,
                            writerSnapshot = pending.writerSnapshot,
                            calcSnapshot = pending.calcSnapshot,
                            impressSnapshot = pending.impressSnapshot
                        )
                        _snackbarMessage.value = "PDF exportado correctamente"
                    }
                    pending.writerSnapshot != null -> {
                        repository.exportWriterToUri(pending.targetFormat, pending.writerSnapshot, uri)
                        _snackbarMessage.value = "Copia (.${pending.targetFormat.extension.uppercase()}) guardada en la ubicación elegida"
                    }
                    pending.calcSnapshot != null -> {
                        repository.exportCalcToUri(pending.targetFormat, pending.calcSnapshot, uri)
                        _snackbarMessage.value = "Copia (.${pending.targetFormat.extension.uppercase()}) guardada en la ubicación elegida"
                    }
                    pending.impressSnapshot != null -> {
                        repository.exportImpressToUri(pending.targetFormat, pending.impressSnapshot, uri)
                        _snackbarMessage.value = "Copia (.${pending.targetFormat.extension.uppercase()}) guardada en la ubicación elegida"
                    }
                    pending.targetFormat != pending.entity.format && pending.entity.format != DocumentFormat.PDF -> {
                        when (pending.entity.module) {
                            OfficeModule.WRITER -> repository.exportWriterToUri(
                                pending.targetFormat,
                                repository.loadWriterDocument(pending.entity),
                                uri
                            )
                            OfficeModule.CALC -> repository.exportCalcToUri(
                                pending.targetFormat,
                                repository.loadCalcWorkbook(pending.entity),
                                uri
                            )
                            OfficeModule.IMPRESS -> repository.exportImpressToUri(
                                pending.targetFormat,
                                repository.loadImpressPresentation(pending.entity),
                                uri
                            )
                        }
                        _snackbarMessage.value = "Copia (.${pending.targetFormat.extension.uppercase()}) guardada en la ubicación elegida"
                    }
                    else -> {
                        repository.exportToUri(pending.entity, uri)
                        _snackbarMessage.value = "Copia guardada en el dispositivo"
                    }
                }
            }.onFailure {
                _snackbarMessage.value = "Error al guardar copia: ${it.localizedMessage ?: "error inesperado"}"
            }
        }
    }

    fun buildShareIntent(entity: DocumentEntity, asPdf: Boolean, onIntentReady: (Intent) -> Unit) {
        viewModelScope.launch {
            runCatching {
                if (_hasUnsavedChanges.value) saveActiveDocument(silent = true)
                val file: File = if (asPdf) repository.exportPdfFile(entity) else File(entity.filePath)
                val ctx = getApplication<Application>()
                val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", file)
                val mime = if (asPdf) "application/pdf" else entity.format.mimeType
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = mime
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_SUBJECT, entity.title)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                onIntentReady(Intent.createChooser(intent, if (asPdf) "Compartir PDF" else "Compartir documento"))
            }.onFailure {
                _snackbarMessage.value = "No se pudo compartir: ${it.localizedMessage}"
            }
        }
    }

    fun toggleFavorite(entity: DocumentEntity) {
        viewModelScope.launch { repository.toggleFavorite(entity) }
    }

    fun renameDocument(entity: DocumentEntity, newTitle: String) {
        viewModelScope.launch {
            repository.renameDocument(entity, newTitle)
            _snackbarMessage.value = "Renombrado a «$newTitle»"
        }
    }

    fun duplicateDocument(entity: DocumentEntity) {
        viewModelScope.launch {
            repository.duplicateDocument(entity)
            _snackbarMessage.value = "Copia creada correctamente"
        }
    }

    fun deleteDocument(entity: DocumentEntity) {
        viewModelScope.launch {
            if (entity.isTrashed) {
                repository.deleteDocument(entity)
                _snackbarMessage.value = "«${entity.title}» eliminado definitivamente"
            } else {
                repository.moveToTrash(entity)
                _snackbarMessage.value = "Movido a la papelera: ${entity.title}"
            }
        }
    }

    fun restoreFromTrash(entity: DocumentEntity) {
        viewModelScope.launch {
            repository.restoreFromTrash(entity)
            _snackbarMessage.value = "Restaurado: ${entity.title}"
        }
    }

    fun removeFromPreview(entity: DocumentEntity) {
        viewModelScope.launch {
            repository.removeFromPreview(entity)
            _snackbarMessage.value = "Quitado de vista previa (el archivo no se ha modificado): ${entity.title}"
        }
    }

    fun toggleDocumentPin(entity: DocumentEntity) {
        viewModelScope.launch {
            repository.togglePin(entity)
            _snackbarMessage.value = if (entity.isPinned) {
                "Archivo desanclado: ${entity.title}"
            } else {
                "Archivo anclado arriba: ${entity.title}"
            }
        }
    }

    fun reorderBrowserHomeItems(newOrderedKeys: List<String>) {
        if (newOrderedKeys.isEmpty()) return
        _sortOrder.value = DocumentSortOrder.MANUAL
        viewModelScope.launch {
            val currentItems = browserState.value.homeItems.associateBy { it.stableKey }
            val pinnedKeys = newOrderedKeys.filter { currentItems[it]?.isPinned == true }
            val unpinnedKeys = newOrderedKeys.filter { currentItems[it]?.isPinned != true }
            val partitioned = pinnedKeys + unpinnedKeys
            val partitionedSet = partitioned.toSet()

            partitioned.forEachIndexed { idx, key ->
                when {
                    key.startsWith("doc:") -> database.documentDao().setManualOrder(key.removePrefix("doc:"), idx)
                    key.startsWith("note:") -> database.notesDao().setNoteManualOrder(key.removePrefix("note:"), idx)
                }
            }

            // Mantener los elementos fuera del bloque visible (p. ej. > 15 en Vista Previa)
            // estrictamente detrás en manualOrder para evitar colisiones en 0.
            var nextIdx = partitioned.size
            database.documentDao().getNonTrashed()
                .filter { "doc:${it.id}" !in partitionedSet }
                .sortedWith(
                    compareByDescending<DocumentEntity> { it.isPinned }
                        .thenBy { it.manualOrder }
                        .thenByDescending { it.lastModified }
                )
                .forEach { database.documentDao().setManualOrder(it.id, nextIdx++) }
            database.notesDao().getAllNotesSnapshot()
                .filter { !it.isTrashed && !it.isArchived && "note:${it.id}" !in partitionedSet }
                .sortedWith(
                    compareByDescending<com.example.data.notes.NoteEntity> { it.isPinned }
                        .thenBy { it.manualOrder }
                        .thenByDescending { it.updatedAt }
                )
                .forEach { database.notesDao().setNoteManualOrder(it.id, nextIdx++) }
        }
    }

    fun moveBrowserHomeItemStep(stableKey: String, delta: Int) {
        val items = browserState.value.homeItems.toMutableList()
        val index = items.indexOfFirst { it.stableKey == stableKey }
        if (index < 0) return
        val itemPinned = items[index].isPinned
        val targetIndex = (index + delta).coerceIn(0, items.lastIndex)
        if (targetIndex == index || items[targetIndex].isPinned != itemPinned) return
        val moved = items.removeAt(index)
        items.add(targetIndex, moved)
        reorderBrowserHomeItems(items.map { it.stableKey })
    }

    // ==================== MÓDULO DE NOTAS ====================

    fun setNotesSection(section: NoteSection) {
        _notesSection.value = section
        if (section != NoteSection.ACTIVE) {
            _notesFolderId.value = null
        }
    }

    fun setNotesFolder(folderId: String?) {
        _notesSection.value = NoteSection.ACTIVE
        _notesFolderId.value = folderId
    }

    fun setNotesLabel(labelId: String?) {
        _notesLabelId.value = if (_notesLabelId.value == labelId) null else labelId
    }

    fun setNotesSearchQuery(query: String) {
        _notesSearchQuery.value = query
    }

    fun setNotesSortOrder(order: NoteSortOrder) {
        _notesSortOrder.value = order
    }

    fun toggleNotesGridView() {
        _notesGridView.value = !_notesGridView.value
    }

    fun createAndOpenNote(
        noteType: NoteType,
        folderId: String?,
        initialTitle: String = "",
        initialBody: String = "",
        initialAttachmentPath: String? = null,
        initialStrokes: List<NoteDrawingStroke> = emptyList(),
        externalUri: Uri? = null,
        externalFormat: NoteExternalFormat? = null,
        returnTo: ActiveScreen = _activeScreen.value
    ) {
        viewModelScope.launch {
            val resolvedReturn = if (returnTo == ActiveScreen.Browser) ActiveScreen.Browser else ActiveScreen.Notes
            val chosenFormat = externalFormat ?: noteType.defaultExternalFormat()
            val displayName = externalUri?.let { uri ->
                notesRepository.persistUriPermission(uri)
                notesRepository.resolveUriDisplayName(uri)
                    ?: NotesDomainRules.buildSuggestedExternalFileName(noteType, initialTitle, chosenFormat)
            }
            val cleanTitle = if (initialTitle.isBlank() && !displayName.isNullOrBlank()) {
                displayName.substringBeforeLast('.').takeIf { it.isNotBlank() }.orEmpty()
            } else {
                initialTitle
            }
            notesRepository.createQuickNote(
                title = cleanTitle,
                body = initialBody,
                noteType = noteType,
                folderId = folderId,
                attachmentPath = initialAttachmentPath,
                drawingStrokes = initialStrokes,
                externalUri = externalUri?.toString(),
                externalFormat = if (externalUri != null) chosenFormat.extension else null,
                externalDisplayName = displayName
            ).onSuccess { created ->
                if (externalUri != null) {
                    val folderPath = NotesDomainRules.formatFolderPath(created.folderId, notesState.value.folders)
                    notesRepository.syncNoteToExternalUri(created, folderPath).onSuccess { syncedName ->
                        _snackbarMessage.value = "Nota creada y guardada en «${syncedName ?: displayName ?: "Archivos"}»"
                    }.onFailure { err ->
                        _snackbarMessage.value = "Nota creada, pero falló la escritura en disco: ${err.localizedMessage ?: "sin permiso"}"
                    }
                }
                openNoteEditor(created.id, returnTo = resolvedReturn)
            }.onFailure { err ->
                _snackbarMessage.value = "No se pudo crear la nota: ${err.localizedMessage ?: "error inesperado"}"
            }
        }
    }

    fun saveNote(note: Note, silent: Boolean = false) {
        viewModelScope.launch {
            notesRepository.saveNote(note).onSuccess { saved ->
                if (saved.hasExternalLink()) {
                    val folderPath = NotesDomainRules.formatFolderPath(saved.folderId, notesState.value.folders)
                    notesRepository.syncNoteToExternalUri(saved, folderPath).onSuccess { syncedName ->
                        if (!silent) {
                            _snackbarMessage.value = "Nota guardada y sincronizada con «${syncedName ?: "Archivos"}»"
                        }
                    }.onFailure { err ->
                        _snackbarMessage.value = "Guardada en NexoDesk, pero falló al escribir en Archivos: ${err.localizedMessage ?: "error"}"
                    }
                } else if (!silent) {
                    _snackbarMessage.value = "Nota guardada"
                }
            }.onFailure { err ->
                _snackbarMessage.value = "No se pudo guardar la nota, inténtalo de nuevo (${err.localizedMessage ?: "error"})"
            }
        }
    }

    fun linkNoteToExternalUri(note: Note, uri: Uri, format: NoteExternalFormat) {
        viewModelScope.launch {
            notesRepository.persistUriPermission(uri)
            val displayName = notesRepository.resolveUriDisplayName(uri)
                ?: NotesDomainRules.buildSuggestedExternalFileName(note.noteType, note.title, format)
            val updated = note.copy(
                externalUri = uri.toString(),
                externalFormat = format.extension,
                externalDisplayName = displayName
            )
            notesRepository.saveNote(updated).onSuccess { saved ->
                val folderPath = NotesDomainRules.formatFolderPath(saved.folderId, notesState.value.folders)
                notesRepository.syncNoteToExternalUri(saved, folderPath).onSuccess {
                    _snackbarMessage.value = "Nota vinculada y guardada en «$displayName»"
                }.onFailure { err ->
                    _snackbarMessage.value = "No se pudo escribir en Archivos: ${err.localizedMessage ?: "error"}"
                }
            }.onFailure { err ->
                _snackbarMessage.value = "No se pudo vincular la nota: ${err.localizedMessage}"
            }
        }
    }

    fun unlinkNoteExternalUri(note: Note) {
        viewModelScope.launch {
            notesRepository.saveNote(
                note.copy(
                    externalUri = null,
                    externalFormat = null,
                    externalDisplayName = null
                )
            ).onSuccess {
                _snackbarMessage.value = "Desvinculada del archivo en disco (sigue guardada en Notas)"
            }
        }
    }

    fun discardBlankNoteAndReturn(note: Note) {
        viewModelScope.launch {
            if (!note.hasContent()) {
                notesRepository.deleteNotePermanently(note.id)
                _snackbarMessage.value = "Nota vacía descartada"
            }
            navigateBackFromNoteEditor()
        }
    }

    fun toggleNotePin(note: Note) {
        viewModelScope.launch {
            val newPinned = !note.isPinned
            notesRepository.saveNote(note.copy(isPinned = newPinned))
                .onSuccess {
                    _snackbarMessage.value = if (newPinned) "Nota anclada arriba" else "Nota desanclada"
                }
                .onFailure { err ->
                    _snackbarMessage.value = "No se pudo actualizar la nota: ${err.localizedMessage}"
                }
        }
    }

    fun setNoteArchived(note: Note, archived: Boolean) {
        viewModelScope.launch {
            val updated = note.copy(
                isArchived = archived,
                isPinned = if (archived) false else note.isPinned
            )
            notesRepository.saveNote(updated)
                .onSuccess {
                    _snackbarMessage.value = if (archived) "Nota archivada en «Archivadas»" else "Nota restaurada de «Archivadas»"
                }
                .onFailure { err ->
                    _snackbarMessage.value = "No se pudo archivar la nota: ${err.localizedMessage}"
                }
        }
    }

    fun moveNoteToFolder(note: Note, folderId: String?) {
        viewModelScope.launch {
            notesRepository.moveNoteToFolder(note.id, folderId)
            val path = NotesDomainRules.formatFolderPath(folderId, notesState.value.folders)
            _snackbarMessage.value = "Nota movida a $path"
        }
    }

    fun duplicateNote(note: Note) {
        viewModelScope.launch {
            notesRepository.duplicateNote(note).onSuccess {
                _snackbarMessage.value = "Copia de nota creada"
            }.onFailure { err ->
                _snackbarMessage.value = "No se pudo duplicar la nota: ${err.localizedMessage}"
            }
        }
    }

    fun moveNoteToTrash(note: Note) {
        viewModelScope.launch {
            notesRepository.moveNoteToTrash(note.id)
            _snackbarMessage.value = "Nota movida a la papelera"
        }
    }

    fun restoreNoteFromTrash(note: Note) {
        viewModelScope.launch {
            notesRepository.restoreNoteFromTrash(note.id)
            _snackbarMessage.value = "Nota restaurada"
        }
    }

    fun deleteNotePermanently(note: Note) {
        viewModelScope.launch {
            notesRepository.deleteNotePermanently(note.id)
            _snackbarMessage.value = "Nota eliminada definitivamente"
        }
    }

    fun emptyTrashedNotes() {
        viewModelScope.launch {
            val count = notesRepository.emptyTrashedNotes()
            _snackbarMessage.value = if (count > 0) "Papelera de notas vaciada ($count)" else "La papelera de notas ya está vacía"
        }
    }

    fun reorderNotes(orderedIds: List<String>) {
        if (orderedIds.isEmpty()) return
        _notesSortOrder.value = NoteSortOrder.MANUAL
        viewModelScope.launch {
            val byId = notesState.value.visibleNotes.associateBy { it.id }
            val pinned = orderedIds.filter { byId[it]?.isPinned == true }
            val unpinned = orderedIds.filter { byId[it]?.isPinned != true }
            notesRepository.updateNotesManualOrder(pinned + unpinned)
        }
    }

    fun moveNoteStep(noteId: String, delta: Int) {
        val notes = notesState.value.visibleNotes.toMutableList()
        val index = notes.indexOfFirst { it.id == noteId }
        if (index < 0) return
        val targetIndex = (index + delta).coerceIn(0, notes.lastIndex)
        if (targetIndex == index || notes[targetIndex].isPinned != notes[index].isPinned) return
        val moved = notes.removeAt(index)
        notes.add(targetIndex, moved)
        reorderNotes(notes.map { it.id })
    }

    fun createNoteFolder(rawName: String, parentId: String?, onResult: (Result<NoteFolder>) -> Unit = {}) {
        viewModelScope.launch {
            val res = notesRepository.createFolder(rawName, parentId)
            res.onSuccess {
                _snackbarMessage.value = "Carpeta de notas «${it.name}» creada"
            }.onFailure { err ->
                _snackbarMessage.value = err.localizedMessage ?: "No se pudo crear la carpeta"
            }
            onResult(res)
        }
    }

    fun renameNoteFolder(folderId: String, rawNewName: String, onResult: (Result<Unit>) -> Unit = {}) {
        viewModelScope.launch {
            val res = notesRepository.renameFolder(folderId, rawNewName)
            res.onSuccess {
                _snackbarMessage.value = "Carpeta renombrada a «${rawNewName.trim()}»"
            }.onFailure { err ->
                _snackbarMessage.value = err.localizedMessage ?: "No se pudo renombrar la carpeta"
            }
            onResult(res)
        }
    }

    fun inspectNoteFolderContents(folderId: String, onReady: (notesCount: Int, subfoldersCount: Int) -> Unit) {
        viewModelScope.launch {
            val (nCount, fCount) = notesRepository.folderContentCount(folderId)
            onReady(nCount, fCount)
        }
    }

    fun deleteNoteFolder(folderId: String, moveContentsToRoot: Boolean = true) {
        viewModelScope.launch {
            notesRepository.deleteFolder(folderId, moveContentsToRoot = moveContentsToRoot)
                .onSuccess {
                    if (_notesFolderId.value == folderId) _notesFolderId.value = null
                    _snackbarMessage.value = "Carpeta eliminada"
                }
                .onFailure { err ->
                    _snackbarMessage.value = "No se pudo eliminar la carpeta: ${err.localizedMessage}"
                }
        }
    }

    fun createNoteLabel(rawName: String, color: NoteColor, onResult: (Result<NoteLabel>) -> Unit = {}) {
        viewModelScope.launch {
            val res = notesRepository.createLabel(rawName, color)
            res.onSuccess {
                _snackbarMessage.value = "Etiqueta «${it.name}» creada"
            }.onFailure { err ->
                _snackbarMessage.value = err.localizedMessage ?: "No se pudo crear la etiqueta"
            }
            onResult(res)
        }
    }

    fun deleteNoteLabel(labelId: String) {
        viewModelScope.launch {
            if (_notesLabelId.value == labelId) _notesLabelId.value = null
            notesRepository.deleteLabel(labelId)
            _snackbarMessage.value = "Etiqueta eliminada"
        }
    }

    fun toggleLabelOnNote(note: Note, labelId: String) {
        val nextLabels = if (labelId in note.labelIds) {
            note.labelIds.filterNot { it == labelId }
        } else {
            note.labelIds + labelId
        }
        saveNote(note.copy(labelIds = nextLabels), silent = true)
    }

    fun importImageForNewOrExistingNote(
        uri: Uri,
        existingNote: Note? = null,
        folderId: String? = null,
        externalUri: Uri? = null,
        externalFormat: NoteExternalFormat? = null,
        onCompleted: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            notesRepository.importImageUriToMedia(uri).onSuccess { path ->
                if (existingNote != null) {
                    val updated = existingNote.copy(attachmentPath = path)
                    notesRepository.saveNote(updated).onSuccess { saved ->
                        if (saved.hasExternalLink()) {
                            val folderPath = NotesDomainRules.formatFolderPath(saved.folderId, notesState.value.folders)
                            notesRepository.syncNoteToExternalUri(saved, folderPath)
                        }
                    }
                    onCompleted(path)
                } else {
                    createAndOpenNote(
                        noteType = NoteType.IMAGE,
                        folderId = folderId,
                        initialAttachmentPath = path,
                        externalUri = externalUri,
                        externalFormat = externalFormat
                    )
                }
            }.onFailure { err ->
                _snackbarMessage.value = "No se pudo adjuntar la imagen: ${err.localizedMessage}"
            }
        }
    }

    suspend fun renderNoteDrawingPng(strokes: List<NoteDrawingStroke>, existingPath: String? = null): String? {
        return notesRepository.renderDrawingToPngFile(strokes, existingPath).getOrElse { err ->
            _snackbarMessage.value = "No se pudo guardar el dibujo: ${err.localizedMessage}"
            null
        }
    }

    fun allocateNoteCameraTempFile(): File {
        return File(notesRepository.cameraTempDir, "note_cam_${System.currentTimeMillis()}.jpg")
    }

    fun buildNoteShareIntent(
        note: Note,
        asFile: Boolean,
        asMarkdown: Boolean = false,
        onIntentReady: (Intent) -> Unit
    ) {
        viewModelScope.launch {
            runCatching {
                val ctx = getApplication<Application>()
                val folderPath = NotesDomainRules.formatFolderPath(note.folderId, notesState.value.folders)
                val intent = if (asFile) {
                    val file = notesRepository.exportNoteShareFile(note, folderPath, asMarkdown = asMarkdown)
                    val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", file)
                    Intent(Intent.ACTION_SEND).apply {
                        type = if (asMarkdown) "text/markdown" else "text/plain"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        putExtra(Intent.EXTRA_SUBJECT, note.effectiveTitle())
                        putExtra(Intent.EXTRA_TEXT, note.previewText().ifBlank { note.effectiveTitle() })
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                } else {
                    val bodyText = buildString {
                        if (note.title.isNotBlank()) append(note.title.trim()).append("\n\n")
                        val preview = note.previewText()
                        if (preview.isNotBlank()) append(preview)
                    }.ifBlank { note.effectiveTitle() }
                    Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, note.effectiveTitle())
                        putExtra(Intent.EXTRA_TEXT, bodyText)
                    }
                }
                onIntentReady(Intent.createChooser(intent, "Compartir nota"))
            }.onFailure { err ->
                _snackbarMessage.value = "No se pudo compartir la nota: ${err.localizedMessage}"
            }
        }
    }

    fun emptyTrash() {
        viewModelScope.launch {
            val count = repository.emptyTrash()
            _snackbarMessage.value = if (count > 0) "Papelera vaciada ($count archivos)" else "La papelera ya está vacía"
        }
    }

    private fun clearUndoRedo() {
        writerUndoStack.clear()
        writerRedoStack.clear()
        calcUndoStack.clear()
        calcRedoStack.clear()
        impressUndoStack.clear()
        impressRedoStack.clear()
        syncUndoRedoFlags()
    }

    private fun syncUndoRedoFlags() {
        when (_activeScreen.value) {
            is ActiveScreen.WriterEditor -> {
                _canUndo.value = writerUndoStack.isNotEmpty()
                _canRedo.value = writerRedoStack.isNotEmpty()
            }
            is ActiveScreen.CalcEditor -> {
                _canUndo.value = calcUndoStack.isNotEmpty()
                _canRedo.value = calcRedoStack.isNotEmpty()
            }
            is ActiveScreen.ImpressEditor -> {
                _canUndo.value = impressUndoStack.isNotEmpty()
                _canRedo.value = impressRedoStack.isNotEmpty()
            }
            else -> {
                _canUndo.value = false
                _canRedo.value = false
            }
        }
    }

    private fun defaultTemplateFor(module: OfficeModule): String = when (module) {
        OfficeModule.WRITER -> "writer_blank"
        OfficeModule.CALC -> "calc_blank"
        OfficeModule.IMPRESS -> "impress_blank"
    }
}
