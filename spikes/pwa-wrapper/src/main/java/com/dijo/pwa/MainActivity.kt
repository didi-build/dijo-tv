package com.dijo.pwa

import android.annotation.SuppressLint
import android.graphics.Color
import android.os.Bundle
import android.os.Message
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.addCallback
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import java.io.ByteArrayInputStream

/**
 * Spike: one PWA as one Google TV app.
 *
 * Layers (see docs/spikes/005-pwa-tv-wrapper.md):
 *  A. No new windows: pop-ups are refused.
 *  B. Domain allowlist: the top page can only navigate within the PWA's own domains.
 *  C. Ad blocklist: requests to listed ad/tracker hosts are answered with an empty response.
 *  Plus: injected Tab-based D-pad navigation (assets/tvnav.js), fullscreen video, Back handling.
 */
class MainActivity : ComponentActivity() {

    private lateinit var root: FrameLayout
    private lateinit var webView: WebView
    private var fullscreenView: View? = null
    private var fullscreenCallback: WebChromeClient.CustomViewCallback? = null

    private val policy by lazy { HostPolicy(BuildConfig.ALLOWED_HOSTS.split(',')) }
    private val blocklist by lazy { if (BuildConfig.BLOCK_ADS) Blocklist.load(assets) else Blocklist.EMPTY }
    private val navScript by lazy { assets.open("tvnav.js").bufferedReader().use { it.readText() } }

    /** Redirects during the very first load may move to a new domain (the site changed domain). */
    private var initialLoadDone = false
    private var lastToastAt = 0L

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        root = FrameLayout(this).apply { setBackgroundColor(Color.BLACK) }
        webView = WebView(this)
        root.addView(webView, ViewGroup.LayoutParams(MATCH, MATCH))
        setContentView(root)

        blocklist // load before the first request

        with(webView.settings) {
            javaScriptEnabled = true
            domStorageEnabled = true
            mediaPlaybackRequiresUserGesture = false
            setSupportMultipleWindows(true) // so window.open reaches onCreateWindow, where it is refused
            javaScriptCanOpenWindowsAutomatically = false
            // Some sites refuse in-app browsers that announce themselves with "; wv".
            userAgentString = userAgentString.replace("; wv)", ")")
        }
        CookieManager.getInstance().setAcceptThirdPartyCookies(webView, true)

        if (WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
            WebViewCompat.addDocumentStartJavaScript(webView, navScript, setOf("*"))
        }

        webView.webViewClient = Client()
        webView.webChromeClient = Chrome()
        onBackPressedDispatcher.addCallback(this) { handleBack() }

        if (savedInstanceState == null) webView.loadUrl(BuildConfig.START_URL)
        webView.requestFocus()
    }

    override fun onPause() {
        super.onPause()
        CookieManager.getInstance().flush()
    }

    override fun onDestroy() {
        webView.destroy()
        super.onDestroy()
    }

    /** Back: leave fullscreen, then leave a focused player iframe, then page history, then exit. */
    private fun handleBack() {
        if (fullscreenView != null) {
            fullscreenCallback?.onCustomViewHidden()
            return
        }
        webView.evaluateJavascript("window.__dijoTvBack ? window.__dijoTvBack() : false") { handled ->
            when {
                handled == "true" -> Unit
                webView.canGoBack() -> webView.goBack()
                else -> finish()
            }
        }
    }

    private fun notice(text: String) {
        val now = System.currentTimeMillis()
        if (now - lastToastAt < 3000) return
        lastToastAt = now
        Toast.makeText(this, text, Toast.LENGTH_SHORT).show()
    }

    private inner class Client : WebViewClient() {

        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
            if (!request.isForMainFrame) return false
            val uri = request.url
            if (uri.scheme != "http" && uri.scheme != "https") {
                notice("Blocked: ${uri.scheme} link")
                return true
            }
            val host = uri.host ?: return true
            if (policy.allows(host)) return false
            if (request.isRedirect && !initialLoadDone) {
                policy.allowAtRuntime(host) // the site moved; follow it like a bookmark would
                return false
            }
            notice("Blocked: $host")
            return true
        }

        override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
            val host = request.url.host ?: return null
            if (request.isForMainFrame || policy.allows(host) || !blocklist.blocks(host)) return null
            return WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))
        }

        override fun onPageFinished(view: WebView, url: String?) {
            initialLoadDone = true
            if (!WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
                view.evaluateJavascript(navScript, null) // fallback for old WebViews; the script is idempotent
            }
        }
    }

    private inner class Chrome : WebChromeClient() {

        override fun onCreateWindow(view: WebView, isDialog: Boolean, isUserGesture: Boolean, resultMsg: Message?): Boolean {
            notice("Pop-up blocked")
            return false
        }

        override fun onShowCustomView(view: View, callback: CustomViewCallback) {
            if (fullscreenView != null) {
                callback.onCustomViewHidden()
                return
            }
            fullscreenView = view
            fullscreenCallback = callback
            root.addView(view, ViewGroup.LayoutParams(MATCH, MATCH))
            webView.visibility = View.GONE
            view.requestFocus()
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }

        override fun onHideCustomView() {
            fullscreenView?.let { root.removeView(it) }
            fullscreenView = null
            fullscreenCallback = null
            webView.visibility = View.VISIBLE
            webView.requestFocus()
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    private companion object {
        const val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
    }
}

/** Layer B: which hosts the top page may navigate to. A host matches itself and its subdomains. */
class HostPolicy(initial: List<String>) {
    private val hosts = initial.map { it.trim().lowercase().removePrefix("www.") }.filter { it.isNotEmpty() }.toMutableSet()

    fun allows(host: String): Boolean {
        val h = host.lowercase().removePrefix("www.")
        return hosts.any { h == it || h.endsWith(".$it") }
    }

    fun allowAtRuntime(host: String) {
        hosts += host.lowercase().removePrefix("www.")
    }
}

/** Layer C: a host is blocked if it, or any parent domain, is on the list. */
class Blocklist private constructor(private val hosts: Set<String>) {
    fun blocks(host: String): Boolean {
        var h = host.lowercase()
        while (true) {
            if (h in hosts) return true
            val dot = h.indexOf('.')
            if (dot < 0 || dot == h.lastIndexOf('.')) return false
            h = h.substring(dot + 1)
        }
    }

    companion object {
        val EMPTY = Blocklist(emptySet())

        fun load(assets: android.content.res.AssetManager): Blocklist = runCatching {
            assets.open("blocklist.txt").bufferedReader().useLines { lines ->
                Blocklist(lines.map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }.toHashSet())
            }
        }.getOrDefault(EMPTY)
    }
}
