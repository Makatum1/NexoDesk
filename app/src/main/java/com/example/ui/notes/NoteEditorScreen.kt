package com.example.ui.notes

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.DriveFileMove
import androidx.compose.material.icons.automirrored.filled.Label
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddBox
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.FormatBold
import androidx.compose.material.icons.filled.FormatItalic
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.StrikethroughS
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.engine.notes.NoteFormattingEngine
import com.example.engine.notes.NotesSearchEngine
import com.example.engine.notes.PendingNoteFormatting
import com.example.model.EsFormat
import com.example.model.notes.NoteAttachment
import com.example.model.notes.NoteAttachmentKind
import com.example.model.notes.NoteChecklistItem
import com.example.model.notes.NoteFolder
import com.example.model.notes.NoteLabel
import com.example.model.notes.NoteModel
import com.example.model.notes.NoteType
import com.example.ui.theme.NexoOrange
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun NoteEditorScreen(
    note: NoteModel,
    folders: List<NoteFolder>,
    labels: List<NoteLabel>,
    canUndo: Boolean,
    canRedo: Boolean,
    isDarkTheme: Boolean,
    initialSearchQuery: String = "",
    playingAudioAttachmentId: String? = null,
    audioPlaybackPositionMs: Long = 0L,
    audioPlaybackDurationMs: Long = 0L,
    isRecordingAudio: Boolean = false,
    onUpdateNote: (pushUndo: Boolean, transform: (NoteModel) -> NoteModel) -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onFlushAutoSave: () -> Unit,
    onRequestExit: () -> Unit,
    onRelocateFile: () -> Unit,
    onDuplicate: () -> Unit,
    onSend: () -> Unit,
    onMoveToTrash: () -> Unit,
    onCreateFolder: (String) -> Unit,
    onCreateLabel: (String) -> Unit,
    onOpenReminderDialog: () -> Unit = {},
    onTakePhoto: () -> Unit = {},
    onPickImage: () -> Unit = {},
    onOpenDrawing: (existingAttachment: NoteAttachment?) -> Unit = {},
    onToggleRecordAudio: () -> Unit = {},
    onPickAudioFile: () -> Unit = {},
    onTogglePlayAudio: (NoteAttachment) -> Unit = {},
    onSeekAudio: (Long) -> Unit = {},
    recentDocuments: List<com.example.data.RecentDocumentEntry> = emptyList(),
    onSelectRecent: (com.example.data.RecentDocumentEntry) -> Unit = {}
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                onFlushAutoSave()
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    BackHandler(onBack = onRequestExit)

    val scope = rememberCoroutineScope()
    val scrollState = rememberScrollState()

    var showMoreMenu by remember { mutableStateOf(false) }
    var showAddMenu by remember { mutableStateOf(false) }
    var showFormatBar by remember { mutableStateOf(false) }
    var showAppearanceDialog by remember { mutableStateOf(false) }
    var showFolderDialog by remember { mutableStateOf(false) }
    var showLabelsDialog by remember { mutableStateOf(false) }
    var showSearchBar by remember(note.id, initialSearchQuery) {
        mutableStateOf(initialSearchQuery.isNotBlank())
    }
    var searchQuery by remember(note.id, initialSearchQuery) {
        mutableStateOf(initialSearchQuery)
    }
    var activeMatchIdx by remember(note.id, initialSearchQuery) { mutableIntStateOf(0) }

    // Selección actual para formato inline
    var bodySelection by remember(note.id) { mutableStateOf(TextRange(note.body.length)) }
    var pendingFormat by remember(note.id) { mutableStateOf(PendingNoteFormatting()) }
    var lastBodyLayout by remember(note.id) { mutableStateOf<TextLayoutResult?>(null) }

    val bodyMatches = remember(note.body, searchQuery) {
        NotesSearchEngine.findMatchRanges(note.body, searchQuery)
    }
    val titleMatches = remember(note.title, searchQuery) {
        NotesSearchEngine.findMatchRanges(note.title, searchQuery)
    }
    val totalSearchMatches = remember(note.title, note.body, note.checklist, searchQuery) {
        if (searchQuery.isBlank()) 0
        else if (note.type == NoteType.CHECKLIST) {
            titleMatches.size + note.checklist.sumOf {
                NotesSearchEngine.findMatchRanges(it.text, searchQuery).size
            }
        } else {
            titleMatches.size + bodyMatches.size
        }
    }

    // Ubicar en primera coincidencia al abrir búsqueda o cambiar término
    LaunchedEffect(note.id, searchQuery, totalSearchMatches) {
        if (searchQuery.isNotBlank() && totalSearchMatches > 0) {
            activeMatchIdx = 0
            val bodyIdx = 0 - titleMatches.size
            if (bodyIdx >= 0 && bodyIdx < bodyMatches.size) {
                val range = bodyMatches[bodyIdx]
                bodySelection = TextRange(range.start, range.endExclusive)
                val exactY = lastBodyLayout?.let { layout ->
                    runCatching { layout.getBoundingBox(range.start).top.toInt() }.getOrNull()
                }
                val approxY = exactY ?: if (note.body.isNotEmpty()) {
                    (scrollState.maxValue * (range.start.toFloat() / note.body.length.coerceAtLeast(1))).toInt()
                } else 0
                scope.launch { scrollState.animateScrollTo(approxY.coerceAtLeast(0)) }
            } else {
                scope.launch { scrollState.animateScrollTo(0) }
            }
        } else {
            activeMatchIdx = 0
        }
    }

    val jumpToMatch: (Int) -> Unit = { newIdx ->
        if (totalSearchMatches > 0) {
            val wrapped = ((newIdx % totalSearchMatches) + totalSearchMatches) % totalSearchMatches
            activeMatchIdx = wrapped
            val bodyIdx = wrapped - titleMatches.size
            if (bodyIdx >= 0 && bodyIdx < bodyMatches.size) {
                val range = bodyMatches[bodyIdx]
                bodySelection = TextRange(range.start, range.endExclusive)
                val exactY = lastBodyLayout?.let { layout ->
                    runCatching { layout.getBoundingBox(range.start).top.toInt() }.getOrNull()
                }
                val approxY = exactY ?: if (note.body.isNotEmpty()) {
                    (scrollState.maxValue * (range.start.toFloat() / note.body.length.coerceAtLeast(1))).toInt()
                } else 0
                scope.launch { scrollState.animateScrollTo(approxY.coerceAtLeast(0)) }
            } else {
                scope.launch { scrollState.animateScrollTo(0) }
            }
        }
    }

    val activeBodyMatchIndex = if (activeMatchIdx >= titleMatches.size) {
        activeMatchIdx - titleMatches.size
    } else -1

    val annotatedBody = remember(note.body, note.textSpans, searchQuery, activeBodyMatchIndex) {
        NoteFormattingEngine.buildAnnotatedBody(
            text = note.body,
            spans = note.textSpans,
            searchQuery = searchQuery,
            activeSearchIndex = activeBodyMatchIndex
        )
    }

    val folderName = remember(folders, note.folderId) {
        note.folderId?.let { fid -> folders.firstOrNull { it.id == fid }?.name }
    }
    val noteLabels = remember(labels, note.labelIds) {
        note.labelIds.mapNotNull { lid -> labels.firstOrNull { it.id == lid } }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        NoteBackgroundSurfaceCanvas(
            colorOption = note.color,
            backgroundOption = note.background,
            isDarkTheme = isDarkTheme,
            modifier = Modifier.fillMaxSize()
        )

        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                    navigationIcon = {
                        IconButton(
                            onClick = onRequestExit,
                            modifier = Modifier.testTag("note_editor_back")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.cd_back)
                            )
                        }
                    },
                    title = {
                        Surface(
                            onClick = onRelocateFile,
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Icon(
                                    imageVector = if (note.isUnlocated) {
                                        Icons.Filled.FolderOpen
                                    } else {
                                        Icons.AutoMirrored.Filled.DriveFileMove
                                    },
                                    contentDescription = null,
                                    tint = NexoOrange,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = note.savedDisplayName?.takeIf { !note.isUnlocated } ?: "Sin ubicar (.nxn)",
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    },
                    actions = {
                        com.example.ui.components.RecentDocumentsActionButton(
                            recentDocuments = recentDocuments,
                            currentItemId = note.id,
                            currentItemKind = com.example.data.RecentItemKind.NOTE,
                            accentColor = NexoOrange,
                            iconTint = MaterialTheme.colorScheme.onSurface,
                            testTag = "note_editor_recent_documents_button",
                            onSelectRecent = onSelectRecent
                        )
                        IconButton(
                            onClick = {
                                onUpdateNote(true) { cur ->
                                    cur.copy(isPinned = !cur.isPinned, isArchived = false)
                                }
                            },
                            modifier = Modifier.testTag("note_editor_pin")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PushPin,
                                contentDescription = if (note.isPinned) "Desanclar" else "Anclar",
                                tint = if (note.isPinned) NexoOrange else MaterialTheme.colorScheme.onSurface
                            )
                        }
                        IconButton(
                            onClick = onOpenReminderDialog,
                            modifier = Modifier.testTag("note_editor_reminder")
                        ) {
                            Icon(
                                imageVector = if (note.reminder?.enabled == true) {
                                    Icons.Filled.Notifications
                                } else {
                                    Icons.Filled.NotificationsNone
                                },
                                contentDescription = "Recordatorio",
                                tint = if (note.reminder?.enabled == true) NexoOrange else MaterialTheme.colorScheme.onSurface
                            )
                        }
                        IconButton(
                            onClick = {
                                onUpdateNote(true) { cur ->
                                    val nextArch = !cur.isArchived
                                    cur.copy(isArchived = nextArch, isPinned = if (nextArch) false else cur.isPinned)
                                }
                            },
                            modifier = Modifier.testTag("note_editor_archive")
                        ) {
                            Icon(
                                imageVector = if (note.isArchived) Icons.Filled.Unarchive else Icons.Filled.Archive,
                                contentDescription = if (note.isArchived) "Desarchivar" else "Archivar"
                            )
                        }
                        Box {
                            IconButton(
                                onClick = { showMoreMenu = true },
                                modifier = Modifier.testTag("note_editor_more")
                            ) {
                                Icon(Icons.Filled.MoreVert, contentDescription = "Opciones de nota")
                            }
                            DropdownMenu(
                                expanded = showMoreMenu,
                                onDismissRequest = { showMoreMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Buscar en esta nota") },
                                    leadingIcon = { Icon(Icons.Filled.Search, null) },
                                    onClick = {
                                        showMoreMenu = false
                                        showSearchBar = !showSearchBar
                                    }
                                )
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            if (note.type == NoteType.TEXT) "Convertir a lista" else "Convertir a texto"
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            if (note.type == NoteType.TEXT) Icons.Filled.CheckBox else Icons.Filled.TextFields,
                                            null
                                        )
                                    },
                                    onClick = {
                                        showMoreMenu = false
                                        onUpdateNote(true) { cur -> convertNoteType(cur) }
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Cambiar ubicación (.nxn)") },
                                    leadingIcon = { Icon(Icons.AutoMirrored.Filled.DriveFileMove, null) },
                                    onClick = {
                                        showMoreMenu = false
                                        onRelocateFile()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Hacer copia") },
                                    leadingIcon = { Icon(Icons.Filled.ContentCopy, null) },
                                    onClick = {
                                        showMoreMenu = false
                                        onDuplicate()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Enviar (Texto / PDF)") },
                                    leadingIcon = { Icon(Icons.Filled.Share, null) },
                                    onClick = {
                                        showMoreMenu = false
                                        onSend()
                                    }
                                )
                                HorizontalDivider()
                                DropdownMenuItem(
                                    text = { Text("Mover a papelera", color = MaterialTheme.colorScheme.error) },
                                    leadingIcon = { Icon(Icons.Filled.Delete, null, tint = MaterialTheme.colorScheme.error) },
                                    onClick = {
                                        showMoreMenu = false
                                        onMoveToTrash()
                                    }
                                )
                            }
                        }
                    }
                )
            },
            bottomBar = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.92f))
                        .navigationBarsPadding()
                        .imePadding()
                ) {
                    AnimatedVisibility(visible = showFormatBar && note.type == NoteType.TEXT) {
                        NoteFormattingRibbon(
                            pending = pendingFormat,
                            onToggleBold = {
                                applyFormatToggle(
                                    note = note,
                                    selection = bodySelection,
                                    pending = pendingFormat,
                                    updatePending = { pendingFormat = it.copy(bold = !it.bold) },
                                    transformSpan = { s -> s.copy(bold = !s.bold) },
                                    onUpdateNote = onUpdateNote
                                )
                            },
                            onToggleItalic = {
                                applyFormatToggle(
                                    note = note,
                                    selection = bodySelection,
                                    pending = pendingFormat,
                                    updatePending = { pendingFormat = it.copy(italic = !it.italic) },
                                    transformSpan = { s -> s.copy(italic = !s.italic) },
                                    onUpdateNote = onUpdateNote
                                )
                            },
                            onSelectHighlight = { hex ->
                                applyFormatToggle(
                                    note = note,
                                    selection = bodySelection,
                                    pending = pendingFormat,
                                    updatePending = { pendingFormat = it.copy(highlightColorHex = hex) },
                                    transformSpan = { s -> s.copy(highlightColorHex = hex) },
                                    onUpdateNote = onUpdateNote
                                )
                            },
                            onSelectTextColor = { hex ->
                                applyFormatToggle(
                                    note = note,
                                    selection = bodySelection,
                                    pending = pendingFormat,
                                    updatePending = { pendingFormat = it.copy(textColorHex = hex) },
                                    transformSpan = { s -> s.copy(textColorHex = hex) },
                                    onUpdateNote = onUpdateNote
                                )
                            },
                            onToggleStrike = {
                                applyFormatToggle(
                                    note = note,
                                    selection = bodySelection,
                                    pending = pendingFormat,
                                    updatePending = { pendingFormat = it.copy(strikethrough = !it.strikethrough) },
                                    transformSpan = { s -> s.copy(strikethrough = !s.strikethrough) },
                                    onUpdateNote = onUpdateNote
                                )
                            },
                            onClearFormat = {
                                if (!bodySelection.collapsed) {
                                    onUpdateNote(true) { cur ->
                                        cur.copy(
                                            textSpans = NoteFormattingEngine.clearFormattingOnSelection(
                                                cur.body.length,
                                                cur.textSpans,
                                                bodySelection.start,
                                                bodySelection.end
                                            )
                                        )
                                    }
                                }
                                pendingFormat = PendingNoteFormatting()
                            }
                        )
                    }

                    HorizontalDivider()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { showAddMenu = true },
                                modifier = Modifier.testTag("note_editor_add_button")
                            ) {
                                Icon(Icons.Filled.AddBox, contentDescription = "Añadir contenido")
                            }
                            if (note.type == NoteType.TEXT) {
                                IconButton(
                                    onClick = { showFormatBar = !showFormatBar },
                                    modifier = Modifier.testTag("note_editor_format_toggle")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.TextFields,
                                        contentDescription = "Formato de texto",
                                        tint = if (showFormatBar || pendingFormat.hasAny) NexoOrange else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                            IconButton(
                                onClick = { showAppearanceDialog = true },
                                modifier = Modifier.testTag("note_editor_palette_button")
                            ) {
                                Icon(Icons.Filled.Palette, contentDescription = "Color y fondo")
                            }
                            IconButton(
                                onClick = onUndo,
                                enabled = canUndo,
                                modifier = Modifier.testTag("note_editor_undo")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Deshacer")
                            }
                            IconButton(
                                onClick = onRedo,
                                enabled = canRedo,
                                modifier = Modifier.testTag("note_editor_redo")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = "Rehacer")
                            }
                        }

                        Text(
                            text = "Edit. ${EsFormat.formatTime24h(note.updatedAt)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(end = 10.dp)
                        )
                    }
                }
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(scrollState)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AnimatedVisibility(visible = showSearchBar) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Icon(Icons.Filled.Search, null, tint = NexoOrange, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            BasicTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(
                                    color = MaterialTheme.colorScheme.onSurface
                                ),
                                cursorBrush = SolidColor(NexoOrange),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("note_editor_search_input"),
                                decorationBox = { inner ->
                                    if (searchQuery.isEmpty()) {
                                        Text(
                                            "Buscar en esta nota…",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    inner()
                                }
                            )
                            Text(
                                text = if (totalSearchMatches == 0) "0" else "${activeMatchIdx + 1} de $totalSearchMatches",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .padding(horizontal = 6.dp)
                                    .testTag("note_editor_search_counter")
                            )
                            IconButton(
                                onClick = { jumpToMatch(activeMatchIdx - 1) },
                                enabled = totalSearchMatches > 0,
                                modifier = Modifier.size(32.dp).testTag("note_editor_search_prev")
                            ) {
                                Icon(Icons.Filled.KeyboardArrowUp, contentDescription = "Anterior")
                            }
                            IconButton(
                                onClick = { jumpToMatch(activeMatchIdx + 1) },
                                enabled = totalSearchMatches > 0,
                                modifier = Modifier.size(32.dp).testTag("note_editor_search_next")
                            ) {
                                Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "Siguiente")
                            }
                            IconButton(
                                onClick = {
                                    searchQuery = ""
                                    showSearchBar = false
                                },
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(Icons.Filled.Close, contentDescription = "Cerrar búsqueda", modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }

                // Adjuntos visuales (fotos y dibujos)
                val visualAttachments = remember(note.attachments) {
                    note.attachments.filter {
                        it.kind == NoteAttachmentKind.PHOTO || it.kind == NoteAttachmentKind.DRAWING
                    }
                }
                if (visualAttachments.isNotEmpty()) {
                    NoteVisualAttachmentsStrip(
                        attachments = visualAttachments,
                        onOpenAttachment = { att ->
                            if (att.kind == NoteAttachmentKind.DRAWING) onOpenDrawing(att)
                        },
                        onRemoveAttachment = { att ->
                            onUpdateNote(true) { cur ->
                                cur.copy(attachments = cur.attachments.filterNot { it.id == att.id })
                            }
                        }
                    )
                }

                // Audio adjunto / grabación activa
                val audioAttachments = remember(note.attachments) {
                    note.attachments.filter { it.kind == NoteAttachmentKind.AUDIO }
                }
                if (isRecordingAudio || audioAttachments.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (isRecordingAudio) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.errorContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(Icons.Filled.Mic, null, tint = MaterialTheme.colorScheme.error)
                                        Text("Grabando audio local…", fontWeight = FontWeight.SemiBold)
                                    }
                                    Button(
                                        onClick = onToggleRecordAudio,
                                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                                    ) { Text("Detener") }
                                }
                            }
                        }
                        audioAttachments.forEach { audioAtt ->
                            val isPlayingThis = playingAudioAttachmentId == audioAtt.id
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.78f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    IconButton(onClick = { onTogglePlayAudio(audioAtt) }) {
                                        Icon(
                                            imageVector = if (isPlayingThis) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                            contentDescription = if (isPlayingThis) "Pausar" else "Reproducir",
                                            tint = NexoOrange
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = audioAtt.displayName.ifBlank { "Nota de voz" },
                                            style = MaterialTheme.typography.labelLarge,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        val totalDur = if (isPlayingThis && audioPlaybackDurationMs > 0L) {
                                            audioPlaybackDurationMs
                                        } else audioAtt.durationMs
                                        val curPos = if (isPlayingThis) audioPlaybackPositionMs else 0L
                                        if (totalDur > 0L) {
                                            Slider(
                                                value = (curPos.toFloat() / totalDur.toFloat()).coerceIn(0f, 1f),
                                                onValueChange = { frac ->
                                                    if (isPlayingThis) onSeekAudio((frac * totalDur).toLong())
                                                },
                                                modifier = Modifier.height(24.dp)
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = {
                                            onUpdateNote(true) { cur ->
                                                cur.copy(attachments = cur.attachments.filterNot { it.id == audioAtt.id })
                                            }
                                        }
                                    ) {
                                        Icon(Icons.Filled.Close, contentDescription = "Quitar audio", modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }

                // Título editable (resalta coincidencias en búsqueda)
                val annotatedTitle = remember(note.title, searchQuery, activeMatchIdx, titleMatches.size) {
                    val activeTitleIdx = if (activeMatchIdx in 0 until titleMatches.size) activeMatchIdx else -1
                    NotesSearchEngine.highlightMatches(note.title, searchQuery, activeTitleIdx)
                }
                var titleSelection by remember(note.id) { mutableStateOf(TextRange(note.title.length)) }
                var titleFocused by remember(note.id) { mutableStateOf(false) }
                var lastTitleLayout by remember(note.id) { mutableStateOf<TextLayoutResult?>(null) }
                val safeTitleSel = TextRange(
                    titleSelection.start.coerceIn(0, annotatedTitle.length),
                    titleSelection.end.coerceIn(0, annotatedTitle.length)
                )
                val titleBringIntoView = rememberCursorAutoScrollRequester(
                    key = "title_${note.id}",
                    isFocused = titleFocused,
                    selection = safeTitleSel,
                    text = note.title,
                    layout = lastTitleLayout
                )
                BasicTextField(
                    value = TextFieldValue(annotatedTitle, safeTitleSel),
                    onValueChange = { nextVal ->
                        titleSelection = nextVal.selection
                        if (nextVal.text != note.title) {
                            onUpdateNote(true) { cur -> cur.copy(title = nextVal.text) }
                        }
                    },
                    onTextLayout = { lastTitleLayout = it },
                    textStyle = MaterialTheme.typography.headlineMedium.copy(
                        fontSize = 27.sp,
                        lineHeight = 33.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    cursorBrush = SolidColor(NexoOrange),
                    modifier = Modifier
                        .fillMaxWidth()
                        .bringIntoViewRequester(titleBringIntoView)
                        .onFocusChanged { titleFocused = it.isFocused }
                        .testTag("note_editor_title_input"),
                    decorationBox = { inner ->
                        if (note.title.isEmpty()) {
                            Text(
                                text = "Título",
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontSize = 27.sp,
                                    lineHeight = 33.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                            )
                        }
                        inner()
                    }
                )

                // Cuerpo de texto enriquecido O Lista con casillas reordenables
                if (note.type == NoteType.CHECKLIST) {
                    ReorderableChecklistSection(
                        items = note.checklist,
                        searchQuery = searchQuery,
                        onUpdateItems = { nextItems ->
                            onUpdateNote(true) { cur -> cur.copy(checklist = nextItems) }
                        }
                    )
                } else {
                    val safeBodySel = TextRange(
                        bodySelection.start.coerceIn(0, annotatedBody.length),
                        bodySelection.end.coerceIn(0, annotatedBody.length)
                    )
                    val fieldValue = TextFieldValue(
                        annotatedString = annotatedBody,
                        selection = safeBodySel
                    )
                    var bodyFocused by remember(note.id) { mutableStateOf(false) }
                    val bodyBringIntoView = rememberCursorAutoScrollRequester(
                        key = "body_${note.id}",
                        isFocused = bodyFocused,
                        selection = safeBodySel,
                        text = note.body,
                        layout = lastBodyLayout
                    )
                    BasicTextField(
                        value = fieldValue,
                        onValueChange = { nextVal ->
                            val newBody = nextVal.text
                            val prevBody = note.body
                            bodySelection = nextVal.selection
                            if (newBody != prevBody) {
                                onUpdateNote(true) { cur ->
                                    val adjusted = NoteFormattingEngine.adjustSpansForTextChange(
                                        oldText = cur.body,
                                        newText = newBody,
                                        oldSpans = cur.textSpans,
                                        pending = pendingFormat
                                    )
                                    cur.copy(body = newBody, textSpans = adjusted)
                                }
                            } else {
                                pendingFormat = NoteFormattingEngine.activeStyleAtCursor(
                                    note.textSpans,
                                    nextVal.selection.start,
                                    nextVal.selection.end
                                )
                            }
                        },
                        textStyle = TextStyle(
                            fontSize = 16.sp,
                            lineHeight = 23.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                        onTextLayout = { lastBodyLayout = it },
                        cursorBrush = SolidColor(NexoOrange),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 240.dp)
                            .bringIntoViewRequester(bodyBringIntoView)
                            .onFocusChanged { bodyFocused = it.isFocused }
                            .testTag("note_editor_body_input"),
                        decorationBox = { inner ->
                            if (note.body.isEmpty()) {
                                Text(
                                    text = "Escribe una nota…",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                                )
                            }
                            inner()
                        }
                    )
                }

                // Carpeta, Etiquetas y Recordatorio activos
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(top = 8.dp)
                ) {
                    AssistChip(
                        onClick = { showFolderDialog = true },
                        leadingIcon = { Icon(Icons.Filled.Folder, null, tint = NexoOrange, modifier = Modifier.size(16.dp)) },
                        label = { Text(folderName ?: "Sin carpeta") }
                    )
                    note.reminder?.takeIf { it.enabled }?.let { rem ->
                        val labelTxt = buildString {
                            rem.triggerAtMillis?.let { append(EsFormat.formatShortDateTime(it)) }
                            if (rem.locationLabel.isNotBlank()) {
                                if (isNotEmpty()) append(" • ")
                                append(rem.locationLabel)
                            }
                        }.ifBlank { "Recordatorio activo" }
                        AssistChip(
                            onClick = onOpenReminderDialog,
                            leadingIcon = { Icon(Icons.Filled.Notifications, null, tint = NexoOrange, modifier = Modifier.size(16.dp)) },
                            label = { Text(labelTxt, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        )
                    }
                    noteLabels.forEach { lbl ->
                        AssistChip(
                            onClick = { showLabelsDialog = true },
                            leadingIcon = {
                                Icon(Icons.AutoMirrored.Filled.Label, null, modifier = Modifier.size(16.dp))
                            },
                            label = { Text(lbl.name) }
                        )
                    }
                    AssistChip(
                        onClick = { showLabelsDialog = true },
                        leadingIcon = { Icon(Icons.Filled.Add, null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Etiquetas") }
                    )
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    if (showAddMenu) {
        ModalBottomSheet(onDismissRequest = { showAddMenu = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    "Añadir a la nota",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(bottom = 6.dp)
                )
                SheetActionRow(
                    icon = Icons.Filled.CameraAlt,
                    label = "Hacer fotografía",
                    onClick = { showAddMenu = false; onTakePhoto() }
                )
                SheetActionRow(
                    icon = Icons.Filled.Image,
                    label = "Elegir imagen de la galería",
                    onClick = { showAddMenu = false; onPickImage() }
                )
                SheetActionRow(
                    icon = Icons.Filled.Brush,
                    label = "Dibujo a mano alzada",
                    onClick = { showAddMenu = false; onOpenDrawing(null) }
                )
                SheetActionRow(
                    icon = Icons.Filled.Mic,
                    label = if (isRecordingAudio) "Detener grabación" else "Grabar nota de audio",
                    onClick = { showAddMenu = false; onToggleRecordAudio() }
                )
                SheetActionRow(
                    icon = Icons.Filled.FolderOpen,
                    label = "Adjuntar archivo de audio",
                    onClick = { showAddMenu = false; onPickAudioFile() }
                )
                SheetActionRow(
                    icon = Icons.Filled.CheckBox,
                    label = if (note.type == NoteType.CHECKLIST) "Pasar a texto" else "Casillas de verificación",
                    onClick = {
                        showAddMenu = false
                        onUpdateNote(true) { cur -> convertNoteType(cur) }
                    }
                )
                Spacer(Modifier.height(12.dp))
            }
        }
    }

    if (showAppearanceDialog) {
        NoteAppearancePickerDialog(
            initialColor = note.color,
            initialBackground = note.background,
            isDarkTheme = isDarkTheme,
            textColorSection = if (note.type == NoteType.TEXT) {
                {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "Color de letra (selección)",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        NoteColorSwatchRow(
                            colors = NOTE_TEXT_COLOR_SWATCHES,
                            selectedHex = pendingFormat.textColorHex,
                            noneLabel = "Automático",
                            onSelect = { hex ->
                                applyFormatToggle(
                                    note = note,
                                    selection = bodySelection,
                                    pending = pendingFormat,
                                    updatePending = { pendingFormat = it.copy(textColorHex = hex) },
                                    transformSpan = { s -> s.copy(textColorHex = hex) },
                                    onUpdateNote = onUpdateNote
                                )
                            }
                        )
                    }
                }
            } else {
                null
            },
            onDismiss = { showAppearanceDialog = false },
            onApply = { c, bg ->
                onUpdateNote(true) { cur -> cur.copy(color = c, background = bg) }
                showAppearanceDialog = false
            }
        )
    }

    if (showFolderDialog) {
        var newFolder by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showFolderDialog = false },
            title = { Text("Carpeta de la nota") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(
                            1.dp,
                            if (note.folderId == null) NexoOrange else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onUpdateNote(true) { cur -> cur.copy(folderId = null) }
                                showFolderDialog = false
                            }
                    ) {
                        Text("Sin carpeta", modifier = Modifier.padding(12.dp))
                    }
                    folders.forEach { folder ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(
                                1.dp,
                                if (note.folderId == folder.id) NexoOrange else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onUpdateNote(true) { cur -> cur.copy(folderId = folder.id) }
                                    showFolderDialog = false
                                }
                        ) {
                            Text(folder.name, modifier = Modifier.padding(12.dp))
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = newFolder,
                            onValueChange = { newFolder = it },
                            label = { Text("Nueva carpeta") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                onCreateFolder(newFolder)
                                newFolder = ""
                            },
                            enabled = newFolder.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(containerColor = NexoOrange)
                        ) { Text("Crear") }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showFolderDialog = false }) { Text("Cerrar") }
            }
        )
    }

    if (showLabelsDialog) {
        var newLabel by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showLabelsDialog = false },
            title = { Text("Etiquetas") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = newLabel,
                            onValueChange = { newLabel = it },
                            label = { Text("Nueva etiqueta") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                onCreateLabel(newLabel)
                                newLabel = ""
                            },
                            enabled = newLabel.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(containerColor = NexoOrange)
                        ) { Text("Crear") }
                    }
                    labels.forEach { lbl ->
                        val active = lbl.id in note.labelIds
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onUpdateNote(true) { cur ->
                                        val nextLabels = if (active) {
                                            cur.labelIds - lbl.id
                                        } else {
                                            cur.labelIds + lbl.id
                                        }
                                        cur.copy(labelIds = nextLabels)
                                    }
                                }
                                .padding(vertical = 4.dp)
                        ) {
                            Checkbox(
                                checked = active,
                                onCheckedChange = { checked ->
                                    onUpdateNote(true) { cur ->
                                        val nextLabels = if (checked) {
                                            (cur.labelIds + lbl.id).distinct()
                                        } else {
                                            cur.labelIds - lbl.id
                                        }
                                        cur.copy(labelIds = nextLabels)
                                    }
                                }
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(lbl.name)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showLabelsDialog = false }) { Text("Listo") }
            }
        )
    }
}

