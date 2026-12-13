package com.shadowhub.studio.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.viewmodel.compose.viewModel
import com.shadowhub.studio.R
import com.shadowhub.studio.data.managers.InstallFailure
import com.shadowhub.studio.ui.theme.ShadowBackground
import com.shadowhub.studio.ui.theme.ShadowError
import com.shadowhub.studio.ui.theme.ShadowPrimary
import com.shadowhub.studio.ui.theme.ShadowSuccess
import com.shadowhub.studio.ui.theme.ShadowSurface
import com.shadowhub.studio.ui.viewmodel.UpdateViewModel

// ─────────────────────────────────────────────────────────────────────────────
// Wrapper
// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun UpdateScreenWrapper(viewModel: UpdateViewModel = viewModel()) {
    val updateProgress    by viewModel.updateProgress.collectAsState()
    val developerLogs     by viewModel.developerLogs.collectAsState()
    val releaseNotes      by viewModel.releaseNotes.collectAsState()
    val latestVersionName by viewModel.latestVersionName.collectAsState()
    val isBusy            by viewModel.isBusy.collectAsState()
    val isUpToDate        by viewModel.isUpToDate.collectAsState()
    val isInstalling      by viewModel.isInstalling.collectAsState()
    val installFailure    by viewModel.installFailure.collectAsState()
    val autoUpdateEnabled by viewModel.autoUpdateEnabled.collectAsState()
    val scheduledHour     by viewModel.scheduledHour.collectAsState()
    val scheduledMinute   by viewModel.scheduledMinute.collectAsState()

    UpdateScreen(
        currentVersionName    = stringResource(R.string.app_version),
        latestVersionName     = latestVersionName.ifBlank { null },
        releaseNotes          = releaseNotes,
        isBusy                = isBusy,
        isUpToDate            = isUpToDate,
        isInstalling          = isInstalling,
        installFailure        = installFailure,
        updateProgress        = updateProgress,
        developerLogs         = developerLogs,
        autoUpdateEnabled     = autoUpdateEnabled,
        scheduledHour         = scheduledHour,
        scheduledMinute       = scheduledMinute,
        onCheckForUpdate      = { viewModel.checkForUpdate() },
        onRetryInstall        = { viewModel.retryUpdate() },
        onDismissInstallFailure = { viewModel.dismissInstallFailure() },
        onAutoUpdateToggle    = { viewModel.setAutoUpdateEnabled(it) },
        onScheduledTimeChange = { h, m -> viewModel.setScheduledTime(h, m) }
    )
}

