package com.example.ui.browser

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.automirrored.filled.StickyNote2
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.RestoreFromTrash
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Slideshow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.ViewConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.zIndex
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.data.DocumentEntity
import com.example.engine.DocumentThumbnailEngine
import com.example.model.DocumentFormat
import com.example.model.EsFormat
import com.example.model.OfficeModule
import com.example.model.notes.Note
import com.example.model.notes.NoteColor
import com.example.ui.components.AboutNexoDeskDialog
import com.example.ui.components.CreateDocumentDialog
import com.example.ui.components.DocumentDetailsDialog
import com.example.ui.components.RenameDocumentDialog
import com.example.ui.components.formatCompactGridFileSizeSpanish
import com.example.ui.components.formatFileSizeSpanish
import com.example.ui.components.formatRelativeDateSpanish
import com.example.ui.components.moduleIcon
import com.example.ui.components.modulePrimaryColor
import com.example.ui.notes.NoteColorPickerDialog
import com.example.ui.notes.NoteFolderPickerDialog
import com.example.ui.notes.NoteGridCard
import com.example.ui.notes.NoteLabelsDialog
import com.example.ui.notes.NoteListRow
import com.example.ui.notes.NoteShareOptionsDialog
import com.example.ui.theme.CalcGreen
import com.example.ui.theme.ImpressAmber
import com.example.ui.theme.NexoOrange
import com.example.ui.theme.PdfRed
import com.example.ui.theme.ScannerTeal
import com.example.ui.theme.WriterBlue
import com.example.viewmodel.BrowserHomeItem
import com.example.viewmodel.BrowserUiState
import com.example.viewmodel.DocumentBrowserListRules
import com.example.viewmodel.DocumentFilter
import com.example.viewmodel.DocumentSortOrder
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun DocumentBrowserScreen(
    uiState: BrowserUiState,
    onSearchChange: (String) -> Unit,
    onFilterChange: (DocumentFilter) -> Unit,
    onSortChange: (DocumentSortOrder) -> Unit,
    onToggleGridView: () -> Unit,
    onOpenDocument: (DocumentEntity) -> Unit,
    onCreateDocument: (OfficeModule, String, DocumentFormat) -> Unit,
    onOpenFromDevice: () -> Unit,
    onOpenScanner: () -> Unit,
    onOpenPdfTools: (DocumentEntity?) -> Unit,
    onOpenPdfOrganizer: (DocumentEntity) -> Unit,
    onOpenPdfAnnotate: (DocumentEntity) -> Unit,
    onOpenPdfEdit: (DocumentEntity) -> Unit = {},
    onOpenTemplates: () -> Unit,
    onOpenSettings: () -> Unit,
    onToggleFavorite: (DocumentEntity) -> Unit,
    onRenameDocument: (DocumentEntity, String) -> Unit,
    onDuplicateDocument: (DocumentEntity) -> Unit,
    onConvertFormat: (DocumentEntity, DocumentFormat) -> Unit,
    onExportDocument: (DocumentEntity, Boolean) -> Unit,
    onShareDocument: (DocumentEntity, Boolean) -> Unit,
    onDeleteDocument: (DocumentEntity) -> Unit,
    onRemoveFromPreview: (DocumentEntity) -> Unit = {},
    onFolderSelect: (String?) -> Unit = {},
    onCreateFolder: (String) -> Unit = {},
    onDeleteFolder: (String) -> Unit = {},
    onMoveToFolder: (DocumentEntity, String) -> Unit = { _, _ -> },
    onRestoreFromTrash: (DocumentEntity) -> Unit = {},
    onEmptyTrash: () -> Unit = {},
    isDarkTheme: Boolean = false,
    onOpenNotes: () -> Unit = {},
    onOpenNote: (Note) -> Unit = {},
    onTogglePinDocument: (DocumentEntity) -> Unit = {},
    onTogglePinNote: (Note) -> Unit = {},
    onMoveHomeItemStep: (String, Int) -> Unit = { _, _ -> },
    onReorderHomeItems: (List<String>) -> Unit = {},
    onChangeNoteColor: (Note, NoteColor) -> Unit = { _, _ -> },
    onToggleLabelOnNote: (Note, String) -> Unit = { _, _ -> },
    onCreateNoteLabel: (String, NoteColor) -> Unit = { _, _ -> },
    onDeleteNoteLabel: (String) -> Unit = {},
    onMoveNoteToFolder: (Note, String?) -> Unit = { _, _ -> },
    onCreateNoteFolder: (String, String?) -> Unit = { _, _ -> },
    onArchiveNote: (Note, Boolean) -> Unit = { _, _ -> },
    onDuplicateNote: (Note) -> Unit = {},
    onShareNote: (Note, Boolean, Boolean) -> Unit = { _, _, _ -> },
    onDeleteNoteToTrash: (Note) -> Unit = {},
    onPostMessage: (String) -> Unit = {}
) {
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    var showSearchBar by remember { mutableStateOf(false) }
    var showSortMenu by remember { mutableStateOf(false) }
    var fabExpanded by remember { mutableStateOf(false) }
    var createModuleDialog by remember { mutableStateOf<OfficeModule?>(null) }
    var renameTarget by remember { mutableStateOf<DocumentEntity?>(null) }
    var detailsTarget by remember { mutableStateOf<DocumentEntity?>(null) }
    var deleteTarget by remember { mutableStateOf<DocumentEntity?>(null) }
    var moveFolderTarget by remember { mutableStateOf<DocumentEntity?>(null) }
    var showCreateFolderDialog by remember { mutableStateOf(false) }
    var showEmptyTrashConfirm by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }
    var noteColorTarget by remember { mutableStateOf<Note?>(null) }
    var noteLabelsTarget by remember { mutableStateOf<Note?>(null) }
    var noteMoveTarget by remember { mutableStateOf<Note?>(null) }
    var noteShareTarget by remember { mutableStateOf<Note?>(null) }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(modifier = Modifier.widthIn(max = 304.dp)) {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                DrawerHeader()
                Spacer(Modifier.height(8.dp))
                DrawerNavItem(
                    label = "Recientes",
                    icon = Icons.Filled.History,
                    selected = uiState.filter == DocumentFilter.RECENT && uiState.selectedFolder == null,
                    onClick = {
                        onFilterChange(DocumentFilter.RECENT)
                        scope.launch { drawerState.close() }
                    }
                )
                DrawerNavItem(
                    label = "Todos los documentos",
                    icon = Icons.Filled.FolderOpen,
                    selected = uiState.filter == DocumentFilter.ALL && uiState.selectedFolder == null,
                    onClick = {
                        onFilterChange(DocumentFilter.ALL)
                        scope.launch { drawerState.close() }
                    }
                )
                DrawerNavItem(
                    label = "Favoritos",
                    icon = Icons.Filled.Star,
                    selected = uiState.filter == DocumentFilter.FAVORITES && uiState.selectedFolder == null,
                    onClick = {
                        onFilterChange(DocumentFilter.FAVORITES)
                        scope.launch { drawerState.close() }
                    }
                )
                DrawerNavItem(
                    label = if (uiState.trashedCount > 0) "Papelera (${uiState.trashedCount})" else "Papelera",
                    icon = Icons.Filled.Delete,
                    selected = uiState.filter == DocumentFilter.TRASH,
                    onClick = {
                        onFilterChange(DocumentFilter.TRASH)
                        scope.launch { drawerState.close() }
                    }
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp, horizontal = 16.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Carpetas",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    IconButton(
                        onClick = { showCreateFolderDialog = true },
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CreateNewFolder,
                            contentDescription = "Crear carpeta",
                            tint = NexoOrange,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                if (uiState.settings.customFolders.isEmpty()) {
                    Text(
                        text = "Pulsa + para crear carpetas personales",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp)
                    )
                } else {
                    uiState.settings.customFolders.forEach { folder ->
                        val selectedFolder = uiState.selectedFolder.equals(folder, ignoreCase = true)
                        NavigationDrawerItem(
                            label = { Text(folder, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            selected = selectedFolder,
                            onClick = {
                                onFolderSelect(if (selectedFolder) null else folder)
                                scope.launch { drawerState.close() }
                            },
                            icon = { Icon(Icons.Filled.Folder, null, tint = NexoOrange) },
                            badge = {
                                IconButton(
                                    onClick = { onDeleteFolder(folder) },
                                    modifier = Modifier.size(24.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = "Eliminar carpeta $folder",
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            },
                            colors = NavigationDrawerItemDefaults.colors(
                                selectedContainerColor = NexoOrange.copy(alpha = 0.12f),
                                selectedIconColor = NexoOrange,
                                selectedTextColor = NexoOrange
                            ),
                            modifier = Modifier.padding(horizontal = 12.dp)
                        )
                    }
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp, horizontal = 16.dp))
                Text(
                    text = "Módulos ofimáticos",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp)
                )
                DrawerNavItem(
                    label = "Documentos de texto",
                    icon = Icons.Filled.Description,
                    iconTint = WriterBlue,
                    selected = uiState.filter == DocumentFilter.WRITER,
                    onClick = {
                        onFilterChange(DocumentFilter.WRITER)
                        scope.launch { drawerState.close() }
                    }
                )
                DrawerNavItem(
                    label = "Hojas de cálculo",
                    icon = Icons.Filled.TableChart,
                    iconTint = CalcGreen,
                    selected = uiState.filter == DocumentFilter.CALC,
                    onClick = {
                        onFilterChange(DocumentFilter.CALC)
                        scope.launch { drawerState.close() }
                    }
                )
                DrawerNavItem(
                    label = "Presentaciones",
                    icon = Icons.Filled.Slideshow,
                    iconTint = ImpressAmber,
                    selected = uiState.filter == DocumentFilter.IMPRESS,
                    onClick = {
                        onFilterChange(DocumentFilter.IMPRESS)
                        scope.launch { drawerState.close() }
                    }
                )
                DrawerNavItem(
                    label = "Documentos PDF",
                    icon = Icons.Filled.PictureAsPdf,
                    iconTint = PdfRed,
                    selected = uiState.filter == DocumentFilter.PDF,
                    onClick = {
                        onFilterChange(DocumentFilter.PDF)
                        scope.launch { drawerState.close() }
                    }
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp, horizontal = 16.dp))
                DrawerNavItem(
                    label = "Notas",
                    icon = Icons.AutoMirrored.Filled.StickyNote2,
                    iconTint = NexoOrange,
                    selected = false,
                    onClick = {
                        scope.launch { drawerState.close() }
                        onOpenNotes()
                    }
                )
                DrawerNavItem(
                    label = "Escáner",
                    icon = Icons.Filled.DocumentScanner,
                    iconTint = ScannerTeal,
                    selected = false,
                    onClick = {
                        scope.launch { drawerState.close() }
                        onOpenScanner()
                    }
                )
                DrawerNavItem(
                    label = "Centro PDF (Unir / Dividir)",
                    icon = Icons.Filled.PictureAsPdf,
                    iconTint = PdfRed,
                    selected = false,
                    onClick = {
                        scope.launch { drawerState.close() }
                        onOpenPdfTools(null)
                    }
                )
                DrawerNavItem(
                    label = "Plantillas",
                    icon = Icons.Filled.Style,
                    selected = false,
                    onClick = {
                        scope.launch { drawerState.close() }
                        onOpenTemplates()
                    }
                )
                DrawerNavItem(
                    label = "Abrir del dispositivo",
                    icon = Icons.Filled.FolderOpen,
                    selected = false,
                    onClick = {
                        scope.launch { drawerState.close() }
                        onOpenFromDevice()
                    }
                )
                DrawerNavItem(
                    label = "Ajustes",
                    icon = Icons.Filled.Settings,
                    selected = false,
                    onClick = {
                        scope.launch { drawerState.close() }
                        onOpenSettings()
                    }
                )
                DrawerNavItem(
                    label = "Acerca de NexoDesk",
                    icon = Icons.Filled.Info,
                    selected = false,
                    onClick = {
                        scope.launch { drawerState.close() }
                        showAboutDialog = true
                    }
                )
                Spacer(Modifier.height(16.dp))
                }
            }
        }
    ) {
        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                if (uiState.settings.isGridView) {
                    GridPillTopBar(
                        currentTitle = uiState.selectedFolder
                            ?: if (uiState.filter == DocumentFilter.ALL) "Vista Previa" else uiState.filter.spanishLabel,
                        currentFilter = uiState.filter,
                        selectedFolder = uiState.selectedFolder,
                        customFolders = uiState.settings.customFolders,
                        currentSortOrder = uiState.sortOrder,
                        showSearchBar = showSearchBar,
                        onBack = {
                            when {
                                showSearchBar -> {
                                    showSearchBar = false
                                    onSearchChange("")
                                }
                                uiState.selectedFolder != null -> onFolderSelect(null)
                                uiState.filter != DocumentFilter.ALL -> onFilterChange(DocumentFilter.ALL)
                                else -> scope.launch { drawerState.open() }
                            }
                        },
                        onSelectFilter = { f ->
                            onFolderSelect(null)
                            onFilterChange(f)
                        },
                        onSelectFolder = { folder -> onFolderSelect(folder) },
                        onToggleGridView = onToggleGridView,
                        onOpenNotes = onOpenNotes,
                        onToggleSearch = {
                            showSearchBar = !showSearchBar
                            if (!showSearchBar) onSearchChange("")
                        },
                        onSortChange = onSortChange,
                        onOpenDrawer = { scope.launch { drawerState.open() } },
                        onOpenTemplates = onOpenTemplates,
                        onOpenFromDevice = onOpenFromDevice,
                        onCreateFolder = { showCreateFolderDialog = true },
                        onOpenSettings = onOpenSettings,
                        onOpenAbout = { showAboutDialog = true }
                    )
                } else {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                        ),
                        navigationIcon = {
                            IconButton(
                                onClick = { scope.launch { drawerState.open() } },
                                modifier = Modifier.testTag("drawer_menu_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Menu,
                                    contentDescription = stringResource(R.string.cd_open_menu)
                                )
                            }
                        },
                        title = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.ic_nexodesk_logo),
                                    contentDescription = stringResource(R.string.cd_nexodesk_logo),
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(RoundedCornerShape(7.dp))
                                )
                                Column {
                                    Text(
                                        text = "NexoDesk",
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = uiState.filter.spanishLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        },
                        actions = {
                            IconButton(
                                onClick = onOpenNotes,
                                modifier = Modifier.testTag("list_open_notes_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.StickyNote2,
                                    contentDescription = "Abrir Notas"
                                )
                            }
                            IconButton(
                                onClick = {
                                    showSearchBar = !showSearchBar
                                    if (!showSearchBar) onSearchChange("")
                                },
                                modifier = Modifier.testTag("toggle_search_button")
                            ) {
                                Icon(
                                    imageVector = if (showSearchBar) Icons.Filled.Close else Icons.Filled.Search,
                                    contentDescription = "Buscar documentos"
                                )
                            }
                            IconButton(
                                onClick = onToggleGridView,
                                modifier = Modifier.testTag("toggle_layout_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.GridView,
                                    contentDescription = stringResource(R.string.cd_toggle_view)
                                )
                            }
                            Box {
                                IconButton(
                                    onClick = { showSortMenu = true },
                                    modifier = Modifier.testTag("sort_menu_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Sort,
                                        contentDescription = stringResource(R.string.cd_sort_documents)
                                    )
                                }
                                DropdownMenu(
                                    expanded = showSortMenu,
                                    onDismissRequest = { showSortMenu = false }
                                ) {
                                    DocumentSortOrder.entries.forEach { order ->
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = order.spanishLabel,
                                                    fontWeight = if (uiState.sortOrder == order) FontWeight.Bold else FontWeight.Normal,
                                                    color = if (uiState.sortOrder == order) NexoOrange else MaterialTheme.colorScheme.onSurface
                                                )
                                            },
                                            onClick = {
                                                onSortChange(order)
                                                showSortMenu = false
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    )
                }
            },
            floatingActionButton = {
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    AnimatedVisibility(
                        visible = fabExpanded,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically()
                    ) {
                        Column(
                            horizontalAlignment = Alignment.End,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            SpeedDialActionPill(
                                label = "Abrir del dispositivo",
                                icon = Icons.Filled.FolderOpen,
                                color = MaterialTheme.colorScheme.secondary,
                                testTag = "fab_open_device",
                                onClick = {
                                    fabExpanded = false
                                    onOpenFromDevice()
                                }
                            )
                            SpeedDialActionPill(
                                label = "Escáner",
                                icon = Icons.Filled.DocumentScanner,
                                color = ScannerTeal,
                                testTag = "fab_open_scanner",
                                onClick = {
                                    fabExpanded = false
                                    onOpenScanner()
                                }
                            )
                            SpeedDialActionPill(
                                label = "Herramientas PDF",
                                icon = Icons.Filled.PictureAsPdf,
                                color = PdfRed,
                                testTag = "fab_open_pdf_tools",
                                onClick = {
                                    fabExpanded = false
                                    onOpenPdfTools(null)
                                }
                            )
                            SpeedDialActionPill(
                                label = "Nueva presentación",
                                icon = Icons.Filled.Slideshow,
                                color = ImpressAmber,
                                testTag = "fab_new_impress",
                                onClick = {
                                    fabExpanded = false
                                    createModuleDialog = OfficeModule.IMPRESS
                                }
                            )
                            SpeedDialActionPill(
                                label = "Nueva hoja de cálculo",
                                icon = Icons.Filled.TableChart,
                                color = CalcGreen,
                                testTag = "fab_new_calc",
                                onClick = {
                                    fabExpanded = false
                                    createModuleDialog = OfficeModule.CALC
                                }
                            )
                            SpeedDialActionPill(
                                label = "Nuevo documento de texto",
                                icon = Icons.Filled.Description,
                                color = WriterBlue,
                                testTag = "fab_new_writer",
                                onClick = {
                                    fabExpanded = false
                                    createModuleDialog = OfficeModule.WRITER
                                }
                            )
                        }
                    }

                    FloatingActionButton(
                        onClick = { fabExpanded = !fabExpanded },
                        containerColor = NexoOrange,
                        contentColor = Color.White,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.testTag("main_create_fab")
                    ) {
                        Icon(
                            imageVector = if (fabExpanded) Icons.Filled.Close else Icons.Filled.Add,
                            contentDescription = stringResource(R.string.cd_create_new)
                        )
                    }
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    AnimatedVisibility(visible = showSearchBar) {
                        OutlinedTextField(
                            value = uiState.searchQuery,
                            onValueChange = onSearchChange,
                            placeholder = { Text("Buscar por título, formato (.docx, .pdf, .ods) o contenido…") },
                            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                            trailingIcon = {
                                if (uiState.searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { onSearchChange("") }) {
                                        Icon(Icons.Filled.Close, contentDescription = "Limpiar búsqueda")
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                                .testTag("search_documents_input")
                        )
                    }

                    if (!uiState.settings.isGridView) {
                        // Barra rápida de accesos por módulo y filtros (modo listado)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val chips = listOf(
                                DocumentFilter.ALL,
                                DocumentFilter.WRITER,
                                DocumentFilter.CALC,
                                DocumentFilter.IMPRESS,
                                DocumentFilter.PDF,
                                DocumentFilter.FAVORITES
                            )
                            chips.forEach { chip ->
                                val selected = uiState.filter == chip
                                val chipAccent = when (chip) {
                                    DocumentFilter.WRITER -> WriterBlue
                                    DocumentFilter.CALC -> CalcGreen
                                    DocumentFilter.IMPRESS -> ImpressAmber
                                    DocumentFilter.PDF -> PdfRed
                                    else -> NexoOrange
                                }
                                FilterChip(
                                    selected = selected,
                                    onClick = { onFilterChange(chip) },
                                    leadingIcon = if (chip == DocumentFilter.PDF) {
                                        {
                                            Icon(
                                                imageVector = Icons.Filled.PictureAsPdf,
                                                contentDescription = null,
                                                tint = if (selected) PdfRed else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    } else null,
                                    label = { Text(chip.spanishLabel) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = chipAccent.copy(alpha = 0.16f),
                                        selectedLabelColor = chipAccent
                                    ),
                                    modifier = Modifier.testTag("filter_chip_${chip.name.lowercase()}")
                                )
                            }
                        }

                        // Atajos de creación rápida estilo suite ofimática (modo listado)
                        QuickActionsStrip(
                            onNewWriter = { createModuleDialog = OfficeModule.WRITER },
                            onNewCalc = { createModuleDialog = OfficeModule.CALC },
                            onNewImpress = { createModuleDialog = OfficeModule.IMPRESS },
                            onScanner = onOpenScanner,
                            onPdfTools = { onOpenPdfTools(null) },
                            onTemplates = onOpenTemplates
                        )
                    }

                    if (uiState.filter == DocumentFilter.TRASH) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Papelera (${uiState.trashedCount})",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                                if (uiState.trashedCount > 0) {
                                    TextButton(onClick = { showEmptyTrashConfirm = true }) {
                                        Icon(Icons.Filled.DeleteSweep, null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Vaciar papelera")
                                    }
                                }
                            }
                        }
                    } else if (!uiState.selectedFolder.isNullOrBlank()) {
                        Surface(
                            color = NexoOrange.copy(alpha = 0.12f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(Icons.Filled.Folder, null, tint = NexoOrange, modifier = Modifier.size(18.dp))
                                    Text(
                                        text = "Carpeta: ${uiState.selectedFolder}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = NexoOrange,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                TextButton(onClick = { onFolderSelect(null) }) {
                                    Text("Ver todos")
                                }
                            }
                        }
                    }

                    if (uiState.homeItems.isEmpty() && !uiState.isLoading) {
                        EmptyDocumentsState(
                            hasSearch = uiState.searchQuery.isNotBlank(),
                            onCreateClick = { fabExpanded = true },
                            onOpenDeviceClick = onOpenFromDevice
                        )
                    } else if (uiState.settings.isGridView) {
                        val isInVistaPrevia = uiState.filter == DocumentFilter.ALL && uiState.selectedFolder == null
                        BrowserHomeGridSection(
                            items = uiState.homeItems,
                            uiState = uiState,
                            isDarkTheme = isDarkTheme,
                            isInVistaPrevia = isInVistaPrevia,
                            allowDragReorder = uiState.filter != DocumentFilter.TRASH,
                            showReorderControls = uiState.sortOrder == DocumentSortOrder.MANUAL,
                            onOpenDocument = onOpenDocument,
                            onOpenNote = onOpenNote,
                            onToggleFavorite = onToggleFavorite,
                            onTogglePinDocument = onTogglePinDocument,
                            onTogglePinNote = onTogglePinNote,
                            onMoveStep = onMoveHomeItemStep,
                            onReorderItems = onReorderHomeItems,
                            onPostMessage = onPostMessage,
                            onRenameDoc = { renameTarget = it },
                            onDuplicateDoc = onDuplicateDocument,
                            onConvertDoc = { d -> onConvertFormat(d, DocumentFormat.DOCX) },
                            onOpenPdfTools = onOpenPdfTools,
                            onOpenPdfOrganizer = onOpenPdfOrganizer,
                            onOpenPdfAnnotate = onOpenPdfAnnotate,
                            onOpenPdfEdit = onOpenPdfEdit,
                            onExportDoc = onExportDocument,
                            onShareDoc = onShareDocument,
                            onMoveFolderDoc = { moveFolderTarget = it },
                            onRestoreDoc = onRestoreFromTrash,
                            onDetailsDoc = { detailsTarget = it },
                            onDeleteDoc = { deleteTarget = it },
                            onRemoveFromPreview = onRemoveFromPreview,
                            onChangeNoteColor = { noteColorTarget = it },
                            onEditNoteLabels = { noteLabelsTarget = it },
                            onMoveNoteFolder = { noteMoveTarget = it },
                            onArchiveNote = onArchiveNote,
                            onDuplicateNote = onDuplicateNote,
                            onShareNote = { noteShareTarget = it },
                            onDeleteNote = onDeleteNoteToTrash
                        )
                    } else {
                        BrowserHomeListSection(
                            items = uiState.homeItems,
                            uiState = uiState,
                            isDarkTheme = isDarkTheme,
                            allowDragReorder = uiState.filter != DocumentFilter.TRASH,
                            showReorderControls = uiState.sortOrder == DocumentSortOrder.MANUAL,
                            onOpenDocument = onOpenDocument,
                            onOpenNote = onOpenNote,
                            onToggleFavorite = onToggleFavorite,
                            onTogglePinDocument = onTogglePinDocument,
                            onTogglePinNote = onTogglePinNote,
                            onMoveStep = onMoveHomeItemStep,
                            onReorderItems = onReorderHomeItems,
                            onPostMessage = onPostMessage,
                            onRenameDoc = { renameTarget = it },
                            onDuplicateDoc = onDuplicateDocument,
                            onConvertDoc = { d -> onConvertFormat(d, DocumentFormat.DOCX) },
                            onOpenPdfTools = onOpenPdfTools,
                            onOpenPdfOrganizer = onOpenPdfOrganizer,
                            onOpenPdfAnnotate = onOpenPdfAnnotate,
                            onOpenPdfEdit = onOpenPdfEdit,
                            onExportDoc = onExportDocument,
                            onShareDoc = onShareDocument,
                            onMoveFolderDoc = { moveFolderTarget = it },
                            onRestoreDoc = onRestoreFromTrash,
                            onDetailsDoc = { detailsTarget = it },
                            onDeleteDoc = { deleteTarget = it },
                            onChangeNoteColor = { noteColorTarget = it },
                            onEditNoteLabels = { noteLabelsTarget = it },
                            onMoveNoteFolder = { noteMoveTarget = it },
                            onArchiveNote = onArchiveNote,
                            onDuplicateNote = onDuplicateNote,
                            onShareNote = { noteShareTarget = it },
                            onDeleteNote = onDeleteNoteToTrash
                        )
                    }
                }

                // Scrim when speed dial is open
                if (fabExpanded) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.25f))
                            .clickable { fabExpanded = false }
                    )
                }
            }
        }
    }

    createModuleDialog?.let { module ->
        CreateDocumentDialog(
            initialModule = module,
            preferOdf = uiState.settings.preferOdfFormat,
            onDismiss = { createModuleDialog = null },
            onConfirm = { mod, title, format ->
                createModuleDialog = null
                onCreateDocument(mod, title, format)
            }
        )
    }

    renameTarget?.let { doc ->
        RenameDocumentDialog(
            entity = doc,
            onDismiss = { renameTarget = null },
            onConfirm = { newName ->
                renameTarget = null
                onRenameDocument(doc, newName)
            }
        )
    }

    detailsTarget?.let { doc ->
        DocumentDetailsDialog(
            entity = doc,
            onDismiss = { detailsTarget = null }
        )
    }

    deleteTarget?.let { doc ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = {
                Text(if (doc.isTrashed) "Eliminar definitivamente" else "Mover a la papelera")
            },
            text = {
                Text(
                    if (doc.isTrashed) {
                        "¿Seguro que deseas eliminar «${doc.title}.${doc.formatExtension}» de forma permanente?"
                    } else {
                        "«${doc.title}.${doc.formatExtension}» se moverá a la papelera. Podrás restaurarlo cuando quieras."
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        deleteTarget = null
                        onDeleteDocument(doc)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text(if (doc.isTrashed) "Eliminar" else "A papelera")
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("Cancelar") }
            }
        )
    }

    if (showCreateFolderDialog) {
        var newFolderName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreateFolderDialog = false },
            icon = { Icon(Icons.Filled.CreateNewFolder, null, tint = NexoOrange) },
            title = { Text("Nueva carpeta") },
            text = {
                OutlinedTextField(
                    value = newFolderName,
                    onValueChange = { newFolderName = it },
                    label = { Text("Nombre de la carpeta") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val clean = newFolderName.trim()
                        if (clean.isNotEmpty()) {
                            onCreateFolder(clean)
                            onFolderSelect(clean)
                        }
                        showCreateFolderDialog = false
                    },
                    enabled = newFolderName.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = NexoOrange)
                ) { Text("Crear") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateFolderDialog = false }) { Text("Cancelar") }
            }
        )
    }

    moveFolderTarget?.let { doc ->
        var inlineFolder by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { moveFolderTarget = null },
            icon = { Icon(Icons.Filled.Folder, null, tint = NexoOrange) },
            title = { Text("Mover «${doc.title}» a carpeta") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        onClick = {
                            moveFolderTarget = null
                            onMoveToFolder(doc, "")
                        },
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow
                    ) {
                        Text(
                            text = "Sin carpeta (raíz)",
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        )
                    }
                    uiState.settings.customFolders.forEach { folder ->
                        Surface(
                            onClick = {
                                moveFolderTarget = null
                                onMoveToFolder(doc, folder)
                            },
                            shape = RoundedCornerShape(10.dp),
                            color = if (doc.folderName == folder) NexoOrange.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceContainerLow
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Filled.Folder, null, tint = NexoOrange, modifier = Modifier.size(18.dp))
                                Text(folder)
                            }
                        }
                    }
                    HorizontalDivider()
                    OutlinedTextField(
                        value = inlineFolder,
                        onValueChange = { inlineFolder = it },
                        label = { Text("O escribe una carpeta nueva") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val clean = inlineFolder.trim()
                        moveFolderTarget = null
                        if (clean.isNotEmpty()) {
                            onMoveToFolder(doc, clean)
                        }
                    },
                    enabled = inlineFolder.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = NexoOrange)
                ) { Text("Mover a nueva") }
            },
            dismissButton = {
                TextButton(onClick = { moveFolderTarget = null }) { Text("Cerrar") }
            }
        )
    }

    if (showEmptyTrashConfirm) {
        AlertDialog(
            onDismissRequest = { showEmptyTrashConfirm = false },
            title = { Text("Vaciar papelera") },
            text = { Text("¿Eliminar definitivamente todos los documentos de la papelera (${uiState.trashedCount})? Esta acción no se puede deshacer.") },
            confirmButton = {
                Button(
                    onClick = {
                        showEmptyTrashConfirm = false
                        onEmptyTrash()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Vaciar") }
            },
            dismissButton = {
                TextButton(onClick = { showEmptyTrashConfirm = false }) { Text("Cancelar") }
            }
        )
    }

    if (showAboutDialog) {
        AboutNexoDeskDialog(onDismiss = { showAboutDialog = false })
    }

    noteColorTarget?.let { note ->
        NoteColorPickerDialog(
            currentColor = note.color,
            isDarkTheme = isDarkTheme,
            onDismiss = { noteColorTarget = null },
            onSelectColor = { col -> onChangeNoteColor(note, col) }
        )
    }

    noteLabelsTarget?.let { target ->
        val latestNote = (uiState.homeItems.firstOrNull {
            it is BrowserHomeItem.NoteItem && it.note.id == target.id
        } as? BrowserHomeItem.NoteItem)?.note ?: target
        NoteLabelsDialog(
            allLabels = uiState.noteLabels,
            selectedLabelIds = latestNote.labelIds,
            onToggleLabel = { lid -> onToggleLabelOnNote(latestNote, lid) },
            onCreateLabel = onCreateNoteLabel,
            onDeleteLabel = onDeleteNoteLabel,
            onDismiss = { noteLabelsTarget = null }
        )
    }

    noteMoveTarget?.let { note ->
        NoteFolderPickerDialog(
            title = "Mover nota a carpeta",
            subtitle = "Elige la nueva ubicación para «${note.effectiveTitle()}».",
            confirmLabel = "Mover aquí",
            folders = uiState.noteFolders,
            initialSelectedFolderId = note.folderId,
            onDismiss = { noteMoveTarget = null },
            onCreateInlineFolder = onCreateNoteFolder,
            onConfirm = { fid ->
                noteMoveTarget = null
                onMoveNoteToFolder(note, fid)
            }
        )
    }

    noteShareTarget?.let { note ->
        NoteShareOptionsDialog(
            noteTitle = note.effectiveTitle(),
            onDismiss = { noteShareTarget = null },
            onShareAsText = { noteShareTarget = null; onShareNote(note, false, false) },
            onShareAsTxtFile = { noteShareTarget = null; onShareNote(note, true, false) },
            onShareAsMarkdownFile = { noteShareTarget = null; onShareNote(note, true, true) }
        )
    }
}

@Composable
private fun BrowserManualOrderBanner() {
    Surface(
        color = NexoOrange.copy(alpha = 0.12f),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 4.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(Icons.Filled.DragHandle, null, tint = NexoOrange, modifier = Modifier.size(16.dp))
            Text(
                text = "Orden manual: mantén pulsado y mueve para colocar, o suelta sin mover para ver opciones",
                style = MaterialTheme.typography.labelMedium,
                color = NexoOrange
            )
        }
    }
}

