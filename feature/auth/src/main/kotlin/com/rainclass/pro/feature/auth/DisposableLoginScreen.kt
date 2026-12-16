package com.rainclass.pro.feature.auth

import android.annotation.SuppressLint
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Message
import android.provider.MediaStore
import android.util.Base64
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.rainclass.pro.core.designsystem.components.RainActionIconButton
import com.rainclass.pro.core.designsystem.components.RainPrimaryButton
import com.rainclass.pro.core.designsystem.components.RainSlidingSegmentedControl
import com.rainclass.pro.core.designsystem.components.RainTonalButton
import com.rainclass.pro.core.designsystem.components.safeSurfaceShadowElevation
import com.rainclass.pro.core.designsystem.foundation.RainAccessibility
import com.rainclass.pro.core.designsystem.theme.LocalRainTokens
import com.rainclass.pro.core.model.AccountProfile
import com.rainclass.pro.core.model.RainHost
import com.rainclass.pro.core.model.WebLoginCapture
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream

private const val DESKTOP_UA =
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
private const val MOBILE_UA =
    "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

private enum class LoginViewMode(val label: String) {
    SMART_FIT("智能居中"),
    MOBILE("移动视图"),
    DESKTOP_RAW("原始网页"),
}

/**
 * Optimized in-app disposable login view for Changjiang Rain Classroom (`changjiang.yuketang.cn`).
 *
 * Enhancements in 0.5.1:
 * - Defaults to **Smart In-App Fit (`SMART_FIT`)**: keeps Desktop UA so WeChat QR + Phone + Campus SSO
 *   all render reliably, while injecting a domain-guarded responsive CSS/JS enhancer on `*.yuketang.cn`
 *   that hides wide marketing artwork and auto-centers the login box to 100% phone viewport width
 *   with zero manual horizontal panning.
 * - One-tap **"存码去微信扫"**: extracts the QR image (or captures visible viewport fallback), saves it
 *   to `Pictures/RainClassPro/`, and provides a 1-tap launch to WeChat for effortless same-phone login.
 * - Preserves strict disposable security: clears all cookies before launch, auto-detects `sessionid`,
 *   verifies in isolation, encrypts into AES-256 vault, and wipes & destroys WebView immediately.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun DisposableLoginScreen(
    host: RainHost,
    onVerifyCapture: suspend (WebLoginCapture) -> Result<AccountProfile>,
    onLoginSuccess: (AccountProfile) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalRainTokens.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var viewMode by rememberSaveable { mutableStateOf(LoginViewMode.SMART_FIT) }
    var pageProgress by remember { mutableIntStateOf(0) }
    var currentUrl by remember { mutableStateOf(host.loginUrl) }
    var isVerifying by remember { mutableStateOf(false) }
    var isSavingQr by remember { mutableStateOf(false) }
    var showOpenWeChatAction by remember { mutableStateOf(false) }
    var statusBanner by remember { mutableStateOf<String?>(null) }
    var isErrorBanner by remember { mutableStateOf(false) }
    var lastRejectedCookieSignature by remember { mutableStateOf("") }
    var hasCompleted by remember { mutableStateOf(false) }

    fun cleanupAndDestroy() {
        val wv = webViewRef
        webViewRef = null
        if (wv != null) {
            destroyWebViewCompletely(wv)
        } else {
            clearWebViewSessionStorage()
        }
    }

    fun applySmartFitIfApplicable(wv: WebView?, url: String?) {
        if (wv == null || viewMode != LoginViewMode.SMART_FIT) return
        val targetUrl = url ?: currentUrl
        if (!isYuketangLoginDomain(targetUrl)) return
        wv.evaluateJavascript(SMART_LOGIN_FIT_JS, null)
    }

    fun switchLoginViewMode(nextMode: LoginViewMode) {
        if (viewMode == nextMode) return
        viewMode = nextMode
        val wv = webViewRef ?: return
        wv.settings.apply {
            userAgentString = if (nextMode == LoginViewMode.MOBILE) MOBILE_UA else DESKTOP_UA
            useWideViewPort = nextMode != LoginViewMode.SMART_FIT
            loadWithOverviewMode = nextMode != LoginViewMode.SMART_FIT
        }
        wv.reload()
    }

    fun triggerCredentialCheck(manual: Boolean) {
        if (isVerifying || hasCompleted) return
        val mergedCookies = collectMergedCookies(host)
        val hasSessionId = mergedCookies.contains("sessionid=", ignoreCase = true)
        if (!hasSessionId) {
            if (manual) {
                isErrorBanner = true
                showOpenWeChatAction = false
                statusBanner = "尚未检测到登录会话，请先完成扫码、手机号或高校统一身份认证"
            }
            return
        }
        if (!manual && mergedCookies == lastRejectedCookieSignature) {
            return
        }

        val wv = webViewRef
        isVerifying = true
        isErrorBanner = false
        showOpenWeChatAction = false
        statusBanner = "检测到登录会话，正在验证账号并加密保存凭据…"

        fun runVerification(extraToken: String) {
            scope.launch {
                val capture = WebLoginCapture(
                    host = host,
                    rawCookieHeader = mergedCookies,
                    authorizationToken = extraToken,
                )
                val result = onVerifyCapture(capture)
                result.onSuccess { profile ->
                    hasCompleted = true
                    isVerifying = false
                    cleanupAndDestroy()
                    onLoginSuccess(profile)
                }.onFailure { err ->
                    isVerifying = false
                    lastRejectedCookieSignature = mergedCookies
                    if (manual) {
                        isErrorBanner = true
                        statusBanner = err.message ?: "登录校验未通过，请确认页面已进入课程首页后重试"
                    } else {
                        statusBanner = null
                    }
                }
            }
        }

        if (wv != null) {
            wv.evaluateJavascript(
                "(function(){try{return localStorage.getItem('Authorization')||localStorage.getItem('token')||'';}catch(e){return '';}})();",
            ) { rawJs ->
                val cleaned = rawJs
                    ?.trim()
                    ?.removeSurrounding("\"")
                    ?.takeIf { it.isNotBlank() && it != "null" && it != "undefined" }
                    .orEmpty()
                runVerification(cleaned)
            }
        } else {
            runVerification("")
        }
    }

    fun saveQrAndPromptWeChat() {
        val wv = webViewRef ?: return
        if (isSavingQr) return
        isSavingQr = true
        isErrorBanner = false
        statusBanner = "正在提取登录二维码并保存到相册…"

        wv.evaluateJavascript(EXTRACT_QR_DATA_URL_JS) { raw ->
            val unquoted = raw
                ?.trim()
                ?.removeSurrounding("\"")
                ?.replace("\\u003d", "=")
                ?.replace("\\/", "/")
                .orEmpty()

            val dataUrlBytes = if (unquoted.startsWith("data:image/", ignoreCase = true) && unquoted.contains(",")) {
                runCatching {
                    val b64 = unquoted.substringAfter(",")
                    Base64.decode(b64, Base64.DEFAULT)
                }.getOrNull()
            } else {
                null
            }

            // Capture visible WebView viewport on UI thread as rock-solid fallback for cross-origin WeChat QR iframes
            val fallbackPngBytes = if (dataUrlBytes == null || dataUrlBytes.size < 256) {
                captureWebViewToPngBytes(wv)
            } else {
                null
            }

            scope.launch {
                val finalBytes = dataUrlBytes?.takeIf { it.size >= 256 } ?: fallbackPngBytes
                val saved = if (finalBytes != null) {
                    withContext(Dispatchers.IO) {
                        saveQrPngToGallery(context, finalBytes)
                    }
                } else {
                    false
                }
                isSavingQr = false
                if (saved) {
                    isErrorBanner = false
                    showOpenWeChatAction = true
                    statusBanner = "登录码已保存至相册「Pictures/RainClassPro」，打开微信扫一扫从相册选取即可登录"
                } else {
                    isErrorBanner = true
                    showOpenWeChatAction = false
                    statusBanner = "保存二维码失败，请确认页面二维码已加载后重试"
                }
            }
        }
    }

    // Background session detector so login completes hands-free the instant auth finishes
    LaunchedEffect(host, hasCompleted) {
        while (!hasCompleted) {
            delay(1500L)
            if (!isVerifying && !hasCompleted) {
                triggerCredentialCheck(manual = false)
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            cleanupAndDestroy()
        }
    }

    BackHandler {
        val wv = webViewRef
        if (wv != null && wv.canGoBack() && !isVerifying) {
            wv.goBack()
        } else {
            cleanupAndDestroy()
            onDismiss()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars)),
    ) {
        // Unified Expressive Top Header (all interactive targets ≥ 48dp + crisp 1dp boundary to WebView)
        Surface(
            color = tokens.cardSurface,
            shadowElevation = safeSurfaceShadowElevation(
                requestedElevation = tokens.elevation.card,
                containerColor = tokens.cardSurface,
            ),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    RainActionIconButton(
                        onClick = {
                            cleanupAndDestroy()
                            onDismiss()
                        },
                        contentDescription = "取消登录",
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(tokens.icon.actionIconSize),
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "登录${host.displayName}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.VerifiedUser,
                                contentDescription = null,
                                tint = tokens.successContent,
                                modifier = Modifier.size(12.dp),
                            )
                            Text(
                                text = "本地直连加密 · 登录后自动销毁网页",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    if (viewMode == LoginViewMode.SMART_FIT) {
                        RainActionIconButton(
                            onClick = { applySmartFitIfApplicable(webViewRef, currentUrl) },
                            highlighted = true,
                            contentDescription = "重新居中登录框",
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CenterFocusStrong,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(tokens.icon.actionIconSize),
                            )
                        }
                    }

                    RainActionIconButton(
                        onClick = { webViewRef?.reload() },
                        contentDescription = "刷新登录页",
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(tokens.icon.actionIconSize),
                        )
                    }
                }

                // 3-Mode Adaptive View Switcher (persisted via rememberSaveable)
                RainSlidingSegmentedControl(
                    items = LoginViewMode.entries,
                    selectedItem = viewMode,
                    labelOf = { it.label },
                    onSelect = ::switchLoginViewMode,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 12.dp, bottom = 10.dp),
                )

                if (pageProgress in 1..99) {
                    LinearProgressIndicator(
                        progress = { pageProgress / 100f },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.5.dp),
                    )
                }

                HorizontalDivider(
                    thickness = 1.dp,
                    color = tokens.border.dividerColor.takeIf { it != Color.Transparent }
                        ?: MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                )
            }
        }

        // Verification / QR Saved / Error Banner
        AnimatedVisibility(visible = !statusBanner.isNullOrBlank()) {
            Surface(
                color = if (isErrorBanner) {
                    MaterialTheme.colorScheme.errorContainer
                } else {
                    tokens.successContainer
                },
                border = BorderStroke(
                    0.5.dp,
                    if (isErrorBanner) MaterialTheme.colorScheme.error.copy(alpha = 0.3f)
                    else tokens.successContent.copy(alpha = 0.25f),
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (isVerifying || isSavingQr) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(15.dp),
                            strokeWidth = 2.dp,
                            color = tokens.successContent,
                        )
                    }
                    Text(
                        text = statusBanner.orEmpty(),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isErrorBanner) {
                            MaterialTheme.colorScheme.onErrorContainer
                        } else {
                            tokens.successContent
                        },
                        modifier = Modifier.weight(1f),
                    )
                    if (showOpenWeChatAction) {
                        RainTonalButton(
                            text = "打开微信",
                            onClick = {
                                val opened = launchWeChatApp(context)
                                if (!opened) {
                                    isErrorBanner = true
                                    showOpenWeChatAction = false
                                    statusBanner = "未检测到已安装的微信应用，请手动打开微信扫描相册中的二维码"
                                }
                            },
                            leadingIcon = Icons.AutoMirrored.Rounded.OpenInNew,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        )
                    } else if (!isVerifying && !isSavingQr) {
                        IconButton(
                            onClick = { statusBanner = null },
                            modifier = Modifier.size(RainAccessibility.MinTouchTarget),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "关闭提示条",
                                tint = if (isErrorBanner) MaterialTheme.colorScheme.onErrorContainer else tokens.successContent,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }

        // Disposable WebView Host
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    clearWebViewSessionStorage()
                    WebView(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT,
                        )
                        val cookieManager = CookieManager.getInstance()
                        cookieManager.setAcceptCookie(true)
                        cookieManager.setAcceptThirdPartyCookies(this, true)

                        settings.apply {
                            javaScriptEnabled = true
                            domStorageEnabled = true
                            useWideViewPort = viewMode != LoginViewMode.SMART_FIT
                            loadWithOverviewMode = viewMode != LoginViewMode.SMART_FIT
                            builtInZoomControls = true
                            displayZoomControls = false
                            setSupportZoom(true)
                            setSupportMultipleWindows(true)
                            javaScriptCanOpenWindowsAutomatically = true
                            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                            userAgentString = if (viewMode == LoginViewMode.MOBILE) MOBILE_UA else DESKTOP_UA
                        }

                        val mainWebView = this
                        webChromeClient = object : WebChromeClient() {
                            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                pageProgress = newProgress
                                if (newProgress >= 85 && viewMode == LoginViewMode.SMART_FIT) {
                                    applySmartFitIfApplicable(view, view?.url)
                                }
                            }

                            override fun onCreateWindow(
                                view: WebView?,
                                isDialog: Boolean,
                                isUserGesture: Boolean,
                                resultMsg: Message?,
                            ): Boolean {
                                val transport = resultMsg?.obj as? WebView.WebViewTransport ?: return false
                                val tempPopup = WebView(ctx).apply {
                                    webViewClient = object : WebViewClient() {
                                        override fun shouldOverrideUrlLoading(
                                            popupView: WebView?,
                                            request: WebResourceRequest?,
                                        ): Boolean {
                                            val target = request?.url?.toString()
                                            if (!target.isNullOrBlank()) {
                                                mainWebView.loadUrl(target)
                                            }
                                            popupView?.destroy()
                                            return true
                                        }
                                    }
                                }
                                transport.webView = tempPopup
                                resultMsg.sendToTarget()
                                return true
                            }
                        }

                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?,
                            ): Boolean {
                                val uri = request?.url ?: return false
                                val scheme = uri.scheme?.lowercase().orEmpty()
                                if (scheme == "http" || scheme == "https") {
                                    currentUrl = uri.toString()
                                    return false
                                }
                                // Allow WeChat / university auth app deep links cleanly
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(uri.toString())))
                                }
                                return true
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                super.onPageFinished(view, url)
                                if (!url.isNullOrBlank()) {
                                    currentUrl = url
                                }
                                CookieManager.getInstance().flush()
                                applySmartFitIfApplicable(view, url)
                                // Re-apply after Vue SPA finishes mounting async login cards
                                view?.postDelayed({ applySmartFitIfApplicable(view, view.url) }, 450L)
                                view?.postDelayed({ applySmartFitIfApplicable(view, view.url) }, 1200L)
                                triggerCredentialCheck(manual = false)
                            }
                        }

                        webViewRef = this
                        loadUrl(host.loginUrl)
                    }
                },
            )
        }

        // Bottom Helper Dock: 1-Tap Save QR for Same-Phone WeChat Scan + Complete Login Button
        Surface(
            color = tokens.cardSurface,
            shadowElevation = safeSurfaceShadowElevation(
                requestedElevation = tokens.elevation.floatingBar,
                containerColor = tokens.cardSurface,
            ),
            border = BorderStroke(
                width = 0.75.dp,
                color = tokens.border.dividerColor.takeIf { it != Color.Transparent }
                    ?: MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
            ),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RainTonalButton(
                    text = if (isSavingQr) "保存中…" else "存码去微信扫",
                    onClick = { saveQrAndPromptWeChat() },
                    enabled = !isSavingQr && !isVerifying,
                    loading = isSavingQr,
                    leadingIcon = Icons.Rounded.QrCodeScanner,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 11.dp),
                    modifier = Modifier.weight(1f),
                )

                RainPrimaryButton(
                    text = if (isVerifying) "验证会话中…" else "我已完成登录",
                    onClick = { triggerCredentialCheck(manual = true) },
                    enabled = !isVerifying,
                    loading = isVerifying,
                    leadingIcon = Icons.Rounded.CheckCircle,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 11.dp),
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

private fun isYuketangLoginDomain(url: String): Boolean {
    val host = runCatching { Uri.parse(url).host?.lowercase().orEmpty() }.getOrDefault("")
    return host.endsWith("yuketang.cn") || host == "open.weixin.qq.com"
}

/**
 * Domain-guarded responsive layout script for `*.yuketang.cn` login pages:
 * - Injects mobile device-width viewport so users never pinch/pan a 1440px desktop canvas
 * - Strips marketing side-banners / footers while preserving QR code, SMS/Password tabs & Campus SSO
 * - Smoothly centers the active login container and watches Vue SPA re-renders via MutationObserver
 */
