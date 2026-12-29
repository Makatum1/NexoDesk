package com.example.ui.editors

import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.ParagraphStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.engine.PageFlowItem
import com.example.engine.PaginatedPageElement
import com.example.engine.WriterTextAndTableEngine
import com.example.model.ParagraphKind
import com.example.model.TextAlignOption
import com.example.model.WriterBlock
import com.example.ui.components.parseHexColor
import com.example.ui.theme.WriterBlue
import com.example.ui.theme.officeFontFamilyByName

internal sealed interface DocumentFlowSegment {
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

internal fun buildDocumentFlowSegments(blocks: List<WriterBlock>): List<DocumentFlowSegment> {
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

internal fun blockIndexAndLocalOffsetFromRunOffset(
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

internal fun runOffsetFromBlockAndLocalOffset(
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
internal class PaginatedSliceVisualTransformation(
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun PaginatedSliceTextEditor(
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
    val bringIntoViewRequester = remember(pageIndex, run.firstBlockIndex) { BringIntoViewRequester() }
    val density = LocalDensity.current
    val imeBottomPx = WindowInsets.ime.getBottom(density)
    var lastTextLayout by remember(pageIndex, run.firstBlockIndex) { mutableStateOf<TextLayoutResult?>(null) }
    var lastAutoScrollLayout by remember(pageIndex, run.firstBlockIndex) { mutableStateOf<TextLayoutResult?>(null) }
    var isFocusedLocally by remember(pageIndex, run.firstBlockIndex) { mutableStateOf(false) }
    var lastAutoScrollSel by remember(pageIndex, run.firstBlockIndex) { mutableStateOf<TextRange?>(null) }
    var lastAutoScrollText by remember(pageIndex, run.firstBlockIndex) { mutableStateOf<String?>(null) }
    var lastAutoScrollNonce by remember(pageIndex, run.firstBlockIndex) { mutableIntStateOf(-1) }
    var lastImeBottomPx by remember(pageIndex, run.firstBlockIndex) { mutableIntStateOf(0) }

    LaunchedEffect(
        isFocusedLocally,
        fieldValue.selection,
        fieldValue.text,
        cursorTransferNonce,
        lastTextLayout,
        imeBottomPx
    ) {
        val layout = lastTextLayout ?: return@LaunchedEffect
        if (!isFocusedLocally) {
            lastImeBottomPx = imeBottomPx
            return@LaunchedEffect
        }
        val imeGrew = imeBottomPx > lastImeBottomPx && imeBottomPx > 0
        lastImeBottomPx = imeBottomPx
        val textChanged = fieldValue.text != lastAutoScrollText
        if (textChanged && layout === lastAutoScrollLayout) return@LaunchedEffect
        val changed = fieldValue.selection != lastAutoScrollSel ||
            textChanged ||
            cursorTransferNonce != lastAutoScrollNonce
        if (!changed && !imeGrew) return@LaunchedEffect
        lastAutoScrollSel = fieldValue.selection
        lastAutoScrollText = fieldValue.text
        lastAutoScrollNonce = cursorTransferNonce
        lastAutoScrollLayout = layout
        val maxIdx = layout.layoutInput.text.length
        val offset = fieldValue.selection.end.coerceIn(0, maxIdx)
        val rawRect = runCatching { layout.getCursorRect(offset) }.getOrNull() ?: return@LaunchedEffect
        val safeRect = Rect(
            left = (rawRect.left - 24f).coerceAtLeast(0f),
            top = (rawRect.top - 24f).coerceAtLeast(0f),
            right = (rawRect.right + 24f).coerceAtLeast(rawRect.left + 2f),
            bottom = (rawRect.bottom + 96f).coerceAtLeast(rawRect.top + 2f)
        )
        runCatching { bringIntoViewRequester.bringIntoView(safeRect) }
    }

    BasicTextField(
        value = fieldValue,
        readOnly = readOnly,
        onTextLayout = { lastTextLayout = it },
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
            .bringIntoViewRequester(bringIntoViewRequester)
            .focusRequester(focusRequester)
            .onFocusChanged { focusState ->
                isFocusedLocally = focusState.isFocused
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
internal fun RenderNonTextFlowItem(
    item: PageFlowItem,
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
internal fun WriterInlineImageBlock(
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
                        .heightIn(min = 100.dp, max = 100.dp)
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
internal fun WriterInlineTableEditor(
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
internal fun WriterCentimeterRuler(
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
internal fun VisualTableGridPickerDialog(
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
