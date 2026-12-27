package com.example.ui.notes

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.DriveFileMove
import androidx.compose.material.icons.automirrored.filled.Label
import androidx.compose.material.icons.automirrored.filled.Notes
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.RestoreFromTrash
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.EsFormat
import com.example.model.notes.Note
import com.example.model.notes.NoteColor
import com.example.model.notes.NoteFolder
import com.example.model.notes.NoteLabel
import com.example.model.notes.NoteSection
import com.example.model.notes.NoteSortOrder
import com.example.model.notes.NoteType
import com.example.model.notes.NotesDomainRules
import com.example.ui.theme.NexoOrange
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun NotesTopBar(
    title: String,
    isGridView: Boolean,
    showSearchBar: Boolean,
    currentSortOrder: NoteSortOrder,
    onBack: () -> Unit,
    onToggleSearch: () -> Unit,
    onToggleGridView: () -> Unit,
    onSortChange: (NoteSortOrder) -> Unit,
    onManageLabels: () -> Unit
) {
    var sortMenuExpanded by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .statusBarsPadding()
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("notes_top_bar"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        NotesBarLeadingTitle(title = title, onBack = onBack, modifier = Modifier.weight(1f))
        NotesBarActionPill(
            isGridView = isGridView,
            showSearchBar = showSearchBar,
            sortMenuExpanded = sortMenuExpanded,
            currentSortOrder = currentSortOrder,
            onToggleSearch = onToggleSearch,
            onToggleGridView = onToggleGridView,
            onOpenSortMenu = { sortMenuExpanded = true },
            onDismissSortMenu = { sortMenuExpanded = false },
            onSortChange = onSortChange,
            onManageLabels = onManageLabels
        )
    }
}

@Composable
private fun NotesBarLeadingTitle(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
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
                .testTag("notes_back_button")
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver", modifier = Modifier.size(20.dp))
            }
        }
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "Solo notas",
                style = MaterialTheme.typography.labelSmall,
                color = NexoOrange
            )
        }
    }
}

@Composable
private fun NotesBarActionPill(
    isGridView: Boolean,
    showSearchBar: Boolean,
    sortMenuExpanded: Boolean,
    currentSortOrder: NoteSortOrder,
    onToggleSearch: () -> Unit,
    onToggleGridView: () -> Unit,
    onOpenSortMenu: () -> Unit,
    onDismissSortMenu: () -> Unit,
    onSortChange: (NoteSortOrder) -> Unit,
    onManageLabels: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 1.dp
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
        ) {
            IconButton(onClick = onManageLabels, modifier = Modifier.size(38.dp)) {
                Icon(Icons.AutoMirrored.Filled.Label, "Etiquetas", modifier = Modifier.size(20.dp))
            }
            IconButton(onClick = onToggleGridView, modifier = Modifier.size(38.dp)) {
                Icon(
                    imageVector = if (isGridView) Icons.AutoMirrored.Filled.ViewList else Icons.Filled.GridView,
                    contentDescription = "Cambiar vista cuadrícula/lista",
                    modifier = Modifier.size(20.dp)
                )
            }
            Box {
                IconButton(onClick = onOpenSortMenu, modifier = Modifier.size(38.dp)) {
                    Icon(Icons.AutoMirrored.Filled.Sort, "Ordenar notas", modifier = Modifier.size(20.dp))
                }
                DropdownMenu(expanded = sortMenuExpanded, onDismissRequest = onDismissSortMenu) {
                    NoteSortOrder.entries.forEach { order ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = order.spanishLabel,
                                    fontWeight = if (currentSortOrder == order) FontWeight.Bold else FontWeight.Normal,
                                    color = if (currentSortOrder == order) NexoOrange else MaterialTheme.colorScheme.onSurface
                                )
                            },
                            onClick = {
                                onDismissSortMenu()
                                onSortChange(order)
                            }
                        )
                    }
                }
            }
            IconButton(onClick = onToggleSearch, modifier = Modifier.size(38.dp)) {
                Icon(
                    imageVector = if (showSearchBar) Icons.Filled.Close else Icons.Filled.Search,
                    contentDescription = "Buscar notas",
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
fun NotesSearchBar(
    query: String,
    visible: Boolean,
    onQueryChange: (String) -> Unit
) {
    AnimatedVisibility(visible = visible) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            placeholder = { Text("Buscar por título o contenido de la nota…") },
            leadingIcon = { Icon(Icons.Filled.Search, null) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(Icons.Filled.Close, "Limpiar búsqueda")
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
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .testTag("notes_search_input")
        )
    }
}

@Composable
fun NotesSectionAndLabelStrip(
    activeSection: NoteSection,
    activeLabelId: String?,
    allCount: Int,
    archivedCount: Int,
    trashedCount: Int,
    labels: List<NoteLabel>,
    onSelectSection: (NoteSection) -> Unit,
    onToggleLabelFilter: (String) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        SectionChip(
            label = "Notas ($allCount)",
            icon = Icons.AutoMirrored.Filled.Notes,
            selected = activeSection == NoteSection.ACTIVE && activeLabelId == null,
            onClick = { onSelectSection(NoteSection.ACTIVE) }
        )
        SectionChip(
            label = "Archivadas ($archivedCount)",
            icon = Icons.Filled.Archive,
            selected = activeSection == NoteSection.ARCHIVED,
            onClick = { onSelectSection(NoteSection.ARCHIVED) }
        )
        SectionChip(
            label = if (trashedCount > 0) "Papelera ($trashedCount)" else "Papelera",
            icon = Icons.Filled.Delete,
            selected = activeSection == NoteSection.TRASH,
            onClick = { onSelectSection(NoteSection.TRASH) }
        )
        labels.forEach { label ->
            FilterChip(
                selected = activeLabelId == label.id,
                onClick = { onToggleLabelFilter(label.id) },
                leadingIcon = { Icon(Icons.AutoMirrored.Filled.Label, null, modifier = Modifier.size(16.dp)) },
                label = { Text(label.name) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = NexoOrange.copy(alpha = 0.16f),
                    selectedLabelColor = NexoOrange
                )
            )
        }
    }
}