private val SMART_LOGIN_FIT_JS = """
(function() {
  try {
    var host = (window.location.hostname || '').toLowerCase();
    if (!host.endsWith('yuketang.cn') && host !== 'open.weixin.qq.com') return;

    // 1. Ensure clean mobile viewport (no tiny 1440px desktop zoom-out)
    var meta = document.querySelector('meta[name="viewport"]');
    if (!meta) {
      meta = document.createElement('meta');
      meta.name = 'viewport';
      document.head.appendChild(meta);
    }
    meta.content = 'width=device-width, initial-scale=1.0, maximum-scale=2.0, user-scalable=yes';

    // 2. Inject responsive CSS once
    var styleId = 'rainclass-smart-login-fit-css';
    if (!document.getElementById(styleId)) {
      var style = document.createElement('style');
      style.id = styleId;
      style.textContent = [
        'html, body { max-width: 100vw !important; min-width: 0 !important; overflow-x: hidden !important; margin: 0 !important; padding: 0 !important; }',
        '#app, .app, .login-page, .login-wrap, .login-container, .login-bg, .main-wrap, [class*="loginWrap"], [class*="login-page"] { min-width: 0 !important; max-width: 100vw !important; width: 100% !important; box-sizing: border-box !important; }',
        '.login-left, .left-banner, .banner-wrap, .promo, .download-tip, .footer, footer, .icp, [class*="footer"], [class*="banner-left"], [class*="slogan"], [class*="introduce"] { display: none !important; }',
        '.login-right, .login-box, .login-card, .login-panel, .login-content, [class*="loginBox"], [class*="login-box"], [class*="login-card"], [class*="login-form"] { position: relative !important; left: auto !important; right: auto !important; transform: none !important; margin: 16px auto !important; max-width: calc(100vw - 24px) !important; width: auto !important; min-width: 0 !important; box-sizing: border-box !important; }',
        'iframe { max-width: 100% !important; }'
      ].join('\n');
      (document.head || document.documentElement).appendChild(style);
    }

    // 3. Locate the primary login card or QR element and center it cleanly in viewport
    function centerLoginTarget() {
      var selectors = [
        '[class*="login-box"]',
        '[class*="loginBox"]',
        '[class*="login-card"]',
        '[class*="login-panel"]',
        '[class*="login-right"]',
        '[class*="qrcode"]',
        '[class*="qr-code"]',
        '.impowerBox',
        'form'
      ];
      var target = null;
      for (var i = 0; i < selectors.length; i++) {
        var el = document.querySelector(selectors[i]);
        if (el && el.offsetWidth > 160 && el.offsetHeight > 160) {
          target = el;
          break;
        }
      }
      if (target) {
        // Hide large sibling marketing columns next to the login box
        var parent = target.parentElement;
        if (parent && parent.children && parent.children.length > 1 && parent.children.length <= 4) {
          for (var j = 0; j < parent.children.length; j++) {
            var sib = parent.children[j];
            if (sib !== target && !sib.contains(target)) {
              var txt = (sib.innerText || '').trim();
              if (sib.offsetWidth > 220 && txt.length < 180 && !sib.querySelector('input, form, iframe')) {
                sib.style.display = 'none';
              }
            }
          }
          parent.style.display = 'flex';
          parent.style.flexDirection = 'column';
          parent.style.alignItems = 'center';
          parent.style.justifyContent = 'center';
          parent.style.width = '100%';
          parent.style.minWidth = '0';
          parent.style.padding = '12px';
          parent.style.boxSizing = 'border-box';
        }
        try {
          target.scrollIntoView({ behavior: 'auto', block: 'center', inline: 'center' });
        } catch (e) {}
      }
    }

    centerLoginTarget();

    // 4. Observe Vue SPA delayed render (debounced, auto-disconnects after 12s)
    if (!window.__rainClassFitObserverInstalled) {
      window.__rainClassFitObserverInstalled = true;
      var timer = null;
      var obs = new MutationObserver(function() {
        if (timer) clearTimeout(timer);
        timer = setTimeout(centerLoginTarget, 220);
      });
      if (document.body) {
        obs.observe(document.body, { childList: true, subtree: true });
        setTimeout(function() { obs.disconnect(); }, 12000);
      }
    }
  } catch (err) {}
})();
""".trimIndent()