@Composable
private fun SheetActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 12.dp)
    ) {
        Icon(icon, contentDescription = null, tint = NexoOrange)
        Text(label, style = MaterialTheme.typography.bodyLarge)
    }
}

private val NOTE_HIGHLIGHT_SWATCHES: List<Pair<String, String>> = listOf(
    "Amarillo" to "#FFF59D",
    "Verde" to "#C8E6C9",
    "Azul" to "#BBDEFB",
    "Rosa" to "#F8BBD0",
    "Naranja" to "#FFE0B2",
    "Morado" to "#E1BEE7"
)

private val NOTE_TEXT_COLOR_SWATCHES: List<Pair<String, String>> = listOf(
    "Negro" to "#171C24",
    "Gris" to "#5F6368",
    "Rojo" to "#D32F2F",
    "Naranja" to "#E65100",
    "Verde" to "#2E7D32",
    "Azul" to "#1565C0",
    "Morado" to "#6A1B9A"
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun rememberCursorAutoScrollRequester(
    key: String,
    isFocused: Boolean,
    selection: TextRange,
    text: String,
    layout: TextLayoutResult?
): BringIntoViewRequester {
    val requester = remember(key) { BringIntoViewRequester() }
    val density = LocalDensity.current
    val imeBottomPx = WindowInsets.ime.getBottom(density)
    var lastSelection by remember(key) { mutableStateOf<TextRange?>(null) }
    var lastText by remember(key) { mutableStateOf<String?>(null) }
    var lastImeBottomPx by remember(key) { mutableIntStateOf(0) }

    LaunchedEffect(isFocused, selection, text, layout, imeBottomPx) {
        val textLayout = layout ?: return@LaunchedEffect
        if (!isFocused) {
            lastImeBottomPx = imeBottomPx
            return@LaunchedEffect
        }
        val imeGrew = imeBottomPx > lastImeBottomPx && imeBottomPx > 0
        lastImeBottomPx = imeBottomPx
        val layoutMatchesText = textLayout.layoutInput.text.text == text
        if (!layoutMatchesText) return@LaunchedEffect
        val cursorChanged = selection != lastSelection || text != lastText
        if (!cursorChanged && !imeGrew) return@LaunchedEffect
        lastSelection = selection
        lastText = text
        val offset = selection.end.coerceIn(0, textLayout.layoutInput.text.length)
        val rawRect = runCatching { textLayout.getCursorRect(offset) }.getOrNull() ?: return@LaunchedEffect
        val safeRect = Rect(
            left = (rawRect.left - 16f).coerceAtLeast(0f),
            top = (rawRect.top - 24f).coerceAtLeast(0f),
            right = (rawRect.right + 16f).coerceAtLeast(rawRect.left + 2f),
            bottom = (rawRect.bottom + 96f).coerceAtLeast(rawRect.top + 2f)
        )
        runCatching { requester.bringIntoView(safeRect) }
    }
    return requester
}

@Composable
private fun NoteColorSwatchRow(
    colors: List<Pair<String, String>>,
    selectedHex: String?,
    noneLabel: String,
    onSelect: (String?) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AssistChip(
            onClick = { onSelect(null) },
            label = { Text(noneLabel, style = MaterialTheme.typography.labelSmall) },
            border = if (selectedHex == null) BorderStroke(1.5.dp, NexoOrange) else null
        )
        colors.forEach { (label, hex) ->
            val active = selectedHex.equals(hex, ignoreCase = true)
            val parsed = NoteFormattingEngine.parseHexColor(hex) ?: Color.Gray
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(parsed)
                    .border(
                        width = if (active) 2.5.dp else 1.dp,
                        color = if (active) NexoOrange else MaterialTheme.colorScheme.outline,
                        shape = CircleShape
                    )
                    .clickable { onSelect(hex) }
                    .testTag("note_swatch_$label")
            )
        }
    }
}