@Composable
private fun SectionChip(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        leadingIcon = { Icon(icon, null, modifier = Modifier.size(16.dp)) },
        label = { Text(label) },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = NexoOrange.copy(alpha = 0.16f),
            selectedLabelColor = NexoOrange,
            selectedLeadingIconColor = NexoOrange
        )
    )
}

@Composable
fun NotesFolderBreadcrumbRow(
    breadcrumb: List<NoteFolder>,
    onSelectFolder: (String?) -> Unit,
    onCreateFolderClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        BreadcrumbScrollChain(
            breadcrumb = breadcrumb,
            onSelectFolder = onSelectFolder,
            modifier = Modifier.weight(1f)
        )
        Surface(
            onClick = onCreateFolderClick,
            shape = RoundedCornerShape(10.dp),
            color = NexoOrange.copy(alpha = 0.12f),
            modifier = Modifier.testTag("notes_new_folder_btn")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(Icons.Filled.CreateNewFolder, null, tint = NexoOrange, modifier = Modifier.size(16.dp))
                Text("Carpeta", style = MaterialTheme.typography.labelMedium, color = NexoOrange)
            }
        }
    }
}

@Composable
private fun BreadcrumbScrollChain(
    breadcrumb: List<NoteFolder>,
    onSelectFolder: (String?) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.horizontalScroll(rememberScrollState()),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BreadcrumbItem(
            label = "Raíz",
            isRoot = true,
            isActive = breadcrumb.isEmpty(),
            onClick = { onSelectFolder(null) }
        )
        breadcrumb.forEachIndexed { idx, folder ->
            Icon(
                Icons.Filled.ChevronRight,
                null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
            BreadcrumbItem(
                label = folder.name,
                isRoot = false,
                isActive = idx == breadcrumb.lastIndex,
                onClick = { onSelectFolder(folder.id) }
            )
        }
    }
}