@Composable
private fun BrowserDragStatusBanner(
    targetPositionOneBased: Int,
    totalCount: Int,
    crossedPinnedBoundary: Boolean
) {
    Surface(
        color = if (crossedPinnedBoundary) Color(0xFFB45309).copy(alpha = 0.14f) else NexoOrange.copy(alpha = 0.14f),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, if (crossedPinnedBoundary) Color(0xFFD97706) else NexoOrange),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 4.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                Icons.Filled.DragHandle,
                null,
                tint = if (crossedPinnedBoundary) Color(0xFFD97706) else NexoOrange,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = if (crossedPinnedBoundary) {
                    "Anclados arriba / demás debajo • Posición $targetPositionOneBased de $totalCount"
                } else {
                    "Suelta para colocar en la posición $targetPositionOneBased de $totalCount"
                },
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (crossedPinnedBoundary) Color(0xFFB45309) else NexoOrange
            )
        }
    }
}

private fun Modifier.homeHoldOrDragModifier(
    itemKey: String,
    dragEnabled: Boolean,
    haptic: HapticFeedback,
    viewConfig: ViewConfiguration,
    onHoldStartVisual: () -> Unit,
    onHoldEndWithoutDrag: () -> Unit,
    onDragStart: () -> Unit,
    onDragMove: (Offset) -> Unit,
    onDragEnd: () -> Unit,
    onDragCancel: () -> Unit
): Modifier = pointerInput(itemKey, dragEnabled) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = true)
        val downPos = down.position
        val touchSlop = viewConfig.touchSlop
        var abortedBeforeLongPress = false

        withTimeoutOrNull(viewConfig.longPressTimeoutMillis) {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Main)
                val change = event.changes.firstOrNull { it.id == down.id }
                if (change == null || !change.pressed) {
                    abortedBeforeLongPress = true
                    break
                }
                if ((change.position - downPos).getDistance() > touchSlop) {
                    abortedBeforeLongPress = true
                    break
                }
            }
        }

        if (abortedBeforeLongPress) return@awaitEachGesture

        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        onHoldStartVisual()

        var dragging = false
        var accumulatedDrag = Offset.Zero
        var endedCleanly = false
        try {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val change = event.changes.firstOrNull { it.id == down.id }
                if (change == null || !change.pressed) {
                    change?.consume()
                    endedCleanly = true
                    if (dragging) onDragEnd() else onHoldEndWithoutDrag()
                    break
                }
                val delta = change.position - change.previousPosition
                change.consume()
                accumulatedDrag += delta
                if (!dragging) {
                    if (dragEnabled && accumulatedDrag.getDistance() > touchSlop) {
                        dragging = true
                        onDragStart()
                        onDragMove(accumulatedDrag)
                    }
                } else if (delta != Offset.Zero) {
                    onDragMove(delta)
                }
            }
        } finally {
            if (!endedCleanly) {
                onDragCancel()
            }
        }
    }
}