/**
 * Extracts a visible square QR `<canvas>` or `data:image` `<img>` directly from the DOM when accessible.
 */
private val EXTRACT_QR_DATA_URL_JS = """
(function() {
  try {
    var canvases = document.querySelectorAll('canvas');
    for (var i = 0; i < canvases.length; i++) {
      var c = canvases[i];
      if (c.width >= 100 && c.height >= 100 && Math.abs(c.width - c.height) <= 40) {
        try {
          var url = c.toDataURL('image/png');
          if (url && url.indexOf('data:image/') === 0) return url;
        } catch (e) {}
      }
    }
    var imgs = document.querySelectorAll('img');
    for (var j = 0; j < imgs.length; j++) {
      var img = imgs[j];
      var rect = img.getBoundingClientRect();
      if (rect.width >= 100 && rect.height >= 100 && Math.abs(rect.width - rect.height) <= 45) {
        if (img.src && img.src.indexOf('data:image/') === 0) return img.src;
        try {
          var cv = document.createElement('canvas');
          cv.width = img.naturalWidth || rect.width;
          cv.height = img.naturalHeight || rect.height;
          var ctx = cv.getContext('2d');
          ctx.fillStyle = '#FFFFFF';
          ctx.fillRect(0, 0, cv.width, cv.height);
          ctx.drawImage(img, 0, 0, cv.width, cv.height);
          var out = cv.toDataURL('image/png');
          if (out && out.indexOf('data:image/') === 0) return out;
        } catch (e) {}
      }
    }
  } catch (err) {}
  return '';
})();
""".trimIndent()

