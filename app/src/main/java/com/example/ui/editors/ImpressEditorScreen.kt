package com.example.ui.editors

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.FormatAlignLeft
import androidx.compose.material.icons.automirrored.filled.FormatAlignRight
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.automirrored.filled.NoteAdd
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddBox
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Animation
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.Circle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FlipToBack
import androidx.compose.material.icons.filled.FlipToFront
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.FormatAlignCenter
import androidx.compose.material.icons.filled.FormatBold
import androidx.compose.material.icons.filled.FormatColorText
import androidx.compose.material.icons.filled.FormatItalic
import androidx.compose.material.icons.filled.FormatUnderlined
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.DocumentEntity
import com.example.engine.AiGeneratedSlideDraft
import com.example.model.DocumentFormat
import com.example.model.ImpressPresentation
import com.example.model.OfficeModule
import com.example.model.SlideElement
import com.example.model.SlideElementKind
import com.example.model.SlideItem
import com.example.model.SlideLayoutType
import com.example.model.SlideThemePalette
import com.example.model.SlideTransitionType
import com.example.model.TextAlignOption
import com.example.ui.components.FocalZoomMath
import com.example.ui.components.ImpressAiAssistantDialog
import com.example.ui.components.NexoDeskNotebookHeader
import com.example.ui.components.NotebookbarRibbon
import com.example.ui.components.OfficeColorToolbarButton
import com.example.ui.components.OfficeSidebarPanel
import com.example.ui.components.OfficeStatusBarWithZoom
import com.example.ui.components.OfficeToolbarButton
import com.example.ui.components.RibbonActionButton
import com.example.ui.components.RibbonGroup
import com.example.ui.components.RibbonPillButton
import com.example.ui.components.SidebarSectionHeader
import com.example.ui.components.ZoomPercentageIndicatorOverlay
import com.example.ui.components.commitFocalScroll
import com.example.ui.components.detectTwoFingerPinchZoom
import com.example.ui.components.parseHexColor
import com.example.ui.components.rememberFocalPinchZoomState
import com.example.ui.components.visualZoomLayout
import com.example.ui.theme.CanvasBackdropDark
import com.example.ui.theme.CanvasBackdropLight
import com.example.ui.theme.ImpressAmber
import com.example.ui.theme.officeFontFamilyByName
import kotlinx.coroutines.delay
import java.util.UUID
import kotlin.math.abs

private val IMPRESS_TABS = listOf("Archivo", "Inicio", "Insertar", "Diapositiva")

private data class ImpressZoomCommit(
    val targetScrollX: Int,
    val targetScrollY: Int
)
private val IMPRESS_FONTS = listOf(
    "Roboto", "Arial", "Times New Roman", "Open Sans", "Calibri", "Verdana", "Georgia", "Courier New",
    "Inter", "Liberation Serif", "JetBrains Mono"
)
private val IMPRESS_TEXT_COLORS = listOf(
    "#1A2230", "#D24726", "#0066CC", "#107C41", "#FFFFFF", "#6D28D9", "#4B5563"
)