private class BrowserDragController(
    private val itemsState: State<List<BrowserHomeItem>>,
    private val onReorderItems: (List<String>) -> Unit,
    private val onPostMessage: (String) -> Unit
) {
    var heldKey by mutableStateOf<String?>(null)
    var draggedKey by mutableStateOf<String?>(null)
    var dragStartIndex by mutableIntStateOf(-1)
    var dragStartSlot by mutableStateOf<DocumentBrowserListRules.VisibleSlotBounds?>(null)
    var dragOffset by mutableStateOf(Offset.Zero)
    var targetDropIndex by mutableIntStateOf(-1)
    var crossedPinnedZone by mutableStateOf(false)
    val menuTriggers = mutableStateMapOf<String, Long>()

    fun beginDrag(key: String, fallbackIdx: Int, slots: List<DocumentBrowserListRules.VisibleSlotBounds>) {
        heldKey = null
        val startIdx = itemsState.value.indexOfFirst { it.stableKey == key }.takeIf { it >= 0 } ?: fallbackIdx
        draggedKey = key
        dragStartIndex = startIdx
        dragStartSlot = slots.firstOrNull { it.index == startIdx }
        dragOffset = Offset.Zero
        targetDropIndex = startIdx
        crossedPinnedZone = false
    }

    fun updateDrag(delta: Offset, slots: List<DocumentBrowserListRules.VisibleSlotBounds>, horizontalAllowed: Boolean) {
        dragOffset += if (horizontalAllowed) delta else Offset(0f, delta.y)
        val slot = dragStartSlot ?: return
        val res = DocumentBrowserListRules.resolveDropTarget(
            items = itemsState.value,
            startIndex = dragStartIndex,
            dragCenterX = slot.centerX + dragOffset.x,
            dragCenterY = slot.centerY + dragOffset.y,
            visibleSlots = slots
        )
        targetDropIndex = res.targetIndex
        crossedPinnedZone = res.crossedPinnedBoundary
    }

    fun endDrag() {
        val snapshot = itemsState.value
        val from = dragStartIndex
        val to = targetDropIndex
        val boundaryWarn = crossedPinnedZone
        reset()
        if (from in snapshot.indices && to in snapshot.indices && from != to) {
            val reordered = DocumentBrowserListRules.reorderKeysMovingIndex(
                keys = snapshot.map { it.stableKey },
                fromIndex = from,
                toIndex = to
            )
            onReorderItems(reordered)
            if (boundaryWarn) {
                onPostMessage("Anclados arriba / demás debajo: colocado en posición ${to + 1}")
            }
        } else if (boundaryWarn) {
            onPostMessage("Los elementos anclados permanecen en su sección superior")
        }
    }

    fun triggerMenu(key: String) {
        heldKey = null
        menuTriggers[key] = (menuTriggers[key] ?: 0L) + 1L
    }

    fun reset() {
        heldKey = null
        draggedKey = null
        dragStartIndex = -1
        dragStartSlot = null
        dragOffset = Offset.Zero
        targetDropIndex = -1
        crossedPinnedZone = false
    }
}

