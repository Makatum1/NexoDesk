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
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DocumentScanner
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
import androidx.compose.material.icons.filled.Mic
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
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
import com.example.model.notes.NoteAttachmentKind
import com.example.model.notes.NoteFolder
import com.example.model.notes.NoteModel
import com.example.model.notes.NoteType
import com.example.ui.components.AboutNexoDeskDialog
import com.example.ui.components.CreateDocumentDialog
import com.example.ui.components.DocumentDetailsDialog
import com.example.ui.components.RenameDocumentDialog
import com.example.ui.components.formatCompactGridFileSizeSpanish
import com.example.ui.components.formatFileSizeSpanish
import com.example.ui.components.formatRelativeDateSpanish
import com.example.ui.components.moduleIcon
import com.example.ui.components.modulePrimaryColor
import com.example.ui.notes.keepCardGesture
import com.example.ui.theme.CalcGreen
import com.example.ui.theme.ImpressAmber
import com.example.ui.theme.NexoOrange
import com.example.ui.theme.PdfRed
import com.example.ui.theme.ScannerTeal
import com.example.ui.theme.WriterBlue
import com.example.viewmodel.BrowserUiState
import com.example.viewmodel.DocumentFilter
import com.example.viewmodel.DocumentSortOrder
import com.example.viewmodel.PreviewHomeItem
import kotlinx.coroutines.launch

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
    onOpenNotes: () -> Unit = {},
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
    onToggleDocumentPinInPreview: (DocumentEntity) -> Unit = {},
    onToggleNotePinInPreview: (NoteModel) -> Unit = {},
    onRemoveNoteFromPreview: (NoteModel) -> Unit = {},
    onOpenNoteFromPreview: (NoteModel) -> Unit = {},
    onMoveNoteToFolderFromPreview: (NoteModel, String?) -> Unit = { _, _ -> },
    onRelocateNoteFromPreview: (NoteModel) -> Unit = {},
    onArchiveNoteFromPreview: (NoteModel) -> Unit = {},
    onTrashNoteFromPreview: (NoteModel) -> Unit = {},
    onReorderPreviewPinned: (List<String>) -> Unit = {},
    noteFolders: List<NoteFolder> = emptyList(),
    isDarkTheme: Boolean = false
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
    var noteMoveFolderTarget by remember { mutableStateOf<NoteModel?>(null) }
    var showCreateFolderDialog by remember { mutableStateOf(false) }
    var showEmptyTrashConfirm by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }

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
                NavigationDrawerItem(
                    label = { Text("Notas", fontWeight = FontWeight.SemiBold) },
                    selected = false,
                    onClick = {
                        scope.launch { drawerState.close() }
                        onOpenNotes()
                    },
                    icon = {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_nexo_note),
                            contentDescription = null,
                            tint = NexoOrange
                        )
                    },
                    modifier = Modifier
                        .padding(NavigationDrawerItemDefaults.ItemPadding)
                        .testTag("drawer_notes_item")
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
                        onToggleSearch = {
                            showSearchBar = !showSearchBar
                            if (!showSearchBar) onSearchChange("")
                        },
                        onSortChange = onSortChange,
                        onOpenFolders = { scope.launch { drawerState.open() } },
                        onOpenNotes = onOpenNotes,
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
                                modifier = Modifier.testTag("list_notes_button")
                            ) {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_nexo_note),
                                    contentDescription = "Abrir Notas",
                                    tint = NexoOrange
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

                    val isInVistaPrevia = uiState.settings.isGridView &&
                        uiState.filter == DocumentFilter.ALL &&
                        uiState.selectedFolder == null
                    val previewIsEmpty = isInVistaPrevia &&
                        uiState.previewData.pinnedItems.isEmpty() &&
                        uiState.previewData.recentItems.isEmpty()
                    val showEmptyState = if (isInVistaPrevia) previewIsEmpty else uiState.documents.isEmpty()

                    if (showEmptyState && !uiState.isLoading) {
                        EmptyDocumentsState(
                            hasSearch = uiState.searchQuery.isNotBlank(),
                            onCreateClick = { fabExpanded = true },
                            onOpenDeviceClick = onOpenFromDevice
                        )
                    } else if (uiState.settings.isGridView) {
                        val gridState = rememberLazyGridState()
                        val haptic = LocalHapticFeedback.current
                        val pinnedItems = uiState.previewData.pinnedItems
                        val recentItems = uiState.previewData.recentItems
                        var localPinnedKeys by remember(pinnedItems) {
                            mutableStateOf(pinnedItems.map { it.stableKey })
                        }
                        val pinnedByKey = remember(pinnedItems) {
                            pinnedItems.associateBy { it.stableKey }
                        }
                        var draggingPinnedKey by remember { mutableStateOf<String?>(null) }
                        var dragDelta by remember { mutableStateOf(Offset.Zero) }
                        var dragMovedBeyondSlop by remember { mutableStateOf(false) }
                        var openPinnedMenuKey by remember { mutableStateOf<String?>(null) }

                        LazyVerticalGrid(
                            state = gridState,
                            columns = GridCells.Fixed(3),
                            contentPadding = PaddingValues(
                                start = 12.dp,
                                end = 12.dp,
                                top = 10.dp,
                                bottom = 96.dp
                            ),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("documents_grid_3col")
                        ) {
                            if (isInVistaPrevia) {
                                val orderedPinned = localPinnedKeys.mapNotNull { pinnedByKey[it] }
                                if (orderedPinned.isNotEmpty()) {
                                    item(
                                        key = "preview_header_pinned",
                                        span = { GridItemSpan(3) }
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 4.dp, vertical = 2.dp)
                                                .testTag("preview_section_pinned")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.PushPin,
                                                contentDescription = null,
                                                tint = NexoOrange,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = "Anclados",
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold,
                                                color = NexoOrange
                                            )
                                            if (orderedPinned.size > 1) {
                                                Text(
                                                    text = "• Mantén y arrastra para ordenar",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }

                                    items(orderedPinned, key = { "pinned_${it.stableKey}" }) { item ->
                                        val gridItemKey = "pinned_${item.stableKey}"
                                        val isBeingDragged = draggingPinnedKey == item.stableKey
                                        val openItem: () -> Unit = {
                                            when (item) {
                                                is PreviewHomeItem.DocItem -> onOpenDocument(item.document)
                                                is PreviewHomeItem.NoteItem -> onOpenNoteFromPreview(item.note)
                                            }
                                        }
                                        val dragModifier = Modifier
                                            .zIndex(if (isBeingDragged) 8f else 0f)
                                            .graphicsLayer {
                                                if (isBeingDragged && dragMovedBeyondSlop) {
                                                    translationX = dragDelta.x
                                                    translationY = dragDelta.y
                                                    scaleX = 1.04f
                                                    scaleY = 1.04f
                                                    alpha = 0.94f
                                                }
                                            }
                                            .keepCardGesture(
                                                key1 = item.stableKey,
                                                key2 = orderedPinned.size,
                                                enableDragAndLongPress = true,
                                                onTap = openItem,
                                                onDragStart = {
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    draggingPinnedKey = item.stableKey
                                                    dragDelta = Offset.Zero
                                                    dragMovedBeyondSlop = false
                                                },
                                                onDragMove = { _, dragAmount, movedSlop ->
                                                    dragDelta += dragAmount
                                                    dragMovedBeyondSlop = movedSlop
                                                    if (movedSlop && localPinnedKeys.size > 1) {
                                                        val visible = gridState.layoutInfo.visibleItemsInfo
                                                        val draggedInfo = visible.firstOrNull { it.key == gridItemKey }
                                                        if (draggedInfo != null) {
                                                            val centerX = draggedInfo.offset.x + draggedInfo.size.width / 2f + dragDelta.x
                                                            val centerY = draggedInfo.offset.y + draggedInfo.size.height / 2f + dragDelta.y
                                                            val hovered = visible.firstOrNull { candidate ->
                                                                val kStr = candidate.key.toString()
                                                                kStr.startsWith("pinned_") &&
                                                                    kStr != gridItemKey &&
                                                                    centerX >= candidate.offset.x &&
                                                                    centerX <= candidate.offset.x + candidate.size.width &&
                                                                    centerY >= candidate.offset.y &&
                                                                    centerY <= candidate.offset.y + candidate.size.height
                                                            }
                                                            if (hovered != null) {
                                                                val targetStableKey = hovered.key.toString().removePrefix("pinned_")
                                                                val fromIdx = localPinnedKeys.indexOf(item.stableKey)
                                                                val toIdx = localPinnedKeys.indexOf(targetStableKey)
                                                                if (fromIdx >= 0 && toIdx >= 0 && fromIdx != toIdx) {
                                                                    val mutable = localPinnedKeys.toMutableList()
                                                                    val movedItem = mutable.removeAt(fromIdx)
                                                                    mutable.add(toIdx, movedItem)
                                                                    localPinnedKeys = mutable
                                                                    dragDelta += Offset(
                                                                        (draggedInfo.offset.x - hovered.offset.x).toFloat(),
                                                                        (draggedInfo.offset.y - hovered.offset.y).toFloat()
                                                                    )
                                                                }
                                                            }
                                                        }
                                                    }
                                                },
                                                onDragEnd = { moved ->
                                                    draggingPinnedKey = null
                                                    dragDelta = Offset.Zero
                                                    dragMovedBeyondSlop = false
                                                    if (!moved) {
                                                        openPinnedMenuKey = item.stableKey
                                                    } else {
                                                        onReorderPreviewPinned(localPinnedKeys)
                                                    }
                                                },
                                                onDragCancel = {
                                                    draggingPinnedKey = null
                                                    dragDelta = Offset.Zero
                                                    dragMovedBeyondSlop = false
                                                    localPinnedKeys = pinnedItems.map { it.stableKey }
                                                }
                                            )

                                        when (item) {
                                            is PreviewHomeItem.DocItem -> {
                                                val doc = item.document
                                                DocumentGridCard(
                                                    doc = doc,
                                                    onClick = { onOpenDocument(doc) },
                                                    onToggleFavorite = { onToggleFavorite(doc) },
                                                    onRename = { renameTarget = doc },
                                                    onDuplicate = { onDuplicateDocument(doc) },
                                                    onExportPdfToDocx = { onConvertFormat(doc, DocumentFormat.DOCX) },
                                                    onOpenPdfTools = { onOpenPdfTools(doc) },
                                                    onOpenPdfOrganizer = { onOpenPdfOrganizer(doc) },
                                                    onOpenPdfAnnotate = { onOpenPdfAnnotate(doc) },
                                                    onOpenPdfEdit = { onOpenPdfEdit(doc) },
                                                    onExportFile = { onExportDocument(doc, false) },
                                                    onExportPdf = { onExportDocument(doc, true) },
                                                    onShare = { onShareDocument(doc, false) },
                                                    onMoveToFolder = { moveFolderTarget = doc },
                                                    onRestoreFromTrash = { onRestoreFromTrash(doc) },
                                                    onDetails = { detailsTarget = doc },
                                                    onDelete = { deleteTarget = doc },
                                                    onRemoveFromPreview = { onRemoveFromPreview(doc) },
                                                    isPinnedInPreview = doc.isPinnedInPreview,
                                                    onTogglePinInPreview = { onToggleDocumentPinInPreview(doc) },
                                                    showPinBadge = true,
                                                    externalMenuOpen = openPinnedMenuKey == item.stableKey,
                                                    onExternalMenuDismiss = {
                                                        if (openPinnedMenuKey == item.stableKey) openPinnedMenuKey = null
                                                    },
                                                    customInteractionModifier = dragModifier
                                                )
                                            }
                                            is PreviewHomeItem.NoteItem -> {
                                                val note = item.note
                                                NotePreviewGridCard(
                                                    note = note,
                                                    isDarkTheme = isDarkTheme,
                                                    showPinBadge = true,
                                                    onClick = { onOpenNoteFromPreview(note) },
                                                    onTogglePinInPreview = { onToggleNotePinInPreview(note) },
                                                    onRemoveFromPreview = { onRemoveNoteFromPreview(note) },
                                                    onMoveToFolder = { noteMoveFolderTarget = note },
                                                    onRelocate = { onRelocateNoteFromPreview(note) },
                                                    onArchive = { onArchiveNoteFromPreview(note) },
                                                    onTrash = { onTrashNoteFromPreview(note) },
                                                    externalMenuOpen = openPinnedMenuKey == item.stableKey,
                                                    onExternalMenuDismiss = {
                                                        if (openPinnedMenuKey == item.stableKey) openPinnedMenuKey = null
                                                    },
                                                    customInteractionModifier = dragModifier
                                                )
                                            }
                                        }
                                    }

                                    if (recentItems.isNotEmpty()) {
                                        item(
                                            key = "preview_header_recent",
                                            span = { GridItemSpan(3) }
                                        ) {
                                            Text(
                                                text = "Recientes",
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(start = 4.dp, end = 4.dp, top = 4.dp)
                                                    .testTag("preview_section_recent")
                                            )
                                        }
                                    }
                                }

                                items(recentItems, key = { "recent_${it.stableKey}" }) { item ->
                                    when (item) {
                                        is PreviewHomeItem.DocItem -> {
                                            val doc = item.document
                                            DocumentGridCard(
                                                doc = doc,
                                                onClick = { onOpenDocument(doc) },
                                                onToggleFavorite = { onToggleFavorite(doc) },
                                                onRename = { renameTarget = doc },
                                                onDuplicate = { onDuplicateDocument(doc) },
                                                onExportPdfToDocx = { onConvertFormat(doc, DocumentFormat.DOCX) },
                                                onOpenPdfTools = { onOpenPdfTools(doc) },
                                                onOpenPdfOrganizer = { onOpenPdfOrganizer(doc) },
                                                onOpenPdfAnnotate = { onOpenPdfAnnotate(doc) },
                                                onOpenPdfEdit = { onOpenPdfEdit(doc) },
                                                onExportFile = { onExportDocument(doc, false) },
                                                onExportPdf = { onExportDocument(doc, true) },
                                                onShare = { onShareDocument(doc, false) },
                                                onMoveToFolder = { moveFolderTarget = doc },
                                                onRestoreFromTrash = { onRestoreFromTrash(doc) },
                                                onDetails = { detailsTarget = doc },
                                                onDelete = { deleteTarget = doc },
                                                onRemoveFromPreview = { onRemoveFromPreview(doc) },
                                                isPinnedInPreview = doc.isPinnedInPreview,
                                                onTogglePinInPreview = { onToggleDocumentPinInPreview(doc) }
                                            )
                                        }
                                        is PreviewHomeItem.NoteItem -> {
                                            val note = item.note
                                            NotePreviewGridCard(
                                                note = note,
                                                isDarkTheme = isDarkTheme,
                                                showPinBadge = false,
                                                onClick = { onOpenNoteFromPreview(note) },
                                                onTogglePinInPreview = { onToggleNotePinInPreview(note) },
                                                onRemoveFromPreview = { onRemoveNoteFromPreview(note) },
                                                onMoveToFolder = { noteMoveFolderTarget = note },
                                                onRelocate = { onRelocateNoteFromPreview(note) },
                                                onArchive = { onArchiveNoteFromPreview(note) },
                                                onTrash = { onTrashNoteFromPreview(note) }
                                            )
                                        }
                                    }
                                }
                            } else {
                                items(uiState.documents, key = { it.id }) { doc ->
                                    DocumentGridCard(
                                        doc = doc,
                                        onClick = { onOpenDocument(doc) },
                                        onToggleFavorite = { onToggleFavorite(doc) },
                                        onRename = { renameTarget = doc },
                                        onDuplicate = { onDuplicateDocument(doc) },
                                        onExportPdfToDocx = { onConvertFormat(doc, DocumentFormat.DOCX) },
                                        onOpenPdfTools = { onOpenPdfTools(doc) },
                                        onOpenPdfOrganizer = { onOpenPdfOrganizer(doc) },
                                        onOpenPdfAnnotate = { onOpenPdfAnnotate(doc) },
                                        onOpenPdfEdit = { onOpenPdfEdit(doc) },
                                        onExportFile = { onExportDocument(doc, false) },
                                        onExportPdf = { onExportDocument(doc, true) },
                                        onShare = { onShareDocument(doc, false) },
                                        onMoveToFolder = { moveFolderTarget = doc },
                                        onRestoreFromTrash = { onRestoreFromTrash(doc) },
                                        onDetails = { detailsTarget = doc },
                                        onDelete = { deleteTarget = doc },
                                        onRemoveFromPreview = null
                                    )
                                }
                            }
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = 8.dp,
                                bottom = 96.dp
                            ),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(uiState.documents, key = { it.id }) { doc ->
                                DocumentListRow(
                                    doc = doc,
                                    onClick = { onOpenDocument(doc) },
                                    onToggleFavorite = { onToggleFavorite(doc) },
                                    onRename = { renameTarget = doc },
                                    onDuplicate = { onDuplicateDocument(doc) },
                                    onExportPdfToDocx = { onConvertFormat(doc, DocumentFormat.DOCX) },
                                    onOpenPdfTools = { onOpenPdfTools(doc) },
                                    onOpenPdfOrganizer = { onOpenPdfOrganizer(doc) },
                                    onOpenPdfAnnotate = { onOpenPdfAnnotate(doc) },
                                    onOpenPdfEdit = { onOpenPdfEdit(doc) },
                                    onExportFile = { onExportDocument(doc, false) },
                                    onExportPdf = { onExportDocument(doc, true) },
                                    onShare = { onShareDocument(doc, false) },
                                    onMoveToFolder = { moveFolderTarget = doc },
                                    onRestoreFromTrash = { onRestoreFromTrash(doc) },
                                    onDetails = { detailsTarget = doc },
                                    onDelete = { deleteTarget = doc }
                                )
                            }
                        }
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

    noteMoveFolderTarget?.let { targetNote ->
        AlertDialog(
            onDismissRequest = { noteMoveFolderTarget = null },
            title = { Text("Mover nota a carpeta") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(
                            1.dp,
                            if (targetNote.folderId == null) NexoOrange else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onMoveNoteToFolderFromPreview(targetNote, null)
                                noteMoveFolderTarget = null
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.FolderOpen, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("Sin carpeta", fontWeight = FontWeight.Medium)
                        }
                    }
                    noteFolders.forEach { folder ->
                        val isCurrent = targetNote.folderId == folder.id
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(
                                1.dp,
                                if (isCurrent) NexoOrange else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onMoveNoteToFolderFromPreview(targetNote, folder.id)
                                    noteMoveFolderTarget = null
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Filled.Folder, null, tint = NexoOrange)
                                Text(folder.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { noteMoveFolderTarget = null }) { Text("Cerrar") }
            }
        )
    }

    if (showAboutDialog) {
        AboutNexoDeskDialog(onDismiss = { showAboutDialog = false })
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
    onToggleSearch: () -> Unit,
    onSortChange: (DocumentSortOrder) -> Unit,
    onOpenFolders: () -> Unit,
    onOpenNotes: () -> Unit,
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

            Box(modifier = Modifier.weight(1f, fill = false)) {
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
                color = NexoOrange.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, NexoOrange.copy(alpha = 0.35f)),
                modifier = Modifier
                    .size(38.dp)
                    .testTag("vista_previa_notes_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_nexo_note),
                        contentDescription = "Abrir Notas",
                        tint = NexoOrange,
                        modifier = Modifier.size(20.dp)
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
                            onClick = { moreMenuExpanded = false; onOpenFolders() }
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
    isPinnedInPreview: Boolean? = null,
    onTogglePinInPreview: (() -> Unit)? = null,
    showPinBadge: Boolean = false,
    externalMenuOpen: Boolean? = null,
    onExternalMenuDismiss: (() -> Unit)? = null,
    customInteractionModifier: Modifier? = null
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    var internalMenuOpen by remember { mutableStateOf(false) }
    val menuOpen = externalMenuOpen ?: internalMenuOpen
    val dismissMenu: () -> Unit = {
        internalMenuOpen = false
        onExternalMenuDismiss?.invoke()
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

    val baseModifier = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(10.dp))
    val interactiveModifier = if (customInteractionModifier != null) {
        baseModifier.then(customInteractionModifier)
    } else {
        baseModifier.combinedClickable(
            onClick = onClick,
            onLongClick = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                internalMenuOpen = true
            }
        )
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = interactiveModifier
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
            if (showPinBadge) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(5.dp)
                        .size(22.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.PushPin,
                            contentDescription = "Anclado",
                            tint = NexoOrange,
                            modifier = Modifier.size(13.dp)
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

        Box(modifier = Modifier.size(0.dp)) {
            DocumentOverflowMenu(
                expanded = menuOpen,
                doc = doc,
                onDismiss = dismissMenu,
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
                isPinnedInPreview = isPinnedInPreview,
                onTogglePinInPreview = onTogglePinInPreview
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun NotePreviewGridCard(
    note: NoteModel,
    isDarkTheme: Boolean,
    showPinBadge: Boolean,
    onClick: () -> Unit,
    onTogglePinInPreview: () -> Unit,
    onRemoveFromPreview: () -> Unit,
    onMoveToFolder: () -> Unit,
    onRelocate: () -> Unit,
    onArchive: () -> Unit,
    onTrash: () -> Unit,
    externalMenuOpen: Boolean? = null,
    onExternalMenuDismiss: (() -> Unit)? = null,
    customInteractionModifier: Modifier? = null
) {
    val haptic = LocalHapticFeedback.current
    var internalMenuOpen by remember { mutableStateOf(false) }
    val menuOpen = externalMenuOpen ?: internalMenuOpen
    val dismissMenu: () -> Unit = {
        internalMenuOpen = false
        onExternalMenuDismiss?.invoke()
    }
    val bgColor = Color(if (isDarkTheme) note.color.darkColorArgb else note.color.lightColorArgb)
    val snippet = note.previewSnippet(maxLines = 5)
    val hasAudio = note.attachments.any { it.kind == NoteAttachmentKind.AUDIO }
    val firstVisualPath = note.attachments.firstOrNull {
        it.kind == NoteAttachmentKind.PHOTO || it.kind == NoteAttachmentKind.DRAWING
    }?.localPath

    val visualBitmap by produceState<Bitmap?>(initialValue = null, firstVisualPath) {
        value = firstVisualPath?.let { path ->
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                runCatching { android.graphics.BitmapFactory.decodeFile(path) }.getOrNull()
            }
        }
    }

    val baseModifier = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(10.dp))
    val interactiveModifier = if (customInteractionModifier != null) {
        baseModifier.then(customInteractionModifier)
    } else {
        baseModifier.combinedClickable(
            onClick = onClick,
            onLongClick = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                internalMenuOpen = true
            }
        )
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = interactiveModifier
            .padding(vertical = 2.dp)
            .testTag("preview_note_card_${note.id}")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.75f)
                .clip(RoundedCornerShape(8.dp))
                .background(bgColor)
                .border(0.8.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f), RoundedCornerShape(8.dp)),
            contentAlignment = Alignment.TopStart
        ) {
            val vBmp = visualBitmap
            if (vBmp != null && !vBmp.isRecycled) {
                Image(
                    bitmap = vBmp.asImageBitmap(),
                    contentDescription = note.effectiveTitle(),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (note.type == NoteType.CHECKLIST) {
                        Icon(
                            imageVector = Icons.Filled.Checklist,
                            contentDescription = null,
                            tint = NexoOrange,
                            modifier = Modifier.size(16.dp)
                        )
                    } else if (hasAudio) {
                        Icon(
                            imageVector = Icons.Filled.Mic,
                            contentDescription = null,
                            tint = NexoOrange,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Text(
                        text = snippet.ifBlank { note.effectiveTitle() },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 6,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (showPinBadge) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(5.dp)
                        .size(22.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.PushPin,
                            contentDescription = "Anclada",
                            tint = NexoOrange,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(6.dp))

        Text(
            text = note.effectiveTitle(),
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
            text = EsFormat.formatShortDateTwoDigitYear(maxOf(note.lastOpenedAt, note.updatedAt)),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Text(
            text = "Nota",
            style = MaterialTheme.typography.bodySmall,
            color = NexoOrange.copy(alpha = 0.85f),
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Box(modifier = Modifier.size(0.dp)) {
            DropdownMenu(expanded = menuOpen, onDismissRequest = dismissMenu) {
                DropdownMenuItem(
                    text = {
                        Text(
                            if (note.isPinnedInPreview) "Desanclar" else "Anclar",
                            fontWeight = FontWeight.Medium,
                            color = NexoOrange
                        )
                    },
                    leadingIcon = { Icon(Icons.Filled.PushPin, null, tint = NexoOrange) },
                    onClick = { dismissMenu(); onTogglePinInPreview() }
                )
                DropdownMenuItem(
                    text = { Text("Quitar de vista previa") },
                    leadingIcon = { Icon(Icons.Filled.VisibilityOff, null) },
                    onClick = { dismissMenu(); onRemoveFromPreview() }
                )
                DropdownMenuItem(
                    text = { Text("Mover a carpeta") },
                    leadingIcon = { Icon(Icons.Filled.Folder, null) },
                    onClick = { dismissMenu(); onMoveToFolder() }
                )
                DropdownMenuItem(
                    text = { Text("Cambiar ubicación") },
                    leadingIcon = { Icon(Icons.Filled.FolderOpen, null) },
                    onClick = { dismissMenu(); onRelocate() }
                )
                DropdownMenuItem(
                    text = { Text("Archivar") },
                    leadingIcon = { Icon(Icons.Filled.Archive, null) },
                    onClick = { dismissMenu(); onArchive() }
                )
                HorizontalDivider()
                DropdownMenuItem(
                    text = { Text("Mover a papelera", color = MaterialTheme.colorScheme.error) },
                    leadingIcon = { Icon(Icons.Filled.Delete, null, tint = MaterialTheme.colorScheme.error) },
                    onClick = { dismissMenu(); onTrash() }
                )
            }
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
    onDelete: () -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }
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
            IconButton(onClick = onToggleFavorite) {
                Icon(
                    imageVector = if (doc.isFavorite) Icons.Filled.Star else Icons.Filled.StarBorder,
                    contentDescription = "Favorito",
                    tint = if (doc.isFavorite) Color(0xFFF59E0B) else MaterialTheme.colorScheme.onSurfaceVariant
                )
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
                    onDelete = onDelete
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
    isPinnedInPreview: Boolean? = null,
    onTogglePinInPreview: (() -> Unit)? = null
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
        if (onTogglePinInPreview != null && isPinnedInPreview != null) {
            DropdownMenuItem(
                text = {
                    Text(
                        if (isPinnedInPreview) "Desanclar" else "Anclar",
                        fontWeight = FontWeight.Medium,
                        color = NexoOrange
                    )
                },
                leadingIcon = { Icon(Icons.Filled.PushPin, null, tint = NexoOrange) },
                onClick = { onDismiss(); onTogglePinInPreview() }
            )
            HorizontalDivider()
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