@Composable
fun ImpressEditorScreen(
    entity: DocumentEntity,
    presentation: ImpressPresentation,
    hasUnsavedChanges: Boolean,
    canUndo: Boolean,
    canRedo: Boolean,
    isDarkTheme: Boolean,
    zoomPercent: Float = 100f,
    onZoomChange: (Float) -> Unit = {},
    openMenuIndex: Int? = null,
    onToggleMenu: (Int) -> Unit = {},
    onCloseMenu: () -> Unit = {},
    onBack: () -> Unit,
    onSwitchModule: (OfficeModule) -> Unit,
    onTitleChange: (String) -> Unit,
    onNewDocument: (OfficeModule) -> Unit,
    onOpenFromDevice: () -> Unit,
    onToggleTheme: () -> Unit = {},
    recentDocuments: List<com.example.data.RecentDocumentEntry> = emptyList(),
    onSelectRecent: (com.example.data.RecentDocumentEntry) -> Unit = {},
    onUpdatePresentation: (ImpressPresentation) -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onSave: () -> Unit,
    onExportFile: () -> Unit,
    onExportPdf: () -> Unit,
    onShare: () -> Unit,
    onMessage: (String) -> Unit = {}
) {
    var sidebarOpen by remember { mutableStateOf(false) }
    var notesExpanded by remember { mutableStateOf(true) }
    var isSlideshowActive by remember { mutableStateOf(false) }
    val pinchZoomState = rememberFocalPinchZoomState(zoomPercent, minZoom = 50f, maxZoom = 300f)
    var isPinchingZoom by remember { mutableStateOf(false) }
    var showZoomHud by remember { mutableStateOf(false) }
    val displayZoomPercent = pinchZoomState.displayZoomPercent
    val latestSettledZoom by rememberUpdatedState(pinchZoomState.settledZoomPercent)

    LaunchedEffect(displayZoomPercent, isPinchingZoom) {
        if (isPinchingZoom) {
            showZoomHud = true
        } else if (showZoomHud) {
            delay(1200)
            showZoomHud = false
        }
    }

    var activeSlideIdx by remember(presentation.slides.size) {
        mutableIntStateOf(0.coerceAtMost((presentation.slides.size - 1).coerceAtLeast(0)))
    }
    val safeSlideIdx = activeSlideIdx.coerceIn(0, (presentation.slides.size - 1).coerceAtLeast(0))
    val activeSlide = presentation.slides.getOrNull(safeSlideIdx)
        ?: SlideItem(elements = listOf(SlideElement(kind = SlideElementKind.TITLE, text = "Nueva diapositiva")))

    var selectedElementId by remember(activeSlide.id) {
        mutableStateOf(activeSlide.elements.firstOrNull()?.id)
    }
    val activeElement = activeSlide.elements.firstOrNull { it.id == selectedElementId }
        ?: activeSlide.elements.firstOrNull()

    var showFontDropdown by remember { mutableStateOf(false) }
    var showTextColorDropdown by remember { mutableStateOf(false) }
    var showLayoutDialog by remember { mutableStateOf(false) }
    var showThemeDialog by remember { mutableStateOf(false) }
    var showAiSlidesDialog by remember { mutableStateOf(false) }

    BackHandler {
        when {
            isSlideshowActive -> isSlideshowActive = false
            openMenuIndex != null -> onCloseMenu()
            else -> onBack()
        }
    }

    fun updateActiveSlide(transform: (SlideItem) -> SlideItem) {
        val updated = presentation.slides.mapIndexed { idx, slide ->
            if (idx == safeSlideIdx) transform(slide) else slide
        }
        onUpdatePresentation(presentation.copy(slides = updated))
    }

    fun updateActiveElement(transform: (SlideElement) -> SlideElement) {
        val targetId = activeElement?.id ?: return
        updateActiveSlide { slide ->
            slide.copy(elements = slide.elements.map { el -> if (el.id == targetId) transform(el) else el })
        }
    }

    fun addElement(element: SlideElement) {
        selectedElementId = element.id
        updateActiveSlide { slide -> slide.copy(elements = slide.elements + element) }
    }

    fun addSlide(layout: SlideLayoutType = SlideLayoutType.TITLE_AND_CONTENT) {
        val elements = createDefaultElementsForLayout(layout, presentation.slides.size + 1)
        val newSlide = SlideItem(
            layout = layout,
            transition = activeSlide.transition,
            elements = elements,
            speakerNotes = ""
        )
        val mutable = presentation.slides.toMutableList()
        val insertPos = (safeSlideIdx + 1).coerceAtMost(mutable.size)
        mutable.add(insertPos, newSlide)
        activeSlideIdx = insertPos
        selectedElementId = elements.firstOrNull()?.id
        onUpdatePresentation(presentation.copy(slides = mutable))
    }

    fun appendAiGeneratedSlides(drafts: List<AiGeneratedSlideDraft>) {
        if (drafts.isEmpty()) return
        val newSlides = drafts.map { draft ->
            val bulletText = draft.body.lines()
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .joinToString("\n") { line ->
                    if (line.startsWith("•")) line else "• $line"
                }
            SlideItem(
                layout = SlideLayoutType.TITLE_AND_CONTENT,
                transition = activeSlide.transition,
                elements = listOf(
                    SlideElement(kind = SlideElementKind.TITLE, text = draft.title),
                    SlideElement(kind = SlideElementKind.BULLETS, text = bulletText)
                ),
                speakerNotes = draft.notes
            )
        }
        val firstNewIndex = presentation.slides.size
        onUpdatePresentation(presentation.copy(slides = presentation.slides + newSlides))
        activeSlideIdx = firstNewIndex
        selectedElementId = newSlides.firstOrNull()?.elements?.firstOrNull()?.id
        onMessage("${newSlides.size} diapositiva(s) generada(s) con IA")
    }

    fun duplicateCurrentSlide() {
        val copy = activeSlide.copy(
            id = UUID.randomUUID().toString(),
            elements = activeSlide.elements.map { it.copy(id = UUID.randomUUID().toString()) }
        )
        val mutable = presentation.slides.toMutableList()
        mutable.add(safeSlideIdx + 1, copy)
        activeSlideIdx = safeSlideIdx + 1
        onUpdatePresentation(presentation.copy(slides = mutable))
    }

    fun deleteCurrentSlide() {
        if (presentation.slides.size <= 1) return
        val remaining = presentation.slides.filterIndexed { i, _ -> i != safeSlideIdx }
        activeSlideIdx = (safeSlideIdx - 1).coerceAtLeast(0)
        onUpdatePresentation(presentation.copy(slides = remaining))
    }

    fun moveSlide(fromIndex: Int, toIndex: Int) {
        if (toIndex !in presentation.slides.indices || fromIndex == toIndex) return
        val mutable = presentation.slides.toMutableList()
        val item = mutable.removeAt(fromIndex)
        mutable.add(toIndex, item)
        activeSlideIdx = toIndex
        onUpdatePresentation(presentation.copy(slides = mutable))
    }

    fun reorderElementZ(bringToFront: Boolean) {
        val targetId = activeElement?.id ?: return
        updateActiveSlide { slide ->
            val idx = slide.elements.indexOfFirst { it.id == targetId }
            if (idx < 0) return@updateActiveSlide slide
            val mutable = slide.elements.toMutableList()
            val item = mutable.removeAt(idx)
            if (bringToFront) mutable.add(item) else mutable.add(0, item)
            slide.copy(elements = mutable)
        }
    }

    if (isSlideshowActive) {
        PresentationSlideshowOverlay(
            presentation = presentation,
            initialIndex = safeSlideIdx,
            onExit = { isSlideshowActive = false }
        )
        return
    }

    val backdropColor = if (isDarkTheme) CanvasBackdropDark else CanvasBackdropLight
    val zoomScale = pinchZoomState.settledZoomPercent / 100f

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(backdropColor)
    ) {
        // 1. Barra superior global
        NexoDeskNotebookHeader(
            activeModule = OfficeModule.IMPRESS,
            documentTitle = presentation.title,
            formatExtension = entity.formatExtension,
            hasUnsavedChanges = hasUnsavedChanges,
            canUndo = canUndo,
            canRedo = canRedo,
            sidebarOpen = sidebarOpen,
            isDarkTheme = isDarkTheme,
            onBackToBrowser = onBack,
            onSwitchModule = onSwitchModule,
            onTitleChange = onTitleChange,
            onSave = onSave,
            onUndo = onUndo,
            onRedo = onRedo,
            onToggleSidebar = { sidebarOpen = !sidebarOpen },
            onToggleTheme = onToggleTheme,
            recentDocuments = recentDocuments,
            currentDocumentId = entity.id.toString(),
            onSelectRecent = onSelectRecent
        )

        // 2. Barra Notebookbar (Ribbon) de Impress
        NotebookbarRibbon(
            tabs = IMPRESS_TABS,
            selectedTabIndex = openMenuIndex,
            accentColor = ImpressAmber,
            onSelectTab = onToggleMenu
        ) {
            when (openMenuIndex) {
                0 -> { // ARCHIVO (4 botones en Presentación + 2 en Proyectar y Exportar)
                    RibbonGroup("Presentación") {
                        RibbonActionButton(
                            icon = Icons.AutoMirrored.Filled.NoteAdd,
                            label = "Nuevo",
                            accentColor = ImpressAmber,
                            onClick = { onNewDocument(OfficeModule.IMPRESS) }
                        )
                        RibbonActionButton(
                            icon = Icons.Filled.FolderOpen,
                            label = "Abrir",
                            accentColor = ImpressAmber,
                            onClick = { onOpenFromDevice() }
                        )
                        RibbonActionButton(
                            icon = Icons.Filled.Save,
                            label = "Guardar",
                            accentColor = ImpressAmber,
                            active = hasUnsavedChanges,
                            onClick = { onSave() }
                        )
                        RibbonActionButton(
                            icon = Icons.Filled.SaveAlt,
                            label = "Guardar como",
                            accentColor = ImpressAmber,
                            testTag = "impress_ribbon_save_as",
                            onClick = { onExportFile() }
                        )
                    }
                    RibbonGroup("Proyectar y Exportar", showEndDivider = false) {
                        RibbonActionButton(
                            icon = Icons.Filled.PlayArrow,
                            label = "Presentar",
                            accentColor = ImpressAmber,
                            active = true,
                            testTag = "impress_start_slideshow_btn",
                            onClick = { isSlideshowActive = true }
                        )
                        RibbonActionButton(
                            icon = Icons.Filled.PictureAsPdf,
                            label = "PDF",
                            accentColor = ImpressAmber,
                            onClick = { onExportPdf() }
                        )
                    }
                }

                1 -> { // INICIO
                    RibbonGroup("Diapositivas") {
                        RibbonActionButton(
                            icon = Icons.Filled.AddBox,
                            label = "Nueva",
                            accentColor = ImpressAmber,
                            testTag = "impress_new_slide_btn",
                            onClick = { addSlide() }
                        )
                        RibbonActionButton(
                            icon = Icons.Filled.Dashboard,
                            label = "Diseño",
                            accentColor = ImpressAmber,
                            onClick = { showLayoutDialog = true }
                        )
                        RibbonActionButton(
                            icon = Icons.Filled.AutoAwesome,
                            label = "IA Slides",
                            accentColor = ImpressAmber,
                            testTag = "impress_ai_slides_btn",
                            onClick = { showAiSlidesDialog = true }
                        )
                    }

                    RibbonGroup("Fuente y Párrafo") {
                        Box {
                            RibbonPillButton(
                                label = (activeElement?.fontFamilyName ?: "Roboto").take(9),
                                accentColor = ImpressAmber,
                                onClick = { showFontDropdown = true }
                            )
                            DropdownMenu(expanded = showFontDropdown, onDismissRequest = { showFontDropdown = false }) {
                                IMPRESS_FONTS.forEach { font ->
                                    DropdownMenuItem(
                                        text = { Text(font, fontFamily = officeFontFamilyByName(font)) },
                                        onClick = {
                                            showFontDropdown = false
                                            updateActiveElement { it.copy(fontFamilyName = font) }
                                        }
                                    )
                                }
                            }
                        }
                        OfficeToolbarButton(
                            icon = Icons.Filled.Remove,
                            contentDescription = "Reducir texto",
                            accentColor = ImpressAmber,
                            onClick = { updateActiveElement { it.copy(fontSizeSp = (it.fontSizeSp - 2f).coerceAtLeast(10f)) } }
                        )
                        OfficeToolbarButton(
                            icon = Icons.Filled.Add,
                            contentDescription = "Aumentar texto",
                            accentColor = ImpressAmber,
                            onClick = { updateActiveElement { it.copy(fontSizeSp = (it.fontSizeSp + 2f).coerceAtMost(36f)) } }
                        )
                        OfficeToolbarButton(
                            icon = Icons.Filled.FormatBold,
                            contentDescription = "Negrita",
                            accentColor = ImpressAmber,
                            active = activeElement?.bold == true,
                            onClick = { updateActiveElement { it.copy(bold = !it.bold) } }
                        )
                        OfficeToolbarButton(
                            icon = Icons.Filled.FormatItalic,
                            contentDescription = "Cursiva",
                            accentColor = ImpressAmber,
                            active = activeElement?.italic == true,
                            onClick = { updateActiveElement { it.copy(italic = !it.italic) } }
                        )
                        OfficeToolbarButton(
                            icon = Icons.Filled.FormatUnderlined,
                            contentDescription = "Subrayado",
                            accentColor = ImpressAmber,
                            active = activeElement?.underline == true,
                            onClick = { updateActiveElement { it.copy(underline = !it.underline) } }
                        )
                        Box {
                            OfficeColorToolbarButton(
                                icon = Icons.Filled.FormatColorText,
                                contentDescription = "Color",
                                indicatorColor = parseHexColor(
                                    activeElement?.textColorHex,
                                    parseHexColor(presentation.theme.titleColorHex, Color.Black)
                                ),
                                active = showTextColorDropdown,
                                accentColor = ImpressAmber,
                                onClick = { showTextColorDropdown = true }
                            )
                            DropdownMenu(expanded = showTextColorDropdown, onDismissRequest = { showTextColorDropdown = false }) {
                                Row(modifier = Modifier.padding(10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    IMPRESS_TEXT_COLORS.forEach { hex ->
                                        Box(
                                            modifier = Modifier
                                                .size(26.dp)
                                                .clip(CircleShape)
                                                .background(parseHexColor(hex, Color.Black))
                                                .border(1.dp, Color.Gray, CircleShape)
                                                .clickable {
                                                    showTextColorDropdown = false
                                                    updateActiveElement { it.copy(textColorHex = hex) }
                                                }
                                        )
                                    }
                                }
                            }
                        }
                        OfficeToolbarButton(
                            icon = Icons.AutoMirrored.Filled.FormatListBulleted,
                            contentDescription = "Viñetas",
                            accentColor = ImpressAmber,
                            active = activeElement?.kind == SlideElementKind.BULLETS,
                            onClick = {
                                updateActiveElement {
                                    it.copy(
                                        kind = if (it.kind == SlideElementKind.BULLETS) SlideElementKind.BODY else SlideElementKind.BULLETS
                                    )
                                }
                            }
                        )
                        OfficeToolbarButton(
                            icon = Icons.AutoMirrored.Filled.FormatAlignLeft,
                            contentDescription = "Izquierda",
                            accentColor = ImpressAmber,
                            active = activeElement?.align == TextAlignOption.LEFT,
                            onClick = { updateActiveElement { it.copy(align = TextAlignOption.LEFT) } }
                        )
                        OfficeToolbarButton(
                            icon = Icons.Filled.FormatAlignCenter,
                            contentDescription = "Centrar",
                            accentColor = ImpressAmber,
                            active = activeElement?.align == TextAlignOption.CENTER,
                            onClick = { updateActiveElement { it.copy(align = TextAlignOption.CENTER) } }
                        )
                        OfficeToolbarButton(
                            icon = Icons.AutoMirrored.Filled.FormatAlignRight,
                            contentDescription = "Derecha",
                            accentColor = ImpressAmber,
                            active = activeElement?.align == TextAlignOption.RIGHT,
                            onClick = { updateActiveElement { it.copy(align = TextAlignOption.RIGHT) } }
                        )
                    }

                    RibbonGroup("Formas básicas") {
                        RibbonActionButton(
                            icon = Icons.Filled.CheckBoxOutlineBlank,
                            label = "Rect.",
                            accentColor = ImpressAmber,
                            testTag = "impress_shape_rect",
                            onClick = {
                                addElement(
                                    SlideElement(
                                        kind = SlideElementKind.SHAPE_RECT,
                                        text = "Bloque destacado",
                                        align = TextAlignOption.CENTER
                                    )
                                )
                            }
                        )
                        RibbonActionButton(
                            icon = Icons.Filled.Circle,
                            label = "Círculo",
                            accentColor = ImpressAmber,
                            onClick = {
                                addElement(
                                    SlideElement(
                                        kind = SlideElementKind.SHAPE_CIRCLE,
                                        text = "KPI • 98 %",
                                        bold = true,
                                        align = TextAlignOption.CENTER
                                    )
                                )
                            }
                        )
                        RibbonActionButton(
                            icon = Icons.AutoMirrored.Filled.ArrowForward,
                            label = "Flecha",
                            accentColor = ImpressAmber,
                            onClick = {
                                addElement(
                                    SlideElement(
                                        kind = SlideElementKind.SHAPE_ARROW,
                                        text = "Siguiente etapa →",
                                        bold = true
                                    )
                                )
                            }
                        )
                        RibbonActionButton(
                            icon = Icons.Filled.TextFields,
                            label = "Texto",
                            accentColor = ImpressAmber,
                            onClick = {
                                addElement(SlideElement(kind = SlideElementKind.BODY, text = "Nuevo cuadro de texto"))
                            }
                        )
                    }

                    RibbonGroup("Organizar", showEndDivider = false) {
                        RibbonActionButton(
                            icon = Icons.Filled.FlipToFront,
                            label = "Al frente",
                            accentColor = ImpressAmber,
                            onClick = { reorderElementZ(bringToFront = true) }
                        )
                        RibbonActionButton(
                            icon = Icons.Filled.FlipToBack,
                            label = "Atrás",
                            accentColor = ImpressAmber,
                            onClick = { reorderElementZ(bringToFront = false) }
                        )
                    }
                }

                2 -> { // INSERTAR
                    RibbonGroup("Objetos") {
                        RibbonActionButton(
                            icon = Icons.Filled.AddPhotoAlternate,
                            label = "Imagen",
                            accentColor = ImpressAmber,
                            onClick = {
                                addElement(
                                    SlideElement(
                                        kind = SlideElementKind.MEDIA_CARD,
                                        text = "Imagen de diapositiva • Multimedia visual",
                                        align = TextAlignOption.CENTER
                                    )
                                )
                            }
                        )
                        RibbonActionButton(
                            icon = Icons.Filled.TextFields,
                            label = "Cuadro",
                            accentColor = ImpressAmber,
                            onClick = {
                                addElement(SlideElement(kind = SlideElementKind.BODY, text = "Texto editable"))
                            }
                        )
                        RibbonActionButton(
                            icon = Icons.Filled.TableChart,
                            label = "Tabla",
                            accentColor = ImpressAmber,
                            onClick = {
                                addElement(
                                    SlideElement(
                                        kind = SlideElementKind.CALLOUT,
                                        text = "Concepto | T1 | T2\nIngresos | 120k | 145k\nMargen | 24 % | 28 %"
                                    )
                                )
                            }
                        )
                    }
                    RibbonGroup("Medios y Notas", showEndDivider = false) {
                        RibbonActionButton(
                            icon = Icons.Filled.BarChart,
                            label = "Gráfico",
                            accentColor = ImpressAmber,
                            onClick = {
                                addElement(
                                    SlideElement(
                                        kind = SlideElementKind.MEDIA_CARD,
                                        text = "Gráfico de evolución anual (+28 % crecimiento)",
                                        bold = true,
                                        align = TextAlignOption.CENTER
                                    )
                                )
                            }
                        )
                        RibbonActionButton(
                            icon = Icons.Filled.Movie,
                            label = "Vídeo/Audio",
                            accentColor = ImpressAmber,
                            onClick = {
                                addElement(
                                    SlideElement(
                                        kind = SlideElementKind.MEDIA_CARD,
                                        text = "▶ Clip multimedia incrustado (Audio / Vídeo)",
                                        align = TextAlignOption.CENTER
                                    )
                                )
                            }
                        )
                        RibbonActionButton(
                            icon = Icons.Filled.AddComment,
                            label = "Comentario",
                            accentColor = ImpressAmber,
                            onClick = {
                                notesExpanded = true
                                updateActiveSlide { s ->
                                    val prefix = if (s.speakerNotes.isBlank()) "" else "${s.speakerNotes}\n"
                                    s.copy(speakerNotes = "${prefix}Comentario: Revisar datos antes de presentar.")
                                }
                            }
                        )
                        RibbonActionButton(
                            icon = Icons.Filled.AutoAwesome,
                            label = "IA Slides",
                            accentColor = ImpressAmber,
                            onClick = { showAiSlidesDialog = true }
                        )
                    }
                }

                3 -> { // DIAPOSITIVA / TRANSICIÓN
                    RibbonGroup("Tema y Fondo") {
                        RibbonActionButton(
                            icon = Icons.Filled.Palette,
                            label = "Temas",
                            accentColor = ImpressAmber,
                            onClick = { showThemeDialog = true }
                        )
                        RibbonActionButton(
                            icon = Icons.Filled.Dashboard,
                            label = "Diseño",
                            accentColor = ImpressAmber,
                            onClick = { showLayoutDialog = true }
                        )
                    }
                    RibbonGroup("Transición") {
                        SlideTransitionType.entries.forEach { tr ->
                            RibbonPillButton(
                                label = tr.spanishLabel,
                                accentColor = ImpressAmber,
                                active = activeSlide.transition == tr,
                                onClick = { updateActiveSlide { it.copy(transition = tr) } }
                            )
                        }
                    }
                    RibbonGroup("Gestionar", showEndDivider = false) {
                        RibbonActionButton(
                            icon = Icons.Filled.ContentCopy,
                            label = "Duplicar",
                            accentColor = ImpressAmber,
                            onClick = { duplicateCurrentSlide() }
                        )
                        RibbonActionButton(
                            icon = Icons.Filled.DeleteOutline,
                            label = "Eliminar",
                            accentColor = ImpressAmber,
                            enabled = presentation.slides.size > 1,
                            onClick = { deleteCurrentSlide() }
                        )
                        RibbonActionButton(
                            icon = Icons.Filled.PlayArrow,
                            label = "Proyectar",
                            accentColor = ImpressAmber,
                            onClick = { isSlideshowActive = true }
                        )
                    }
                }
            }
        }

        // 3. Área de trabajo principal: Panel izquierdo de miniaturas + Lienzo 16:9 + Notas abajo + Sidebar derecho
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            Row(modifier = Modifier.fillMaxSize()) {
                // Panel izquierdo con miniaturas ordenables
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .width(104.dp)
                        .fillMaxHeight()
                        .testTag("impress_left_thumbnails")
                ) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Diap. (${presentation.slides.size})",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = ImpressAmber
                            )
                            IconButton(
                                onClick = { addSlide() },
                                modifier = Modifier.size(24.dp)
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = "Añadir diapositiva", tint = ImpressAmber, modifier = Modifier.size(16.dp))
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        LazyColumn(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .padding(6.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            itemsIndexed(presentation.slides, key = { _, s -> s.id }) { idx, slide ->
                                val isCurrent = idx == safeSlideIdx
                                val bg = parseHexColor(presentation.theme.backgroundHex, Color.White)
                                val titleCol = parseHexColor(presentation.theme.titleColorHex, Color.Black)
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Surface(
                                        onClick = { activeSlideIdx = idx },
                                        color = bg,
                                        shape = RoundedCornerShape(5.dp),
                                        border = BorderStroke(
                                            width = if (isCurrent) 2.dp else 1.dp,
                                            color = if (isCurrent) ImpressAmber else MaterialTheme.colorScheme.outlineVariant
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .aspectRatio(16f / 9f)
                                            .testTag("impress_slide_thumb_$idx")
                                    ) {
                                        Box(modifier = Modifier.padding(4.dp)) {
                                            Text(
                                                text = slide.elements.firstOrNull()?.text?.ifBlank { "Diapositiva ${idx + 1}" }
                                                    ?: "Diapositiva ${idx + 1}",
                                                fontSize = 7.5.sp,
                                                lineHeight = 9.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = titleCol,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${idx + 1}",
                                                fontSize = 7.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = ImpressAmber,
                                                modifier = Modifier.align(Alignment.BottomEnd)
                                            )
                                        }
                                    }
                                    // Controles compactos para reordenar miniaturas arriba/abajo
                                    if (isCurrent && presentation.slides.size > 1) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            IconButton(
                                                onClick = { moveSlide(idx, idx - 1) },
                                                enabled = idx > 0,
                                                modifier = Modifier.size(22.dp)
                                            ) {
                                                Icon(Icons.Filled.ArrowUpward, contentDescription = "Subir diapositiva", modifier = Modifier.size(13.dp))
                                            }
                                            IconButton(
                                                onClick = { moveSlide(idx, idx + 1) },
                                                enabled = idx < presentation.slides.lastIndex,
                                                modifier = Modifier.size(22.dp)
                                            ) {
                                                Icon(Icons.Filled.ArrowDownward, contentDescription = "Bajar diapositiva", modifier = Modifier.size(13.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Centro: Lienzo 16:9 + Panel inferior de Notas del orador
                Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    // Área central del lienzo 16:9 con pinch-to-zoom de 2 dedos
                    val stageVerticalScroll = rememberScrollState()
                    val stageHorizontalScroll = rememberScrollState()
                    val density = LocalDensity.current
                    val slideLogicalWPx = with(density) { 520.dp.toPx() }
                    val slideLogicalHPx = with(density) { (520f * 9f / 16f).dp.toPx() }
                    val stagePadPx = with(density) { 12.dp.toPx() }
                    var stageViewportSize by remember { mutableStateOf(IntSize.Zero) }
                    var pendingStageCommit by remember { mutableStateOf<ImpressZoomCommit?>(null) }
                    var lastHandledZoomPercent by remember { mutableFloatStateOf(pinchZoomState.settledZoomPercent) }

                    LaunchedEffect(pendingStageCommit) {
                        val commit = pendingStageCommit ?: return@LaunchedEffect
                        withFrameNanos { }
                        stageHorizontalScroll.commitFocalScroll(commit.targetScrollX)
                        stageVerticalScroll.commitFocalScroll(commit.targetScrollY)
                        pendingStageCommit = null
                    }

                    LaunchedEffect(zoomPercent) {
                        val targetZoom = zoomPercent.coerceIn(50f, 300f)
                        if (pinchZoomState.isPinching || pendingStageCommit != null || abs(targetZoom - lastHandledZoomPercent) < 0.05f) {
                            return@LaunchedEffect
                        }
                        val oldZoom = lastHandledZoomPercent
                        lastHandledZoomPercent = targetZoom
                        val sw = stageViewportSize.width.toFloat()
                        val sh = stageViewportSize.height.toFloat()
                        if (sw <= 0f || sh <= 0f) return@LaunchedEffect
                        val oldScale = oldZoom / 100f
                        val newScale = targetZoom / 100f
                        val targetX = FocalZoomMath.computeCenteredContentTargetScroll(
                            viewportSizePx = sw,
                            scaledContentSizeOld = slideLogicalWPx * oldScale,
                            symmetricPaddingPx = stagePadPx,
                            scrollOldPx = stageHorizontalScroll.value.toFloat(),
                            scaledContentSizeNew = slideLogicalWPx * newScale,
                            viewportPosOld = sw * 0.5f,
                            viewportPosNew = sw * 0.5f
                        )
                        val targetY = FocalZoomMath.computeCenteredContentTargetScroll(
                            viewportSizePx = sh,
                            scaledContentSizeOld = slideLogicalHPx * oldScale,
                            symmetricPaddingPx = stagePadPx,
                            scrollOldPx = stageVerticalScroll.value.toFloat(),
                            scaledContentSizeNew = slideLogicalHPx * newScale,
                            viewportPosOld = sh * 0.5f,
                            viewportPosNew = sh * 0.5f
                        )
                        withFrameNanos { }
                        stageHorizontalScroll.commitFocalScroll(targetX)
                        stageVerticalScroll.commitFocalScroll(targetY)
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .onSizeChanged { stageViewportSize = it }
                            .clipToBounds()
                            .detectTwoFingerPinchZoom(
                                onPinchStart = { initialCentroid ->
                                    pendingStageCommit = null
                                    pinchZoomState.startPinch(initialCentroid, latestSettledZoom)
                                    isPinchingZoom = true
                                },
                                onTransform = { prevCentroid, currCentroid, zoomChange ->
                                    pinchZoomState.stepPinch(prevCentroid, currCentroid, zoomChange)
                                },
                                onPinchEnd = {
                                    val oldZoom = pinchZoomState.baseZoomPercent
                                    val finalZoom = pinchZoomState.displayZoomPercent
                                    val ref = pinchZoomState.lastCentroid
                                    val ratio = pinchZoomState.previewRatio.coerceAtLeast(1e-4f)
                                    val q = (ref - pinchZoomState.previewOffset) / ratio
                                    val sw = stageViewportSize.width.toFloat()
                                    val sh = stageViewportSize.height.toFloat()
                                    val oldScale = oldZoom / 100f
                                    val newScale = finalZoom / 100f
                                    val targetX = FocalZoomMath.computeCenteredContentTargetScroll(
                                        viewportSizePx = sw,
                                        scaledContentSizeOld = slideLogicalWPx * oldScale,
                                        symmetricPaddingPx = stagePadPx,
                                        scrollOldPx = stageHorizontalScroll.value.toFloat(),
                                        scaledContentSizeNew = slideLogicalWPx * newScale,
                                        viewportPosOld = q.x,
                                        viewportPosNew = ref.x
                                    )
                                    val targetY = FocalZoomMath.computeCenteredContentTargetScroll(
                                        viewportSizePx = sh,
                                        scaledContentSizeOld = slideLogicalHPx * oldScale,
                                        symmetricPaddingPx = stagePadPx,
                                        scrollOldPx = stageVerticalScroll.value.toFloat(),
                                        scaledContentSizeNew = slideLogicalHPx * newScale,
                                        viewportPosOld = q.y,
                                        viewportPosNew = ref.y
                                    )
                                    lastHandledZoomPercent = finalZoom
                                    pendingStageCommit = ImpressZoomCommit(targetScrollX = targetX, targetScrollY = targetY)
                                    pinchZoomState.isPinching = false
                                    pinchZoomState.previewRatio = 1f
                                    pinchZoomState.previewOffset = Offset.Zero
                                    isPinchingZoom = false
                                    onZoomChange(finalZoom)
                                }
                            )
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                if (openMenuIndex != null) onCloseMenu()
                            }
                    ) {
                        val stageMinW = with(density) { (stageViewportSize.width / density.density - 24f).coerceAtLeast(0f).dp }
                        val stageMinH = with(density) { (stageViewportSize.height / density.density - 24f).coerceAtLeast(0f).dp }
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    if (pinchZoomState.isPinching) {
                                        scaleX = pinchZoomState.previewRatio
                                        scaleY = pinchZoomState.previewRatio
                                        translationX = pinchZoomState.previewOffset.x
                                        translationY = pinchZoomState.previewOffset.y
                                        transformOrigin = TransformOrigin(0f, 0f)
                                    } else {
                                        val commit = pendingStageCommit
                                        if (commit != null) {
                                            val clampedX = commit.targetScrollX.coerceIn(0, stageHorizontalScroll.maxValue.coerceAtLeast(0))
                                            val clampedY = commit.targetScrollY.coerceIn(0, stageVerticalScroll.maxValue.coerceAtLeast(0))
                                            translationX = (stageHorizontalScroll.value - clampedX).toFloat()
                                            translationY = (stageVerticalScroll.value - clampedY).toFloat()
                                        }
                                    }
                                }
                                .verticalScroll(stageVerticalScroll)
                                .horizontalScroll(stageHorizontalScroll)
                                .padding(12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier.widthIn(min = stageMinW).heightIn(min = stageMinH),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(modifier = Modifier.visualZoomLayout(zoomScale)) {
                                    SlideStageCanvas(
                                        slide = activeSlide,
                                        theme = presentation.theme,
                                        selectedElementId = activeElement?.id,
                                        editable = true,
                                        onSelectElement = { selectedElementId = it },
                                        onUpdateElementText = { id, newText ->
                                            updateActiveSlide { s ->
                                                s.copy(elements = s.elements.map { e -> if (e.id == id) e.copy(text = newText) else e })
                                            }
                                        },
                                        onDeleteElement = { id ->
                                            updateActiveSlide { s ->
                                                if (s.elements.size <= 1) s
                                                else s.copy(elements = s.elements.filterNot { it.id == id })
                                            }
                                        },
                                        modifier = Modifier
                                            .width(520.dp)
                                            .aspectRatio(16f / 9f)
                                            .testTag("impress_slide_canvas")
                                    )
                                }
                            }
                        }
                    }

                    // Panel inferior colapsable de Notas del orador
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { notesExpanded = !notesExpanded }
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Notas del orador • Diapositiva ${safeSlideIdx + 1}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = ImpressAmber
                                )
                                Icon(
                                    imageVector = if (notesExpanded) Icons.Filled.ExpandMore else Icons.Filled.ExpandLess,
                                    contentDescription = "Alternar notas",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            if (notesExpanded) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                                BasicTextField(
                                    value = activeSlide.speakerNotes,
                                    onValueChange = { notes -> updateActiveSlide { it.copy(speakerNotes = notes) } },
                                    textStyle = TextStyle(
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontSize = 12.sp
                                    ),
                                    cursorBrush = SolidColor(ImpressAmber),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(54.dp)
                                        .padding(horizontal = 10.dp, vertical = 6.dp)
                                        .testTag("impress_speaker_notes_input"),
                                    decorationBox = { inner ->
                                        if (activeSlide.speakerNotes.isEmpty()) {
                                            Text(
                                                "Añade guion o recordatorios del orador para esta diapositiva…",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                                            )
                                        }
                                        inner()
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Panel lateral derecho colapsable (Propiedades / Estilos / Navegador)
            androidx.compose.animation.AnimatedVisibility(
                visible = sidebarOpen,
                enter = slideInHorizontally { it },
                exit = slideOutHorizontally { it },
                modifier = Modifier.align(Alignment.CenterEnd)
            ) {
                OfficeSidebarPanel(
                    accentColor = ImpressAmber,
                    onClose = { sidebarOpen = false },
                    propertiesContent = {
                        SidebarSectionHeader("Elemento seleccionado", ImpressAmber)
                        Text(
                            text = activeElement?.kind?.spanishLabel ?: "Ninguno",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Diseño: ${activeSlide.layout.spanishLabel}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Transición: ${activeSlide.transition.spanishLabel}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        HorizontalDivider()
                        SidebarSectionHeader("Transición de diapositiva", ImpressAmber)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            SlideTransitionType.entries.forEach { tr ->
                                RibbonPillButton(
                                    label = tr.spanishLabel,
                                    accentColor = ImpressAmber,
                                    active = activeSlide.transition == tr,
                                    onClick = { updateActiveSlide { it.copy(transition = tr) } }
                                )
                            }
                        }
                    },
                    stylesContent = {
                        SidebarSectionHeader("Temas de presentación", ImpressAmber)
                        SlideThemePalette.entries.forEach { palette ->
                            val selected = presentation.theme == palette
                            Surface(
                                onClick = { onUpdatePresentation(presentation.copy(theme = palette)) },
                                shape = RoundedCornerShape(8.dp),
                                color = parseHexColor(palette.backgroundHex, Color.White),
                                border = BorderStroke(if (selected) 2.dp else 1.dp, parseHexColor(palette.accentHex, ImpressAmber)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = palette.spanishName,
                                        color = parseHexColor(palette.titleColorHex, Color.Black),
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(16.dp)
                                            .clip(CircleShape)
                                            .background(parseHexColor(palette.accentHex, ImpressAmber))
                                    )
                                }
                            }
                        }
                    },
                    navigatorContent = {
                        SidebarSectionHeader("Diapositivas (${presentation.slides.size})", ImpressAmber)
                        presentation.slides.forEachIndexed { idx, s ->
                            Surface(
                                onClick = { activeSlideIdx = idx },
                                shape = RoundedCornerShape(6.dp),
                                color = if (idx == safeSlideIdx) ImpressAmber.copy(alpha = 0.14f) else Color.Transparent,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "${idx + 1}. ${s.elements.firstOrNull()?.text?.ifBlank { "Sin título" } ?: "Vacía"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                )
                            }
                        }
                        HorizontalDivider()
                        SidebarSectionHeader("Elementos en diapositiva", ImpressAmber)
                        activeSlide.elements.forEachIndexed { i, el ->
                            Text(
                                text = "• ${i + 1}: ${el.kind.spanishLabel}",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (el.id == activeElement?.id) ImpressAmber else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { selectedElementId = el.id }
                                    .padding(vertical = 3.dp)
                            )
                        }
                    }
                )
            }

            ZoomPercentageIndicatorOverlay(
                zoomPercent = displayZoomPercent,
                visible = showZoomHud,
                accentColor = ImpressAmber,
                onResetZoom = { onZoomChange(100f) },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(12.dp)
            )
        }

        // 4. Barra de estado inferior con zoom (50% - 300%)
        OfficeStatusBarWithZoom(
            statusText = "Diapositiva ${safeSlideIdx + 1} de ${presentation.slides.size} • ${presentation.theme.spanishName} • Transición: ${activeSlide.transition.spanishLabel}",
            accentColor = ImpressAmber,
            zoomPercent = displayZoomPercent,
            onZoomChange = {
                showZoomHud = true
                onZoomChange(it)
            }
        )
    }

    // ==================== DIÁLOGOS DE IMPRESS ====================

    if (showLayoutDialog) {
        AlertDialog(
            onDismissRequest = { showLayoutDialog = false },
            title = { Text("Diseño de diapositiva") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SlideLayoutType.entries.forEach { layout ->
                        Surface(
                            onClick = {
                                val elements = createDefaultElementsForLayout(layout, safeSlideIdx + 1)
                                updateActiveSlide { it.copy(layout = layout, elements = elements) }
                                selectedElementId = elements.firstOrNull()?.id
                                showLayoutDialog = false
                            },
                            shape = RoundedCornerShape(8.dp),
                            color = if (activeSlide.layout == layout) ImpressAmber.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = layout.spanishLabel,
                                fontWeight = if (activeSlide.layout == layout) FontWeight.Bold else FontWeight.Medium,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showLayoutDialog = false }) { Text("Cerrar") } }
        )
    }

    if (showAiSlidesDialog) {
        ImpressAiAssistantDialog(
            onDismiss = { showAiSlidesDialog = false },
            onAddSlides = { drafts ->
                showAiSlidesDialog = false
                appendAiGeneratedSlides(drafts)
            }
        )
    }

    if (showThemeDialog) {
        AlertDialog(
            onDismissRequest = { showThemeDialog = false },
            title = { Text("Aplicar tema de presentación") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SlideThemePalette.entries.forEach { palette ->
                        Surface(
                            onClick = {
                                onUpdatePresentation(presentation.copy(theme = palette))
                                showThemeDialog = false
                            },
                            shape = RoundedCornerShape(8.dp),
                            color = parseHexColor(palette.backgroundHex, Color.White),
                            border = BorderStroke(1.5.dp, parseHexColor(palette.accentHex, ImpressAmber)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = palette.spanishName,
                                color = parseHexColor(palette.titleColorHex, Color.Black),
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showThemeDialog = false }) { Text("Cerrar") } }
        )
    }
}

private fun createDefaultElementsForLayout(layout: SlideLayoutType, slideNumber: Int): List<SlideElement> =
    when (layout) {
        SlideLayoutType.TITLE_SLIDE -> listOf(
            SlideElement(kind = SlideElementKind.TITLE, text = "Título de presentación", align = TextAlignOption.CENTER),
            SlideElement(kind = SlideElementKind.SUBTITLE, text = "Subtítulo o fecha • NexoDesk", align = TextAlignOption.CENTER)
        )
        SlideLayoutType.TITLE_AND_CONTENT -> listOf(
            SlideElement(kind = SlideElementKind.TITLE, text = "Diapositiva $slideNumber"),
            SlideElement(kind = SlideElementKind.BULLETS, text = "• Punto clave uno\n• Punto clave dos\n• Conclusión")
        )
        SlideLayoutType.TWO_COLUMNS -> listOf(
            SlideElement(kind = SlideElementKind.TITLE, text = "Comparativa"),
            SlideElement(kind = SlideElementKind.CALLOUT, text = "Columna A: Ventajas principales"),
            SlideElement(kind = SlideElementKind.CALLOUT, text = "Columna B: Resultados esperados")
        )
        SlideLayoutType.SECTION_HEADER -> listOf(
            SlideElement(kind = SlideElementKind.TITLE, text = "Sección $slideNumber", align = TextAlignOption.CENTER),
            SlideElement(kind = SlideElementKind.SUBTITLE, text = "Resumen de bloque", align = TextAlignOption.CENTER)
        )
        SlideLayoutType.BLANK -> listOf(
            SlideElement(kind = SlideElementKind.BODY, text = "Cuadro de texto libre")
        )
    }

/**
 * Lienzo 16:9 de diapositiva con soporte para formas básicas (Rectángulo, Círculo, Flecha),
 * cuadros de texto editables, listas, tarjetas multimedia y destacados.
 */
@Composable
private fun SlideStageCanvas(
    slide: SlideItem,
    theme: SlideThemePalette,
    selectedElementId: String?,
    editable: Boolean,
    onSelectElement: (String) -> Unit,
    onUpdateElementText: (String, String) -> Unit,
    onDeleteElement: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val bgColor = parseHexColor(theme.backgroundHex, Color.White)
    val surfaceColor = parseHexColor(theme.surfaceHex, Color(0xFFF3F5F9))
    val accentColor = parseHexColor(theme.accentHex, ImpressAmber)
    val titleColor = parseHexColor(theme.titleColorHex, Color(0xFF1A2230))
    val bodyColor = parseHexColor(theme.bodyColorHex, Color(0xFF394456))

    Surface(
        color = bgColor,
        shadowElevation = 6.dp,
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.35f)),
        modifier = modifier
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Barra decorativa superior del tema
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .background(accentColor)
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                slide.elements.forEach { element ->
                    val isSelected = editable && element.id == selectedElementId
                    val defaultColor = if (element.kind == SlideElementKind.TITLE) titleColor else bodyColor
                    val textColor = parseHexColor(element.textColorHex, defaultColor)
                    val align = when (element.align) {
                        TextAlignOption.LEFT -> TextAlign.Start
                        TextAlignOption.CENTER -> TextAlign.Center
                        TextAlignOption.RIGHT -> TextAlign.End
                        TextAlignOption.JUSTIFY -> TextAlign.Justify
                    }
                    val fontSize = element.fontSizeSp.sp

                    val elementShape = when (element.kind) {
                        SlideElementKind.SHAPE_CIRCLE -> CircleShape
                        SlideElementKind.SHAPE_ARROW -> RoundedCornerShape(topEnd = 24.dp, bottomEnd = 24.dp, topStart = 6.dp, bottomStart = 6.dp)
                        else -> RoundedCornerShape(8.dp)
                    }
                    val elementFill = when (element.kind) {
                        SlideElementKind.SHAPE_RECT -> accentColor.copy(alpha = 0.16f)
                        SlideElementKind.SHAPE_CIRCLE -> accentColor.copy(alpha = 0.22f)
                        SlideElementKind.SHAPE_ARROW -> accentColor.copy(alpha = 0.18f)
                        SlideElementKind.CALLOUT, SlideElementKind.MEDIA_CARD -> surfaceColor
                        else -> Color.Transparent
                    }
                    val elementBorderColor = when {
                        isSelected -> ImpressAmber
                        element.kind == SlideElementKind.SHAPE_RECT ||
                            element.kind == SlideElementKind.SHAPE_CIRCLE ||
                            element.kind == SlideElementKind.SHAPE_ARROW -> accentColor
                        element.kind == SlideElementKind.MEDIA_CARD -> accentColor.copy(alpha = 0.45f)
                        else -> Color.Transparent
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(elementShape)
                            .background(elementFill)
                            .border(if (isSelected) 1.5.dp else 1.dp, elementBorderColor, elementShape)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (editable) {
                            BasicTextField(
                                value = element.text,
                                onValueChange = { onUpdateElementText(element.id, it) },
                                textStyle = TextStyle(
                                    color = textColor,
                                    fontSize = fontSize,
                                    fontWeight = if (element.bold) FontWeight.Bold else FontWeight.Normal,
                                    fontStyle = if (element.italic) FontStyle.Italic else FontStyle.Normal,
                                    fontFamily = officeFontFamilyByName(element.fontFamilyName),
                                    textDecoration = if (element.underline) TextDecoration.Underline else TextDecoration.None,
                                    textAlign = align
                                ),
                                cursorBrush = SolidColor(accentColor),
                                modifier = Modifier
                                    .weight(1f)
                                    .onFocusChanged { if (it.isFocused) onSelectElement(element.id) }
                            )
                            if (isSelected && slide.elements.size > 1) {
                                IconButton(
                                    onClick = { onDeleteElement(element.id) },
                                    modifier = Modifier.size(22.dp)
                                ) {
                                    Icon(
                                        Icons.Filled.Close,
                                        contentDescription = "Quitar elemento",
                                        tint = accentColor,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        } else {
                            Text(
                                text = element.text,
                                color = textColor,
                                fontSize = fontSize,
                                fontWeight = if (element.bold) FontWeight.Bold else FontWeight.Normal,
                                fontStyle = if (element.italic) FontStyle.Italic else FontStyle.Normal,
                                fontFamily = officeFontFamilyByName(element.fontFamilyName),
                                textDecoration = if (element.underline) TextDecoration.Underline else TextDecoration.None,
                                textAlign = align,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Modo presentación a pantalla completa con animaciones reales de transición (Ninguna, Fundido, Deslizar).
 */
@Composable
private fun PresentationSlideshowOverlay(
    presentation: ImpressPresentation,
    initialIndex: Int,
    onExit: () -> Unit
) {
    var currentIdx by remember { mutableIntStateOf(initialIndex.coerceIn(0, (presentation.slides.size - 1).coerceAtLeast(0))) }
    val currentSlide = presentation.slides[currentIdx]
    var slideScale by remember(currentIdx) { mutableFloatStateOf(1f) }
    var slideOffset by remember(currentIdx) { mutableStateOf(Offset.Zero) }
    var stageBoxSize by remember { mutableStateOf(IntSize.Zero) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A0C10))
            .statusBarsPadding()
            .onSizeChanged { stageBoxSize = it }
            .clipToBounds()
            .detectTwoFingerPinchZoom(
                onPinchStart = { },
                onTransform = { prevCentroid, currCentroid, zoomChange ->
                    val (newScale, newOffset) = FocalZoomMath.stepFocalTransform(
                        currentRatio = slideScale,
                        currentOffset = slideOffset,
                        previousCentroid = prevCentroid,
                        currentCentroid = currCentroid,
                        zoomChange = zoomChange,
                        minRatio = 1f,
                        maxRatio = 4f
                    )
                    slideScale = newScale
                    slideOffset = if (newScale <= 1.01f) Offset.Zero else newOffset
                },
                onPinchEnd = {
                    if (slideScale <= 1.01f) {
                        slideScale = 1f
                        slideOffset = Offset.Zero
                    }
                }
            )
            .pointerInput(currentIdx, slideScale) {
                if (slideScale > 1.02f) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        val minX = (stageBoxSize.width * (1f - slideScale)).coerceAtMost(0f)
                        val minY = (stageBoxSize.height * (1f - slideScale)).coerceAtMost(0f)
                        slideOffset = Offset(
                            x = (slideOffset.x + dragAmount.x).coerceIn(minX, 0f),
                            y = (slideOffset.y + dragAmount.y).coerceIn(minY, 0f)
                        )
                    }
                }
            }
            .testTag("impress_slideshow_overlay")
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = slideScale
                    scaleY = slideScale
                    translationX = slideOffset.x
                    translationY = slideOffset.y
                    transformOrigin = TransformOrigin(0f, 0f)
                }
        ) {
            AnimatedContent(
                targetState = currentIdx,
                transitionSpec = {
                    when (presentation.slides[targetState].transition) {
                        SlideTransitionType.NONE -> fadeIn(initialAlpha = 1f) togetherWith fadeOut(targetAlpha = 1f)
                        SlideTransitionType.FADE -> fadeIn() togetherWith fadeOut()
                        SlideTransitionType.SLIDE -> slideInHorizontally { it } togetherWith slideOutHorizontally { -it }
                    }
                },
                label = "slide_transition",
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxWidth()
                    .padding(16.dp)
            ) { idx ->
                SlideStageCanvas(
                    slide = presentation.slides[idx],
                    theme = presentation.theme,
                    selectedElementId = null,
                    editable = false,
                    onSelectElement = {},
                    onUpdateElementText = { _, _ -> },
                    onDeleteElement = {},
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                )
            }
        }

        // Controles de proyección inferior
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 24.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(Color.Black.copy(alpha = 0.72f))
                .padding(horizontal = 14.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            IconButton(
                onClick = { if (currentIdx > 0) currentIdx-- },
                enabled = currentIdx > 0
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Anterior", tint = Color.White)
            }
            Text(
                text = "${currentIdx + 1} / ${presentation.slides.size} • ${currentSlide.transition.spanishLabel}",
                color = Color.White,
                style = MaterialTheme.typography.labelMedium
            )
            IconButton(
                onClick = { if (currentIdx < presentation.slides.lastIndex) currentIdx++ },
                enabled = currentIdx < presentation.slides.lastIndex
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Siguiente", tint = Color.White)
            }
            IconButton(onClick = onExit) {
                Icon(Icons.Filled.Close, contentDescription = "Salir de presentación", tint = ImpressAmber)
            }
        }
    }
}