@Composable
private fun NoteFormattingRibbon(
    pending: PendingNoteFormatting,
    onToggleBold: () -> Unit,
    onToggleItalic: () -> Unit,
    onSelectHighlight: (String?) -> Unit,
    onSelectTextColor: (String?) -> Unit,
    onToggleStrike: () -> Unit,
    onClearFormat: () -> Unit
) {
    var openPalette by remember { mutableStateOf<String?>(null) } // "highlight" | "text" | null
    Column(modifier = Modifier.fillMaxWidth()) {
        AnimatedVisibility(visible = openPalette != null) {
            Box(modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)) {
                if (openPalette == "highlight") {
                    NoteColorSwatchRow(
                        colors = NOTE_HIGHLIGHT_SWATCHES,
                        selectedHex = pending.highlightColorHex,
                        noneLabel = "Sin rotulador",
                        onSelect = { hex ->
                            onSelectHighlight(hex)
                            openPalette = null
                        }
                    )
                } else if (openPalette == "text") {
                    NoteColorSwatchRow(
                        colors = NOTE_TEXT_COLOR_SWATCHES,
                        selectedHex = pending.textColorHex,
                        noneLabel = "Automático",
                        onSelect = { hex ->
                            onSelectTextColor(hex)
                            openPalette = null
                        }
                    )
                }
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FormatTogglePill(active = pending.bold, onClick = onToggleBold, tag = "note_fmt_bold") {
                Icon(Icons.Filled.FormatBold, contentDescription = "Negrita", modifier = Modifier.size(18.dp))
            }
            FormatTogglePill(active = pending.italic, onClick = onToggleItalic, tag = "note_fmt_italic") {
                Icon(Icons.Filled.FormatItalic, contentDescription = "Cursiva", modifier = Modifier.size(18.dp))
            }
            val highlightColor = NoteFormattingEngine.parseHexColor(pending.highlightColorHex)
            FormatTogglePill(
                active = !pending.highlightColorHex.isNullOrBlank() || openPalette == "highlight",
                onClick = { openPalette = if (openPalette == "highlight") null else "highlight" },
                tag = "note_fmt_highlight"
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Filled.Brush, contentDescription = "Rotulador subrayador", modifier = Modifier.size(16.dp))
                    Box(
                        modifier = Modifier
                            .width(16.dp)
                            .height(3.dp)
                            .background(highlightColor ?: Color(0xFFFFF59D), RoundedCornerShape(2.dp))
                    )
                }
            }
            val fgColor = NoteFormattingEngine.parseHexColor(pending.textColorHex)
            FormatTogglePill(
                active = !pending.textColorHex.isNullOrBlank() || openPalette == "text",
                onClick = { openPalette = if (openPalette == "text") null else "text" },
                tag = "note_fmt_text_color"
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        "A",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.labelMedium,
                        color = fgColor ?: MaterialTheme.colorScheme.onSurface
                    )
                    Box(
                        modifier = Modifier
                            .width(16.dp)
                            .height(3.dp)
                            .background(fgColor ?: NexoOrange, RoundedCornerShape(2.dp))
                    )
                }
            }
            FormatTogglePill(active = pending.strikethrough, onClick = onToggleStrike, tag = "note_fmt_strike") {
                Icon(Icons.Filled.StrikethroughS, contentDescription = "Tachado", modifier = Modifier.size(18.dp))
            }
            FormatTogglePill(active = false, onClick = onClearFormat, tag = "note_fmt_clear") {
                Icon(
                    painter = painterResource(id = R.drawable.ic_eraser),
                    contentDescription = "Borrar formato",
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun FormatTogglePill(
    active: Boolean,
    onClick: () -> Unit,
    tag: String = "",
    content: @Composable () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        color = if (active) NexoOrange.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceContainerHigh,
        border = if (active) BorderStroke(1.dp, NexoOrange) else null,
        modifier = if (tag.isNotEmpty()) Modifier.testTag(tag) else Modifier
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            content()
        }
    }
}

