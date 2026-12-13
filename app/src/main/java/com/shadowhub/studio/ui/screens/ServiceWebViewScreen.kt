package com.shadowhub.studio.ui.screens

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.net.http.SslError
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.navigation.compose.hiltViewModel
import com.shadowhub.studio.R
import com.shadowhub.studio.ui.theme.ShadowBackground
import com.shadowhub.studio.ui.theme.ShadowError
import com.shadowhub.studio.ui.theme.ShadowPrimary
import com.shadowhub.studio.ui.theme.ShadowSurface
import com.shadowhub.studio.ui.viewmodel.ServiceWebViewViewModel

/** Height of the slim WebView top bar, excluding the status-bar inset. */
private val TopBarHeight = 48.dp

/** Height of the collapsible WebView bottom navigation bar. */
private val BottomBarHeight = 48.dp

/**
 * Service WebView Screen.
 *
 * Layout (v1.7.0):
 *  - A slim 48.dp top bar (menu, back, title, bottom-bar toggle) with the linear
 *    loading indicator pinned to its bottom edge. This screen draws its own top
 *    bar; MainActivity hides the shared TopAppBar on the WebView route.
 *  - The WebView itself, filling all remaining space.
 *  - A collapsible bottom bar (Back / Forward / Reload / Home). When it is hidden
 *    the WebView expands to reclaim the space.
 *
 * Back handling: while the WebView has history, the system back gesture steps
 * backwards through it. At the entry page the gesture falls through to normal
 * navigation. It is suspended while the navigation drawer is open so the drawer
 * can still be closed with back.
 *
 * SSL certificate errors are bypassed for all services via [onReceivedSslError].
 * All hosts are user-configured, private-network / VPN addresses — the user has
 * explicitly supplied and verified the host in Network Settings — so proceeding
 * through self-signed / private-CA certificate errors is intentional and safe.
 *
 * @param title        Text for the top bar (resolved by MainActivity so custom
 *                     entries show the name the user typed).
 * @param onMenuClick  Opens the navigation drawer.
 * @param onBackClick  Leaves this screen (navigateUp).
 * @param isDrawerOpen True while the drawer is open; suspends WebView back handling.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun ServiceWebViewScreen(
    serviceId    : String,
    title        : String,
    onMenuClick  : () -> Unit,
    onBackClick  : () -> Unit,
    isDrawerOpen : Boolean = false,
    viewModel    : ServiceWebViewViewModel = hiltViewModel()
) {
    val initialUrl         by viewModel.initialUrl.collectAsState()
    val isBottomBarVisible by viewModel.isBottomBarVisible.collectAsState()

    var isLoading       by remember { mutableStateOf(true) }
    var loadingProgress by remember { mutableFloatStateOf(0f) }
    var hasError        by remember { mutableStateOf(false) }
    var errorMessage    by remember { mutableStateOf("") }
    var failedUrl       by remember { mutableStateOf<String?>(null) }
    var webView         by remember { mutableStateOf<WebView?>(null) }
    var canGoBack       by remember { mutableStateOf(false) }
    var canGoForward    by remember { mutableStateOf(false) }

    LaunchedEffect(serviceId) { viewModel.loadInitialUrl(serviceId) }

    // Snapshot of the delegated state so it can be smart-cast below.
    val resolved = initialUrl
    val entryUrl = resolved?.url.orEmpty()

    // Keeps the bottom-bar buttons accurate. Called from onPageStarted,
    // onPageFinished and — crucially for single-page apps such as Home Assistant
    // and Nextcloud — doUpdateVisitedHistory, which fires on pushState changes.
    val syncHistory: (WebView?) -> Unit = { view ->
        canGoBack    = view?.canGoBack() == true
        canGoForward = view?.canGoForward() == true
    }

    // Back gesture steps through WebView history; at the entry page it is not
    // intercepted, so it falls through to navigation as usual.
    BackHandler(enabled = canGoBack && !isDrawerOpen) { webView?.goBack() }

    val reload: () -> Unit = {
        if (hasError) {
            // The failed page is not in history, so re-request it explicitly.
            val target = failedUrl ?: entryUrl
            if (target.isNotBlank()) {
                hasError = false
                webView?.loadUrl(target)
            }
        } else {
            webView?.reload()
        }
    }

    val goHome: () -> Unit = {
        if (entryUrl.isNotBlank()) {
            hasError = false
            webView?.loadUrl(entryUrl)
        }
    }

    Scaffold(
        containerColor      = ShadowBackground,
        // MainActivity's Scaffold has already accounted for the system bars (and
        // this screen handles the status bar itself), so none are added here.
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            WebViewTopBar(
                title              = title,
                showProgress       = isLoading && loadingProgress < 100f,
                progress           = loadingProgress,
                isBottomBarVisible = isBottomBarVisible,
                onMenuClick        = onMenuClick,
                onBackClick        = onBackClick,
                onToggleBottomBar  = viewModel::toggleBottomBar
            )
        },
        bottomBar = {
            // expandVertically/shrinkVertically are what make the layout itself
            // resize, so the WebView grows and shrinks smoothly with the bar
            // instead of jumping at the end of the slide.
            AnimatedVisibility(
                visible = isBottomBarVisible,
                enter   = slideInVertically(tween(220)) { it } + expandVertically(tween(220)) + fadeIn(tween(220)),
                exit    = slideOutVertically(tween(200)) { it } + shrinkVertically(tween(200)) + fadeOut(tween(200))
            ) {
                WebViewBottomBar(
                    canGoBack    = canGoBack,
                    canGoForward = canGoForward,
                    onBack       = { webView?.goBack() },
                    onForward    = { webView?.goForward() },
                    onReload     = reload,
                    onHome       = goHome
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
                .background(ShadowBackground)
        ) {
            when {
                // Still resolving the entry URL — avoids flashing "not configured".
                resolved == null -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = ShadowPrimary)
                    }
                }

                !resolved.isValid || resolved.url.isBlank() -> {
                    ErrorView(
                        message = "Service URL not configured. Please check network settings.",
                        onRetry = { viewModel.refreshUrl(serviceId) }
                    )
                }

                else -> {
                    // The WebView stays composed even while an error is showing, so
                    // its history — and therefore the bottom-bar button states —
                    // remain valid. The error view is overlaid on top of it.
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory  = { context ->
                            WebView(context).apply {
                                layoutParams = ViewGroup.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                                settings.apply {
                                    javaScriptEnabled = true
                                    domStorageEnabled = true
                                    databaseEnabled   = true
                                    setSupportZoom(true)
                                    builtInZoomControls = true
                                    displayZoomControls = false
                                    useWideViewPort     = true
                                    loadWithOverviewMode = true
                                    // Use the installed System WebView's own UA so the
                                    // Chrome version always tracks the device (a hard-coded
                                    // version goes stale and gets flagged as "out of date"
                                    // by services such as Nextcloud). Only the "; wv"
                                    // marker is removed, so servers serve the full web app
                                    // rather than an embedded-WebView fallback.
                                    userAgentString = WebSettings.getDefaultUserAgent(context)
                                        .replace("; wv", "")
                                }

                                // Nextcloud's web client and similar apps rely on
                                // cookies set from third-party contexts.
                                // `this` is the WebView here (the settings.apply block above
                                // has closed), which is what setAcceptThirdPartyCookies needs.
                                val cookieManager = CookieManager.getInstance()
                                cookieManager.setAcceptCookie(true)
                                cookieManager.setAcceptThirdPartyCookies(this, true)

                                webChromeClient = object : WebChromeClient() {
                                    override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                        loadingProgress = newProgress.toFloat()
                                    }
                                }
                                webViewClient = object : WebViewClient() {

                                    override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                        isLoading = true
                                        hasError  = false
                                        syncHistory(view)
                                    }

                                    override fun onPageFinished(view: WebView?, url: String?) {
                                        isLoading = false
                                        syncHistory(view)
                                    }

                                    override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
                                        syncHistory(view)
                                    }

                                    override fun onReceivedError(
                                        view: WebView?,
                                        request: WebResourceRequest?,
                                        error: WebResourceError?
                                    ) {
                                        if (request?.isForMainFrame == true) {
                                            isLoading    = false
                                            hasError     = true
                                            failedUrl    = request.url.toString()
                                            errorMessage = "Failed to load page: ${error?.description}"
                                        }
                                    }

                                    /**
                                     * Bypass SSL certificate errors for all services.
                                     *
                                     * All hosts in ShadowStudio are user-configured private-network
                                     * or VPN addresses. Self-signed and private-CA certificates are
                                     * common in self-hosted environments and are safe to accept here
                                     * because the user has explicitly set and verified each host.
                                     */
                                    @SuppressLint("WebViewClientOnReceivedSslError")
                                    override fun onReceivedSslError(
                                        view: WebView?,
                                        handler: SslErrorHandler?,
                                        error: SslError?
                                    ) {
                                        handler?.proceed()
                                    }
                                }
                                webView = this
                                loadUrl(resolved.url)
                            }
                        }
                    )

                    if (hasError) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(ShadowBackground)
                        ) {
                            ErrorView(message = errorMessage, onRetry = reload)
                        }
                    } else if (isLoading) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = ShadowPrimary)
                        }
                    }
                }
            }
        }
    }
}

