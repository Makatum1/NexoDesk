package com.example.ui.editors

import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ChromeReaderMode
import androidx.compose.material.icons.automirrored.filled.FormatAlignLeft
import androidx.compose.material.icons.automirrored.filled.FormatAlignRight
import androidx.compose.material.icons.automirrored.filled.FormatIndentDecrease
import androidx.compose.material.icons.automirrored.filled.FormatIndentIncrease
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.NoteAdd
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.FormatAlignCenter
import androidx.compose.material.icons.filled.FormatAlignJustify
import androidx.compose.material.icons.filled.FormatBold
import androidx.compose.material.icons.filled.FormatColorFill
import androidx.compose.material.icons.filled.FormatColorText
import androidx.compose.material.icons.filled.FormatItalic
import androidx.compose.material.icons.filled.FormatLineSpacing
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.FormatPaint
import androidx.compose.material.icons.filled.FormatStrikethrough
import androidx.compose.material.icons.filled.FormatUnderlined
import androidx.compose.material.icons.filled.InsertPageBreak
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.Spellcheck
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.TrackChanges
import androidx.compose.material.icons.filled.ViewColumn
import androidx.compose.material.icons.filled.ViewHeadline
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.material.icons.filled.Edit
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.ParagraphStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextIndent
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.DocumentEntity
import com.example.engine.PageFlowItem
import com.example.engine.PaginatedDocumentResult
import com.example.engine.PaginatedPageElement
import com.example.engine.WriterPaginator
import com.example.engine.WriterTextAndTableEngine
import com.example.model.EsFormat
import com.example.model.OfficeModule
import com.example.model.PageOrientation
import com.example.model.PageSizeOption
import com.example.model.ParagraphKind
import com.example.model.TextAlignOption
import com.example.model.TrackedChangeEntry
import com.example.model.WriterBlock
import com.example.model.WriterComment
import com.example.model.WriterDocument
import com.example.model.WriterTextStyle
import com.example.ui.components.NexoDeskNotebookHeader
import com.example.ui.components.NotebookbarRibbon
import com.example.ui.components.OfficeColorToolbarButton
import com.example.ui.components.OfficeSidebarPanel
import com.example.ui.components.OfficeStatusBarWithZoom
import com.example.ui.components.OfficeToolbarButton
import com.example.ui.components.RibbonActionButton
import com.example.ui.components.RibbonGroup
import com.example.ui.components.RibbonPainterActionButton
import com.example.ui.components.RibbonPillButton
import com.example.ui.components.SidebarSectionHeader
import com.example.ui.components.TextAiAssistantDialog
import com.example.ui.components.ZoomPercentageIndicatorOverlay
import com.example.ui.components.detectTwoFingerPinchZoom
import com.example.ui.components.parseHexColor
import com.example.ui.components.rememberNexoDeskTtsController
import com.example.ui.components.rememberVoiceDictationLauncher
import com.example.ui.components.visualZoomLayout
import com.example.ui.theme.CanvasBackdropDark
import com.example.ui.theme.CanvasBackdropLight
import com.example.ui.theme.PaperDark
import com.example.ui.theme.PaperWhite
import com.example.ui.theme.WriterBlue
import com.example.ui.theme.officeFontFamilyByName
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

private val WRITER_TABS = listOf("Archivo", "Edición", "Insertar", "Disposición", "Revisar")
private val WRITER_FONT_NAMES = listOf(
    "Roboto",
    "Arial",
    "Times New Roman",
    "Open Sans",
    "Calibri",
    "Verdana",
    "Georgia",
    "Courier New",
    "Inter",
    "Liberation Serif",
    "JetBrains Mono"
)
private val WRITER_TEXT_COLORS = listOf(
    "#171C24", "#0066CC", "#107C41", "#D24726", "#B91C1C", "#6D28D9", "#4B5563"
)
private val WRITER_HIGHLIGHT_COLORS = listOf(
    null, "#FEF08A", "#BBF7D0", "#BFDBFE", "#FBCFE8", "#FED7AA"
)
private val SPECIAL_CHARS = listOf(
    "©", "®", "€", "™", "±", "×", "÷", "≤", "≥", "≠", "°", "§", "¶", "«", "»", "—", "•", "¿", "¡", "→"
)

private sealed interface DocumentFlowSegment {
    data class ParagraphRun(
        val startBlockIndex: Int,
        val paragraphs: List<WriterBlock.Paragraph>
    ) : DocumentFlowSegment

    data class TableItem(
        val blockIndex: Int,
        val table: WriterBlock.Table
    ) : DocumentFlowSegment

    data class PageBreakItem(
        val blockIndex: Int,
        val rule: WriterBlock.HorizontalRule
    ) : DocumentFlowSegment

    data class ImageItem(
        val blockIndex: Int,
        val image: WriterBlock.Image
    ) : DocumentFlowSegment
}

private fun buildDocumentFlowSegments(blocks: List<WriterBlock>): List<DocumentFlowSegment> {
    if (blocks.isEmpty()) {
        return listOf(
            DocumentFlowSegment.ParagraphRun(
                startBlockIndex = 0,
                paragraphs = listOf(WriterBlock.Paragraph(text = ""))
            )
        )
    }
    val segments = mutableListOf<DocumentFlowSegment>()
    val currentRun = mutableListOf<WriterBlock.Paragraph>()
    var runStartIndex = 0

    fun flushRun() {
        if (currentRun.isNotEmpty()) {
            segments.add(DocumentFlowSegment.ParagraphRun(runStartIndex, currentRun.toList()))
            currentRun.clear()
        }
    }

    blocks.forEachIndexed { idx, block ->
        when (block) {
            is WriterBlock.Paragraph -> {
                if (currentRun.isEmpty()) runStartIndex = idx
                currentRun.add(block)
            }
            is WriterBlock.Table -> {
                flushRun()
                segments.add(DocumentFlowSegment.TableItem(idx, block))
            }
            is WriterBlock.HorizontalRule -> {
                flushRun()
                segments.add(DocumentFlowSegment.PageBreakItem(idx, block))
            }
            is WriterBlock.Image -> {
                flushRun()
                segments.add(DocumentFlowSegment.ImageItem(idx, block))
            }
        }
    }
    flushRun()
    return segments
}

private fun blockIndexAndLocalOffsetFromRunOffset(
    paragraphs: List<WriterBlock.Paragraph>,
    startBlockIndex: Int,
    runOffset: Int
): Pair<Int, Int> {
    if (paragraphs.isEmpty()) return startBlockIndex to 0
    var pos = 0
    val safeOffset = runOffset.coerceAtLeast(0)
    paragraphs.forEachIndexed { idx, p ->
        val pEnd = pos + p.text.length
        if (safeOffset <= pEnd || idx == paragraphs.lastIndex) {
            return (startBlockIndex + idx) to (safeOffset - pos).coerceIn(0, p.text.length)
        }
        pos = pEnd + 1
    }
    return startBlockIndex to 0
}

private fun runOffsetFromBlockAndLocalOffset(
    paragraphs: List<WriterBlock.Paragraph>,
    startBlockIndex: Int,
    targetBlockIndex: Int,
    localOffset: Int
): Int {
    var acc = 0
    paragraphs.forEachIndexed { idx, p ->
        val absIdx = startBlockIndex + idx
        if (absIdx == targetBlockIndex) {
            return acc + localOffset.coerceIn(0, p.text.length)
        }
        acc += p.text.length + 1
    }
    return acc.coerceAtLeast(0)
}

/**
 * Transformación visual para un trozo paginado de párrafos con fidelidad de estilos de carácter
 * (negrita, cursiva, subrayado, tachado, fuente, tamaño, colores y resaltado) al 100 % lógico.
 */
