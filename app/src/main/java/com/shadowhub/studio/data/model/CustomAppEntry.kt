package com.shadowhub.studio.data.model

import androidx.annotation.DrawableRes
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.shadowhub.studio.R

/**
 * Room entity for user-created app/service entries.
 *
 * Unlike built-in entries (which live in [AvailableServices] as a static object
 * and use @StringRes / @DrawableRes IDs), custom entries are fully dynamic —
 * the display name and description are stored as plain strings, and the icon is
 * stored as the actual @DrawableRes Int chosen from the pre-loaded icon picker.
 *
 * [id]           — unique identifier (UUID), also used as the [AppNetworkConfig.appId]
 * [displayName]  — name entered by the user (e.g. "Gitea")
 * [description]  — short description entered by the user (e.g. "Git repository")
 * [iconResId]    — drawable resource ID chosen from the icon picker (immutable after creation).
 *                   NOTE: resource IDs are assigned by the build and can change whenever
 *                   drawables are added or removed, so this value alone is NOT reliable
 *                   across app updates. It is kept for entries created before 1.8.0 and
 *                   is always validated before use — see [resolveIconRes].
 * [iconKey]      — stable name of the chosen icon (e.g. "zz_ic_server"), written from 1.8.0
 *                   onwards. Unlike [iconResId] it survives resource renumbering, so it is
 *                   the preferred way to look the icon up. Empty for pre-1.8.0 entries.
 * [isService]    — true → appears on Services screen; false → appears on Apps screen + Drawer
 * [openInWebView]— whether tapping the card opens a WebView (always true for Apps)
 * [createdAt]    — timestamp for ordering newly created entries
 */
@Entity(tableName = "custom_app_entry")
data class CustomAppEntry(
    @PrimaryKey
    val id: String,
    val displayName: String,
    val description: String,
    @DrawableRes val iconResId: Int,
    val isService: Boolean,
    val openInWebView: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
    val iconKey: String = ""
)

// ── Unified display type ──────────────────────────────────────────────────────

/**
 * Unified display model consumed by all screens (Home, Services, Drawer,
 * Visibility Manager). ViewModels resolve both built-in [AppModel] entries
 * and [CustomAppEntry] entries into this type so screens never need to
 * distinguish between the two.
 *
 * [isCustom] lets the Visibility Manager and Network Settings show a
 * delete button only on user-created entries (built-ins are never deletable).
 */
data class AppDisplayInfo(
    val id: String,
    val name: String,
    val description: String,
    @DrawableRes val iconResId: Int,
    val isService: Boolean,
    val openInWebView: Boolean,
    val portHint: String = "",
    val isCustom: Boolean = false
)

// ── Conversion helpers ────────────────────────────────────────────────────────

/**
 * Converts a built-in [AppModel] to [AppDisplayInfo].
 * Requires an Android [android.content.Context] to resolve the string resources.
 */
fun AppModel.toDisplayInfo(context: android.content.Context) = AppDisplayInfo(
    id            = id,
    name          = context.getString(nameResId),
    description   = context.getString(descriptionResId),
    iconResId     = iconResId,
    isService     = isService,
    openInWebView = openInWebView,
    portHint      = portHint,
    isCustom      = false
)

/**
 * Converts a [CustomAppEntry] to [AppDisplayInfo].
 * No Context needed — strings are already plain. The icon goes through
 * [resolveIconRes] so a stale stored resource ID can never reach painterResource().
 */
fun CustomAppEntry.toDisplayInfo() = AppDisplayInfo(
    id            = id,
    name          = displayName,
    description   = description,
    iconResId     = resolveIconRes(iconKey, iconResId),
    isService     = isService,
    openInWebView = openInWebView,
    portHint      = "",
    isCustom      = true
)

// ── Icon picker catalogue ─────────────────────────────────────────────────────

/**
 * An icon offered in the icon picker.
 *
 * [key] is the drawable's resource name and is what gets persisted (see
 * [CustomAppEntry.iconKey]). It must never change once released.
 */
data class PickableIcon(@DrawableRes val resId: Int, val label: String, val key: String)

/**
 * All drawable icons available in the icon picker.
 * Presented as a scrollable grid in [AddAppDialog].
 * The icon cannot be changed after an entry is created.
 *
 * New icons added in 1.8.0 are named `zz_ic_*` on purpose: Android hands out
 * drawable resource IDs in resource-table order (which sorts by name), so a name
 * that sorts after every existing drawable leaves all existing IDs untouched. That
 * keeps the stored [CustomAppEntry.iconResId] of pre-1.8.0 entries pointing at the
 * right icon. The drawables for removed entries (ic_pihole, ic_ripper, ic_romm) are
 * kept for the same reason.
 */
