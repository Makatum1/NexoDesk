package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.automirrored.filled.ViewSidebar
import com.example.data.RecentDocumentEntry
import com.example.data.RecentItemKind
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.OfficeModule
import com.example.ui.theme.CalcGreen
import com.example.ui.theme.ImpressAmber
import com.example.ui.theme.WriterBlue
import kotlin.math.roundToInt

/**
 * Barra superior estilo Notebookbar con selector de módulo (Texto, Cálculo, Presentación),
 * título del documento editable, guardar, deshacer/rehacer, panel lateral y modo claro/oscuro.
 */
@Composable
fun NexoDeskNotebookHeader(
    activeModule: OfficeModule,
    documentTitle: String,
    formatExtension: String,
    hasUnsavedChanges: Boolean,
    canUndo: Boolean,
    canRedo: Boolean,
    sidebarOpen: Boolean,
    isDarkTheme: Boolean,
    onBackToBrowser: () -> Unit,
    onSwitchModule: (OfficeModule) -> Unit,
    onTitleChange: (String) -> Unit,
    onSave: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onToggleSidebar: () -> Unit,
    onToggleTheme: () -> Unit = {},
    recentDocuments: List<RecentDocumentEntry> = emptyList(),
    currentDocumentId: String? = null,
    onSelectRecent: (RecentDocumentEntry) -> Unit = {}
) {
    val accentColor = modulePrimaryColor(activeModule)

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        shadowElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Línea superior de color del módulo bajo la barra de estado
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(accentColor)
                    .statusBarsPadding()
                    .height(3.dp)
            )

            // Fila 1: Selector de módulo + acciones rápidas (Guardar, Deshacer/Rehacer, Sidebar, Tema)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                IconButton(
                    onClick = onBackToBrowser,
                    modifier = Modifier
                        .size(36.dp)
                        .testTag("header_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Explorador de documentos",
                        modifier = Modifier.size(19.dp)
                    )
                }

                Image(
                    painter = painterResource(id = R.drawable.ic_nexodesk_logo),
                    contentDescription = "NexoDesk",
                    modifier = Modifier
                        .size(22.dp)
                        .clip(RoundedCornerShape(5.dp))
                )

                // Selector rápido de los 3 módulos con color acento oficial
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ModuleSwitcherChip(
                        label = "Texto",
                        selected = activeModule == OfficeModule.WRITER,
                        color = WriterBlue,
                        tag = "switch_module_writer",
                        onClick = { if (activeModule != OfficeModule.WRITER) onSwitchModule(OfficeModule.WRITER) }
                    )
                    ModuleSwitcherChip(
                        label = "Cálculo",
                        selected = activeModule == OfficeModule.CALC,
                        color = CalcGreen,
                        tag = "switch_module_calc",
                        onClick = { if (activeModule != OfficeModule.CALC) onSwitchModule(OfficeModule.CALC) }
                    )
                    ModuleSwitcherChip(
                        label = "Presentación",
                        selected = activeModule == OfficeModule.IMPRESS,
                        color = ImpressAmber,
                        tag = "switch_module_impress",
                        onClick = { if (activeModule != OfficeModule.IMPRESS) onSwitchModule(OfficeModule.IMPRESS) }
                    )
                }

                OfficeToolbarButton(
                    icon = Icons.Filled.Save,
                    contentDescription = "Guardar",
                    accentColor = accentColor,
                    active = hasUnsavedChanges,
                    testTag = "header_save_button",
                    onClick = onSave
                )
                OfficeToolbarButton(
                    icon = Icons.AutoMirrored.Filled.Undo,
                    contentDescription = "Deshacer",
                    accentColor = accentColor,
                    enabled = canUndo,
                    testTag = "header_undo_button",
                    onClick = onUndo
                )
                OfficeToolbarButton(
                    icon = Icons.AutoMirrored.Filled.Redo,
                    contentDescription = "Rehacer",
                    accentColor = accentColor,
                    enabled = canRedo,
                    testTag = "header_redo_button",
                    onClick = onRedo
                )
                OfficeToolbarButton(
                    icon = Icons.AutoMirrored.Filled.ViewSidebar,
                    contentDescription = "Panel lateral derecho",
                    accentColor = accentColor,
                    active = sidebarOpen,
                    testTag = "header_sidebar_toggle",
                    onClick = onToggleSidebar
                )
                RecentDocumentsActionButton(
                    recentDocuments = recentDocuments,
                    currentItemId = currentDocumentId,
                    currentItemKind = RecentItemKind.DOCUMENT,
                    accentColor = accentColor,
                    iconTint = accentColor,
                    compactSize = true,
                    testTag = "header_recent_documents_button",
                    onSelectRecent = onSelectRecent
                )
            }

            // Fila 2: Título del documento editable + extensión + estado de guardado
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.65f))
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BasicTextField(
                    value = documentTitle,
                    onValueChange = onTitleChange,
                    singleLine = true,
                    textStyle = TextStyle(
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.5.sp
                    ),
                    cursorBrush = SolidColor(accentColor),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("header_title_input")
                )
                Surface(
                    color = accentColor.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(4.dp)
                ) {
                    Text(
                        text = ".${formatExtension.uppercase()}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = accentColor,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                    )
                }
                Text(
                    text = if (hasUnsavedChanges) "• Modificado" else "✓ Guardado",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (hasUnsavedChanges) accentColor else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}

@Composable
private fun ModuleSwitcherChip(
    label: String,
    selected: Boolean,
    color: Color,
    tag: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(7.dp),
        color = if (selected) color else MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, if (selected) color else MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.testTag(tag)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
        )
    }
}

