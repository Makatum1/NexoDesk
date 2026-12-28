package com.example.ui.browser

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.data.OfficeTemplate
import com.example.data.TemplateCatalog
import com.example.data.UserSettings
import com.example.model.DocumentFormat
import com.example.model.OfficeModule
import com.example.ui.components.CreateDocumentDialog
import com.example.ui.components.moduleIcon
import com.example.ui.components.modulePrimaryColor
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.NexoOrange

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TemplatesScreen(
    preferOdf: Boolean,
    onBack: () -> Unit,
    onCreateFromTemplate: (module: OfficeModule, title: String, format: DocumentFormat, templateId: String) -> Unit
) {
    BackHandler(onBack = onBack)

    var selectedModuleFilter by remember { mutableStateOf<OfficeModule?>(null) }
    var chosenTemplate by remember { mutableStateOf<OfficeTemplate?>(null) }

    val filtered = remember(selectedModuleFilter) {
        if (selectedModuleFilter == null) TemplateCatalog.allTemplates
        else TemplateCatalog.allTemplates.filter { it.module == selectedModuleFilter }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                ),
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("templates_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_back))
                    }
                },
                title = { Text("Galería de plantillas", fontWeight = FontWeight.SemiBold) }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedModuleFilter == null,
                    onClick = { selectedModuleFilter = null },
                    label = { Text("Todas") }
                )
                OfficeModule.entries.forEach { mod ->
                    FilterChip(
                        selected = selectedModuleFilter == mod,
                        onClick = { selectedModuleFilter = mod },
                        label = { Text(mod.shortSpanishName) }
                    )
                }
            }

            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filtered, key = { it.id }) { tpl ->
                    val accent = modulePrimaryColor(tpl.module)
                    Card(
                        onClick = { chosenTemplate = tpl },
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("template_item_${tpl.id}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(accent.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(moduleIcon(tpl.module), contentDescription = null, tint = accent)
                            }
                            Spacer(Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(tpl.title, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    tpl.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    tpl.module.spanishName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = accent
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    chosenTemplate?.let { tpl ->
        CreateDocumentDialog(
            initialModule = tpl.module,
            preferOdf = preferOdf,
            initialTemplateId = tpl.id,
            initialTitleSuggestion = tpl.title,
            onDismiss = { chosenTemplate = null },
            onConfirm = { mod, title, format ->
                chosenTemplate = null
                onCreateFromTemplate(mod, title, format, tpl.id)
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settings: UserSettings,
    onBack: () -> Unit,
    onThemeModeChange: (AppThemeMode) -> Unit,
    onPreferOdfChange: (Boolean) -> Unit,
    onAutoSaveChange: (Boolean) -> Unit,
    onAuthorNameChange: (String) -> Unit,
    onShowFormattingMarksChange: (Boolean) -> Unit,
    onConfigureAppLock: (enabled: Boolean, newPin: String?, useBiometric: Boolean) -> Unit = { _, _, _ -> },
    onExportNotesBackup: () -> Unit = {},
    onImportNotesBackup: () -> Unit = {}
) {
    BackHandler(onBack = onBack)
    var authorInput by remember(settings.authorName) { mutableStateOf(settings.authorName) }
    var showPinSetupDialog by remember { mutableStateOf(false) }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                ),
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("settings_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_back))
                    }
                },
                title = { Text("Ajustes de NexoDesk", fontWeight = FontWeight.SemiBold) }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Identidad y versión
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_nexodesk_logo),
                        contentDescription = stringResource(R.string.cd_nexodesk_logo),
                        modifier = Modifier
                            .size(52.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                    Column {
                        Text("NexoDesk", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(
                            "Suite ofimática para Android • Versión ${BuildConfig.VERSION_NAME} (ES)",
                            style = MaterialTheme.typography.bodySmall,
                            color = NexoOrange
                        )
                        Text(
                            "Compatible con Word (DOC/DOCX/RTF/TXT), Excel (XLS/XLSX/CSV) y PowerPoint (PPT/PPTX/PPSX), además de ODF.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Apariencia
            SettingsSectionCard(title = "Apariencia") {
                Text(
                    text = "Tema de la interfaz",
                    style = MaterialTheme.typography.labelLarge
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = settings.themeMode == mode,
                            onClick = { onThemeModeChange(mode) },
                            label = { Text(mode.spanishLabel) },
                            modifier = Modifier.testTag("theme_chip_${mode.name.lowercase()}")
                        )
                    }
                }
            }

            // Formatos y guardado
            SettingsSectionCard(title = "Formatos y guardado") {
                SettingToggleRow(
                    title = "Usar formato ODF por defecto",
                    subtitle = if (settings.preferOdfFormat) "Crea archivos .odt, .ods y .odp por defecto" else "Predeterminado Microsoft Office (.docx, .xlsx y .pptx)",
                    checked = settings.preferOdfFormat,
                    onCheckedChange = onPreferOdfChange
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                SettingToggleRow(
                    title = "Guardado automático al salir",
                    subtitle = "Guarda los cambios pendientes automáticamente al volver al explorador",
                    checked = settings.autoSaveEnabled,
                    onCheckedChange = onAutoSaveChange
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                SettingToggleRow(
                    title = "Mostrar marcas de formato en Texto",
                    subtitle = "Muestra indicadores de párrafo (¶) al editar documentos de texto",
                    checked = settings.showFormattingMarks,
                    onCheckedChange = onShowFormattingMarksChange
                )
            }

            // Autor
            SettingsSectionCard(title = "Datos del autor") {
                OutlinedTextField(
                    value = authorInput,
                    onValueChange = {
                        authorInput = it
                        onAuthorNameChange(it)
                    },
                    label = { Text("Nombre del autor en metadatos y comentarios") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_author_input")
                )
            }

            // Seguridad y bloqueo con PIN / Biometría
            SettingsSectionCard(title = "Seguridad y bloqueo") {
                SettingToggleRow(
                    title = "Bloquear app al abrir (PIN)",
                    subtitle = "Protege tus documentos con un PIN numérico de 4 a 8 dígitos",
                    checked = settings.appLockEnabled,
                    onCheckedChange = { wantEnable ->
                        if (wantEnable) {
                            if (settings.appLockPinHash.isBlank()) {
                                showPinSetupDialog = true
                            } else {
                                onConfigureAppLock(true, null, settings.useBiometricUnlock)
                            }
                        } else {
                            onConfigureAppLock(false, null, settings.useBiometricUnlock)
                        }
                    }
                )
                if (settings.appLockEnabled) {
                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                    SettingToggleRow(
                        title = "Usar huella o biometría (Android 9+)",
                        subtitle = "Permite desbloquear rápidamente con biometría cuando el PIN está activo",
                        checked = settings.useBiometricUnlock,
                        onCheckedChange = { useBio ->
                            onConfigureAppLock(true, null, useBio)
                        }
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = { showPinSetupDialog = true }) {
                        Icon(Icons.Filled.Lock, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Cambiar PIN de acceso")
                    }
                }
            }

            // Copia de seguridad de Notas Nexo
            SettingsSectionCard(title = "Copia de seguridad de Notas Nexo") {
                Text(
                    text = "Exporta o importa en un único archivo todas tus notas, fotos, dibujos, audios, carpetas y etiquetas sin depender de internet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onExportNotesBackup,
                        colors = ButtonDefaults.buttonColors(containerColor = NexoOrange),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.Backup, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Exportar")
                    }
                    OutlinedButton(
                        onClick = onImportNotesBackup,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.FolderOpen, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Importar")
                    }
                }
            }
        }
    }

    if (showPinSetupDialog) {
        var pinInput by remember { mutableStateOf("") }
        var confirmInput by remember { mutableStateOf("") }
        val valid = pinInput.length in 4..8 && pinInput.all { it.isDigit() } && pinInput == confirmInput

        AlertDialog(
            onDismissRequest = { showPinSetupDialog = false },
            icon = { Icon(Icons.Filled.Lock, null, tint = NexoOrange) },
            title = { Text("Configurar PIN de acceso") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = pinInput,
                        onValueChange = { s ->
                            val filtered = s.filter { it.isDigit() }.take(8)
                            pinInput = filtered
                        },
                        label = { Text("Nuevo PIN (4 a 8 dígitos)") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = confirmInput,
                        onValueChange = { s ->
                            val filtered = s.filter { it.isDigit() }.take(8)
                            confirmInput = filtered
                        },
                        label = { Text("Confirmar PIN") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (confirmInput.isNotEmpty() && pinInput != confirmInput) {
                        Text(
                            text = "Los PIN no coinciden",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showPinSetupDialog = false
                        onConfigureAppLock(true, pinInput, settings.useBiometricUnlock)
                    },
                    enabled = valid,
                    colors = ButtonDefaults.buttonColors(containerColor = NexoOrange)
                ) { Text("Guardar PIN") }
            },
            dismissButton = {
                TextButton(onClick = { showPinSetupDialog = false }) { Text("Cancelar") }
            }
        )
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = NexoOrange,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
