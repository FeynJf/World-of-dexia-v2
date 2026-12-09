package com.feynjf.daxia

import android.webkit.JavascriptInterface

/** Jembatan JavaScript -> Kotlin. Di game dipanggil lewat objek global `DaxiaNative`. */
class GameBridge(private val host: ClassicActivity) {

    @JavascriptInterface fun versionName(): String = BuildConfig.VERSION_NAME
    @JavascriptInterface fun versionCode(): Int = BuildConfig.VERSION_CODE

    // ---- Penyimpanan data akun (cadangan di luar WebView) ----
    @JavascriptInterface fun saveData(key: String, value: String): Boolean = host.saves.write(key, value)
    @JavascriptInterface fun loadData(key: String): String? = host.saves.read(key)
    @JavascriptInterface fun removeData(key: String) = host.saves.remove(key)
    @JavascriptInterface fun wipeData() = host.saves.wipe()

    // ---- Pembaruan dalam game ----
    @JavascriptInterface fun checkUpdate() = host.updater.check()
    @JavascriptInterface fun startUpdate() = host.updater.download()
    @JavascriptInterface fun cancelUpdate() = host.updater.cancel()

    // ---- Info perangkat untuk optimalisasi grafis ----
    @JavascriptInterface fun deviceInfo(): String {
        val am = host.getSystemService(android.content.Context.ACTIVITY_SERVICE) as android.app.ActivityManager
        val mi = android.app.ActivityManager.MemoryInfo()
        am.getMemoryInfo(mi)
        return "{\"ramMB\":${mi.totalMem / (1024 * 1024)},\"low\":${am.isLowRamDevice},\"cores\":${Runtime.getRuntime().availableProcessors()},\"sdk\":${android.os.Build.VERSION.SDK_INT}}"
    }
}
