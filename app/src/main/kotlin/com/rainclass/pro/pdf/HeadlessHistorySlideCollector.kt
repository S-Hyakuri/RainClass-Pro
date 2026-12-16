package com.rainclass.pro.pdf

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import com.rainclass.pro.core.model.AccountAuthStore
import com.rainclass.pro.core.model.AccountCredentials
import com.rainclass.pro.core.model.CoursewareDeck
import com.rainclass.pro.core.model.RainHost
import com.rainclass.pro.core.model.SlideItem
import com.rainclass.pro.core.model.SlideVisualKind
import com.rainclass.pro.core.network.interceptor.ChangjiangHeaderInterceptor
import com.rainclass.pro.core.network.parser.ChangjiangResponseParser
import com.rainclass.pro.core.pdf.SlideCacheKeyNormalizer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Tier-3 silent offscreen headless collector for historical Rain Classroom lessons (`type=14`):
 * - Runs completely invisibly (never attaches to any Activity window or Compose tree)
 * - Injects active account cookies into a temporary offscreen WebView, intercepts SPA XHR/fetch
 *   slide payloads (`presentation/fetch`, `lesson-summary`, `lessonafter`, `cards/detlist`) and
 *   DOM slide images, parses them through [ChangjiangResponseParser], and immediately destroys
 *   the WebView and wipes its cookies/storage in `finally`.
 * - Serialized via [Mutex] so batch exports of multiple historical lessons stay clean and isolated.
 */