private class PaginatedSliceVisualTransformation(
    private val slices: List<PaginatedPageElement.ParagraphSlice>,
    private val expectedSliceText: String,
    private val isDarkPaper: Boolean,
    private val showFormattingMarks: Boolean,
    private val codeBgColor: Color
) : VisualTransformation {

    override fun filter(text: AnnotatedString): TransformedText {
        val raw = text.text
        if (raw != expectedSliceText || slices.isEmpty()) {
            return TransformedText(text, OffsetMapping.Identity)
        }

        val origLen = raw.length
        val origToTrans = IntArray(origLen + 1)
        val transToOrigList = ArrayList<Int>(origLen + slices.size * 5 + 4)
        val builder = AnnotatedString.Builder()
        var origPos = 0
        var numberedCounter = 0
        val defaultInk = if (isDarkPaper) Color(0xFFE8ECF2) else Color(0xFF171C24)

        slices.forEachIndexed { sIdx, slice ->
            val p = slice.paragraph
            val baseStyle = p.style
            val pTransStart = builder.length

            val prefix = if (!slice.isContinuationFromPrevPage) {
                when (p.kind) {
                    ParagraphKind.BULLET -> {
                        numberedCounter = 0
                        "• "
                    }
                    ParagraphKind.NUMBERED -> {
                        numberedCounter++
                        "$numberedCounter. "
                    }
                    ParagraphKind.QUOTE -> {
                        numberedCounter = 0
                        "│ "
                    }
                    else -> {
                        numberedCounter = 0
                        ""
                    }
                }
            } else {
                numberedCounter = 0
                ""
            }

            if (prefix.isNotEmpty()) {
                val preStart = builder.length
                builder.append(prefix)
                repeat(prefix.length) { transToOrigList.add(origPos) }
                builder.addStyle(
                    SpanStyle(
                        color = WriterBlue,
                        fontWeight = FontWeight.Bold,
                        fontSize = baseStyle.fontSizeSp.sp
                    ),
                    preStart,
                    builder.length
                )
            }

            val sliceStart = slice.sliceStartInParagraph.coerceIn(0, p.text.length)
            val sliceEnd = slice.sliceEndInParagraph.coerceIn(sliceStart, p.text.length)
            val sliceStr = p.text.substring(sliceStart, sliceEnd)

            val textStartInTrans = builder.length
            for (ch in sliceStr) {
                if (origPos <= origLen) origToTrans[origPos] = builder.length
                builder.append(ch)
                transToOrigList.add(origPos.coerceIn(0, origLen))
                origPos++
            }
            if (origPos <= origLen) origToTrans[origPos] = builder.length

            val runs = WriterTextAndTableEngine.resolveContinuousRuns(p)
            runs.forEach { run ->
                val ovStart = maxOf(sliceStart, run.start)
                val ovEnd = minOf(sliceEnd, run.end)
                if (ovEnd > ovStart) {
                    val localS = textStartInTrans + (ovStart - sliceStart)
                    val localE = textStartInTrans + (ovEnd - sliceStart)
                    val st = run.style
                    val resolvedColor = if (isDarkPaper && st.textColorHex.equals("#171C24", ignoreCase = true)) {
                        defaultInk
                    } else {
                        parseHexColor(st.textColorHex, defaultInk)
                    }
                    val bgColor = st.highlightColorHex?.let { parseHexColor(it, Color.Transparent) }
                        ?: if (p.kind == ParagraphKind.CODE) codeBgColor else Color.Unspecified
                    val decoration = when {
                        st.underline && st.strikethrough -> TextDecoration.combine(
                            listOf(TextDecoration.Underline, TextDecoration.LineThrough)
                        )
                        st.underline -> TextDecoration.Underline
                        st.strikethrough -> TextDecoration.LineThrough
                        else -> TextDecoration.None
                    }
                    builder.addStyle(
                        SpanStyle(
                            color = resolvedColor,
                            fontSize = st.fontSizeSp.sp,
                            fontWeight = if (st.bold) FontWeight.Bold else FontWeight.Normal,
                            fontStyle = if (st.italic || p.kind == ParagraphKind.QUOTE) FontStyle.Italic else FontStyle.Normal,
                            fontFamily = if (p.kind == ParagraphKind.CODE) {
                                officeFontFamilyByName("Courier New")
                            } else {
                                officeFontFamilyByName(st.fontFamilyName)
                            },
                            textDecoration = decoration,
                            background = bgColor
                        ),
                        localS,
                        localE
                    )
                }
            }

            if (showFormattingMarks && !slice.continuesToNextPage) {
                val markStart = builder.length
                builder.append("¶")
                transToOrigList.add(origPos.coerceIn(0, origLen))
                builder.addStyle(
                    SpanStyle(color = WriterBlue.copy(alpha = 0.45f), fontSize = 11.sp),
                    markStart,
                    builder.length
                )
            }

            if (sIdx < slices.lastIndex) {
                builder.append("\n")
                transToOrigList.add(origPos.coerceIn(0, origLen))
                origPos++
                if (origPos <= origLen) origToTrans[origPos] = builder.length
            }

            val pTransEnd = builder.length
            if (pTransEnd > pTransStart) {
                val textAlign = when (baseStyle.align) {
                    TextAlignOption.LEFT -> TextAlign.Start
                    TextAlignOption.CENTER -> TextAlign.Center
                    TextAlignOption.RIGHT -> TextAlign.End
                    TextAlignOption.JUSTIFY -> TextAlign.Justify
                }
                val indentSp = ((baseStyle.indentLevel * 18f) +
                    if (!slice.isContinuationFromPrevPage && (p.kind == ParagraphKind.BULLET || p.kind == ParagraphKind.NUMBERED)) 10f else 0f).sp
                builder.addStyle(
                    ParagraphStyle(
                        textAlign = textAlign,
                        lineHeight = (baseStyle.fontSizeSp * baseStyle.lineSpacingMultiplier).sp,
                        textIndent = if (indentSp.value > 0f) TextIndent(firstLine = indentSp, restLine = indentSp) else null
                    ),
                    pTransStart,
                    pTransEnd
                )
            }
        }

        transToOrigList.add(origLen)
        val transformed = builder.toAnnotatedString()
        val transLen = transformed.length

        val mapping = object : OffsetMapping {
            override fun originalToTransformed(offset: Int): Int {
                return origToTrans[offset.coerceIn(0, origLen)].coerceIn(0, transLen)
            }

            override fun transformedToOriginal(offset: Int): Int {
                val clamped = offset.coerceIn(0, transToOrigList.lastIndex)
                return transToOrigList[clamped].coerceIn(0, origLen)
            }
        }
        return TransformedText(transformed, mapping)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WriterEditorScreen(
    entity: DocumentEntity,
    document: WriterDocument,
    paginatedDocument: PaginatedDocumentResult? = null,
    hasUnsavedChanges: Boolean,
    canUndo: Boolean,
    canRedo: Boolean,
    showFormattingMarks: Boolean,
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
    onToggleTheme: () -> Unit,
    onUpdateDocument: (WriterDocument) -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onSave: () -> Unit,
    onExportFile: () -> Unit,
    onExportPdf: () -> Unit,
    onShare: () -> Unit,
    onDiscardAndBack: () -> Unit = onBack,
    onMessage: (String) -> Unit = {}
) {
    var showUnsavedExitDialog by remember { mutableStateOf(false) }
    val requestExit: () -> Unit = {
        if (hasUnsavedChanges) {
            showUnsavedExitDialog = true
        } else {
            onBack()
        }
    }

    BackHandler {
        when {
            openMenuIndex != null -> onCloseMenu()
            showUnsavedExitDialog -> showUnsavedExitDialog = false
            else -> requestExit()
        }
    }

    val clipboard = LocalClipboardManager.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val outerDensity = LocalDensity.current

    val paginated = paginatedDocument ?: remember(document) { WriterPaginator.paginate(document) }
    val lazyListState = rememberLazyListState()
    val sharedHorizScroll = rememberScrollState()

    var sidebarOpen by remember { mutableStateOf(false) }
    var isPinchingZoom by remember { mutableStateOf(false) }
    var showZoomHud by remember { mutableStateOf(false) }
    val latestZoom by rememberUpdatedState(zoomPercent)

    LaunchedEffect(zoomPercent, isPinchingZoom) {
        if (isPinchingZoom) {
            showZoomHud = true
        } else if (showZoomHud) {
            delay(1400)
            showZoomHud = false
        }
    }

    // Estado de foco, página activa y selección exacta en el flujo del documento
    var currentPageIndex by remember(entity.id) { mutableIntStateOf(0) }
    var activeStartBlockIdx by remember(entity.id) { mutableIntStateOf(0) }
    var activeEndBlockIdx by remember(entity.id) { mutableIntStateOf(0) }
    var activeRunStartBlock by remember(entity.id) { mutableIntStateOf(0) }
    var globalRunSelection by remember(entity.id) { mutableStateOf(TextRange.Zero) }
    var pendingTypingStyle by remember(entity.id) { mutableStateOf<WriterTextStyle?>(null) }

    // Seguimiento para transición de foco al desbordar páginas o insertar desde IA
    var isTextEditorFocused by remember(entity.id) { mutableStateOf(false) }
    var cursorBlockTarget by remember(entity.id) { mutableStateOf(0 to 0) }
    var cursorTransferNonce by remember(entity.id) { mutableIntStateOf(0) }
    val focusRequesters = remember(entity.id) { mutableStateMapOf<String, FocusRequester>() }

    // Actualizar número de página visible al desplazarse manualmente cuando no se está escribiendo
    val firstVisiblePageIdx by remember {
        derivedStateOf { lazyListState.firstVisibleItemIndex }
    }
    LaunchedEffect(firstVisiblePageIdx, lazyListState.isScrollInProgress) {
        if (lazyListState.isScrollInProgress) {
            currentPageIndex = firstVisiblePageIdx.coerceIn(0, (paginated.pageCount - 1).coerceAtLeast(0))
        }
    }

    // Sincronizar transferencia de foco cuando el cursor desborda a otra página o IA sitúa cursor
    LaunchedEffect(paginated, cursorTransferNonce) {
        val (targetBlock, targetChar) = cursorBlockTarget
        val targetPageIdx = paginated.pageIndexForBlockAndChar(targetBlock, targetChar)
        currentPageIndex = targetPageIdx.coerceIn(0, (paginated.pageCount - 1).coerceAtLeast(0))

        if (isTextEditorFocused || cursorTransferNonce > 0) {
            val targetPage = paginated.pages.getOrNull(targetPageIdx)
            val targetRun = targetPage?.flowItems
                ?.filterIsInstance<PageFlowItem.EditableTextRun>()
                ?.firstOrNull { targetBlock in it.firstBlockIndex..it.lastBlockIndex }
            if (targetRun != null) {
                val stableKey = "p${targetPageIdx}_r${targetRun.firstBlockIndex}"
                val visibleIndices = lazyListState.layoutInfo.visibleItemsInfo.map { it.index }
                if (targetPageIdx !in visibleIndices) {
                    lazyListState.animateScrollToItem(targetPageIdx)
                }
                withFrameNanos { }
                focusRequesters[stableKey]?.requestFocus()
            }
        }
    }

    // Clonar formato y estados de menús / diálogos
    var formatPainterStyle by remember { mutableStateOf<WriterTextStyle?>(null) }
    var showFontDropdown by remember { mutableStateOf(false) }
    var showTextColorPicker by remember { mutableStateOf(false) }
    var showHighlightPicker by remember { mutableStateOf(false) }
    var showOrientationDropdown by remember { mutableStateOf(false) }
    var showPageFormatDropdown by remember { mutableStateOf(false) }
    var showTablePickerDialog by remember { mutableStateOf(false) }
    var showLinkDialog by remember { mutableStateOf(false) }
    var showCommentDialog by remember { mutableStateOf(false) }
    var showSpecialCharsDialog by remember { mutableStateOf(false) }
    var showWordCountDialog by remember { mutableStateOf(false) }
    var showSpellCheckDialog by remember { mutableStateOf(false) }
    var showCommentsStrip by remember { mutableStateOf(false) }
    var isReadingMode by remember { mutableStateOf(false) }
    var showAiAssistantDialog by remember { mutableStateOf(false) }

    // Estado para tablas (long-press ModalBottomSheet + confirmación de borrado)
    var tableContextTarget by remember { mutableStateOf<Triple<Int, Int, Int>?>(null) }
    var pendingTableDeleteConfirm by remember { mutableStateOf<Triple<Int, Int, Boolean>?>(null) }
    val activeTableCells = remember { mutableStateMapOf<Int, Pair<Int, Int>>() }

    val ttsController = rememberNexoDeskTtsController()
    val segments = remember(document.blocks) { buildDocumentFlowSegments(document.blocks) }

    val activeRunSegment = remember(segments, activeRunStartBlock) {
        segments.filterIsInstance<DocumentFlowSegment.ParagraphRun>()
            .firstOrNull { it.startBlockIndex == activeRunStartBlock }
            ?: segments.filterIsInstance<DocumentFlowSegment.ParagraphRun>().firstOrNull()
    }
    val activeRunParagraphs = activeRunSegment?.paragraphs ?: emptyList()
    val activeRunText = remember(activeRunParagraphs) {
        activeRunParagraphs.joinToString("\n") { it.text }
    }

    val safeStartIdx = activeStartBlockIdx.coerceIn(0, (document.blocks.size - 1).coerceAtLeast(0))
    val safeEndIdx = activeEndBlockIdx.coerceIn(safeStartIdx, (document.blocks.size - 1).coerceAtLeast(0))
    val activeParagraph = remember(document.blocks, safeStartIdx) {
        (document.blocks.getOrNull(safeStartIdx) as? WriterBlock.Paragraph)
            ?: document.blocks.filterIsInstance<WriterBlock.Paragraph>().firstOrNull()
    }

    val cursorOrSelectionStyle = remember(activeRunParagraphs, globalRunSelection, activeParagraph) {
        if (activeRunParagraphs.isEmpty()) {
            activeParagraph?.style ?: WriterTextStyle()
        } else {
            WriterTextAndTableEngine.styleForGlobalSelection(
                activeRunParagraphs,
                globalRunSelection.min,
                globalRunSelection.max
            )
        }
    }
    val effectiveStyle = if (globalRunSelection.collapsed && pendingTypingStyle != null) {
        pendingTypingStyle!!
    } else {
        cursorOrSelectionStyle
    }

    fun commitDoc(updated: WriterDocument, changeSummary: String? = null) {
        val finalDoc = if (updated.trackChangesEnabled && changeSummary != null) {
            updated.copy(
                trackedChanges = updated.trackedChanges + TrackedChangeEntry(
                    author = updated.author,
                    summary = changeSummary
                )
            )
        } else {
            updated
        }
        onUpdateDocument(finalDoc)
    }

    /**
     * Aplica formato de carácter EXACTAMENTE a la selección actual `[globalRunSelection.min, globalRunSelection.max)`
     * si existe texto seleccionado; si el cursor está colapsado, actualiza el estado pendiente para texto nuevo.
     */
    fun applyInlineCharacterFormat(
        changeSummary: String? = null,
        transform: (WriterTextStyle) -> WriterTextStyle
    ) {
        val seg = activeRunSegment
        if (seg != null && !globalRunSelection.collapsed) {
            val formattedParagraphs = WriterTextAndTableEngine.applyStyleToParagraphRunSelection(
                paragraphs = seg.paragraphs,
                globalStart = globalRunSelection.min,
                globalEnd = globalRunSelection.max,
                transform = transform
            )
            val mutable = document.blocks.toMutableList()
            val endExcl = (seg.startBlockIndex + seg.paragraphs.size).coerceAtMost(mutable.size)
            mutable.subList(seg.startBlockIndex, endExcl).clear()
            mutable.addAll(seg.startBlockIndex, formattedParagraphs)
            pendingTypingStyle = null
            commitDoc(document.copy(blocks = mutable), changeSummary)
        } else {
            val base = pendingTypingStyle ?: cursorOrSelectionStyle
            pendingTypingStyle = transform(base)
        }
    }

    fun applyClearFormatting() {
        val seg = activeRunSegment
        if (seg != null && !globalRunSelection.collapsed) {
            val cleared = WriterTextAndTableEngine.clearFormatInParagraphRunSelection(
                paragraphs = seg.paragraphs,
                globalStart = globalRunSelection.min,
                globalEnd = globalRunSelection.max
            )
            val mutable = document.blocks.toMutableList()
            val endExcl = (seg.startBlockIndex + seg.paragraphs.size).coerceAtMost(mutable.size)
            mutable.subList(seg.startBlockIndex, endExcl).clear()
            mutable.addAll(seg.startBlockIndex, cleared)
            pendingTypingStyle = null
            commitDoc(document.copy(blocks = mutable), "Formato borrado")
        } else {
            pendingTypingStyle = WriterTextStyle()
        }
    }

    fun updateSelectedParagraphs(
        changeSummary: String? = null,
        transform: (WriterBlock.Paragraph) -> WriterBlock.Paragraph
    ) {
        val newBlocks = document.blocks.mapIndexed { idx, block ->
            if (idx in safeStartIdx..safeEndIdx && block is WriterBlock.Paragraph) {
                transform(block)
            } else {
                block
            }
        }
        commitDoc(document.copy(blocks = newBlocks), changeSummary)
    }

    fun replaceGlobalRunSliceWithDelta(
        segStartBlock: Int,
        prevRunBlocks: List<WriterBlock.Paragraph>,
        editPosInRun: Int,
        deleteCount: Int,
        insertedText: String,
        newSelectionInRun: TextRange,
        typingStyleOverride: WriterTextStyle?
    ) {
        val latestSeg = buildDocumentFlowSegments(document.blocks)
            .filterIsInstance<DocumentFlowSegment.ParagraphRun>()
            .firstOrNull { it.startBlockIndex == segStartBlock }
            ?: return
        val fullOld = latestSeg.paragraphs.joinToString("\n") { it.text }
        val safePos = editPosInRun.coerceIn(0, fullOld.length)
        val safeDelEnd = (safePos + deleteCount).coerceIn(safePos, fullOld.length)
        val updatedFull = fullOld.substring(0, safePos) + insertedText + fullOld.substring(safeDelEnd)

        val newParagraphs = WriterTextAndTableEngine.syncEditedParagraphRunWithSpans(
            oldParagraphs = latestSeg.paragraphs,
            newFullText = updatedFull,
            previousSelectionMin = safePos,
            previousSelectionMax = safeDelEnd,
            typingStyle = typingStyleOverride ?: pendingTypingStyle
        )
        val mutable = document.blocks.toMutableList()
        val endExcl = (latestSeg.startBlockIndex + latestSeg.paragraphs.size).coerceAtMost(mutable.size)
        mutable.subList(latestSeg.startBlockIndex, endExcl).clear()
        mutable.addAll(latestSeg.startBlockIndex, newParagraphs)

        activeRunStartBlock = latestSeg.startBlockIndex
        val clampedStart = newSelectionInRun.min.coerceIn(0, updatedFull.length)
        val clampedEnd = newSelectionInRun.max.coerceIn(clampedStart, updatedFull.length)
        globalRunSelection = TextRange(clampedStart, clampedEnd)
        val (blkStart, localCursor) = blockIndexAndLocalOffsetFromRunOffset(newParagraphs, latestSeg.startBlockIndex, clampedStart)
        val (blkEnd, _) = blockIndexAndLocalOffsetFromRunOffset(newParagraphs, latestSeg.startBlockIndex, clampedEnd)
        activeStartBlockIdx = blkStart
        activeEndBlockIdx = blkEnd
        cursorBlockTarget = blkStart to localCursor
        commitDoc(document.copy(blocks = mutable))
    }

    fun insertTextAtCursor(inserted: String, summary: String) {
        val targetSegment = activeRunSegment
            ?: segments.filterIsInstance<DocumentFlowSegment.ParagraphRun>().firstOrNull()
            ?: return
        val joined = targetSegment.paragraphs.joinToString("\n") { it.text }
        val minSel = globalRunSelection.min.coerceIn(0, joined.length)
        val maxSel = globalRunSelection.max.coerceIn(minSel, joined.length)
        val updatedText = joined.substring(0, minSel) + inserted + joined.substring(maxSel)
        val newParagraphs = WriterTextAndTableEngine.syncEditedParagraphRunWithSpans(
            oldParagraphs = targetSegment.paragraphs,
            newFullText = updatedText,
            previousSelectionMin = minSel,
            previousSelectionMax = maxSel,
            typingStyle = pendingTypingStyle
        )
        val mutable = document.blocks.toMutableList()
        val endExcl = (targetSegment.startBlockIndex + targetSegment.paragraphs.size).coerceAtMost(mutable.size)
        mutable.subList(targetSegment.startBlockIndex, endExcl).clear()
        mutable.addAll(targetSegment.startBlockIndex, newParagraphs)

        val newCursor = (minSel + inserted.length).coerceIn(0, updatedText.length)
        globalRunSelection = TextRange(newCursor)
        val (tBlk, tLocal) = blockIndexAndLocalOffsetFromRunOffset(newParagraphs, targetSegment.startBlockIndex, newCursor)
        activeStartBlockIdx = tBlk
        activeEndBlockIdx = tBlk
        cursorBlockTarget = tBlk to tLocal
        cursorTransferNonce++
        commitDoc(document.copy(blocks = mutable), summary)
    }

    fun insertBlockAfterCursor(newBlock: WriterBlock, summary: String) {
        val list = document.blocks.toMutableList()
        val insertIdx = (safeEndIdx + 1).coerceIn(0, list.size)
        list.add(insertIdx, newBlock)
        if (insertIdx == list.lastIndex && newBlock !is WriterBlock.Paragraph) {
            list.add(WriterBlock.Paragraph(text = ""))
        }
        activeStartBlockIdx = (insertIdx + 1).coerceAtMost(list.lastIndex)
        activeEndBlockIdx = activeStartBlockIdx
        cursorBlockTarget = activeStartBlockIdx to 0
        cursorTransferNonce++
        commitDoc(document.copy(blocks = list), summary)
    }

    fun appendAiTextAtDocumentEnd(aiText: String) {
        val normalizedAi = EsFormat.normalizeMetricUnitSpacing(aiText)
        val newParagraphs = normalizedAi.split("\n").map { WriterBlock.Paragraph(text = it) }
            .ifEmpty { listOf(WriterBlock.Paragraph(text = "")) }
        val updatedDoc = WriterTextAndTableEngine.appendBlocksWithCursorOffset(document, newParagraphs)
        commitDoc(updatedDoc, "Texto IA insertado al final")
        val lastIdx = updatedDoc.blocks.lastIndex.coerceAtLeast(0)
        val lastLen = (updatedDoc.blocks.getOrNull(lastIdx) as? WriterBlock.Paragraph)?.text?.length ?: 0
        activeStartBlockIdx = lastIdx
        activeEndBlockIdx = lastIdx
        cursorBlockTarget = lastIdx to lastLen
        cursorTransferNonce++
    }

    fun replaceDocumentWithAiText(aiText: String) {
        val normalizedAi = EsFormat.normalizeMetricUnitSpacing(aiText)
        val newParagraphs = normalizedAi.split("\n").map { WriterBlock.Paragraph(text = it) }
            .ifEmpty { listOf(WriterBlock.Paragraph(text = "")) }
        commitDoc(document.copy(blocks = newParagraphs), "Documento sustituido con IA")
        activeStartBlockIdx = 0
        activeEndBlockIdx = 0
        globalRunSelection = TextRange.Zero
        cursorBlockTarget = 0 to 0
        currentPageIndex = 0
        cursorTransferNonce++
        scope.launch { lazyListState.animateScrollToItem(0) }
    }

    fun applyTableMutation(blockIndex: Int, newTable: WriterBlock.Table, summary: String) {
        val updated = document.blocks.mapIndexed { idx, b -> if (idx == blockIndex) newTable else b }
        commitDoc(document.copy(blocks = updated), summary)
    }

    fun requestDeleteTableRow(blockIndex: Int, table: WriterBlock.Table, rowIndex: Int) {
        if (table.rows.size <= 1) {
            onMessage("No se puede eliminar la única fila de la tabla.")
            return
        }
        if (WriterTextAndTableEngine.tableRowHasContent(table, rowIndex)) {
            pendingTableDeleteConfirm = Triple(blockIndex, rowIndex, true)
        } else {
            WriterTextAndTableEngine.deleteTableRow(table, rowIndex).onSuccess {
                applyTableMutation(blockIndex, it, "Fila eliminada de tabla")
            }.onFailure {
                onMessage(it.localizedMessage ?: "No se pudo eliminar la fila.")
            }
        }
    }

    fun requestDeleteTableColumn(blockIndex: Int, table: WriterBlock.Table, colIndex: Int) {
        val cols = table.rows.maxOfOrNull { it.size } ?: 1
        if (cols <= 1) {
            onMessage("No se puede eliminar la única columna de la tabla.")
            return
        }
        if (WriterTextAndTableEngine.tableColumnHasContent(table, colIndex)) {
            pendingTableDeleteConfirm = Triple(blockIndex, colIndex, false)
        } else {
            WriterTextAndTableEngine.deleteTableColumn(table, colIndex).onSuccess {
                applyTableMutation(blockIndex, it, "Columna eliminada de tabla")
            }.onFailure {
                onMessage(it.localizedMessage ?: "No se pudo eliminar la columna.")
            }
        }
    }

    val darkBackdrop = isDarkTheme
    val backdropColor = if (darkBackdrop) CanvasBackdropDark else CanvasBackdropLight
    val paperColor = if (darkBackdrop) PaperDark else PaperWhite
    val zoomScale = (zoomPercent / 100f).coerceIn(0.5f, 3.0f)

    val startVoiceDictation = rememberVoiceDictationLauncher(
        onTextRecognized = { spoken ->
            val needSpace = activeRunText.isNotEmpty() && !activeRunText.endsWith(" ") && !activeRunText.endsWith("\n")
            insertTextAtCursor(if (needSpace) " $spoken" else spoken, "Dictado por voz")
        },
        onUnavailable = onMessage
    )

    fun extractPlainDocumentText(): String = document.blocks.mapNotNull { block ->
        when (block) {
            is WriterBlock.Paragraph -> block.text.takeIf { it.isNotBlank() }
            is WriterBlock.Table -> block.rows.joinToString("\n") { it.joinToString(" | ") }.takeIf { it.isNotBlank() }
            else -> null
        }
    }.joinToString("\n\n")

    val safeCurrentPage = currentPageIndex.coerceIn(0, (paginated.pageCount - 1).coerceAtLeast(0))

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(backdropColor)
    ) {
        // 1. Barra superior global
        NexoDeskNotebookHeader(
            activeModule = OfficeModule.WRITER,
            documentTitle = document.title,
            formatExtension = entity.formatExtension,
            hasUnsavedChanges = hasUnsavedChanges,
            canUndo = canUndo,
            canRedo = canRedo,
            sidebarOpen = sidebarOpen,
            isDarkTheme = isDarkTheme,
            onBackToBrowser = requestExit,
            onSwitchModule = onSwitchModule,
            onTitleChange = onTitleChange,
            onSave = onSave,
            onUndo = onUndo,
            onRedo = onRedo,
            onToggleSidebar = { sidebarOpen = !sidebarOpen },
            onToggleTheme = onToggleTheme
        )

        // 2. Barra de pestañas Notebookbar (menús persistentes hasta volver a pulsar, cambiar de pestaña, tocar fuera o atrás)
        if (isReadingMode) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.ChromeReaderMode, null, tint = WriterBlue, modifier = Modifier.size(18.dp))
                    Text(
                        text = "Modo lectura sin distracciones",
                        style = MaterialTheme.typography.labelLarge,
                        color = WriterBlue,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = {
                            if (ttsController.isSpeaking) {
                                ttsController.stop()
                            } else {
                                ttsController.speak(extractPlainDocumentText(), onUnavailable = onMessage)
                            }
                        }
                    ) {
                        Text(if (ttsController.isSpeaking) "Detener voz" else "Escuchar", color = WriterBlue)
                    }
                    Button(
                        onClick = { isReadingMode = false },
                        colors = ButtonDefaults.buttonColors(containerColor = WriterBlue),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        Text("Editar")
                    }
                }
            }
        } else {
            NotebookbarRibbon(
                tabs = WRITER_TABS,
                selectedTabIndex = openMenuIndex,
                accentColor = WriterBlue,
                onSelectTab = onToggleMenu
            ) {
                when (openMenuIndex) {
                    0 -> { // ARCHIVO (4 botones en Documento + 2 en Exportar e Imprimir)
                        RibbonGroup("Documento") {
                            RibbonActionButton(
                                icon = Icons.AutoMirrored.Filled.NoteAdd,
                                label = "Nuevo",
                                accentColor = WriterBlue,
                                testTag = "writer_ribbon_new",
                                onClick = { onNewDocument(OfficeModule.WRITER) }
                            )
                            RibbonActionButton(
                                icon = Icons.Filled.FolderOpen,
                                label = "Abrir",
                                accentColor = WriterBlue,
                                onClick = { onOpenFromDevice() }
                            )
                            RibbonActionButton(
                                icon = Icons.Filled.Save,
                                label = "Guardar",
                                accentColor = WriterBlue,
                                active = hasUnsavedChanges,
                                onClick = { onSave() }
                            )
                            RibbonActionButton(
                                icon = Icons.Filled.SaveAlt,
                                label = "Guardar como",
                                accentColor = WriterBlue,
                                testTag = "writer_ribbon_save_as",
                                onClick = { onExportFile() }
                            )
                        }
                        RibbonGroup("Exportar e Imprimir", showEndDivider = false) {
                            RibbonActionButton(
                                icon = Icons.Filled.PictureAsPdf,
                                label = "PDF",
                                accentColor = WriterBlue,
                                testTag = "writer_ribbon_pdf",
                                onClick = { onExportPdf() }
                            )
                            RibbonActionButton(
                                icon = Icons.Filled.Print,
                                label = "Imprimir",
                                accentColor = WriterBlue,
                                onClick = { onShare() }
                            )
                        }
                    }

                    1 -> { // EDICIÓN (antes Inicio — botones de formato no cierran el menú)
                        RibbonGroup("Portapapeles") {
                            RibbonActionButton(
                                icon = Icons.Filled.ContentPaste,
                                label = "Pegar",
                                accentColor = WriterBlue,
                                onClick = {
                                    val clipText = clipboard.getText()?.text.orEmpty()
                                    if (clipText.isNotEmpty()) {
                                        insertTextAtCursor(clipText, "Texto pegado")
                                    }
                                }
                            )
                            RibbonActionButton(
                                icon = Icons.Filled.ContentCut,
                                label = "Cortar",
                                accentColor = WriterBlue,
                                onClick = {
                                    val minSel = globalRunSelection.min.coerceIn(0, activeRunText.length)
                                    val maxSel = globalRunSelection.max.coerceIn(minSel, activeRunText.length)
                                    if (maxSel > minSel) {
                                        clipboard.setText(AnnotatedString(activeRunText.substring(minSel, maxSel)))
                                        insertTextAtCursor("", "Selección cortada")
                                    } else {
                                        activeParagraph?.let { p ->
                                            clipboard.setText(AnnotatedString(p.text))
                                            updateSelectedParagraphs("Párrafo cortado") { it.copy(text = "", spans = emptyList()) }
                                        }
                                    }
                                }
                            )
                            RibbonActionButton(
                                icon = Icons.Filled.ContentCopy,
                                label = "Copiar",
                                accentColor = WriterBlue,
                                onClick = {
                                    val minSel = globalRunSelection.min.coerceIn(0, activeRunText.length)
                                    val maxSel = globalRunSelection.max.coerceIn(minSel, activeRunText.length)
                                    val toCopy = if (maxSel > minSel) {
                                        activeRunText.substring(minSel, maxSel)
                                    } else {
                                        activeParagraph?.text.orEmpty()
                                    }
                                    if (toCopy.isNotEmpty()) {
                                        clipboard.setText(AnnotatedString(toCopy))
                                        onMessage("Texto copiado al portapapeles")
                                    }
                                }
                            )
                            RibbonActionButton(
                                icon = Icons.Filled.FormatPaint,
                                label = "Clonar",
                                accentColor = WriterBlue,
                                active = formatPainterStyle != null,
                                testTag = "writer_format_painter",
                                onClick = {
                                    formatPainterStyle = if (formatPainterStyle == null) effectiveStyle else null
                                }
                            )
                            RibbonPainterActionButton(
                                painter = painterResource(id = R.drawable.ic_eraser),
                                label = "Borrar formato",
                                contentDescription = "Borrar formato",
                                accentColor = WriterBlue,
                                testTag = "writer_clear_format_btn",
                                onClick = { applyClearFormatting() }
                            )
                        }

                        RibbonGroup("Fuente") {
                            Box {
                                Surface(
                                    onClick = { showFontDropdown = true },
                                    shape = RoundedCornerShape(6.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.testTag("writer_font_dropdown_btn")
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                    ) {
                                        Text(
                                            text = effectiveStyle.fontFamilyName.take(12),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1
                                        )
                                        Icon(Icons.Filled.ArrowDropDown, null, modifier = Modifier.size(16.dp))
                                    }
                                }
                                DropdownMenu(
                                    expanded = showFontDropdown,
                                    onDismissRequest = { showFontDropdown = false }
                                ) {
                                    WRITER_FONT_NAMES.forEachIndexed { idx, font ->
                                        if (idx == 8) HorizontalDivider()
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = font,
                                                    fontFamily = officeFontFamilyByName(font),
                                                    fontWeight = if (effectiveStyle.fontFamilyName == font) FontWeight.Bold else FontWeight.Normal,
                                                    color = if (effectiveStyle.fontFamilyName == font) WriterBlue else MaterialTheme.colorScheme.onSurface
                                                )
                                            },
                                            onClick = {
                                                showFontDropdown = false
                                                applyInlineCharacterFormat("Fuente: $font") { st ->
                                                    st.copy(fontFamilyName = font)
                                                }
                                            }
                                        )
                                    }
                                }
                            }
                            OfficeToolbarButton(
                                icon = Icons.Filled.Remove,
                                contentDescription = "Reducir tamaño",
                                accentColor = WriterBlue,
                                onClick = {
                                    applyInlineCharacterFormat("Reducir tamaño") { st ->
                                        st.copy(fontSizeSp = (st.fontSizeSp - 2f).coerceAtLeast(10f))
                                    }
                                }
                            )
                            Text(
                                text = "${effectiveStyle.fontSizeSp.roundToInt()}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                            OfficeToolbarButton(
                                icon = Icons.Filled.Add,
                                contentDescription = "Aumentar tamaño",
                                accentColor = WriterBlue,
                                onClick = {
                                    applyInlineCharacterFormat("Aumentar tamaño") { st ->
                                        st.copy(fontSizeSp = (st.fontSizeSp + 2f).coerceAtMost(36f))
                                    }
                                }
                            )
                            OfficeToolbarButton(
                                icon = Icons.Filled.FormatBold,
                                contentDescription = "Negrita",
                                accentColor = WriterBlue,
                                active = effectiveStyle.bold,
                                testTag = "writer_bold_btn",
                                onClick = {
                                    val nextBold = !effectiveStyle.bold
                                    applyInlineCharacterFormat("Negrita") { it.copy(bold = nextBold) }
                                }
                            )
                            OfficeToolbarButton(
                                icon = Icons.Filled.FormatItalic,
                                contentDescription = "Cursiva",
                                accentColor = WriterBlue,
                                active = effectiveStyle.italic,
                                testTag = "writer_italic_btn",
                                onClick = {
                                    val nextItalic = !effectiveStyle.italic
                                    applyInlineCharacterFormat("Cursiva") { it.copy(italic = nextItalic) }
                                }
                            )
                            OfficeToolbarButton(
                                icon = Icons.Filled.FormatUnderlined,
                                contentDescription = "Subrayado",
                                accentColor = WriterBlue,
                                active = effectiveStyle.underline,
                                testTag = "writer_underline_btn",
                                onClick = {
                                    val nextUnderline = !effectiveStyle.underline
                                    applyInlineCharacterFormat("Subrayado") { it.copy(underline = nextUnderline) }
                                }
                            )
                            OfficeToolbarButton(
                                icon = Icons.Filled.FormatStrikethrough,
                                contentDescription = "Tachado",
                                accentColor = WriterBlue,
                                active = effectiveStyle.strikethrough,
                                onClick = {
                                    val nextStrike = !effectiveStyle.strikethrough
                                    applyInlineCharacterFormat("Tachado") { it.copy(strikethrough = nextStrike) }
                                }
                            )
                            Box {
                                OfficeColorToolbarButton(
                                    icon = Icons.Filled.FormatColorText,
                                    contentDescription = "Color de letra",
                                    indicatorColor = parseHexColor(effectiveStyle.textColorHex, Color.Black),
                                    active = showTextColorPicker,
                                    accentColor = WriterBlue,
                                    onClick = { showTextColorPicker = true }
                                )
                                DropdownMenu(
                                    expanded = showTextColorPicker,
                                    onDismissRequest = { showTextColorPicker = false }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        WRITER_TEXT_COLORS.forEach { hex ->
                                            Box(
                                                modifier = Modifier
                                                    .size(26.dp)
                                                    .clip(CircleShape)
                                                    .background(parseHexColor(hex, Color.Black))
                                                    .border(
                                                        width = if (effectiveStyle.textColorHex == hex) 2.dp else 1.dp,
                                                        color = if (effectiveStyle.textColorHex == hex) WriterBlue else Color.LightGray,
                                                        shape = CircleShape
                                                    )
                                                    .clickable {
                                                        showTextColorPicker = false
                                                        applyInlineCharacterFormat("Color de texto") { st ->
                                                            st.copy(textColorHex = hex)
                                                        }
                                                    }
                                            )
                                        }
                                    }
                                }
                            }
                            Box {
                                OfficeColorToolbarButton(
                                    icon = Icons.Filled.FormatColorFill,
                                    contentDescription = "Color de resaltado",
                                    indicatorColor = parseHexColor(effectiveStyle.highlightColorHex, Color(0xFFFEF08A)),
                                    active = effectiveStyle.highlightColorHex != null,
                                    accentColor = WriterBlue,
                                    onClick = { showHighlightPicker = true }
                                )
                                DropdownMenu(
                                    expanded = showHighlightPicker,
                                    onDismissRequest = { showHighlightPicker = false }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        WRITER_HIGHLIGHT_COLORS.forEach { hex ->
                                            Box(
                                                modifier = Modifier
                                                    .size(26.dp)
                                                    .clip(CircleShape)
                                                    .background(
                                                        if (hex == null) Color.White
                                                        else parseHexColor(hex, Color.Yellow)
                                                    )
                                                    .border(1.dp, Color.Gray, CircleShape)
                                                    .clickable {
                                                        showHighlightPicker = false
                                                        applyInlineCharacterFormat("Resaltado") { st ->
                                                            st.copy(highlightColorHex = hex)
                                                        }
                                                    },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                if (hex == null) {
                                                    Icon(
                                                        Icons.Filled.Close,
                                                        contentDescription = "Sin resaltado",
                                                        modifier = Modifier.size(14.dp),
                                                        tint = Color.Gray
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        RibbonGroup("Párrafo") {
                            OfficeToolbarButton(
                                icon = Icons.AutoMirrored.Filled.FormatListBulleted,
                                contentDescription = "Viñetas",
                                accentColor = WriterBlue,
                                active = activeParagraph?.kind == ParagraphKind.BULLET,
                                onClick = {
                                    val nextKind = if (activeParagraph?.kind == ParagraphKind.BULLET) {
                                        ParagraphKind.NORMAL
                                    } else {
                                        ParagraphKind.BULLET
                                    }
                                    updateSelectedParagraphs("Lista con viñetas") { p -> p.copy(kind = nextKind) }
                                }
                            )
                            OfficeToolbarButton(
                                icon = Icons.Filled.FormatListNumbered,
                                contentDescription = "Numeración",
                                accentColor = WriterBlue,
                                active = activeParagraph?.kind == ParagraphKind.NUMBERED,
                                onClick = {
                                    val nextKind = if (activeParagraph?.kind == ParagraphKind.NUMBERED) {
                                        ParagraphKind.NORMAL
                                    } else {
                                        ParagraphKind.NUMBERED
                                    }
                                    updateSelectedParagraphs("Lista numerada") { p -> p.copy(kind = nextKind) }
                                }
                            )
                            OfficeToolbarButton(
                                icon = Icons.AutoMirrored.Filled.FormatIndentDecrease,
                                contentDescription = "Reducir sangría",
                                accentColor = WriterBlue,
                                onClick = {
                                    updateSelectedParagraphs { p ->
                                        p.copy(style = p.style.copy(indentLevel = (p.style.indentLevel - 1).coerceAtLeast(0)))
                                    }
                                }
                            )
                            OfficeToolbarButton(
                                icon = Icons.AutoMirrored.Filled.FormatIndentIncrease,
                                contentDescription = "Aumentar sangría",
                                accentColor = WriterBlue,
                                onClick = {
                                    updateSelectedParagraphs { p ->
                                        p.copy(style = p.style.copy(indentLevel = (p.style.indentLevel + 1).coerceAtMost(4)))
                                    }
                                }
                            )
                            OfficeToolbarButton(
                                icon = Icons.AutoMirrored.Filled.FormatAlignLeft,
                                contentDescription = "Alinear a la izquierda",
                                accentColor = WriterBlue,
                                active = cursorOrSelectionStyle.align == TextAlignOption.LEFT,
                                onClick = { updateSelectedParagraphs { it.copy(style = it.style.copy(align = TextAlignOption.LEFT)) } }
                            )
                            OfficeToolbarButton(
                                icon = Icons.Filled.FormatAlignCenter,
                                contentDescription = "Centrar",
                                accentColor = WriterBlue,
                                active = cursorOrSelectionStyle.align == TextAlignOption.CENTER,
                                onClick = { updateSelectedParagraphs { it.copy(style = it.style.copy(align = TextAlignOption.CENTER)) } }
                            )
                            OfficeToolbarButton(
                                icon = Icons.AutoMirrored.Filled.FormatAlignRight,
                                contentDescription = "Alinear a la derecha",
                                accentColor = WriterBlue,
                                active = cursorOrSelectionStyle.align == TextAlignOption.RIGHT,
                                onClick = { updateSelectedParagraphs { it.copy(style = it.style.copy(align = TextAlignOption.RIGHT)) } }
                            )
                            OfficeToolbarButton(
                                icon = Icons.Filled.FormatAlignJustify,
                                contentDescription = "Justificar",
                                accentColor = WriterBlue,
                                active = cursorOrSelectionStyle.align == TextAlignOption.JUSTIFY,
                                onClick = { updateSelectedParagraphs { it.copy(style = it.style.copy(align = TextAlignOption.JUSTIFY)) } }
                            )
                            OfficeToolbarButton(
                                icon = Icons.Filled.FormatLineSpacing,
                                contentDescription = "Interlineado",
                                accentColor = WriterBlue,
                                onClick = {
                                    val next = when {
                                        cursorOrSelectionStyle.lineSpacingMultiplier < 1.2f -> 1.35f
                                        cursorOrSelectionStyle.lineSpacingMultiplier < 1.6f -> 1.75f
                                        cursorOrSelectionStyle.lineSpacingMultiplier < 1.9f -> 2.0f
                                        else -> 1.05f
                                    }
                                    updateSelectedParagraphs("Interlineado ${EsFormat.formatNumber(next.toDouble(), 2)}") { p ->
                                        p.copy(style = p.style.copy(lineSpacingMultiplier = next))
                                    }
                                }
                            )
                        }

                        RibbonGroup("Estilos rápidos", showEndDivider = false) {
                            val quickStyles = listOf(
                                ParagraphKind.NORMAL to "Normal",
                                ParagraphKind.HEADING_1 to "Título 1",
                                ParagraphKind.HEADING_2 to "Título 2",
                                ParagraphKind.HEADING_3 to "Subtítulo"
                            )
                            quickStyles.forEach { (kind, label) ->
                                RibbonPillButton(
                                    label = label,
                                    accentColor = WriterBlue,
                                    active = activeParagraph?.kind == kind,
                                    onClick = {
                                        updateSelectedParagraphs("Estilo $label") { p ->
                                            p.copy(
                                                kind = kind,
                                                style = p.style.copy(
                                                    fontSizeSp = kind.defaultFontSizeSp,
                                                    bold = kind == ParagraphKind.HEADING_1 || kind == ParagraphKind.HEADING_2
                                                ),
                                                spans = emptyList()
                                            )
                                        }
                                    }
                                )
                            }
                        }
                    }

                    2 -> { // INSERTAR
                        RibbonGroup("Páginas y Tablas") {
                            RibbonActionButton(
                                icon = Icons.Filled.InsertPageBreak,
                                label = "Salto pág.",
                                accentColor = WriterBlue,
                                testTag = "writer_insert_pagebreak",
                                onClick = {
                                    insertBlockAfterCursor(WriterBlock.HorizontalRule(), "Salto de página insertado")
                                }
                            )
                            RibbonActionButton(
                                icon = Icons.Filled.TableChart,
                                label = "Tabla",
                                accentColor = WriterBlue,
                                testTag = "writer_insert_table",
                                onClick = { showTablePickerDialog = true }
                            )
                        }
                        RibbonGroup("Elementos") {
                            RibbonActionButton(
                                icon = Icons.Filled.AddPhotoAlternate,
                                label = "Imagen",
                                accentColor = WriterBlue,
                                onClick = {
                                    insertBlockAfterCursor(
                                        WriterBlock.Paragraph(
                                            text = "[Figura adjunta • Ilustración del documento]",
                                            kind = ParagraphKind.QUOTE,
                                            style = WriterTextStyle(
                                                italic = true,
                                                align = TextAlignOption.CENTER,
                                                textColorHex = "#0066CC"
                                            )
                                        ),
                                        "Imagen insertada"
                                    )
                                }
                            )
                            RibbonActionButton(
                                icon = Icons.Filled.Link,
                                label = "Enlace",
                                accentColor = WriterBlue,
                                onClick = { showLinkDialog = true }
                            )
                            RibbonActionButton(
                                icon = Icons.Filled.AddComment,
                                label = "Comentario",
                                accentColor = WriterBlue,
                                onClick = { showCommentDialog = true }
                            )
                        }
                        RibbonGroup("Texto", showEndDivider = false) {
                            RibbonActionButton(
                                icon = Icons.Filled.Tag,
                                label = "Símbolos",
                                accentColor = WriterBlue,
                                onClick = { showSpecialCharsDialog = true }
                            )
                        }
                    }

                    3 -> { // DISPOSICIÓN (Orientación y Formato con desplegables independientes)
                        RibbonGroup("Márgenes") {
                            listOf(
                                14 to "Estrecho",
                                24 to "Normal",
                                38 to "Amplio"
                            ).forEach { (dpVal, lbl) ->
                                RibbonPillButton(
                                    label = lbl,
                                    accentColor = WriterBlue,
                                    active = document.pageMarginDp == dpVal,
                                    onClick = {
                                        commitDoc(document.copy(pageMarginDp = dpVal), "Márgenes: $lbl")
                                    }
                                )
                            }
                        }
                        RibbonGroup("Orientación y Formato") {
                            Box {
                                Surface(
                                    onClick = { showOrientationDropdown = true },
                                    shape = RoundedCornerShape(6.dp),
                                    color = WriterBlue.copy(alpha = 0.12f),
                                    border = BorderStroke(1.dp, WriterBlue.copy(alpha = 0.45f)),
                                    modifier = Modifier.testTag("writer_orientation_dropdown_btn")
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                                    ) {
                                        Icon(Icons.Filled.ScreenRotation, null, tint = WriterBlue, modifier = Modifier.size(15.dp))
                                        Text(
                                            text = "Orient.: ${document.orientation.spanishLabel}",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = WriterBlue
                                        )
                                        Icon(Icons.Filled.ArrowDropDown, null, tint = WriterBlue, modifier = Modifier.size(16.dp))
                                    }
                                }
                                DropdownMenu(
                                    expanded = showOrientationDropdown,
                                    onDismissRequest = { showOrientationDropdown = false }
                                ) {
                                    PageOrientation.entries.forEach { orient ->
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = orient.spanishLabel,
                                                    fontWeight = if (document.orientation == orient) FontWeight.Bold else FontWeight.Normal,
                                                    color = if (document.orientation == orient) WriterBlue else MaterialTheme.colorScheme.onSurface
                                                )
                                            },
                                            trailingIcon = if (document.orientation == orient) {
                                                { Icon(Icons.Filled.Check, null, tint = WriterBlue, modifier = Modifier.size(16.dp)) }
                                            } else null,
                                            onClick = {
                                                showOrientationDropdown = false
                                                commitDoc(document.copy(orientation = orient), "Orientación: ${orient.spanishLabel}")
                                            }
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.width(4.dp))
                            Box {
                                Surface(
                                    onClick = { showPageFormatDropdown = true },
                                    shape = RoundedCornerShape(6.dp),
                                    color = WriterBlue.copy(alpha = 0.12f),
                                    border = BorderStroke(1.dp, WriterBlue.copy(alpha = 0.45f)),
                                    modifier = Modifier.testTag("writer_page_format_dropdown_btn")
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                                    ) {
                                        Icon(Icons.Filled.Description, null, tint = WriterBlue, modifier = Modifier.size(15.dp))
                                        Text(
                                            text = "Formato: ${document.pageSize.shortLabel}",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = WriterBlue
                                        )
                                        Icon(Icons.Filled.ArrowDropDown, null, tint = WriterBlue, modifier = Modifier.size(16.dp))
                                    }
                                }
                                DropdownMenu(
                                    expanded = showPageFormatDropdown,
                                    onDismissRequest = { showPageFormatDropdown = false }
                                ) {
                                    PageSizeOption.entries.forEach { fmt ->
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = fmt.spanishLabel,
                                                    fontWeight = if (document.pageSize == fmt) FontWeight.Bold else FontWeight.Normal,
                                                    color = if (document.pageSize == fmt) WriterBlue else MaterialTheme.colorScheme.onSurface
                                                )
                                            },
                                            trailingIcon = if (document.pageSize == fmt) {
                                                { Icon(Icons.Filled.Check, null, tint = WriterBlue, modifier = Modifier.size(16.dp)) }
                                            } else null,
                                            onClick = {
                                                showPageFormatDropdown = false
                                                commitDoc(document.copy(pageSize = fmt), "Formato: ${fmt.shortLabel}")
                                            }
                                        )
                                    }
                                }
                            }
                        }
                        RibbonGroup("Columnas", showEndDivider = false) {
                            listOf(1, 2, 3).forEach { cols ->
                                RibbonActionButton(
                                    icon = Icons.Filled.ViewColumn,
                                    label = "$cols col.",
                                    accentColor = WriterBlue,
                                    active = document.columnCount == cols,
                                    onClick = { commitDoc(document.copy(columnCount = cols), "Columnas: $cols") }
                                )
                            }
                        }
                    }

                    4 -> { // REVISAR
                        RibbonGroup("Revisión") {
                            RibbonActionButton(
                                icon = Icons.Filled.Spellcheck,
                                label = "Ortografía",
                                accentColor = WriterBlue,
                                onClick = { showSpellCheckDialog = true }
                            )
                            RibbonActionButton(
                                icon = Icons.Filled.TextFields,
                                label = "Palabras",
                                accentColor = WriterBlue,
                                onClick = { showWordCountDialog = true }
                            )
                        }
                        RibbonGroup("Control de cambios") {
                            RibbonActionButton(
                                icon = Icons.Filled.TrackChanges,
                                label = if (document.trackChangesEnabled) "Activo" else "Registrar",
                                accentColor = WriterBlue,
                                active = document.trackChangesEnabled,
                                onClick = {
                                    commitDoc(document.copy(trackChangesEnabled = !document.trackChangesEnabled))
                                }
                            )
                            RibbonActionButton(
                                icon = Icons.Filled.CheckCircle,
                                label = "Aceptar",
                                accentColor = WriterBlue,
                                enabled = document.trackedChanges.isNotEmpty(),
                                onClick = { commitDoc(document.copy(trackedChanges = emptyList())) }
                            )
                            RibbonActionButton(
                                icon = Icons.Filled.Close,
                                label = "Rechazar",
                                accentColor = WriterBlue,
                                enabled = document.trackedChanges.isNotEmpty(),
                                onClick = {
                                    commitDoc(document.copy(trackedChanges = emptyList()))
                                    onUndo()
                                }
                            )
                        }
                        RibbonGroup("Comentarios") {
                            RibbonActionButton(
                                icon = Icons.Filled.AddComment,
                                label = "Insertar",
                                accentColor = WriterBlue,
                                onClick = { showCommentDialog = true }
                            )
                            RibbonActionButton(
                                icon = Icons.Filled.Visibility,
                                label = "Mostrar (${document.comments.size})",
                                accentColor = WriterBlue,
                                active = showCommentsStrip,
                                onClick = { showCommentsStrip = !showCommentsStrip }
                            )
                        }
                        RibbonGroup("Lectura, Voz e IA", showEndDivider = false) {
                            RibbonActionButton(
                                icon = Icons.AutoMirrored.Filled.ChromeReaderMode,
                                label = "Lectura",
                                accentColor = WriterBlue,
                                active = isReadingMode,
                                testTag = "writer_read_mode_btn",
                                onClick = { isReadingMode = true }
                            )
                            RibbonActionButton(
                                icon = if (ttsController.isSpeaking) Icons.Filled.Stop else Icons.AutoMirrored.Filled.VolumeUp,
                                label = if (ttsController.isSpeaking) "Detener" else "Escuchar",
                                accentColor = WriterBlue,
                                active = ttsController.isSpeaking,
                                testTag = "writer_tts_btn",
                                onClick = {
                                    if (ttsController.isSpeaking) {
                                        ttsController.stop()
                                    } else {
                                        ttsController.speak(extractPlainDocumentText(), onUnavailable = onMessage)
                                    }
                                }
                            )
                            RibbonActionButton(
                                icon = Icons.Filled.Mic,
                                label = "Dictar",
                                accentColor = WriterBlue,
                                testTag = "writer_dictate_btn",
                                onClick = { startVoiceDictation() }
                            )
                            RibbonActionButton(
                                icon = Icons.Filled.AutoAwesome,
                                label = "Asistente IA",
                                accentColor = WriterBlue,
                                testTag = "writer_ai_btn",
                                onClick = { showAiAssistantDialog = true }
                            )
                        }
                    }
                }
            }
        }

        // Indicadores contextuales (Clonar formato / Control de cambios / Formato pendiente)
        val hasPendingActive = pendingTypingStyle != null && globalRunSelection.collapsed && activeParagraph?.style != pendingTypingStyle
        if (formatPainterStyle != null || document.trackChangesEnabled || hasPendingActive) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(WriterBlue.copy(alpha = 0.10f))
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                when {
                    formatPainterStyle != null -> {
                        Text(
                            text = "Clonar formato activo: toca o selecciona texto destino para aplicar estilo",
                            style = MaterialTheme.typography.labelSmall,
                            color = WriterBlue,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "Cancelar",
                            style = MaterialTheme.typography.labelSmall,
                            color = WriterBlue,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.clickable { formatPainterStyle = null }
                        )
                    }
                    hasPendingActive -> {
                        Text(
                            text = "Formato activo para lo que escribas ahora",
                            style = MaterialTheme.typography.labelSmall,
                            color = WriterBlue,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "Restablecer",
                            style = MaterialTheme.typography.labelSmall,
                            color = WriterBlue,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.clickable { pendingTypingStyle = null }
                        )
                    }
                    document.trackChangesEnabled -> {
                        Text(
                            text = "Control de cambios activo • ${document.trackedChanges.size} revisión(es) registrada(s)",
                            style = MaterialTheme.typography.labelSmall,
                            color = WriterBlue,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        // 3. Lienzo paginado en hojas reales independientes (zoom estrictamente visual)
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(backdropColor)
                .detectTwoFingerPinchZoom(
                    currentZoomProvider = { latestZoom },
                    minZoom = 50f,
                    maxZoom = 300f,
                    onZoomChange = onZoomChange,
                    onPinchActiveChange = { isPinchingZoom = it }
                )
        ) {
            val viewportWidthDp = maxWidth
            val baseFitScale = ((viewportWidthDp.value - 24f).coerceAtLeast(220f) / paginated.pageWidthPt)
                .coerceIn(0.35f, 1.5f)
            val combinedVisualScale = baseFitScale * zoomScale
            val totalCm = (paginated.pageSize.widthMm(paginated.orientation) / 10f).roundToInt().coerceAtLeast(10)

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        if (openMenuIndex != null) onCloseMenu()
                    }
            ) {
                if (!isReadingMode) {
                    val rulerScaledWidth = (paginated.pageWidthPt * baseFitScale * zoomScale.coerceAtMost(1.25f)).dp
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        WriterCentimeterRuler(
                            totalCm = totalCm,
                            marginPt = paginated.marginPt,
                            pageWidthPt = paginated.pageWidthPt,
                            modifier = Modifier
                                .widthIn(max = rulerScaledWidth)
                                .fillMaxWidth()
                                .height(22.dp)
                        )
                    }
                }

                LazyColumn(
                    state = lazyListState,
                    contentPadding = PaddingValues(top = 6.dp, bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .testTag("writer_pages_lazy_column")
                ) {
                    itemsIndexed(
                        items = paginated.pages,
                        key = { idx, _ -> "page_${entity.id}_$idx" }
                    ) { pIdx, pageData ->
                        val isCurrentPage = pIdx == safeCurrentPage
                        // Contenedor desplazable horizontal cuando zoom visual supera ancho de pantalla
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(sharedHorizScroll)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) {
                                    if (openMenuIndex != null) onCloseMenu()
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .widthIn(min = viewportWidthDp)
                                    .padding(horizontal = 12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(modifier = Modifier.visualZoomLayout(combinedVisualScale)) {
                                    CompositionLocalProvider(
                                        LocalDensity provides Density(outerDensity.density, fontScale = 1f)
                                    ) {
                                        Surface(
                                            color = paperColor,
                                            shadowElevation = if (isCurrentPage) 6.dp else 4.dp,
                                            shape = RoundedCornerShape(3.dp),
                                            border = BorderStroke(
                                                width = if (isCurrentPage && paginated.pageCount > 1) 1.2.dp else 1.dp,
                                                color = if (isCurrentPage && paginated.pageCount > 1) {
                                                    WriterBlue.copy(alpha = 0.55f)
                                                } else {
                                                    MaterialTheme.colorScheme.outlineVariant
                                                }
                                            ),
                                            modifier = Modifier
                                                .requiredWidth(paginated.pageWidthPt.dp)
                                                .requiredHeight(paginated.pageHeightPt.dp)
                                                .aspectRatio(paginated.pageSize.aspectRatio(paginated.orientation))
                                                .clickable(
                                                    interactionSource = remember { MutableInteractionSource() },
                                                    indication = null
                                                ) {
                                                    currentPageIndex = pIdx
                                                }
                                                .testTag("writer_page_surface_$pIdx")
                                        ) {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .padding(paginated.marginPt.dp),
                                                verticalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                // Sin numeración ni pie automático dibujado sobre la hoja (Req. 2 y 3)
                                                if (document.columnCount > 1) {
                                                    val textRuns = pageData.flowItems.filterIsInstance<PageFlowItem.EditableTextRun>()
                                                    val nonRuns = pageData.flowItems.filter { it !is PageFlowItem.EditableTextRun }
                                                    if (textRuns.isNotEmpty()) {
                                                        val allSlices = textRuns.flatMap { it.slices }
                                                        val cols = document.columnCount.coerceIn(1, 3)
                                                        val perCol = ((allSlices.size + cols - 1) / cols).coerceAtLeast(1)
                                                        Row(
                                                            modifier = Modifier.fillMaxWidth(),
                                                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                                                        ) {
                                                            for (cIdx in 0 until cols) {
                                                                val colSlices = allSlices.drop(cIdx * perCol).take(perCol)
                                                                Box(modifier = Modifier.weight(1f)) {
                                                                    if (colSlices.isNotEmpty()) {
                                                                        val colRun = PageFlowItem.EditableTextRun(
                                                                            slices = colSlices,
                                                                            firstBlockIndex = colSlices.first().blockIndex,
                                                                            lastBlockIndex = colSlices.last().blockIndex,
                                                                            sliceKey = "p${pIdx}_c${cIdx}_${colSlices.first().blockIndex}"
                                                                        )
                                                                        val segParent = segments
                                                                            .filterIsInstance<DocumentFlowSegment.ParagraphRun>()
                                                                            .firstOrNull { colRun.firstBlockIndex in it.startBlockIndex until (it.startBlockIndex + it.paragraphs.size) }
                                                                        if (segParent != null) {
                                                                            val reqKey = "p${pIdx}_c${cIdx}_${colRun.firstBlockIndex}"
                                                                            val requester = focusRequesters.getOrPut(reqKey) { FocusRequester() }
                                                                            PaginatedSliceTextEditor(
                                                                                pageIndex = pIdx,
                                                                                run = colRun,
                                                                                parentRunStartBlock = segParent.startBlockIndex,
                                                                                parentParagraphs = segParent.paragraphs,
                                                                                sourceBlocksSynced = paginated.sourceBlocks == document.blocks,
                                                                                isDarkPaper = darkBackdrop,
                                                                                showFormattingMarks = showFormattingMarks,
                                                                                readOnly = isReadingMode,
                                                                                fillRemainingPage = false,
                                                                                focusRequester = requester,
                                                                                cursorBlockTarget = cursorBlockTarget,
                                                                                cursorTransferNonce = cursorTransferNonce,
                                                                                onFocused = {
                                                                                    isTextEditorFocused = true
                                                                                    currentPageIndex = pIdx
                                                                                },
                                                                                onFocusLost = { },
                                                                                onSelectionChanged = { sBlk, eBlk, runSel, prevSel, cursorChanged ->
                                                                                    activeStartBlockIdx = sBlk
                                                                                    activeEndBlockIdx = eBlk
                                                                                    activeRunStartBlock = segParent.startBlockIndex
                                                                                    globalRunSelection = runSel
                                                                                    currentPageIndex = pIdx
                                                                                    if (cursorChanged && runSel.collapsed) {
                                                                                        pendingTypingStyle = null
                                                                                    }
                                                                                    formatPainterStyle?.let { painter ->
                                                                                        val applySel = if (!runSel.collapsed) runSel else prevSel
                                                                                        if (!applySel.collapsed) {
                                                                                            val painted = WriterTextAndTableEngine.applyStyleToParagraphRunSelection(
                                                                                                segParent.paragraphs, applySel.min, applySel.max
                                                                                            ) { painter }
                                                                                            val m = document.blocks.toMutableList()
                                                                                            m.subList(segParent.startBlockIndex, segParent.startBlockIndex + segParent.paragraphs.size).clear()
                                                                                            m.addAll(segParent.startBlockIndex, painted)
                                                                                            commitDoc(document.copy(blocks = m), "Formato clonado")
                                                                                            formatPainterStyle = null
                                                                                        }
                                                                                    }
                                                                                },
                                                                                onDeltaEdit = { editPos, delCount, insStr, newSel ->
                                                                                    replaceGlobalRunSliceWithDelta(
                                                                                        segStartBlock = segParent.startBlockIndex,
                                                                                        prevRunBlocks = segParent.paragraphs,
                                                                                        editPosInRun = editPos,
                                                                                        deleteCount = delCount,
                                                                                        insertedText = insStr,
                                                                                        newSelectionInRun = newSel,
                                                                                        typingStyleOverride = pendingTypingStyle
                                                                                    )
                                                                                }
                                                                            )
                                                                        }
                                                                    }
                                                                }
                                                            }
                                                        }
                                                    }
                                                    nonRuns.forEach { item ->
                                                        RenderNonTextFlowItem(
                                                            item = item,
                                                            document = document,
                                                            safeStartIdx = safeStartIdx,
                                                            safeEndIdx = safeEndIdx,
                                                            activeTableCell = activeTableCells[(item as? PageFlowItem.TableBlockItem)?.blockIndex ?: -1],
                                                            onSelectBlock = { blkIdx ->
                                                                activeStartBlockIdx = blkIdx
                                                                activeEndBlockIdx = blkIdx
                                                                currentPageIndex = pIdx
                                                            },
                                                            onActiveCellChange = { blkIdx, r, c ->
                                                                activeTableCells[blkIdx] = r to c
                                                            },
                                                            onTableChange = { blkIdx, tbl -> applyTableMutation(blkIdx, tbl, "Tabla editada") },
                                                            onTableLongPressCell = { blkIdx, r, c ->
                                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                                activeTableCells[blkIdx] = r to c
                                                                tableContextTarget = Triple(blkIdx, r, c)
                                                            },
                                                            onDeleteTableRow = { blkIdx, tbl, r -> requestDeleteTableRow(blkIdx, tbl, r) },
                                                            onDeleteTableCol = { blkIdx, tbl, c -> requestDeleteTableColumn(blkIdx, tbl, c) },
                                                            onDeleteBlock = { blkIdx, label ->
                                                                val remaining = document.blocks.filterIndexed { i, _ -> i != blkIdx }
                                                                commitDoc(
                                                                    document.copy(blocks = remaining.ifEmpty { listOf(WriterBlock.Paragraph(text = "")) }),
                                                                    label
                                                                )
                                                            }
                                                        )
                                                    }
                                                } else {
                                                    pageData.flowItems.forEachIndexed { itemIdx, item ->
                                                        when (item) {
                                                            is PageFlowItem.EditableTextRun -> {
                                                                val segParent = segments
                                                                    .filterIsInstance<DocumentFlowSegment.ParagraphRun>()
                                                                    .firstOrNull { item.firstBlockIndex in it.startBlockIndex until (it.startBlockIndex + it.paragraphs.size) }
                                                                if (segParent != null) {
                                                                    val reqKey = "p${pIdx}_r${item.firstBlockIndex}"
                                                                    val requester = focusRequesters.getOrPut(reqKey) { FocusRequester() }
                                                                    val isLastOnPage = itemIdx == pageData.flowItems.lastIndex
                                                                    PaginatedSliceTextEditor(
                                                                        pageIndex = pIdx,
                                                                        run = item,
                                                                        parentRunStartBlock = segParent.startBlockIndex,
                                                                        parentParagraphs = segParent.paragraphs,
                                                                        sourceBlocksSynced = paginated.sourceBlocks == document.blocks,
                                                                        isDarkPaper = darkBackdrop,
                                                                        showFormattingMarks = showFormattingMarks,
                                                                        readOnly = isReadingMode,
                                                                        fillRemainingPage = isLastOnPage,
                                                                        focusRequester = requester,
                                                                        cursorBlockTarget = cursorBlockTarget,
                                                                        cursorTransferNonce = cursorTransferNonce,
                                                                        onFocused = {
                                                                            isTextEditorFocused = true
                                                                            currentPageIndex = pIdx
                                                                        },
                                                                        onFocusLost = { },
                                                                        onSelectionChanged = { sBlk, eBlk, runSel, _, cursorChanged ->
                                                                            activeStartBlockIdx = sBlk
                                                                            activeEndBlockIdx = eBlk
                                                                            activeRunStartBlock = segParent.startBlockIndex
                                                                            globalRunSelection = runSel
                                                                            currentPageIndex = pIdx
                                                                            if (cursorChanged && runSel.collapsed) {
                                                                                pendingTypingStyle = null
                                                                            }
                                                                            val painter = formatPainterStyle
                                                                            if (painter != null) {
                                                                                if (!runSel.collapsed) {
                                                                                    val painted = WriterTextAndTableEngine.applyStyleToParagraphRunSelection(
                                                                                        segParent.paragraphs, runSel.min, runSel.max
                                                                                    ) { painter }
                                                                                    val m = document.blocks.toMutableList()
                                                                                    m.subList(segParent.startBlockIndex, segParent.startBlockIndex + segParent.paragraphs.size).clear()
                                                                                    m.addAll(segParent.startBlockIndex, painted)
                                                                                    commitDoc(document.copy(blocks = m), "Formato clonado")
                                                                                    formatPainterStyle = null
                                                                                }
                                                                            }
                                                                        },
                                                                        onDeltaEdit = { editPos, delCount, insStr, newSel ->
                                                                            replaceGlobalRunSliceWithDelta(
                                                                                segStartBlock = segParent.startBlockIndex,
                                                                                prevRunBlocks = segParent.paragraphs,
                                                                                editPosInRun = editPos,
                                                                                deleteCount = delCount,
                                                                                insertedText = insStr,
                                                                                newSelectionInRun = newSel,
                                                                                typingStyleOverride = pendingTypingStyle
                                                                            )
                                                                        }
                                                                    )
                                                                }
                                                            }

                                                            else -> {
                                                                RenderNonTextFlowItem(
                                                                    item = item,
                                                                    document = document,
                                                                    safeStartIdx = safeStartIdx,
                                                                    safeEndIdx = safeEndIdx,
                                                                    activeTableCell = activeTableCells[(item as? PageFlowItem.TableBlockItem)?.blockIndex ?: -1],
                                                                    onSelectBlock = { blkIdx ->
                                                                        activeStartBlockIdx = blkIdx
                                                                        activeEndBlockIdx = blkIdx
                                                                        currentPageIndex = pIdx
                                                                    },
                                                                    onActiveCellChange = { blkIdx, r, c ->
                                                                        activeTableCells[blkIdx] = r to c
                                                                    },
                                                                    onTableChange = { blkIdx, tbl -> applyTableMutation(blkIdx, tbl, "Tabla editada") },
                                                                    onTableLongPressCell = { blkIdx, r, c ->
                                                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                                        activeTableCells[blkIdx] = r to c
                                                                        tableContextTarget = Triple(blkIdx, r, c)
                                                                    },
                                                                    onDeleteTableRow = { blkIdx, tbl, r -> requestDeleteTableRow(blkIdx, tbl, r) },
                                                                    onDeleteTableCol = { blkIdx, tbl, c -> requestDeleteTableColumn(blkIdx, tbl, c) },
                                                                    onDeleteBlock = { blkIdx, label ->
                                                                        val remaining = document.blocks.filterIndexed { i, _ -> i != blkIdx }
                                                                        commitDoc(
                                                                            document.copy(blocks = remaining.ifEmpty { listOf(WriterBlock.Paragraph(text = "")) }),
                                                                            label
                                                                        )
                                                                    }
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Tira opcional de comentarios bajo las hojas
                    if (showCommentsStrip && document.comments.isNotEmpty()) {
                        item(key = "comments_strip") {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .widthIn(max = 540.dp)
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "Comentarios del documento (${document.comments.size})",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = WriterBlue
                                    )
                                    document.comments.forEach { comment ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                                                .padding(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    comment.author,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = WriterBlue
                                                )
                                                Text(comment.text, style = MaterialTheme.typography.bodySmall)
                                            }
                                            IconButton(
                                                onClick = {
                                                    commitDoc(
                                                        document.copy(comments = document.comments.filterNot { it.id == comment.id })
                                                    )
                                                },
                                                modifier = Modifier.size(28.dp)
                                            ) {
                                                Icon(
                                                    Icons.Filled.DeleteOutline,
                                                    contentDescription = "Eliminar comentario",
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Panel lateral derecho colapsable
            androidx.compose.animation.AnimatedVisibility(
                visible = sidebarOpen,
                enter = slideInHorizontally { it },
                exit = slideOutHorizontally { it },
                modifier = Modifier.align(Alignment.CenterEnd)
            ) {
                OfficeSidebarPanel(
                    accentColor = WriterBlue,
                    onClose = { sidebarOpen = false },
                    propertiesContent = {
                        SidebarSectionHeader("Tipografía seleccionada", WriterBlue)
                        Text(
                            text = "${effectiveStyle.fontFamilyName} • ${effectiveStyle.fontSizeSp.roundToInt()} pt",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            WRITER_FONT_NAMES.take(8).forEach { f ->
                                RibbonPillButton(
                                    label = f,
                                    accentColor = WriterBlue,
                                    active = effectiveStyle.fontFamilyName == f,
                                    onClick = {
                                        applyInlineCharacterFormat("Fuente: $f") { st -> st.copy(fontFamilyName = f) }
                                    }
                                )
                            }
                        }
                        HorizontalDivider()
                        SidebarSectionHeader("Disposición de página", WriterBlue)
                        val marginCmStr = EsFormat.formatNumber(WriterPaginator.marginCmFromDp(document.pageMarginDp), 1)
                        Text(
                            text = "${document.pageSize.spanishLabel} • ${document.orientation.spanishLabel}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Columnas: ${document.columnCount} • Márgenes: $marginCmStr cm",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Páginas totales: ${paginated.pageCount}",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = WriterBlue
                        )
                        HorizontalDivider()
                        SidebarSectionHeader("Control de cambios", WriterBlue)
                        Text(
                            text = if (document.trackChangesEnabled) {
                                "Activo (${document.trackedChanges.size} entradas)"
                            } else {
                                "Desactivado"
                            },
                            style = MaterialTheme.typography.bodySmall
                        )
                        document.trackedChanges.takeLast(5).forEach { entry ->
                            Text(
                                text = "• ${entry.summary}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    stylesContent = {
                        SidebarSectionHeader("Galería de estilos", WriterBlue)
                        ParagraphKind.entries.forEach { kind ->
                            val selected = activeParagraph?.kind == kind
                            Surface(
                                onClick = {
                                    updateSelectedParagraphs("Estilo ${kind.spanishLabel}") { p ->
                                        p.copy(
                                            kind = kind,
                                            style = p.style.copy(
                                                fontSizeSp = kind.defaultFontSizeSp,
                                                bold = kind == ParagraphKind.HEADING_1 || kind == ParagraphKind.HEADING_2
                                            ),
                                            spans = emptyList()
                                        )
                                    }
                                },
                                shape = RoundedCornerShape(8.dp),
                                color = if (selected) WriterBlue.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) WriterBlue else MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                                    Text(
                                        text = kind.spanishLabel,
                                        fontWeight = if (kind == ParagraphKind.HEADING_1 || kind == ParagraphKind.HEADING_2) {
                                            FontWeight.Bold
                                        } else FontWeight.Medium,
                                        fontSize = kind.defaultFontSizeSp.coerceAtMost(18f).sp,
                                        color = if (selected) WriterBlue else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    },
                    navigatorContent = {
                        SidebarSectionHeader("Estructura del documento", WriterBlue)
                        val headings = document.blocks.mapIndexedNotNull { idx, b ->
                            if (b is WriterBlock.Paragraph &&
                                (b.kind == ParagraphKind.HEADING_1 ||
                                    b.kind == ParagraphKind.HEADING_2 ||
                                    b.kind == ParagraphKind.HEADING_3)
                            ) idx to b else null
                        }
                        if (headings.isEmpty()) {
                            Text(
                                "Sin encabezados todavía. Aplica Título 1 o Título 2.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            headings.forEach { (idx, h) ->
                                Surface(
                                    onClick = {
                                        activeStartBlockIdx = idx
                                        activeEndBlockIdx = idx
                                        cursorBlockTarget = idx to 0
                                        cursorTransferNonce++
                                    },
                                    shape = RoundedCornerShape(6.dp),
                                    color = if (idx == safeStartIdx) WriterBlue.copy(alpha = 0.14f) else Color.Transparent,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = h.text.ifBlank { "(Encabezado vacío)" },
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                        HorizontalDivider()
                        val tables = document.blocks.mapIndexedNotNull { idx, b ->
                            if (b is WriterBlock.Table) idx to b else null
                        }
                        SidebarSectionHeader("Tablas (${tables.size})", WriterBlue)
                        tables.forEachIndexed { pos, (idx, t) ->
                            Text(
                                text = "• Tabla ${pos + 1} (${t.rows.size} × ${t.rows.firstOrNull()?.size ?: 0})",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        activeStartBlockIdx = idx
                                        activeEndBlockIdx = idx
                                        val pIdx = paginated.pageIndexForBlockAndChar(idx, 0)
                                        scope.launch { lazyListState.animateScrollToItem(pIdx) }
                                    }
                                    .padding(vertical = 3.dp)
                            )
                        }
                        HorizontalDivider()
                        SidebarSectionHeader("Comentarios (${document.comments.size})", WriterBlue)
                        document.comments.forEach { c ->
                            Text(
                                text = "• ${c.author}: ${c.text}",
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                )
            }

            ZoomPercentageIndicatorOverlay(
                zoomPercent = zoomPercent,
                visible = showZoomHud,
                accentColor = WriterBlue,
                onResetZoom = { onZoomChange(100f) },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(12.dp)
            )
        }

        // 4. Barra de estado inferior: numeración "Página X de N", métricas y zoom con reset puntual 100 %
        OfficeStatusBarWithZoom(
            statusText = "Página ${safeCurrentPage + 1} de ${paginated.pageCount} • ${document.wordCount()} palabras • ${document.charCount()} car. • ${document.pageSize.shortLabel} • ${document.orientation.spanishLabel} • .${entity.formatExtension.uppercase()}",
            accentColor = WriterBlue,
            zoomPercent = zoomPercent,
            onZoomChange = {
                showZoomHud = true
                onZoomChange(it)
            }
        )
    }

    // ==================== MODAL BOTTOM SHEET CONTEXTUAL PARA TABLAS ====================

    tableContextTarget?.let { (tblBlockIdx, rIdx, cIdx) ->
        val targetTable = document.blocks.getOrNull(tblBlockIdx) as? WriterBlock.Table
        if (targetTable != null) {
            val colCount = targetTable.rows.maxOfOrNull { it.size } ?: 1
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ModalBottomSheet(
                onDismissRequest = { tableContextTarget = null },
                sheetState = sheetState
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "Tabla • Fila ${rIdx + 1}, Columna ${cIdx + 1}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = WriterBlue,
                        modifier = Modifier.padding(bottom = 6.dp)
                    )
                    ListItem(
                        headlineContent = { Text("Insertar fila arriba") },
                        leadingContent = { Icon(Icons.Filled.KeyboardArrowUp, null, tint = WriterBlue) },
                        modifier = Modifier.clickable {
                            tableContextTarget = null
                            applyTableMutation(
                                tblBlockIdx,
                                WriterTextAndTableEngine.insertTableRow(targetTable, rIdx, above = true),
                                "Fila insertada arriba"
                            )
                        }
                    )
                    ListItem(
                        headlineContent = { Text("Insertar fila abajo") },
                        leadingContent = { Icon(Icons.Filled.KeyboardArrowDown, null, tint = WriterBlue) },
                        modifier = Modifier.clickable {
                            tableContextTarget = null
                            applyTableMutation(
                                tblBlockIdx,
                                WriterTextAndTableEngine.insertTableRow(targetTable, rIdx, above = false),
                                "Fila insertada abajo"
                            )
                        }
                    )
                    ListItem(
                        headlineContent = { Text("Insertar columna izquierda") },
                        leadingContent = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, null, tint = WriterBlue) },
                        modifier = Modifier.clickable {
                            tableContextTarget = null
                            applyTableMutation(
                                tblBlockIdx,
                                WriterTextAndTableEngine.insertTableColumn(targetTable, cIdx, left = true),
                                "Columna insertada a la izquierda"
                            )
                        }
                    )
                    ListItem(
                        headlineContent = { Text("Insertar columna derecha") },
                        leadingContent = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = WriterBlue) },
                        modifier = Modifier.clickable {
                            tableContextTarget = null
                            applyTableMutation(
                                tblBlockIdx,
                                WriterTextAndTableEngine.insertTableColumn(targetTable, cIdx, left = false),
                                "Columna insertada a la derecha"
                            )
                        }
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    ListItem(
                        headlineContent = {
                            Text(
                                "Eliminar fila",
                                color = if (targetTable.rows.size > 1) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        leadingContent = {
                            Icon(
                                Icons.Filled.DeleteOutline,
                                null,
                                tint = if (targetTable.rows.size > 1) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        modifier = Modifier.clickable {
                            tableContextTarget = null
                            requestDeleteTableRow(tblBlockIdx, targetTable, rIdx)
                        }
                    )
                    ListItem(
                        headlineContent = {
                            Text(
                                "Eliminar columna",
                                color = if (colCount > 1) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        leadingContent = {
                            Icon(
                                Icons.Filled.DeleteSweep,
                                null,
                                tint = if (colCount > 1) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        modifier = Modifier.clickable {
                            tableContextTarget = null
                            requestDeleteTableColumn(tblBlockIdx, targetTable, cIdx)
                        }
                    )
                    Spacer(Modifier.height(14.dp))
                }
            }
        } else {
            tableContextTarget = null
        }
    }

    pendingTableDeleteConfirm?.let { (tblBlockIdx, targetIdx, isRow) ->
        val tbl = document.blocks.getOrNull(tblBlockIdx) as? WriterBlock.Table
        AlertDialog(
            onDismissRequest = { pendingTableDeleteConfirm = null },
            title = { Text(if (isRow) "Eliminar fila" else "Eliminar columna") },
            text = {
                Text(
                    if (isRow) "¿Eliminar esta fila (${targetIdx + 1})? Se perderá su contenido."
                    else "¿Eliminar esta columna (${targetIdx + 1})? Se perderá su contenido."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingTableDeleteConfirm = null
                        if (tbl != null) {
                            val res = if (isRow) {
                                WriterTextAndTableEngine.deleteTableRow(tbl, targetIdx)
                            } else {
                                WriterTextAndTableEngine.deleteTableColumn(tbl, targetIdx)
                            }
                            res.onSuccess {
                                applyTableMutation(
                                    tblBlockIdx,
                                    it,
                                    if (isRow) "Fila eliminada de tabla" else "Columna eliminada de tabla"
                                )
                            }.onFailure {
                                onMessage(it.localizedMessage ?: "No se pudo eliminar.")
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Eliminar") }
            },
            dismissButton = {
                TextButton(onClick = { pendingTableDeleteConfirm = null }) { Text("Cancelar") }
            }
        )
    }

    // ==================== RESTO DE DIÁLOGOS DE WRITER ====================

    if (showTablePickerDialog) {
        VisualTableGridPickerDialog(
            onDismiss = { showTablePickerDialog = false },
            onSelectSize = { rows, cols ->
                showTablePickerDialog = false
                val tableRows = List(rows) { r ->
                    List(cols) { c -> if (r == 0) "Columna ${c + 1}" else "" }
                }
                insertBlockAfterCursor(
                    WriterBlock.Table(rows = tableRows, hasHeaderRow = true),
                    "Tabla ${rows}×${cols} insertada"
                )
            }
        )
    }

    if (showLinkDialog) {
        var label by remember { mutableStateOf("") }
        var url by remember { mutableStateOf("https://") }
        AlertDialog(
            onDismissRequest = { showLinkDialog = false },
            title = { Text("Insertar enlace") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = label,
                        onValueChange = { label = it },
                        label = { Text("Texto visible") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = url,
                        onValueChange = { url = it },
                        label = { Text("Dirección URL") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showLinkDialog = false
                        val linkText = if (label.isNotBlank()) "$label ($url)" else url
                        insertTextAtCursor(linkText, "Enlace insertado")
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = WriterBlue)
                ) { Text("Insertar") }
            },
            dismissButton = { TextButton(onClick = { showLinkDialog = false }) { Text("Cancelar") } }
        )
    }

    if (showCommentDialog) {
        var commentText by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCommentDialog = false },
            title = { Text("Insertar comentario") },
            text = {
                OutlinedTextField(
                    value = commentText,
                    onValueChange = { commentText = it },
                    label = { Text("Nota o revisión") },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (commentText.isNotBlank()) {
                            commitDoc(
                                document.copy(
                                    comments = document.comments + WriterComment(
                                        author = document.author,
                                        text = commentText.trim(),
                                        blockId = activeParagraph?.id
                                    )
                                ),
                                "Comentario añadido"
                            )
                            showCommentsStrip = true
                        }
                        showCommentDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = WriterBlue)
                ) { Text("Guardar") }
            },
            dismissButton = { TextButton(onClick = { showCommentDialog = false }) { Text("Cancelar") } }
        )
    }

    if (showSpecialCharsDialog) {
        AlertDialog(
            onDismissRequest = { showSpecialCharsDialog = false },
            title = { Text("Caracteres especiales") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SPECIAL_CHARS.chunked(5).forEach { rowChars ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            rowChars.forEach { sym ->
                                Surface(
                                    onClick = {
                                        showSpecialCharsDialog = false
                                        insertTextAtCursor(sym, "Símbolo $sym")
                                    },
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(42.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(sym, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showSpecialCharsDialog = false }) { Text("Cerrar") } }
        )
    }

    if (showWordCountDialog) {
        val paragraphCount = document.blocks.count { it is WriterBlock.Paragraph }
        val tableCount = document.blocks.count { it is WriterBlock.Table }
        val imageCount = document.blocks.count { it is WriterBlock.Image }
        AlertDialog(
            onDismissRequest = { showWordCountDialog = false },
            title = { Text("Estadísticas del documento") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Páginas: ${paginated.pageCount}", fontWeight = FontWeight.SemiBold, color = WriterBlue)
                    Text("Palabras: ${document.wordCount()}", fontWeight = FontWeight.SemiBold)
                    Text("Caracteres (con espacios): ${document.charCount()}")
                    Text("Párrafos: $paragraphCount")
                    Text("Tablas: $tableCount")
                    Text("Imágenes: $imageCount")
                    Text("Comentarios: ${document.comments.size}")
                }
            },
            confirmButton = { TextButton(onClick = { showWordCountDialog = false }) { Text("Cerrar") } }
        )
    }

    if (showSpellCheckDialog) {
        val issues = remember(document.blocks) {
            val found = mutableListOf<String>()
            document.blocks.filterIsInstance<WriterBlock.Paragraph>().forEachIndexed { idx, p ->
                if (p.text.contains("  ")) {
                    found.add("Párrafo ${idx + 1}: contiene espacios dobles.")
                }
                val trimmed = p.text.trim()
                if (trimmed.isNotEmpty() && trimmed.first().isLowerCase()) {
                    found.add("Párrafo ${idx + 1}: comienza en minúscula («${trimmed.take(18)}…»).")
                }
                val normalizedUnits = EsFormat.normalizeMetricUnitSpacing(p.text)
                if (normalizedUnits != p.text) {
                    found.add("Párrafo ${idx + 1}: falta espacio entre número y unidad métrica/símbolo.")
                }
            }
            found
        }
        AlertDialog(
            onDismissRequest = { showSpellCheckDialog = false },
            title = { Text("Revisión ortográfica (Español ES)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (issues.isEmpty()) {
                        Text("No se detectaron problemas ortográficos ni de formato en el documento.")
                    } else {
                        issues.forEach { msg ->
                            Text("• $msg", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            },
            confirmButton = {
                if (issues.isNotEmpty()) {
                    Button(
                        onClick = {
                            val fixed = document.blocks.map { b ->
                                if (b is WriterBlock.Paragraph) {
                                    val cleaned = EsFormat.normalizeMetricUnitSpacing(
                                        b.text.replace(Regex(" {2,}"), " ")
                                            .replaceFirstChar { ch -> if (ch.isLowerCase()) ch.uppercase() else ch.toString() }
                                    )
                                    b.copy(text = cleaned)
                                } else b
                            }
                            commitDoc(document.copy(blocks = fixed), "Ortografía corregida")
                            showSpellCheckDialog = false
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = WriterBlue)
                    ) { Text("Corregir todo") }
                } else {
                    TextButton(onClick = { showSpellCheckDialog = false }) { Text("Aceptar") }
                }
            },
            dismissButton = {
                if (issues.isNotEmpty()) {
                    TextButton(onClick = { showSpellCheckDialog = false }) { Text("Cerrar") }
                }
            }
        )
    }

    if (showAiAssistantDialog) {
        TextAiAssistantDialog(
            title = "Asistente IA de Writer",
            sourceText = extractPlainDocumentText(),
            accentColor = WriterBlue,
            canModifyDocument = true,
            hasSelectionOrCursor = !globalRunSelection.collapsed || activeRunText.isNotEmpty(),
            onDismiss = { showAiAssistantDialog = false },
            onAppendResult = { aiText ->
                showAiAssistantDialog = false
                appendAiTextAtDocumentEnd(aiText)
            },
            onReplaceResult = { aiText ->
                showAiAssistantDialog = false
                replaceDocumentWithAiText(aiText)
            },
            onInsertAtSelection = { aiText ->
                showAiAssistantDialog = false
                insertTextAtCursor(EsFormat.normalizeMetricUnitSpacing(aiText), "Texto generado por IA en selección")
            },
            onCopiedMessage = onMessage
        )
    }

    if (showUnsavedExitDialog) {
        AlertDialog(
            onDismissRequest = { showUnsavedExitDialog = false },
            title = { Text("¿Guardar cambios antes de salir?") },
            text = {
                Text("Tienes cambios sin guardar en «${document.title}». ¿Deseas guardarlos antes de cerrar el editor?")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showUnsavedExitDialog = false
                        onSave()
                        onBack()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = WriterBlue),
                    modifier = Modifier.testTag("unsaved_save_exit_btn")
                ) {
                    Text("Guardar y salir")
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(
                        onClick = { showUnsavedExitDialog = false }
                    ) {
                        Text("Cancelar")
                    }
                    TextButton(
                        onClick = {
                            showUnsavedExitDialog = false
                            onDiscardAndBack()
                        },
                        modifier = Modifier.testTag("unsaved_discard_exit_btn")
                    ) {
                        Text("Salir sin guardar", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        )
    }
}

@Composable
private fun PaginatedSliceTextEditor(
    pageIndex: Int,
    run: PageFlowItem.EditableTextRun,
    parentRunStartBlock: Int,
    parentParagraphs: List<WriterBlock.Paragraph>,
    sourceBlocksSynced: Boolean,
    isDarkPaper: Boolean,
    showFormattingMarks: Boolean,
    readOnly: Boolean,
    fillRemainingPage: Boolean,
    focusRequester: FocusRequester,
    cursorBlockTarget: Pair<Int, Int>,
    cursorTransferNonce: Int,
    onFocused: () -> Unit,
    onFocusLost: () -> Unit,
    onSelectionChanged: (
        startBlockIdx: Int,
        endBlockIdx: Int,
        globalSelection: TextRange,
        prevSelection: TextRange,
        cursorMovedWithoutTextEdit: Boolean
    ) -> Unit,
    onDeltaEdit: (editPosInRun: Int, deleteCount: Int, insertedStr: String, newGlobalSel: TextRange) -> Unit
) {
    val firstSlice = run.slices.first()
    val lastSlice = run.slices.last()
    val globalSliceStart = remember(parentParagraphs, parentRunStartBlock, firstSlice) {
        runOffsetFromBlockAndLocalOffset(
            parentParagraphs,
            parentRunStartBlock,
            firstSlice.blockIndex,
            firstSlice.sliceStartInParagraph
        )
    }
    val sliceText = run.joinedSliceText

    var fieldValue by remember(pageIndex, run.firstBlockIndex) {
        mutableStateOf(TextFieldValue(sliceText))
    }
    var lastHandledNonce by remember(pageIndex, run.firstBlockIndex) {
        mutableIntStateOf(cursorTransferNonce)
    }

    LaunchedEffect(sliceText, sourceBlocksSynced, cursorTransferNonce, cursorBlockTarget) {
        val forceTransfer = cursorTransferNonce != lastHandledNonce
        if (forceTransfer) {
            lastHandledNonce = cursorTransferNonce
            val (tBlk, tLocal) = cursorBlockTarget
            val inSlice = run.slices.any {
                it.blockIndex == tBlk && tLocal in it.sliceStartInParagraph..it.sliceEndInParagraph
            }
            if (inSlice) {
                val targetInRun = runOffsetFromBlockAndLocalOffset(parentParagraphs, parentRunStartBlock, tBlk, tLocal)
                val localSel = (targetInRun - globalSliceStart).coerceIn(0, sliceText.length)
                fieldValue = TextFieldValue(text = sliceText, selection = TextRange(localSel))
                return@LaunchedEffect
            }
        }
        if (sourceBlocksSynced && fieldValue.text != sliceText) {
            val safeS = fieldValue.selection.start.coerceIn(0, sliceText.length)
            val safeE = fieldValue.selection.end.coerceIn(0, sliceText.length)
            fieldValue = TextFieldValue(text = sliceText, selection = TextRange(safeS, safeE))
        }
    }

    val codeBg = MaterialTheme.colorScheme.surfaceContainerLow
    val visualTransformation = remember(run.slices, sliceText, isDarkPaper, showFormattingMarks, codeBg) {
        PaginatedSliceVisualTransformation(
            slices = run.slices,
            expectedSliceText = sliceText,
            isDarkPaper = isDarkPaper,
            showFormattingMarks = showFormattingMarks,
            codeBgColor = codeBg
        )
    }

    val defaultInk = if (isDarkPaper) Color(0xFFE8ECF2) else Color(0xFF171C24)

    BasicTextField(
        value = fieldValue,
        readOnly = readOnly,
        onValueChange = { nextValue ->
            val oldText = fieldValue.text
            val oldSel = fieldValue.selection
            val textChanged = !readOnly && nextValue.text != oldText
            fieldValue = nextValue

            val globalSel = TextRange(
                (globalSliceStart + nextValue.selection.start).coerceAtLeast(0),
                (globalSliceStart + nextValue.selection.end).coerceAtLeast(0)
            )
            val prevGlobalSel = TextRange(
                (globalSliceStart + oldSel.start).coerceAtLeast(0),
                (globalSliceStart + oldSel.end).coerceAtLeast(0)
            )

            if (textChanged) {
                // Calcular delta mínimo dentro de oldText -> nextValue.text
                var prefix = 0
                val maxPre = minOf(oldSel.min.coerceIn(0, oldText.length), nextValue.text.length)
                while (prefix < maxPre && oldText[prefix] == nextValue.text[prefix]) {
                    prefix++
                }
                if (prefix == maxPre) {
                    val limit = minOf(oldText.length, nextValue.text.length)
                    while (prefix < limit && oldText[prefix] == nextValue.text[prefix]) prefix++
                }
                var suffix = 0
                val remOld = oldText.length - prefix
                val remNew = nextValue.text.length - prefix
                val maxSuf = minOf(remOld, remNew)
                while (suffix < maxSuf && oldText[oldText.length - 1 - suffix] == nextValue.text[nextValue.text.length - 1 - suffix]) {
                    suffix++
                }
                val delCount = (oldText.length - prefix - suffix).coerceAtLeast(0)
                val insStr = nextValue.text.substring(prefix, (nextValue.text.length - suffix).coerceAtLeast(prefix))
                onDeltaEdit(globalSliceStart + prefix, delCount, insStr, globalSel)
            } else {
                val cursorMoved = oldSel != nextValue.selection
                val (sBlk, _) = blockIndexAndLocalOffsetFromRunOffset(parentParagraphs, parentRunStartBlock, globalSel.min)
                val (eBlk, _) = blockIndexAndLocalOffsetFromRunOffset(parentParagraphs, parentRunStartBlock, globalSel.max)
                onSelectionChanged(sBlk, eBlk, globalSel, prevGlobalSel, cursorMoved)
            }
        },
        textStyle = TextStyle(
            color = defaultInk,
            fontSize = 14.sp,
            lineHeight = 19.6.sp,
            fontFamily = officeFontFamilyByName("Roboto")
        ),
        cursorBrush = SolidColor(WriterBlue),
        visualTransformation = visualTransformation,
        modifier = Modifier
            .fillMaxWidth()
            .then(if (fillRemainingPage) Modifier.heightIn(min = 240.dp) else Modifier.heightIn(min = 28.dp))
            .focusRequester(focusRequester)
            .onFocusChanged { focusState ->
                if (focusState.isFocused) {
                    onFocused()
                    val globalSel = TextRange(
                        (globalSliceStart + fieldValue.selection.start).coerceAtLeast(0),
                        (globalSliceStart + fieldValue.selection.end).coerceAtLeast(0)
                    )
                    val (sBlk, _) = blockIndexAndLocalOffsetFromRunOffset(parentParagraphs, parentRunStartBlock, globalSel.min)
                    val (eBlk, _) = blockIndexAndLocalOffsetFromRunOffset(parentParagraphs, parentRunStartBlock, globalSel.max)
                    onSelectionChanged(sBlk, eBlk, globalSel, globalSel, false)
                } else {
                    onFocusLost()
                }
            }
            .onPreviewKeyEvent { evt ->
                if (evt.type == KeyEventType.KeyDown &&
                    evt.key == Key.Backspace &&
                    !readOnly &&
                    fieldValue.selection.collapsed &&
                    fieldValue.selection.start == 0 &&
                    globalSliceStart > 0
                ) {
                    val delPos = (globalSliceStart - 1).coerceAtLeast(0)
                    onDeltaEdit(delPos, 1, "", TextRange(delPos))
                    true
                } else {
                    false
                }
            }
            .testTag("writer_page_editor_${pageIndex}_${run.firstBlockIndex}"),
        decorationBox = { inner ->
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (fillRemainingPage) Modifier.heightIn(min = 240.dp) else Modifier.heightIn(min = 28.dp))
            ) {
                if (pageIndex == 0 && run.firstBlockIndex == 0 && fieldValue.text.isEmpty() && firstSlice.sliceStartInParagraph == 0) {
                    Text(
                        text = "Empieza a escribir tu documento…",
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                    )
                }
                inner()
            }
        }
    )
}

@Composable
private fun RenderNonTextFlowItem(
    item: PageFlowItem,
    document: WriterDocument,
    safeStartIdx: Int,
    safeEndIdx: Int,
    activeTableCell: Pair<Int, Int>?,
    onSelectBlock: (Int) -> Unit,
    onActiveCellChange: (blockIndex: Int, row: Int, col: Int) -> Unit,
    onTableChange: (blockIndex: Int, WriterBlock.Table) -> Unit,
    onTableLongPressCell: (blockIndex: Int, row: Int, col: Int) -> Unit,
    onDeleteTableRow: (blockIndex: Int, WriterBlock.Table, rowIndex: Int) -> Unit,
    onDeleteTableCol: (blockIndex: Int, WriterBlock.Table, colIndex: Int) -> Unit,
    onDeleteBlock: (blockIndex: Int, summary: String) -> Unit
) {
    when (item) {
        is PageFlowItem.TableBlockItem -> {
            WriterInlineTableEditor(
                blockIndex = item.blockIndex,
                table = item.table,
                isSelected = item.blockIndex in safeStartIdx..safeEndIdx,
                activeCell = activeTableCell,
                onSelect = { onSelectBlock(item.blockIndex) },
                onActiveCellChange = { r, c -> onActiveCellChange(item.blockIndex, r, c) },
                onTableChange = { newTable -> onTableChange(item.blockIndex, newTable) },
                onLongPressCell = { r, c -> onTableLongPressCell(item.blockIndex, r, c) },
                onDeleteRow = { r -> onDeleteTableRow(item.blockIndex, item.table, r) },
                onDeleteCol = { c -> onDeleteTableCol(item.blockIndex, item.table, c) },
                onDeleteTable = { onDeleteBlock(item.blockIndex, "Tabla eliminada") }
            )
        }

        is PageFlowItem.PageBreakMarkerItem -> {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSelectBlock(item.blockIndex) }
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HorizontalDivider(
                    modifier = Modifier.weight(1f),
                    color = WriterBlue.copy(alpha = 0.45f)
                )
                Text(
                    text = "Salto de página",
                    style = MaterialTheme.typography.labelSmall,
                    color = WriterBlue
                )
                HorizontalDivider(
                    modifier = Modifier.weight(1f),
                    color = WriterBlue.copy(alpha = 0.45f)
                )
                IconButton(
                    onClick = { onDeleteBlock(item.blockIndex, "Salto eliminado") },
                    modifier = Modifier.size(22.dp)
                ) {
                    Icon(Icons.Filled.Close, contentDescription = "Quitar salto", modifier = Modifier.size(14.dp))
                }
            }
        }

        is PageFlowItem.ImageBlockItem -> {
            WriterInlineImageBlock(
                image = item.image,
                isSelected = item.blockIndex in safeStartIdx..safeEndIdx,
                onSelect = { onSelectBlock(item.blockIndex) },
                onDelete = { onDeleteBlock(item.blockIndex, "Imagen eliminada") }
            )
        }

        is PageFlowItem.EditableTextRun -> Unit
    }
}

@Composable
private fun WriterInlineImageBlock(
    image: WriterBlock.Image,
    isSelected: Boolean,
    onSelect: () -> Unit,
    onDelete: () -> Unit
) {
    val bitmap = remember(image.imagePath) {
        runCatching {
            val file = java.io.File(image.imagePath)
            if (file.exists()) BitmapFactory.decodeFile(file.absolutePath) else null
        }.getOrNull()
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
            .clip(RoundedCornerShape(8.dp))
            .border(
                width = if (isSelected) 1.5.dp else 1.dp,
                color = if (isSelected) WriterBlue else MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(8.dp)
            )
            .clickable { onSelect() }
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = image.caption.ifBlank { "Imagen incrustada en el documento" },
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 100.dp, max = 380.dp)
                        .clip(RoundedCornerShape(6.dp))
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(100.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerLow),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Imagen no disponible",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (image.isFromOcr) {
                Surface(
                    color = WriterBlue.copy(alpha = 0.88f),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                ) {
                    Text(
                        text = "OCR",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }

            IconButton(
                onClick = onDelete,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.85f))
            ) {
                Icon(
                    imageVector = Icons.Filled.DeleteOutline,
                    contentDescription = "Eliminar imagen",
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        if (image.caption.isNotBlank()) {
            Text(
                text = image.caption,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun WriterInlineTableEditor(
    blockIndex: Int,
    table: WriterBlock.Table,
    isSelected: Boolean,
    activeCell: Pair<Int, Int>?,
    onSelect: () -> Unit,
    onActiveCellChange: (row: Int, col: Int) -> Unit,
    onTableChange: (WriterBlock.Table) -> Unit,
    onLongPressCell: (row: Int, col: Int) -> Unit,
    onDeleteRow: (rowIndex: Int) -> Unit,
    onDeleteCol: (colIndex: Int) -> Unit,
    onDeleteTable: () -> Unit
) {
    val activeRow = activeCell?.first?.coerceIn(0, (table.rows.size - 1).coerceAtLeast(0)) ?: 0
    val colCount = table.rows.maxOfOrNull { it.size }?.coerceAtLeast(1) ?: 1
    val activeCol = activeCell?.second?.coerceIn(0, colCount - 1) ?: 0

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .border(
                width = if (isSelected) 1.5.dp else 1.dp,
                color = if (isSelected) WriterBlue else MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(6.dp)
            )
            .padding(4.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        table.rows.forEachIndexed { rIdx, row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                row.forEachIndexed { cIdx, cellText ->
                    val isHeader = table.hasHeaderRow && rIdx == 0
                    val isFocusedCell = isSelected && activeRow == rIdx && activeCol == cIdx
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .background(
                                when {
                                    isFocusedCell -> WriterBlue.copy(alpha = 0.08f)
                                    isHeader -> WriterBlue.copy(alpha = 0.12f)
                                    else -> Color.Transparent
                                }
                            )
                            .border(
                                width = if (isFocusedCell) 1.dp else 0.5.dp,
                                color = if (isFocusedCell) WriterBlue else MaterialTheme.colorScheme.outlineVariant
                            )
                            .pointerInput(blockIndex, rIdx, cIdx) {
                                awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                                    val timeoutMs = viewConfiguration.longPressTimeoutMillis
                                    val slop = viewConfiguration.touchSlop
                                    val startTime = down.uptimeMillis
                                    var triggered = false
                                    while (true) {
                                        val event = awaitPointerEvent(PointerEventPass.Initial)
                                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                        if (!change.pressed) break
                                        if ((change.position - down.position).getDistance() > slop) break
                                        if (!triggered && change.uptimeMillis - startTime >= timeoutMs) {
                                            triggered = true
                                            change.consume()
                                            onSelect()
                                            onActiveCellChange(rIdx, cIdx)
                                            onLongPressCell(rIdx, cIdx)
                                            break
                                        }
                                    }
                                }
                            }
                    ) {
                        BasicTextField(
                            value = cellText,
                            onValueChange = { updatedText ->
                                onSelect()
                                onActiveCellChange(rIdx, cIdx)
                                val newRows = table.rows.mapIndexed { rr, existingRow ->
                                    if (rr == rIdx) {
                                        existingRow.mapIndexed { cc, existingCell ->
                                            if (cc == cIdx) updatedText else existingCell
                                        }
                                    } else existingRow
                                }
                                onTableChange(table.copy(rows = newRows))
                            },
                            textStyle = TextStyle(
                                color = MaterialTheme.colorScheme.onSurface,
                                fontSize = 12.sp,
                                fontWeight = if (isHeader) FontWeight.Bold else FontWeight.Normal
                            ),
                            cursorBrush = SolidColor(WriterBlue),
                            modifier = Modifier
                                .fillMaxWidth()
                                .onFocusChanged {
                                    if (it.isFocused) {
                                        onSelect()
                                        onActiveCellChange(rIdx, cIdx)
                                    }
                                }
                                .padding(6.dp)
                                .testTag("writer_table_${blockIndex}_cell_${rIdx}_${cIdx}")
                        )
                    }
                }
            }
        }
        if (isSelected) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedButton(
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                    onClick = {
                        onTableChange(WriterTextAndTableEngine.insertTableRow(table, activeRow, above = false))
                    },
                    modifier = Modifier.testTag("writer_table_add_row_$blockIndex")
                ) { Text("+ Fila", fontSize = 11.sp) }
                OutlinedButton(
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                    enabled = table.rows.size > 1,
                    onClick = { onDeleteRow(activeRow) },
                    modifier = Modifier.testTag("writer_table_del_row_$blockIndex")
                ) { Text("− Fila", fontSize = 11.sp) }
                OutlinedButton(
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                    onClick = {
                        onTableChange(WriterTextAndTableEngine.insertTableColumn(table, activeCol, left = false))
                    },
                    modifier = Modifier.testTag("writer_table_add_col_$blockIndex")
                ) { Text("+ Columna", fontSize = 11.sp) }
                OutlinedButton(
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                    enabled = colCount > 1,
                    onClick = { onDeleteCol(activeCol) },
                    modifier = Modifier.testTag("writer_table_del_col_$blockIndex")
                ) { Text("− Columna", fontSize = 11.sp) }
                IconButton(onClick = onDeleteTable, modifier = Modifier.size(30.dp)) {
                    Icon(Icons.Filled.DeleteOutline, contentDescription = "Eliminar tabla", modifier = Modifier.size(17.dp))
                }
            }
        }
    }
}

/**
 * Regla superior graduada en centímetros dibujada con Canvas acorde al ancho real del papel seleccionado.
 */
@Composable
private fun WriterCentimeterRuler(
    totalCm: Int,
    marginPt: Float,
    pageWidthPt: Float,
    modifier: Modifier = Modifier
) {
    val surfaceBg = MaterialTheme.colorScheme.surfaceContainerLowest
    val marginShade = MaterialTheme.colorScheme.surfaceContainerHigh
    val tickColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
    val borderColor = MaterialTheme.colorScheme.outlineVariant

    Surface(
        color = surfaceBg,
        shape = RoundedCornerShape(3.dp),
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val marginFraction = (marginPt / pageWidthPt.coerceAtLeast(1f)).coerceIn(0.02f, 0.25f)
            val marginPx = marginFraction * size.width
            drawRect(color = marginShade, topLeft = Offset.Zero, size = Size(marginPx, size.height))
            drawRect(
                color = marginShade,
                topLeft = Offset(size.width - marginPx, 0f),
                size = Size(marginPx, size.height)
            )
            val stepPx = size.width / totalCm.toFloat().coerceAtLeast(1f)
            for (cm in 0..totalCm) {
                val x = cm * stepPx
                drawLine(
                    color = tickColor,
                    start = Offset(x, size.height * 0.35f),
                    end = Offset(x, size.height),
                    strokeWidth = 1.5f
                )
                if (cm < totalCm) {
                    val halfX = x + stepPx * 0.5f
                    drawLine(
                        color = tickColor.copy(alpha = 0.5f),
                        start = Offset(halfX, size.height * 0.62f),
                        end = Offset(halfX, size.height),
                        strokeWidth = 1f
                    )
                }
            }
        }
    }
}

@Composable
private fun VisualTableGridPickerDialog(
    onDismiss: () -> Unit,
    onSelectSize: (rows: Int, cols: Int) -> Unit
) {
    var selectedRows by remember { mutableIntStateOf(3) }
    var selectedCols by remember { mutableIntStateOf(3) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Insertar tabla ($selectedRows × $selectedCols)") },
        text = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    "Selecciona filas y columnas en la cuadrícula:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (r in 1..5) {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            for (c in 1..5) {
                                val highlighted = r <= selectedRows && c <= selectedCols
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(
                                            if (highlighted) WriterBlue.copy(alpha = 0.25f)
                                            else MaterialTheme.colorScheme.surfaceContainerLow
                                        )
                                        .border(
                                            width = 1.dp,
                                            color = if (highlighted) WriterBlue else MaterialTheme.colorScheme.outlineVariant,
                                            shape = RoundedCornerShape(4.dp)
                                        )
                                        .clickable {
                                            selectedRows = r
                                            selectedCols = c
                                        }
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSelectSize(selectedRows, selectedCols) },
                colors = ButtonDefaults.buttonColors(containerColor = WriterBlue)
            ) {
                Text("Insertar ${selectedRows}×${selectedCols}")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}
