package com.feynjf.daxia

import android.app.Activity
import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.os.Bundle
import android.view.View
import android.view.WindowManager
import com.feynjf.daxia.ui.GameView
import com.feynjf.daxia.ui.Host

/**
 * Aplikasi native: seluruh dunia, mob, peta, dan menu digambar langsung dengan Canvas (tanpa WebView).
 * Game web lama masih tersedia sebagai "Mode Klasik" lewat [ClassicActivity].
 */
class MainActivity : Activity(), Host {
    private lateinit var saves: SaveStore
    private lateinit var updater: UpdateManager
    private lateinit var view: GameView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        saves = SaveStore(this)
        updater = UpdateManager(this, BuildConfig.UPDATE_REPO, BuildConfig.VERSION_CODE) { json -> runOnUiThread { if (::view.isInitialized) view.onUpdate(json) } }
        view = GameView(this, this)
        setContentView(view)
        goImmersive()
    }

    @Suppress("DEPRECATION")
    private fun goImmersive() {
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
            View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) { super.onWindowFocusChanged(hasFocus); if (hasFocus) goImmersive() }

    override fun onResume() {
        super.onResume()
        view.onResumeGame()
        // Pemain baru memberi izin "install dari sumber ini" -> lanjutkan pemasangan.
        if (updater.hasPendingInstall()) updater.install()
    }

    override fun onPause() { view.onPauseGame(); super.onPause() }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() { view.onBack() }

    override fun onDestroy() { view.release(); super.onDestroy() }

    // ---- Host ----
    override fun launchClassic() { startActivity(Intent(this, ClassicActivity::class.java)) }
    override fun quit() { finishAffinity() }
    override fun readSave(key: String): String? = saves.read(key)
    override fun writeSave(key: String, v: String) { saves.write(key, v) }
    override fun deleteSave(key: String) { saves.remove(key) }
    override fun versionName(): String = BuildConfig.VERSION_NAME
    override fun versionCode(): Int = BuildConfig.VERSION_CODE
    override fun checkUpdate() { updater.check() }
    override fun startUpdate() { updater.download() }
    override fun cancelUpdate() { updater.cancel() }
    override fun prefs(): SharedPreferences = getSharedPreferences("daxia_prefs", Context.MODE_PRIVATE)
    override fun isLowRam(): Boolean {
        val am = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        return am.isLowRamDevice || am.memoryClass < 160
    }
}