class HeadlessHistorySlideCollector(
    private val appContext: Context,
    private val authStore: AccountAuthStore,
    private val endpointOverrideProvider: () -> String? = { null },
) {
    private val mutex = Mutex()
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    suspend fun collectSlides(
        accountId: String,
        deck: CoursewareDeck,
        timeoutPerRouteMs: Long = 12_000L,
    ): List<SlideItem> = mutex.withLock {
        val creds = authStore.loadCredentials(accountId) ?: return@withLock emptyList()
        val host = creds.host
        val lessonId = deck.remoteCardId.ifBlank { deck.id }
        val classroomId = deck.classroomId.ifBlank { deck.courseId }
        val baseOrigin = endpointOverrideProvider()?.trim()?.trimEnd('/')
            ?.takeIf { it.isNotBlank() }
            ?: "https://${host.host}"

        val candidateUrls = listOf(
            "$baseOrigin/lesson/fullscreen/v3/$lessonId?source=5",
            "$baseOrigin/v2/web/lessondetail/$classroomId/$lessonId",
        )

        for (targetUrl in candidateUrls) {
            val captured = runSingleOffscreenCapture(
                targetUrl = targetUrl,
                creds = creds,
                host = host,
                deck = deck,
                baseUrlOverride = endpointOverrideProvider(),
                timeoutMs = timeoutPerRouteMs,
            )
            if (captured.isNotEmpty()) {
                return@withLock captured
            }
        }
        emptyList()
    }

    @SuppressLint("SetJavaScriptEnabled", "AddJavascriptInterface")
    private suspend fun runSingleOffscreenCapture(
        targetUrl: String,
        creds: AccountCredentials,
        host: RainHost,
        deck: CoursewareDeck,
        baseUrlOverride: String?,
        timeoutMs: Long,
    ): List<SlideItem> {
        val capturedApiSlides = CopyOnWriteArrayList<SlideItem>()
        val capturedDomUrls = CopyOnWriteArrayList<String>()
        val firstPayloadSignal = CompletableDeferred<Unit>()
        var webView: WebView? = null

        try {
            withContext(Dispatchers.Main) {
                seedWebViewCookies(creds, targetUrl)
                val wv = WebView(appContext).apply {
                    settings.apply {
                        javaScriptEnabled = true
                        domStorageEnabled = true
                        loadsImagesAutomatically = false // We only need JSON URLs, no wasted image decoding!
                        blockNetworkImage = true
                        cacheMode = WebSettings.LOAD_NO_CACHE
                        mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                        userAgentString = ChangjiangHeaderInterceptor.DESKTOP_CHROME_UA
                    }

                    val bridge = object {
                        @JavascriptInterface
                        fun onApiPayload(url: String, bodyText: String) {
                            if (bodyText.isBlank()) return
                            runCatching {
                                val root = json.parseToJsonElement(bodyText)
                                val parsed = ChangjiangResponseParser.parseAnyPresentationSlides(
                                    root = root,
                                    deck = deck,
                                    host = host,
                                    baseUrlOverride = baseUrlOverride,
                                )
                                if (parsed.isNotEmpty()) {
                                    capturedApiSlides.addAll(parsed)
                                    firstPayloadSignal.complete(Unit)
                                }
                            }
                        }

                        @JavascriptInterface
                        fun onDomImages(urlsJson: String) {
                            runCatching {
                                val arr = json.parseToJsonElement(urlsJson) as? JsonArray ?: return
                                arr.forEach { elem ->
                                    val rawUrl = (elem as? JsonPrimitive)?.content?.trim().orEmpty()
                                    if (rawUrl.isNotBlank()) {
                                        capturedDomUrls.add(rawUrl)
                                    }
                                }
                                if (capturedDomUrls.isNotEmpty()) {
                                    firstPayloadSignal.complete(Unit)
                                }
                            }
                        }
                    }

                    addJavascriptInterface(bridge, BRIDGE_NAME)
                    webViewClient = object : WebViewClient() {
                        override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                            super.onPageStarted(view, url, favicon)
                            view?.evaluateJavascript(INTERCEPTOR_HOOK_JS, null)
                        }

                        override fun onPageFinished(view: WebView?, url: String?) {
                            super.onPageFinished(view, url)
                            view?.evaluateJavascript(INTERCEPTOR_HOOK_JS, null)
                            view?.evaluateJavascript(DOM_SCAN_JS, null)
                        }
                    }
                }
                webView = wv
                wv.loadUrl(targetUrl)
            }

            // Wait for first slide payload (up to timeoutMs)
            val gotSignal = withTimeoutOrNull(timeoutMs) {
                firstPayloadSignal.await()
                true
            } ?: false

            if (gotSignal) {
                // Brief grace window to capture additional presentations in multi-PPT lectures
                delay(900L)
            } else {
                // Trigger one final DOM scan before finishing this route
                withContext(Dispatchers.Main) {
                    webView?.evaluateJavascript(DOM_SCAN_JS, null)
                }
                delay(400L)
            }

            return mergeCapturedSlides(
                deck = deck,
                host = host,
                baseUrlOverride = baseUrlOverride,
                apiSlides = capturedApiSlides.toList(),
                domUrls = capturedDomUrls.toList(),
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Throwable) {
            return emptyList()
        } finally {
            withContext(NonCancellable + Dispatchers.Main.immediate) {
                destroyOffscreenWebView(webView)
            }
        }
    }

    private fun mergeCapturedSlides(
        deck: CoursewareDeck,
        host: RainHost,
        baseUrlOverride: String?,
        apiSlides: List<SlideItem>,
        domUrls: List<String>,
    ): List<SlideItem> {
        if (apiSlides.isNotEmpty()) {
            val dedupByUrl = LinkedHashMap<String, SlideItem>()
            apiSlides.forEachIndexed { idx, slide ->
                val key = slide.imageUrl?.takeIf { it.isNotBlank() }
                    ?.let { SlideCacheKeyNormalizer.canonicalKey(it) }
                    ?: "no_url_${slide.id}_$idx"
                if (key !in dedupByUrl) {
                    dedupByUrl[key] = slide
                }
            }
            return ChangjiangResponseParser.reindexSlides(deck.id, dedupByUrl.values.toList())
        }

        if (domUrls.isEmpty()) return emptyList()
        val accentHex = ChangjiangResponseParser.accentColorForKey(deck.classroomId.ifBlank { deck.courseId })
        val seen = LinkedHashSet<String>()
        val result = mutableListOf<SlideItem>()
        domUrls.forEach { raw ->
            val normalized = ChangjiangResponseParser.normalizeImageUrl(raw, host, baseUrlOverride) ?: return@forEach
            val canon = SlideCacheKeyNormalizer.canonicalKey(normalized)
            if (seen.add(canon)) {
                val page = result.size + 1
                result += SlideItem(
                    id = "${deck.id}_p$page",
                    pageIndex = page,
                    title = "${deck.title} · 第 $page 页",
                    subtitle = "第 $page 页 · 历史课堂后台静默采集",
                    accentHex = accentHex,
                    visualKind = SlideVisualKind.CONCEPT_FLOW,
                    imageUrl = normalized,
                    thumbnailUrl = normalized,
                )
            }
        }
        return result
    }

    private fun seedWebViewCookies(creds: AccountCredentials, targetUrl: String) {
        runCatching {
            val cm = CookieManager.getInstance()
            cm.removeAllCookies(null)
            cm.setAcceptCookie(true)
            val origins = listOf(
                targetUrl,
                "https://${creds.host.host}/",
                "https://yuketang.cn/",
            ).distinct()
            creds.cookies.forEach { c ->
                val cookieStr = buildString {
                    append("${c.name}=${c.value}; Path=${c.path.ifBlank { "/" }}")
                    if (!c.hostOnly && c.domain.isNotBlank()) {
                        append("; Domain=${c.domain}")
                    }
                    if (c.secure) append("; Secure")
                }
                origins.forEach { origin ->
                    cm.setCookie(origin, cookieStr)
                }
            }
            cm.flush()
        }
    }

    private fun destroyOffscreenWebView(wv: WebView?) {
        runCatching {
            wv?.stopLoading()
            wv?.removeJavascriptInterface(BRIDGE_NAME)
            wv?.webViewClient = WebViewClient()
            wv?.loadUrl("about:blank")
            wv?.clearHistory()
            wv?.clearCache(true)
            wv?.destroy()
        }
        runCatching {
            val cm = CookieManager.getInstance()
            cm.removeAllCookies(null)
            cm.flush()
        }
        runCatching {
            WebStorage.getInstance().deleteAllData()
        }
    }

    companion object {
        private const val BRIDGE_NAME = "RainHistoryBridge"

        private val INTERCEPTOR_HOOK_JS = """
            (function() {
              if (window.__rainHistoryHooked) return;
              window.__rainHistoryHooked = true;
              var INTERESTING = /(presentation|lesson-summary|lessonafter|cards\/detlist|timeline|slide)/i;
              function forward(url, text) {
                try {
                  if (!url || !text || !INTERESTING.test(String(url))) return;
                  if (text.indexOf('{') === -1) return;
                  if (window.$BRIDGE_NAME && window.$BRIDGE_NAME.onApiPayload) {
                    window.$BRIDGE_NAME.onApiPayload(String(url), String(text));
                  }
                } catch (e) {}
              }
              var origFetch = window.fetch;
              if (origFetch) {
                window.fetch = function(input, init) {
                  var url = (typeof input === 'string') ? input : (input && input.url ? input.url : '');
                  return origFetch.apply(this, arguments).then(function(resp) {
                    try {
                      if (INTERESTING.test(String(url))) {
                        resp.clone().text().then(function(t) { forward(url, t); }).catch(function(){});
                      }
                    } catch (e) {}
                    return resp;
                  });
                };
              }
              var origOpen = XMLHttpRequest.prototype.open;
              var origSend = XMLHttpRequest.prototype.send;
              XMLHttpRequest.prototype.open = function(method, url) {
                this.__rainUrl = url;
                return origOpen.apply(this, arguments);
              };
              XMLHttpRequest.prototype.send = function() {
                this.addEventListener('load', function() {
                  try {
                    if (this.__rainUrl && this.responseText) {
                      forward(this.__rainUrl, this.responseText);
                    }
                  } catch (e) {}
                });
                return origSend.apply(this, arguments);
              };
            })();
        """.trimIndent()

        private val DOM_SCAN_JS = """
            (function() {
              try {
                var urls = [];
                var imgs = document.querySelectorAll('img');
                for (var i = 0; i < imgs.length; i++) {
                  var src = imgs[i].getAttribute('src') || imgs[i].getAttribute('data-src') || '';
                  if (!src) continue;
                  if (/(yuketang|xuetangx|rain|slide|cover|oss|cos|qiniu)/i.test(src) && !/avatar|icon|logo/i.test(src)) {
                    urls.push(src);
                  }
                }
                if (urls.length > 0 && window.$BRIDGE_NAME && window.$BRIDGE_NAME.onDomImages) {
                  window.$BRIDGE_NAME.onDomImages(JSON.stringify(urls));
                }
              } catch (e) {}
            })();
        """.trimIndent()
    }
}