@Composable
private fun BreadcrumbItem(
    label: String,
    isRoot: Boolean,
    isActive: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        color = if (isActive) MaterialTheme.colorScheme.surfaceContainerHigh else Color.Transparent
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (isRoot) {
                Icon(
                    Icons.Filled.Home,
                    null,
                    tint = if (isActive) NexoOrange else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(15.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal,
                color = if (isActive) NexoOrange else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun FixedArchivedNoteFolderCard(
    archivedCount: Int,
    onOpen: () -> Unit
) {
    Surface(
        onClick = onOpen,
        shape = RoundedCornerShape(12.dp),
        color = NexoOrange.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, NexoOrange.copy(alpha = 0.35f)),
        modifier = Modifier
            .width(172.dp)
            .testTag("fixed_archived_folder_card")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Filled.Archive, null, tint = NexoOrange, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = NotesDomainRules.ARCHIVED_FOLDER_LABEL,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (archivedCount == 1) "Carpeta fija • 1 nota" else "Carpeta fija • $archivedCount notas",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun CreateNoteFolderTile(
    label: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.testTag("notes_carousel_new_folder_tile")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(Icons.Filled.CreateNewFolder, null, tint = NexoOrange, modifier = Modifier.size(20.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = NexoOrange,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
fun NoteFolderCard(
    folder: NoteFolder,
    notesCount: Int,
    onOpen: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }

    Surface(
        onClick = onOpen,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.width(164.dp)
    ) {
        Row(
            modifier = Modifier.padding(start = 10.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Filled.Folder, null, tint = NexoOrange, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = folder.name,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (notesCount == 1) "1 nota" else "$notesCount notas",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            NoteFolderOverflowBox(
                expanded = menuOpen,
                onOpen = { menuOpen = true },
                onDismiss = { menuOpen = false },
                onRename = onRename,
                onDelete = onDelete
            )
        }
    }
}

@Composable
private fun NoteFolderOverflowBox(
    expanded: Boolean,
    onOpen: () -> Unit,
    onDismiss: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit
) {
    Box {
        IconButton(onClick = onOpen, modifier = Modifier.size(28.dp)) {
            Icon(Icons.Filled.MoreVert, "Opciones de carpeta", modifier = Modifier.size(16.dp))
        }
        DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
            DropdownMenuItem(
                text = { Text("Renombrar") },
                leadingIcon = { Icon(Icons.Filled.DriveFileRenameOutline, null) },
                onClick = { onDismiss(); onRename() }
            )
            DropdownMenuItem(
                text = { Text("Eliminar carpeta", color = MaterialTheme.colorScheme.error) },
                leadingIcon = { Icon(Icons.Filled.Delete, null, tint = MaterialTheme.colorScheme.error) },
                onClick = { onDismiss(); onDelete() }
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NoteGridCard(
    note: Note,
    labelsById: Map<String, NoteLabel>,
    folders: List<NoteFolder>,
    isDarkTheme: Boolean,
    showReorderButtons: Boolean,
    onClick: () -> Unit,
    onTogglePin: () -> Unit,
    onChangeColor: () -> Unit,
    onEditLabels: () -> Unit,
    onMoveToFolder: () -> Unit,
    onToggleArchive: () -> Unit,
    onDuplicate: () -> Unit,
    onShare: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onTrashOrDelete: () -> Unit,
    onRestore: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    var menuOpen by remember { mutableStateOf(false) }
    val bgColor = Color(note.color.backgroundColorLong(isDarkTheme))
    val borderColor = if (note.color == NoteColor.DEFAULT) {
        MaterialTheme.colorScheme.outlineVariant
    } else {
        bgColor.copy(alpha = 0.85f)
    }

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = bgColor),
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = onClick,
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    menuOpen = true
                }
            )
            .testTag("note_card_${note.id}")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            NoteAttachmentThumbnail(attachmentPath = note.attachmentPath, modifier = Modifier.height(104.dp))
            NoteCardTextBody(
                note = note,
                labelsById = labelsById,
                folders = folders,
                showReorderButtons = showReorderButtons,
                isDarkTheme = isDarkTheme,
                onTogglePin = onTogglePin,
                onMoveUp = onMoveUp,
                onMoveDown = onMoveDown,
                onOpenMenu = { menuOpen = true }
            )
            Box(modifier = Modifier.size(0.dp)) {
                NoteContextMenu(
                    expanded = menuOpen,
                    note = note,
                    onDismiss = { menuOpen = false },
                    onTogglePin = onTogglePin,
                    onChangeColor = onChangeColor,
                    onEditLabels = onEditLabels,
                    onMoveToFolder = onMoveToFolder,
                    onToggleArchive = onToggleArchive,
                    onDuplicate = onDuplicate,
                    onShare = onShare,
                    onMoveUp = onMoveUp,
                    onMoveDown = onMoveDown,
                    onTrashOrDelete = onTrashOrDelete,
                    onRestore = onRestore
                )
            }
        }
    }
}

@Composable
private fun NoteAttachmentThumbnail(
    attachmentPath: String?,
    modifier: Modifier = Modifier
) {
    if (attachmentPath.isNullOrBlank()) return
    val bmp by produceState<Bitmap?>(initialValue = null, attachmentPath) {
        value = withContext(Dispatchers.IO) {
            val file = File(attachmentPath)
            if (!file.exists()) return@withContext null
            val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
            runCatching { BitmapFactory.decodeFile(file.absolutePath, opts) }.getOrNull()
        }
    }
    val ready = bmp ?: return
    if (ready.isRecycled) return
    Image(
        bitmap = ready.asImageBitmap(),
        contentDescription = "Adjunto de nota",
        contentScale = ContentScale.Crop,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp))
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NoteCardTextBody(
    note: Note,
    labelsById: Map<String, NoteLabel>,
    folders: List<NoteFolder>,
    showReorderButtons: Boolean,
    isDarkTheme: Boolean,
    onTogglePin: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onOpenMenu: () -> Unit
) {
    val primaryInk = if (note.color != NoteColor.DEFAULT && !isDarkTheme) Color(0xFF171C24) else MaterialTheme.colorScheme.onSurface
    val mutedInk = if (note.color != NoteColor.DEFAULT && !isDarkTheme) Color(0xFF334155) else MaterialTheme.colorScheme.onSurfaceVariant

    Column(
        modifier = Modifier.padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = note.effectiveTitle(),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = primaryInk,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (note.isPinned) {
                Icon(
                    imageVector = Icons.Filled.PushPin,
                    contentDescription = "Anclada",
                    tint = NexoOrange,
                    modifier = Modifier
                        .size(16.dp)
                        .clickable(onClick = onTogglePin)
                )
            }
        }

        val preview = note.previewText()
        if (preview.isNotBlank()) {
            Text(
                text = preview,
                style = MaterialTheme.typography.bodySmall,
                color = mutedInk,
                maxLines = 5,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (note.labelIds.isNotEmpty() || note.folderId != null) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                note.folderId?.let { fid ->
                    val folderName = NotesDomainRules.formatFolderPath(fid, folders)
                    NoteMetaPill(text = folderName, ink = mutedInk)
                }
                note.labelIds.take(3).forEach { lid ->
                    labelsById[lid]?.let { lbl ->
                        NoteMetaPill(text = lbl.name, ink = primaryInk)
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = EsFormat.formatShortDateTwoDigitYear(note.updatedAt),
                style = MaterialTheme.typography.labelSmall,
                color = mutedInk
            )
            if (showReorderButtons) {
                NoteQuickReorderRow(onMoveUp = onMoveUp, onMoveDown = onMoveDown, ink = mutedInk)
            } else {
                IconButton(onClick = onOpenMenu, modifier = Modifier.size(22.dp)) {
                    Icon(Icons.Filled.MoreVert, "Opciones", tint = mutedInk, modifier = Modifier.size(15.dp))
                }
            }
        }
    }
}

@Composable
private fun NoteMetaPill(text: String, ink: Color) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = ink.copy(alpha = 0.12f)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@Composable
private fun NoteQuickReorderRow(onMoveUp: () -> Unit, onMoveDown: () -> Unit, ink: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onMoveUp, modifier = Modifier.size(24.dp)) {
            Icon(Icons.Filled.ArrowUpward, "Subir", tint = ink, modifier = Modifier.size(14.dp))
        }
        IconButton(onClick = onMoveDown, modifier = Modifier.size(24.dp)) {
            Icon(Icons.Filled.ArrowDownward, "Bajar", tint = ink, modifier = Modifier.size(14.dp))
        }
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun NoteListRow(
    note: Note,
    labelsById: Map<String, NoteLabel>,
    folders: List<NoteFolder>,
    isDarkTheme: Boolean,
    showReorderButtons: Boolean,
    onClick: () -> Unit,
    onTogglePin: () -> Unit,
    onChangeColor: () -> Unit,
    onEditLabels: () -> Unit,
    onMoveToFolder: () -> Unit,
    onToggleArchive: () -> Unit,
    onDuplicate: () -> Unit,
    onShare: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onTrashOrDelete: () -> Unit,
    onRestore: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    var menuOpen by remember { mutableStateOf(false) }
    val bgColor = Color(note.color.backgroundColorLong(isDarkTheme))
    val primaryInk = if (note.color != NoteColor.DEFAULT && !isDarkTheme) Color(0xFF171C24) else MaterialTheme.colorScheme.onSurface
    val mutedInk = if (note.color != NoteColor.DEFAULT && !isDarkTheme) Color(0xFF334155) else MaterialTheme.colorScheme.onSurfaceVariant

    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = bgColor),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = onClick,
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    menuOpen = true
                }
            )
            .testTag("note_row_${note.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (showReorderButtons) {
                Icon(Icons.Filled.DragHandle, null, tint = mutedInk, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = note.effectiveTitle(),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = primaryInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val preview = note.previewText()
                if (preview.isNotBlank()) {
                    Text(
                        text = preview,
                        style = MaterialTheme.typography.bodySmall,
                        color = mutedInk,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (note.labelIds.isNotEmpty() || note.folderId != null) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        note.folderId?.let { fid ->
                            NoteMetaPill(text = NotesDomainRules.formatFolderPath(fid, folders), ink = mutedInk)
                        }
                        note.labelIds.take(4).forEach { lid ->
                            labelsById[lid]?.let { NoteMetaPill(text = it.name, ink = primaryInk) }
                        }
                    }
                }
                Text(
                    text = EsFormat.formatShortDateTime(note.updatedAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = mutedInk
                )
            }
            IconButton(onClick = onTogglePin) {
                Icon(
                    imageVector = Icons.Filled.PushPin,
                    contentDescription = if (note.isPinned) "Desanclar" else "Anclar",
                    tint = if (note.isPinned) NexoOrange else mutedInk.copy(alpha = 0.55f),
                    modifier = Modifier.size(18.dp)
                )
            }
            if (showReorderButtons) {
                NoteQuickReorderRow(onMoveUp = onMoveUp, onMoveDown = onMoveDown, ink = mutedInk)
            }
            Box {
                IconButton(onClick = { menuOpen = true }) {
                    Icon(Icons.Filled.MoreVert, "Más opciones", tint = mutedInk)
                }
                NoteContextMenu(
                    expanded = menuOpen,
                    note = note,
                    onDismiss = { menuOpen = false },
                    onTogglePin = onTogglePin,
                    onChangeColor = onChangeColor,
                    onEditLabels = onEditLabels,
                    onMoveToFolder = onMoveToFolder,
                    onToggleArchive = onToggleArchive,
                    onDuplicate = onDuplicate,
                    onShare = onShare,
                    onMoveUp = onMoveUp,
                    onMoveDown = onMoveDown,
                    onTrashOrDelete = onTrashOrDelete,
                    onRestore = onRestore
                )
            }
        }
    }
}

@Composable
private fun NoteContextMenu(
    expanded: Boolean,
    note: Note,
    onDismiss: () -> Unit,
    onTogglePin: () -> Unit,
    onChangeColor: () -> Unit,
    onEditLabels: () -> Unit,
    onMoveToFolder: () -> Unit,
    onToggleArchive: () -> Unit,
    onDuplicate: () -> Unit,
    onShare: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onTrashOrDelete: () -> Unit,
    onRestore: () -> Unit
) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        if (note.isTrashed) {
            DropdownMenuItem(
                text = { Text("Restaurar nota", fontWeight = FontWeight.SemiBold, color = NexoOrange) },
                leadingIcon = { Icon(Icons.Filled.RestoreFromTrash, null, tint = NexoOrange) },
                onClick = { onDismiss(); onRestore() }
            )
            DropdownMenuItem(
                text = { Text("Eliminar definitivamente", color = MaterialTheme.colorScheme.error) },
                leadingIcon = { Icon(Icons.Filled.DeleteForever, null, tint = MaterialTheme.colorScheme.error) },
                onClick = { onDismiss(); onTrashOrDelete() }
            )
            return@DropdownMenu
        }

        DropdownMenuItem(
            text = { Text(if (note.isPinned) "Desanclar" else "Anclar arriba", color = NexoOrange) },
            leadingIcon = { Icon(Icons.Filled.PushPin, null, tint = NexoOrange) },
            onClick = { onDismiss(); onTogglePin() }
        )
        DropdownMenuItem(
            text = { Text("Color") },
            leadingIcon = { Icon(Icons.Filled.Palette, null) },
            onClick = { onDismiss(); onChangeColor() }
        )
        DropdownMenuItem(
            text = { Text("Etiquetas") },
            leadingIcon = { Icon(Icons.AutoMirrored.Filled.Label, null) },
            onClick = { onDismiss(); onEditLabels() }
        )
        DropdownMenuItem(
            text = { Text("Mover a carpeta…") },
            leadingIcon = { Icon(Icons.AutoMirrored.Filled.DriveFileMove, null) },
            onClick = { onDismiss(); onMoveToFolder() }
        )
        DropdownMenuItem(
            text = { Text(if (note.isArchived) "Sacar de Archivadas" else "Archivar") },
            leadingIcon = { Icon(if (note.isArchived) Icons.Filled.Unarchive else Icons.Filled.Archive, null) },
            onClick = { onDismiss(); onToggleArchive() }
        )
        DropdownMenuItem(
            text = { Text("Duplicar") },
            leadingIcon = { Icon(Icons.Filled.ContentCopy, null) },
            onClick = { onDismiss(); onDuplicate() }
        )
        DropdownMenuItem(
            text = { Text("Compartir") },
            leadingIcon = { Icon(Icons.Filled.Share, null) },
            onClick = { onDismiss(); onShare() }
        )
        HorizontalDivider()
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
            text = { Text("Eliminar", color = MaterialTheme.colorScheme.error) },
            leadingIcon = { Icon(Icons.Filled.Delete, null, tint = MaterialTheme.colorScheme.error) },
            onClick = { onDismiss(); onTrashOrDelete() }
        )
    }
}

@Composable
fun NotesFabSpeedDial(
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    onSelectCreateType: (NoteType) -> Unit
) {
    Column(
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        AnimatedVisibility(
            visible = expanded,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            NotesFabMenuItems(onSelectCreateType = onSelectCreateType)
        }
        FloatingActionButton(
            onClick = onToggleExpanded,
            containerColor = NexoOrange,
            contentColor = Color.White,
            modifier = Modifier.testTag("notes_main_fab")
        ) {
            Icon(
                imageVector = if (expanded) Icons.Filled.Close else Icons.Filled.Add,
                contentDescription = if (expanded) "Cerrar opciones de nota" else "Nueva nota"
            )
        }
    }
}

@Composable
private fun NotesFabMenuItems(onSelectCreateType: (NoteType) -> Unit) {
    Column(
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        NoteFabOption("Nota de texto", Icons.AutoMirrored.Filled.Notes) { onSelectCreateType(NoteType.TEXT) }
        NoteFabOption("Lista", Icons.Filled.CheckBox) { onSelectCreateType(NoteType.CHECKLIST) }
        NoteFabOption("Dibujo", Icons.Filled.Brush) { onSelectCreateType(NoteType.DRAWING) }
        NoteFabOption("Imagen", Icons.Filled.Image) { onSelectCreateType(NoteType.IMAGE) }
        NoteFabOption("Nota de voz", Icons.Filled.Mic) { onSelectCreateType(NoteType.VOICE) }
    }
}

@Composable
private fun NoteFabOption(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shadowElevation = 2.dp
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
            )
        }
        SmallFloatingActionButton(
            onClick = onClick,
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
            contentColor = NexoOrange
        ) {
            Icon(icon, label)
        }
    }
}
