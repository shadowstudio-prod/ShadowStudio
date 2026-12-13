package com.shadowhub.studio.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.hilt.navigation.compose.hiltViewModel
import com.shadowhub.studio.R
import com.shadowhub.studio.data.model.AppNetworkConfig
import com.shadowhub.studio.data.model.AvailableServices
import com.shadowhub.studio.data.model.ConnectionResult
import com.shadowhub.studio.data.repository.DeleteResult
import com.shadowhub.studio.ui.theme.ShadowBackground
import com.shadowhub.studio.ui.theme.ShadowError
import com.shadowhub.studio.ui.theme.ShadowPrimary
import com.shadowhub.studio.ui.theme.ShadowSuccess
import com.shadowhub.studio.ui.theme.ShadowSurface
import com.shadowhub.studio.ui.viewmodel.AddAppDialogState
import com.shadowhub.studio.ui.viewmodel.AddAppViewModel
import com.shadowhub.studio.ui.viewmodel.NetworkSettingsViewModel
import kotlinx.coroutines.launch

/**
 * Network Settings Screen.
 *
 * Each card has a ⚙ cog that opens the [AdvancedSettingsDialog], which
 * contains both the Path Suffix input and the Custom URL toggle + URL bar.
 * Both are saved immediately when the user taps Save in the dialog.
 *
 * The card body shows:
 *   - Protocol dropdown + Port field (standard mode)  OR
 *   - Protocol dropdown + active Custom URL indicator label (custom URL mode)
 * The port/URL bar switching is driven by [AppNetworkConfig.useCustomUrl] from
 * the DB Flow — no local pending state on the card itself.
 *
 * Custom URL is available for every App and every Service, regardless of whether
 * a service opens in a WebView.
 */