@Composable
private fun ReorderableChecklistSection(
    items: List<NoteChecklistItem>,
    searchQuery: String,
    onUpdateItems: (List<NoteChecklistItem>) -> Unit
) {
    val sorted = remember(items) { items.sortedBy { it.orderIndex } }
    val unchecked = remember(sorted) { sorted.filter { !it.checked } }
    val checked = remember(sorted) { sorted.filter { it.checked } }
    var draggingId by remember { mutableStateOf<String?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    val rowHeights = remember { mutableStateMapOf<String, Int>() }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        unchecked.forEachIndexed { idx, item ->
            val isDragging = draggingId == item.id
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .zIndex(if (isDragging) 6f else 0f)
                    .graphicsLayer {
                        if (isDragging) {
                            translationY = dragOffsetY
                            scaleX = 1.02f
                            scaleY = 1.02f
                        }
                    }
                    .onGloballyPositioned { coords ->
                        rowHeights[item.id] = coords.size.height.coerceAtLeast(1)
                    }
            ) {
                Icon(
                    imageVector = Icons.Filled.DragIndicator,
                    contentDescription = "Reordenar elemento",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .size(26.dp)
                        .padding(end = 2.dp)
                        .pointerInput(item.id, unchecked.size) {
                            detectVerticalDragGestures(
                                onDragStart = {
                                    draggingId = item.id
                                    dragOffsetY = 0f
                                },
                                onDragEnd = {
                                    draggingId = null
                                    dragOffsetY = 0f
                                },
                                onDragCancel = {
                                    draggingId = null
                                    dragOffsetY = 0f
                                },
                                onVerticalDrag = { change, dragAmount ->
                                    change.consume()
                                    dragOffsetY += dragAmount
                                    val rowH = (rowHeights[item.id] ?: 72).toFloat()
                                    val curPos = unchecked.indexOfFirst { it.id == item.id }
                                    if (dragOffsetY > rowH * 0.65f && curPos in 0 until unchecked.lastIndex) {
                                        val mutable = unchecked.toMutableList()
                                        val moved = mutable.removeAt(curPos)
                                        mutable.add(curPos + 1, moved)
                                        dragOffsetY -= rowH
                                        onUpdateItems(reindexChecklist(mutable, checked))
                                    } else if (dragOffsetY < -rowH * 0.65f && curPos > 0) {
                                        val mutable = unchecked.toMutableList()
                                        val moved = mutable.removeAt(curPos)
                                        mutable.add(curPos - 1, moved)
                                        dragOffsetY += rowH
                                        onUpdateItems(reindexChecklist(mutable, checked))
                                    }
                                }
                            )
                        }
                )
                Checkbox(
                    checked = false,
                    onCheckedChange = { nowChecked ->
                        val nextUnchecked = unchecked.filterNot { it.id == item.id }
                        val nextChecked = checked + item.copy(checked = nowChecked)
                        onUpdateItems(reindexChecklist(nextUnchecked, nextChecked))
                    }
                )
                val highlightedText = remember(item.text, searchQuery) {
                    NotesSearchEngine.highlightMatches(item.text, searchQuery)
                }
                var itemSelection by remember(item.id) { mutableStateOf(TextRange(item.text.length)) }
                val safeSel = TextRange(
                    itemSelection.start.coerceIn(0, highlightedText.length),
                    itemSelection.end.coerceIn(0, highlightedText.length)
                )
                BasicTextField(
                    value = TextFieldValue(highlightedText, safeSel),
                    onValueChange = { nv ->
                        itemSelection = nv.selection
                        if (nv.text != item.text) {
                            val nextUnchecked = unchecked.map {
                                if (it.id == item.id) it.copy(text = nv.text) else it
                            }
                            onUpdateItems(reindexChecklist(nextUnchecked, checked))
                        }
                    },
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    cursorBrush = SolidColor(NexoOrange),
                    modifier = Modifier.weight(1f),
                    decorationBox = { inner ->
                        if (item.text.isEmpty()) {
                            Text(
                                "Elemento ${idx + 1}",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                            )
                        }
                        inner()
                    }
                )
                IconButton(
                    onClick = {
                        val nextUnchecked = unchecked.filterNot { it.id == item.id }
                        onUpdateItems(reindexChecklist(nextUnchecked, checked))
                    },
                    modifier = Modifier.size(30.dp)
                ) {
                    Icon(Icons.Filled.Close, contentDescription = "Quitar elemento", modifier = Modifier.size(16.dp))
                }
            }
        }

        TextButton(
            onClick = {
                val added = unchecked + NoteChecklistItem(
                    id = UUID.randomUUID().toString(),
                    text = "",
                    checked = false
                )
                onUpdateItems(reindexChecklist(added, checked))
            },
            modifier = Modifier.testTag("note_checklist_add_item")
        ) {
            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Elemento de la lista")
        }

        if (checked.isNotEmpty()) {
            HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
            Text(
                text = "Elementos marcados (${checked.size})",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 6.dp, bottom = 2.dp)
            )
            checked.forEach { item ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Spacer(Modifier.width(26.dp))
                    Checkbox(
                        checked = true,
                        onCheckedChange = {
                            val nextChecked = checked.filterNot { it.id == item.id }
                            val nextUnchecked = unchecked + item.copy(checked = false)
                            onUpdateItems(reindexChecklist(nextUnchecked, nextChecked))
                        }
                    )
                    Text(
                        text = NotesSearchEngine.highlightMatches(item.text, searchQuery),
                        style = MaterialTheme.typography.bodyLarge.copy(
                            textDecoration = TextDecoration.LineThrough,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = {
                            val nextChecked = checked.filterNot { it.id == item.id }
                            onUpdateItems(reindexChecklist(unchecked, nextChecked))
                        },
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = "Quitar elemento", modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun NoteVisualAttachmentsStrip(
    attachments: List<NoteAttachment>,
    onOpenAttachment: (NoteAttachment) -> Unit,
    onRemoveAttachment: (NoteAttachment) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        attachments.forEach { att ->
            val bmp by produceState<Bitmap?>(initialValue = null, att.localPath) {
                value = withContext(Dispatchers.IO) {
                    val f = File(att.localPath)
                    if (f.exists()) runCatching { BitmapFactory.decodeFile(f.absolutePath) }.getOrNull() else null
                }
            }
            Box(
                modifier = Modifier
                    .size(width = 160.dp, height = 140.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                    .clickable { onOpenAttachment(att) }
            ) {
                val b = bmp
                if (b != null && !b.isRecycled) {
                    Image(
                        bitmap = b.asImageBitmap(),
                        contentDescription = att.displayName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.55f),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .size(26.dp)
                        .clickable { onRemoveAttachment(att) }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.Close, contentDescription = "Eliminar adjunto", tint = Color.White, modifier = Modifier.size(15.dp))
                    }
                }
            }
        }
    }
}

private fun applyFormatToggle(
    note: NoteModel,
    selection: TextRange,
    pending: PendingNoteFormatting,
    updatePending: (PendingNoteFormatting) -> Unit,
    transformSpan: (com.example.model.notes.NoteTextSpan) -> com.example.model.notes.NoteTextSpan,
    onUpdateNote: (Boolean, (NoteModel) -> NoteModel) -> Unit
) {
    if (selection.collapsed) {
        updatePending(pending)
    } else {
        onUpdateNote(true) { cur ->
            val updatedSpans = NoteFormattingEngine.toggleStyleOnSelection(
                textLength = cur.body.length,
                spans = cur.textSpans,
                selStart = selection.start,
                selEnd = selection.end,
                transform = transformSpan
            )
            cur.copy(textSpans = updatedSpans)
        }
    }
}

private fun convertNoteType(note: NoteModel): NoteModel {
    return if (note.type == NoteType.TEXT) {
        val lines = note.body.lines()
            .ifEmpty { listOf("") }
            .mapIndexed { idx, line ->
                NoteChecklistItem(
                    id = UUID.randomUUID().toString(),
                    text = line,
                    checked = false,
                    orderIndex = idx
                )
            }
        note.copy(type = NoteType.CHECKLIST, checklist = lines, textSpans = emptyList())
    } else {
        val text = note.checklist.sortedBy { it.orderIndex }
            .joinToString("\n") { it.text }
        note.copy(type = NoteType.TEXT, body = text, checklist = emptyList())
    }
}

private fun reindexChecklist(
    unchecked: List<NoteChecklistItem>,
    checked: List<NoteChecklistItem>
): List<NoteChecklistItem> {
    val combined = (unchecked + checked)
    return combined.mapIndexed { index, item -> item.copy(orderIndex = index) }
}
