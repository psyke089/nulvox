package app.nulvox

import android.annotation.SuppressLint
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Base64
import android.webkit.JavascriptInterface
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import java.nio.ByteBuffer
import java.nio.ByteOrder

private const val ORIGIN = "https://nulvox.invalid/"

// A disposable, headless WebView hosts only the packaged Open Cascade module.
// The bridge has no file or navigation methods. All geometry arrives on the
// WebView bridge thread and only the completed model crosses to the UI.
@SuppressLint("SetJavaScriptEnabled")
internal class StepImporter(
    context: Context,
    @Volatile private var data: StepData?,
    private val complete: (Model?, Boolean) -> Unit
) : WebViewClient() {
    private val main = Handler(Looper.getMainLooper())
    private var web: WebView? = WebView(context)
    private val timeout = Runnable { done(null, false) }
    private val assets = context.assets

    fun start() {
        val view = requireNotNull(web)
        view.settings.apply {
            allowFileAccess = false
            allowContentAccess = false
            cacheMode = WebSettings.LOAD_NO_CACHE
            javaScriptEnabled = true
        }
        view.webViewClient = this
        view.addJavascriptInterface(Sink(), "Nulvox")
        main.postDelayed(timeout, 120_000L)
        view.loadUrl(ORIGIN + "index.html")
    }

    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest) = true

    override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse {
        val url = request.url.toString()
        val type = when (url) {
            ORIGIN + "index.html" -> "text/html"
            ORIGIN + "occt-import-js.js", ORIGIN + "import.js" -> "application/javascript"
            ORIGIN + "occt-import-js.wasm" -> "application/wasm"
            ORIGIN + "input" -> "application/octet-stream"
            else -> return WebResourceResponse("text/plain", "utf-8", null)
        }
        val stream = if (url == ORIGIN + "input") data?.bytes?.inputStream()
            else assets.open("step/" + request.url.lastPathSegment)
        return WebResourceResponse(type, null, 200, "OK", mapOf("Cache-Control" to "no-store"), stream)
    }

    override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
        done(null, false)
        return true
    }

    private inner class Sink {
        private val mesh = MeshBuilder()
        private var failed = false
        private var limit = false

        @JavascriptInterface fun part(name: String) {
            if (!failed) try {
                mesh.start(name)
            } catch (_: ModelLimit) {
                failed = true
                limit = true
            }
        }

        @JavascriptInterface fun triangles(encoded: String): Boolean {
            if (failed) return false
            try {
                val bytes = ByteBuffer.wrap(Base64.decode(encoded, Base64.NO_WRAP)).order(ByteOrder.LITTLE_ENDIAN)
                val p = FloatArray(9)
                while (bytes.hasRemaining()) {
                    for (i in 0..8) p[i] = bytes.float
                    val rgb = bytes.int
                    mesh.triangle(p, if (rgb == -1) DEFAULT_COLOR else rgb)
                }
                return true
            } catch (e: Exception) {
                limit = e is ModelLimit
            } catch (_: OutOfMemoryError) {
                limit = true
            }
            failed = true
            return false
        }

        @JavascriptInterface fun finish(success: Boolean) {
            val result = if (success && !failed) runCatching { mesh.build() }.getOrNull() else null
            main.post { done(result, limit) }
        }
    }

    private fun done(model: Model?, limit: Boolean) {
        if (web == null) return
        close()
        complete(model, limit)
    }

    fun close() {
        main.removeCallbacks(timeout)
        data = null
        web?.destroy()
        web = null
    }
}