@Composable
fun NetworkSettingsScreen(
    snackbarHostState : SnackbarHostState,
    viewModel         : NetworkSettingsViewModel = hiltViewModel(),
    addAppViewModel   : AddAppViewModel          = hiltViewModel()
) {
    val globalConfig        by viewModel.globalConfig.collectAsState()
    val appConfigs          by viewModel.appConfigs.collectAsState()
    val serviceConfigs      by viewModel.serviceConfigs.collectAsState()
    val isSaving            by viewModel.isSaving.collectAsState()
    val saveResult          by viewModel.saveResult.collectAsState()
    val deleteResult        by viewModel.deleteResult.collectAsState()
    val customNames         by viewModel.customNames.collectAsState()
    val dialogSaved         by viewModel.dialogSaved.collectAsState()
    val dialogState         by addAppViewModel.dialogState.collectAsState()
    val operationResult     by addAppViewModel.operationResult.collectAsState()

    val scope       = rememberCoroutineScope()
    val scrollState = rememberScrollState()

    var primaryHost by remember(globalConfig) { mutableStateOf(globalConfig?.primaryHost ?: "") }
    var backupHost  by remember(globalConfig) { mutableStateOf(globalConfig?.backupHost  ?: "") }

    LaunchedEffect(saveResult) {
        saveResult?.let { success ->
            snackbarHostState.showSnackbar(
                if (success) "Configuration saved successfully" else "Failed to save configuration"
            )
            viewModel.clearSaveResult()
        }
    }

    LaunchedEffect(deleteResult) {
        deleteResult?.let { result ->
            when (result) {
                is DeleteResult.Success  -> snackbarHostState.showSnackbar("Entry deleted")
                is DeleteResult.NotFound -> snackbarHostState.showSnackbar("Entry not found")
            }
            viewModel.clearDeleteResult()
        }
    }

    LaunchedEffect(operationResult) {
        operationResult?.let { result ->
            if (result is com.shadowhub.studio.ui.viewmodel.OperationResult.Added) {
                snackbarHostState.showSnackbar("\"${result.name}\" added — configure its port below")
            }
            addAppViewModel.clearResult()
        }
    }

    LaunchedEffect(dialogSaved) {
        dialogSaved?.let { name ->
            snackbarHostState.showSnackbar("Settings saved for $name")
            viewModel.clearDialogSaved()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ShadowBackground)
            .verticalScroll(scrollState)
            .padding(16.dp)
    ) {
        Text(
            text  = stringResource(R.string.network_global_settings),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(modifier = Modifier.height(16.dp))

        OutlinedTextField(
            value           = primaryHost,
            onValueChange   = { primaryHost = it },
            label           = { Text(stringResource(R.string.network_primary_host)) },
            placeholder     = { Text(stringResource(R.string.network_primary_hint)) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text, imeAction = ImeAction.Next),
            singleLine      = true,
            shape           = RoundedCornerShape(12.dp),
            colors          = OutlinedTextFieldDefaults.colors(
                focusedBorderColor   = ShadowPrimary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outline
            ),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(12.dp))

        OutlinedTextField(
            value           = backupHost,
            onValueChange   = { backupHost = it },
            label           = { Text(stringResource(R.string.network_backup_host)) },
            placeholder     = { Text(stringResource(R.string.network_backup_hint)) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text, imeAction = ImeAction.Done),
            singleLine      = true,
            shape           = RoundedCornerShape(12.dp),
            colors          = OutlinedTextFieldDefaults.colors(
                focusedBorderColor   = ShadowPrimary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outline
            ),
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(20.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(modifier = Modifier.height(20.dp))

        OutlinedButton(
            onClick  = { addAppViewModel.showTypeSelection() },
            shape    = RoundedCornerShape(10.dp),
            border   = androidx.compose.foundation.BorderStroke(1.dp, ShadowPrimary.copy(alpha = 0.6f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(
                imageVector        = Icons.Default.Add,
                contentDescription = null,
                tint               = ShadowPrimary,
                modifier           = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text       = stringResource(R.string.network_add_new),
                color      = ShadowPrimary,
                fontWeight = FontWeight.SemiBold
            )
        }

        Spacer(modifier = Modifier.height(20.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(modifier = Modifier.height(20.dp))

        // ── Apps section ──────────────────────────────────────────────────────
        ConfigSection(
            title             = stringResource(R.string.network_section_apps),
            icon              = Icons.Default.Apps,
            itemCount         = appConfigs.size,
            initiallyExpanded = true
        ) {
            appConfigs.forEach { config ->
                AppConfigItem(
                    config           = config,
                    customNames      = customNames,
                    onProtocolChange = { viewModel.updateAppProtocol(config.appId, it) },
                    onPortChange     = { viewModel.updateAppPort(config.appId, it) },
                    onTestConnection = { onResult ->
                        scope.launch { onResult(viewModel.testConnection(config.appId)) }
                    },
                    onDelete             = { viewModel.deleteApp(config.appId) },
                    onSaveAdvancedSettings = { rawPath, useCustomUrl, rawCustomUrl ->
                        val name = AvailableServices.getServiceById(config.appId)
                            ?.let { "" }
                            ?: customNames[config.appId]
                            ?: config.appId
                        viewModel.saveAdvancedSettings(config.appId, rawPath, useCustomUrl, rawCustomUrl, name)
                    }
                )
                Spacer(modifier = Modifier.height(8.dp))
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // ── Services section ──────────────────────────────────────────────────
        ConfigSection(
            title             = stringResource(R.string.network_section_services),
            icon              = Icons.Default.Settings,
            itemCount         = serviceConfigs.size,
            initiallyExpanded = false
        ) {
            serviceConfigs.forEach { config ->
                AppConfigItem(
                    config               = config,
                    customNames          = customNames,
                    onProtocolChange     = { viewModel.updateAppProtocol(config.appId, it) },
                    onPortChange         = { viewModel.updateAppPort(config.appId, it) },
                    onTestConnection     = { onResult ->
                        scope.launch { onResult(viewModel.testConnection(config.appId)) }
                    },
                    onDelete             = { viewModel.deleteApp(config.appId) },
                    onSaveAdvancedSettings = { rawPath, useCustomUrl, rawCustomUrl ->
                        val name = customNames[config.appId] ?: config.appId
                        viewModel.saveAdvancedSettings(config.appId, rawPath, useCustomUrl, rawCustomUrl, name)
                    }
                )
                Spacer(modifier = Modifier.height(8.dp))
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        Button(
            onClick  = { viewModel.saveConfiguration(primaryHost, backupHost) },
            enabled  = !isSaving,
            colors   = ButtonDefaults.buttonColors(containerColor = ShadowPrimary),
            modifier = Modifier.fillMaxWidth()
        ) {
            if (isSaving) {
                CircularProgressIndicator(
                    modifier    = Modifier.size(20.dp),
                    color       = MaterialTheme.colorScheme.onPrimary,
                    strokeWidth = 2.dp
                )
            } else {
                Text(stringResource(R.string.network_save_config))
            }
        }

        Spacer(modifier = Modifier.height(80.dp))
    }

    when (val state = dialogState) {
        is AddAppDialogState.Hidden        -> Unit
        is AddAppDialogState.SelectingType ->
            AddAppDialog(
                isService      = null,
                onTypeSelected = { addAppViewModel.onTypeSelected(it) },
                onConfirm      = { _, _, _, _, _, _, _ -> },
                onDismiss      = { addAppViewModel.dismissDialog() }
            )
        is AddAppDialogState.FillingForm   ->
            AddAppDialog(
                isService      = state.isService,
                onTypeSelected = { },
                onConfirm      = { name, desc, iconResId, isSvc, openInWebView, useCustomUrl, customUrl ->
                    addAppViewModel.addEntry(name, desc, iconResId, isSvc, openInWebView, useCustomUrl, customUrl)
                },
                onDismiss      = { addAppViewModel.dismissDialog() }
            )
    }
}

// ── Expandable section ────────────────────────────────────────────────────────

@Composable
private fun ConfigSection(
    title             : String,
    icon              : androidx.compose.ui.graphics.vector.ImageVector,
    itemCount         : Int,
    initiallyExpanded : Boolean = true,
    content           : @Composable () -> Unit
) {
    var expanded by rememberSaveable { mutableStateOf(initiallyExpanded) }
    val arrowRotation by animateFloatAsState(
        targetValue   = if (expanded) 180f else 0f,
        animationSpec = tween(250),
        label         = "arrow"
    )

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(ShadowSurface)
                .clickable { expanded = !expanded }
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment    = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(imageVector = icon, contentDescription = null, tint = ShadowPrimary, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(10.dp))
                Text(text = "$title  ($itemCount)", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
            }
            Icon(
                imageVector        = Icons.Default.KeyboardArrowDown,
                contentDescription = if (expanded) "Collapse" else "Expand",
                tint               = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier           = Modifier.size(22.dp).rotate(arrowRotation)
            )
        }
        AnimatedVisibility(visible = expanded, enter = expandVertically(tween(250)), exit = shrinkVertically(tween(200))) {
            Column(modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) { content() }
        }
    }
}

// ── Per-app config card ───────────────────────────────────────────────────────

/**
 * Single card for one app or service.
 *
 * The ⚙ cog opens [AdvancedSettingsDialog] which contains BOTH the path suffix
 * input and the Custom URL toggle + URL bar. Everything in that dialog is saved
 * immediately via [onSaveAdvancedSettings].
 *
 * The card body shows:
 *   • Custom URL active  → Protocol ▾ | greyed port field with "Custom URL" label | 🔄
 *   • Standard mode     → Protocol ▾ | Port ___  | 🔄
 *
 * When custom URL is active the port field is shown disabled — it still exists
 * in the layout for visual consistency but is not editable and not used for URL
 * construction.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppConfigItem(
    config                : AppNetworkConfig,
    customNames           : Map<String, String>,
    onProtocolChange      : (String) -> Unit,
    onPortChange          : (Int) -> Unit,
    onTestConnection      : ((ConnectionResult) -> Unit) -> Unit,
    onDelete              : () -> Unit,
    onSaveAdvancedSettings : (rawPath: String, useCustomUrl: Boolean, rawCustomUrl: String) -> Unit
) {
    val service     = AvailableServices.getServiceById(config.appId)
    val serviceName = service?.let { stringResource(it.nameResId) }
        ?: customNames[config.appId]
        ?: config.appId
    val portHint    = service?.portHint?.takeIf { it.isNotEmpty() }
        ?: stringResource(R.string.network_port_hint)
    val isCustom    = service == null

    var protocolExpanded     by remember { mutableStateOf(false) }
    // Shows the choice straight away. The change itself is applied by Save Configuration, so
    // reading config.protocol here would keep showing the old value until then.
    var selectedProtocol     by remember(config.protocol) { mutableStateOf(config.protocol) }
    var portText             by remember(config.port) {
        mutableStateOf(if (config.port == 0) "" else config.port.toString())
    }
    var testResult           by remember { mutableStateOf<ConnectionResult?>(null) }
    var isTesting            by remember { mutableStateOf(false) }
    var showDeleteConfirm    by remember { mutableStateOf(false) }
    var showAdvancedDialog   by remember { mutableStateOf(false) }

    // Reflect custom URL active state from DB
    val customUrlActive = config.useCustomUrl

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors   = CardDefaults.cardColors(containerColor = ShadowSurface),
        shape    = RoundedCornerShape(12.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {

            // ── Name row ─────────────────────────────────────────────────────
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = serviceName, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
                    // Path suffix indicator
                    if (config.customPath.isNotBlank()) {
                        Text(text = "Path: /${config.customPath}", style = MaterialTheme.typography.labelSmall, color = ShadowPrimary.copy(alpha = 0.8f))
                    }
                    // Custom URL indicator
                    if (customUrlActive && config.customUrl.isNotBlank()) {
                        Text(
                            text  = "URL: ${config.protocol.lowercase()}://${config.customUrl}",
                            style = MaterialTheme.typography.labelSmall,
                            color = ShadowPrimary.copy(alpha = 0.8f)
                        )
                    }
                }
                // ⚙ cog — opens Advanced Settings dialog
                IconButton(onClick = { showAdvancedDialog = true }, modifier = Modifier.size(32.dp)) {
                    Icon(
                        imageVector        = Icons.Default.Settings,
                        contentDescription = "Advanced settings",
                        tint               = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                        modifier           = Modifier.size(18.dp)
                    )
                }
                if (isCustom) {
                    IconButton(onClick = { showDeleteConfirm = true }, modifier = Modifier.size(32.dp)) {
                        Icon(imageVector = Icons.Default.Delete, contentDescription = "Delete", tint = ShadowError.copy(alpha = 0.8f), modifier = Modifier.size(18.dp))
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // ── Protocol + Port row ───────────────────────────────────────────
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                ExposedDropdownMenuBox(
                    expanded         = protocolExpanded,
                    // Always selectable: Custom URL mode still uses this protocol.
                    onExpandedChange = { protocolExpanded = it },
                    modifier         = Modifier.weight(1f)
                ) {
                    OutlinedTextField(
                        value         = selectedProtocol,
                        onValueChange = {},
                        readOnly      = true,
                        label         = { Text(stringResource(R.string.network_protocol)) },
                        trailingIcon  = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = protocolExpanded) },
                        shape         = RoundedCornerShape(8.dp),
                        colors        = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor   = ShadowPrimary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline
                        ),
                        modifier = Modifier.menuAnchor()
                    )
                    ExposedDropdownMenu(expanded = protocolExpanded, onDismissRequest = { protocolExpanded = false }) {
                        listOf("HTTP", "HTTPS").forEach { protocol ->
                            DropdownMenuItem(
                                text    = { Text(protocol) },
                                onClick = { selectedProtocol = protocol; onProtocolChange(protocol); protocolExpanded = false }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                // Port field — disabled when custom URL is active
                OutlinedTextField(
                    value         = if (customUrlActive) "—" else portText,
                    onValueChange = { v ->
                        if (!customUrlActive) {
                            if (v.isEmpty() || (v.all { it.isDigit() } && v.length <= 5)) {
                                portText = v
                                v.toIntOrNull()?.let { onPortChange(it) }
                            }
                        }
                    },
                    label           = { Text(if (customUrlActive) "Custom URL" else stringResource(R.string.network_port)) },
                    placeholder     = { Text(portHint) },
                    enabled         = !customUrlActive,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                    singleLine      = true,
                    shape           = RoundedCornerShape(8.dp),
                    colors          = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor    = ShadowPrimary,
                        unfocusedBorderColor  = MaterialTheme.colorScheme.outline,
                        disabledBorderColor   = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                        disabledTextColor     = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                        disabledLabelColor    = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                    ),
                    modifier = Modifier.width(110.dp)
                )

                Spacer(modifier = Modifier.width(8.dp))

                IconButton(
                    onClick  = {
                        isTesting  = true
                        testResult = null
                        onTestConnection { result -> testResult = result; isTesting = false }
                    },
                    enabled = !isTesting
                ) {
                    when {
                        isTesting                             -> CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        testResult is ConnectionResult.Success -> Icon(Icons.Default.Check, "Success", tint = ShadowSuccess)
                        testResult is ConnectionResult.Error   -> Icon(Icons.Default.Clear, "Failed",  tint = ShadowError)
                        else                                  -> Icon(Icons.Default.Refresh, "Test Connection")
                    }
                }
            }
        }
    }

    // ── Advanced Settings dialog ──────────────────────────────────────────────
    if (showAdvancedDialog) {
        AdvancedSettingsDialog(
            appName         = serviceName,
            currentPath     = config.customPath,
            currentUseCustomUrl = config.useCustomUrl,
            currentCustomUrl    = config.customUrl,
            onSave          = { rawPath, useCustomUrl, rawCustomUrl ->
                onSaveAdvancedSettings(rawPath, useCustomUrl, rawCustomUrl)
                showAdvancedDialog = false
            },
            onDismiss       = { showAdvancedDialog = false }
        )
    }

    // ── Delete confirmation ───────────────────────────────────────────────────
    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title   = { Text("Delete \"$serviceName\"?") },
            text    = { Text("This will remove it from all screens. This cannot be undone.", style = MaterialTheme.typography.bodyMedium) },
            confirmButton = {
                Button(onClick = { onDelete(); showDeleteConfirm = false }, colors = ButtonDefaults.buttonColors(containerColor = ShadowError)) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { showDeleteConfirm = false }) { Text(stringResource(R.string.dialog_cancel)) } }
        )
    }
}

// ── Advanced Settings dialog ──────────────────────────────────────────────────

/**
 * Hidden-gem popup accessible via the ⚙ cog on each card.
 *
 * Contains two sections:
 *
 * 1. Path Suffix — an optional path appended to the base URL (e.g. `/admin`).
 *    Works in both standard and custom URL modes.
 *
 * 2. Custom URL — a toggle that, when enabled, replaces the global host + port
 *    with a user-supplied address (e.g. `192.168.1.10:8080`). The protocol
 *    dropdown on the card still applies. Available for Apps and Services alike.
 *
 * Both fields are saved atomically when the user taps Save.
 */
@Composable
private fun AdvancedSettingsDialog(
    appName             : String,
    currentPath         : String,
    currentUseCustomUrl : Boolean,
    currentCustomUrl    : String,
    onSave              : (rawPath: String, useCustomUrl: Boolean, rawCustomUrl: String) -> Unit,
    onDismiss           : () -> Unit
) {
    var pathText       by rememberSaveable {
        mutableStateOf(if (currentPath.isNotBlank()) "/$currentPath" else "")
    }
    var useCustomUrl   by rememberSaveable { mutableStateOf(currentUseCustomUrl) }
    var customUrlText  by rememberSaveable { mutableStateOf(currentCustomUrl) }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape     = RoundedCornerShape(20.dp),
            colors    = CardDefaults.cardColors(containerColor = ShadowSurface),
            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(24.dp)) {

                // ── Header ────────────────────────────────────────────────────
                Text(
                    text       = "Advanced Settings",
                    style      = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color      = MaterialTheme.colorScheme.onBackground
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(text = appName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

                Spacer(modifier = Modifier.height(20.dp))

                // ── 1. Path Suffix ────────────────────────────────────────────
                Text(
                    text       = "Path Suffix",
                    style      = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color      = MaterialTheme.colorScheme.onBackground
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value         = pathText,
                    onValueChange = { pathText = it },
                    label         = { Text("Path Suffix") },
                    placeholder   = { Text("Example: /admin for the admin page") },
                    singleLine    = true,
                    shape         = RoundedCornerShape(10.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    colors        = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor   = ShadowPrimary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text  = "Appended to the base URL automatically. Leave blank for root.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(20.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                Spacer(modifier = Modifier.height(16.dp))

                // ── 2. Custom URL toggle ──────────────────────────────────────
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text       = "Custom URL",
                            style      = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color      = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text  = "Use a fixed address instead of the global host",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked         = useCustomUrl,
                        onCheckedChange = { useCustomUrl = it },
                        colors          = SwitchDefaults.colors(
                            checkedThumbColor   = Color.White,
                            checkedTrackColor   = ShadowPrimary,
                            uncheckedThumbColor = Color.White
                        )
                    )
                }

                // URL bar — only when toggle is ON
                AnimatedVisibility(
                    visible = useCustomUrl,
                    enter   = expandVertically(tween(200)),
                    exit    = shrinkVertically(tween(150))
                ) {
                    Column {
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedTextField(
                            value         = customUrlText,
                            onValueChange = { customUrlText = it },
                            label         = { Text(stringResource(R.string.network_custom_url_label)) },
                            placeholder   = { Text(stringResource(R.string.network_custom_url_hint)) },
                            singleLine    = true,
                            shape         = RoundedCornerShape(10.dp),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
                            colors        = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor   = ShadowPrimary,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outline
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text  = "Protocol from the card is prepended automatically.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                // ── Save / Cancel ─────────────────────────────────────────────
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    TextButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                        Text(text = stringResource(R.string.dialog_cancel), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Button(
                        onClick  = { onSave(pathText.trim(), useCustomUrl, customUrlText) },
                        colors   = ButtonDefaults.buttonColors(containerColor = ShadowPrimary),
                        shape    = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Save", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}
