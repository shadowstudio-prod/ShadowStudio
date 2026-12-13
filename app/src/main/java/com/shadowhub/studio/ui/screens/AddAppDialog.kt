package com.shadowhub.studio.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.shadowhub.studio.data.model.ALL_PICKABLE_ICONS
import com.shadowhub.studio.ui.theme.ShadowPrimary
import com.shadowhub.studio.ui.theme.ShadowSurface
import com.shadowhub.studio.ui.theme.ShadowSurfaceVariant

/**
 * Add New app/service dialog.
 *
 * Step 1 — [TypeSelectionPage]: User picks "App" or "Service".
 * Step 2 — [FormPage]: Name, description, icon picker, and optional toggles:
 *   - Services only: "Opens in WebView" toggle.
 *   - All types:     "Custom URL" toggle + URL field (hidden gem — appears at
 *                    the bottom of the form after the icon picker). Available for
 *                    both Apps and Services, independently of "Opens in WebView".
 *
 * [onConfirm] now carries seven parameters:
 *   name, description, iconResId, isService, openInWebView, useCustomUrl, customUrl
 *
 * Layout (v1.8.1): the dialog opts out of the platform's narrow default width and sizes itself
 * to 90% of the screen, capped at 560dp, centred. The form scrolls, while the Cancel / Add
 * buttons are pinned below the scrolling area so they stay reachable when the Custom URL field
 * is open, the keyboard is up, or the screen is short.
 */

// ── Dialog sizing (v1.8.1) ────────────────────────────────────────────────────
private const val DialogWidthFraction = 0.90f
private val DialogMaxWidth            = 560.dp
private val DialogVerticalMargin      = 16.dp
private val FormPadding               = 24.dp

// Icon picker. Tiles are fixed 48dp squares with an 8dp gap (56dp per row). 248dp shows four
// whole rows plus half of a fifth, which both gives more icons than the old 200dp and signals
// that the grid scrolls. Input fields, switches and buttons keep their sizes.
private val IconTile       = 48.dp
private val IconGap        = 8.dp
private val IconGridHeight = 248.dp

@Composable
fun AddAppDialog(
    isService: Boolean?,
    onTypeSelected: (Boolean) -> Unit,
    onConfirm: (
        name: String,
        description: String,
        iconResId: Int,
        isService: Boolean,
        openInWebView: Boolean,
        useCustomUrl: Boolean,
        customUrl: String
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val latestOnDismiss by rememberUpdatedState(onDismiss)

    Dialog(
        onDismissRequest = onDismiss,
        // Drop the platform's narrow default width. The window then spans the screen, so the
        // card below sizes and centres itself.
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        BoxWithConstraints(
            modifier         = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            // 90% of the screen, never wider than 560dp (tablets / landscape). Computed
            // explicitly: fillMaxWidth(0.9f).widthIn(max = 560.dp) would NOT cap the width,
            // because the fraction pins it before widthIn is applied.
            val cardWidth = minOf(maxWidth * DialogWidthFraction, DialogMaxWidth)

            // With a full-width window, taps beside the card land inside the window, so catch
            // them here to keep tap-outside-to-dismiss. The Card (a Material Surface) swallows
            // taps on itself, so only taps outside it reach this backdrop.
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .pointerInput(Unit) { detectTapGestures(onTap = { latestOnDismiss() }) }
            )

            Card(
                modifier  = Modifier.width(cardWidth).padding(vertical = DialogVerticalMargin),
                shape     = RoundedCornerShape(20.dp),
                colors    = CardDefaults.cardColors(containerColor = ShadowSurface),
                elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
            ) {
                if (isService == null) {
                    TypeSelectionPage(onTypeSelected = onTypeSelected, onDismiss = onDismiss)
                } else {
                    FormPage(isService = isService, onConfirm = onConfirm, onDismiss = onDismiss)
                }
            }
        }
    }
}

// ── Step 1 — Type selection ───────────────────────────────────────────────────