// ── Top bar ───────────────────────────────────────────────────────────────────

/**
 * Slim top bar: [TopBarHeight] of content below the status-bar inset, with the
 * loading progress line pinned to its bottom edge. Left side keeps the app-wide
 * menu + back pair; the right-hand chevron shows/hides the bottom bar.
 */
@Composable
private fun WebViewTopBar(
    title              : String,
    showProgress       : Boolean,
    progress           : Float,
    isBottomBarVisible : Boolean,
    onMenuClick        : () -> Unit,
    onBackClick        : () -> Unit,
    onToggleBottomBar  : () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(ShadowBackground)   // background first so it also fills the status-bar area
            .statusBarsPadding()
            .height(TopBarHeight)
    ) {
        Row(
            modifier          = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onMenuClick) {
                Icon(
                    imageVector        = Icons.Default.Menu,
                    contentDescription = stringResource(R.string.nav_open_drawer),
                    tint               = MaterialTheme.colorScheme.onBackground
                )
            }
            IconButton(onClick = onBackClick) {
                Icon(
                    imageVector        = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.nav_back),
                    tint               = MaterialTheme.colorScheme.onBackground
                )
            }
            Text(
                text     = title,
                style    = MaterialTheme.typography.titleMedium,
                color    = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 4.dp)
            )
            IconButton(onClick = onToggleBottomBar) {
                Icon(
                    imageVector = if (isBottomBarVisible) Icons.Default.KeyboardArrowDown
                                  else Icons.Default.KeyboardArrowUp,
                    contentDescription = stringResource(
                        if (isBottomBarVisible) R.string.webview_hide_nav else R.string.webview_show_nav
                    ),
                    tint = ShadowPrimary
                )
            }
        }

        if (showProgress) {
            LinearProgressIndicator(
                progress   = { (progress / 100f).coerceIn(0f, 1f) },
                modifier   = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .align(Alignment.BottomCenter),
                color      = ShadowPrimary,
                trackColor = Color.Transparent
            )
        }
    }
}

