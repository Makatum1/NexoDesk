package com.example.viewmodel

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.first
import com.example.data.DocumentEntity
import com.example.data.DocumentRepository
import com.example.data.NexoDeskDatabase
import com.example.data.RecentDocumentEntry
import com.example.data.RecentItemKind
import com.example.data.SavedSignature
import com.example.data.UserPreferencesRepository
import com.example.data.UserSettings
import com.example.data.notes.NotesRepository
import com.example.model.notes.NoteColorOption
import com.example.model.notes.NoteFolder
import com.example.model.notes.NoteLabel
import com.example.model.notes.NoteModel
import com.example.model.notes.NoteSection
import com.example.model.notes.NoteSortOrder
import com.example.model.notes.NoteViewMode
import com.example.model.notes.NotesFilterRules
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
    FORMAT("Formato")
}

sealed interface ActiveScreen {
    data object Browser : ActiveScreen
    data object Notes : ActiveScreen
    data class NoteEditor(
        val noteId: String,
        val initialType: com.example.model.notes.NoteType = com.example.model.notes.NoteType.TEXT,
        val searchQueryHighlight: String = "",
        val returnToBrowser: Boolean = false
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

sealed interface PreviewHomeItem {
    val stableKey: String
    val activityTimestamp: Long
    val isPinnedInPreview: Boolean
    val previewManualOrder: Int
    val displayTitle: String

    data class DocItem(val document: DocumentEntity) : PreviewHomeItem {
        override val stableKey: String get() = "doc_${document.id}"
        override val activityTimestamp: Long get() = maxOf(document.lastOpenedAt, document.lastModified)
        override val isPinnedInPreview: Boolean get() = document.isPinnedInPreview
        override val previewManualOrder: Int get() = document.previewManualOrder
        override val displayTitle: String get() = document.title
    }

    data class NoteItem(val note: com.example.model.notes.NoteModel) : PreviewHomeItem {
        override val stableKey: String get() = "note_${note.id}"
        override val activityTimestamp: Long get() = maxOf(note.lastOpenedAt, note.updatedAt)
        override val isPinnedInPreview: Boolean get() = note.isPinnedInPreview
        override val previewManualOrder: Int get() = note.previewManualOrder
        override val displayTitle: String get() = note.effectiveTitle()
    }
}

data class UnifiedPreviewData(
    val pinnedItems: List<PreviewHomeItem> = emptyList(),
    val recentItems: List<PreviewHomeItem> = emptyList()
)

internal object DocumentBrowserListRules {
    /**
     * Filtra, ordena (priorizando apertura/modificación más reciente), evita mostrar copias repetidas
     * del mismo documento dejando el más reciente primero y limita Vista Previa y Recientes a 10 elementos.
     */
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
            DocumentSortOrder.MODIFIED_DESC -> filtered.sortedByDescending { maxOf(it.lastModified, it.lastOpenedAt) }
            DocumentSortOrder.NAME_ASC -> filtered.sortedBy { it.title.lowercase() }
            DocumentSortOrder.SIZE_DESC -> filtered.sortedByDescending { it.sizeBytes }
            DocumentSortOrder.FORMAT -> filtered.sortedBy { it.formatExtension }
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
            deduplicated.take(10)
        } else {
            deduplicated
        }
    }