@Composable
private fun rememberBrowserDragController(
    items: List<BrowserHomeItem>,
    onReorderItems: (List<String>) -> Unit,
    onPostMessage: (String) -> Unit
): BrowserDragController {
    val itemsState = rememberUpdatedState(items)
    val reorderState = rememberUpdatedState(onReorderItems)
    val msgState = rememberUpdatedState(onPostMessage)
    return remember {
        BrowserDragController(
            itemsState = itemsState,
            onReorderItems = { reorderState.value(it) },
            onPostMessage = { msgState.value(it) }
        )
    }
}

@Composable
private fun DraggableHomeItemContainer(
    itemKey: String,
    index: Int,
    itemCount: Int,
    dragEnabled: Boolean,
    horizontalDrag: Boolean,
    controller: BrowserDragController,
    slotsProvider: () -> List<DocumentBrowserListRules.VisibleSlotBounds>,
    content: @Composable () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val viewConfig = LocalViewConfiguration.current
    val isDragged = controller.draggedKey == itemKey
    val isHeldOnly = controller.heldKey == itemKey && !isDragged
    val isDropTarget = controller.draggedKey != null && !isDragged && controller.targetDropIndex == index

    val holdOrDragModifier = Modifier.homeHoldOrDragModifier(
        itemKey = itemKey,
        dragEnabled = dragEnabled && itemCount > 1,
        haptic = haptic,
        viewConfig = viewConfig,
        onHoldStartVisual = { controller.heldKey = itemKey },
        onHoldEndWithoutDrag = { controller.triggerMenu(itemKey) },
        onDragStart = { controller.beginDrag(itemKey, index, slotsProvider()) },
        onDragMove = { delta -> controller.updateDrag(delta, slotsProvider(), horizontalDrag) },
        onDragEnd = { controller.endDrag() },
        onDragCancel = { controller.reset() }
    )

    val visualModifier = when {
        isDragged -> Modifier
            .zIndex(20f)
            .graphicsLayer {
                translationX = if (horizontalDrag) controller.dragOffset.x else 0f
                translationY = controller.dragOffset.y
                scaleX = if (horizontalDrag) 1.05f else 1.02f
                scaleY = if (horizontalDrag) 1.05f else 1.02f
                alpha = 0.94f
            }
            .border(2.dp, NexoOrange, RoundedCornerShape(12.dp))
        isDropTarget -> Modifier
            .zIndex(1f)
            .border(2.dp, NexoOrange, RoundedCornerShape(12.dp))
            .background(NexoOrange.copy(alpha = 0.10f), RoundedCornerShape(12.dp))
        isHeldOnly -> Modifier
            .graphicsLayer {
                scaleX = if (horizontalDrag) 1.02f else 1.01f
                scaleY = if (horizontalDrag) 1.02f else 1.01f
            }
            .border(1.5.dp, NexoOrange.copy(alpha = 0.7f), RoundedCornerShape(12.dp))
        else -> Modifier
    }

    Box(modifier = visualModifier.then(holdOrDragModifier)) {
        content()
    }
}