// ── Bottom bar ────────────────────────────────────────────────────────────────

/** Back / Forward / Reload / Home. Back and Forward dim when they cannot act. */
@Composable
private fun WebViewBottomBar(
    canGoBack    : Boolean,
    canGoForward : Boolean,
    onBack       : () -> Unit,
    onForward    : () -> Unit,
    onReload     : () -> Unit,
    onHome       : () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth().background(ShadowSurface)) {
        HorizontalDivider(
            color     = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
            thickness = 0.5.dp
        )
        Row(
            modifier              = Modifier
                .fillMaxWidth()
                .height(BottomBarHeight),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment     = Alignment.CenterVertically
        ) {
            BottomBarButton(Icons.AutoMirrored.Filled.ArrowBack,    stringResource(R.string.webview_back),    canGoBack,    onBack)
            BottomBarButton(Icons.AutoMirrored.Filled.ArrowForward, stringResource(R.string.webview_forward), canGoForward, onForward)
            BottomBarButton(Icons.Default.Refresh,                  stringResource(R.string.webview_refresh), true,         onReload)
            BottomBarButton(Icons.Default.Home,                     stringResource(R.string.webview_home),    true,         onHome)
        }
    }
}

@Composable
private fun BottomBarButton(
    icon               : ImageVector,
    contentDescription : String,
    enabled            : Boolean,
    onClick            : () -> Unit
) {
    IconButton(onClick = onClick, enabled = enabled) {
        Icon(
            imageVector        = icon,
            contentDescription = contentDescription,
            tint               = if (enabled) ShadowPrimary
                                 else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
        )
    }
}

// ── Error view ────────────────────────────────────────────────────────────────

@Composable
private fun ErrorView(message: String, onRetry: () -> Unit) {
    Box(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = stringResource(R.string.webview_error),
                style = MaterialTheme.typography.titleLarge,
                color = ShadowError
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(24.dp))
            Button(
                onClick = onRetry,
                colors = ButtonDefaults.buttonColors(containerColor = ShadowPrimary)
            ) {
                Text(stringResource(R.string.webview_reload))
            }
        }
    }
}