    fun computeUnifiedPreviewSections(
        allDocs: List<DocumentEntity>,
        allNotes: List<com.example.model.notes.NoteModel>,
        folders: List<com.example.model.notes.NoteFolder>,
        labels: List<com.example.model.notes.NoteLabel>,
        query: String,
        sort: DocumentSortOrder
    ): UnifiedPreviewData {
        val visibleDocs = computeVisibleDocuments(
            allDocs = allDocs,
            query = query,
            filter = DocumentFilter.ALL,
            folder = null,
            sort = sort,
            isGridView = false // devolvemos todos los únicos antes del límite 10 para respetar anclados
        )
        val folderNames = folders.associate { it.id to it.name }
        val privateFolderIds = folders
            .filter { com.example.data.notes.NotesRepository.isPrivateFolder(it) }
            .map { it.id }
            .toSet()
        val labelNames = labels.associate { it.id to it.name }
        val foldedQuery = com.example.model.notes.NotesFilterRules.foldForSearch(query.trim())

        val visibleNotes = allNotes.filter { note ->
            if (note.isTrashed || note.isArchived || note.hiddenFromPreview) return@filter false
            if (note.folderId != null && note.folderId in privateFolderIds) return@filter false
            if (note.isCompletelyEmpty()) return@filter false
            if (foldedQuery.isEmpty()) return@filter true
            val fName = note.folderId?.let { folderNames[it] }.orEmpty()
            val lNames = note.labelIds.mapNotNull { labelNames[it] }
            com.example.model.notes.NotesFilterRules
                .foldForSearch(note.allSearchableText(fName, lNames))
                .contains(foldedQuery)
        }

        val combined: List<PreviewHomeItem> = buildList {
            visibleDocs.forEach { add(PreviewHomeItem.DocItem(it)) }
            visibleNotes.forEach { add(PreviewHomeItem.NoteItem(it)) }
        }

        val pinned = combined
            .filter { it.isPinnedInPreview }
            .sortedWith(
                compareBy<PreviewHomeItem> { it.previewManualOrder }
                    .thenByDescending { it.activityTimestamp }
            )

        val unpinnedSorted = when (sort) {
            DocumentSortOrder.MODIFIED_DESC -> combined
                .filterNot { it.isPinnedInPreview }
                .sortedByDescending { it.activityTimestamp }
            DocumentSortOrder.NAME_ASC -> combined
                .filterNot { it.isPinnedInPreview }
                .sortedBy { it.displayTitle.lowercase() }
            DocumentSortOrder.SIZE_DESC -> combined
                .filterNot { it.isPinnedInPreview }
                .sortedWith(
                    compareByDescending<PreviewHomeItem> {
                        when (it) {
                            is PreviewHomeItem.DocItem -> it.document.sizeBytes
                            is PreviewHomeItem.NoteItem -> it.note.body.length.toLong()
                        }
                    }.thenByDescending { it.activityTimestamp }
                )
            DocumentSortOrder.FORMAT -> combined
                .filterNot { it.isPinnedInPreview }
                .sortedWith(
                    compareBy<PreviewHomeItem> {
                        when (it) {
                            is PreviewHomeItem.DocItem -> it.document.formatExtension
                            is PreviewHomeItem.NoteItem -> "nxn"
                        }
                    }.thenByDescending { it.activityTimestamp }
                )
        }

        return UnifiedPreviewData(
            pinnedItems = pinned,
            recentItems = unpinnedSorted.take(10)
        )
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
    val previewData: UnifiedPreviewData = UnifiedPreviewData(),
    val searchQuery: String = "",
    val filter: DocumentFilter = DocumentFilter.ALL,
    val selectedFolder: String? = null,
    val sortOrder: DocumentSortOrder = DocumentSortOrder.MODIFIED_DESC,
    val settings: UserSettings = UserSettings(),
    val trashedCount: Int = 0,
    val isLoading: Boolean = false
)

data class NotesUiState(
    val visibleNotes: List<NoteModel> = emptyList(),
    val allFolders: List<NoteFolder> = emptyList(),
    val allLabels: List<NoteLabel> = emptyList(),
    val folderNoteCounts: Map<String, Int> = emptyMap(),
    val contextMenuFolder: NoteFolder? = null,
    val section: NoteSection = NoteSection.ACTIVE,
    val selectedFolderId: String? = null,
    val selectedLabelId: String? = null,
    val onlyUnlocated: Boolean = false,
    val searchQuery: String = "",
    val sortOrder: NoteSortOrder = NoteSortOrder.MANUAL,
    val viewMode: NoteViewMode = NoteViewMode.GRID,
    val archivedCount: Int = 0,
    val trashedCount: Int = 0,
    val unlocatedCount: Int = 0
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

    private val _noteSection = MutableStateFlow(NoteSection.ACTIVE)
    private val _noteFolderId = MutableStateFlow<String?>(null)
    private val _noteLabelId = MutableStateFlow<String?>(null)
    private val _noteOnlyUnlocated = MutableStateFlow(false)
    private val _noteSearchQuery = MutableStateFlow("")
    private val _noteSortOrder = MutableStateFlow(NoteSortOrder.MANUAL)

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

    val recentDocuments: StateFlow<List<RecentDocumentEntry>> = combine(
        settingsFlow,
        notesRepository.foldersFlow
    ) { settings, folders ->
        val privateFolderIds = folders
            .filter { it.name.trim().equals("Privadas", ignoreCase = true) }
            .map { it.id }
            .toSet()
        settings.recentDocuments.filterNot { entry ->
            entry.kind == RecentItemKind.NOTE && entry.folderId != null && entry.folderId in privateFolderIds
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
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

    private val notesDbSnapshotFlow = combine(
        notesRepository.notesFlow,
        notesRepository.foldersFlow,
        notesRepository.labelsFlow
    ) { notes, folders, labels -> Triple(notes, folders, labels) }

    val browserState: StateFlow<BrowserUiState> = combine(
        repository.documentsFlow,
        _searchQuery,
        _filter,
        _selectedFolder,
        _sortOrder,
        preferences.settings,
        _isLoading,
        notesDbSnapshotFlow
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
        val notesTriple = values[7] as Triple<
            List<com.example.model.notes.NoteModel>,
            List<com.example.model.notes.NoteFolder>,
            List<com.example.model.notes.NoteLabel>
            >

        val trashedCount = allDocs.count { it.isTrashed }

        val filteredDocs = DocumentBrowserListRules.computeVisibleDocuments(
            allDocs = allDocs,
            query = query,
            filter = filter,
            folder = folder,
            sort = sort,
            isGridView = settings.isGridView
        )

        val previewData = DocumentBrowserListRules.computeUnifiedPreviewSections(
            allDocs = allDocs,
            allNotes = notesTriple.first,
            folders = notesTriple.second,
            labels = notesTriple.third,
            query = query,
            sort = sort
        )

        BrowserUiState(
            documents = filteredDocs,
            previewData = previewData,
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

    private data class NotesFilterSnapshot(
        val section: NoteSection,
        val folderId: String?,
        val labelId: String?,
        val onlyUnlocated: Boolean,
        val query: String,
        val sortOrder: NoteSortOrder
    )

    private val _contextMenuFolderId = MutableStateFlow<String?>(null)

    private val notesFilterSnapshotFlow = combine(
        combine(_noteSection, _noteFolderId, _noteLabelId) { s, f, l -> Triple(s, f, l) },
        combine(_noteOnlyUnlocated, _noteSearchQuery, _noteSortOrder) { u, q, o -> Triple(u, q, o) }
    ) { (section, folderId, labelId), (onlyUnlocated, query, sortOrder) ->
        NotesFilterSnapshot(
            section = section,
            folderId = folderId,
            labelId = labelId,
            onlyUnlocated = onlyUnlocated,
            query = query,
            sortOrder = sortOrder
        )
    }

    private val _activeNote = MutableStateFlow<com.example.model.notes.NoteModel?>(null)
    val activeNote: StateFlow<com.example.model.notes.NoteModel?> = _activeNote.asStateFlow()

    private val noteUndoStack = ArrayDeque<com.example.model.notes.NoteModel>()
    private val noteRedoStack = ArrayDeque<com.example.model.notes.NoteModel>()

    private val _noteCanUndo = MutableStateFlow(false)
    val noteCanUndo: StateFlow<Boolean> = _noteCanUndo.asStateFlow()

    private val _noteCanRedo = MutableStateFlow(false)
    val noteCanRedo: StateFlow<Boolean> = _noteCanRedo.asStateFlow()

    private var noteAutoSaveJob: kotlinx.coroutines.Job? = null
    private var activeNoteReturnToBrowser: Boolean = false
    private var activeNoteWasPersisted: Boolean = false

    val noteAudioController = com.example.engine.notes.NoteAudioController(viewModelScope)

    private val _pendingWidgetQuickAction = MutableStateFlow<String?>(null)
    val pendingWidgetQuickAction: StateFlow<String?> = _pendingWidgetQuickAction.asStateFlow()

    // Pair(uri, isBackupArchive) cuando un .nxn o .nxbackup requiere contraseña AES-256
    private val _pendingEncryptedImport = MutableStateFlow<Pair<android.net.Uri, Boolean>?>(null)
    val pendingEncryptedImport: StateFlow<Pair<android.net.Uri, Boolean>?> = _pendingEncryptedImport.asStateFlow()

    private val _isPrivateFolderUnlocked = MutableStateFlow(false)
    val isPrivateFolderUnlocked: StateFlow<Boolean> = _isPrivateFolderUnlocked.asStateFlow()

    val notesUiState: StateFlow<NotesUiState> = combine(
        notesDbSnapshotFlow,
        notesFilterSnapshotFlow,
        settingsFlow,
        _contextMenuFolderId,
        _isPrivateFolderUnlocked
    ) { arr ->
        @Suppress("UNCHECKED_CAST")
        val dbTuple = arr[0] as Triple<List<com.example.model.notes.NoteModel>, List<com.example.model.notes.NoteFolder>, List<com.example.model.notes.NoteLabel>>
        val (allNotes, allFolders, allLabels) = dbTuple
        val filters = arr[1] as NotesFilterSnapshot
        val settings = arr[2] as UserSettings
        val ctxFolderId = arr[3] as String?
        val privateUnlocked = arr[4] as Boolean

        val validFolderId = filters.folderId?.takeIf { fid -> allFolders.any { it.id == fid } }
        val validLabelId = filters.labelId?.takeIf { lid -> allLabels.any { it.id == lid } }
        val privateFolderIds = allFolders
            .filter { com.example.data.notes.NotesRepository.isPrivateFolder(it) }
            .map { it.id }
            .toSet()
        val viewingUnlockedPrivate = validFolderId != null && validFolderId in privateFolderIds && privateUnlocked
        val scopedNotes = if (viewingUnlockedPrivate) {
            allNotes
        } else {
            allNotes.filterNot { it.folderId != null && it.folderId in privateFolderIds }
        }

        val visible = NotesFilterRules.computeVisibleNotes(
            allNotes = scopedNotes,
            folders = allFolders,
            labels = allLabels,
            section = filters.section,
            selectedFolderId = validFolderId,
            selectedLabelId = validLabelId,
            onlyUnlocated = filters.onlyUnlocated,
            query = filters.query,
            sortOrder = filters.sortOrder
        )

        val folderCounts = allNotes
            .filter { !it.isTrashed && !it.isArchived && it.folderId != null }
            .groupingBy { it.folderId!! }
            .eachCount()

        NotesUiState(
            visibleNotes = visible,
            allFolders = allFolders,
            allLabels = allLabels,
            folderNoteCounts = folderCounts,
            contextMenuFolder = ctxFolderId?.let { cid -> allFolders.firstOrNull { it.id == cid } },
            section = filters.section,
            selectedFolderId = validFolderId,
            selectedLabelId = validLabelId,
            onlyUnlocated = filters.onlyUnlocated,
            searchQuery = filters.query,
            sortOrder = filters.sortOrder,
            viewMode = settings.noteViewMode,
            archivedCount = scopedNotes.count { !it.isTrashed && it.isArchived },
            trashedCount = scopedNotes.count { it.isTrashed },
            unlocatedCount = scopedNotes.count { !it.isTrashed && !it.isArchived && it.isUnlocated && it.folderId == null }
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = NotesUiState()
    )

    init {
        viewModelScope.launch {
            repository.ensureStarterDocuments(settingsFlow.value.authorName)
        }
        viewModelScope.launch {
            runCatching {
                notesRepository.ensureDefaultPrivateFolder()
                notesRepository.purgeExpiredTrash()
            }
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
            lockPrivateFolder()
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
                recordOpenedDocument(openedEntity)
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
            saveActiveDocumentInternal(silent)
        }
    }

    private suspend fun saveActiveDocumentInternal(silent: Boolean = false): Boolean {
        return runCatching {
            val preferOdf = settingsFlow.value.preferOdfFormat
            var upgradedFromExt: String? = null
            var upgradedToExt: String? = null
            when (val screen = _activeScreen.value) {
                is ActiveScreen.WriterEditor -> {
                    val doc = _writerDoc.value ?: return true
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
                    val wb = _calcWorkbook.value ?: return true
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
                    val pres = _impressPresentation.value ?: return true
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
                else -> return true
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
            true
        }.getOrElse {
            _snackbarMessage.value = "Error al guardar: ${it.localizedMessage}"
            false
        }
    }

    private suspend fun recordOpenedDocument(entity: DocumentEntity) {
        if (entity.isTrashed) return
        preferences.recordRecentDocument(
            RecentDocumentEntry(
                id = entity.id.toString(),
                kind = RecentItemKind.DOCUMENT,
                title = entity.title.ifBlank { "Documento sin título" },
                moduleName = entity.module.name,
                formatExtension = entity.formatExtension,
                openedAt = System.currentTimeMillis()
            )
        )
    }

    private suspend fun recordOpenedNote(note: com.example.model.notes.NoteModel) {
        if (note.isTrashed || note.isCompletelyEmpty()) return
        val folderName = note.folderId?.let { fid ->
            notesRepository.getAllFoldersSnapshot().firstOrNull { it.id == fid }?.name
        }
        if (folderName?.trim().equals("Privadas", ignoreCase = true)) return
        preferences.recordRecentDocument(
            RecentDocumentEntry(
                id = note.id,
                kind = RecentItemKind.NOTE,
                title = note.effectiveTitle(),
                moduleName = "NOTES",
                formatExtension = "nxn",
                folderId = note.folderId,
                openedAt = System.currentTimeMillis()
            )
        )
    }

    fun switchToRecentDocument(entry: RecentDocumentEntry) {
        viewModelScope.launch {
            val currentScreen = _activeScreen.value
            val alreadyOpen = when {
                entry.kind == RecentItemKind.NOTE && currentScreen is ActiveScreen.NoteEditor ->
                    _activeNote.value?.id == entry.id
                entry.kind == RecentItemKind.DOCUMENT && currentScreen is ActiveScreen.WriterEditor ->
                    currentScreen.entity.id.toString() == entry.id
                entry.kind == RecentItemKind.DOCUMENT && currentScreen is ActiveScreen.CalcEditor ->
                    currentScreen.entity.id.toString() == entry.id
                entry.kind == RecentItemKind.DOCUMENT && currentScreen is ActiveScreen.ImpressEditor ->
                    currentScreen.entity.id.toString() == entry.id
                entry.kind == RecentItemKind.DOCUMENT && currentScreen is ActiveScreen.PdfViewer ->
                    currentScreen.entity.id.toString() == entry.id
                else -> false
            }
            if (alreadyOpen) return@launch

            // Autoguardado automático antes de cambiar sin diálogo de cierre
            when (currentScreen) {
                is ActiveScreen.WriterEditor,
                is ActiveScreen.CalcEditor,
                is ActiveScreen.ImpressEditor -> {
                    if (_hasUnsavedChanges.value) {
                        val savedOk = saveActiveDocumentInternal(silent = true)
                        if (!savedOk) return@launch
                    }
                }
                is ActiveScreen.NoteEditor -> {
                    noteAutoSaveJob?.cancel()
                    val curNote = _activeNote.value
                    if (curNote != null) {
                        if (curNote.isCompletelyEmpty()) {
                            if (curNote.isUnlocated && (activeNoteWasPersisted || notesRepository.getNoteById(curNote.id) != null)) {
                                notesRepository.deleteNotePermanently(curNote.id)
                            }
                        } else {
                            val savedNote = runCatching { persistAndSyncNote(curNote) }.getOrElse { err ->
                                _snackbarMessage.value = "Error al autoguardar la nota: ${err.localizedMessage}"
                                return@launch
                            }
                            if (savedNote.isUnlocated) {
                                val prefs = preferences.settings.first()
                                val treeUri = prefs.defaultNotesFolderUri?.let {
                                    runCatching { android.net.Uri.parse(it) }.getOrNull()
                                }
                                if (treeUri != null) {
                                    createAndWriteNoteInTree(
                                        ctx = getApplication(),
                                        current = savedNote,
                                        treeUri = treeUri,
                                        folderDisplayName = prefs.defaultNotesFolderName,
                                        exitEditorAfterSave = false
                                    )
                                }
                            }
                        }
                    }
                    clearActiveNoteState()
                }
                else -> Unit
            }

            // Abrir el documento/nota destino
            when (entry.kind) {
                RecentItemKind.NOTE -> {
                    val found = notesRepository.getNoteById(entry.id)
                    val isPrivate = found?.folderId?.let { fid ->
                        notesRepository.getAllFoldersSnapshot()
                            .firstOrNull { it.id == fid }?.name?.trim()
                            .equals("Privadas", ignoreCase = true)
                    } == true
                    if (found == null || found.isTrashed || isPrivate) {
                        preferences.removeRecentDocument(entry.id, RecentItemKind.NOTE)
                        _snackbarMessage.value = "La nota «${entry.title}» ya no está disponible"
                    } else {
                        openNoteEditor(
                            existingNote = found,
                            initialType = found.type,
                            returnToBrowser = false
                        )
                    }
                }
                RecentItemKind.DOCUMENT -> {
                    val found = repository.getDocumentById(entry.id)
                    if (found == null || found.isTrashed) {
                        preferences.removeRecentDocument(entry.id, RecentItemKind.DOCUMENT)
                        _snackbarMessage.value = "El documento «${entry.title}» ya no existe o no se puede abrir"
                    } else {
                        openDocument(found)
                    }
                }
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

    fun emptyTrash() {
        viewModelScope.launch {
            val count = repository.emptyTrash()
            _snackbarMessage.value = if (count > 0) "Papelera vaciada ($count archivos)" else "La papelera ya está vacía"
        }
    }

    // ==================== NOTAS NEXO (FASE 1) ====================

    fun navigateToNotes() {
        _openRibbonMenuIndex.value = null
        viewModelScope.launch {
            runCatching {
                notesRepository.ensureDefaultPrivateFolder()
                notesRepository.purgeExpiredTrash()
            }
        }
        _activeScreen.value = ActiveScreen.Notes
    }

    fun setNoteSection(section: NoteSection) {
        _noteSection.value = section
        if (section != NoteSection.ACTIVE) {
            lockPrivateFolder()
        }
    }

    fun setNoteFolderFilter(folderId: String?) {
        _noteFolderId.value = folderId
        if (folderId != null) {
            _noteSection.value = NoteSection.ACTIVE
            _noteOnlyUnlocated.value = false
        } else {
            _isPrivateFolderUnlocked.value = false
        }
    }

    fun configurePrivateNotesPinAndUnlock(pin: String) {
        viewModelScope.launch {
            runCatching {
                preferences.setPrivateNotesPin(pin)
                _isPrivateFolderUnlocked.value = true
                _noteFolderId.value = com.example.data.notes.NotesRepository.PRIVATE_FOLDER_ID
                _noteSection.value = NoteSection.ACTIVE
                _noteOnlyUnlocated.value = false
            }.onFailure { err ->
                _snackbarMessage.value = err.localizedMessage ?: "No se pudo guardar el PIN"
            }
        }
    }

    fun unlockPrivateFolderWithPin(pin: String): Boolean {
        val ok = UserPreferencesRepository.verifyPin(pin, settingsFlow.value.privateNotesPinHash)
        if (ok) {
            _isPrivateFolderUnlocked.value = true
            _noteFolderId.value = com.example.data.notes.NotesRepository.PRIVATE_FOLDER_ID
            _noteSection.value = NoteSection.ACTIVE
            _noteOnlyUnlocated.value = false
        }
        return ok
    }

    fun unlockPrivateFolderByBiometric() {
        _isPrivateFolderUnlocked.value = true
        _noteFolderId.value = com.example.data.notes.NotesRepository.PRIVATE_FOLDER_ID
        _noteSection.value = NoteSection.ACTIVE
        _noteOnlyUnlocated.value = false
    }

    fun lockPrivateFolder() {
        _isPrivateFolderUnlocked.value = false
        val currentId = _noteFolderId.value
        if (currentId == com.example.data.notes.NotesRepository.PRIVATE_FOLDER_ID) {
            _noteFolderId.value = null
        }
    }

    fun setNoteLabelFilter(labelId: String?) {
        _noteLabelId.value = labelId
        if (labelId != null) {
            _noteSection.value = NoteSection.ACTIVE
        }
    }

    fun setNoteOnlyUnlocated(only: Boolean) {
        _noteOnlyUnlocated.value = only
        if (only) _noteSection.value = NoteSection.ACTIVE
    }

    fun setNoteSearchQuery(query: String) {
        _noteSearchQuery.value = query
    }

    fun toggleNoteViewMode() {
        viewModelScope.launch {
            val next = if (settingsFlow.value.noteViewMode == NoteViewMode.GRID) {
                NoteViewMode.LIST
            } else {
                NoteViewMode.GRID
            }
            preferences.setNoteViewMode(next)
        }
    }

    fun savePhase1Note(
        existing: NoteModel?,
        title: String,
        body: String,
        color: NoteColorOption,
        folderId: String?,
        labelIds: List<String>
    ) {
        if (title.isBlank() && body.isBlank() && existing == null) return
        viewModelScope.launch {
            val base = existing ?: NoteModel()
            notesRepository.saveNote(
                base.copy(
                    title = title.trim(),
                    body = body,
                    color = color,
                    folderId = folderId,
                    labelIds = labelIds.distinct()
                )
            )
        }
    }

    fun toggleNotePin(noteId: String) {
        viewModelScope.launch { notesRepository.togglePinInNotes(noteId) }
    }

    fun toggleNoteArchive(noteId: String) {
        viewModelScope.launch { notesRepository.toggleArchive(noteId) }
    }

    fun trashNote(noteId: String) {
        viewModelScope.launch {
            notesRepository.moveNoteToTrash(noteId)
            _snackbarMessage.value = "Nota movida a Papelera (recuperable durante 7 días)"
        }
    }

    fun restoreNote(noteId: String) {
        viewModelScope.launch {
            notesRepository.restoreNoteFromTrash(noteId)
            _snackbarMessage.value = "Nota restaurada"
        }
    }

    fun deleteNotePermanently(noteId: String) {
        viewModelScope.launch {
            notesRepository.deleteNotePermanently(noteId)
            _snackbarMessage.value = "Nota eliminada definitivamente"
        }
    }

    fun emptyNotesTrash() {
        viewModelScope.launch {
            val count = notesRepository.emptyTrash()
            _snackbarMessage.value = if (count > 0) "Papelera de Notas vaciada ($count)" else "La papelera ya está vacía"
        }
    }

    fun createNoteFolder(name: String) {
        viewModelScope.launch {
            runCatching { notesRepository.createFolder(name) }
                .onSuccess { folder -> _snackbarMessage.value = "Carpeta «${folder.name}» creada" }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "No se pudo crear la carpeta" }
        }
    }

    fun renameNoteFolder(folderId: String, newName: String) {
        viewModelScope.launch {
            notesRepository.renameFolder(folderId, newName)
                .onSuccess { _snackbarMessage.value = "Carpeta renombrada" }
                .onFailure { err ->
                    _snackbarMessage.value = err.localizedMessage ?: "No se pudo renombrar la carpeta"
                }
        }
    }

    fun deleteNoteFolder(folderId: String, moveNotesToRoot: Boolean = true) {
        viewModelScope.launch {
            if (_noteFolderId.value == folderId) _noteFolderId.value = null
            if (_contextMenuFolderId.value == folderId) _contextMenuFolderId.value = null
            notesRepository.deleteFolder(folderId, moveNotesToRoot)
            _snackbarMessage.value = if (moveNotesToRoot) {
                "Carpeta eliminada (sus notas pasaron a raíz)"
            } else {
                "Carpeta y sus notas eliminadas"
            }
        }
    }

    fun openNoteFolderContextMenu(folderId: String) {
        _contextMenuFolderId.value = folderId
    }

    fun dismissNoteFolderContextMenu() {
        _contextMenuFolderId.value = null
    }

    fun createNoteLabel(name: String) {
        viewModelScope.launch {
            runCatching { notesRepository.createLabel(name) }
                .onSuccess { lbl -> _snackbarMessage.value = "Etiqueta «${lbl.name}» creada" }
        }
    }

    fun renameNoteLabel(labelId: String, newName: String) {
        viewModelScope.launch {
            notesRepository.renameLabel(labelId, newName)
        }
    }

    fun deleteNoteLabel(labelId: String) {
        viewModelScope.launch {
            if (_noteLabelId.value == labelId) _noteLabelId.value = null
            notesRepository.deleteLabel(labelId)
            _snackbarMessage.value = "Etiqueta eliminada"
        }
    }

    // ---------------- Vista Previa unificada y acciones Fase 2 de Notas ----------------

    fun toggleDocumentPinInPreview(doc: DocumentEntity) {
        viewModelScope.launch {
            val currentMaxOrder = (browserState.value.previewData.pinnedItems.maxOfOrNull { it.previewManualOrder } ?: -1) + 1
            repository.togglePinInPreview(doc, nextOrderOverride = currentMaxOrder)
            _snackbarMessage.value = if (!doc.isPinnedInPreview) {
                "«${doc.title}» anclado en Vista Previa"
            } else {
                "«${doc.title}» desanclado"
            }
        }
    }

    fun toggleNotePinInPreview(note: com.example.model.notes.NoteModel) {
        viewModelScope.launch {
            val currentMaxOrder = (browserState.value.previewData.pinnedItems.maxOfOrNull { it.previewManualOrder } ?: -1) + 1
            notesRepository.togglePinInPreview(note.id, nextOrderOverride = currentMaxOrder)
            _snackbarMessage.value = if (!note.isPinnedInPreview) {
                "«${note.effectiveTitle()}» anclada en Vista Previa"
            } else {
                "«${note.effectiveTitle()}» desanclada"
            }
        }
    }

    fun removeNoteFromPreview(note: com.example.model.notes.NoteModel) {
        viewModelScope.launch {
            notesRepository.removeFromPreview(note.id)
            _snackbarMessage.value = "Quitada de Vista Previa (sigue guardada en Notas)"
        }
    }

    fun reorderPreviewPinnedItems(orderedKeys: List<String>) {
        viewModelScope.launch {
            orderedKeys.forEachIndexed { index, key ->
                when {
                    key.startsWith("doc_") -> repository.setPreviewOrder(key.removePrefix("doc_"), index)
                    key.startsWith("note_") -> notesRepository.setNotePreviewOrder(key.removePrefix("note_"), index)
                }
            }
        }
    }

    fun reorderNotesInSection(orderedNoteIds: List<String>) {
        viewModelScope.launch {
            notesRepository.reorderNotesInSection(orderedNoteIds)
        }
    }

    fun moveNoteToFolder(noteId: String, folderId: String?) {
        viewModelScope.launch {
            notesRepository.moveNoteToFolder(noteId, folderId)
            _snackbarMessage.value = "Nota movida de carpeta"
        }
    }

    fun setNotesPinnedBatch(noteIds: Set<String>, pinned: Boolean) {
        if (noteIds.isEmpty()) return
        viewModelScope.launch {
            notesRepository.setPinnedBatch(noteIds, pinned)
            _snackbarMessage.value = if (pinned) "Notas ancladas" else "Notas desancladas"
        }
    }

    fun setNotesArchivedBatch(noteIds: Set<String>, archived: Boolean) {
        if (noteIds.isEmpty()) return
        viewModelScope.launch {
            notesRepository.setArchivedBatch(noteIds, archived)
            _snackbarMessage.value = if (archived) "Notas archivadas" else "Notas restauradas a Notas"
        }
    }

    fun moveNotesToFolderBatch(noteIds: Set<String>, folderId: String?) {
        if (noteIds.isEmpty()) return
        viewModelScope.launch {
            notesRepository.moveNotesToFolderBatch(noteIds, folderId)
            _snackbarMessage.value = "Carpeta actualizada"
        }
    }

    fun moveNotesToTrashBatch(noteIds: Set<String>) {
        if (noteIds.isEmpty()) return
        viewModelScope.launch {
            notesRepository.moveNotesToTrashBatch(noteIds)
            _snackbarMessage.value = if (noteIds.size == 1) {
                "Nota movida a papelera (7 días)"
            } else {
                "${noteIds.size} notas movidas a papelera (7 días)"
            }
        }
    }

    fun applyNoteColorAndBackgroundBatch(
        noteIds: Set<String>,
        color: com.example.model.notes.NoteColorOption,
        background: com.example.model.notes.NoteBackgroundOption
    ) {
        if (noteIds.isEmpty()) return
        viewModelScope.launch {
            notesRepository.applyColorAndBackgroundBatch(noteIds, color, background)
        }
    }

    fun applyNoteLabelsBatch(noteIds: Set<String>, labelIds: List<String>) {
        if (noteIds.isEmpty()) return
        viewModelScope.launch {
            notesRepository.applyLabelsBatch(noteIds, labelIds)
        }
    }

    fun duplicateNotesBatch(noteIds: Set<String>) {
        if (noteIds.isEmpty()) return
        viewModelScope.launch {
            val copies = notesRepository.duplicateNotes(noteIds)
            _snackbarMessage.value = if (copies.size <= 1) "Copia de nota creada" else "${copies.size} copias creadas"
        }
    }

    // ---------------- Editor completo de Notas Nexo + Formato .nxn + Autoguardado ----------------

    fun openNoteEditor(
        existingNote: com.example.model.notes.NoteModel?,
        initialType: com.example.model.notes.NoteType = com.example.model.notes.NoteType.TEXT,
        searchQueryHighlight: String = "",
        returnToBrowser: Boolean = false
    ) {
        noteAutoSaveJob?.cancel()
        noteUndoStack.clear()
        noteRedoStack.clear()
        activeNoteReturnToBrowser = returnToBrowser

        viewModelScope.launch {
            val loaded = if (existingNote != null) {
                notesRepository.getNoteById(existingNote.id) ?: existingNote
            } else {
                val allExisting = notesUiState.value.visibleNotes
                val nextManualOrder = (allExisting.minOfOrNull { it.manualOrder } ?: 0) - 1
                val activeFolderId = if (!returnToBrowser) _noteFolderId.value else null
                val activeLabelId = if (!returnToBrowser) _noteLabelId.value else null
                val seedChecklist = if (initialType == com.example.model.notes.NoteType.CHECKLIST) {
                    listOf(com.example.model.notes.NoteChecklistItem(orderIndex = 0))
                } else {
                    emptyList()
                }
                com.example.model.notes.NoteModel(
                    type = initialType,
                    checklist = seedChecklist,
                    folderId = activeFolderId,
                    labelIds = listOfNotNull(activeLabelId),
                    manualOrder = nextManualOrder
                )
            }
            val now = System.currentTimeMillis()
            val prepared = if (existingNote != null) {
                loaded.copy(lastOpenedAt = now).also { updated ->
                    notesRepository.saveNote(updated)
                    recordOpenedNote(updated)
                }
            } else {
                loaded
            }
            activeNoteWasPersisted = existingNote != null
            _activeNote.value = prepared
            syncNoteUndoRedoFlags()
            _activeScreen.value = ActiveScreen.NoteEditor(
                noteId = prepared.id,
                initialType = prepared.type,
                searchQueryHighlight = searchQueryHighlight,
                returnToBrowser = returnToBrowser
            )
        }
    }

    fun updateActiveNote(
        pushUndo: Boolean = true,
        transform: (com.example.model.notes.NoteModel) -> com.example.model.notes.NoteModel
    ) {
        val current = _activeNote.value ?: return
        val next = transform(current).copy(updatedAt = System.currentTimeMillis())
        if (next == current) return
        if (pushUndo) {
            if (noteUndoStack.size >= 60) noteUndoStack.removeFirst()
            noteUndoStack.addLast(current)
            noteRedoStack.clear()
        }
        _activeNote.value = next
        syncNoteUndoRedoFlags()
        scheduleActiveNoteAutoSave()
    }

    fun undoNoteEdit() {
        val prev = noteUndoStack.removeLastOrNull() ?: return
        _activeNote.value?.let { noteRedoStack.addLast(it) }
        _activeNote.value = prev.copy(updatedAt = System.currentTimeMillis())
        syncNoteUndoRedoFlags()
        scheduleActiveNoteAutoSave()
    }

    fun redoNoteEdit() {
        val next = noteRedoStack.removeLastOrNull() ?: return
        _activeNote.value?.let { noteUndoStack.addLast(it) }
        _activeNote.value = next.copy(updatedAt = System.currentTimeMillis())
        syncNoteUndoRedoFlags()
        scheduleActiveNoteAutoSave()
    }

    fun flushActiveNoteAutoSave() {
        val current = _activeNote.value ?: return
        noteAutoSaveJob?.cancel()
        if (current.isCompletelyEmpty()) {
            if (current.isUnlocated && activeNoteWasPersisted) {
                viewModelScope.launch(kotlinx.coroutines.NonCancellable) {
                    notesRepository.deleteNotePermanently(current.id)
                    activeNoteWasPersisted = false
                }
            }
            return
        }
        viewModelScope.launch(kotlinx.coroutines.NonCancellable) {
            persistAndSyncNote(current)
        }
    }

    fun requestExitNoteEditor(onNeedSafPicker: (com.example.model.notes.NoteModel) -> Unit) {
        noteAutoSaveJob?.cancel()
        val current = _activeNote.value ?: run {
            navigateAfterNoteEditor()
            return
        }
        viewModelScope.launch {
            if (current.isCompletelyEmpty()) {
                if (current.isUnlocated && (activeNoteWasPersisted || notesRepository.getNoteById(current.id) != null)) {
                    notesRepository.deleteNotePermanently(current.id)
                }
                clearActiveNoteState()
                navigateAfterNoteEditor()
                return@launch
            }
            val saved = persistAndSyncNote(current)
            val dismissedOnce = saved.id in settingsFlow.value.dismissedNoteLocationIds
            if (saved.isUnlocated && !dismissedOnce) {
                onNeedSafPicker(saved)
            } else {
                clearActiveNoteState()
                navigateAfterNoteEditor()
            }
        }
    }

    private var pendingNoteLocationRequest: Pair<com.example.model.notes.NoteModel, Boolean>? = null

    fun setPendingNoteLocationRequest(note: com.example.model.notes.NoteModel?, exitAfter: Boolean = false) {
        pendingNoteLocationRequest = if (note != null) note to exitAfter else null
    }

    fun consumePendingNoteLocationRequest(): Pair<com.example.model.notes.NoteModel, Boolean>? {
        val req = pendingNoteLocationRequest
        pendingNoteLocationRequest = null
        return req
    }

    fun saveNoteToDefaultFolder(
        noteId: String,
        exitEditorAfterSave: Boolean = true,
        onFallbackPickFolder: (com.example.model.notes.NoteModel) -> Unit
    ) {
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            val current = _activeNote.value?.takeIf { it.id == noteId }
                ?: notesRepository.getNoteById(noteId)
                ?: return@launch
            val prefs = preferences.settings.first()
            val treeUriStr = prefs.defaultNotesFolderUri
            val treeUri = treeUriStr?.let { runCatching { android.net.Uri.parse(it) }.getOrNull() }
            if (treeUri == null) {
                onFallbackPickFolder(current)
                return@launch
            }
            val savedOk = createAndWriteNoteInTree(ctx, current, treeUri, prefs.defaultNotesFolderName, exitEditorAfterSave)
            if (!savedOk) {
                preferences.setDefaultNotesFolder(null, null)
                _snackbarMessage.value = "No se pudo escribir en la carpeta por defecto. Elige una nueva ubicación."
                onFallbackPickFolder(current)
            }
        }
    }

    fun saveNoteToPickedTreeFolder(
        noteId: String,
        treeUri: android.net.Uri,
        folderDisplayName: String?,
        exitEditorAfterSave: Boolean = true
    ) {
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            val current = _activeNote.value?.takeIf { it.id == noteId }
                ?: notesRepository.getNoteById(noteId)
                ?: return@launch
            val cleanFolderName = folderDisplayName?.takeIf { it.isNotBlank() } ?: treeUri.lastPathSegment ?: "Carpeta de notas"
            preferences.setDefaultNotesFolder(treeUri.toString(), cleanFolderName)
            val savedOk = createAndWriteNoteInTree(ctx, current, treeUri, cleanFolderName, exitEditorAfterSave)
            if (!savedOk) {
                _snackbarMessage.value = "No se pudo guardar la nota en «$cleanFolderName»"
            }
        }
    }

    private suspend fun createAndWriteNoteInTree(
        ctx: Application,
        current: com.example.model.notes.NoteModel,
        treeUri: android.net.Uri,
        folderDisplayName: String?,
        exitEditorAfterSave: Boolean
    ): Boolean {
        val toSave = if (!current.isCompletelyEmpty() || !current.isUnlocated) {
            notesRepository.saveNote(current)
        } else {
            current
        }
        val safeTitle = toSave.effectiveTitle()
            .replace(Regex("[\\\\/:*?\"<>|]"), "_")
            .ifBlank { "Nota" }
            .take(40)
        val fileName = "$safeTitle.nxn"
        val createdUri = withContext(Dispatchers.IO) {
            runCatching {
                val docTreeUri = android.provider.DocumentsContract.buildDocumentUriUsingTree(
                    treeUri,
                    android.provider.DocumentsContract.getTreeDocumentId(treeUri)
                )
                android.provider.DocumentsContract.createDocument(
                    ctx.contentResolver,
                    docTreeUri,
                    com.example.engine.notes.NoteNxnCodec.MIME_NXN,
                    fileName
                )
            }.getOrNull()
        } ?: return false

        val folderName = notesRepository.getAllFoldersSnapshot()
            .firstOrNull { it.id == toSave.folderId }?.name
        val res = com.example.engine.notes.NoteNxnCodec.relocateNoteToNewUri(
            context = ctx,
            note = toSave,
            oldUriString = toSave.savedFileUri,
            newUri = createdUri,
            newDisplayName = fileName,
            folderName = folderName
        )
        if (!res.success || res.newUriString.isNullOrBlank()) {
            return false
        }
        notesRepository.updateNoteSavedLocation(toSave.id, res.newUriString, res.displayName)
        if (_activeNote.value?.id == toSave.id) {
            _activeNote.value = _activeNote.value?.copy(
                savedFileUri = res.newUriString,
                savedDisplayName = res.displayName
            )
        }
        val targetLabel = folderDisplayName?.takeIf { it.isNotBlank() } ?: res.displayName ?: fileName
        _snackbarMessage.value = "Guardada en «$targetLabel»"
        if (exitEditorAfterSave && _activeScreen.value is ActiveScreen.NoteEditor) {
            clearActiveNoteState()
            navigateAfterNoteEditor()
        }
        return true
    }

    fun onNoteSafPickerCancelled(noteId: String, exitEditorAfterCancel: Boolean) {
        viewModelScope.launch {
            preferences.markNoteLocationPromptDismissed(noteId)
            val current = _activeNote.value
            if (current != null && current.id == noteId && !current.isCompletelyEmpty()) {
                persistAndSyncNote(current)
            }
            _snackbarMessage.value = "Nota guardada en «Sin ubicar»"
            if (exitEditorAfterCancel && _activeScreen.value is ActiveScreen.NoteEditor) {
                clearActiveNoteState()
                navigateAfterNoteEditor()
            }
        }
    }

    fun relocateNoteToSafUri(
        noteId: String,
        newUri: android.net.Uri,
        resolvedDisplayName: String?,
        exitEditorAfterSave: Boolean = false
    ) {
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            val current = _activeNote.value?.takeIf { it.id == noteId }
                ?: notesRepository.getNoteById(noteId)
                ?: return@launch
            val toSave = if (!current.isCompletelyEmpty() || !current.isUnlocated) {
                notesRepository.saveNote(current)
            } else {
                current
            }
            val folderName = notesRepository.getAllFoldersSnapshot()
                .firstOrNull { it.id == toSave.folderId }?.name

            val res = com.example.engine.notes.NoteNxnCodec.relocateNoteToNewUri(
                context = ctx,
                note = toSave,
                oldUriString = toSave.savedFileUri,
                newUri = newUri,
                newDisplayName = resolvedDisplayName,
                folderName = folderName
            )
            if (res.success && !res.newUriString.isNullOrBlank()) {
                notesRepository.updateNoteSavedLocation(toSave.id, res.newUriString, res.displayName)
                if (_activeNote.value?.id == toSave.id) {
                    _activeNote.value = _activeNote.value?.copy(
                        savedFileUri = res.newUriString,
                        savedDisplayName = res.displayName
                    )
                }
            }
            _snackbarMessage.value = res.message
            if (exitEditorAfterSave && res.success && _activeScreen.value is ActiveScreen.NoteEditor) {
                clearActiveNoteState()
                navigateAfterNoteEditor()
            }
        }
    }

    fun importAndOpenNxnUri(uri: android.net.Uri, displayName: String?, password: String? = null) {
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            val folders = notesRepository.getAllFoldersSnapshot()
            val result = com.example.engine.notes.NoteNxnCodec.readNoteFromUri(
                context = ctx,
                sourceUri = uri,
                existingFolders = folders,
                resolvedDisplayName = displayName,
                password = password
            )
            result.onSuccess { imported ->
                _pendingEncryptedImport.value = null
                val saved = notesRepository.saveNote(imported)
                openNoteEditor(existingNote = saved, initialType = saved.type, returnToBrowser = false)
            }.onFailure { err ->
                if (err is com.example.engine.notes.NotePasswordRequiredException) {
                    _pendingEncryptedImport.value = uri to false
                } else {
                    _snackbarMessage.value = "No se pudo abrir .nxn: ${err.localizedMessage ?: "archivo inválido"}"
                }
            }
        }
    }

    fun moveActiveOrSelectedNoteToTrash(noteId: String) {
        noteAutoSaveJob?.cancel()
        viewModelScope.launch {
            notesRepository.moveNoteToTrash(noteId)
            _snackbarMessage.value = "Nota movida a papelera (se conserva 7 días)"
            if (_activeScreen.value is ActiveScreen.NoteEditor) {
                clearActiveNoteState()
                navigateAfterNoteEditor()
            }
        }
    }

    fun duplicateSingleNoteAndNotify(note: com.example.model.notes.NoteModel) {
        viewModelScope.launch {
            persistAndSyncNote(note)
            val copies = notesRepository.duplicateNotes(setOf(note.id))
            _snackbarMessage.value = if (copies.isNotEmpty()) "Copia de nota creada" else "No se pudo copiar"
        }
    }

    private fun scheduleActiveNoteAutoSave() {
        noteAutoSaveJob?.cancel()
        val snapshot = _activeNote.value ?: return
        if (snapshot.isCompletelyEmpty() && !activeNoteWasPersisted) return
        noteAutoSaveJob = viewModelScope.launch {
            kotlinx.coroutines.delay(350)
            persistAndSyncNote(_activeNote.value ?: return@launch)
        }
    }

    private suspend fun persistAndSyncNote(note: com.example.model.notes.NoteModel): com.example.model.notes.NoteModel {
        val saved = notesRepository.saveNote(note)
        activeNoteWasPersisted = true
        if (_activeNote.value?.id == saved.id) {
            _activeNote.value = _activeNote.value?.copy(
                updatedAt = saved.updatedAt,
                lastOpenedAt = saved.lastOpenedAt
            )
        }
        if (!saved.isUnlocated) {
            syncNoteToSafUriIfLocated(saved)
        }
        recordOpenedNote(saved)
        return saved
    }

    private suspend fun syncNoteToSafUriIfLocated(note: com.example.model.notes.NoteModel) {
        val uriStr = note.savedFileUri ?: return
        val ctx = getApplication<Application>()
        val uri = runCatching { android.net.Uri.parse(uriStr) }.getOrNull() ?: return
        val folderName = notesRepository.getAllFoldersSnapshot()
            .firstOrNull { it.id == note.folderId }?.name
        com.example.engine.notes.NoteNxnCodec.writeNoteToUri(ctx, note, uri, folderName)
    }

    private fun syncNoteUndoRedoFlags() {
        _noteCanUndo.value = noteUndoStack.isNotEmpty()
        _noteCanRedo.value = noteRedoStack.isNotEmpty()
    }

    private fun clearActiveNoteState() {
        noteAutoSaveJob?.cancel()
        noteAudioController.releaseAll()
        _activeNote.value = null
        noteUndoStack.clear()
        noteRedoStack.clear()
        _noteCanUndo.value = false
        _noteCanRedo.value = false
        activeNoteWasPersisted = false
    }

    fun consumeWidgetQuickAction() {
        _pendingWidgetQuickAction.value = null
    }

    fun openNoteById(noteId: String, returnToBrowser: Boolean = false) {
        viewModelScope.launch {
            val found = notesRepository.getNoteById(noteId)
            if (found != null && !found.isTrashed) {
                openNoteEditor(existingNote = found, initialType = found.type, returnToBrowser = returnToBrowser)
            } else {
                navigateToNotes()
            }
        }
    }

    fun handleNoteWidgetAction(action: String, noteId: String?) {
        when (action) {
            com.example.notes.widgets.NexoNotesWidgetContract.ACTION_OPEN_NOTES -> navigateToNotes()
            com.example.notes.widgets.NexoNotesWidgetContract.ACTION_OPEN_NOTE -> {
                if (!noteId.isNullOrBlank()) openNoteById(noteId, returnToBrowser = false)
                else navigateToNotes()
            }
            com.example.notes.widgets.NexoNotesWidgetContract.ACTION_NEW_TEXT -> {
                openNoteEditor(null, com.example.model.notes.NoteType.TEXT, returnToBrowser = false)
            }
            com.example.notes.widgets.NexoNotesWidgetContract.ACTION_NEW_CHECKLIST -> {
                openNoteEditor(null, com.example.model.notes.NoteType.CHECKLIST, returnToBrowser = false)
            }
            com.example.notes.widgets.NexoNotesWidgetContract.ACTION_NEW_DRAWING,
            com.example.notes.widgets.NexoNotesWidgetContract.ACTION_NEW_PHOTO,
            com.example.notes.widgets.NexoNotesWidgetContract.ACTION_NEW_AUDIO -> {
                openNoteEditor(null, com.example.model.notes.NoteType.TEXT, returnToBrowser = false)
                _pendingWidgetQuickAction.value = action
            }
        }
    }

    fun attachPhotoFileToActiveNote(photoFile: java.io.File) {
        val note = _activeNote.value ?: return
        val att = com.example.engine.notes.NoteMediaAndAudioEngine.saveCapturedPhotoFile(note.id, photoFile) ?: return
        updateActiveNote(pushUndo = true) { cur ->
            cur.copy(attachments = cur.attachments + att.copy(orderIndex = cur.attachments.size))
        }
    }

    fun importImageUriToActiveNote(uri: android.net.Uri) {
        val note = _activeNote.value ?: return
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            com.example.engine.notes.NoteMediaAndAudioEngine.importImageFromUri(ctx, note.id, uri)
                .onSuccess { att ->
                    updateActiveNote(pushUndo = true) { cur ->
                        cur.copy(attachments = cur.attachments + att.copy(orderIndex = cur.attachments.size))
                    }
                }
                .onFailure { ex ->
                    _snackbarMessage.value = ex.localizedMessage ?: "No se pudo adjuntar la imagen"
                }
        }
    }

    fun saveDrawingBitmapToActiveNote(bitmap: android.graphics.Bitmap, existingAttachmentId: String? = null) {
        val note = _activeNote.value ?: return
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            com.example.engine.notes.NoteMediaAndAudioEngine.saveDrawingBitmap(
                context = ctx,
                noteId = note.id,
                bitmap = bitmap,
                existingAttachmentId = existingAttachmentId
            ).onSuccess { att ->
                updateActiveNote(pushUndo = true) { cur ->
                    val updatedList = if (existingAttachmentId != null && cur.attachments.any { it.id == existingAttachmentId }) {
                        cur.attachments.map { if (it.id == existingAttachmentId) att.copy(orderIndex = it.orderIndex) else it }
                    } else {
                        cur.attachments + att.copy(orderIndex = cur.attachments.size)
                    }
                    cur.copy(attachments = updatedList)
                }
            }.onFailure { ex ->
                _snackbarMessage.value = ex.localizedMessage ?: "No se pudo guardar el dibujo"
            }
        }
    }

    fun toggleActiveNoteVoiceRecording() {
        val note = _activeNote.value ?: return
        val ctx = getApplication<Application>()
        if (noteAudioController.isRecording.value) {
            noteAudioController.stopRecording()
                .onSuccess { att ->
                    updateActiveNote(pushUndo = true) { cur ->
                        cur.copy(attachments = cur.attachments + att.copy(orderIndex = cur.attachments.size))
                    }
                }
                .onFailure { ex ->
                    _snackbarMessage.value = ex.localizedMessage ?: "Error al finalizar grabación"
                }
        } else {
            noteAudioController.startRecording(ctx, note.id)
                .onFailure { ex ->
                    _snackbarMessage.value = ex.localizedMessage ?: "No se pudo iniciar la grabación"
                }
        }
    }

    fun importAudioUriToActiveNote(uri: android.net.Uri) {
        val note = _activeNote.value ?: return
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            com.example.engine.notes.NoteMediaAndAudioEngine.importAudioFromUri(ctx, note.id, uri)
                .onSuccess { att ->
                    updateActiveNote(pushUndo = true) { cur ->
                        cur.copy(attachments = cur.attachments + att.copy(orderIndex = cur.attachments.size))
                    }
                }
                .onFailure { ex ->
                    _snackbarMessage.value = ex.localizedMessage ?: "No se pudo adjuntar el audio"
                }
        }
    }

    fun saveReminderForNote(noteId: String, reminder: com.example.model.notes.NoteReminder) {
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            val active = _activeNote.value
            if (active != null && active.id == noteId) {
                updateActiveNote(pushUndo = true) { cur -> cur.copy(reminder = reminder) }
                val updated = active.copy(reminder = reminder)
                com.example.notes.NoteReminderScheduler.scheduleNoteReminder(ctx, updated)
            } else {
                val existing = notesRepository.getNoteById(noteId) ?: return@launch
                notesRepository.saveNote(existing.copy(reminder = reminder))
            }
            _snackbarMessage.value = "Recordatorio guardado"
        }
    }

    fun removeReminderForNote(noteId: String) {
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            com.example.notes.NoteReminderScheduler.cancelNoteReminder(ctx, noteId)
            val active = _activeNote.value
            if (active != null && active.id == noteId) {
                updateActiveNote(pushUndo = true) { cur -> cur.copy(reminder = null) }
            } else {
                val existing = notesRepository.getNoteById(noteId) ?: return@launch
                notesRepository.saveNote(existing.copy(reminder = null))
            }
            _snackbarMessage.value = "Recordatorio eliminado"
        }
    }

    fun buildNoteShareChooser(
        note: com.example.model.notes.NoteModel,
        format: com.example.engine.notes.NoteSendFormat,
        onChooserReady: (android.content.Intent) -> Unit
    ) {
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            val allFolders = notesRepository.getAllFoldersSnapshot()
            val allLabels = notesUiState.value.allLabels
            val folderName = note.folderId?.let { fid -> allFolders.firstOrNull { it.id == fid }?.name }
            val labelNames = note.labelIds.mapNotNull { lid -> allLabels.firstOrNull { it.id == lid }?.name }

            when (format) {
                com.example.engine.notes.NoteSendFormat.TEXT -> {
                    val intent = com.example.engine.notes.NoteShareAndPdfExporter.buildTextShareChooser(
                        context = ctx,
                        note = note,
                        folderName = folderName,
                        labelNames = labelNames
                    )
                    onChooserReady(intent)
                }
                com.example.engine.notes.NoteSendFormat.PDF -> {
                    com.example.engine.notes.NoteShareAndPdfExporter.buildPdfShareChooser(
                        context = ctx,
                        note = note,
                        folderName = folderName,
                        labelNames = labelNames
                    ).onSuccess { chooser ->
                        onChooserReady(chooser)
                    }.onFailure { err ->
                        _snackbarMessage.value = "No se pudo generar el PDF de la nota: ${err.localizedMessage ?: "error"}"
                    }
                }
            }
        }
    }

