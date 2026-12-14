package com.example.ui.editors

import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ChromeReaderMode
import androidx.compose.material.icons.automirrored.filled.FormatAlignLeft
import androidx.compose.material.icons.automirrored.filled.FormatAlignRight
import androidx.compose.material.icons.automirrored.filled.FormatIndentDecrease
import androidx.compose.material.icons.automirrored.filled.FormatIndentIncrease
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.FormatAlignCenter
import androidx.compose.material.icons.filled.FormatAlignJustify
import androidx.compose.material.icons.filled.FormatBold
import androidx.compose.material.icons.filled.FormatClear
import androidx.compose.material.icons.filled.FormatColorFill
import androidx.compose.material.icons.filled.FormatColorText
import androidx.compose.material.icons.filled.FormatItalic
import androidx.compose.material.icons.filled.FormatLineSpacing
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.FormatPaint
import androidx.compose.material.icons.filled.FormatStrikethrough
import androidx.compose.material.icons.filled.FormatUnderlined
import androidx.compose.material.icons.filled.InsertPageBreak
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.NoteAdd
import androidx.compose.material.icons.filled.Numbers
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.DocumentEntity
import com.example.model.DocumentFormat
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
import com.example.ui.components.RibbonPillButton
import com.example.ui.components.SidebarSectionHeader
import com.example.ui.components.TextAiAssistantDialog
import com.example.ui.components.ZoomPercentageIndicatorOverlay
import com.example.ui.components.detectTwoFingerPinchZoom
import com.example.ui.components.parseHexColor
import com.example.ui.components.rememberNexoDeskTtsController
import com.example.ui.components.rememberVoiceDictationLauncher
import com.example.ui.theme.CanvasBackdropDark
import com.example.ui.theme.CanvasBackdropLight
import com.example.ui.theme.PaperDark
import com.example.ui.theme.PaperWhite
import com.example.ui.theme.WriterBlue
import com.example.ui.theme.officeFontFamilyByName
import kotlinx.coroutines.delay

private val WRITER_TABS = listOf("Archivo", "Inicio", "Insertar", "Disposición", "Revisar")
private val WRITER_FONT_NAMES = listOf("Inter", "Liberation Serif", "JetBrains Mono")
private val WRITER_TEXT_COLORS = listOf(
    "#171C24", "#0066CC", "#107C41", "#D24726", "#B91C1C", "#6D28D9", "#4B5563"
)
private val WRITER_HIGHLIGHT_COLORS = listOf(
    null, "#FEF08A", "#BBF7D0", "#BFDBFE", "#FBCFE8", "#FED7AA"
)
private val SPECIAL_CHARS = listOf(
    "©", "®", "€", "™", "±", "×", "÷", "≤", "≥", "≠", "°", "§", "¶", "«", "»", "—", "•", "¿", "¡", "→"
)

/**
 * Segmento del documento continuo: agrupa todos los párrafos contiguos en un único
 * lienzo de texto enriquecido sin divisiones artificiales por línea.
 */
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

private fun lineIndexAtOffset(text: String, offset: Int): Int {
    val safe = offset.coerceIn(0, text.length)
    var line = 0
    for (i in 0 until safe) {
        if (text[i] == '\n') line++
    }
    return line
}

private fun syncEditedParagraphRun(
    oldParagraphs: List<WriterBlock.Paragraph>,
    newFullText: String,
    previousCursorLine: Int,
    newCursorLine: Int
): List<WriterBlock.Paragraph> {
    val newLines = newFullText.split('\n')
    if (newLines.size == oldParagraphs.size) {
        return oldParagraphs.mapIndexed { idx, p ->
            if (p.text == newLines[idx]) p else p.copy(text = newLines[idx])
        }
    }
    if (newLines.size > oldParagraphs.size) {
        val added = newLines.size - oldParagraphs.size
        val splitIdx = previousCursorLine.coerceIn(0, oldParagraphs.lastIndex.coerceAtLeast(0))
        val sourceParagraph = oldParagraphs.getOrNull(splitIdx) ?: WriterBlock.Paragraph()
        val result = ArrayList<WriterBlock.Paragraph>(newLines.size)

        // Párrafos anteriores al punto de inserción
        for (i in 0..splitIdx) {
            val base = oldParagraphs.getOrNull(i) ?: WriterBlock.Paragraph()
            result.add(base.copy(text = newLines[i]))
        }
        // Nuevos párrafos creados con Enter o pegado multilínea
        val inheritedKind = when (sourceParagraph.kind) {
            ParagraphKind.HEADING_1, ParagraphKind.HEADING_2, ParagraphKind.HEADING_3 -> ParagraphKind.NORMAL
            ParagraphKind.BULLET -> ParagraphKind.BULLET
            ParagraphKind.NUMBERED -> ParagraphKind.NUMBERED
            else -> ParagraphKind.NORMAL
        }
        val inheritedStyle = if (inheritedKind == ParagraphKind.NORMAL &&
            (sourceParagraph.kind == ParagraphKind.HEADING_1 ||
                sourceParagraph.kind == ParagraphKind.HEADING_2 ||
                sourceParagraph.kind == ParagraphKind.HEADING_3)
        ) {
            sourceParagraph.style.copy(bold = false, fontSizeSp = ParagraphKind.NORMAL.defaultFontSizeSp)
        } else {
            sourceParagraph.style
        }
        for (k in 1..added) {
            result.add(
                WriterBlock.Paragraph(
                    text = newLines[splitIdx + k],
                    kind = inheritedKind,
                    style = inheritedStyle
                )
            )
        }
        // Párrafos posteriores intactos con sus estilos
        for (i in (splitIdx + 1) until oldParagraphs.size) {
            result.add(oldParagraphs[i].copy(text = newLines[i + added]))
        }
        return result
    } else {
        // Se fusionaron o eliminaron párrafos
        val removed = oldParagraphs.size - newLines.size
        val mergeIdx = newCursorLine.coerceIn(0, newLines.lastIndex.coerceAtLeast(0))
        val result = ArrayList<WriterBlock.Paragraph>(newLines.size)
        for (i in 0..mergeIdx) {
            val base = oldParagraphs.getOrNull(i) ?: WriterBlock.Paragraph()
            result.add(base.copy(text = newLines[i]))
        }
        for (i in (mergeIdx + 1) until newLines.size) {
            val base = oldParagraphs.getOrNull(i + removed) ?: WriterBlock.Paragraph()
            result.add(base.copy(text = newLines[i]))
        }
        return result
    }
}

/**
 * Transformación visual que renderiza todo el documento continuo en un único BasicTextField
 * con estilos de carácter y de párrafo exactos y mapeo de cursor/selección 100 % preciso.
 */
