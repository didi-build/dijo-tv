package com.dijo.spike.hybrid

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.graphics.Color
import android.os.Bundle
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.addCallback
import androidx.webkit.WebViewAssetLoader
import com.dijo.spike.kit.AppRepo
import com.dijo.spike.kit.SpikeMetrics
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.concurrent.ConcurrentHashMap

/**
 * Prototype H: a thin native shell hosting a WebView. The UI is a web page bundled in the APK
 * and served locally (no network on the render path). App cards are rendered natively and
 * served to the page as PNGs under /icon/<package>.png.
 */
class MainActivity : ComponentActivity() {
    private lateinit var metrics: SpikeMetrics
    private lateinit var repo: AppRepo
    private lateinit var web: WebView
    private val iconCache = ConcurrentHashMap<String, ByteArray>()

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        metrics = SpikeMetrics(this, "H · hybrid (WebView)")
        metrics.onCreate()
        repo = AppRepo(this)

        val loader = WebViewAssetLoader.Builder()
            .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(this))
            .addPathHandler("/icon/") { path -> iconResponse(path.removeSuffix(".png")) }
            .build()

        web = WebView(this).apply {
            setBackgroundColor(Color.BLACK)
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            isFocusable = true
            isFocusableInTouchMode = true
            webViewClient = object : WebViewClient() {
                override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? =
                    loader.shouldInterceptRequest(request.url)
            }
            addJavascriptInterface(Bridge(), "Bridge")
        }
        setContentView(web)
        metrics.attach()
        web.loadUrl("https://appassets.androidplatform.net/assets/web/index.html")
        web.requestFocus()

        // A launcher has nowhere to go "back" to.
        onBackPressedDispatcher.addCallback(this) { }
    }

    override fun onRestart() { super.onRestart(); metrics.onRestart() }
    override fun onResume() { super.onResume(); metrics.onResume(); web.requestFocus() }
    override fun onPause() { metrics.onPause(); super.onPause() }

    private fun iconResponse(pkg: String): WebResourceResponse {
        val bytes = iconCache.getOrPut(pkg) {
            val out = ByteArrayOutputStream()
            repo.card(pkg).compress(Bitmap.CompressFormat.PNG, 100, out)
            out.toByteArray()
        }
        return WebResourceResponse("image/png", null, ByteArrayInputStream(bytes))
    }

    inner class Bridge {
        @JavascriptInterface
        fun apps(): String {
            val arr = JSONArray()
            repo.list().forEach { arr.put(JSONObject().put("pkg", it.pkg).put("label", it.label)) }
            return arr.toString()
        }

        @JavascriptInterface
        fun launch(pkg: String) {
            runOnUiThread { repo.launchIntent(pkg)?.let { startActivity(it) } }
        }

        @JavascriptInterface
        fun ready() {
            runOnUiThread { metrics.contentReady() }
        }
    }
}