    fun exportAllNotesBackupToUri(targetUri: android.net.Uri, password: String? = null) {
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            com.example.engine.notes.NotesBackupEngine.exportBackupToUri(
                context = ctx,
                dao = database.notesDao(),
                targetUri = targetUri,
                password = password
            )
                .onSuccess { count ->
                    _snackbarMessage.value = if (password.isNullOrEmpty()) {
                        "Copia de seguridad exportada ($count notas)"
                    } else {
                        "Copia cifrada exportada ($count notas)"
                    }
                }
                .onFailure { err ->
                    _snackbarMessage.value = "Error al exportar copia: ${err.localizedMessage ?: "desconocido"}"
                }
        }
    }

    fun importNotesBackupFromUri(sourceUri: android.net.Uri, password: String? = null) {
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            com.example.engine.notes.NotesBackupEngine.importBackupFromUri(
                context = ctx,
                dao = database.notesDao(),
                sourceUri = sourceUri,
                password = password
            )
                .onSuccess { summary ->
                    _pendingEncryptedImport.value = null
                    _snackbarMessage.value =
                        "Copia importada: +${summary.addedNotes} nuevas, ${summary.updatedNewerNotes} actualizadas, ${summary.keptExistingNotes} sin cambios"
                }
                .onFailure { err ->
                    if (err is com.example.engine.notes.NotePasswordRequiredException) {
                        _pendingEncryptedImport.value = sourceUri to true
                    } else {
                        _snackbarMessage.value = "No se pudo importar la copia: ${err.localizedMessage ?: "archivo inválido"}"
                    }
                }
        }
    }

    fun dismissEncryptedImportPrompt() {
        _pendingEncryptedImport.value = null
    }

    override fun onCleared() {
        noteAudioController.releaseAll()
        super.onCleared()
    }

    private fun navigateAfterNoteEditor() {
        _activeScreen.value = if (activeNoteReturnToBrowser) ActiveScreen.Browser else ActiveScreen.Notes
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