// ─────────────────────────────────────────────────────────────────────────────
// Main Screen
// ─────────────────────────────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UpdateScreen(
    currentVersionName    : String,
    latestVersionName     : String?,
    releaseNotes          : String,
    isBusy                : Boolean,
    isUpToDate            : Boolean,
    isInstalling          : Boolean,
    installFailure        : InstallFailure?,
    updateProgress        : Float?,
    developerLogs         : List<String>,
    autoUpdateEnabled     : Boolean,
    scheduledHour         : Int,
    scheduledMinute       : Int,
    onCheckForUpdate      : () -> Unit,
    onRetryInstall        : () -> Unit,
    onDismissInstallFailure : () -> Unit,
    onAutoUpdateToggle    : (Boolean) -> Unit,
    onScheduledTimeChange : (Int, Int) -> Unit
) {
    var detailsExpanded by rememberSaveable { mutableStateOf(false) }
    var logsExpanded    by rememberSaveable { mutableStateOf(false) }
    var showTimePicker  by remember { mutableStateOf(false) }

    val updateAvailable = latestVersionName != null && latestVersionName != currentVersionName

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ShadowBackground)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {

        // ── Version row ───────────────────────────────────────────────────────
        // v1.6.2: "Up to date" badge moved to the right side, mirroring the
        // "Installed" pill on the left. The right slot shows either the
        // "Up to date" badge or the "Available" pill — never both.
        Row(
            modifier              = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment     = Alignment.CenterVertically
        ) {
            // Left side: Installed pill only
            VersionPill(label = "Installed", version = currentVersionName)

            // Right side: "Up to date" badge OR "Available" pill
            when {
                updateAvailable -> {
                    // An update is pending or downloading
                    VersionPill(
                        label     = "Available",
                        version   = latestVersionName!!,
                        highlight = true
                    )
                }
                isUpToDate -> {
                    // Confirmed up to date — badge on the right
                    AnimatedVisibility(
                        visible = true,
                        enter   = expandVertically(tween(200)),
                        exit    = shrinkVertically(tween(150))
                    ) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(ShadowSuccess.copy(alpha = 0.12f))
                                .border(1.dp, ShadowSuccess.copy(alpha = 0.4f), RoundedCornerShape(50))
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment     = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector        = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint               = ShadowSuccess,
                                modifier           = Modifier.size(13.dp)
                            )
                            Text(
                                text       = "Up to date",
                                style      = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color      = ShadowSuccess
                            )
                        }
                    }
                }
            }
        }

        // ── Check for Updates button + inline progress ────────────────────────
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick  = onCheckForUpdate,
                enabled  = !isBusy && !isInstalling,
                modifier = Modifier.fillMaxWidth(),
                shape    = RoundedCornerShape(10.dp),
                border   = androidx.compose.foundation.BorderStroke(
                    1.dp,
                    ShadowPrimary.copy(alpha = if (isBusy || isInstalling) 0.3f else 0.6f)
                )
            ) {
                if ((isBusy && updateProgress == null) || isInstalling) {
                    CircularProgressIndicator(
                        modifier    = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color       = ShadowPrimary
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(if (isInstalling) "Installing…" else "Checking…", color = ShadowPrimary)
                } else {
                    Icon(
                        Icons.Default.Refresh, null,
                        tint     = ShadowPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.update_check), color = ShadowPrimary)
                }
            }

            // Download progress — inline below button during download phase
            AnimatedVisibility(
                visible = updateProgress != null,
                enter   = expandVertically(tween(200)),
                exit    = shrinkVertically(tween(150))
            ) {
                Column(
                    modifier            = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(ShadowSurface)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text  = "Downloading update…",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LinearProgressIndicator(
                        progress   = { updateProgress ?: 0f },
                        modifier   = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(50)),
                        color      = ShadowPrimary,
                        trackColor = ShadowPrimary.copy(alpha = 0.15f)
                    )
                    Text(
                        text  = "${((updateProgress ?: 0f) * 100).toInt()}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Installation failure — shown until dismissed or a retry starts.
            installFailure?.let { failure ->
                InstallFailureCard(
                    failure   = failure,
                    onRetry   = onRetryInstall,
                    onDismiss = onDismissInstallFailure
                )
            }
        }

        // ── Auto-Update card ──────────────────────────────────────────────────
        AutoUpdateCard(
            enabled           = autoUpdateEnabled,
            scheduledHour     = scheduledHour,
            scheduledMinute   = scheduledMinute,
            onToggle          = onAutoUpdateToggle,
            onChangeTimeClick = { showTimePicker = true }
        )

        // ── Update Details (collapsible) ──────────────────────────────────────
        CollapsibleCard(
            title    = "Update Details",
            expanded = detailsExpanded,
            onToggle = { detailsExpanded = !detailsExpanded }
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                DetailRow("Installed version", currentVersionName)
                if (latestVersionName != null) DetailRow("Latest version", latestVersionName)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Release notes",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    releaseNotes,
                    style      = MaterialTheme.typography.bodyMedium,
                    color      = MaterialTheme.colorScheme.onBackground,
                    lineHeight = 22.sp
                )
            }
        }

        // ── Developer Logs (collapsible) ──────────────────────────────────────
        CollapsibleCard(
            title    = "Developer Logs",
            expanded = logsExpanded,
            onToggle = { logsExpanded = !logsExpanded }
        ) {
            val reversed = developerLogs.reversed()
            if (reversed.isEmpty()) {
                Text(
                    "No activity yet.",
                    color      = MaterialTheme.colorScheme.onSurfaceVariant,
                    style      = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                ) {
                    itemsIndexed(reversed) { _, log ->
                        Text(
                            text       = log,
                            style      = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace,
                            color      = MaterialTheme.colorScheme.onBackground,
                            modifier   = Modifier.padding(vertical = 2.dp)
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(40.dp))
    }

    // ── Time Picker Dialog ────────────────────────────────────────────────────
    if (showTimePicker) {
        val timePickerState = rememberTimePickerState(
            initialHour   = scheduledHour,
            initialMinute = scheduledMinute,
            is24Hour      = true
        )
        TimePickerDialog(
            state     = timePickerState,
            onDismiss = { showTimePicker = false },
            onConfirm = {
                onScheduledTimeChange(timePickerState.hour, timePickerState.minute)
                showTimePicker = false
            }
        )
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Auto-Update Card
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun AutoUpdateCard(
    enabled           : Boolean,
    scheduledHour     : Int,
    scheduledMinute   : Int,
    onToggle          : (Boolean) -> Unit,
    onChangeTimeClick : () -> Unit
) {
    val timeLabel = "%02d:%02d".format(scheduledHour, scheduledMinute)

    var scheduleExpanded by rememberSaveable { mutableStateOf(false) }
    val arrowRotation by animateFloatAsState(
        targetValue   = if (scheduleExpanded) 180f else 0f,
        animationSpec = tween(250),
        label         = "schedule_arrow"
    )

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, ShadowPrimary.copy(alpha = 0.2f), RoundedCornerShape(16.dp)),
        shape          = RoundedCornerShape(16.dp),
        color          = ShadowSurface,
        tonalElevation = 2.dp
    ) {
        Column(modifier = Modifier.padding(20.dp)) {

            Row(
                modifier              = Modifier.fillMaxWidth(),
                verticalAlignment     = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier         = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(ShadowPrimary.copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.Schedule,
                            contentDescription = null,
                            tint               = ShadowPrimary,
                            modifier           = Modifier.size(22.dp)
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            "Auto-Update",
                            style      = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color      = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            if (enabled) "Installs daily at $timeLabel"
                            else "Disabled — updates are manual only",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Switch(
                    checked         = enabled,
                    onCheckedChange = onToggle,
                    colors          = SwitchDefaults.colors(
                        checkedThumbColor   = Color.White,
                        checkedTrackColor   = ShadowPrimary,
                        uncheckedThumbColor = Color.White
                    )
                )
            }

            AnimatedVisibility(visible = enabled) {
                Column {
                    Spacer(Modifier.height(12.dp))
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { scheduleExpanded = !scheduleExpanded }
                            .padding(top = 12.dp),
                        verticalAlignment     = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Default.AccessTime,
                                contentDescription = null,
                                tint     = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text  = "Scheduled time  $timeLabel",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                        }
                        Icon(
                            imageVector        = Icons.Default.KeyboardArrowDown,
                            contentDescription = if (scheduleExpanded) "Collapse" else "Expand",
                            tint               = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier           = Modifier
                                .size(18.dp)
                                .rotate(arrowRotation)
                        )
                    }

                    AnimatedVisibility(
                        visible = scheduleExpanded,
                        enter   = expandVertically(tween(250)),
                        exit    = shrinkVertically(tween(200))
                    ) {
                        Row(
                            modifier              = Modifier
                                .fillMaxWidth()
                                .padding(top = 10.dp),
                            verticalAlignment     = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text  = "Daily at $timeLabel (24-hour)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            TextButton(onClick = onChangeTimeClick) {
                                Text("Change", color = ShadowPrimary)
                            }
                        }
                    }
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Time Picker Dialog
// ─────────────────────────────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimePickerDialog(
    state     : TimePickerState,
    onDismiss : () -> Unit,
    onConfirm : () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape  = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = ShadowSurface)
        ) {
            Column(
                modifier            = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    "Set Auto-Update Time",
                    style    = MaterialTheme.typography.titleMedium,
                    color    = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 20.dp)
                )
                TimePicker(state = state)
                Spacer(Modifier.height(24.dp))
                Row(
                    modifier              = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.dialog_cancel))
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = onConfirm,
                        colors  = ButtonDefaults.buttonColors(containerColor = ShadowPrimary)
                    ) {
                        Text(stringResource(R.string.dialog_ok))
                    }
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Collapsible Card
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun CollapsibleCard(
    title    : String,
    expanded : Boolean,
    onToggle : () -> Unit,
    content  : @Composable () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .border(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                RoundedCornerShape(16.dp)
            )
            .animateContentSize(tween(250))
            .clickable(onClick = onToggle),
        shape          = RoundedCornerShape(16.dp),
        color          = ShadowSurface,
        tonalElevation = 1.dp
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(
                modifier              = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment     = Alignment.CenterVertically
            ) {
                Text(
                    title,
                    style      = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color      = MaterialTheme.colorScheme.onBackground
                )
                Icon(
                    if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                    if (expanded) "Collapse" else "Expand",
                    tint     = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
            AnimatedVisibility(
                visible = expanded,
                enter   = expandVertically(tween(250)),
                exit    = shrinkVertically(tween(200))
            ) {
                Column(modifier = Modifier.padding(top = 16.dp)) { content() }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Install failure card
// ─────────────────────────────────────────────────────────────────────────────

/**
 * Shown when a [android.content.pm.PackageInstaller] session fails. Explains what
 * happened in plain language, adds a hint when Samsung Auto Blocker or the
 * "Install unknown apps" permission is the likely cause, and offers Retry.
 * The exact status code and system message are also in Developer Logs.
 */
@Composable
private fun InstallFailureCard(
    failure   : InstallFailure,
    onRetry   : () -> Unit,
    onDismiss : () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(ShadowError.copy(alpha = 0.10f))
            .border(1.dp, ShadowError.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            verticalAlignment     = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector        = Icons.Default.Warning,
                contentDescription = null,
                tint               = ShadowError,
                modifier           = Modifier.size(20.dp)
            )
            Text(
                text       = "Installation failed",
                style      = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color      = ShadowError
            )
        }

        Text(
            text  = failure.userMessage,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onBackground
        )

        failure.hint?.let { hint ->
            Text(
                text       = hint,
                style      = MaterialTheme.typography.bodySmall,
                color      = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = 18.sp
            )
        }

        Text(
            text       = "Status ${failure.statusCode} · ${failure.statusName}",
            style      = MaterialTheme.typography.labelSmall,
            fontFamily = FontFamily.Monospace,
            color      = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Row(
            modifier              = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            TextButton(onClick = onDismiss) {
                Text("Dismiss", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.width(8.dp))
            Button(
                onClick = onRetry,
                colors  = ButtonDefaults.buttonColors(containerColor = ShadowPrimary)
            ) {
                Text("Retry")
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Helpers
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun VersionPill(label: String, version: String, highlight: Boolean = false) {
    val bg     = if (highlight) ShadowPrimary.copy(0.15f) else MaterialTheme.colorScheme.surfaceVariant
    val border = if (highlight) ShadowPrimary.copy(0.5f)  else Color.Transparent
    val text   = if (highlight) ShadowPrimary              else MaterialTheme.colorScheme.onSurfaceVariant

    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(50))
            .padding(horizontal = 14.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment     = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = text.copy(0.7f))
        Text(
            "v$version",
            style      = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color      = text
        )
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        modifier              = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onBackground)
    }
}