private class ContinuousWriterVisualTransformation(
    private val paragraphs: List<WriterBlock.Paragraph>,
    private val expectedJoinedText: String,
    private val zoomScale: Float,
    private val isDarkPaper: Boolean,
    private val showFormattingMarks: Boolean,
    private val codeBgColor: Color
) : VisualTransformation {

    override fun filter(text: AnnotatedString): TransformedText {
        val raw = text.text
        if (raw != expectedJoinedText || paragraphs.isEmpty()) {
            return TransformedText(text, OffsetMapping.Identity)
        }

        val origLen = raw.length
        val origToTrans = IntArray(origLen + 1)
        val transToOrigList = ArrayList<Int>(origLen + paragraphs.size * 5 + 2)
        val builder = AnnotatedString.Builder()
        var origPos = 0
        var numberedCounter = 0

        val defaultInk = if (isDarkPaper) Color(0xFFE8ECF2) else Color(0xFF171C24)

        paragraphs.forEachIndexed { idx, p ->
            val pTransStart = builder.length
            val s = p.style
            val scaledSp = (s.fontSizeSp * zoomScale.coerceIn(0.5f, 3.0f)).sp

            val prefix = when (p.kind) {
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

            if (prefix.isNotEmpty()) {
                val preStart = builder.length
                builder.append(prefix)
                repeat(prefix.length) { transToOrigList.add(origPos) }
                builder.addStyle(
                    SpanStyle(
                        color = WriterBlue,
                        fontWeight = FontWeight.Bold,
                        fontSize = scaledSp
                    ),
                    preStart,
                    builder.length
                )
            }

            val textStart = builder.length
            for (ch in p.text) {
                origToTrans[origPos] = builder.length
                builder.append(ch)
                transToOrigList.add(origPos)
                origPos++
            }
            origToTrans[origPos] = builder.length
            val textEnd = builder.length

            if (textEnd > textStart) {
                val resolvedColor = if (isDarkPaper && s.textColorHex.equals("#171C24", ignoreCase = true)) {
                    defaultInk
                } else {
                    parseHexColor(s.textColorHex, defaultInk)
                }
                val bgColor = s.highlightColorHex?.let { parseHexColor(it, Color.Transparent) }
                    ?: if (p.kind == ParagraphKind.CODE) codeBgColor else Color.Unspecified

                val decoration = when {
                    s.underline && s.strikethrough -> TextDecoration.combine(
                        listOf(TextDecoration.Underline, TextDecoration.LineThrough)
                    )
                    s.underline -> TextDecoration.Underline
                    s.strikethrough -> TextDecoration.LineThrough
                    else -> TextDecoration.None
                }

                builder.addStyle(
                    SpanStyle(
                        color = resolvedColor,
                        fontSize = scaledSp,
                        fontWeight = if (s.bold) FontWeight.Bold else FontWeight.Normal,
                        fontStyle = if (s.italic || p.kind == ParagraphKind.QUOTE) FontStyle.Italic else FontStyle.Normal,
                        fontFamily = if (p.kind == ParagraphKind.CODE) {
                            officeFontFamilyByName("JetBrains Mono")
                        } else {
                            officeFontFamilyByName(s.fontFamilyName)
                        },
                        textDecoration = decoration,
                        background = bgColor
                    ),
                    textStart,
                    textEnd
                )
            }

            if (showFormattingMarks) {
                val markStart = builder.length
                builder.append("¶")
                transToOrigList.add(origPos)
                builder.addStyle(
                    SpanStyle(color = WriterBlue.copy(alpha = 0.45f), fontSize = 11.sp),
                    markStart,
                    builder.length
                )
            }

            if (idx < paragraphs.lastIndex) {
                builder.append("\n")
                transToOrigList.add(origPos)
                origPos++
                origToTrans[origPos] = builder.length
            }

            val pTransEnd = builder.length
            if (pTransEnd > pTransStart) {
                val textAlign = when (s.align) {
                    TextAlignOption.LEFT -> TextAlign.Start
                    TextAlignOption.CENTER -> TextAlign.Center
                    TextAlignOption.RIGHT -> TextAlign.End
                    TextAlignOption.JUSTIFY -> TextAlign.Justify
                }
                val indentSp = ((s.indentLevel * 18f) + if (p.kind == ParagraphKind.BULLET || p.kind == ParagraphKind.NUMBERED) 10f else 0f).sp
                builder.addStyle(
                    ParagraphStyle(
                        textAlign = textAlign,
                        lineHeight = scaledSp * s.lineSpacingMultiplier,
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

@Composable
fun WriterEditorScreen(
    entity: DocumentEntity,
    document: WriterDocument,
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
    var sidebarOpen by remember { mutableStateOf(false) }
    var isPinchingZoom by remember { mutableStateOf(false) }
    var showZoomHud by remember { mutableStateOf(false) }
    var forceCursorEndNonce by remember { mutableIntStateOf(0) }
    val latestZoom by rememberUpdatedState(zoomPercent)

    LaunchedEffect(zoomPercent, isPinchingZoom) {
        if (isPinchingZoom) {
            showZoomHud = true
        } else if (showZoomHud) {
            delay(1200)
            showZoomHud = false
        }
    }

    // Rango de párrafos seleccionados actualmente (por cursor o selección multilínea)
    var activeStartBlockIdx by remember(entity.id) { mutableIntStateOf(0) }
    var activeEndBlockIdx by remember(entity.id) { mutableIntStateOf(0) }
    // Selección exacta de texto en el bloque continuo activo (para Copiar/Cortar/Pegar precisos)
    var activeRunStartBlock by remember(entity.id) { mutableIntStateOf(0) }
    var activeSelectionRange by remember(entity.id) { mutableStateOf(TextRange.Zero) }
    var activeRunText by remember(entity.id) { mutableStateOf("") }

    // Clonar formato (Format Painter)
    var formatPainterStyle by remember { mutableStateOf<WriterTextStyle?>(null) }

    // Menús y diálogos del Ribbon
    var showFontDropdown by remember { mutableStateOf(false) }
    var showTextColorPicker by remember { mutableStateOf(false) }
    var showHighlightPicker by remember { mutableStateOf(false) }
    var showTablePickerDialog by remember { mutableStateOf(false) }
    var showLinkDialog by remember { mutableStateOf(false) }
    var showCommentDialog by remember { mutableStateOf(false) }
    var showHeaderFooterDialog by remember { mutableStateOf(false) }
    var showSpecialCharsDialog by remember { mutableStateOf(false) }
    var showWordCountDialog by remember { mutableStateOf(false) }
    var showSpellCheckDialog by remember { mutableStateOf(false) }
    var showCommentsStrip by remember { mutableStateOf(false) }
    var isReadingMode by remember { mutableStateOf(false) }
    var showAiAssistantDialog by remember { mutableStateOf(false) }

    val ttsController = rememberNexoDeskTtsController()

    val safeStartIdx = activeStartBlockIdx.coerceIn(0, (document.blocks.size - 1).coerceAtLeast(0))
    val safeEndIdx = activeEndBlockIdx.coerceIn(safeStartIdx, (document.blocks.size - 1).coerceAtLeast(0))

    val activeParagraph = remember(document.blocks, safeStartIdx) {
        (document.blocks.getOrNull(safeStartIdx) as? WriterBlock.Paragraph)
            ?: document.blocks.filterIsInstance<WriterBlock.Paragraph>().firstOrNull()
    }
    val activeStyle = activeParagraph?.style ?: WriterTextStyle()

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
     * Aplica un cambio de formato a todos los párrafos dentro del rango seleccionado (o al párrafo del cursor).
     */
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

    /**
     * Inserta texto directamente en la posición exacta del cursor dentro del documento continuo.
     */
    fun insertTextAtCursor(inserted: String, summary: String) {
        val segments = buildDocumentFlowSegments(document.blocks)
        val targetSegment = segments.filterIsInstance<DocumentFlowSegment.ParagraphRun>()
            .firstOrNull { it.startBlockIndex == activeRunStartBlock }
            ?: segments.filterIsInstance<DocumentFlowSegment.ParagraphRun>().firstOrNull()
            ?: return

        val joined = targetSegment.paragraphs.joinToString("\n") { it.text }
        val minSel = activeSelectionRange.min.coerceIn(0, joined.length)
        val maxSel = activeSelectionRange.max.coerceIn(minSel, joined.length)
        val updatedText = joined.substring(0, minSel) + inserted + joined.substring(maxSel)
        val prevLine = lineIndexAtOffset(joined, minSel)
        val newCursorOffset = minSel + inserted.length
        val newLine = lineIndexAtOffset(updatedText, newCursorOffset)

        val newParagraphs = syncEditedParagraphRun(
            oldParagraphs = targetSegment.paragraphs,
            newFullText = updatedText,
            previousCursorLine = prevLine,
            newCursorLine = newLine
        )
        val mutable = document.blocks.toMutableList()
        val endExcl = (targetSegment.startBlockIndex + targetSegment.paragraphs.size).coerceAtMost(mutable.size)
        mutable.subList(targetSegment.startBlockIndex, endExcl).clear()
        mutable.addAll(targetSegment.startBlockIndex, newParagraphs)
        activeSelectionRange = TextRange(newCursorOffset)
        commitDoc(document.copy(blocks = mutable), summary)
    }

    fun insertBlockAfterCursor(newBlock: WriterBlock, summary: String) {
        val list = document.blocks.toMutableList()
        val insertIdx = (safeEndIdx + 1).coerceIn(0, list.size)
        list.add(insertIdx, newBlock)
        // Garantizar siempre un párrafo editable después de una tabla o salto de página
        if (insertIdx == list.lastIndex && newBlock !is WriterBlock.Paragraph) {
            list.add(WriterBlock.Paragraph(text = ""))
        }
        activeStartBlockIdx = insertIdx
        activeEndBlockIdx = insertIdx
        commitDoc(document.copy(blocks = list), summary)
    }

    fun appendAiTextAtDocumentEnd(aiText: String) {
        val newParagraphs = aiText.split("\n").map { WriterBlock.Paragraph(text = it) }
            .ifEmpty { listOf(WriterBlock.Paragraph(text = "")) }
        val isSingleBlankDoc = document.blocks.size == 1 &&
            (document.blocks.firstOrNull() as? WriterBlock.Paragraph)?.text?.isBlank() == true
        val finalBlocks = if (isSingleBlankDoc) newParagraphs else (document.blocks + newParagraphs)
        commitDoc(document.copy(blocks = finalBlocks), "Texto IA insertado al final")
        activeStartBlockIdx = (finalBlocks.size - 1).coerceAtLeast(0)
        activeEndBlockIdx = activeStartBlockIdx
        forceCursorEndNonce++
    }

    fun replaceDocumentWithAiText(aiText: String) {
        val newParagraphs = aiText.split("\n").map { WriterBlock.Paragraph(text = it) }
            .ifEmpty { listOf(WriterBlock.Paragraph(text = "")) }
        commitDoc(document.copy(blocks = newParagraphs), "Documento sustituido con IA")
        activeStartBlockIdx = (newParagraphs.size - 1).coerceAtLeast(0)
        activeEndBlockIdx = activeStartBlockIdx
        forceCursorEndNonce++
    }

    val darkBackdrop = isDarkTheme
    val backdropColor = if (darkBackdrop) CanvasBackdropDark else CanvasBackdropLight
    val paperColor = if (darkBackdrop) PaperDark else PaperWhite
    val zoomScale = zoomPercent / 100f
    val segments = remember(document.blocks) { buildDocumentFlowSegments(document.blocks) }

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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(backdropColor)
    ) {
        // 1. Barra superior global estilo Notebookbar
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

        // 2. Barra de pestañas Notebookbar (Ribbon) de Writer o barra compacta de Modo Lectura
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
                            icon = Icons.Filled.NoteAdd,
                            label = "Nuevo",
                            accentColor = WriterBlue,
                            testTag = "writer_ribbon_new",
                            onClick = { onCloseMenu(); onNewDocument(OfficeModule.WRITER) }
                        )
                        RibbonActionButton(
                            icon = Icons.Filled.FolderOpen,
                            label = "Abrir",
                            accentColor = WriterBlue,
                            onClick = { onCloseMenu(); onOpenFromDevice() }
                        )
                        RibbonActionButton(
                            icon = Icons.Filled.Save,
                            label = "Guardar",
                            accentColor = WriterBlue,
                            active = hasUnsavedChanges,
                            onClick = { onCloseMenu(); onSave() }
                        )
                        RibbonActionButton(
                            icon = Icons.Filled.SaveAlt,
                            label = "Guardar como",
                            accentColor = WriterBlue,
                            testTag = "writer_ribbon_save_as",
                            onClick = { onCloseMenu(); onExportFile() }
                        )
                    }
                    RibbonGroup("Exportar e Imprimir", showEndDivider = false) {
                        RibbonActionButton(
                            icon = Icons.Filled.PictureAsPdf,
                            label = "PDF",
                            accentColor = WriterBlue,
                            testTag = "writer_ribbon_pdf",
                            onClick = { onCloseMenu(); onExportPdf() }
                        )
                        RibbonActionButton(
                            icon = Icons.Filled.Print,
                            label = "Imprimir",
                            accentColor = WriterBlue,
                            onClick = { onCloseMenu(); onShare() }
                        )
                    }
                }

                1 -> { // INICIO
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
                                onCloseMenu()
                            }
                        )
                        RibbonActionButton(
                            icon = Icons.Filled.ContentCut,
                            label = "Cortar",
                            accentColor = WriterBlue,
                            onClick = {
                                val minSel = activeSelectionRange.min.coerceIn(0, activeRunText.length)
                                val maxSel = activeSelectionRange.max.coerceIn(minSel, activeRunText.length)
                                if (maxSel > minSel) {
                                    clipboard.setText(AnnotatedString(activeRunText.substring(minSel, maxSel)))
                                    insertTextAtCursor("", "Selección cortada")
                                } else {
                                    activeParagraph?.let { p ->
                                        clipboard.setText(AnnotatedString(p.text))
                                        updateSelectedParagraphs("Párrafo cortado") { it.copy(text = "") }
                                    }
                                }
                                onCloseMenu()
                            }
                        )
                        RibbonActionButton(
                            icon = Icons.Filled.ContentCopy,
                            label = "Copiar",
                            accentColor = WriterBlue,
                            onClick = {
                                val minSel = activeSelectionRange.min.coerceIn(0, activeRunText.length)
                                val maxSel = activeSelectionRange.max.coerceIn(minSel, activeRunText.length)
                                val toCopy = if (maxSel > minSel) {
                                    activeRunText.substring(minSel, maxSel)
                                } else {
                                    activeParagraph?.text.orEmpty()
                                }
                                if (toCopy.isNotEmpty()) {
                                    clipboard.setText(AnnotatedString(toCopy))
                                }
                                onCloseMenu()
                            }
                        )
                        RibbonActionButton(
                            icon = Icons.Filled.FormatPaint,
                            label = "Clonar",
                            accentColor = WriterBlue,
                            active = formatPainterStyle != null,
                            testTag = "writer_format_painter",
                            onClick = {
                                formatPainterStyle = if (formatPainterStyle == null) activeStyle else null
                                onCloseMenu()
                            }
                        )
                    }

                    RibbonGroup("Fuente") {
                        Box {
                            RibbonPillButton(
                                label = activeStyle.fontFamilyName.take(10),
                                accentColor = WriterBlue,
                                onClick = { showFontDropdown = true }
                            )
                            DropdownMenu(
                                expanded = showFontDropdown,
                                onDismissRequest = { showFontDropdown = false }
                            ) {
                                WRITER_FONT_NAMES.forEach { font ->
                                    DropdownMenuItem(
                                        text = { Text(font, fontFamily = officeFontFamilyByName(font)) },
                                        onClick = {
                                            showFontDropdown = false
                                            updateSelectedParagraphs("Fuente: $font") { p ->
                                                p.copy(style = p.style.copy(fontFamilyName = font))
                                            }
                                            onCloseMenu()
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
                                updateSelectedParagraphs { p ->
                                    p.copy(style = p.style.copy(fontSizeSp = (p.style.fontSizeSp - 2f).coerceAtLeast(10f)))
                                }
                                onCloseMenu()
                            }
                        )
                        Text(
                            text = "${activeStyle.fontSizeSp.toInt()}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                        OfficeToolbarButton(
                            icon = Icons.Filled.Add,
                            contentDescription = "Aumentar tamaño",
                            accentColor = WriterBlue,
                            onClick = {
                                updateSelectedParagraphs { p ->
                                    p.copy(style = p.style.copy(fontSizeSp = (p.style.fontSizeSp + 2f).coerceAtMost(36f)))
                                }
                                onCloseMenu()
                            }
                        )
                        OfficeToolbarButton(
                            icon = Icons.Filled.FormatBold,
                            contentDescription = "Negrita",
                            accentColor = WriterBlue,
                            active = activeStyle.bold,
                            testTag = "writer_bold_btn",
                            onClick = {
                                val nextBold = !activeStyle.bold
                                updateSelectedParagraphs("Negrita") { p ->
                                    p.copy(style = p.style.copy(bold = nextBold))
                                }
                                onCloseMenu()
                            }
                        )
                        OfficeToolbarButton(
                            icon = Icons.Filled.FormatItalic,
                            contentDescription = "Cursiva",
                            accentColor = WriterBlue,
                            active = activeStyle.italic,
                            testTag = "writer_italic_btn",
                            onClick = {
                                val nextItalic = !activeStyle.italic
                                updateSelectedParagraphs("Cursiva") { p ->
                                    p.copy(style = p.style.copy(italic = nextItalic))
                                }
                                onCloseMenu()
                            }
                        )
                        OfficeToolbarButton(
                            icon = Icons.Filled.FormatUnderlined,
                            contentDescription = "Subrayado",
                            accentColor = WriterBlue,
                            active = activeStyle.underline,
                            onClick = {
                                val nextUnderline = !activeStyle.underline
                                updateSelectedParagraphs("Subrayado") { p ->
                                    p.copy(style = p.style.copy(underline = nextUnderline))
                                }
                                onCloseMenu()
                            }
                        )
                        OfficeToolbarButton(
                            icon = Icons.Filled.FormatStrikethrough,
                            contentDescription = "Tachado",
                            accentColor = WriterBlue,
                            active = activeStyle.strikethrough,
                            onClick = {
                                val nextStrike = !activeStyle.strikethrough
                                updateSelectedParagraphs("Tachado") { p ->
                                    p.copy(style = p.style.copy(strikethrough = nextStrike))
                                }
                                onCloseMenu()
                            }
                        )
                        Box {
                            OfficeColorToolbarButton(
                                icon = Icons.Filled.FormatColorText,
                                contentDescription = "Color de letra",
                                indicatorColor = parseHexColor(activeStyle.textColorHex, Color.Black),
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
                                                    width = if (activeStyle.textColorHex == hex) 2.dp else 1.dp,
                                                    color = if (activeStyle.textColorHex == hex) WriterBlue else Color.LightGray,
                                                    shape = CircleShape
                                                )
                                                .clickable {
                                                    showTextColorPicker = false
                                                    updateSelectedParagraphs("Color de texto") { p ->
                                                        p.copy(style = p.style.copy(textColorHex = hex))
                                                    }
                                                    onCloseMenu()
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
                                indicatorColor = parseHexColor(activeStyle.highlightColorHex, Color(0xFFFEF08A)),
                                active = activeStyle.highlightColorHex != null,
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
                                                    updateSelectedParagraphs("Resaltado") { p ->
                                                        p.copy(style = p.style.copy(highlightColorHex = hex))
                                                    }
                                                    onCloseMenu()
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
                        OfficeToolbarButton(
                            icon = Icons.Filled.FormatClear,
                            contentDescription = "Limpiar formato",
                            accentColor = WriterBlue,
                            onClick = {
                                updateSelectedParagraphs("Formato limpiado") { p ->
                                    p.copy(kind = ParagraphKind.NORMAL, style = WriterTextStyle())
                                }
                                onCloseMenu()
                            }
                        )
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
                                onCloseMenu()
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
                                onCloseMenu()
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
                                onCloseMenu()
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
                                onCloseMenu()
                            }
                        )
                        OfficeToolbarButton(
                            icon = Icons.AutoMirrored.Filled.FormatAlignLeft,
                            contentDescription = "Alinear a la izquierda",
                            accentColor = WriterBlue,
                            active = activeStyle.align == TextAlignOption.LEFT,
                            onClick = { updateSelectedParagraphs { it.copy(style = it.style.copy(align = TextAlignOption.LEFT)) }; onCloseMenu() }
                        )
                        OfficeToolbarButton(
                            icon = Icons.Filled.FormatAlignCenter,
                            contentDescription = "Centrar",
                            accentColor = WriterBlue,
                            active = activeStyle.align == TextAlignOption.CENTER,
                            onClick = { updateSelectedParagraphs { it.copy(style = it.style.copy(align = TextAlignOption.CENTER)) }; onCloseMenu() }
                        )
                        OfficeToolbarButton(
                            icon = Icons.AutoMirrored.Filled.FormatAlignRight,
                            contentDescription = "Alinear a la derecha",
                            accentColor = WriterBlue,
                            active = activeStyle.align == TextAlignOption.RIGHT,
                            onClick = { updateSelectedParagraphs { it.copy(style = it.style.copy(align = TextAlignOption.RIGHT)) }; onCloseMenu() }
                        )
                        OfficeToolbarButton(
                            icon = Icons.Filled.FormatAlignJustify,
                            contentDescription = "Justificar",
                            accentColor = WriterBlue,
                            active = activeStyle.align == TextAlignOption.JUSTIFY,
                            onClick = { updateSelectedParagraphs { it.copy(style = it.style.copy(align = TextAlignOption.JUSTIFY)) }; onCloseMenu() }
                        )
                        OfficeToolbarButton(
                            icon = Icons.Filled.FormatLineSpacing,
                            contentDescription = "Interlineado",
                            accentColor = WriterBlue,
                            onClick = {
                                val next = when {
                                    activeStyle.lineSpacingMultiplier < 1.2f -> 1.35f
                                    activeStyle.lineSpacingMultiplier < 1.6f -> 1.75f
                                    activeStyle.lineSpacingMultiplier < 1.9f -> 2.0f
                                    else -> 1.05f
                                }
                                updateSelectedParagraphs("Interlineado ${"%.2f".format(next)}") { p ->
                                    p.copy(style = p.style.copy(lineSpacingMultiplier = next))
                                }
                                onCloseMenu()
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
                                            )
                                        )
                                    }
                                    onCloseMenu()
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
                                onCloseMenu()
                            }
                        )
                        RibbonActionButton(
                            icon = Icons.Filled.TableChart,
                            label = "Tabla",
                            accentColor = WriterBlue,
                            testTag = "writer_insert_table",
                            onClick = { showTablePickerDialog = true; onCloseMenu() }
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
                                onCloseMenu()
                            }
                        )
                        RibbonActionButton(
                            icon = Icons.Filled.Link,
                            label = "Enlace",
                            accentColor = WriterBlue,
                            onClick = { showLinkDialog = true; onCloseMenu() }
                        )
                        RibbonActionButton(
                            icon = Icons.Filled.AddComment,
                            label = "Comentario",
                            accentColor = WriterBlue,
                            onClick = { showCommentDialog = true; onCloseMenu() }
                        )
                    }
                    RibbonGroup("Encabezado y Texto", showEndDivider = false) {
                        RibbonActionButton(
                            icon = Icons.Filled.ViewHeadline,
                            label = "Encab./Pie",
                            accentColor = WriterBlue,
                            active = document.headerText.isNotBlank() || document.footerText.isNotBlank(),
                            onClick = { showHeaderFooterDialog = true; onCloseMenu() }
                        )
                        RibbonActionButton(
                            icon = Icons.Filled.Numbers,
                            label = "Núm. pág.",
                            accentColor = WriterBlue,
                            active = document.showPageNumbers,
                            onClick = {
                                commitDoc(document.copy(showPageNumbers = !document.showPageNumbers))
                                onCloseMenu()
                            }
                        )
                        RibbonActionButton(
                            icon = Icons.Filled.Tag,
                            label = "Símbolos",
                            accentColor = WriterBlue,
                            onClick = { showSpecialCharsDialog = true; onCloseMenu() }
                        )
                    }
                }

                3 -> { // DISPOSICIÓN
                    RibbonGroup("Márgenes") {
                        listOf(14 to "Estrecho", 24 to "Normal", 38 to "Amplio").forEach { (dpVal, lbl) ->
                            RibbonPillButton(
                                label = lbl,
                                accentColor = WriterBlue,
                                active = document.pageMarginDp == dpVal,
                                onClick = { commitDoc(document.copy(pageMarginDp = dpVal), "Márgenes: $lbl"); onCloseMenu() }
                            )
                        }
                    }
                    RibbonGroup("Orientación y Tamaño") {
                        RibbonActionButton(
                            icon = Icons.Filled.ScreenRotation,
                            label = document.orientation.spanishLabel,
                            accentColor = WriterBlue,
                            active = document.orientation == PageOrientation.LANDSCAPE,
                            onClick = {
                                val next = if (document.orientation == PageOrientation.PORTRAIT) {
                                    PageOrientation.LANDSCAPE
                                } else {
                                    PageOrientation.PORTRAIT
                                }
                                commitDoc(document.copy(orientation = next), "Orientación: ${next.spanishLabel}")
                                onCloseMenu()
                            }
                        )
                        RibbonPillButton(
                            label = "A4",
                            accentColor = WriterBlue,
                            active = document.pageSize == PageSizeOption.A4,
                            onClick = { commitDoc(document.copy(pageSize = PageSizeOption.A4)); onCloseMenu() }
                        )
                        RibbonPillButton(
                            label = "Carta",
                            accentColor = WriterBlue,
                            active = document.pageSize == PageSizeOption.LETTER,
                            onClick = { commitDoc(document.copy(pageSize = PageSizeOption.LETTER)); onCloseMenu() }
                        )
                    }
                    RibbonGroup("Columnas", showEndDivider = false) {
                        listOf(1, 2, 3).forEach { cols ->
                            RibbonActionButton(
                                icon = Icons.Filled.ViewColumn,
                                label = "$cols col.",
                                accentColor = WriterBlue,
                                active = document.columnCount == cols,
                                onClick = { commitDoc(document.copy(columnCount = cols), "Columnas: $cols"); onCloseMenu() }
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
                            onClick = { showSpellCheckDialog = true; onCloseMenu() }
                        )
                        RibbonActionButton(
                            icon = Icons.Filled.TextFields,
                            label = "Palabras",
                            accentColor = WriterBlue,
                            onClick = { showWordCountDialog = true; onCloseMenu() }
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
                                onCloseMenu()
                            }
                        )
                        RibbonActionButton(
                            icon = Icons.Filled.CheckCircle,
                            label = "Aceptar",
                            accentColor = WriterBlue,
                            enabled = document.trackedChanges.isNotEmpty(),
                            onClick = { commitDoc(document.copy(trackedChanges = emptyList())); onCloseMenu() }
                        )
                        RibbonActionButton(
                            icon = Icons.Filled.Close,
                            label = "Rechazar",
                            accentColor = WriterBlue,
                            enabled = document.trackedChanges.isNotEmpty(),
                            onClick = {
                                commitDoc(document.copy(trackedChanges = emptyList()))
                                onUndo()
                                onCloseMenu()
                            }
                        )
                    }
                    RibbonGroup("Comentarios") {
                        RibbonActionButton(
                            icon = Icons.Filled.AddComment,
                            label = "Insertar",
                            accentColor = WriterBlue,
                            onClick = { showCommentDialog = true; onCloseMenu() }
                        )
                        RibbonActionButton(
                            icon = Icons.Filled.Visibility,
                            label = "Mostrar (${document.comments.size})",
                            accentColor = WriterBlue,
                            active = showCommentsStrip,
                            onClick = { showCommentsStrip = !showCommentsStrip; onCloseMenu() }
                        )
                    }
                    RibbonGroup("Lectura, Voz e IA", showEndDivider = false) {
                        RibbonActionButton(
                            icon = Icons.AutoMirrored.Filled.ChromeReaderMode,
                            label = "Lectura",
                            accentColor = WriterBlue,
                            active = isReadingMode,
                            testTag = "writer_read_mode_btn",
                            onClick = { isReadingMode = true; onCloseMenu() }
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
                                onCloseMenu()
                            }
                        )
                        RibbonActionButton(
                            icon = Icons.Filled.Mic,
                            label = "Dictar",
                            accentColor = WriterBlue,
                            testTag = "writer_dictate_btn",
                            onClick = { onCloseMenu(); startVoiceDictation() }
                        )
                        RibbonActionButton(
                            icon = Icons.Filled.AutoAwesome,
                            label = "Asistente IA",
                            accentColor = WriterBlue,
                            testTag = "writer_ai_btn",
                            onClick = { showAiAssistantDialog = true; onCloseMenu() }
                        )
                    }
                }
            }
        }
        }

        // Indicadores contextuales (Clonar formato / Control de cambios)
        if (formatPainterStyle != null || document.trackChangesEnabled) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(WriterBlue.copy(alpha = 0.10f))
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (formatPainterStyle != null) {
                    Text(
                        text = "Clonar formato activo: coloca el cursor en el párrafo destino para aplicar estilo",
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
                } else if (document.trackChangesEnabled) {
                    Text(
                        text = "Control de cambios activo • ${document.trackedChanges.size} revisión(es) registrada(s)",
                        style = MaterialTheme.typography.labelSmall,
                        color = WriterBlue,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        // 3. Área de trabajo principal: Regla + Hoja A4/Carta completa continua + Sidebar derecho
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .detectTwoFingerPinchZoom(
                    currentZoomProvider = { latestZoom },
                    minZoom = 50f,
                    maxZoom = 300f,
                    onZoomChange = onZoomChange,
                    onPinchActiveChange = { isPinchingZoom = it }
                )
        ) {
            val zoomedHorizontalScroll = rememberScrollState()
            val clampedZoomScale = zoomScale.coerceIn(0.5f, 3.0f)
            val useHorizontalPan = zoomPercent > 105f
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .then(if (useHorizontalPan) Modifier.horizontalScroll(zoomedHorizontalScroll) else Modifier)
                    .padding(vertical = 10.dp, horizontal = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                val baseWidthDp = if (document.orientation == PageOrientation.LANDSCAPE) 680.dp else 540.dp
                val scaledWidth = baseWidthDp * clampedZoomScale
                val minPageHeight = (if (document.orientation == PageOrientation.LANDSCAPE) 460f else 680f) *
                    clampedZoomScale

                if (!isReadingMode) {
                    // Regla horizontal graduada en centímetros
                    WriterCentimeterRuler(
                        totalCm = if (document.orientation == PageOrientation.LANDSCAPE) 29 else 21,
                        marginDp = document.pageMarginDp,
                        modifier = Modifier
                            .then(if (useHorizontalPan) Modifier.width(scaledWidth) else Modifier.widthIn(max = scaledWidth).fillMaxWidth())
                            .height(24.dp)
                    )

                    Spacer(Modifier.height(6.dp))
                }

                // Hoja de papel completa A4 / Carta continua
                Surface(
                    color = paperColor,
                    shadowElevation = 4.dp,
                    shape = RoundedCornerShape(3.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .then(if (useHorizontalPan) Modifier.width(scaledWidth) else Modifier.widthIn(max = scaledWidth).fillMaxWidth())
                        .heightIn(min = minPageHeight.dp)
                        .testTag("writer_page_surface")
                ) {
                    val effectiveMargin = (document.pageMarginDp * clampedZoomScale).dp
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = minPageHeight.dp)
                            .padding(effectiveMargin),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            // Encabezado opcional
                            if (document.headerText.isNotBlank()) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    Text(
                                        text = document.headerText,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { showHeaderFooterDialog = true }
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                                }
                            }

                            // Documento continuo (1 columna o multi-columna)
                            if (document.columnCount == 1) {
                                segments.forEach { segment ->
                                    when (segment) {
                                        is DocumentFlowSegment.ParagraphRun -> {
                                            ContinuousParagraphRunEditor(
                                                run = segment,
                                                zoomScale = zoomScale,
                                                isDarkPaper = darkBackdrop,
                                                showFormattingMarks = showFormattingMarks,
                                                readOnly = isReadingMode,
                                                forceCursorEndNonce = forceCursorEndNonce,
                                                minHeightDp = if (segments.size == 1) (minPageHeight - 130f).coerceAtLeast(260f) else 48f,
                                                onSelectionChanged = { startBlock, endBlock, selRange, fullTxt ->
                                                    activeStartBlockIdx = startBlock
                                                    activeEndBlockIdx = endBlock
                                                    activeRunStartBlock = segment.startBlockIndex
                                                    activeSelectionRange = selRange
                                                    activeRunText = fullTxt
                                                    val painter = formatPainterStyle
                                                    if (painter != null) {
                                                        val newBlocks = document.blocks.mapIndexed { idx, b ->
                                                            if (idx in startBlock..endBlock && b is WriterBlock.Paragraph) {
                                                                b.copy(style = painter)
                                                            } else b
                                                        }
                                                        commitDoc(document.copy(blocks = newBlocks), "Formato clonado")
                                                        formatPainterStyle = null
                                                    }
                                                },
                                                onRunEdited = { updatedParagraphs ->
                                                    val mutable = document.blocks.toMutableList()
                                                    val endExcl = (segment.startBlockIndex + segment.paragraphs.size)
                                                        .coerceAtMost(mutable.size)
                                                    mutable.subList(segment.startBlockIndex, endExcl).clear()
                                                    mutable.addAll(segment.startBlockIndex, updatedParagraphs)
                                                    commitDoc(document.copy(blocks = mutable))
                                                }
                                            )
                                        }

                                        is DocumentFlowSegment.TableItem -> {
                                            WriterInlineTableEditor(
                                                table = segment.table,
                                                isSelected = segment.blockIndex in safeStartIdx..safeEndIdx,
                                                zoomScale = zoomScale,
                                                onSelect = {
                                                    activeStartBlockIdx = segment.blockIndex
                                                    activeEndBlockIdx = segment.blockIndex
                                                },
                                                onTableChange = { newTable ->
                                                    val updated = document.blocks.mapIndexed { i, b ->
                                                        if (i == segment.blockIndex) newTable else b
                                                    }
                                                    commitDoc(document.copy(blocks = updated), "Tabla editada")
                                                },
                                                onDelete = {
                                                    val remaining = document.blocks.filterIndexed { i, _ -> i != segment.blockIndex }
                                                    commitDoc(
                                                        document.copy(
                                                            blocks = remaining.ifEmpty { listOf(WriterBlock.Paragraph(text = "")) }
                                                        ),
                                                        "Tabla eliminada"
                                                    )
                                                }
                                            )
                                        }

                                        is DocumentFlowSegment.PageBreakItem -> {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clickable {
                                                        activeStartBlockIdx = segment.blockIndex
                                                        activeEndBlockIdx = segment.blockIndex
                                                    }
                                                    .padding(vertical = 8.dp),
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
                                                    onClick = {
                                                        val remaining = document.blocks.filterIndexed { i, _ -> i != segment.blockIndex }
                                                        commitDoc(
                                                            document.copy(
                                                                blocks = remaining.ifEmpty { listOf(WriterBlock.Paragraph(text = "")) }
                                                            ),
                                                            "Salto eliminado"
                                                        )
                                                    },
                                                    modifier = Modifier.size(22.dp)
                                                ) {
                                                    Icon(Icons.Filled.Close, contentDescription = "Quitar salto", modifier = Modifier.size(14.dp))
                                                }
                                            }
                                        }

                                        is DocumentFlowSegment.ImageItem -> {
                                            WriterInlineImageBlock(
                                                image = segment.image,
                                                isSelected = segment.blockIndex in safeStartIdx..safeEndIdx,
                                                onSelect = {
                                                    activeStartBlockIdx = segment.blockIndex
                                                    activeEndBlockIdx = segment.blockIndex
                                                },
                                                onDelete = {
                                                    val remaining = document.blocks.filterIndexed { i, _ -> i != segment.blockIndex }
                                                    commitDoc(
                                                        document.copy(
                                                            blocks = remaining.ifEmpty { listOf(WriterBlock.Paragraph(text = "")) }
                                                        ),
                                                        "Imagen eliminada"
                                                    )
                                                }
                                            )
                                        }
                                    }
                                }
                            } else {
                                // Disposición multi-columna (2 o 3 columnas) dividiendo párrafos equitativamente
                                val paragraphIndices = document.blocks.mapIndexedNotNull { idx, b ->
                                    if (b is WriterBlock.Paragraph) idx to b else null
                                }
                                val perCol = ((paragraphIndices.size + document.columnCount - 1) / document.columnCount).coerceAtLeast(1)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    for (colIdx in 0 until document.columnCount) {
                                        val slice = paragraphIndices.drop(colIdx * perCol).take(perCol)
                                        Box(modifier = Modifier.weight(1f)) {
                                            if (slice.isNotEmpty()) {
                                                val run = DocumentFlowSegment.ParagraphRun(
                                                    startBlockIndex = slice.first().first,
                                                    paragraphs = slice.map { it.second }
                                                )
                                                ContinuousParagraphRunEditor(
                                                    run = run,
                                                    zoomScale = zoomScale,
                                                    isDarkPaper = darkBackdrop,
                                                    showFormattingMarks = showFormattingMarks,
                                                    readOnly = isReadingMode,
                                                    forceCursorEndNonce = forceCursorEndNonce,
                                                    minHeightDp = 300f,
                                                    onSelectionChanged = { s, e, selRange, fullTxt ->
                                                        activeStartBlockIdx = s
                                                        activeEndBlockIdx = e
                                                        activeRunStartBlock = run.startBlockIndex
                                                        activeSelectionRange = selRange
                                                        activeRunText = fullTxt
                                                    },
                                                    onRunEdited = { updatedParagraphs ->
                                                        val mutable = document.blocks.toMutableList()
                                                        val firstIdx = slice.first().first
                                                        val lastIdxExcl = (slice.last().first + 1).coerceAtMost(mutable.size)
                                                        mutable.subList(firstIdx, lastIdxExcl).clear()
                                                        mutable.addAll(firstIdx, updatedParagraphs)
                                                        commitDoc(document.copy(blocks = mutable))
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Pie de página y número de página al fondo de la hoja A4
                        if (document.footerText.isNotBlank() || document.showPageNumbers) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 18.dp)
                            ) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { showHeaderFooterDialog = true }
                                        .padding(top = 6.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = document.footerText.ifBlank { document.title },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (document.showPageNumbers) {
                                        Text(
                                            text = "Página 1",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Tira opcional de comentarios bajo la hoja
                if (showCommentsStrip && document.comments.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .widthIn(max = scaledWidth)
                            .fillMaxWidth()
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

                Spacer(Modifier.height(24.dp))
            }

            // Panel lateral derecho colapsable (Propiedades / Estilos / Navegador)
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
                            text = "${activeStyle.fontFamilyName} • ${activeStyle.fontSizeSp.toInt()} pt",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            WRITER_FONT_NAMES.forEach { f ->
                                RibbonPillButton(
                                    label = f.substringBefore(" "),
                                    accentColor = WriterBlue,
                                    active = activeStyle.fontFamilyName == f,
                                    onClick = {
                                        updateSelectedParagraphs { p -> p.copy(style = p.style.copy(fontFamilyName = f)) }
                                    }
                                )
                            }
                        }
                        HorizontalDivider()
                        SidebarSectionHeader("Disposición de página", WriterBlue)
                        Text(
                            text = "${document.pageSize.spanishLabel} • ${document.orientation.spanishLabel}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Columnas: ${document.columnCount} • Márgenes: ${document.pageMarginDp} dp",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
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
                                            )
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
            if (openMenuIndex != null) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onCloseMenu() }
                )
            }

            ZoomPercentageIndicatorOverlay(
                zoomPercent = zoomPercent,
                visible = showZoomHud,
                accentColor = WriterBlue,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(12.dp)
            )
        }

        // 4. Barra de estado inferior con zoom (50% - 300%)
        OfficeStatusBarWithZoom(
            statusText = "Página 1 • ${document.wordCount()} palabras • ${document.charCount()} car. • ${document.pageSize.name} • .${entity.formatExtension.uppercase()}",
            accentColor = WriterBlue,
            zoomPercent = zoomPercent,
            onZoomChange = {
                showZoomHud = true
                onZoomChange(it)
            }
        )
    }

    // ==================== DIÁLOGOS DE WRITER ====================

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

    if (showHeaderFooterDialog) {
        var headerVal by remember(document.headerText) { mutableStateOf(document.headerText) }
        var footerVal by remember(document.footerText) { mutableStateOf(document.footerText) }
        AlertDialog(
            onDismissRequest = { showHeaderFooterDialog = false },
            title = { Text("Encabezado y pie de página") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = headerVal,
                        onValueChange = { headerVal = it },
                        label = { Text("Encabezado de página") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = footerVal,
                        onValueChange = { footerVal = it },
                        label = { Text("Pie de página") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        commitDoc(
                            document.copy(headerText = headerVal.trim(), footerText = footerVal.trim()),
                            "Encabezado/pie actualizado"
                        )
                        showHeaderFooterDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = WriterBlue)
                ) { Text("Aplicar") }
            },
            dismissButton = { TextButton(onClick = { showHeaderFooterDialog = false }) { Text("Cancelar") } }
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
            title = { Text("Contar palabras") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
            }
            found
        }
        AlertDialog(
            onDismissRequest = { showSpellCheckDialog = false },
            title = { Text("Revisión ortográfica (Español)") },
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
                                    val cleaned = b.text.replace(Regex(" {2,}"), " ")
                                        .replaceFirstChar { ch -> if (ch.isLowerCase()) ch.uppercase() else ch.toString() }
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
            hasSelectionOrCursor = activeSelectionRange.length > 0 || activeRunText.isNotEmpty(),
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
                insertTextAtCursor(aiText, "Texto generado por IA en selección")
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

/**
 * Editor continuo de documento completo: un único BasicTextField con formato enriquecido por párrafo
 * que permite escribir, pulsar Enter y seleccionar libremente palabras, líneas y múltiples párrafos
 * sin recuadros ni divisiones por línea.
 */
@Composable
private fun ContinuousParagraphRunEditor(
    run: DocumentFlowSegment.ParagraphRun,
    zoomScale: Float,
    isDarkPaper: Boolean,
    showFormattingMarks: Boolean,
    readOnly: Boolean = false,
    forceCursorEndNonce: Int = 0,
    minHeightDp: Float,
    onSelectionChanged: (startBlockIdx: Int, endBlockIdx: Int, selection: TextRange, fullText: String) -> Unit,
    onRunEdited: (List<WriterBlock.Paragraph>) -> Unit
) {
    val joinedText = remember(run.paragraphs) {
        run.paragraphs.joinToString("\n") { it.text }
    }
    var fieldValue by remember(run.startBlockIndex) {
        mutableStateOf(TextFieldValue(joinedText))
    }
    var lastHandledCursorEndNonce by remember(run.startBlockIndex) {
        mutableIntStateOf(forceCursorEndNonce)
    }

    // Sincronizar cuando el texto cambia externamente y colocar cursor al final cuando Insertar al final / Sustituir lo pida
    LaunchedEffect(joinedText, forceCursorEndNonce) {
        val forceEnd = forceCursorEndNonce != lastHandledCursorEndNonce
        if (forceEnd) {
            lastHandledCursorEndNonce = forceCursorEndNonce
            fieldValue = TextFieldValue(
                text = joinedText,
                selection = TextRange(joinedText.length)
            )
            val endLine = lineIndexAtOffset(joinedText, joinedText.length)
            onSelectionChanged(
                run.startBlockIndex + endLine,
                run.startBlockIndex + endLine,
                fieldValue.selection,
                joinedText
            )
        } else if (fieldValue.text != joinedText) {
            val safeStart = fieldValue.selection.start.coerceIn(0, joinedText.length)
            val safeEnd = fieldValue.selection.end.coerceIn(0, joinedText.length)
            fieldValue = fieldValue.copy(
                text = joinedText,
                selection = TextRange(safeStart, safeEnd)
            )
        }
    }

    val codeBg = MaterialTheme.colorScheme.surfaceContainerLow
    val visualTransformation = remember(run.paragraphs, joinedText, zoomScale, isDarkPaper, showFormattingMarks, codeBg) {
        ContinuousWriterVisualTransformation(
            paragraphs = run.paragraphs,
            expectedJoinedText = joinedText,
            zoomScale = zoomScale,
            isDarkPaper = isDarkPaper,
            showFormattingMarks = showFormattingMarks,
            codeBgColor = codeBg
        )
    }

    val defaultInk = if (isDarkPaper) Color(0xFFE8ECF2) else Color(0xFF171C24)
    val baseSp = (14f * zoomScale.coerceIn(0.5f, 3.0f)).sp

    BasicTextField(
        value = fieldValue,
        readOnly = readOnly,
        onValueChange = { nextValue ->
            val prevCursorLine = lineIndexAtOffset(fieldValue.text, fieldValue.selection.min)
            val newStartLine = lineIndexAtOffset(nextValue.text, nextValue.selection.min)
            val newEndLine = lineIndexAtOffset(nextValue.text, nextValue.selection.max)

            val textChanged = !readOnly && nextValue.text != fieldValue.text
            fieldValue = nextValue

            if (textChanged) {
                val updatedParagraphs = syncEditedParagraphRun(
                    oldParagraphs = run.paragraphs,
                    newFullText = nextValue.text,
                    previousCursorLine = prevCursorLine,
                    newCursorLine = newStartLine
                )
                onRunEdited(updatedParagraphs)
            }

            onSelectionChanged(
                run.startBlockIndex + newStartLine,
                run.startBlockIndex + newEndLine,
                nextValue.selection,
                nextValue.text
            )
        },
        textStyle = TextStyle(
            color = defaultInk,
            fontSize = baseSp,
            lineHeight = baseSp * 1.4f,
            fontFamily = officeFontFamilyByName("Inter")
        ),
        cursorBrush = SolidColor(WriterBlue),
        visualTransformation = visualTransformation,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = minHeightDp.dp)
            .onFocusChanged { focusState ->
                if (focusState.isFocused) {
                    val sLine = lineIndexAtOffset(fieldValue.text, fieldValue.selection.min)
                    val eLine = lineIndexAtOffset(fieldValue.text, fieldValue.selection.max)
                    onSelectionChanged(
                        run.startBlockIndex + sLine,
                        run.startBlockIndex + eLine,
                        fieldValue.selection,
                        fieldValue.text
                    )
                }
            }
            .testTag("writer_continuous_document_editor"),
        decorationBox = { inner ->
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = minHeightDp.dp)
            ) {
                if (fieldValue.text.isEmpty()) {
                    Text(
                        text = "Empieza a escribir tu documento…",
                        fontSize = baseSp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                    )
                }
                inner()
            }
        }
    )
}

@Composable
private fun WriterInlineTableEditor(
    table: WriterBlock.Table,
    isSelected: Boolean,
    zoomScale: Float,
    onSelect: () -> Unit,
    onTableChange: (WriterBlock.Table) -> Unit,
    onDelete: () -> Unit
) {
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
                    BasicTextField(
                        value = cellText,
                        onValueChange = { updatedText ->
                            onSelect()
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
                            fontSize = (12f * zoomScale.coerceIn(0.75f, 1.3f)).sp,
                            fontWeight = if (isHeader) FontWeight.Bold else FontWeight.Normal
                        ),
                        cursorBrush = SolidColor(WriterBlue),
                        modifier = Modifier
                            .weight(1f)
                            .background(if (isHeader) WriterBlue.copy(alpha = 0.12f) else Color.Transparent)
                            .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant)
                            .onFocusChanged { if (it.isFocused) onSelect() }
                            .padding(6.dp)
                    )
                }
            }
        }
        if (isSelected) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        val cols = table.rows.firstOrNull()?.size ?: 3
                        onTableChange(table.copy(rows = table.rows + listOf(List(cols) { "" })))
                    }
                ) { Text("+ Fila", fontSize = 11.sp) }
                OutlinedButton(
                    onClick = {
                        onTableChange(table.copy(rows = table.rows.map { it + "" }))
                    }
                ) { Text("+ Columna", fontSize = 11.sp) }
                Spacer(Modifier.weight(1f))
                IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Filled.DeleteOutline, contentDescription = "Eliminar tabla", modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

/**
 * Regla superior graduada en centímetros dibujada con Canvas para la hoja A4/Carta.
 */
@Composable
private fun WriterCentimeterRuler(
    totalCm: Int,
    marginDp: Int,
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
            val marginPx = (marginDp / 240f) * size.width
            drawRect(color = marginShade, topLeft = Offset.Zero, size = Size(marginPx, size.height))
            drawRect(
                color = marginShade,
                topLeft = Offset(size.width - marginPx, 0f),
                size = Size(marginPx, size.height)
            )
            val stepPx = size.width / totalCm.toFloat()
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
