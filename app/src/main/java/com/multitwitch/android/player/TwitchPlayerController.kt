package com.multitwitch.android.player

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.Message
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.webkit.ConsoleMessage
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import com.multitwitch.android.model.StreamItem
import com.multitwitch.android.model.StreamPlatform

class TwitchPlayerBridge(
    private val onReadyCallback: () -> Unit,
    private val onOfflineCallback: (Boolean) -> Unit,
    private val onTitleCallback: (String) -> Unit
) {
    private val mainHandler = Handler(Looper.getMainLooper())

    @JavascriptInterface
    fun onReady() {
        mainHandler.post { onReadyCallback() }
    }

    @JavascriptInterface
    fun onOfflineChanged(isOffline: Boolean) {
        mainHandler.post { onOfflineCallback(isOffline) }
    }

    @JavascriptInterface
    fun onTitleChanged(title: String) {
        if (title.isNotBlank()) {
            mainHandler.post { onTitleCallback(title.trim()) }
        }
    }
}

/**
 * Owns and reuses WebView instances per stream ID (Twitch or YouTube) so rotating the device,
 * toggling chat, or entering focus/PiP mode never reloads streams or retriggers pre-roll ads.
 */
class TwitchWebViewPool(
    private val context: Context,
    private val isTvDevice: Boolean = false,
    private val onLoginRequested: () -> Unit = {},
    private val onAuthStateChanged: (Boolean) -> Unit = {}
) {
    private val playerViews = LinkedHashMap<String, WebView>()
    private val chatViews = LinkedHashMap<String, WebView>()
    private val chatSources = LinkedHashMap<String, Pair<StreamPlatform, String>>()
    private val mainHandler = Handler(Looper.getMainLooper())
    private var chatTransparentMode: Boolean = false

    init {
        WebView.setWebContentsDebuggingEnabled(true)
        CookieManager.getInstance().setAcceptCookie(true)
    }

    fun hasTwitchSession(): Boolean {
        val cookies = CookieManager.getInstance().getCookie("https://www.twitch.tv").orEmpty()
        return cookies.contains("auth-token=")
    }

    fun flushCookies() {
        try {
            CookieManager.getInstance().flush()
        } catch (_: Exception) {
        }
    }

    fun clearTwitchCookies(onCleared: () -> Unit) {
        val cm = CookieManager.getInstance()
        cm.removeAllCookies {
            cm.flush()
            mainHandler.post {
                onAuthStateChanged(false)
                reloadAllChats()
                onCleared()
            }
        }
    }

    fun getOrCreatePlayer(
        stream: StreamItem,
        onReady: () -> Unit,
        onOfflineChanged: (Boolean) -> Unit,
        onTitleChanged: (String) -> Unit
    ): WebView {
        val existing = playerViews[stream.id]
        if (existing != null) {
            detachFromParent(existing)
            ensureMatchParent(existing)
            return existing
        }

        val webView = createConfiguredWebView(
            isChat = false,
            useWidePlayerViewport = true,
            tag = "player:${stream.id}"
        )
        webView.addJavascriptInterface(
            TwitchPlayerBridge(onReady, onOfflineChanged, onTitleChanged),
            "AndroidBridge"
        )
        val html = TwitchHtmlBuilder.buildPlayerHtml(stream.platform, stream.sourceId, stream.isMuted)
        webView.loadDataWithBaseURL(
            TwitchHtmlBuilder.BASE_URL,
            html,
            "text/html",
            "UTF-8",
            null
        )
        playerViews[stream.id] = webView
        return webView
    }

    fun getOrCreateChat(stream: StreamItem): WebView {
        val existing = chatViews[stream.id]
        if (existing != null) {
            detachFromParent(existing)
            ensureMatchParent(existing)
            return existing
        }

        val webView = createConfiguredWebView(
            isChat = true,
            useWidePlayerViewport = false,
            tag = "chat:${stream.id}"
        )
        applyChatTransparencyToView(webView, chatTransparentMode)
        val chatUrl = TwitchHtmlBuilder.buildChatUrl(stream.platform, stream.sourceId)
        webView.loadUrl(chatUrl)
        chatViews[stream.id] = webView
        chatSources[stream.id] = stream.platform to stream.sourceId
        return webView
    }

    fun setChatTransparentMode(transparent: Boolean) {
        if (chatTransparentMode == transparent) return
        chatTransparentMode = transparent
        chatViews.values.forEach { webView ->
            applyChatTransparencyToView(webView, transparent)
        }
    }

    private fun applyChatTransparencyToView(webView: WebView, transparent: Boolean) {
        webView.setBackgroundColor(if (transparent) Color.TRANSPARENT else Color.parseColor("#0E0E10"))
        val js = if (transparent) {
            """
            (function() {
              var styleId = 'mt-overlay-chat-style';
              if (!document.getElementById(styleId)) {
                var style = document.createElement('style');
                style.id = styleId;
                style.textContent =
                  'html, body, #root, .chat-shell, .stream-chat, .chat-room, .chat-room__content, ' +
                  '.chat-list--default, .chat-list--other, .chat-scrollable-area__message-container, ' +
                  'yt-live-chat-app, yt-live-chat-renderer, #chat, #items, #item-list { ' +
                  '  background: transparent !important; background-color: transparent !important; ' +
                  '} ' +
                  ':root, .tw-root--theme-dark { ' +
                  '  --color-background-base: transparent !important; ' +
                  '  --color-background-body: transparent !important; ' +
                  '  --color-background-alt: transparent !important; ' +
                  '  --color-background-alt-2: transparent !important; ' +
                  '} ' +
                  '.mt-overlay-hide, .stream-chat-header, .chat-input, .channel-leaderboard, ' +
                  '.community-highlight-stack, yt-live-chat-header-renderer, ' +
                  'yt-live-chat-message-input-renderer, yt-live-chat-banner-manager, #ticker { ' +
                  '  display: none !important; ' +
                  '} ' +
                  '.mt-overlay-keep { ' +
                  '  background: transparent !important; background-color: transparent !important; ' +
                  '} ' +
                  '::-webkit-scrollbar { display: none !important; width: 0 !important; } ' +
                  '.chat-line__message, .chat-line__status, .text-fragment, .chat-author__display-name, ' +
                  '.chat-line__message-body, yt-live-chat-text-message-renderer, ' +
                  'yt-live-chat-text-message-renderer #message, yt-live-chat-text-message-renderer #author-name { ' +
                  '  font-size: 11.5px !important; line-height: 1.3 !important; ' +
                  '  text-shadow: 0 1px 3px rgba(0, 0, 0, 0.98), 0 0 4px rgba(0, 0, 0, 0.92), 1px 0 2px rgba(0, 0, 0, 0.9) !important; ' +
                  '} ' +
                  '.chat-line__message img.chat-image, .chat-badge, .chat-line__message--badges img { ' +
                  '  max-height: 16px !important; width: auto !important; ' +
                  '} ' +
                  '.chat-line__message { padding: 1px 6px !important; }';
                (document.head || document.documentElement).appendChild(style);
              }

              function isolateChatFeed() {
                var logEl = document.querySelector('[role="log"], .chat-scrollable-area__message-container, yt-live-chat-item-list-renderer #items');
                if (!logEl) return;
                // Clear previous marks first so newly promoted nodes are re-evaluated cleanly
                var prevHidden = document.querySelectorAll('.mt-overlay-hide');
                for (var h = 0; h < prevHidden.length; h++) {
                  prevHidden[h].classList.remove('mt-overlay-hide');
                }
                var node = logEl;
                while (node && node !== document.body && node.parentElement) {
                  var parent = node.parentElement;
                  node.classList.add('mt-overlay-keep');
                  var children = parent.children;
                  for (var i = 0; i < children.length; i++) {
                    var child = children[i];
                    if (child !== node && child.tagName !== 'SCRIPT' && child.tagName !== 'STYLE') {
                      child.classList.add('mt-overlay-hide');
                    }
                  }
                  node = parent;
                }
              }

              isolateChatFeed();

              if (!window.__mtOverlayObserver && document.body) {
                var scheduled = false;
                window.__mtOverlayObserver = new MutationObserver(function() {
                  if (scheduled) return;
                  scheduled = true;
                  requestAnimationFrame(function() {
                    scheduled = false;
                    isolateChatFeed();
                  });
                });
                window.__mtOverlayObserver.observe(document.body, { childList: true, subtree: true });
              }
            })();
            """.trimIndent()
        } else {
            """
            (function() {
              if (window.__mtOverlayObserver) {
                window.__mtOverlayObserver.disconnect();
                window.__mtOverlayObserver = null;
              }
              var el = document.getElementById('mt-overlay-chat-style');
              if (el && el.parentNode) el.parentNode.removeChild(el);
              var hidden = document.querySelectorAll('.mt-overlay-hide');
              for (var i = 0; i < hidden.length; i++) hidden[i].classList.remove('mt-overlay-hide');
              var kept = document.querySelectorAll('.mt-overlay-keep');
              for (var j = 0; j < kept.length; j++) kept[j].classList.remove('mt-overlay-keep');
            })();
            """.trimIndent()
        }
        webView.evaluateJavascript(js, null)
    }

    fun reloadAllChats() {
        chatViews.forEach { (id, webView) ->
            val source = chatSources[id] ?: return@forEach
            webView.loadUrl(TwitchHtmlBuilder.buildChatUrl(source.first, source.second))
        }
    }

    fun setMuted(streamId: String, muted: Boolean) {
        playerViews[streamId]?.evaluateJavascript("window.mtSetMuted($muted);", null)
    }

    fun setQualityMode(streamId: String, mode: String) {
        playerViews[streamId]?.evaluateJavascript("window.mtSetQualityMode('$mode');", null)
    }

    fun playChannel(streamId: String) {
        playerViews[streamId]?.let { webView ->
            webView.onResume()
            webView.evaluateJavascript("window.mtPlay();", null)
        }
    }

    fun ensurePlaying(streamId: String, muted: Boolean) {
        playerViews[streamId]?.let { webView ->
            webView.onResume()
            webView.resumeTimers()
            webView.evaluateJavascript("window.mtEnsurePlaying($muted);", null)
        }
    }

    fun pauseChannel(streamId: String) {
        playerViews[streamId]?.let { webView ->
            webView.evaluateJavascript("window.mtPause();", null)
            webView.onPause()
        }
    }

    fun pauseAllExcept(activeStreamId: String) {
        playerViews.forEach { (id, webView) ->
            if (id != activeStreamId) {
                webView.evaluateJavascript("window.mtPause(); window.mtSetMuted(true);", null)
                webView.onPause()
            }
        }
    }

    fun reloadPlayer(stream: StreamItem) {
        val webView = playerViews[stream.id] ?: return
        val html = TwitchHtmlBuilder.buildPlayerHtml(stream.platform, stream.sourceId, stream.isMuted)
        webView.loadDataWithBaseURL(
            TwitchHtmlBuilder.BASE_URL,
            html,
            "text/html",
            "UTF-8",
            null
        )
    }

    fun retainOnly(activeStreamIds: Set<String>) {
        val stalePlayers = playerViews.keys.filter { it !in activeStreamIds }
        for (id in stalePlayers) {
            playerViews.remove(id)?.let(::destroyWebView)
        }
        val staleChats = chatViews.keys.filter { it !in activeStreamIds }
        for (id in staleChats) {
            chatViews.remove(id)?.let(::destroyWebView)
            chatSources.remove(id)
        }
    }

    fun pausePlayersOnly() {
        playerViews.values.forEach { webView ->
            webView.evaluateJavascript("window.mtPause(); window.mtSetMuted(true);", null)
            webView.onPause()
        }
    }

    fun pauseAll() {
        playerViews.values.forEach { webView ->
            webView.evaluateJavascript("window.mtPause();", null)
            webView.onPause()
        }
        chatViews.values.forEach { it.onPause() }
        flushCookies()
    }

    fun resumeAll() {
        playerViews.values.forEach { webView ->
            webView.onResume()
            webView.evaluateJavascript("window.mtPlay();", null)
        }
        chatViews.values.forEach { it.onResume() }
    }

    fun muteAllForFocusLoss() {
        playerViews.values.forEach { webView ->
            webView.evaluateJavascript("window.mtSetMuted(true);", null)
        }
    }

    fun destroyAll() {
        flushCookies()
        playerViews.values.forEach(::destroyWebView)
        playerViews.clear()
        chatViews.values.forEach(::destroyWebView)
        chatViews.clear()
        chatSources.clear()
    }

    fun detachFromParent(view: View) {
        (view.parent as? ViewGroup)?.removeView(view)
    }

    private fun ensureMatchParent(webView: WebView) {
        webView.layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun createConfiguredWebView(
        isChat: Boolean,
        useWidePlayerViewport: Boolean,
        tag: String
    ): WebView {
        return WebView(context).apply {
            ensureMatchParent(this)
            setBackgroundColor(Color.parseColor("#0E0E10"))
            // Keep sibling player WebViews at equal high priority so Android/Chromium
            // does not throttle non-focused tiles during multi-stream playback.
            if (!isChat && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT, false)
            }
            if (!isChat && isTvDevice) {
                // On Google TV all controls come from the phone remote / D-pad handler;
                // preventing any single WebView from grabbing View focus keeps all tiles equal.
                isFocusable = false
                isFocusableInTouchMode = false
            } else {
                isFocusable = true
                isFocusableInTouchMode = true
            }

            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                mediaPlaybackRequiresUserGesture = false
                loadsImagesAutomatically = true
                mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                useWideViewPort = useWidePlayerViewport
                loadWithOverviewMode = useWidePlayerViewport
                builtInZoomControls = false
                displayZoomControls = false
                setSupportMultipleWindows(true)
                javaScriptCanOpenWindowsAutomatically = true
            }

            val cookieManager = CookieManager.getInstance()
            cookieManager.setAcceptCookie(true)
            cookieManager.setAcceptThirdPartyCookies(this, true)

            webChromeClient = object : WebChromeClient() {
                override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean {
                    if (consoleMessage != null) {
                        Log.d(
                            TAG,
                            "[$tag] ${consoleMessage.messageLevel()}: ${consoleMessage.message()}"
                        )
                    }
                    return super.onConsoleMessage(consoleMessage)
                }

                override fun onCreateWindow(
                    view: WebView?,
                    isDialog: Boolean,
                    isUserGesture: Boolean,
                    resultMsg: Message?
                ): Boolean {
                    if (!isChat) {
                        // Capture target="_blank" links from embedded players (e.g. "Watch on Twitch"
                        // or "Watch on YouTube") and hand them off to the native app / browser.
                        val tempWebView = WebView(context).apply {
                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(
                                    v: WebView?,
                                    req: WebResourceRequest?
                                ): Boolean {
                                    req?.url?.let(::openExternalUri)
                                    v?.destroy()
                                    return true
                                }
                            }
                        }
                        val transport = resultMsg?.obj as? WebView.WebViewTransport
                        transport?.webView = tempWebView
                        resultMsg?.sendToTarget()
                        return true
                    }

                    if (tag.startsWith("chat:twitch:")) {
                        val hit = view?.hitTestResult?.extra.orEmpty()
                        if (!hasTwitchSession() ||
                            hit.contains("login", ignoreCase = true) ||
                            hit.contains("passport.twitch.tv", ignoreCase = true) ||
                            hit.isEmpty()
                        ) {
                            mainHandler.post { onLoginRequested() }
                        }
                    }
                    return false
                }
            }

            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(
                    view: WebView?,
                    request: WebResourceRequest?
                ): Boolean {
                    val uri = request?.url ?: return false
                    val scheme = uri.scheme?.lowercase().orEmpty()
                    val host = uri.host?.lowercase().orEmpty()
                    val path = uri.path?.lowercase().orEmpty()

                    if (!isChat) {
                        // Let embed frames load normally; hand off full Twitch/YouTube page clicks
                        // (such as "Watch on Twitch" or "Watch on YouTube") to the native app / browser.
                        val isEmbedHost = host == "player.twitch.tv" ||
                            host == "embed.twitch.tv" ||
                            host == TwitchHtmlBuilder.PARENT_DOMAIN ||
                            (host.contains("youtube") && path.startsWith("/embed"))
                        if (!isEmbedHost && (scheme == "http" || scheme == "https" || scheme == "twitch" || scheme == "vnd.youtube")) {
                            openExternalUri(uri)
                            return true
                        }
                        return false
                    }

                    if (scheme != "http" && scheme != "https") {
                        return true
                    }
                    if (host.endsWith("twitch.tv") &&
                        (path.startsWith("/login") || path.startsWith("/signup"))
                    ) {
                        mainHandler.post { onLoginRequested() }
                        return true
                    }
                    return false
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    super.onPageFinished(view, url)
                    if (isChat) {
                        if (view != null && chatTransparentMode) {
                            applyChatTransparencyToView(view, true)
                        }
                        flushCookies()
                        val loggedIn = hasTwitchSession()
                        mainHandler.post { onAuthStateChanged(loggedIn) }
                    }
                }

                override fun onReceivedError(
                    view: WebView?,
                    request: WebResourceRequest?,
                    error: WebResourceError?
                ) {
                    super.onReceivedError(view, request, error)
                    if (request?.isForMainFrame == true) {
                        Log.e(TAG, "[$tag] WebView error: ${error?.errorCode} ${error?.description}")
                    }
                }
            }
        }
    }

    private fun openExternalUri(uri: Uri) {
        try {
            val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (e: Exception) {
            Log.w(TAG, "Unable to open external URI: $uri", e)
        }
    }

    private fun destroyWebView(webView: WebView) {
        detachFromParent(webView)
        webView.stopLoading()
        webView.loadUrl("about:blank")
        webView.clearHistory()
        webView.removeAllViews()
        webView.destroy()
    }

    companion object {
        private const val TAG = "MultiTwitchWebView"
    }
}
