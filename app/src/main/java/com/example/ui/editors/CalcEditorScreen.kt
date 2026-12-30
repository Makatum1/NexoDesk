package com.example.ui.editors

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatAlignLeft
import androidx.compose.material.icons.automirrored.filled.FormatAlignRight
import androidx.compose.material.icons.automirrored.filled.MergeType
import androidx.compose.material.icons.automirrored.filled.NoteAdd
import androidx.compose.material.icons.automirrored.filled.Rule
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.automirrored.filled.WrapText
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.BorderAll
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Euro
import androidx.compose.material.icons.filled.FilterAlt
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.FormatAlignCenter
import androidx.compose.material.icons.filled.FormatBold
import androidx.compose.material.icons.filled.FormatColorFill
import androidx.compose.material.icons.filled.FormatColorText
import androidx.compose.material.icons.filled.FormatItalic
import androidx.compose.material.icons.filled.FormatUnderlined
import androidx.compose.material.icons.filled.Functions
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Percent
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.PivotTableChart
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.UnfoldLess
import androidx.compose.material.icons.filled.UnfoldMore
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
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
import com.example.engine.CalcDeleteImpact
import com.example.engine.CalcSheetOperations
import com.example.engine.CalcStructuralEditResult
import com.example.engine.FormulaEngine
import com.example.model.CalcCell
import com.example.model.CalcChartSpec
import com.example.model.CalcChartType
import com.example.model.CalcSheet
import com.example.model.CalcWorkbook
import com.example.model.CellCoord
import com.example.model.CellNumberFormat
import com.example.model.CellStyle
import com.example.model.DocumentFormat
import com.example.model.EsFormat
import com.example.model.OfficeModule
import com.example.model.TextAlignOption
import com.example.ui.components.FocalZoomMath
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
import com.example.ui.theme.CalcGreen
import com.example.ui.theme.CellHeaderBgDark
import com.example.ui.theme.CellHeaderBgLight
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.GridLineDark
import com.example.ui.theme.GridLineLight
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.roundToInt

private val CALC_TABS = listOf("Archivo", "Inicio", "Insertar", "Datos")
private val CALC_TEXT_COLORS = listOf("#171C24", "#107C41", "#0066CC", "#D24726", "#B91C1C", "#6D28D9")
private val CALC_FILL_COLORS = listOf(null, "#E0F5E9", "#E3F0FF", "#FEF08A", "#FFEDD5", "#FEE2E2", "#F3E8FF")

