package com.shadowhub.studio.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.shadowhub.studio.R
import com.shadowhub.studio.ui.theme.ShadowBackground
import com.shadowhub.studio.ui.theme.ShadowError
import com.shadowhub.studio.ui.theme.ShadowPrimary
import com.shadowhub.studio.ui.theme.ShadowSurface
import com.shadowhub.studio.ui.theme.ShadowSurfaceVariant
import com.shadowhub.studio.ui.theme.getServiceColor
import com.shadowhub.studio.ui.viewmodel.AddAppViewModel
import com.shadowhub.studio.ui.viewmodel.ManageServicesViewModel
import com.shadowhub.studio.ui.viewmodel.ServiceManageItem

/**
 * Visibility Manager screen.
 *
 * Two collapsible dropdown tiles:
 *   Apps     — starts EXPANDED
 *   Services — starts COLLAPSED
 *
 * Each tile header shows the section name, icon, and a live count badge.
 * Tapping a header toggles the section with an animated arrow.
 *
 * Within each section, rows can be reordered with ▲ ▼ arrows.
 * Ordering is independent between sections:
 *   Each section is re-indexed from 0 when reordered.
 *
 * Custom entries show a 🗑 delete button with a confirmation dialog.
 * Built-in entries never show a delete button.
 */
@Composable
fun ManageServicesScreen(
    viewModel       : ManageServicesViewModel = hiltViewModel(),
    addAppViewModel : AddAppViewModel         = hiltViewModel()
) {
    val apps         by viewModel.apps.collectAsState()
    val serviceItems by viewModel.serviceItems.collectAsState()

    // Apps starts expanded, Services starts collapsed — per spec
    var appsExpanded by rememberSaveable { mutableStateOf(true) }
    var svcsExpanded by rememberSaveable { mutableStateOf(false) }

    LazyColumn(
        modifier            = Modifier
            .fillMaxSize()
            .background(ShadowBackground)
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(0.dp)
    ) {
        item { Spacer(Modifier.height(8.dp)) }

        // ── Apps dropdown ─────────────────────────────────────────────────────
        item {
            SectionDropdownHeader(
                title     = "Apps",
                icon      = Icons.Default.Apps,
                itemCount = apps.size,
                expanded  = appsExpanded,
                onToggle  = { appsExpanded = !appsExpanded }
            )
        }
        item {
            AnimatedVisibility(
                visible = appsExpanded,
                enter   = expandVertically(tween(250)),
                exit    = shrinkVertically(tween(200))
            ) {
                Column(
                    modifier            = Modifier.padding(top = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    apps.forEachIndexed { index, item ->
                        VisibilityRow(
                            item               = item,
                            isFirst            = index == 0,
                            isLast             = index == apps.lastIndex,
                            onVisibilityToggle = { viewModel.setHidden(item.config.appId, !it) },
                            onMoveUp           = { viewModel.moveAppUp(index) },
                            onMoveDown         = { viewModel.moveAppDown(index) },
                            onDelete           = { id ->
                                addAppViewModel.deleteEntry(id)
                            }
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(12.dp)) }

        // ── Services dropdown ─────────────────────────────────────────────────
        item {
            SectionDropdownHeader(
                title     = "Services",
                icon      = Icons.Default.Settings,
                itemCount = serviceItems.size,
                expanded  = svcsExpanded,
                onToggle  = { svcsExpanded = !svcsExpanded }
            )
        }
        item {
            AnimatedVisibility(
                visible = svcsExpanded,
                enter   = expandVertically(tween(250)),
                exit    = shrinkVertically(tween(200))
            ) {
                Column(
                    modifier            = Modifier.padding(top = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    serviceItems.forEachIndexed { index, item ->
                        VisibilityRow(
                            item               = item,
                            isFirst            = index == 0,
                            isLast             = index == serviceItems.lastIndex,
                            onVisibilityToggle = { viewModel.setHidden(item.config.appId, !it) },
                            onMoveUp           = { viewModel.moveServiceUp(index) },
                            onMoveDown         = { viewModel.moveServiceDown(index) },
                            onDelete           = { id ->
                                addAppViewModel.deleteEntry(id)
                            }
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(80.dp)) }
    }
}

// ── Collapsible section header ────────────────────────────────────────────────

@Composable
private fun SectionDropdownHeader(
    title     : String,
    icon      : ImageVector,
    itemCount : Int,
    expanded  : Boolean,
    onToggle  : () -> Unit
) {
    val arrowAngle by animateFloatAsState(
        targetValue   = if (expanded) 180f else 0f,
        animationSpec = tween(250),
        label         = "arrow_$title"
    )

    Card(
        modifier  = Modifier.fillMaxWidth().clickable(onClick = onToggle),
        colors    = CardDefaults.cardColors(containerColor = ShadowSurfaceVariant),
        shape     = RoundedCornerShape(14.dp),
        elevation = CardDefaults.cardElevation(0.dp)
    ) {
        Row(
            modifier          = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier         = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(ShadowPrimary.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, null, tint = ShadowPrimary, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text       = title,
                    style      = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color      = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text  = if (expanded) "Tap to collapse" else "Tap to expand",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(ShadowPrimary.copy(alpha = 0.12f))
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(
                    text       = itemCount.toString(),
                    style      = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color      = ShadowPrimary
                )
            }
            Spacer(Modifier.width(10.dp))
            Icon(
                imageVector        = Icons.Default.KeyboardArrowDown,
                contentDescription = if (expanded) "Collapse $title" else "Expand $title",
                tint               = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier           = Modifier.size(22.dp).rotate(arrowAngle)
            )
        }
        HorizontalDivider(
            color     = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
            thickness = 0.5.dp
        )
    }
}

// ── Visibility row ────────────────────────────────────────────────────────────

@Composable
private fun VisibilityRow(
    item               : ServiceManageItem,
    isFirst            : Boolean,
    isLast             : Boolean,
    onVisibilityToggle : (Boolean) -> Unit,
    onMoveUp           : () -> Unit,
    onMoveDown         : () -> Unit,
    onDelete           : (String) -> Unit
) {
    val isVisible    = !item.config.isHidden
    val serviceColor = getServiceColor(item.config.appId)
    var showConfirm  by remember { mutableStateOf(false) }

    Card(
        modifier  = Modifier.fillMaxWidth().alpha(if (isVisible) 1f else 0.55f),
        colors    = CardDefaults.cardColors(containerColor = ShadowSurface),
        shape     = RoundedCornerShape(12.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier          = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier         = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(serviceColor.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter            = painterResource(item.displayInfo.iconResId),
                    contentDescription = null,
                    modifier           = Modifier.size(26.dp),
                    tint               = serviceColor
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text     = item.displayInfo.name,
                    style    = MaterialTheme.typography.titleSmall,
                    color    = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                AnimatedVisibility(visible = !isVisible, enter = fadeIn(), exit = fadeOut()) {
                    Text(
                        text  = "Hidden",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            // Reorder arrows
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                IconButton(onClick = onMoveUp, enabled = !isFirst, modifier = Modifier.size(32.dp)) {
                    Icon(
                        Icons.Default.KeyboardArrowUp, "Move up",
                        tint     = if (isFirst) MaterialTheme.colorScheme.onSurfaceVariant.copy(0.3f)
                                   else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(onClick = onMoveDown, enabled = !isLast, modifier = Modifier.size(32.dp)) {
                    Icon(
                        Icons.Default.KeyboardArrowDown, "Move down",
                        tint     = if (isLast) MaterialTheme.colorScheme.onSurfaceVariant.copy(0.3f)
                                   else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            // Delete — custom entries only
            if (item.displayInfo.isCustom) {
                IconButton(onClick = { showConfirm = true }, modifier = Modifier.size(36.dp)) {
                    Icon(
                        Icons.Default.Delete, "Delete",
                        tint     = ShadowError.copy(alpha = 0.8f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            } else {
                Spacer(Modifier.width(36.dp))
            }
            Spacer(Modifier.width(4.dp))
            Switch(
                checked         = isVisible,
                onCheckedChange = onVisibilityToggle,
                colors          = SwitchDefaults.colors(
                    checkedThumbColor   = Color.White,
                    checkedTrackColor   = ShadowPrimary,
                    uncheckedThumbColor = Color.White,
                    uncheckedTrackColor = MaterialTheme.colorScheme.surfaceVariant
                )
            )
        }
    }

    if (showConfirm) {
        AlertDialog(
            onDismissRequest = { showConfirm = false },
            title   = { Text("Delete \"${item.displayInfo.name}\"?") },
            text    = {
                Text(
                    "Removes it from all screens and cannot be undone.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = { onDelete(item.config.appId); showConfirm = false },
                    colors  = ButtonDefaults.buttonColors(containerColor = ShadowError)
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { showConfirm = false }) {
                    Text(stringResource(R.string.dialog_cancel))
                }
            }
        )
    }
}