val ALL_PICKABLE_ICONS = listOf(
    PickableIcon(R.drawable.ic_beszel,        "Beszel",     "ic_beszel"),
    PickableIcon(R.drawable.ic_beszel_agent,  "Agent",      "ic_beszel_agent"),
    PickableIcon(R.drawable.ic_bitwarden,     "Bitwarden",  "ic_bitwarden"),
    PickableIcon(R.drawable.ic_cloudflared,   "Cloudflare", "ic_cloudflared"),
    PickableIcon(R.drawable.ic_crafty4,       "Crafty",     "ic_crafty4"),
    PickableIcon(R.drawable.ic_homeassistant, "Home Asst.", "ic_homeassistant"),
    PickableIcon(R.drawable.ic_homepage,      "Homepage",   "ic_homepage"),
    PickableIcon(R.drawable.ic_immich,        "Immich",     "ic_immich"),
    PickableIcon(R.drawable.ic_jellyfin,      "Jellyfin",   "ic_jellyfin"),
    PickableIcon(R.drawable.ic_n8n,           "N8N",        "ic_n8n"),
    PickableIcon(R.drawable.ic_nextcloud,     "Nextcloud",  "ic_nextcloud"),
    PickableIcon(R.drawable.ic_nginx,         "Nginx",      "ic_nginx"),
    PickableIcon(R.drawable.ic_ollama,        "Ollama",     "ic_ollama"),
    PickableIcon(R.drawable.ic_pihole,        "Pi-Hole",    "ic_pihole"),
    PickableIcon(R.drawable.ic_ripper,        "Ripper",     "ic_ripper"),
    PickableIcon(R.drawable.ic_romm,          "ROMM",       "ic_romm"),
    PickableIcon(R.drawable.ic_ssupdater,     "Updater",    "ic_ssupdater"),
    PickableIcon(R.drawable.ic_tailscale,     "Tailscale",  "ic_tailscale"),
    PickableIcon(R.drawable.ic_traccar,       "Traccar",    "ic_traccar"),
    PickableIcon(R.drawable.ic_webui,         "WebUI",      "ic_webui"),

    // ── Added in 1.8.0 ────────────────────────────────────────────────────────
    PickableIcon(R.drawable.zz_ic_adguard,    "AdGuard",    "zz_ic_adguard"),
    PickableIcon(R.drawable.zz_ic_server,     "Server",     "zz_ic_server"),
    PickableIcon(R.drawable.zz_ic_database,   "Database",   "zz_ic_database"),
    PickableIcon(R.drawable.zz_ic_router,     "Router",     "zz_ic_router"),
    PickableIcon(R.drawable.zz_ic_cloud,      "Cloud",      "zz_ic_cloud"),
    PickableIcon(R.drawable.zz_ic_camera,     "Camera",     "zz_ic_camera"),
    PickableIcon(R.drawable.zz_ic_terminal,   "Terminal",   "zz_ic_terminal"),
    PickableIcon(R.drawable.zz_ic_monitor,    "Monitor",    "zz_ic_monitor"),
    PickableIcon(R.drawable.zz_ic_download,   "Download",   "zz_ic_download"),
    PickableIcon(R.drawable.zz_ic_code,       "Code",       "zz_ic_code"),
    PickableIcon(R.drawable.zz_ic_music,      "Music",      "zz_ic_music"),
)

/** Neutral icon shown when a custom entry's icon cannot be resolved. */
val FALLBACK_ICON_RES: Int = R.drawable.zz_ic_server

/**
 * Resolves the drawable to display for a custom entry, never returning an ID that
 * is not a known picker icon:
 *
 *  1. [iconKey] (entries created from 1.8.0) — looked up by stable name.
 *  2. [storedResId] (older entries) — accepted only if it is still the ID of a
 *     picker icon in this build. An ID that no longer matches anything is exactly
 *     what would make painterResource() throw, so it is rejected here.
 *  3. [FALLBACK_ICON_RES].
 */
fun resolveIconRes(iconKey: String, storedResId: Int): Int {
    if (iconKey.isNotEmpty()) {
        ALL_PICKABLE_ICONS.firstOrNull { it.key == iconKey }?.let { return it.resId }
    }
    return ALL_PICKABLE_ICONS.firstOrNull { it.resId == storedResId }?.resId ?: FALLBACK_ICON_RES
}