@Composable
private fun TypeSelectionPage(onTypeSelected: (Boolean) -> Unit, onDismiss: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(text = "Add New", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onBackground)
        Spacer(modifier = Modifier.height(8.dp))
        Text(text = "What type of entry do you want to add?", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(modifier = Modifier.height(24.dp))

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            TypeCard(label = "App",     subtitle = "Shown on Apps and Drawer",    icon = Icons.Default.Apps,     modifier = Modifier.weight(1f), onClick = { onTypeSelected(false) })
            TypeCard(label = "Service", subtitle = "Shown on Services screen", icon = Icons.Default.Settings, modifier = Modifier.weight(1f), onClick = { onTypeSelected(true) })
        }

        Spacer(modifier = Modifier.height(16.dp))
        TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
            Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun TypeCard(
    label    : String,
    subtitle : String,
    icon     : androidx.compose.ui.graphics.vector.ImageVector,
    modifier : Modifier,
    onClick  : () -> Unit
) {
    Card(
        modifier  = modifier.clickable(onClick = onClick),
        colors    = CardDefaults.cardColors(containerColor = ShadowSurfaceVariant),
        shape     = RoundedCornerShape(14.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier            = Modifier.fillMaxWidth().padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier         = Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)).background(ShadowPrimary.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(imageVector = icon, contentDescription = null, tint = ShadowPrimary, modifier = Modifier.size(26.dp))
            }
            Text(text = label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onBackground)
            Text(text = subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

// ── Step 2 — Form ─────────────────────────────────────────────────────────────

@Composable
private fun FormPage(
    isService : Boolean,
    onConfirm : (String, String, Int, Boolean, Boolean, Boolean, String) -> Unit,
    onDismiss : () -> Unit
) {
    var name          by rememberSaveable { mutableStateOf("") }
    var description   by rememberSaveable { mutableStateOf("") }
    var selectedIcon  by rememberSaveable { mutableIntStateOf(0) }
    var openInWebView by rememberSaveable { mutableStateOf(!isService) }
    var useCustomUrl  by rememberSaveable { mutableStateOf(false) }
    var customUrlText by rememberSaveable { mutableStateOf("") }
    var nameError     by rememberSaveable { mutableStateOf(false) }
    var iconError     by rememberSaveable { mutableStateOf(false) }

    val typeLabel  = if (isService) "Service" else "App"
    val formScroll = rememberScrollState()

    Column(modifier = Modifier.fillMaxWidth()) {

        // Scrollable fields. weight(1f, fill = false): the area is only as tall as its content,
        // up to the space left once the pinned action bar below is accounted for, then it scrolls.
        // The icon grid has a fixed height, so nesting it in this scroll container is safe.
        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .verticalScroll(formScroll)
                .padding(start = FormPadding, top = FormPadding, end = FormPadding)
        ) {

            Text(text = "New $typeLabel", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onBackground)
            Spacer(modifier = Modifier.height(20.dp))

            // ── Name ──────────────────────────────────────────────────────────────
            OutlinedTextField(
                value          = name,
                onValueChange  = { name = it; nameError = false },
                label          = { Text("Name *") },
                placeholder    = { Text("e.g. Gitea") },
                isError        = nameError,
                supportingText = if (nameError) {{ Text("Name is required", color = MaterialTheme.colorScheme.error) }} else null,
                singleLine     = true,
                shape          = RoundedCornerShape(10.dp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor   = ShadowPrimary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                    errorBorderColor     = MaterialTheme.colorScheme.error
                ),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(12.dp))

            // ── Description ───────────────────────────────────────────────────────
            OutlinedTextField(
                value         = description,
                onValueChange = { description = it },
                label         = { Text("Description (optional)") },
                placeholder   = { Text("e.g. Git repository manager") },
                singleLine    = true,
                shape         = RoundedCornerShape(10.dp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor   = ShadowPrimary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline
                ),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(20.dp))

            // ── Icon picker ───────────────────────────────────────────────────────
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text  = "Icon *",
                    style = MaterialTheme.typography.titleSmall,
                    color = if (iconError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onBackground
                )
                if (iconError) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = "Please select an icon", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                }
            }
            Spacer(modifier = Modifier.height(8.dp))

            LazyVerticalGrid(
                // As many columns as fit, (width + gap) / (tile + gap), so the wider dialog shows
                // more icons per row instead of stretching five fixed columns into wide rectangles.
                columns               = GridCells.Adaptive(minSize = IconTile),
                modifier              = Modifier.fillMaxWidth().height(IconGridHeight),
                horizontalArrangement = Arrangement.spacedBy(IconGap),
                verticalArrangement   = Arrangement.spacedBy(IconGap)
            ) {
                items(ALL_PICKABLE_ICONS) { pickable ->
                    val isSelected = selectedIcon == pickable.resId
                    // The cell is as wide as the grid decides; the tile stays a 48dp square, centred.
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Box(
                            modifier = Modifier
                                .size(IconTile)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isSelected) ShadowPrimary.copy(alpha = 0.2f) else ShadowSurfaceVariant)
                                .border(
                                    width = if (isSelected) 2.dp else 0.dp,
                                    color = if (isSelected) ShadowPrimary else Color.Transparent,
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .clickable { selectedIcon = pickable.resId; iconError = false },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter            = painterResource(pickable.resId),
                                contentDescription = pickable.label,
                                tint               = if (isSelected) ShadowPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier           = Modifier.size(26.dp)
                            )
                            if (isSelected) {
                                Box(
                                    modifier         = Modifier.align(Alignment.BottomEnd).size(14.dp).clip(RoundedCornerShape(50)).background(ShadowPrimary),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(imageVector = Icons.Default.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(10.dp))
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            Spacer(modifier = Modifier.height(14.dp))

            // ── Opens in WebView toggle (Services only) ───────────────────────────
            if (isService) {
                Row(
                    modifier              = Modifier.fillMaxWidth(),
                    verticalAlignment     = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = "Opens in WebView", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onBackground)
                        Text(text = "Enable if this service has a web UI", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(
                        checked         = openInWebView,
                        onCheckedChange = { openInWebView = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor   = Color.White,
                            checkedTrackColor   = ShadowPrimary,
                            uncheckedThumbColor = Color.White
                        )
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
            }

            // ── Custom URL toggle (all types — hidden gem) ────────────────────────
            Row(
                modifier              = Modifier.fillMaxWidth(),
                verticalAlignment     = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text       = "Custom URL",
                        style      = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color      = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text  = "Override the global host with a fixed address",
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

            // URL bar — appears when Custom URL is toggled ON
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
                        label         = { Text("Host Address") },
                        placeholder   = { Text("e.g. 192.168.1.10:8080") },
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
                        text  = "Protocol is set in Network Settings and prepended automatically.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
        }   // end of the scrollable fields

        // ── Pinned action bar ─────────────────────────────────────────────────────
        // Outside the scroll area, so Cancel / Add stay visible however far the form is scrolled
        // and when the keyboard is open. Validation is summarised here too, because the field that
        // is wrong may be scrolled out of view.
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = FormPadding, top = 12.dp, end = FormPadding, bottom = FormPadding)
        ) {
            if (nameError || iconError) {
                Text(
                    text  = when {
                        nameError && iconError -> "Enter a name and choose an icon"
                        nameError              -> "Enter a name"
                        else                   -> "Choose an icon"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.error
                )
                Spacer(modifier = Modifier.height(8.dp))
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TextButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                    Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Button(
                    onClick = {
                        nameError = name.isBlank()
                        iconError = selectedIcon == 0
                        if (!nameError && !iconError) {
                            onConfirm(name, description, selectedIcon, isService, openInWebView, useCustomUrl, customUrlText)
                        }
                    },
                    colors   = ButtonDefaults.buttonColors(containerColor = ShadowPrimary),
                    shape    = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Add $typeLabel", fontWeight = FontWeight.SemiBold)
                }
            }
        }   // end of the pinned action bar
    }   // end of the form's outer column
}