@Composable
private fun BrowserHomeGridSection(
    items: List<BrowserHomeItem>,
    uiState: BrowserUiState,
    isDarkTheme: Boolean,
    isInVistaPrevia: Boolean,
    allowDragReorder: Boolean,
    showReorderControls: Boolean,
    onOpenDocument: (DocumentEntity) -> Unit,
    onOpenNote: (Note) -> Unit,
    onToggleFavorite: (DocumentEntity) -> Unit,
    onTogglePinDocument: (DocumentEntity) -> Unit,
    onTogglePinNote: (Note) -> Unit,
    onMoveStep: (String, Int) -> Unit,
    onReorderItems: (List<String>) -> Unit,
    onPostMessage: (String) -> Unit,
    onRenameDoc: (DocumentEntity) -> Unit,
    onDuplicateDoc: (DocumentEntity) -> Unit,
    onConvertDoc: (DocumentEntity) -> Unit,
    onOpenPdfTools: (DocumentEntity) -> Unit,
    onOpenPdfOrganizer: (DocumentEntity) -> Unit,
    onOpenPdfAnnotate: (DocumentEntity) -> Unit,
    onOpenPdfEdit: (DocumentEntity) -> Unit,
    onExportDoc: (DocumentEntity, Boolean) -> Unit,
    onShareDoc: (DocumentEntity, Boolean) -> Unit,
    onMoveFolderDoc: (DocumentEntity) -> Unit,
    onRestoreDoc: (DocumentEntity) -> Unit,
    onDetailsDoc: (DocumentEntity) -> Unit,
    onDeleteDoc: (DocumentEntity) -> Unit,
    onRemoveFromPreview: (DocumentEntity) -> Unit,
    onChangeNoteColor: (Note) -> Unit,
    onEditNoteLabels: (Note) -> Unit,
    onMoveNoteFolder: (Note) -> Unit,
    onArchiveNote: (Note, Boolean) -> Unit,
    onDuplicateNote: (Note) -> Unit,
    onShareNote: (Note) -> Unit,
    onDeleteNote: (Note) -> Unit
) {
    val gridState = rememberLazyGridState()
    val labelsById = remember(uiState.noteLabels) { uiState.noteLabels.associateBy { it.id } }
    val dragController = rememberBrowserDragController(items, onReorderItems, onPostMessage)

    fun currentVisibleSlots(): List<DocumentBrowserListRules.VisibleSlotBounds> =
        gridState.layoutInfo.visibleItemsInfo.map { info ->
            DocumentBrowserListRules.VisibleSlotBounds(
                index = info.index,
                left = info.offset.x.toFloat(),
                top = info.offset.y.toFloat(),
                right = (info.offset.x + info.size.width).toFloat(),
                bottom = (info.offset.y + info.size.height).toFloat()
            )
        }

    Column(modifier = Modifier.fillMaxSize()) {
        if (dragController.draggedKey != null && dragController.targetDropIndex >= 0) {
            BrowserDragStatusBanner(
                targetPositionOneBased = dragController.targetDropIndex + 1,
                totalCount = items.size,
                crossedPinnedBoundary = dragController.crossedPinnedZone
            )
        } else if (showReorderControls) {
            BrowserManualOrderBanner()
        }

        LazyVerticalGrid(
            state = gridState,
            columns = GridCells.Fixed(3),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 96.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxSize()
                .testTag("documents_grid_3col")
        ) {
            itemsIndexed(items, key = { _, item -> item.stableKey }) { idx, entry ->
                DraggableHomeItemContainer(
                    itemKey = entry.stableKey,
                    index = idx,
                    itemCount = items.size,
                    dragEnabled = allowDragReorder,
                    horizontalDrag = true,
                    controller = dragController,
                    slotsProvider = ::currentVisibleSlots
                ) {
                    when (entry) {
                        is BrowserHomeItem.FileItem -> {
                            val doc = entry.doc
                            DocumentGridCard(
                                doc = doc,
                                showReorderControls = showReorderControls,
                                menuTrigger = dragController.menuTriggers[entry.stableKey] ?: 0L,
                                enableInternalLongPress = false,
                                onClick = { onOpenDocument(doc) },
                                onToggleFavorite = { onToggleFavorite(doc) },
                                onTogglePin = { onTogglePinDocument(doc) },
                                onMoveUp = { onMoveStep(entry.stableKey, -1) },
                                onMoveDown = { onMoveStep(entry.stableKey, +1) },
                                onRename = { onRenameDoc(doc) },
                                onDuplicate = { onDuplicateDoc(doc) },
                                onExportPdfToDocx = { onConvertDoc(doc) },
                                onOpenPdfTools = { onOpenPdfTools(doc) },
                                onOpenPdfOrganizer = { onOpenPdfOrganizer(doc) },
                                onOpenPdfAnnotate = { onOpenPdfAnnotate(doc) },
                                onOpenPdfEdit = { onOpenPdfEdit(doc) },
                                onExportFile = { onExportDoc(doc, false) },
                                onExportPdf = { onExportDoc(doc, true) },
                                onShare = { onShareDoc(doc, false) },
                                onMoveToFolder = { onMoveFolderDoc(doc) },
                                onRestoreFromTrash = { onRestoreDoc(doc) },
                                onDetails = { onDetailsDoc(doc) },
                                onDelete = { onDeleteDoc(doc) },
                                onRemoveFromPreview = if (isInVistaPrevia) {
                                    { onRemoveFromPreview(doc) }
                                } else null
                            )
                        }
                        is BrowserHomeItem.NoteItem -> {
                            val note = entry.note
                            NoteGridCard(
                                note = note,
                                labelsById = labelsById,
                                folders = uiState.noteFolders,
                                isDarkTheme = isDarkTheme,
                                showReorderButtons = showReorderControls,
                                menuTrigger = dragController.menuTriggers[entry.stableKey] ?: 0L,
                                enableInternalLongPress = false,
                                onClick = { onOpenNote(note) },
                                onTogglePin = { onTogglePinNote(note) },
                                onChangeColor = { onChangeNoteColor(note) },
                                onEditLabels = { onEditNoteLabels(note) },
                                onMoveToFolder = { onMoveNoteFolder(note) },
                                onToggleArchive = { onArchiveNote(note, !note.isArchived) },
                                onDuplicate = { onDuplicateNote(note) },
                                onShare = { onShareNote(note) },
                                onMoveUp = { onMoveStep(entry.stableKey, -1) },
                                onMoveDown = { onMoveStep(entry.stableKey, +1) },
                                onTrashOrDelete = { onDeleteNote(note) },
                                onRestore = {}
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BrowserHomeListSection(
    items: List<BrowserHomeItem>,
    uiState: BrowserUiState,
    isDarkTheme: Boolean,
    allowDragReorder: Boolean,
    showReorderControls: Boolean,
    onOpenDocument: (DocumentEntity) -> Unit,
    onOpenNote: (Note) -> Unit,
    onToggleFavorite: (DocumentEntity) -> Unit,
    onTogglePinDocument: (DocumentEntity) -> Unit,
    onTogglePinNote: (Note) -> Unit,
    onMoveStep: (String, Int) -> Unit,
    onReorderItems: (List<String>) -> Unit,
    onPostMessage: (String) -> Unit,
    onRenameDoc: (DocumentEntity) -> Unit,
    onDuplicateDoc: (DocumentEntity) -> Unit,
    onConvertDoc: (DocumentEntity) -> Unit,
    onOpenPdfTools: (DocumentEntity) -> Unit,
    onOpenPdfOrganizer: (DocumentEntity) -> Unit,
    onOpenPdfAnnotate: (DocumentEntity) -> Unit,
    onOpenPdfEdit: (DocumentEntity) -> Unit,
    onExportDoc: (DocumentEntity, Boolean) -> Unit,
    onShareDoc: (DocumentEntity, Boolean) -> Unit,
    onMoveFolderDoc: (DocumentEntity) -> Unit,
    onRestoreDoc: (DocumentEntity) -> Unit,
    onDetailsDoc: (DocumentEntity) -> Unit,
    onDeleteDoc: (DocumentEntity) -> Unit,
    onChangeNoteColor: (Note) -> Unit,
    onEditNoteLabels: (Note) -> Unit,
    onMoveNoteFolder: (Note) -> Unit,
    onArchiveNote: (Note, Boolean) -> Unit,
    onDuplicateNote: (Note) -> Unit,
    onShareNote: (Note) -> Unit,
    onDeleteNote: (Note) -> Unit
) {
    val listState = rememberLazyListState()
    val labelsById = remember(uiState.noteLabels) { uiState.noteLabels.associateBy { it.id } }
    val dragController = rememberBrowserDragController(items, onReorderItems, onPostMessage)

    fun currentVisibleSlots(): List<DocumentBrowserListRules.VisibleSlotBounds> {
        val width = listState.layoutInfo.viewportSize.width.toFloat().coerceAtLeast(100f)
        return listState.layoutInfo.visibleItemsInfo.map { info ->
            DocumentBrowserListRules.VisibleSlotBounds(
                index = info.index,
                left = 0f,
                top = info.offset.toFloat(),
                right = width,
                bottom = (info.offset + info.size).toFloat()
            )
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        if (dragController.draggedKey != null && dragController.targetDropIndex >= 0) {
            BrowserDragStatusBanner(
                targetPositionOneBased = dragController.targetDropIndex + 1,
                totalCount = items.size,
                crossedPinnedBoundary = dragController.crossedPinnedZone
            )
        } else if (showReorderControls) {
            BrowserManualOrderBanner()
        }

        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            itemsIndexed(items, key = { _, item -> item.stableKey }) { idx, entry ->
                DraggableHomeItemContainer(
                    itemKey = entry.stableKey,
                    index = idx,
                    itemCount = items.size,
                    dragEnabled = allowDragReorder,
                    horizontalDrag = false,
                    controller = dragController,
                    slotsProvider = ::currentVisibleSlots
                ) {
                    when (entry) {
                        is BrowserHomeItem.FileItem -> {
                            val doc = entry.doc
                            DocumentListRow(
                                doc = doc,
                                showReorderControls = showReorderControls,
                                menuTrigger = dragController.menuTriggers[entry.stableKey] ?: 0L,
                                onClick = { onOpenDocument(doc) },
                                onToggleFavorite = { onToggleFavorite(doc) },
                                onTogglePin = { onTogglePinDocument(doc) },
                                onMoveUp = { onMoveStep(entry.stableKey, -1) },
                                onMoveDown = { onMoveStep(entry.stableKey, +1) },
                                onRename = { onRenameDoc(doc) },
                                onDuplicate = { onDuplicateDoc(doc) },
                                onExportPdfToDocx = { onConvertDoc(doc) },
                                onOpenPdfTools = { onOpenPdfTools(doc) },
                                onOpenPdfOrganizer = { onOpenPdfOrganizer(doc) },
                                onOpenPdfAnnotate = { onOpenPdfAnnotate(doc) },
                                onOpenPdfEdit = { onOpenPdfEdit(doc) },
                                onExportFile = { onExportDoc(doc, false) },
                                onExportPdf = { onExportDoc(doc, true) },
                                onShare = { onShareDoc(doc, false) },
                                onMoveToFolder = { onMoveFolderDoc(doc) },
                                onRestoreFromTrash = { onRestoreDoc(doc) },
                                onDetails = { onDetailsDoc(doc) },
                                onDelete = { onDeleteDoc(doc) }
                            )
                        }
                        is BrowserHomeItem.NoteItem -> {
                            val note = entry.note
                            NoteListRow(
                                note = note,
                                labelsById = labelsById,
                                folders = uiState.noteFolders,
                                isDarkTheme = isDarkTheme,
                                showReorderButtons = showReorderControls,
                                menuTrigger = dragController.menuTriggers[entry.stableKey] ?: 0L,
                                enableInternalLongPress = false,
                                onClick = { onOpenNote(note) },
                                onTogglePin = { onTogglePinNote(note) },
                                onChangeColor = { onChangeNoteColor(note) },
                                onEditLabels = { onEditNoteLabels(note) },
                                onMoveToFolder = { onMoveNoteFolder(note) },
                                onToggleArchive = { onArchiveNote(note, !note.isArchived) },
                                onDuplicate = { onDuplicateNote(note) },
                                onShare = { onShareNote(note) },
                                onMoveUp = { onMoveStep(entry.stableKey, -1) },
                                onMoveDown = { onMoveStep(entry.stableKey, +1) },
                                onTrashOrDelete = { onDeleteNote(note) },
                                onRestore = {}
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DrawerHeader() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFFE85A1B), Color(0xFFC2410C))
                )
            )
            .padding(horizontal = 20.dp, vertical = 22.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color.White,
                shadowElevation = 3.dp
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_nexodesk_logo),
                    contentDescription = stringResource(R.string.cd_nexodesk_logo),
                    modifier = Modifier
                        .size(52.dp)
                        .padding(6.dp)
                )
            }
            Column {
                Text(
                    text = "NexoDesk",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Text(
                    text = "Ofimática ODF y Office • v${BuildConfig.VERSION_NAME}",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.88f)
                )
            }
        }
    }
}

@Composable
private fun DrawerNavItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    iconTint: Color? = null,
    onClick: () -> Unit
) {
    NavigationDrawerItem(
        label = { Text(label) },
        selected = selected,
        onClick = onClick,
        icon = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint ?: if (selected) NexoOrange else MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
    )
}

@Composable
private fun QuickActionsStrip(
    onNewWriter: () -> Unit,
    onNewCalc: () -> Unit,
    onNewImpress: () -> Unit,
    onScanner: () -> Unit,
    onPdfTools: () -> Unit,
    onTemplates: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        QuickTile("Centro PDF", Icons.Filled.PictureAsPdf, PdfRed, "quick_pdf_tools", onPdfTools)
        QuickTile("Escáner", Icons.Filled.DocumentScanner, ScannerTeal, "quick_scanner", onScanner)
        QuickTile("Texto", Icons.Filled.Description, WriterBlue, "quick_new_writer", onNewWriter)
        QuickTile("Cálculo", Icons.Filled.TableChart, CalcGreen, "quick_new_calc", onNewCalc)
        QuickTile("Presentación", Icons.Filled.Slideshow, ImpressAmber, "quick_new_impress", onNewImpress)
        QuickTile("Plantillas", Icons.Filled.Style, NexoOrange, "quick_templates", onTemplates)
    }
}

@Composable
private fun QuickTile(
    label: String,
    icon: ImageVector,
    color: Color,
    tag: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(color.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(17.dp))
            }
            Text(label, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun SpeedDialActionPill(
    label: String,
    icon: ImageVector,
    color: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            shadowElevation = 4.dp
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
            )
        }
        SmallFloatingActionButton(
            onClick = onClick,
            containerColor = color,
            contentColor = Color.White,
            shape = CircleShape,
            modifier = Modifier.testTag(testTag)
        ) {
            Icon(icon, contentDescription = label)
        }
    }
}

@Composable
private fun GridPillTopBar(
    currentTitle: String,
    currentFilter: DocumentFilter,
    selectedFolder: String?,
    customFolders: List<String>,
    currentSortOrder: DocumentSortOrder,
    showSearchBar: Boolean,
    onBack: () -> Unit,
    onSelectFilter: (DocumentFilter) -> Unit,
    onSelectFolder: (String) -> Unit,
    onToggleGridView: () -> Unit,
    onOpenNotes: () -> Unit = {},
    onToggleSearch: () -> Unit,
    onSortChange: (DocumentSortOrder) -> Unit,
    onOpenDrawer: () -> Unit,
    onOpenTemplates: () -> Unit,
    onOpenFromDevice: () -> Unit,
    onCreateFolder: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAbout: () -> Unit
) {
    var locationMenuExpanded by remember { mutableStateOf(false) }
    var moreMenuExpanded by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .statusBarsPadding()
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("grid_pill_top_bar"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                onClick = onBack,
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                tonalElevation = 1.dp,
                modifier = Modifier
                    .size(40.dp)
                    .testTag("grid_pill_back_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.cd_open_menu),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Box {
                Surface(
                    onClick = { locationMenuExpanded = true },
                    shape = RoundedCornerShape(50),
                    color = Color.Transparent,
                    modifier = Modifier.testTag("grid_location_dropdown_btn")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = currentTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Icon(
                            imageVector = Icons.Filled.KeyboardArrowDown,
                            contentDescription = "Cambiar vista o carpeta",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                DropdownMenu(
                    expanded = locationMenuExpanded,
                    onDismissRequest = { locationMenuExpanded = false }
                ) {
                    DocumentFilter.entries.forEach { filterItem ->
                        val label = if (filterItem == DocumentFilter.ALL) "Vista Previa" else filterItem.spanishLabel
                        val isSelected = selectedFolder == null && currentFilter == filterItem
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = label,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isSelected) NexoOrange else MaterialTheme.colorScheme.onSurface
                                )
                            },
                            onClick = {
                                locationMenuExpanded = false
                                onSelectFilter(filterItem)
                            }
                        )
                    }
                    if (customFolders.isNotEmpty()) {
                        HorizontalDivider()
                        customFolders.forEach { folder ->
                            val isSelected = selectedFolder.equals(folder, ignoreCase = true)
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = folder,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                        color = if (isSelected) NexoOrange else MaterialTheme.colorScheme.onSurface
                                    )
                                },
                                leadingIcon = {
                                    Icon(Icons.Filled.Folder, contentDescription = null, tint = NexoOrange)
                                },
                                onClick = {
                                    locationMenuExpanded = false
                                    onSelectFolder(folder)
                                }
                            )
                        }
                    }
                }
            }

            Surface(
                onClick = onOpenNotes,
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                tonalElevation = 1.dp,
                modifier = Modifier
                    .size(36.dp)
                    .testTag("grid_open_notes_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.StickyNote2,
                        contentDescription = "Abrir Notas",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(50),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 1.dp,
            modifier = Modifier.testTag("grid_actions_pill")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
            ) {
                IconButton(
                    onClick = onToggleGridView,
                    modifier = Modifier
                        .size(38.dp)
                        .testTag("toggle_layout_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ViewList,
                        contentDescription = stringResource(R.string.cd_toggle_view),
                        modifier = Modifier.size(20.dp)
                    )
                }

                Box {
                    IconButton(
                        onClick = { moreMenuExpanded = true },
                        modifier = Modifier
                            .size(38.dp)
                            .testTag("grid_pill_more_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.MoreVert,
                            contentDescription = "Más opciones",
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    DropdownMenu(
                        expanded = moreMenuExpanded,
                        onDismissRequest = { moreMenuExpanded = false }
                    ) {
                        DocumentSortOrder.entries.forEach { order ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "Ordenar: ${order.spanishLabel}",
                                        fontWeight = if (currentSortOrder == order) FontWeight.Bold else FontWeight.Normal,
                                        color = if (currentSortOrder == order) NexoOrange else MaterialTheme.colorScheme.onSurface
                                    )
                                },
                                leadingIcon = { Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = null) },
                                onClick = {
                                    moreMenuExpanded = false
                                    onSortChange(order)
                                }
                            )
                        }
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = { Text("Carpetas y menú") },
                            leadingIcon = { Icon(Icons.Filled.Menu, contentDescription = null) },
                            onClick = { moreMenuExpanded = false; onOpenDrawer() }
                        )
                        DropdownMenuItem(
                            text = { Text("Nueva carpeta") },
                            leadingIcon = { Icon(Icons.Filled.CreateNewFolder, contentDescription = null) },
                            onClick = { moreMenuExpanded = false; onCreateFolder() }
                        )
                        DropdownMenuItem(
                            text = { Text("Plantillas") },
                            leadingIcon = { Icon(Icons.Filled.Style, contentDescription = null) },
                            onClick = { moreMenuExpanded = false; onOpenTemplates() }
                        )
                        DropdownMenuItem(
                            text = { Text("Abrir del dispositivo") },
                            leadingIcon = { Icon(Icons.Filled.FolderOpen, contentDescription = null) },
                            onClick = { moreMenuExpanded = false; onOpenFromDevice() }
                        )
                        DropdownMenuItem(
                            text = { Text("Ajustes") },
                            leadingIcon = { Icon(Icons.Filled.Settings, contentDescription = null) },
                            onClick = { moreMenuExpanded = false; onOpenSettings() }
                        )
                        DropdownMenuItem(
                            text = { Text("Acerca de NexoDesk") },
                            leadingIcon = { Icon(Icons.Filled.Info, contentDescription = null) },
                            onClick = { moreMenuExpanded = false; onOpenAbout() }
                        )
                    }
                }

                IconButton(
                    onClick = onToggleSearch,
                    modifier = Modifier
                        .size(38.dp)
                        .testTag("toggle_search_button")
                ) {
                    Icon(
                        imageVector = if (showSearchBar) Icons.Filled.Close else Icons.Filled.Search,
                        contentDescription = "Buscar documentos",
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DocumentGridCard(
    doc: DocumentEntity,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onRename: () -> Unit,
    onDuplicate: () -> Unit,
    onExportPdfToDocx: () -> Unit,
    onOpenPdfTools: () -> Unit,
    onOpenPdfOrganizer: () -> Unit,
    onOpenPdfAnnotate: () -> Unit,
    onOpenPdfEdit: () -> Unit = {},
    onExportFile: () -> Unit,
    onExportPdf: () -> Unit,
    onShare: () -> Unit,
    onMoveToFolder: () -> Unit = {},
    onRestoreFromTrash: () -> Unit = {},
    onDetails: () -> Unit,
    onDelete: () -> Unit,
    onRemoveFromPreview: (() -> Unit)? = null,
    showReorderControls: Boolean = false,
    menuTrigger: Long = 0L,
    enableInternalLongPress: Boolean = true,
    onTogglePin: () -> Unit = {},
    onMoveUp: () -> Unit = {},
    onMoveDown: () -> Unit = {}
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    var menuOpen by remember { mutableStateOf(false) }
    LaunchedEffect(menuTrigger) {
        if (menuTrigger > 0L) menuOpen = true
    }
    val isPdf = doc.format == DocumentFormat.PDF
    val thumbnailBitmap by produceState<Bitmap?>(
        initialValue = null,
        doc.id,
        doc.lastModified,
        doc.sizeBytes,
        doc.formatExtension,
        doc.title
    ) {
        value = DocumentThumbnailEngine.loadThumbnail(context, doc)
    }

    val interactionModifier = if (enableInternalLongPress) {
        Modifier.combinedClickable(
            onClick = onClick,
            onLongClick = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                menuOpen = true
            }
        )
    } else {
        Modifier.clickable(onClick = onClick)
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .then(interactionModifier)
            .padding(vertical = 2.dp)
            .testTag("doc_card_${doc.id}")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.75f)
                .clip(RoundedCornerShape(8.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                .border(0.6.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f), RoundedCornerShape(8.dp)),
            contentAlignment = Alignment.Center
        ) {
            val bmp = thumbnailBitmap
            if (bmp != null && !bmp.isRecycled) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = doc.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    imageVector = if (isPdf) Icons.Filled.PictureAsPdf else moduleIcon(doc.module),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                    modifier = Modifier.size(28.dp)
                )
            }
            if (doc.isPinned) {
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.55f),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(5.dp)
                        .size(20.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.PushPin,
                            contentDescription = "Anclado",
                            tint = NexoOrange,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(6.dp))

        Text(
            text = doc.title,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp)
        )

        Spacer(Modifier.height(2.dp))

        Text(
            text = EsFormat.formatShortDateTwoDigitYear(doc.lastModified),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Text(
            text = formatCompactGridFileSizeSpanish(doc.sizeBytes),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        if (showReorderControls) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.padding(top = 2.dp)
            ) {
                IconButton(onClick = onMoveUp, modifier = Modifier.size(22.dp)) {
                    Icon(Icons.Filled.ArrowUpward, "Subir", modifier = Modifier.size(13.dp))
                }
                Icon(
                    Icons.Filled.DragHandle,
                    "Arrastrar",
                    modifier = Modifier.size(16.dp),
                    tint = NexoOrange
                )
                IconButton(onClick = onMoveDown, modifier = Modifier.size(22.dp)) {
                    Icon(Icons.Filled.ArrowDownward, "Bajar", modifier = Modifier.size(13.dp))
                }
            }
        }

        Box(modifier = Modifier.size(0.dp)) {
            DocumentOverflowMenu(
                expanded = menuOpen,
                doc = doc,
                onDismiss = { menuOpen = false },
                onRename = onRename,
                onDuplicate = onDuplicate,
                onExportPdfToDocx = onExportPdfToDocx,
                onOpenPdfTools = onOpenPdfTools,
                onOpenPdfOrganizer = onOpenPdfOrganizer,
                onOpenPdfAnnotate = onOpenPdfAnnotate,
                onOpenPdfEdit = onOpenPdfEdit,
                onExportFile = onExportFile,
                onExportPdf = onExportPdf,
                onShare = onShare,
                onMoveToFolder = onMoveToFolder,
                onRestoreFromTrash = onRestoreFromTrash,
                onDetails = onDetails,
                onDelete = onDelete,
                onRemoveFromPreview = onRemoveFromPreview,
                onTogglePin = onTogglePin,
                onMoveUp = onMoveUp,
                onMoveDown = onMoveDown
            )
        }
    }
}