private fun captureWebViewToPngBytes(webView: WebView): ByteArray? = runCatching {
    val w = webView.width.coerceAtLeast(1)
    val h = webView.height.coerceAtLeast(1)
    val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    webView.draw(canvas)
    val out = ByteArrayOutputStream()
    bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
    bitmap.recycle()
    out.toByteArray()
}.getOrNull()

private fun saveQrPngToGallery(context: Context, pngBytes: ByteArray): Boolean = runCatching {
    val fileName = "RainClass_Login_QR_${System.currentTimeMillis()}.png"
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/RainClassPro")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: return false
        context.contentResolver.openOutputStream(uri)?.use { it.write(pngBytes) } ?: return false
        values.clear()
        values.put(MediaStore.Images.Media.IS_PENDING, 0)
        context.contentResolver.update(uri, values, null, null)
        true
    } else {
        @Suppress("DEPRECATION")
        val dir = File(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),
            "RainClassPro",
        )
        dir.mkdirs()
        val file = File(dir, fileName)
        FileOutputStream(file).use { it.write(pngBytes) }
        true
    }
}.getOrDefault(false)

private fun launchWeChatApp(context: Context): Boolean {
    // 1. Try direct WeChat scan scheme first (opens WeChat directly; user picks album QR)
    val scanIntent = Intent(Intent.ACTION_VIEW, Uri.parse("weixin://scanqrcode")).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    if (runCatching { context.startActivity(scanIntent) }.isSuccess) {
        return true
    }
    // 2. Fallback to launching WeChat main package
    val launchIntent = context.packageManager.getLaunchIntentForPackage("com.tencent.mm")?.apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    } ?: return false
    return runCatching { context.startActivity(launchIntent) }.isSuccess
}