/**
 * Barra de pestañas Notebookbar (Ribbon) con pestañas compactas arriba y grupos de botones
 * separados por líneas verticales sutiles con etiquetas inferiores pequeñas.
 */
@Composable
fun NotebookbarRibbon(
    tabs: List<String>,
    selectedTabIndex: Int?,
    accentColor: Color,
    onSelectTab: (Int) -> Unit,
    ribbonContent: @Composable RowScope.() -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Fila de botones de menú superior (cerrados por defecto hasta que se pulsa uno)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                tabs.forEachIndexed { idx, tabLabel ->
                    val selected = selectedTabIndex != null && idx == selectedTabIndex
                    Column(
                        modifier = Modifier
                            .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                            .background(if (selected) MaterialTheme.colorScheme.surfaceContainerLowest else Color.Transparent)
                            .clickable { onSelectTab(idx) }
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                            .testTag("ribbon_tab_${tabLabel.lowercase()}"),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = tabLabel,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) accentColor else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(2.dp))
                        Box(
                            modifier = Modifier
                                .width(if (selected) 26.dp else 0.dp)
                                .height(2.dp)
                                .background(accentColor, RoundedCornerShape(1.dp))
                        )
                    }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Banda desplegable visible solo cuando hay un menú superior abierto
            AnimatedVisibility(
                visible = selectedTabIndex != null,
                enter = expandVertically(),
                exit = shrinkVertically()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        content = ribbonContent
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
        }
    }
}

/**
 * Grupo de controles del Ribbon con separador vertical sutil a la derecha y etiqueta pequeña inferior.
 */
@Composable
fun RibbonGroup(
    label: String,
    showEndDivider: Boolean = true,
    content: @Composable RowScope.() -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                content = content
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = label,
                fontSize = 9.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
        if (showEndDivider) {
            Box(
                modifier = Modifier
                    .padding(horizontal = 4.dp)
                    .width(1.dp)
                    .height(44.dp)
                    .background(MaterialTheme.colorScheme.outlineVariant)
            )
        }
    }
}

/**
 * Botón del Ribbon con icono arriba y etiqueta breve abajo.
 */