@Composable
private fun DocumentListRow(
    doc: DocumentEntity,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onRename: () -> Unit,
    onDuplicate: () -> Unit,
    onExportPdfToDocx: () -> Unit,
    onOpenPdfTools: () -> Unit,
    onOpenPdfOrganizer: () -> Unit,
    onOpenPdfAnnotate: () -> Unit,
    onOpenPdfEdit: () -> Unit = {},
    onExportFile: () -> Unit,
    onExportPdf: () -> Unit,
    onShare: () -> Unit,
    onMoveToFolder: () -> Unit = {},
    onRestoreFromTrash: () -> Unit = {},
    onDetails: () -> Unit,
    onDelete: () -> Unit,
    showReorderControls: Boolean = false,
    menuTrigger: Long = 0L,
    onTogglePin: () -> Unit = {},
    onMoveUp: () -> Unit = {},
    onMoveDown: () -> Unit = {}
) {
    var menuOpen by remember { mutableStateOf(false) }
    LaunchedEffect(menuTrigger) {
        if (menuTrigger > 0L) menuOpen = true
    }
    val isPdf = doc.format == DocumentFormat.PDF
    val accent = if (isPdf) PdfRed else modulePrimaryColor(doc.module)

    Card(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("doc_row_${doc.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (showReorderControls) {
                Icon(
                    Icons.Filled.DragHandle,
                    "Arrastrar",
                    tint = NexoOrange,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
            }
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accent.copy(alpha = 0.13f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isPdf) Icons.Filled.PictureAsPdf else moduleIcon(doc.module),
                    contentDescription = null,
                    tint = accent
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = doc.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth()
                )
                val folderSuffix = if (doc.folderName.isNotBlank()) " • 📁 ${doc.folderName}" else ""
                Text(
                    text = "${formatRelativeDateSpanish(doc.lastModified)} • ${formatFileSizeSpanish(doc.sizeBytes)}$folderSuffix",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (doc.isPinned) {
                Icon(
                    imageVector = Icons.Filled.PushPin,
                    contentDescription = "Anclado arriba",
                    tint = NexoOrange,
                    modifier = Modifier.size(16.dp)
                )
            }
            IconButton(onClick = onToggleFavorite) {
                Icon(
                    imageVector = if (doc.isFavorite) Icons.Filled.Star else Icons.Filled.StarBorder,
                    contentDescription = "Favorito",
                    tint = if (doc.isFavorite) Color(0xFFF59E0B) else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (showReorderControls) {
                IconButton(onClick = onMoveUp, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Filled.ArrowUpward, "Subir", modifier = Modifier.size(16.dp))
                }
                IconButton(onClick = onMoveDown, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Filled.ArrowDownward, "Bajar", modifier = Modifier.size(16.dp))
                }
            }
            Box {
                IconButton(onClick = { menuOpen = true }) {
                    Icon(Icons.Filled.MoreVert, contentDescription = "Más opciones")
                }
                DocumentOverflowMenu(
                    expanded = menuOpen,
                    doc = doc,
                    onDismiss = { menuOpen = false },
                    onRename = onRename,
                    onDuplicate = onDuplicate,
                    onExportPdfToDocx = onExportPdfToDocx,
                    onOpenPdfTools = onOpenPdfTools,
                    onOpenPdfOrganizer = onOpenPdfOrganizer,
                    onOpenPdfAnnotate = onOpenPdfAnnotate,
                    onOpenPdfEdit = onOpenPdfEdit,
                    onExportFile = onExportFile,
                    onExportPdf = onExportPdf,
                    onShare = onShare,
                    onMoveToFolder = onMoveToFolder,
                    onRestoreFromTrash = onRestoreFromTrash,
                    onDetails = onDetails,
                    onDelete = onDelete,
                    onTogglePin = onTogglePin,
                    onMoveUp = onMoveUp,
                    onMoveDown = onMoveDown
                )
            }
        }
    }
}

