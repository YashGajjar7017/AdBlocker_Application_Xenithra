package com.prismshield.adblocker.ui.screens

import android.annotation.SuppressLint
import android.net.Uri
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.prismshield.adblocker.browser.CosmeticFilterScripts
import com.prismshield.adblocker.browser.ShieldWebViewClient
import com.prismshield.adblocker.ui.MainViewModel
import com.prismshield.adblocker.ui.components.GlassyPrismCard
import com.prismshield.adblocker.ui.theme.PrismColors

private data class BlockedPageItem(
    val host: String,
    val url: String,
    val reason: String
)

private data class SpeedDialSite(
    val name: String,
    val url: String,
    val subtitle: String,
    val accent: Color
)

@OptIn(ExperimentalMaterial3Api::class)
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun BrowserScreen(viewModel: MainViewModel) {
    val repo = viewModel.repository
    val focusManager = LocalFocusManager.current

    val cosmeticEnabled by repo.browserCosmeticFiltering.collectAsState()
    val stripParamsEnabled by repo.browserStripTrackingParams.collectAsState()
    val upgradeHttpsEnabled by repo.browserUpgradeHttps.collectAsState()
    val blockPopupsEnabled by repo.browserBlockPopups.collectAsState()
    val antiFingerprintEnabled by repo.browserAntiFingerprint.collectAsState()
    val blockYtVideos by repo.blockYtVideos.collectAsState()
    val siteShieldsPaused by repo.siteShieldsPaused.collectAsState()

    var showHome by remember { mutableStateOf(true) }
    var currentUrl by remember { mutableStateOf("https://duckduckgo.com") }
    var urlInput by remember { mutableStateOf("") }
    var isHttps by remember { mutableStateOf(true) }
    var isLoading by remember { mutableStateOf(false) }
    var loadProgress by remember { mutableIntStateOf(0) }
    var showShieldSheet by remember { mutableStateOf(false) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    val pageBlockedItems = remember { mutableStateListOf<BlockedPageItem>() }
    val currentHost = remember(currentUrl) {
        runCatching { Uri.parse(currentUrl).host?.lowercase() ?: "" }.getOrDefault("")
    }
    val isCurrentSitePaused = currentHost.isNotEmpty() && siteShieldsPaused.contains(currentHost)

    LaunchedEffect(blockYtVideos) {
        webViewRef?.let { wv ->
            val script = CosmeticFilterScripts.buildShieldInjectionScript(
                cosmeticFiltering = !isCurrentSitePaused && cosmeticEnabled,
                blockPopups = !isCurrentSitePaused && blockPopupsEnabled,
                antiFingerprint = !isCurrentSitePaused && antiFingerprintEnabled,
                blockYtVideos = blockYtVideos
            )
            wv.evaluateJavascript(script, null)
            if (blockYtVideos && repo.blockEngine.isYouTubeVideoUrl(currentUrl.lowercase())) {
                wv.loadDataWithBaseURL(
                    "https://prismshield.local/blocked-video",
                    CosmeticFilterScripts.buildBlockedNoticeHtml(
                        badge = "VIDEO SHIELD ON (PIN LOCKED)",
                        title = "YouTube Videos Blocked",
                        message = "YouTube Video Blocker is ON. Enter your 10-digit Focus PIN to turn it off."
                    ),
                    "text/html",
                    "utf-8",
                    null
                )
            }
        }
    }

    val speedDials = remember {
        listOf(
            SpeedDialSite("DuckDuckGo", "https://duckduckgo.com", "Private Search", PrismColors.PrismCyan),
            SpeedDialSite("Brave Search", "https://search.brave.com", "Independent Search", PrismColors.PrismAmber),
            SpeedDialSite("AdBlock Test", "https://d3ward.github.io/toolz/adblock", "Test Shield Score", PrismColors.PrismMagenta),
            SpeedDialSite("Wikipedia", "https://en.m.wikipedia.org", "Ad-free Reading", PrismColors.PrismBlue),
            SpeedDialSite("YouTube", "https://m.youtube.com", "Clean Video Stream", PrismColors.PrismCoral),
            SpeedDialSite("GitHub", "https://github.com", "Open Source", PrismColors.PrismViolet)
        )
    }

    fun navigateTo(raw: String) {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return
        val resolved = when {
            trimmed.startsWith("http://") || trimmed.startsWith("https://") -> trimmed
            trimmed.contains('.') && !trimmed.contains(' ') -> "https://$trimmed"
            else -> "https://duckduckgo.com/?q=${Uri.encode(trimmed)}"
        }
        var clean = if (stripParamsEnabled) CosmeticFilterScripts.stripTrackingParams(resolved) else resolved
        if (upgradeHttpsEnabled) clean = CosmeticFilterScripts.upgradeToHttps(clean)
        showHome = false
        currentUrl = clean
        urlInput = clean
        webViewRef?.loadUrl(clean)
        focusManager.clearFocus()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(bottom = 86.dp)
    ) {
        // Glassy Brave-like Omnibox Toolbar
        GlassyPrismCard(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            cornerRadius = 22.dp,
            highlighted = !isCurrentSitePaused,
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        if (webViewRef?.canGoBack() == true && !showHome) {
                            webViewRef?.goBack()
                        } else {
                            showHome = true
                        }
                    },
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = PrismColors.TextPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }

                // URL Input Pill
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0x22FFFFFF))
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (isHttps || showHome) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                        contentDescription = null,
                        tint = if (isHttps || showHome) PrismColors.PrismEmerald else PrismColors.PrismAmber,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    BasicTextField(
                        value = urlInput,
                        onValueChange = { urlInput = it },
                        singleLine = true,
                        cursorBrush = SolidColor(PrismColors.PrismCyan),
                        textStyle = TextStyle(
                            color = PrismColors.TextPrimary,
                            fontSize = 13.sp
                        ),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                        keyboardActions = KeyboardActions(onGo = { navigateTo(urlInput) }),
                        modifier = Modifier.fillMaxWidth(),
                        decorationBox = { innerTextField ->
                            if (urlInput.isEmpty()) {
                                Text(
                                    text = "Search privately or enter URL...",
                                    color = PrismColors.TextMuted,
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            innerTextField()
                        }
                    )
                }

                Spacer(modifier = Modifier.width(6.dp))

                // Brave-style Prism Shield Counter Button
                Surface(
                    onClick = { showShieldSheet = true },
                    shape = RoundedCornerShape(14.dp),
                    color = if (isCurrentSitePaused) {
                        PrismColors.PrismAmber.copy(alpha = 0.2f)
                    } else {
                        PrismColors.PrismCyan.copy(alpha = 0.2f)
                    },
                    border = BorderStroke(
                        1.dp,
                        if (isCurrentSitePaused) PrismColors.PrismAmber else PrismColors.PrismCyan
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = "Site Shields",
                            tint = if (isCurrentSitePaused) PrismColors.PrismAmber else PrismColors.PrismCyan,
                            modifier = Modifier.size(16.dp)
                        )
                        if (pageBlockedItems.isNotEmpty() && !showHome) {
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "${pageBlockedItems.size}",
                                color = PrismColors.TextPrimary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                IconButton(
                    onClick = {
                        if (showHome) showHome = false else webViewRef?.reload()
                    },
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        imageVector = if (showHome) Icons.Rounded.Home else Icons.Rounded.Refresh,
                        contentDescription = "Reload",
                        tint = PrismColors.TextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            if (isLoading && !showHome) {
                Spacer(modifier = Modifier.height(4.dp))
                LinearProgressIndicator(
                    progress = { (loadProgress / 100f).coerceIn(0.05f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp)
                        .clip(CircleShape),
                    color = PrismColors.PrismCyan,
                    trackColor = Color(0x22FFFFFF)
                )
            }
        }

        // Main Browser Area (Start Speed-Dial OR Live Shielded WebView)
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            // Keep WebView mounted so back/forward & state persist
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    WebView(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.setSupportMultipleWindows(false)
                        settings.javaScriptCanOpenWindowsAutomatically = false
                        settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                        settings.useWideViewPort = true
                        settings.loadWithOverviewMode = true
                        CookieManager.getInstance().setAcceptThirdPartyCookies(this, false)

                        webChromeClient = object : WebChromeClient() {
                            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                loadProgress = newProgress
                            }
                            override fun onCreateWindow(
                                view: WebView?,
                                isDialog: Boolean,
                                isUserGesture: Boolean,
                                resultMsg: android.os.Message?
                            ): Boolean {
                                // Block popup windows cleanly
                                return false
                            }
                        }

                        val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())
                        webViewClient = ShieldWebViewClient(
                            repository = repo,
                            onPageUpdated = { url, _, loading, https ->
                                mainHandler.post {
                                    currentUrl = url
                                    if (!showHome) urlInput = url
                                    isLoading = loading
                                    isHttps = https
                                }
                            },
                            onSiteBlockedItem = { blockedUrl, host, reason ->
                                mainHandler.post {
                                    pageBlockedItems.add(0, BlockedPageItem(host, blockedUrl, reason))
                                    while (pageBlockedItems.size > 150) {
                                        pageBlockedItems.removeAt(pageBlockedItems.lastIndex)
                                    }
                                }
                            },
                            onPageResetCounts = {
                                mainHandler.post {
                                    pageBlockedItems.clear()
                                }
                            }
                        )
                        webViewRef = this
                    }
                }
            )

            if (showHome) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(PrismColors.VoidBlack.copy(alpha = 0.94f))
                ) {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            GlassyPrismCard(highlighted = true) {
                                Text(
                                    text = "Prism Shield Browser",
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = PrismColors.TextPrimary
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Brave-grade inline ad blocking, cosmetic element hiding, popup & tracker blocking, URL tracking-param stripping & anti-fingerprinting.",
                                    fontSize = 12.sp,
                                    color = PrismColors.TextSecondary
                                )
                            }
                        }

                        item {
                            Text(
                                text = "Quick Privacy Launchpad",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = PrismColors.TextPrimary
                            )
                        }

                        items(speedDials.chunked(2)) { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                pair.forEach { site ->
                                    GlassyPrismCard(
                                        modifier = Modifier.weight(1f),
                                        cornerRadius = 18.dp,
                                        onClick = { navigateTo(site.url) }
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(10.dp)
                                                .clip(CircleShape)
                                                .background(site.accent)
                                        )
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(
                                            text = site.name,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = PrismColors.TextPrimary
                                        )
                                        Text(
                                            text = site.subtitle,
                                            fontSize = 11.sp,
                                            color = PrismColors.TextSecondary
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

    // Brave-style Per-Site Shield Bottom Sheet
    if (showShieldSheet) {
        ModalBottomSheet(
            onDismissRequest = { showShieldSheet = false },
            containerColor = Color(0xFF0D1226),
            contentColor = PrismColors.TextPrimary
        ) {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    GlassyPrismCard(highlighted = !isCurrentSitePaused) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (currentHost.isNotEmpty()) currentHost else "Prism Browser Shields",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = PrismColors.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (isCurrentSitePaused) {
                                        "Shields DOWN for this site"
                                    } else {
                                        "Shields UP • ${pageBlockedItems.size} items blocked on page"
                                    },
                                    fontSize = 12.sp,
                                    color = if (isCurrentSitePaused) PrismColors.PrismAmber else PrismColors.PrismCyan
                                )
                            }
                            if (currentHost.isNotEmpty()) {
                                Switch(
                                    checked = !isCurrentSitePaused,
                                    onCheckedChange = {
                                        repo.toggleSiteShieldPaused(currentHost)
                                        webViewRef?.reload()
                                    },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = PrismColors.VoidBlack,
                                        checkedTrackColor = PrismColors.PrismCyan
                                    )
                                )
                            }
                        }
                    }
                }

                item {
                    ShieldFeatureRow(
                        title = "Cosmetic Ad-Element Hiding",
                        subtitle = "Collapses ad banners, sponsored cards & overlays",
                        checked = cosmeticEnabled,
                        onCheckedChange = { repo.setBrowserSetting(cosmetic = it) }
                    )
                }
                item {
                    ShieldFeatureRow(
                        title = "Strip Tracking Parameters",
                        subtitle = "Removes utm_*, fbclid, gclid, igshid from links",
                        checked = stripParamsEnabled,
                        onCheckedChange = { repo.setBrowserSetting(stripParams = it) }
                    )
                }
                item {
                    ShieldFeatureRow(
                        title = "Auto-Upgrade to HTTPS",
                        subtitle = "Secures plain HTTP navigations automatically",
                        checked = upgradeHttpsEnabled,
                        onCheckedChange = { repo.setBrowserSetting(upgradeHttps = it) }
                    )
                }
                item {
                    ShieldFeatureRow(
                        title = "Block Popups & Beacons",
                        subtitle = "Neutralizes popup ads & navigator.sendBeacon",
                        checked = blockPopupsEnabled,
                        onCheckedChange = { repo.setBrowserSetting(blockPopups = it) }
                    )
                }
                item {
                    ShieldFeatureRow(
                        title = "Anti-Fingerprinting Shield",
                        subtitle = "Randomizes canvas readouts & sends Do-Not-Track",
                        checked = antiFingerprintEnabled,
                        onCheckedChange = { repo.setBrowserSetting(antiFingerprint = it) }
                    )
                }
                item {
                    ShieldFeatureRow(
                        title = "Block YouTube Videos (10-Digit PIN Lock)",
                        subtitle = "Shorts are always blocked; turning YT videos OFF requires your 10-digit PIN",
                        checked = blockYtVideos,
                        onCheckedChange = {
                            viewModel.onYtVideoToggleRequested()
                        }
                    )
                }

                if (pageBlockedItems.isNotEmpty()) {
                    item {
                        Text(
                            text = "Blocked on This Page (${pageBlockedItems.size})",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = PrismColors.TextPrimary,
                            modifier = Modifier.padding(top = 6.dp)
                        )
                    }
                    items(pageBlockedItems.take(20)) { item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0x16FFFFFF))
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.host,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = PrismColors.PrismCoral,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = item.reason,
                                    fontSize = 10.sp,
                                    color = PrismColors.TextSecondary
                                )
                            }
                        }
                    }
                }
                item { Spacer(modifier = Modifier.height(24.dp)) }
            }
        }
    }
}

@Composable
private fun ShieldFeatureRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0x14FFFFFF))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(text = title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = PrismColors.TextPrimary)
            Text(text = subtitle, fontSize = 11.sp, color = PrismColors.TextSecondary)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = PrismColors.VoidBlack,
                checkedTrackColor = PrismColors.PrismCyan
            )
        )
    }
}
