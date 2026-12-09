package com.feynjf.daxia

import android.annotation.SuppressLint
import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.webkit.WebViewAssetLoader
import org.json.JSONObject

/** Mode Klasik: game web lama (Cerita Desa) yang dijalankan offline di WebView. Dibuka dari layar judul native. */
class ClassicActivity : Activity() {

    lateinit var saves: SaveStore
    lateinit var updater: UpdateManager
    private lateinit var web: WebView

    @SuppressLint("SetJavaScriptEnabled", "JavascriptInterface")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        saves = SaveStore(this)
        updater = UpdateManager(this, BuildConfig.UPDATE_REPO, BuildConfig.VERSION_CODE) { json -> pushToGame(json) }

        web = WebView(this).apply {
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            setBackgroundColor(Color.parseColor("#0B0820"))
            overScrollMode = View.OVER_SCROLL_NEVER
            isVerticalScrollBarEnabled = false
            isHorizontalScrollBarEnabled = false
        }
        with(web.settings) {
            javaScriptEnabled = true
            domStorageEnabled = true
            mediaPlaybackRequiresUserGesture = false
            allowFileAccess = false
            allowContentAccess = false
            cacheMode = WebSettings.LOAD_NO_CACHE
            textZoom = 100
            setSupportZoom(false)
        }

        // Domain "localhost" + https = origin yang sama dengan versi lama, jadi localStorage lama ikut terbaca.
        val loader = WebViewAssetLoader.Builder()
            .setDomain("localhost")
            .addPathHandler("/", WebViewAssetLoader.AssetsPathHandler(this))
            .build()
        web.webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? =
                loader.shouldInterceptRequest(request.url)

            override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
                // Hindari crash saat proses render WebView dimatikan sistem (RAM rendah): muat ulang game.
                view.loadUrl(START_URL)
                return true
            }
        }
        web.addJavascriptInterface(GameBridge(this), "DaxiaNative")
        setContentView(web)
        goImmersive()
        if (savedInstanceState == null) web.loadUrl(START_URL) else web.restoreState(savedInstanceState)
    }

    /** Kirim kabar (progres unduhan, hasil cek update) ke game. */
    private fun pushToGame(json: JSONObject) {
        val js = "window.__daxiaUpdate&&window.__daxiaUpdate(${json})"
        runOnUiThread { if (::web.isInitialized) web.evaluateJavascript(js, null) }
    }

    private fun goImmersive() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val c = WindowInsetsControllerCompat(window, window.decorView)
        c.hide(WindowInsetsCompat.Type.systemBars())
        c.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) goImmersive()
    }

    override fun onResume() {
        super.onResume()
        web.onResume()
        web.resumeTimers()
        // Pemain baru memberi izin "install dari sumber ini" -> lanjutkan pemasangan.
        if (updater.hasPendingInstall()) updater.install()
    }

    override fun onPause() {
        // Simpan progres game sebelum app ke background.
        web.evaluateJavascript("window.__daxiaSave&&window.__daxiaSave()", null)
        web.onPause()
        super.onPause()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        web.saveState(outState)
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        // Kembali ke layar judul native; progres Mode Klasik sudah disimpan di onPause.
        finish()
    }

    override fun onDestroy() {
        web.destroy()
        super.onDestroy()
    }

    companion object {
        const val START_URL = "https://localhost/www/index.html"
    }
}