@Composable
private fun DocumentOverflowMenu(
    expanded: Boolean,
    doc: DocumentEntity,
    onDismiss: () -> Unit,
    onRename: () -> Unit,
    onDuplicate: () -> Unit,
    onExportPdfToDocx: () -> Unit,
    onOpenPdfTools: () -> Unit,
    onOpenPdfOrganizer: () -> Unit,
    onOpenPdfAnnotate: () -> Unit,
    onOpenPdfEdit: () -> Unit = {},
    onExportFile: () -> Unit,
    onExportPdf: () -> Unit,
    onShare: () -> Unit,
    onMoveToFolder: () -> Unit,
    onRestoreFromTrash: () -> Unit,
    onDetails: () -> Unit,
    onDelete: () -> Unit,
    onRemoveFromPreview: (() -> Unit)? = null,
    onTogglePin: () -> Unit = {},
    onMoveUp: () -> Unit = {},
    onMoveDown: () -> Unit = {}
) {
    val isPdf = doc.format == DocumentFormat.PDF
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        if (doc.isTrashed) {
            DropdownMenuItem(
                text = { Text("Restaurar", fontWeight = FontWeight.SemiBold, color = NexoOrange) },
                leadingIcon = { Icon(Icons.Filled.RestoreFromTrash, null, tint = NexoOrange) },
                onClick = { onDismiss(); onRestoreFromTrash() }
            )
            DropdownMenuItem(
                text = { Text("Propiedades") },
                leadingIcon = { Icon(Icons.Filled.Info, null) },
                onClick = { onDismiss(); onDetails() }
            )
            HorizontalDivider()
            DropdownMenuItem(
                text = { Text("Eliminar definitivamente", color = MaterialTheme.colorScheme.error) },
                leadingIcon = { Icon(Icons.Filled.Delete, null, tint = MaterialTheme.colorScheme.error) },
                onClick = { onDismiss(); onDelete() }
            )
            return@DropdownMenu
        }
        if (isPdf) {
            DropdownMenuItem(
                text = { Text("Organizar páginas", fontWeight = FontWeight.SemiBold, color = PdfRed) },
                leadingIcon = { Icon(Icons.Filled.GridView, null, tint = PdfRed) },
                onClick = { onDismiss(); onOpenPdfOrganizer() }
            )
            DropdownMenuItem(
                text = { Text("Unir / Dividir / Herramientas", color = PdfRed) },
                leadingIcon = { Icon(Icons.Filled.ContentCut, null, tint = PdfRed) },
                onClick = { onDismiss(); onOpenPdfTools() }
            )
            DropdownMenuItem(
                text = { Text("Firmar / Anotar PDF", color = PdfRed) },
                leadingIcon = { Icon(Icons.Filled.Draw, null, tint = PdfRed) },
                onClick = { onDismiss(); onOpenPdfAnnotate() }
            )
            DropdownMenuItem(
                text = { Text("Editar PDF", fontWeight = FontWeight.Medium, color = PdfRed) },
                leadingIcon = { Icon(Icons.Filled.EditNote, null, tint = PdfRed) },
                onClick = { onDismiss(); onOpenPdfEdit() }
            )
            DropdownMenuItem(
                text = { Text("Exportar a DOCX", fontWeight = FontWeight.SemiBold, color = WriterBlue) },
                leadingIcon = { Icon(Icons.Filled.Description, null, tint = WriterBlue) },
                onClick = { onDismiss(); onExportPdfToDocx() }
            )
            HorizontalDivider()
        }
        DropdownMenuItem(
            text = { Text(if (doc.isPinned) "Desanclar" else "Anclar arriba", color = NexoOrange) },
            leadingIcon = { Icon(Icons.Filled.PushPin, null, tint = NexoOrange) },
            onClick = { onDismiss(); onTogglePin() }
        )
        DropdownMenuItem(
            text = { Text("Subir posición") },
            leadingIcon = { Icon(Icons.Filled.ArrowUpward, null) },
            onClick = { onDismiss(); onMoveUp() }
        )
        DropdownMenuItem(
            text = { Text("Bajar posición") },
            leadingIcon = { Icon(Icons.Filled.ArrowDownward, null) },
            onClick = { onDismiss(); onMoveDown() }
        )
        HorizontalDivider()
        DropdownMenuItem(
            text = { Text("Renombrar") },
            leadingIcon = { Icon(Icons.Filled.DriveFileRenameOutline, null) },
            onClick = { onDismiss(); onRename() }
        )
        DropdownMenuItem(
            text = { Text("Duplicar") },
            leadingIcon = { Icon(Icons.Filled.ContentCopy, null) },
            onClick = { onDismiss(); onDuplicate() }
        )
        DropdownMenuItem(
            text = { Text("Guardar como…") },
            leadingIcon = { Icon(Icons.Filled.SaveAlt, null) },
            onClick = { onDismiss(); onExportFile() }
        )
        if (!isPdf) {
            DropdownMenuItem(
                text = { Text("Exportar a PDF") },
                leadingIcon = { Icon(Icons.Filled.PictureAsPdf, null) },
                onClick = { onDismiss(); onExportPdf() }
            )
        }
        DropdownMenuItem(
            text = { Text("Compartir") },
            leadingIcon = { Icon(Icons.Filled.Share, null) },
            onClick = { onDismiss(); onShare() }
        )
        DropdownMenuItem(
            text = { Text("Mover a carpeta…") },
            leadingIcon = { Icon(Icons.Filled.Folder, null) },
            onClick = { onDismiss(); onMoveToFolder() }
        )
        DropdownMenuItem(
            text = { Text("Propiedades") },
            leadingIcon = { Icon(Icons.Filled.Info, null) },
            onClick = { onDismiss(); onDetails() }
        )
        HorizontalDivider()
        if (onRemoveFromPreview != null) {
            DropdownMenuItem(
                text = { Text("Quitar de vista previa") },
                leadingIcon = {
                    Icon(
                        Icons.Filled.VisibilityOff,
                        null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                onClick = { onDismiss(); onRemoveFromPreview() }
            )
        } else {
            DropdownMenuItem(
                text = { Text("Mover a papelera", color = MaterialTheme.colorScheme.error) },
                leadingIcon = { Icon(Icons.Filled.Delete, null, tint = MaterialTheme.colorScheme.error) },
                onClick = { onDismiss(); onDelete() }
            )
        }
    }
}

@Composable
private fun EmptyDocumentsState(
    hasSearch: Boolean,
    onCreateClick: () -> Unit,
    onOpenDeviceClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.ic_nexodesk_logo),
            contentDescription = stringResource(R.string.cd_nexodesk_logo),
            modifier = Modifier
                .size(72.dp)
                .clip(RoundedCornerShape(16.dp))
        )
        Spacer(Modifier.height(16.dp))
        Text(
            text = if (hasSearch) "No se encontraron coincidencias" else "Aún no hay documentos en esta vista",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = if (hasSearch) {
                "Prueba con otro término de búsqueda o cambia el filtro superior."
            } else {
                "Crea un documento nuevo o abre cualquier archivo .pdf, .docx, .odt, .xlsx, .ods, .pptx o .odp de tu dispositivo."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(20.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(
                onClick = onCreateClick,
                colors = ButtonDefaults.buttonColors(containerColor = NexoOrange)
            ) {
                Icon(Icons.Filled.Add, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Crear nuevo")
            }
            TextButton(onClick = onOpenDeviceClick) {
                Icon(Icons.Filled.FolderOpen, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Abrir archivo")
            }
        }
    }
}