private fun collectMergedCookies(host: RainHost): String {
    val cm = CookieManager.getInstance()
    val merged = LinkedHashMap<String, String>()
    listOf(
        "https://yuketang.cn",
        "https://${host.host}",
        "https://${host.host}/v2/web/index",
    ).forEach { url ->
        val raw = cm.getCookie(url).orEmpty()
        raw.split(';').forEach { part ->
            val trimmed = part.trim()
            val eq = trimmed.indexOf('=')
            if (eq > 0) {
                val key = trimmed.substring(0, eq).trim()
                val value = trimmed.substring(eq + 1).trim()
                if (key.isNotEmpty() && value.isNotEmpty()) {
                    merged[key] = value
                }
            }
        }
    }
    return merged.entries.joinToString("; ") { "${it.key}=${it.value}" }
}

private fun clearWebViewSessionStorage() {
    runCatching {
        val cm = CookieManager.getInstance()
        cm.removeAllCookies(null)
        cm.flush()
    }
    runCatching {
        WebStorage.getInstance().deleteAllData()
    }
}

private fun destroyWebViewCompletely(webView: WebView) {
    runCatching {
        webView.stopLoading()
        webView.webChromeClient = null
        webView.webViewClient = WebViewClient()
        webView.loadUrl("about:blank")
        webView.clearHistory()
        webView.clearCache(true)
        webView.clearFormData()
        clearWebViewSessionStorage()
        (webView.parent as? ViewGroup)?.removeView(webView)
        webView.removeAllViews()
        webView.destroy()
    }
}
