# ShadowStudio

A private Android dashboard for self-hosted services. It opens each service in an in-app WebView, shows whether it is reachable, lets you set hosts and ports per entry, lets you add your own apps and services without rebuilding, and updates itself from a server you control.

| | |
|---|---|
| **Version** | 2.1 |
| **Version code** | 22 |
| **Package** | `com.shadowhub.studio` |
| **Android** | min SDK 34 (Android 14), target / compile SDK 36 |
| **Language / UI** | Kotlin 2.3.10, Jetpack Compose (Material 3), always-dark theme |
| **Architecture** | Single activity, MVVM, Hilt, Room (schema v10), DataStore, WorkManager |

This document describes what the code does, checked against the source. Where something is declared but unfinished or unused, it says so (see [Known limitations](#known-limitations)).

---

## Contents

1. [Setup checklist](#setup-checklist)
2. [Screens](#screens)
3. [How URLs and status checks work](#how-urls-and-status-checks-work)
4. [Updater](#updater)
5. [Security](#security)
6. [Data and persistence](#data-and-persistence)
7. [Built-in apps and services](#built-in-apps-and-services)
8. [Permissions](#permissions)
9. [Dependencies and build](#dependencies-and-build)
10. [Project structure](#project-structure)
11. [Known limitations](#known-limitations)
12. [Extending the app](#extending-the-app)
13. [Change log](#change-log)

---

## Setup checklist

Do these before building a release for your own network.

1. **Update server (optional, only for self-update).** In `app/src/main/res/values/strings.xml`:
   - `update_json_url` is the address of your `latest-update.json` (see [Updater](#updater)).
   - `truenas_api_key` is sent as `Authorization: Bearer <key>` on both the JSON request and the APK download. It ships as the placeholder `YOUR_TRUENAS_API_KEY_HERE`, so **replace it** or the server will refuse the update check.
2. **Network security config.** `app/src/main/res/xml/network_security_config.xml` does two things:
   - Plain HTTP is allowed to every host (`<base-config cleartextTrafficPermitted="true">`).
   - The hosts `192.168.1.10` and `100.104.109.14` (and their subdomains) additionally trust only the private root CA in `res/raw/shadow_root_ca.crt`. Replace the hosts and the certificate with your own if you use a private CA.
3. **Allow self-install.** Updating uses the system installer, so Android must allow ShadowStudio to install apps (the "Install unknown apps" setting), and nothing like Samsung Auto Blocker may be blocking it. If the system refuses, the Update screen explains this.
4. **First run.** Open **Settings → Network Configuration**, enter the primary host (and optionally a backup host), set a port for each app you use, and tap **Save Configuration**. Every entry ships with port 0, which means "not configured".
5. **Signing.** The Gradle build has no signing configuration. Sign release builds yourself (for self-updates the new APK must be signed with the same key as the installed one).

---

## Screens

Navigation is a single `NavHost`. Routes: `home`, `apps`, `services`, `settings`, `network_settings`, `security_settings`, `manage_services`, `update_screen`, `webview/{serviceId}`. (An `auth` route is declared but unused; the lock screen is a state switch, not a route.)

**Top bar.** Home shows a menu button (☰) only, plus a Settings cog. Every other screen shows ☰ and a back arrow (←). The WebView screen draws its own slimmer bar with the same two buttons.

**Navigation drawer.** Opened with ☰ (or a swipe, which is only enabled while it is already open). It lists **Home**, then two sections, then **Settings** pinned at the bottom:
- **Apps**: every visible *App-type* entry (built-in and custom) with its icon.
- **Services**: only visible *Service-type* entries that have "Opens in WebView" on (AdGuard Home, VaultWarden and any custom service you enabled it for). Status-only services are left out because there is nothing to open; they are on the Services screen.

A section heading is shown only when the section has entries. The headings are labels, not links; the Apps and Services screens are reached from Home.

### Home (title "Dashboard")
- **Header:** "Welcome to ShadowStudio" and an overall summary, "N of M online", counting every visible app and service.
- **Two wide, horizontal tiles**, one above the other, share the rest of the screen height: **Apps** and **Services**. Each shows its icon on the left and, beside it, its name and "online/total Online" (a dash instead of the number until the first check finishes; green when everything is online, red when something is offline, grey when there are no entries). Each tile is one big ripple target: Apps opens the Apps screen, Services opens the Services screen.
- A floating **Refresh** button re-checks every visible app and service. A check also starts by itself when an entry has no status yet (first load, or a newly added entry), and a newer check replaces one still running.
- The entry cards are no longer on Home; they are on the Apps and Services screens.

### Apps
Every visible App-type entry as a card (icon, name, description, status), with "N of M apps online", an online and an offline counter, and a Refresh button. Tapping a card opens its WebView. Reached from the **Apps** tile on Home.

### Services
Same layout for visible Service-type entries. A card is tappable only when the service has "opens in WebView" on (AdGuard Home, VaultWarden and any custom service you enabled it for). The rest are status-only. Reached from the **Services** tile on Home. (It is no longer listed in Settings.)

### Service WebView
Loads the entry's URL in an Android `WebView`.
- **Slim top bar** (48 dp plus the status bar): ☰, ←, the entry name, and a chevron that shows or hides the bottom bar. The loading line sits on the bar's bottom edge.
- **Bottom navigation bar** (visible by default, animated): Back, Forward, Reload, Home. Back and Forward dim when they cannot act. Home reloads the service's resolved entry URL.
- **History:** back/forward state is refreshed on page start, page finish and `doUpdateVisitedHistory`, so single-page apps (Home Assistant, Nextcloud) stay accurate. The system back gesture steps back through WebView history first and only leaves the screen at the entry page. It is suspended while the drawer is open so the drawer can still be closed.
- **User-Agent** is the installed WebView's own string with only the `; wv` marker removed, so the Chrome version always tracks the device. Nothing is hard-coded. (The `Version/4.0` token is left in place.)
- JavaScript, DOM storage and `databaseEnabled` are on; cookies and third-party cookies are accepted; zoom is enabled.
- **SSL errors are bypassed** for every service (`onReceivedSslError` proceeds). Hosts are ones you configured yourself on a private network or VPN.
- The WebView stays alive while an error is shown; the error view (with Retry) is drawn over it, so history and button states stay valid. While the entry URL is still being resolved a spinner is shown.

### Settings
- **Configuration:** Visibility Manager, Network Configuration.
- **System:** Security Settings, Updates.
- **About:** the version (`app_version`) and copyright. Tapping the version row is the hidden "Kingdoms Gone" trigger (see [Known limitations](#known-limitations)).

### Network Configuration
- **Global settings:** *Primary Host IP* and *Backup Host IP*. Both are free text. **Save Configuration** writes both hosts and applies any pending protocol or port changes.
- **Apps** (expanded) and **Services** (collapsed) sections. Each card has: the name; a **Protocol** dropdown (HTTP / HTTPS); a **Port** field (placeholder = the entry's port hint); a connection-test button (✓ / ✗); a **⚙** button; and, for custom entries only, a delete button with confirmation.
  - Protocol and port are applied by **Save Configuration**. The protocol dropdown shows your choice immediately.
  - When a path suffix or Custom URL is active the card shows it (`Path: /admin`, `URL: http://…`).
- **⚙ Advanced Settings** (per card, saved immediately by its own Save button, independent of Save Configuration):
  - **Path Suffix**: appended to the final URL. `admin` and `/admin` are equivalent; stored without the leading slash.
  - **Custom URL**: a switch plus a host box. When on, the global hosts and the port field are bypassed and the box is used instead (see below).
- **Add New** opens the creation dialog.

#### Custom URL
Available for every App and Service, with no dependency on "opens in WebView". The text you enter (for example `192.168.1.10:8080` or `files.example.com`) is the base address. A leading `http://` or `https://` is stripped on save; the card's **protocol** is prepended at runtime. A path suffix, if set, is appended. While Custom URL is on, the port field shows "—" and is disabled, and failover is skipped for that entry.

#### Add New dialog
Step 1 asks for **App** (Apps screen and drawer) or **Service** (Services screen). Step 2 is the form:
- **Name** (required), **Description** (optional; defaults to the name).
- **Icon** (required), chosen from a scrollable grid of 31 icons. It cannot be changed after creation.
- **Opens in WebView** (Services only).
- **Custom URL** switch and host box (both types).

Layout: the dialog opts out of the platform's narrow default width and is 90% of the screen wide, capped at 560 dp, centred. The icon grid is 248 dp tall (four whole rows plus half of a fifth) and uses as many 48 dp columns as fit. The form scrolls; **Cancel** and **Add App / Add Service** are pinned below the scrolling area so they stay reachable with the keyboard open or the Custom URL box expanded. A validation message is shown next to the buttons as well as beside the field. Tapping outside the card dismisses the dialog.

New entries appear immediately on the Apps or Services screen, in the Home counts, in the drawer (Apps, or Services when "Opens in WebView" is on), in Network Configuration and in the Visibility Manager. Each new entry starts with port 0 and HTTP.

#### Icon picker
31 icons: the 20 original service icons, **AdGuard**, and ten general-purpose ones (**Server, Database, Router, Cloud, Camera, Terminal, Monitor, Download, Code, Music**). The drawables for removed entries (`ic_pihole`, `ic_ripper`, `ic_romm`) are kept and still selectable, because deleting drawables can renumber resource IDs.

Resource IDs are assigned by the build and can change when drawables are added or removed, so a custom entry stores two things: the raw `iconResId` (older entries) and a stable `iconKey` (the drawable's name, written since 1.8.0). `resolveIconRes()` picks the key first, then a stored ID only if it still matches a picker icon, otherwise a neutral fallback (the Server icon). A stale ID can therefore never reach `painterResource`. New drawables are named `zz_ic_*` so they sort after the existing ones and leave existing IDs unchanged.

### Visibility Manager
Two collapsible sections (Apps expanded, Services collapsed) showing **every** entry, visible or hidden. Each row has the icon, name, a "Hidden" tag, ▲ ▼ buttons (disabled at the ends), a visibility switch, and, for custom entries only, delete with confirmation. Visibility changes apply to every screen immediately. Reordering re-indexes the section from 0; each section is ordered independently.

### Security Settings
See [Security](#security).

### Updates
- **Version row:** an "Installed vX" pill on the left; on the right either an "Available vY" pill or an "Up to date" badge. (The pill compares version *names*; the install decision compares version *codes*.)
- **Check for Updates** drives the whole flow (there is no separate download button). While running it shows "Checking…", then a download progress bar with a percentage, then "Installing…".
- **Installation failed** card: a plain-language reason, the status code and constant, a hint for Auto Blocker / Install-unknown-apps cases, and **Retry** / **Dismiss**.
- **Auto-Update** switch and a collapsible scheduled time (24-hour picker).
- **Update Details** (installed / latest version, release notes) and **Developer Logs** (in-memory, newest first, lost when the process ends).

---

## How URLs and status checks work

**URL building** (`AppNetworkConfig.buildUrl`):

| Mode | Result |
|---|---|
| Standard | `protocol://host:port` (+ `/path`) |
| Custom URL | `protocol://customUrl` (+ `/path`) |

A blank host, or port 0 in standard mode, or a blank Custom URL gives "not configured".

**Failover** (standard mode only): the primary host is tried with a 5-second TCP connect to the entry's port. If it fails and failover is enabled (it is, by default), the backup host is used without being tested. If neither host is set, the entry is not configured.

**Status checks** (Home, Apps and Services): for each entry the app builds the URL (with failover) and sends an HTTP `HEAD` request. **Online means the server answered with HTTP 200–499** (a 4xx still means the service is up). 5xx, timeouts and connection errors are offline. Checks run once when a screen first has entries (Home also checks again when a new entry appears, and a newer check replaces one still running) and again when you tap Refresh; there is no background polling. Because the probe is HTTP, a service that does not speak HTTP on its port will show as offline.

Timeouts: 10 s connect and 30 s read for status checks.

---

## Updater

Updates are fetched from your own server and installed through Android's `PackageInstaller`.

### Update manifest
`update_json_url` must return JSON with **all five** fields (a missing one fails the request):

```json
{
  "latestVersionCode": 22,
  "latestVersionName": "2.1",
  "updatePath": "http://host:port/path/ShadowStudio.apk",
  "rollbackPath": "http://host:port/path/previous.apk",
  "releaseNotes": "What changed in this version"
}
```

The server is asked with `Authorization: Bearer <truenas_api_key>`; redirects (301–308, up to five) are followed. An update is offered when `latestVersionCode` is greater than the installed version code. `rollbackPath` is currently required but not used (see [Known limitations](#known-limitations)).

### Manual update flow
1. Fetch the JSON (8 s timeouts) and show the release notes.
2. If not newer, show "Up to date".
3. Otherwise download the APK to the app's private external downloads folder (`Android/data/com.shadowhub.studio/files/Download/shadowstudio-update.apk`), with real progress.
4. Create a `PackageInstaller` session (full install, user action not required), stream the APK in and commit.
5. The system reports the result to `InstallResultReceiver`:
   - **Success:** `PackageReplacedReceiver` deletes the downloaded APKs and relaunches the app.
   - **Needs confirmation:** the system's own confirmation dialog is launched.
   - **Any failure** (`STATUS_FAILURE`, `_BLOCKED`, `_ABORTED`, `_CONFLICT`, `_INCOMPATIBLE`, `_INVALID`, `_STORAGE`, `_TIMEOUT`, or an unknown code): the status code and the system's message are logged, the downloaded APK is deleted, and the failure is published on `InstallStatusBus` so the screen leaves "Installing…" and shows the failure card.

`InstallResultReceiver` has no access to a ViewModel, so results travel on `InstallStatusBus`, a process-wide `SharedFlow` that `UpdateViewModel` collects. There is no replay: if nothing is listening (an unattended update) the receiver still logs and cleans up.

### Auto-update
When enabled, a 24-hour periodic job is scheduled whose first run is at the next occurrence of the chosen time. It fetches the manifest and, if a newer version exists, downloads and installs it. WorkManager treats the interval as a minimum and may batch runs, so the time is approximate. A failure is retried twice with back-off. Disabling the switch cancels the job.

If auto-update was already enabled before 1.8.1, switch it off and on once so the old one-time job is replaced by the periodic one.

---

## Security

Authentication is delegated to Android's native prompt (`BiometricPrompt` with `BIOMETRIC_STRONG or DEVICE_CREDENTIAL`). There is no in-app PIN screen.

- **Authentication methods:** *Biometric* (the switch is available only when strong biometrics are enrolled) and *Device PIN / credential*. Either one means "an entry method exists"; both lead to the same system prompt.
- **Lock conditions** (enabled only when a method is on; turning the last method off turns both locks off):
  - *Security Settings Lock*: the Security Settings screen requires authentication first.
  - *Global App Lock*: the app requires authentication **when it starts**. The session timeout defaults to 0 (never expires) and no screen changes it, so returning from the background does not lock again. Turn on the Kill Switch to make every open a fresh start.
- **Stealth Mode:** sets `FLAG_SECURE` (blank thumbnail in Recents, no screenshots).
- **Kill Switch:** when the app leaves the foreground it removes its task (`finishAndRemoveTask`).
- **Network trust:** see the [setup checklist](#setup-checklist). WebView SSL errors are bypassed, as described under Service WebView.

Data: lock settings live in the `security_config` Room table. A SHA-256 PIN hash column exists (unsalted) but nothing writes it. `EncryptedSharedPreferences` (AES-256) stores a generated device ID and the hidden-trigger counter.

---

## Data and persistence

**Room database** `shadow_studio_database`, version **10**, four tables:

| Table | Purpose |
|---|---|
| `security_config` | One row: auth methods, lock switches, stealth, kill switch, session and lockout settings |
| `network_config` | One row: primary host, backup host, failover flag |
| `app_network_config` | One row per entry: `appId` (PK), `protocol`, `port`, `customPath`, `sortIndex`, `isHidden`, `serviceType` (`APP`/`SERVICE`), `useCustomUrl`, `customUrl` (plus `customHost`, `useGlobalHosts`, `isEnabled`, `lastUpdated`, which are not used by the URL logic) |
| `custom_app_entry` | One row per user-created entry: `id` (UUID), `displayName`, `description`, `iconResId`, `iconKey`, `isService`, `openInWebView`, `createdAt` |

A custom entry is two rows (one in each of the last two tables), created and deleted together. There is no minimum number of entries.

**DataStore** (`shadow_update_prefs`) holds the auto-update switch (default off) and time (default 03:00).

**Migrations** are registered for 2→3 through 9→10. **There is no 1→2 migration and no destructive fallback**, so a database older than version 2 cannot be upgraded. The schema produced by the migrations was checked against the entities.

| Migration | Change |
|---|---|
| 2→3 | Dropped tracer log table; rebuilt `app_network_config` |
| 3→4 | Added `securitySettingsLockEnabled` |
| 4→5 | Rebuilt `app_network_config` without the tracer host; removed obsolete rows |
| 5→6 | Added `isHidden`; seeded sort order |
| 6→7 | Added `serviceType`; inserted the service rows; re-seeded sort order |
| 7→8 | Created `custom_app_entry` |
| 8→9 | Added `useCustomUrl`, `customUrl` |
| 9→10 | Re-keyed `pihole` to `adguardhome` (settings kept); deleted `ripper` and `romm`; added `iconKey` |

**Backup:** `allowBackup` is true, but the data-extraction rules exclude everything, so nothing is backed up or transferred to a new device.

---

## Built-in apps and services

Names are as shown in the app. Port is only a placeholder hint; every entry starts at port 0.

### Apps (Apps screen and drawer)

| Id | Name | Port hint |
|---|---|---|
| `beszel` | Beszel Hub | 8090 |
| `crafty4` | Crafty 4 | 8443 |
| `homeassistant` | Home Assistant | 8123 |
| `homepage` | Homepage | 3000 |
| `immich` | Immich | 2283 |
| `jellyfin` | Jellyfin | 8096 |
| `webui` | Open WebUI | 3000 |
| `n8n` | N8N | 5678 |
| `nginx` | Nginx | 81 |
| `traccar` | Tracer | 8082 |

### Services (Services screen)

| Id | Name | Port hint | Opens in WebView |
|---|---|---|---|
| `beszel-agent` | Beszel Agent | 45876 | No |
| `cloudflared` | Cloudflared | 14333 | No |
| `ollama` | Ollama | 11434 | No |
| `ssupdater` | ssupdater | 8080 | No |
| `tailscale` | Tailscale | 41641 | No |
| `talk-aio` | talk-aio | 8880 | No |
| `adguardhome` | AdGuard Home | 3000 | **Yes** |
| `vaultwarden` | VaultWarden | 80 | **Yes** |

Pi-Hole was replaced by AdGuard Home, and Auto Ripper and Game Emu were removed, in 1.8.0.

---

## Permissions

The manifest declares more than the code uses. The app never requests a permission at runtime.

| Permission | Used by the code? |
|---|---|
| `INTERNET` | Yes: status checks, WebView, updater |
| `USE_BIOMETRIC`, `USE_FINGERPRINT`, `ACCESS_BIOMETRIC_AUTHENTICATORS` | Yes: the authentication prompt |
| `REQUEST_INSTALL_PACKAGES` | Yes: `PackageInstaller` self-update |
| `ACCESS_NETWORK_STATE`, `ACCESS_WIFI_STATE`, `CHANGE_NETWORK_STATE`, `CHANGE_WIFI_MULTICAST_STATE` | No (declared only) |
| `ACCESS_LOCAL_NETWORK`, `NEARBY_WIFI_DEVICES`, `BLUETOOTH_SCAN`, `BLUETOOTH_CONNECT` | No (declared for newer Android versions; not requested at runtime) |
| `POST_NOTIFICATIONS` | No |
| `READ_EXTERNAL_STORAGE`, `WRITE_EXTERNAL_STORAGE` | No (the updater uses the app's private external folder) |
| `RECEIVE_BOOT_COMPLETED` | No custom receiver; WorkManager handles its own reschedule |

`uses-feature` entries for biometrics, fingerprint, Wi-Fi, Bluetooth and Bluetooth LE are all `required="false"`.

---

## Dependencies and build

**Used:** AndroidX Core KTX 1.17.0, Lifecycle 2.10.0, Activity Compose 1.12.4, Compose BOM 2026.02.00 (UI, Material 3, tooling), Navigation Compose 2.9.7, Material Icons Extended 1.7.8, Biometric 1.1.0, Security Crypto 1.1.0, Room 2.8.4, Hilt 2.59.2 (+ Navigation Compose 1.3.0, Work 1.3.0), Core SplashScreen 1.2.0, WorkManager 2.11.1, DataStore 1.2.0, OkHttp 5.3.2, AppCompat 1.7.1 and Material 1.13.0 (XML theme parents). Build tooling: AGP 9.0.1, Kotlin 2.3.10, KSP 2.1.20-1.0.32.

**Declared but not used by any code:** Retrofit 3.0.0 (and its Gson converter), Gson 2.13.2, OkHttp logging interceptor, AndroidX WebKit 1.15.0. Test libraries (JUnit, Espresso, Compose UI test) are declared, but there are no test sources.

**Release build:** R8 minification and resource shrinking are on (`proguard-rules.pro` keeps model classes, Room, Hilt and Retrofit). Release signing is not configured in Gradle. Release builds should be tested, since R8 can remove code that is only reached by reflection.

Resource IDs are `nonTransitiveRClass`. `app/lint-baseline.xml` suppresses known lint findings.

---

## Project structure

```
app/src/main/
├── AndroidManifest.xml
├── java/com/shadowhub/studio/
│   ├── ShadowStudioApp.kt            Application: Hilt, WorkManager factory
│   ├── di/AppModule.kt               Hilt: database, DAOs, encrypted prefs
│   ├── data/
│   │   ├── model/                    AppModel (built-ins), NetworkConfig, SecurityConfig, CustomAppEntry
│   │   ├── local/                    ShadowDatabase + the three DAOs
│   │   ├── repository/               NetworkConfigRepository, CustomAppRepository
│   │   ├── managers/                 UpdateManager, InstallStatusBus
│   │   └── preferences/              UpdatePreferences (DataStore)
│   ├── security/                     SecurityManager, EncryptedPreferenceManager
│   ├── receivers/                    InstallResultReceiver, PackageReplacedReceiver
│   ├── workers/                      AutoUpdateWorker
│   └── ui/
│       ├── MainActivity.kt           Activity, nav graph, drawer, top bar
│       ├── screens/                  Home, Apps, Services, ServiceWebView, Settings, NetworkSettings,
│       │                             SecuritySettings, ManageServices, Update, Auth, AddAppDialog
│       ├── viewmodel/                one Hilt ViewModel per screen/feature (UpdateViewModel is a plain AndroidViewModel)
│       └── theme/                    Color, Theme, Type
└── res/
    ├── drawable/                     service icons (ic_*) and the 11 added in 1.8.0 (zz_ic_*)
    ├── values/                       strings.xml, colors.xml (legacy), themes.xml
    ├── xml/                          network_security_config, backup/extraction rules, file_paths
    └── raw/shadow_root_ca.crt
```

47 Kotlin source files.

**Theme.** Always dark; no dynamic colour. Background `#121212`, surface `#242424`, surface variant `#2D2D2D`, primary `#6366F1`, success `#22C55E`, error `#EF4444`. Each built-in entry has its own accent colour; custom entries use the primary colour.

---

## Known limitations

Things that are declared, partly built, or behave differently from what the name suggests:

- **Rollback is not implemented.** `rollbackPath` is required in the manifest JSON and the rollback APK is cleaned up, but no screen can roll back.
- **No installer progress overlay.** During installation the button reads "Installing…". There are no `PackageInstaller` session callbacks, and a successful update gives no confirmation message; the app just restarts.
- **The "Kingdoms Gone" trigger is a placeholder.** Seven taps on the version row are counted on the screen and then call the handler, which keeps a second persisted counter that must also reach seven (so 49 taps), and the wipe it ends in does nothing.
- **App-level lockout never triggers.** The failed-attempt counter, `maxFailedAttempts` and the "Account Locked" screen exist, but only an unused PIN helper increments the counter. The native prompt's failures are not counted; Android's own biometric lockout is what applies.
- **Session timeout cannot be set.** It is plumbed through the code but no screen exposes it (see Global App Lock).
- **No periodic status refresh.** Status is checked on load and on Refresh only.
- **Status probes are HTTP.** Non-HTTP services show as offline.
- **Unused code:** `UpdateManager.downloadApkWithProgress`, `deleteAllApks`, `NetworkConfigRepository.testHostConnection` and `resetToDefaults`, the PIN helpers in `SecurityManager`, `AppModel.category`, `AppNetworkConfig.isEnabled`, `customHost` and `useGlobalHosts`, `GlobalNetworkConfig.connectionTimeoutMs`/`readTimeoutMs` (the real timeouts are hard-coded), the `FileProvider` declaration, and the unused dependencies listed above.
- **Old custom entries keep a raw icon ID.** Entries created before 1.8.0 have no `iconKey`. If a build ever renumbers drawables so that an old ID matches a *different* picker icon, that entry shows the wrong icon until it is deleted and re-created.
- **Upgrading Pi-Hole.** An existing Pi-Hole entry becomes AdGuard Home with the port and protocol it already had; change them if AdGuard Home listens elsewhere.
- **Database floor.** Databases older than version 2 cannot be migrated.

---

## Extending the app

**Add a built-in app or service**
1. Add a drawable named `zz_ic_<name>.xml` (the `zz_` prefix keeps existing resource IDs stable) and add it to `ALL_PICKABLE_ICONS` with a permanent `key`.
2. Add the name and description to `strings.xml`.
3. Add a colour to `Color.kt` and a branch to `getServiceColor()`.
4. Add an `AppModel` to `AvailableServices` in `AppModel.kt` and to `getAllServices()`.
5. Add an `AppNetworkConfig` row to `DefaultAppConfigs.getDefaults()`.
6. Add a Room migration that inserts the row for existing installs (`INSERT OR IGNORE`), bump the database version and register it in `addMigrations`. To *replace* or *remove* an entry, re-key or delete its row there (see 9→10).

**Add something at runtime:** use **Add New** in Network Configuration; no code change is needed.

---

## Change log

Version numbers were assigned by the maintainer and are not strictly increasing; the updater compares the **version code**.

| Version | Code | Changes |
|---|---|---|
| **2.1** | 22 | **Home:** the two status tiles are horizontal (wide, stacked one above the other, equal height) instead of vertical (side by side). Icon on the left, name and `n/m Online` on the right; counts, colours, ripple and navigation are unchanged |
| **2.0** | 21 | **Version code 21 is temporary.** **Home / Dashboard:** the app card list is removed. The welcome block, the overall status summary and the Refresh button stay, and the two small counters become two full-height tiles with ripple feedback: **Apps** (`n/m Online`, opens the new Apps screen) and **Services** (`n/m Online`, opens the Services screen). Home now checks apps and services together |
| 2.0 | 21 | **New Apps screen** (`apps` route, `AppsScreen` and `AppsViewModel`): the list that used to be on Home, in the same layout as the Services screen |
| 2.0 | 21 | **Settings:** the Services row is removed. The Services screen, its ViewModel and its route are unchanged and are now reached from Home |
| 2.0 | 21 | **Navigation drawer:** Home, then an **Apps** section and a **Services** section (only services with "Opens in WebView" on), then Settings. `DrawerViewModel.visibleServices` is renamed `visibleApps` and `visibleWebServices` is added. The unused `services_subtitle` string is removed |
| **1.8.1** | 20 | **Add New dialog:** opts out of the platform's narrow width (90% of the screen, max 560 dp, centred), taller icon grid (248 dp) with adaptive columns and centred square tiles, scrollable form with pinned Cancel / Add buttons, validation summary, tap-outside-to-dismiss kept |
| 1.8.1 | 20 | **Auto-update now repeats daily** (24-hour periodic job). It previously ran once and stopped, because nothing ever re-enqueued it |
| 1.8.1 | 20 | **Network security config:** plain HTTP is now allowed for every host. The manifest's `usesCleartextTraffic` is ignored when a config exists, so only two hard-coded addresses worked before |
| 1.8.1 | 20 | **Network Configuration:** the protocol dropdown shows your choice immediately and is selectable while Custom URL is on |
| 1.8.1 | 20 | **Consistency fixes:** drawer "Home" uses its string resource; Services cards say "Opens in app"; Global App Lock wording matches its behaviour; Updates no longer claims rollbacks; sort-order documentation and code agree; unused strings removed; stale comments corrected; README rewritten from the code |
| 1.8.0 | 19 | Custom URL no longer requires "Opens in WebView" for Services. Pi-Hole became AdGuard Home (DB migration keeps its settings). Auto Ripper and Game Emu removed. Ten new picker icons (31 total). Custom entries store a stable `iconKey`. Database v10 |
| 1.7.0 | 9 | WebView: slim top bar, collapsible bottom navigation bar, history-aware back handling, dynamic User-Agent. Updater: all `PackageInstaller` failure codes handled, stale APK deleted, failure card with Retry and hints. `truenas_api_key` replaced by a placeholder |
| 1.4.6 | 8 | Manifest: local-network, nearby-devices and related permissions and hardware features added |
| 1.4.1 | 8 | Deletion limit removed; Custom URL mode and the ⚙ Advanced Settings dialog added; Custom URL available in Add New |
| 1.6.2 | 10 | Path Suffix per entry; back button on every screen except Home; "Up to date" badge moved to the right of the version row |