private data class CalcZoomCommit(
    val targetScrollX: Int,
    val targetRowIdx: Int,
    val targetRowOffset: Int
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CalcEditorScreen(
    entity: DocumentEntity,
    workbook: CalcWorkbook,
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
    onUpdateWorkbook: (CalcWorkbook) -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onSave: () -> Unit,
    onConvertFormat: (DocumentFormat) -> Unit,
    onExportFile: () -> Unit,
    onExportPdf: () -> Unit,
    onShare: () -> Unit,
    onMessage: (String) -> Unit = {}
) {
    BackHandler {
        if (openMenuIndex != null) onCloseMenu() else onBack()
    }

    val activeSheetIdx = workbook.activeSheetIndex.coerceIn(0, (workbook.sheets.size - 1).coerceAtLeast(0))
    val activeSheet = workbook.sheets.getOrNull(activeSheetIdx) ?: CalcSheet(name = "Hoja 1")

    var sidebarOpen by remember { mutableStateOf(false) }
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

    var selectedCoord by remember(activeSheet.id) { mutableStateOf(CellCoord(0, 0)) }
    val selectedCell = activeSheet.cells[selectedCoord] ?: CalcCell()
    val selectedStyle = selectedCell.style
    var formulaDraft by remember(activeSheet.id, selectedCoord) {
        mutableStateOf(selectedCell.rawInput)
    }

    LaunchedEffect(selectedCell.rawInput) {
        if (formulaDraft != selectedCell.rawInput) {
            formulaDraft = selectedCell.rawInput
        }
    }

    var showTextColorMenu by remember { mutableStateOf(false) }
    var showFillColorMenu by remember { mutableStateOf(false) }
    var showFunctionDialog by remember { mutableStateOf(false) }
    var showCommentDialog by remember { mutableStateOf(false) }
    var showLinkDialog by remember { mutableStateOf(false) }
    var showRenameSheetDialog by remember { mutableStateOf(false) }
    var showCalcAiDialog by remember { mutableStateOf(false) }
    var headerContextTarget by remember(activeSheet.id) { mutableStateOf<CalcHeaderContext?>(null) }
    var pendingHeaderDeleteConfirm by remember(activeSheet.id) {
        mutableStateOf<Pair<CalcHeaderContext, CalcDeleteImpact>?>(null)
    }
    val haptic = LocalHapticFeedback.current

    fun buildSheetSummaryForAi(): String {
        val entries = activeSheet.cells.entries
            .filter { it.value.rawInput.isNotBlank() }
            .sortedWith(compareBy({ it.key.row }, { it.key.col }))
            .take(60)
        if (entries.isEmpty()) return "(Hoja vacía: ${activeSheet.name})"
        return "Hoja «${activeSheet.name}»:\n" + entries.joinToString("\n") { (coord, cell) ->
            val evaluated = FormulaEngine.evaluateCell(activeSheet, coord).displayValue
            "${coord.toA1()}: ${cell.rawInput}" + if (evaluated != cell.rawInput) " (= $evaluated)" else ""
        }
    }

    fun updateActiveSheet(transform: (CalcSheet) -> CalcSheet) {
        val updatedSheets = workbook.sheets.mapIndexed { idx, s ->
            if (idx == activeSheetIdx) transform(s) else s
        }
        onUpdateWorkbook(workbook.copy(sheets = updatedSheets))
    }

    fun commitCellInput(raw: String, coord: CellCoord = selectedCoord) {
        updateActiveSheet { sheet ->
            val current = sheet.cells[coord] ?: CalcCell()
            val updated = sheet.cells.toMutableMap()
            if (raw.isEmpty() && current.style == CellStyle() && current.comment == null) {
                updated.remove(coord)
            } else {
                updated[coord] = current.copy(rawInput = raw)
            }
            sheet.copy(cells = updated)
        }
    }

    fun updateSelectedCellStyle(transform: (CellStyle) -> CellStyle) {
        updateActiveSheet { sheet ->
            val current = sheet.cells[selectedCoord] ?: CalcCell()
            val updated = sheet.cells.toMutableMap()
            updated[selectedCoord] = current.copy(style = transform(current.style))
            sheet.copy(cells = updated)
        }
    }

    fun applyStructuralEdit(result: CalcStructuralEditResult, summary: String) {
        updateActiveSheet { result.sheet }
        selectedCoord = result.newSelectedCoord
        formulaDraft = result.sheet.cells[result.newSelectedCoord]?.rawInput.orEmpty()
        val detail = when {
            result.brokenFormulasCount > 0 -> "$summary (${result.brokenFormulasCount} fórmula(s) con #¡REF!)"
            result.adjustedFormulasCount > 0 -> "$summary • ${result.adjustedFormulasCount} fórmula(s) ajustada(s)"
            else -> summary
        }
        onMessage(detail)
    }

    fun requestDeleteHeader(target: CalcHeaderContext) {
        when (target) {
            is CalcHeaderContext.Row -> {
                val impact = CalcSheetOperations.analyzeDeleteRow(activeSheet, target.index)
                if (!impact.canDelete) {
                    onMessage("No se puede eliminar la única fila de la hoja.")
                    return
                }
                if (impact.hasData || impact.brokenOrUnsafeFormulaCells.isNotEmpty()) {
                    pendingHeaderDeleteConfirm = target to impact
                } else {
                    CalcSheetOperations.deleteRow(activeSheet, target.index, selectedCoord.col)?.let {
                        applyStructuralEdit(it, "Fila ${target.index + 1} eliminada")
                    }
                }
            }
            is CalcHeaderContext.Column -> {
                val impact = CalcSheetOperations.analyzeDeleteColumn(activeSheet, target.index)
                if (!impact.canDelete) {
                    onMessage("No se puede eliminar la única columna de la hoja.")
                    return
                }
                if (impact.hasData || impact.brokenOrUnsafeFormulaCells.isNotEmpty()) {
                    pendingHeaderDeleteConfirm = target to impact
                } else {
                    CalcSheetOperations.deleteColumn(activeSheet, target.index, selectedCoord.row)?.let {
                        applyStructuralEdit(
                            it,
                            "Columna ${CellCoord.colIndexToLetter(target.index)} eliminada"
                        )
                    }
                }
            }
        }
    }

    fun sortActiveColumn(ascending: Boolean) {
        updateActiveSheet { sheet ->
            val col = selectedCoord.col
            // Encuentra filas con datos (dejando fila 0 como encabezado si tiene texto)
            val dataRows = (1 until sheet.rowCount).filter { r ->
                (0 until sheet.colCount).any { c ->
                    !sheet.cells[CellCoord(r, c)]?.rawInput.isNullOrBlank()
                }
            }
            if (dataRows.size <= 1) return@updateActiveSheet sheet

            val rowComparator = Comparator<Int> { r1, r2 ->
                val eval1 = FormulaEngine.evaluateCell(sheet, CellCoord(r1, col))
                val eval2 = FormulaEngine.evaluateCell(sheet, CellCoord(r2, col))
                val n1 = eval1.numericValue
                val n2 = eval2.numericValue
                when {
                    n1 != null && n2 != null -> n1.compareTo(n2)
                    n1 != null -> -1
                    n2 != null -> 1
                    else -> eval1.displayValue.lowercase(EsFormat.spanishLocale)
                        .compareTo(eval2.displayValue.lowercase(EsFormat.spanishLocale))
                }
            }
            val sortedRows = if (ascending) {
                dataRows.sortedWith(rowComparator)
            } else {
                dataRows.sortedWith(rowComparator.reversed())
            }

            val newCells = sheet.cells.toMutableMap()
            // Borrar posiciones originales de las filas ordenables
            dataRows.forEach { r ->
                for (c in 0 until sheet.colCount) {
                    newCells.remove(CellCoord(r, c))
                }
            }
            // Escribir en orden nuevo
            sortedRows.forEachIndexed { targetIdx, sourceRow ->
                val destRow = dataRows[targetIdx]
                for (c in 0 until sheet.colCount) {
                    sheet.cells[CellCoord(sourceRow, c)]?.let { cell ->
                        newCells[CellCoord(destRow, c)] = cell
                    }
                }
            }
            sheet.copy(cells = newCells)
        }
    }

    fun insertAutoSum() {
        val col = selectedCoord.col
        var topRow = selectedCoord.row - 1
        while (topRow >= 0) {
            val v = FormulaEngine.evaluateCell(activeSheet, CellCoord(topRow, col))
            if (v.numericValue != null) {
                topRow--
            } else break
        }
        val startRow = (topRow + 1).coerceAtMost(selectedCoord.row - 1).coerceAtLeast(0)
        val endRow = (selectedCoord.row - 1).coerceAtLeast(startRow)
        val colLetter = CellCoord.colIndexToLetter(col)
        val formula = "=SUMA($colLetter${startRow + 1}:$colLetter${endRow + 1})"
        formulaDraft = formula
        commitCellInput(formula)
    }

    fun generatePivotTableSheet() {
        // Agrupa columna 0 (etiquetas) y suma los valores numéricos de columna 1 (o columna seleccionada)
        val labelCol = 0
        val valueCol = if (selectedCoord.col > 0) selectedCoord.col else 1
        val totals = linkedMapOf<String, Double>()
        for (r in 1 until activeSheet.rowCount) {
            val label = FormulaEngine.evaluateCell(activeSheet, CellCoord(r, labelCol)).displayValue.trim()
            val num = FormulaEngine.evaluateCell(activeSheet, CellCoord(r, valueCol)).numericValue
            if (label.isNotEmpty() && num != null) {
                totals[label] = (totals[label] ?: 0.0) + num
            }
        }
        val cells = mutableMapOf<CellCoord, CalcCell>()
        val headerStyle = CellStyle(bold = true, backgroundColorHex = "#E0F5E9", textColorHex = "#107C41", hasBorder = true)
        cells[CellCoord(0, 0)] = CalcCell("Categoría (Tabla dinámica)", headerStyle)
        cells[CellCoord(0, 1)] = CalcCell("Suma total", headerStyle)
        var row = 1
        if (totals.isEmpty()) {
            cells[CellCoord(1, 0)] = CalcCell("Sin datos numéricos en B")
            cells[CellCoord(1, 1)] = CalcCell("0")
        } else {
            totals.forEach { (k, v) ->
                cells[CellCoord(row, 0)] = CalcCell(k, CellStyle(hasBorder = true))
                cells[CellCoord(row, 1)] = CalcCell(
                    EsFormat.formatNumber(v, decimals = 2, fixedDecimals = true),
                    CellStyle(numberFormat = CellNumberFormat.NUMBER, align = TextAlignOption.RIGHT, hasBorder = true)
                )
                row++
            }
            cells[CellCoord(row, 0)] = CalcCell("Total general", headerStyle)
            cells[CellCoord(row, 1)] = CalcCell(
                "=SUMA(B2:B$row)",
                headerStyle.copy(numberFormat = CellNumberFormat.NUMBER, align = TextAlignOption.RIGHT)
            )
        }
        val pivotSheet = CalcSheet(
            name = "Dinámica ${workbook.sheets.size + 1}",
            rowCount = 50,
            colCount = 26,
            cells = cells,
            chart = CalcChartSpec(title = "Resumen tabla dinámica", type = CalcChartType.BAR, labelColumn = 0, valueColumn = 1)
        )
        onUpdateWorkbook(
            workbook.copy(
                sheets = workbook.sheets + pivotSheet,
                activeSheetIndex = workbook.sheets.size
            )
        )
    }

    val horizontalScrollState = rememberScrollState()
    val calcListState = rememberLazyListState()
    val zoomScale = pinchZoomState.settledZoomPercent / 100f
    val rowCount = activeSheet.rowCount.coerceAtLeast(1)
    val colCount = activeSheet.colCount.coerceAtLeast(1)
    val gridLineColor = if (isDarkTheme) GridLineDark else GridLineLight
    val headerBg = if (isDarkTheme) CellHeaderBgDark else CellHeaderBgLight

    // Filas visibles según filtro automático y agrupación
    val visibleRowIndices = remember(activeSheet.cells, activeSheet.autoFilterEnabled, activeSheet.activeFilterQuery, activeSheet.groupedRowsCollapsed, rowCount) {
        val base = (0 until rowCount).toList()
        val afterGroup = if (activeSheet.groupedRowsCollapsed) {
            base.filter { it == 0 || it > 5 }
        } else base
        if (activeSheet.autoFilterEnabled && activeSheet.activeFilterQuery.isNotBlank()) {
            val q = activeSheet.activeFilterQuery.trim().lowercase()
            afterGroup.filter { r ->
                r == 0 || (0 until colCount).any { c ->
                    activeSheet.cells[CellCoord(r, c)]?.rawInput?.lowercase()?.contains(q) == true
                }
            }
        } else afterGroup
    }

    // Estadísticas contextuales de la columna seleccionada para la barra de estado
    val columnStats = remember(activeSheet.cells, selectedCoord.col, rowCount) {
        val nums = (0 until rowCount).mapNotNull { r ->
            FormulaEngine.evaluateCell(activeSheet, CellCoord(r, selectedCoord.col)).numericValue
        }
        if (nums.isEmpty()) {
            "Columna ${CellCoord.colIndexToLetter(selectedCoord.col)} • Celda ${selectedCoord.toA1()}"
        } else {
            val sum = nums.sum()
            val avg = sum / nums.size
            "Celda ${selectedCoord.toA1()} • Suma: ${EsFormat.formatNumber(sum)} • Prom: ${EsFormat.formatNumber(avg)} • Recuento: ${nums.size}"
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
    ) {
        // 1. Barra superior global
        NexoDeskNotebookHeader(
            activeModule = OfficeModule.CALC,
            documentTitle = workbook.title,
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

        // 2. Barra Notebookbar (Ribbon) de Calc
        NotebookbarRibbon(
            tabs = CALC_TABS,
            selectedTabIndex = openMenuIndex,
            accentColor = CalcGreen,
            onSelectTab = onToggleMenu
        ) {
            when (openMenuIndex) {
                0 -> { // ARCHIVO
                    RibbonGroup("Libro") {
                        RibbonActionButton(
                            icon = Icons.AutoMirrored.Filled.NoteAdd,
                            label = "Nuevo",
                            accentColor = CalcGreen,
                            onClick = { onNewDocument(OfficeModule.CALC) }
                        )
                        RibbonActionButton(
                            icon = Icons.Filled.FolderOpen,
                            label = "Abrir",
                            accentColor = CalcGreen,
                            onClick = { onOpenFromDevice() }
                        )
                        RibbonActionButton(
                            icon = Icons.Filled.Save,
                            label = "Guardar",
                            accentColor = CalcGreen,
                            active = hasUnsavedChanges,
                            onClick = { onSave() }
                        )
                        RibbonActionButton(
                            icon = Icons.Filled.SaveAlt,
                            label = "Guardar como",
                            accentColor = CalcGreen,
                            testTag = "calc_ribbon_save_as",
                            onClick = { onExportFile() }
                        )
                    }
                    RibbonGroup("Exportar", showEndDivider = false) {
                        RibbonActionButton(
                            icon = Icons.Filled.SwapHoriz,
                            label = "CSV",
                            accentColor = CalcGreen,
                            onClick = { onConvertFormat(DocumentFormat.CSV) }
                        )
                        RibbonActionButton(
                            icon = Icons.Filled.SwapHoriz,
                            label = "XLSX",
                            accentColor = CalcGreen,
                            onClick = { onConvertFormat(DocumentFormat.XLSX) }
                        )
                        RibbonActionButton(
                            icon = Icons.Filled.PictureAsPdf,
                            label = "PDF",
                            accentColor = CalcGreen,
                            onClick = { onExportPdf() }
                        )
                        RibbonActionButton(
                            icon = Icons.Filled.Print,
                            label = "Imprimir",
                            accentColor = CalcGreen,
                            onClick = { onShare() }
                        )
                    }
                }

                1 -> { // INICIO
                    RibbonGroup("Fuente") {
                        OfficeToolbarButton(
                            icon = Icons.Filled.Remove,
                            contentDescription = "Reducir fuente",
                            accentColor = CalcGreen,
                            onClick = {
                                updateSelectedCellStyle { it.copy(fontSizeSp = (it.fontSizeSp - 1f).coerceAtLeast(9f)) }
                            }
                        )
                        Text(
                            text = "${selectedStyle.fontSizeSp.toInt()}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold
                        )
                        OfficeToolbarButton(
                            icon = Icons.Filled.Add,
                            contentDescription = "Aumentar fuente",
                            accentColor = CalcGreen,
                            onClick = {
                                updateSelectedCellStyle { it.copy(fontSizeSp = (it.fontSizeSp + 1f).coerceAtMost(22f)) }
                            }
                        )
                        OfficeToolbarButton(
                            icon = Icons.Filled.FormatBold,
                            contentDescription = "Negrita",
                            accentColor = CalcGreen,
                            active = selectedStyle.bold,
                            testTag = "calc_bold_btn",
                            onClick = { updateSelectedCellStyle { it.copy(bold = !it.bold) } }
                        )
                        OfficeToolbarButton(
                            icon = Icons.Filled.FormatItalic,
                            contentDescription = "Cursiva",
                            accentColor = CalcGreen,
                            active = selectedStyle.italic,
                            onClick = { updateSelectedCellStyle { it.copy(italic = !it.italic) } }
                        )
                        OfficeToolbarButton(
                            icon = Icons.Filled.FormatUnderlined,
                            contentDescription = "Subrayado",
                            accentColor = CalcGreen,
                            active = selectedStyle.underline,
                            onClick = { updateSelectedCellStyle { it.copy(underline = !it.underline) } }
                        )
                        Box {
                            OfficeColorToolbarButton(
                                icon = Icons.Filled.FormatColorText,
                                contentDescription = "Color de texto",
                                indicatorColor = parseHexColor(selectedStyle.textColorHex, Color.Black),
                                active = showTextColorMenu,
                                accentColor = CalcGreen,
                                onClick = { showTextColorMenu = true }
                            )
                            DropdownMenu(
                                expanded = showTextColorMenu,
                                onDismissRequest = { showTextColorMenu = false }
                            ) {
                                Row(modifier = Modifier.padding(10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    CALC_TEXT_COLORS.forEach { hex ->
                                        Box(
                                            modifier = Modifier
                                                .size(26.dp)
                                                .clip(CircleShape)
                                                .background(parseHexColor(hex, Color.Black))
                                                .border(1.dp, Color.Gray, CircleShape)
                                                .clickable {
                                                    showTextColorMenu = false
                                                    updateSelectedCellStyle { it.copy(textColorHex = hex) }
                                                }
                                        )
                                    }
                                }
                            }
                        }
                        Box {
                            OfficeColorToolbarButton(
                                icon = Icons.Filled.FormatColorFill,
                                contentDescription = "Color de relleno",
                                indicatorColor = parseHexColor(selectedStyle.backgroundColorHex, Color(0xFFE0F5E9)),
                                active = selectedStyle.backgroundColorHex != null,
                                accentColor = CalcGreen,
                                onClick = { showFillColorMenu = true }
                            )
                            DropdownMenu(
                                expanded = showFillColorMenu,
                                onDismissRequest = { showFillColorMenu = false }
                            ) {
                                Row(modifier = Modifier.padding(10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    CALC_FILL_COLORS.forEach { hex ->
                                        Box(
                                            modifier = Modifier
                                                .size(26.dp)
                                                .clip(CircleShape)
                                                .background(if (hex == null) Color.White else parseHexColor(hex, Color.White))
                                                .border(1.dp, Color.Gray, CircleShape)
                                                .clickable {
                                                    showFillColorMenu = false
                                                    updateSelectedCellStyle { it.copy(backgroundColorHex = hex) }
                                                },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (hex == null) {
                                                Icon(Icons.Filled.Close, contentDescription = "Sin relleno", modifier = Modifier.size(14.dp), tint = Color.Gray)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        OfficeToolbarButton(
                            icon = Icons.Filled.BorderAll,
                            contentDescription = "Bordes de celda",
                            accentColor = CalcGreen,
                            active = selectedStyle.hasBorder,
                            onClick = { updateSelectedCellStyle { it.copy(hasBorder = !it.hasBorder) } }
                        )
                    }

                    RibbonGroup("Alineación") {
                        OfficeToolbarButton(
                            icon = Icons.AutoMirrored.Filled.FormatAlignLeft,
                            contentDescription = "Izquierda",
                            accentColor = CalcGreen,
                            active = selectedStyle.align == TextAlignOption.LEFT,
                            onClick = { updateSelectedCellStyle { it.copy(align = TextAlignOption.LEFT) } }
                        )
                        OfficeToolbarButton(
                            icon = Icons.Filled.FormatAlignCenter,
                            contentDescription = "Centrar",
                            accentColor = CalcGreen,
                            active = selectedStyle.align == TextAlignOption.CENTER,
                            onClick = { updateSelectedCellStyle { it.copy(align = TextAlignOption.CENTER) } }
                        )
                        OfficeToolbarButton(
                            icon = Icons.AutoMirrored.Filled.FormatAlignRight,
                            contentDescription = "Derecha",
                            accentColor = CalcGreen,
                            active = selectedStyle.align == TextAlignOption.RIGHT,
                            onClick = { updateSelectedCellStyle { it.copy(align = TextAlignOption.RIGHT) } }
                        )
                        OfficeToolbarButton(
                            icon = Icons.AutoMirrored.Filled.WrapText,
                            contentDescription = "Ajustar texto",
                            accentColor = CalcGreen,
                            active = selectedStyle.wrapText,
                            onClick = { updateSelectedCellStyle { it.copy(wrapText = !it.wrapText) } }
                        )
                        OfficeToolbarButton(
                            icon = Icons.AutoMirrored.Filled.MergeType,
                            contentDescription = "Combinar celdas",
                            accentColor = CalcGreen,
                            active = selectedStyle.isMergedHighlight,
                            onClick = { updateSelectedCellStyle { it.copy(isMergedHighlight = !it.isMergedHighlight) } }
                        )
                    }

                    RibbonGroup("Número") {
                        OfficeToolbarButton(
                            icon = Icons.Filled.Euro,
                            contentDescription = "Moneda €",
                            accentColor = CalcGreen,
                            active = selectedStyle.numberFormat == CellNumberFormat.CURRENCY,
                            onClick = {
                                updateSelectedCellStyle {
                                    it.copy(
                                        numberFormat = if (it.numberFormat == CellNumberFormat.CURRENCY) CellNumberFormat.GENERAL else CellNumberFormat.CURRENCY,
                                        align = TextAlignOption.RIGHT
                                    )
                                }
                            }
                        )
                        OfficeToolbarButton(
                            icon = Icons.Filled.Percent,
                            contentDescription = "Porcentaje %",
                            accentColor = CalcGreen,
                            active = selectedStyle.numberFormat == CellNumberFormat.PERCENT,
                            onClick = {
                                updateSelectedCellStyle {
                                    it.copy(
                                        numberFormat = if (it.numberFormat == CellNumberFormat.PERCENT) CellNumberFormat.GENERAL else CellNumberFormat.PERCENT,
                                        align = TextAlignOption.RIGHT
                                    )
                                }
                            }
                        )
                        RibbonPillButton(
                            label = ".0+",
                            accentColor = CalcGreen,
                            onClick = {
                                updateSelectedCellStyle {
                                    it.copy(
                                        numberFormat = if (it.numberFormat == CellNumberFormat.GENERAL) CellNumberFormat.NUMBER else it.numberFormat,
                                        decimals = (it.decimals + 1).coerceAtMost(6)
                                    )
                                }
                            }
                        )
                        RibbonPillButton(
                            label = ".0-",
                            accentColor = CalcGreen,
                            onClick = {
                                updateSelectedCellStyle {
                                    it.copy(
                                        numberFormat = if (it.numberFormat == CellNumberFormat.GENERAL) CellNumberFormat.NUMBER else it.numberFormat,
                                        decimals = (it.decimals - 1).coerceAtLeast(0)
                                    )
                                }
                            }
                        )
                    }

                    RibbonGroup("Cálculo y Orden", showEndDivider = false) {
                        RibbonActionButton(
                            icon = Icons.Filled.Functions,
                            label = "Autosuma",
                            accentColor = CalcGreen,
                            testTag = "calc_autosum_btn",
                            onClick = { insertAutoSum() }
                        )
                        RibbonActionButton(
                            icon = Icons.Filled.AutoAwesome,
                            label = "Asistente IA",
                            accentColor = CalcGreen,
                            testTag = "calc_ai_ribbon_btn",
                            onClick = { showCalcAiDialog = true }
                        )
                        RibbonActionButton(
                            icon = Icons.Filled.ArrowUpward,
                            label = "A-Z",
                            accentColor = CalcGreen,
                            onClick = { sortActiveColumn(ascending = true) }
                        )
                        RibbonActionButton(
                            icon = Icons.Filled.ArrowDownward,
                            label = "Z-A",
                            accentColor = CalcGreen,
                            onClick = { sortActiveColumn(ascending = false) }
                        )
                        RibbonActionButton(
                            icon = Icons.Filled.FilterAlt,
                            label = "Filtro",
                            accentColor = CalcGreen,
                            active = activeSheet.autoFilterEnabled,
                            onClick = {
                                updateActiveSheet { it.copy(autoFilterEnabled = !it.autoFilterEnabled) }
                            }
                        )
                    }
                }

                2 -> { // INSERTAR
                    RibbonGroup("Tablas y Gráficos") {
                        RibbonActionButton(
                            icon = Icons.Filled.PivotTableChart,
                            label = "Dinámica",
                            accentColor = CalcGreen,
                            testTag = "calc_insert_pivot",
                            onClick = { generatePivotTableSheet() }
                        )
                        RibbonActionButton(
                            icon = Icons.Filled.BarChart,
                            label = "Barras",
                            accentColor = CalcGreen,
                            active = activeSheet.chart?.type == CalcChartType.BAR,
                            testTag = "calc_chart_bar",
                            onClick = {
                                updateActiveSheet {
                                    it.copy(
                                        chart = CalcChartSpec(
                                            title = "Gráfico de barras (${it.name})",
                                            type = CalcChartType.BAR,
                                            labelColumn = 0,
                                            valueColumn = if (selectedCoord.col > 0) selectedCoord.col else 1
                                        )
                                    )
                                }
                            }
                        )
                        RibbonActionButton(
                            icon = Icons.AutoMirrored.Filled.ShowChart,
                            label = "Líneas",
                            accentColor = CalcGreen,
                            active = activeSheet.chart?.type == CalcChartType.LINE,
                            onClick = {
                                updateActiveSheet {
                                    it.copy(
                                        chart = CalcChartSpec(
                                            title = "Tendencia (${it.name})",
                                            type = CalcChartType.LINE,
                                            labelColumn = 0,
                                            valueColumn = if (selectedCoord.col > 0) selectedCoord.col else 1
                                        )
                                    )
                                }
                            }
                        )
                        RibbonActionButton(
                            icon = Icons.Filled.PieChart,
                            label = "Circular",
                            accentColor = CalcGreen,
                            active = activeSheet.chart?.type == CalcChartType.PIE,
                            onClick = {
                                updateActiveSheet {
                                    it.copy(
                                        chart = CalcChartSpec(
                                            title = "Distribución (${it.name})",
                                            type = CalcChartType.PIE,
                                            labelColumn = 0,
                                            valueColumn = if (selectedCoord.col > 0) selectedCoord.col else 1
                                        )
                                    )
                                }
                            }
                        )
                    }
                    RibbonGroup("Elementos y Funciones", showEndDivider = false) {
                        RibbonActionButton(
                            icon = Icons.Filled.AddPhotoAlternate,
                            label = "Imagen",
                            accentColor = CalcGreen,
                            onClick = {
                                formulaDraft = "[Imagen adjunta]"
                                commitCellInput("[Imagen adjunta]")
                            }
                        )
                        RibbonActionButton(
                            icon = Icons.Filled.Link,
                            label = "Enlace",
                            accentColor = CalcGreen,
                            onClick = { showLinkDialog = true }
                        )
                        RibbonActionButton(
                            icon = Icons.Filled.AddComment,
                            label = "Comentario",
                            accentColor = CalcGreen,
                            active = !selectedCell.comment.isNullOrBlank(),
                            onClick = { showCommentDialog = true }
                        )
                        RibbonActionButton(
                            icon = Icons.Filled.Functions,
                            label = "Función fx",
                            accentColor = CalcGreen,
                            onClick = { showFunctionDialog = true }
                        )
                        RibbonActionButton(
                            icon = Icons.Filled.AutoAwesome,
                            label = "IA Fórmulas",
                            accentColor = CalcGreen,
                            onClick = { showCalcAiDialog = true }
                        )
                    }
                }

                3 -> { // DATOS
                    RibbonGroup("Ordenar y Filtrar") {
                        RibbonActionButton(
                            icon = Icons.Filled.ArrowUpward,
                            label = "Orden A-Z",
                            accentColor = CalcGreen,
                            onClick = { sortActiveColumn(ascending = true) }
                        )
                        RibbonActionButton(
                            icon = Icons.Filled.ArrowDownward,
                            label = "Orden Z-A",
                            accentColor = CalcGreen,
                            onClick = { sortActiveColumn(ascending = false) }
                        )
                        RibbonActionButton(
                            icon = Icons.Filled.FilterAlt,
                            label = "Filtro auto",
                            accentColor = CalcGreen,
                            active = activeSheet.autoFilterEnabled,
                            onClick = {
                                updateActiveSheet { it.copy(autoFilterEnabled = !it.autoFilterEnabled) }
                            }
                        )
                    }
                    RibbonGroup("Herramientas de datos", showEndDivider = false) {
                        RibbonActionButton(
                            icon = Icons.AutoMirrored.Filled.Rule,
                            label = "Validación",
                            accentColor = CalcGreen,
                            active = activeSheet.numericValidationCol == selectedCoord.col,
                            onClick = {
                                updateActiveSheet {
                                    it.copy(
                                        numericValidationCol = if (it.numericValidationCol == selectedCoord.col) null else selectedCoord.col
                                    )
                                }
                            }
                        )
                        RibbonActionButton(
                            icon = if (activeSheet.groupedRowsCollapsed) Icons.Filled.UnfoldMore else Icons.Filled.UnfoldLess,
                            label = if (activeSheet.groupedRowsCollapsed) "Desagrupar" else "Agrupar",
                            accentColor = CalcGreen,
                            active = activeSheet.groupedRowsCollapsed,
                            onClick = {
                                updateActiveSheet { it.copy(groupedRowsCollapsed = !it.groupedRowsCollapsed) }
                            }
                        )
                    }
                }
            }
        }

        // 3. Barra de fórmulas (A1 + fx + Σ + input + cancelar/confirmar)
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        color = CalcGreen.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, CalcGreen.copy(alpha = 0.35f))
                    ) {
                        Text(
                            text = selectedCoord.toA1(),
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = CalcGreen,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                        )
                    }
                    Surface(
                        onClick = { showFunctionDialog = true },
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow
                    ) {
                        Text(
                            text = "fx",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontStyle = FontStyle.Italic,
                            fontSize = 13.sp,
                            color = CalcGreen,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    Surface(
                        onClick = { showCalcAiDialog = true },
                        shape = RoundedCornerShape(6.dp),
                        color = CalcGreen.copy(alpha = 0.14f)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AutoAwesome,
                                contentDescription = "IA Calc",
                                tint = CalcGreen,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "IA",
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = CalcGreen
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(6.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(6.dp))
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        BasicTextField(
                            value = formulaDraft,
                            onValueChange = {
                                formulaDraft = it
                                commitCellInput(it)
                            },
                            singleLine = true,
                            textStyle = TextStyle(
                                color = MaterialTheme.colorScheme.onSurface,
                                fontFamily = if (formulaDraft.startsWith("=")) JetBrainsMonoFontFamily else MaterialTheme.typography.bodyMedium.fontFamily,
                                fontSize = 13.sp
                            ),
                            cursorBrush = SolidColor(CalcGreen),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("calc_formula_input"),
                            decorationBox = { inner ->
                                if (formulaDraft.isEmpty()) {
                                    Text(
                                        "Escribe un valor o fórmula (=SUMA(B2:B10))…",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                                    )
                                }
                                inner()
                            }
                        )
                    }
                    IconButton(
                        onClick = {
                            formulaDraft = ""
                            commitCellInput("")
                        },
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = "Borrar celda", modifier = Modifier.size(16.dp))
                    }
                    IconButton(
                        onClick = {
                            commitCellInput(formulaDraft)
                            selectedCoord = CellCoord((selectedCoord.row + 1).coerceAtMost(rowCount - 1), selectedCoord.col)
                        },
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(Icons.Filled.Check, contentDescription = "Confirmar celda", tint = CalcGreen, modifier = Modifier.size(18.dp))
                    }
                }

                // Barra opcional de Filtro Automático
                if (activeSheet.autoFilterEnabled) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(CalcGreen.copy(alpha = 0.08f))
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.FilterAlt, contentDescription = null, tint = CalcGreen, modifier = Modifier.size(16.dp))
                        BasicTextField(
                            value = activeSheet.activeFilterQuery,
                            onValueChange = { q -> updateActiveSheet { it.copy(activeFilterQuery = q) } },
                            singleLine = true,
                            textStyle = TextStyle(color = MaterialTheme.colorScheme.onSurface, fontSize = 12.sp),
                            cursorBrush = SolidColor(CalcGreen),
                            modifier = Modifier.weight(1f),
                            decorationBox = { inner ->
                                if (activeSheet.activeFilterQuery.isEmpty()) {
                                    Text(
                                        "Filtrar filas por texto o valor…",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                inner()
                            }
                        )
                        if (activeSheet.activeFilterQuery.isNotEmpty()) {
                            Text(
                                "Limpiar",
                                style = MaterialTheme.typography.labelSmall,
                                color = CalcGreen,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.clickable { updateActiveSheet { it.copy(activeFilterQuery = "") } }
                            )
                        }
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }

        // 4. Área principal: Gráfico opcional + Cuadrícula + Panel lateral derecho colapsable
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {
                    if (openMenuIndex != null) onCloseMenu()
                }
        ) {
            val density = LocalDensity.current
            val colHeaderLogicalPx = with(density) { 28.dp.toPx() }
            val rowHeaderLogicalPx = with(density) { 42.dp.toPx() }
            val cellHeightLogicalPx = with(density) { 30.dp.toPx() }
            var gridViewportSize by remember { mutableStateOf(IntSize.Zero) }
            var pendingCalcCommit by remember { mutableStateOf<CalcZoomCommit?>(null) }
            var lastHandledZoomPercent by remember { mutableFloatStateOf(pinchZoomState.settledZoomPercent) }

            LaunchedEffect(pendingCalcCommit) {
                val commit = pendingCalcCommit ?: return@LaunchedEffect
                withFrameNanos { }
                horizontalScrollState.commitFocalScroll(commit.targetScrollX)
                calcListState.scrollToItem(commit.targetRowIdx, commit.targetRowOffset)
                pendingCalcCommit = null
            }

            LaunchedEffect(zoomPercent) {
                val targetZoom = zoomPercent.coerceIn(50f, 300f)
                if (pinchZoomState.isPinching || pendingCalcCommit != null || abs(targetZoom - lastHandledZoomPercent) < 0.05f) {
                    return@LaunchedEffect
                }
                val oldZoom = lastHandledZoomPercent
                lastHandledZoomPercent = targetZoom
                val gw = gridViewportSize.width.toFloat()
                val gh = gridViewportSize.height.toFloat()
                if (gw <= 0f || gh <= 0f) return@LaunchedEffect

                val oldScale = oldZoom / 100f
                val newScale = targetZoom / 100f
                val cx = gw * 0.5f
                val cy = gh * 0.5f
                val targetScrollX = FocalZoomMath.computeLinearTargetScroll(
                    oldScrollPx = horizontalScrollState.value.toFloat(),
                    oldZoomScale = oldScale,
                    newZoomScale = newScale,
                    oldViewportPos = cx,
                    newViewportPos = cx,
                    stickyHeaderOldPx = rowHeaderLogicalPx * oldScale,
                    stickyHeaderNewPx = rowHeaderLogicalPx * newScale
                )
                val oldRowH = cellHeightLogicalPx * oldScale
                val newRowH = (cellHeightLogicalPx * newScale).roundToInt().coerceAtLeast(1)
                val oldGlobalY = calcListState.firstVisibleItemIndex * oldRowH +
                    calcListState.firstVisibleItemScrollOffset +
                    (cy - colHeaderLogicalPx * oldScale)
                val docRowY = (oldGlobalY / oldScale.coerceAtLeast(0.01f)).coerceAtLeast(0f)
                val desiredGlobalTop = (docRowY * newScale - (cy - colHeaderLogicalPx * newScale)).roundToInt().coerceAtLeast(0)
                val targetIdx = (desiredGlobalTop / newRowH).coerceIn(0, visibleRowIndices.lastIndex.coerceAtLeast(0))
                val targetOff = (desiredGlobalTop - targetIdx * newRowH).coerceAtLeast(0)
                withFrameNanos { }
                horizontalScrollState.commitFocalScroll(targetScrollX)
                calcListState.scrollToItem(targetIdx, targetOff)
            }

            Column(modifier = Modifier.fillMaxSize()) {
                // Tarjeta interactiva de Gráfico en Canvas si está activo
                activeSheet.chart?.let { chartSpec ->
                    CalcLiveChartCard(
                        sheet = activeSheet,
                        chartSpec = chartSpec,
                        onChangeType = { newType ->
                            updateActiveSheet { it.copy(chart = chartSpec.copy(type = newType)) }
                        },
                        onClose = { updateActiveSheet { it.copy(chart = null) } }
                    )
                }

                val cellWidth = 92.dp
                val cellHeight = 30.dp
                val rowHeaderWidth = 42.dp

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .onSizeChanged { gridViewportSize = it }
                        .clipToBounds()
                        .detectTwoFingerPinchZoom(
                            onPinchStart = { initialCentroid ->
                                pendingCalcCommit = null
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
                                val oldScale = oldZoom / 100f
                                val newScale = finalZoom / 100f
                                val targetScrollX = FocalZoomMath.computeLinearTargetScroll(
                                    oldScrollPx = horizontalScrollState.value.toFloat(),
                                    oldZoomScale = oldScale,
                                    newZoomScale = newScale,
                                    oldViewportPos = q.x,
                                    newViewportPos = ref.x,
                                    stickyHeaderOldPx = rowHeaderLogicalPx * oldScale,
                                    stickyHeaderNewPx = rowHeaderLogicalPx * newScale
                                )
                                val oldRowH = cellHeightLogicalPx * oldScale
                                val newRowH = (cellHeightLogicalPx * newScale).roundToInt().coerceAtLeast(1)
                                val oldGlobalY = calcListState.firstVisibleItemIndex * oldRowH +
                                    calcListState.firstVisibleItemScrollOffset +
                                    (q.y - colHeaderLogicalPx * oldScale)
                                val docRowY = (oldGlobalY / oldScale.coerceAtLeast(0.01f)).coerceAtLeast(0f)
                                val desiredGlobalTop = (docRowY * newScale - (ref.y - colHeaderLogicalPx * newScale))
                                    .roundToInt()
                                    .coerceAtLeast(0)
                                val targetIdx = (desiredGlobalTop / newRowH).coerceIn(0, visibleRowIndices.lastIndex.coerceAtLeast(0))
                                val targetOff = (desiredGlobalTop - targetIdx * newRowH).coerceAtLeast(0)
                                lastHandledZoomPercent = finalZoom
                                pendingCalcCommit = CalcZoomCommit(
                                    targetScrollX = targetScrollX,
                                    targetRowIdx = targetIdx,
                                    targetRowOffset = targetOff
                                )
                                pinchZoomState.isPinching = false
                                pinchZoomState.previewRatio = 1f
                                pinchZoomState.previewOffset = Offset.Zero
                                isPinchingZoom = false
                                onZoomChange(finalZoom)
                            }
                        )
                ) {
                    Column(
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
                                    val commit = pendingCalcCommit
                                    if (commit != null) {
                                        val clampedX = commit.targetScrollX.coerceIn(0, horizontalScrollState.maxValue.coerceAtLeast(0))
                                        translationX = (horizontalScrollState.value - clampedX).toFloat()
                                        val rowHPx = cellHeightLogicalPx * zoomScale
                                        val actualGlobalY = calcListState.firstVisibleItemIndex * rowHPx + calcListState.firstVisibleItemScrollOffset
                                        val targetGlobalY = commit.targetRowIdx * rowHPx + commit.targetRowOffset
                                        translationY = actualGlobalY - targetGlobalY
                                    }
                                }
                            }
                    ) {
                // Cabecera fija de columnas A - Z (escala estrictamente visual)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(headerBg)
                ) {
                    Box(modifier = Modifier.visualZoomLayout(zoomScale)) {
                        Box(
                            modifier = Modifier
                                .width(rowHeaderWidth)
                                .height(28.dp)
                                .border(0.5.dp, gridLineColor),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (activeSheet.numericValidationCol != null) "✓" else "",
                                fontSize = 10.sp,
                                color = CalcGreen
                            )
                        }
                    }
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(horizontalScrollState)
                    ) {
                        Row(modifier = Modifier.visualZoomLayout(zoomScale)) {
                            for (c in 0 until colCount) {
                                val isSelectedCol = selectedCoord.col == c
                                val isContextCol = (headerContextTarget as? CalcHeaderContext.Column)?.index == c
                                val isValidatedCol = activeSheet.numericValidationCol == c
                                Box(
                                    modifier = Modifier
                                        .width(cellWidth)
                                        .height(28.dp)
                                        .background(
                                            when {
                                                isContextCol -> CalcGreen.copy(alpha = 0.28f)
                                                isSelectedCol -> CalcGreen.copy(alpha = 0.18f)
                                                else -> headerBg
                                            }
                                        )
                                        .border(
                                            width = if (isContextCol) 1.5.dp else 0.5.dp,
                                            color = if (isContextCol) CalcGreen else gridLineColor
                                        )
                                        .combinedClickable(
                                            onClick = { selectedCoord = CellCoord(selectedCoord.row, c) },
                                            onLongClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                selectedCoord = CellCoord(selectedCoord.row.coerceIn(0, rowCount - 1), c)
                                                headerContextTarget = CalcHeaderContext.Column(c)
                                            }
                                        )
                                        .testTag("calc_col_header_$c"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = CellCoord.colIndexToLetter(c) + if (isValidatedCol) " #" else "",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (isSelectedCol || isContextCol) FontWeight.Bold else FontWeight.SemiBold,
                                        color = if (isSelectedCol || isContextCol) CalcGreen else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                // Filas renderizadas con LazyColumn para rendimiento fluido y zoom visual puro
                LazyColumn(
                    state = calcListState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .testTag("calc_grid_lazy_column")
                ) {
                    items(visibleRowIndices, key = { it }) { r ->
                        val isSelectedRow = selectedCoord.row == r
                        val isContextRow = (headerContextTarget as? CalcHeaderContext.Row)?.index == r
                        Row(modifier = Modifier.fillMaxWidth()) {
                            // Cabecera de número de fila
                            Box(modifier = Modifier.visualZoomLayout(zoomScale)) {
                                Box(
                                    modifier = Modifier
                                        .width(rowHeaderWidth)
                                        .height(cellHeight)
                                        .background(
                                            when {
                                                isContextRow -> CalcGreen.copy(alpha = 0.28f)
                                                isSelectedRow -> CalcGreen.copy(alpha = 0.18f)
                                                else -> headerBg
                                            }
                                        )
                                        .border(
                                            width = if (isContextRow) 1.5.dp else 0.5.dp,
                                            color = if (isContextRow) CalcGreen else gridLineColor
                                        )
                                        .combinedClickable(
                                            onClick = { selectedCoord = CellCoord(r, selectedCoord.col) },
                                            onLongClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                selectedCoord = CellCoord(r, selectedCoord.col.coerceIn(0, colCount - 1))
                                                headerContextTarget = CalcHeaderContext.Row(r)
                                            }
                                        )
                                        .testTag("calc_row_header_$r"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "${r + 1}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (isSelectedRow || isContextRow) FontWeight.Bold else FontWeight.Normal,
                                        color = if (isSelectedRow || isContextRow) CalcGreen else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            // Celdas de la fila (sincronizadas horizontalmente con A - Z, escala visual pura)
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .horizontalScroll(horizontalScrollState)
                            ) {
                                Row(modifier = Modifier.visualZoomLayout(zoomScale)) {
                                    for (c in 0 until colCount) {
                                        val coord = CellCoord(r, c)
                                        val cell = activeSheet.cells[coord]
                                        val isSelected = selectedCoord == coord
                                        val isContextHighlighted = isContextRow || (headerContextTarget as? CalcHeaderContext.Column)?.index == c
                                        val evaluated = if (cell != null && cell.rawInput.isNotEmpty()) {
                                            FormulaEngine.evaluateCell(activeSheet, coord)
                                        } else null

                                        val style = cell?.style ?: CellStyle()
                                        val validationError = activeSheet.numericValidationCol == c &&
                                            r > 0 &&
                                            cell != null &&
                                            cell.rawInput.isNotBlank() &&
                                            evaluated?.numericValue == null

                                        val baseBg = when {
                                            validationError -> ErrorRed.copy(alpha = 0.14f)
                                            style.backgroundColorHex != null -> parseHexColor(style.backgroundColorHex, Color.Transparent)
                                            style.isMergedHighlight -> CalcGreen.copy(alpha = 0.10f)
                                            else -> MaterialTheme.colorScheme.surfaceContainerLowest
                                        }
                                        val cellBg = if (isContextHighlighted && style.backgroundColorHex == null && !validationError) {
                                            CalcGreen.copy(alpha = 0.12f)
                                        } else baseBg
                                        val defaultTextColor = MaterialTheme.colorScheme.onSurface
                                        val cellTextColor = when {
                                            validationError || evaluated?.isError == true -> ErrorRed
                                            isDarkTheme && style.textColorHex.equals("#171C24", ignoreCase = true) -> defaultTextColor
                                            else -> parseHexColor(style.textColorHex, defaultTextColor)
                                        }
                                        val textAlign = when {
                                            style.align == TextAlignOption.CENTER -> TextAlign.Center
                                            style.align == TextAlignOption.RIGHT -> TextAlign.End
                                            evaluated?.numericValue != null -> TextAlign.End
                                            else -> TextAlign.Start
                                        }
                                        val effectiveWidth = if (style.isMergedHighlight) cellWidth * 1.4f else cellWidth

                                        Box(
                                            modifier = Modifier
                                                .width(effectiveWidth)
                                                .height(if (style.wrapText) cellHeight * 1.5f else cellHeight)
                                                .background(cellBg)
                                                .border(
                                                    width = when {
                                                        isSelected -> 2.dp
                                                        style.hasBorder -> 1.2.dp
                                                        else -> 0.5.dp
                                                    },
                                                    color = when {
                                                        isSelected -> CalcGreen
                                                        style.hasBorder -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                                                        else -> gridLineColor
                                                    }
                                                )
                                                .clickable { selectedCoord = coord }
                                                .padding(horizontal = 5.dp, vertical = 2.dp),
                                            contentAlignment = when (textAlign) {
                                                TextAlign.Center -> Alignment.Center
                                                TextAlign.End -> Alignment.CenterEnd
                                                else -> Alignment.CenterStart
                                            }
                                        ) {
                                            if (evaluated != null) {
                                                Text(
                                                    text = evaluated.displayValue,
                                                    fontSize = style.fontSizeSp.sp,
                                                    fontWeight = if (style.bold) FontWeight.Bold else FontWeight.Normal,
                                                    fontStyle = if (style.italic) FontStyle.Italic else FontStyle.Normal,
                                                    textDecoration = if (style.underline) TextDecoration.Underline else TextDecoration.None,
                                                    color = cellTextColor,
                                                    textAlign = textAlign,
                                                    maxLines = if (style.wrapText) 3 else 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.fillMaxWidth()
                                                )
                                            }
                                            // Triángulo verde en esquina superior derecha si tiene comentario
                                            if (!cell?.comment.isNullOrBlank()) {
                                                Box(
                                                    modifier = Modifier
                                                        .align(Alignment.TopEnd)
                                                        .size(6.dp)
                                                        .background(CalcGreen, RoundedCornerShape(1.dp))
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

            // Panel lateral derecho colapsable
            androidx.compose.animation.AnimatedVisibility(
                visible = sidebarOpen,
                enter = slideInHorizontally { it },
                exit = slideOutHorizontally { it },
                modifier = Modifier.align(Alignment.CenterEnd)
            ) {
                OfficeSidebarPanel(
                    accentColor = CalcGreen,
                    onClose = { sidebarOpen = false },
                    propertiesContent = {
                        SidebarSectionHeader("Celda activa: ${selectedCoord.toA1()}", CalcGreen)
                        Text(
                            text = "Contenido: ${selectedCell.rawInput.ifBlank { "(vacía)" }}",
                            style = MaterialTheme.typography.bodySmall
                        )
                        if (!selectedCell.comment.isNullOrBlank()) {
                            Text(
                                text = "Comentario: ${selectedCell.comment}",
                                style = MaterialTheme.typography.bodySmall,
                                color = CalcGreen
                            )
                        }
                        HorizontalDivider()
                        SidebarSectionHeader("Formato numérico", CalcGreen)
                        CellNumberFormat.entries.forEach { fmt ->
                            RibbonPillButton(
                                label = fmt.spanishLabel,
                                accentColor = CalcGreen,
                                active = selectedStyle.numberFormat == fmt,
                                onClick = { updateSelectedCellStyle { it.copy(numberFormat = fmt) } }
                            )
                        }
                        HorizontalDivider()
                        SidebarSectionHeader("Validación y filtro", CalcGreen)
                        Text(
                            text = "Filtro automático: ${if (activeSheet.autoFilterEnabled) "Activo" else "Inactivo"}",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            text = "Columna validada: ${activeSheet.numericValidationCol?.let { CellCoord.colIndexToLetter(it) } ?: "Ninguna"}",
                            style = MaterialTheme.typography.bodySmall
                        )
                    },
                    stylesContent = {
                        SidebarSectionHeader("Estilos rápidos de celda", CalcGreen)
                        val presets = listOf(
                            "Encabezado verde" to CellStyle(bold = true, backgroundColorHex = "#E0F5E9", textColorHex = "#107C41", hasBorder = true),
                            "Total destacado" to CellStyle(bold = true, backgroundColorHex = "#E3F0FF", textColorHex = "#0066CC", align = TextAlignOption.RIGHT, hasBorder = true),
                            "Nota amarilla" to CellStyle(italic = true, backgroundColorHex = "#FEF08A", textColorHex = "#171C24"),
                            "Alerta roja" to CellStyle(bold = true, backgroundColorHex = "#FEE2E2", textColorHex = "#B91C1C"),
                            "Restablecer normal" to CellStyle()
                        )
                        presets.forEach { (name, presetStyle) ->
                            Surface(
                                onClick = { updateSelectedCellStyle { presetStyle } },
                                shape = RoundedCornerShape(8.dp),
                                color = parseHexColor(presetStyle.backgroundColorHex, MaterialTheme.colorScheme.surfaceContainerLow),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = name,
                                    color = parseHexColor(presetStyle.textColorHex, MaterialTheme.colorScheme.onSurface),
                                    fontWeight = if (presetStyle.bold) FontWeight.Bold else FontWeight.Medium,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }
                    },
                    navigatorContent = {
                        SidebarSectionHeader("Hojas (${workbook.sheets.size})", CalcGreen)
                        workbook.sheets.forEachIndexed { idx, s ->
                            Surface(
                                onClick = { onUpdateWorkbook(workbook.copy(activeSheetIndex = idx)) },
                                shape = RoundedCornerShape(6.dp),
                                color = if (idx == activeSheetIdx) CalcGreen.copy(alpha = 0.14f) else Color.Transparent,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "• ${s.name} (${s.cells.size} celdas)",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = if (idx == activeSheetIdx) FontWeight.Bold else FontWeight.Normal,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                )
                            }
                        }
                        HorizontalDivider()
                        val formulas = activeSheet.cells.entries.filter { it.value.rawInput.startsWith("=") }
                        SidebarSectionHeader("Fórmulas (${formulas.size})", CalcGreen)
                        if (formulas.isEmpty()) {
                            Text("Sin fórmulas en esta hoja.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            formulas.take(12).forEach { (coord, cell) ->
                                Text(
                                    text = "${coord.toA1()}: ${cell.rawInput}",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 11.sp,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { selectedCoord = coord }
                                        .padding(vertical = 3.dp)
                                )
                            }
                        }
                    }
                )
            }

            ZoomPercentageIndicatorOverlay(
                zoomPercent = displayZoomPercent,
                visible = showZoomHud,
                accentColor = CalcGreen,
                onResetZoom = { onZoomChange(100f) },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(12.dp)
            )
        }

        // 5. Pestañas de hojas abajo (Hoja 1, Hoja 2, +)
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    workbook.sheets.forEachIndexed { idx, sheet ->
                        val active = idx == activeSheetIdx
                        Surface(
                            onClick = {
                                if (active) showRenameSheetDialog = true
                                else onUpdateWorkbook(workbook.copy(activeSheetIndex = idx))
                            },
                            shape = RoundedCornerShape(6.dp),
                            color = if (active) MaterialTheme.colorScheme.surfaceContainerLowest else Color.Transparent,
                            border = BorderStroke(
                                1.dp,
                                if (active) CalcGreen else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier.testTag("calc_sheet_tab_$idx")
                        ) {
                            Text(
                                text = sheet.name,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                color = if (active) CalcGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                    Surface(
                        onClick = {
                            val nextIdx = workbook.sheets.size + 1
                            val newSheet = CalcSheet(name = "Hoja $nextIdx", rowCount = 50, colCount = 26)
                            onUpdateWorkbook(
                                workbook.copy(
                                    sheets = workbook.sheets + newSheet,
                                    activeSheetIndex = workbook.sheets.size
                                )
                            )
                        },
                        shape = RoundedCornerShape(6.dp),
                        color = CalcGreen.copy(alpha = 0.14f),
                        modifier = Modifier.testTag("calc_add_sheet_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = "Añadir hoja", tint = CalcGreen, modifier = Modifier.size(15.dp))
                        }
                    }
                }
            }
        }

        // 6. Barra de estado inferior con zoom (50% - 300%) y restablecer puntual 100 %
        OfficeStatusBarWithZoom(
            statusText = "$columnStats • ${activeSheet.name} • .${entity.formatExtension.uppercase()}",
            accentColor = CalcGreen,
            zoomPercent = displayZoomPercent,
            onZoomChange = {
                showZoomHud = true
                onZoomChange(it)
            }
        )
    }

    CalcDialogsAndSheets(
        workbook = workbook,
        activeSheetIdx = activeSheetIdx,
        activeSheet = activeSheet,
        selectedCoord = selectedCoord,
        selectedCell = selectedCell,
        rowCount = rowCount,
        colCount = colCount,
        showFunctionDialog = showFunctionDialog,
        onDismissFunctionDialog = { showFunctionDialog = false },
        showCommentDialog = showCommentDialog,
        onDismissCommentDialog = { showCommentDialog = false },
        showLinkDialog = showLinkDialog,
        onDismissLinkDialog = { showLinkDialog = false },
        showCalcAiDialog = showCalcAiDialog,
        onDismissCalcAiDialog = { showCalcAiDialog = false },
        showRenameSheetDialog = showRenameSheetDialog,
        onDismissRenameSheetDialog = { showRenameSheetDialog = false },
        headerContextTarget = headerContextTarget,
        onDismissHeaderContext = { headerContextTarget = null },
        pendingHeaderDeleteConfirm = pendingHeaderDeleteConfirm,
        onDismissHeaderDeleteConfirm = { pendingHeaderDeleteConfirm = null },
        onSetFormulaDraft = { formulaDraft = it },
        onCommitCellInput = { commitCellInput(it) },
        onUpdateActiveSheet = ::updateActiveSheet,
        onUpdateSelectedCellStyle = ::updateSelectedCellStyle,
        onUpdateWorkbook = onUpdateWorkbook,
        onBuildSheetSummaryForAi = ::buildSheetSummaryForAi,
        onApplyStructuralEdit = ::applyStructuralEdit,
        onRequestDeleteHeader = ::requestDeleteHeader,
        onMessage = onMessage
    )
}