@Composable
fun RibbonActionButton(
    icon: ImageVector,
    label: String,
    accentColor: Color,
    active: Boolean = false,
    enabled: Boolean = true,
    testTag: String? = null,
    onClick: () -> Unit
) {
    RibbonActionButtonShell(
        label = label,
        accentColor = accentColor,
        active = active,
        enabled = enabled,
        testTag = testTag,
        onClick = onClick
    ) { tint ->
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(18.dp)
        )
    }
}

/**
 * Variante de [RibbonActionButton] con icono [Painter] personalizado (p. ej. goma de borrar).
 */
@Composable
fun RibbonPainterActionButton(
    painter: Painter,
    label: String,
    accentColor: Color,
    contentDescription: String = label,
    active: Boolean = false,
    enabled: Boolean = true,
    testTag: String? = null,
    onClick: () -> Unit
) {
    RibbonActionButtonShell(
        label = label,
        accentColor = accentColor,
        active = active,
        enabled = enabled,
        testTag = testTag,
        onClick = onClick
    ) { tint ->
        Icon(
            painter = painter,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun RibbonActionButtonShell(
    label: String,
    accentColor: Color,
    active: Boolean,
    enabled: Boolean,
    testTag: String?,
    onClick: () -> Unit,
    iconContent: @Composable (Color) -> Unit
) {
    val bg = if (active) accentColor.copy(alpha = 0.15f) else Color.Transparent
    val tint = when {
        !enabled -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.30f)
        active -> accentColor
        else -> MaterialTheme.colorScheme.onSurface
    }
    Column(
        modifier = Modifier
            .widthIn(min = 44.dp)
            .clip(RoundedCornerShape(7.dp))
            .background(bg)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 4.dp)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        iconContent(tint)
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            fontSize = 10.sp,
            color = tint,
            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Botón compacto de texto/estilo para estilos rápidos o selectores en el Ribbon.
 */
@Composable
fun RibbonPillButton(
    label: String,
    accentColor: Color,
    active: Boolean = false,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(6.dp),
        color = if (active) accentColor.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, if (active) accentColor else MaterialTheme.colorScheme.outlineVariant)
    ) {
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
            color = if (active) accentColor else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
        )
    }
}

/**
 * Barra de estado inferior con información contextual del módulo activo y slider de zoom (50 % - 300 %)
 * con botón puntual de restablecimiento al 100 % sin bloquear gestos posteriores.
 */
@Composable
fun OfficeStatusBarWithZoom(
    statusText: String,
    accentColor: Color,
    zoomPercent: Float,
    onZoomChange: (Float) -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
    ) {
        Column {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(36.dp)
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Slider(
                        value = zoomPercent.coerceIn(50f, 300f),
                        onValueChange = { onZoomChange(it.coerceIn(50f, 300f)) },
                        valueRange = 50f..300f,
                        colors = SliderDefaults.colors(
                            thumbColor = accentColor,
                            activeTrackColor = accentColor
                        ),
                        modifier = Modifier
                            .width(86.dp)
                            .testTag("status_zoom_slider")
                    )
                    Text(
                        text = "${zoomPercent.roundToInt()} %",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = accentColor,
                        maxLines = 1
                    )
                    Surface(
                        onClick = { onZoomChange(100f) },
                        shape = RoundedCornerShape(5.dp),
                        color = if (kotlin.math.abs(zoomPercent - 100f) < 0.5f) {
                            accentColor.copy(alpha = 0.14f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLowest
                        },
                        border = BorderStroke(
                            1.dp,
                            accentColor.copy(alpha = if (kotlin.math.abs(zoomPercent - 100f) < 0.5f) 0.55f else 0.35f)
                        ),
                        modifier = Modifier.testTag("status_zoom_reset_100")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.RestartAlt,
                                contentDescription = "Restablecer zoom al 100 %",
                                tint = accentColor,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = "100 %",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = accentColor,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}
