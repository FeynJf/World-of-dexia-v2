package com.feynjf.daxia

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * Pembaruan dari dalam game lewat GitHub Releases.
 * Alur: cek rilis terbaru -> bandingkan versionCode -> unduh APK dengan progres -> buka installer Android.
 */
class UpdateManager(
    private val activity: Activity,
    private val repo: String,
    private val currentCode: Int,
    private val emit: (JSONObject) -> Unit,
) {
    @Volatile private var cancelled = false
    @Volatile private var busy = false
    private var pendingApk: File? = null
    private var latestUrl: String? = null
    private var latestSize: Long = 0

    fun check() {
        if (busy) return
        busy = true
        Thread {
            try {
                val conn = open("https://api.github.com/repos/$repo/releases/latest")
                conn.setRequestProperty("Accept", "application/vnd.github+json")
                if (conn.responseCode == 404) {
                    emit(msg("uptodate").put("info", "Belum ada rilis di GitHub"))
                    return@Thread
                }
                if (conn.responseCode !in 200..299) {
                    emit(msg("error").put("info", "Server GitHub menjawab ${conn.responseCode}"))
                    return@Thread
                }
                val json = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
                val assets = json.optJSONArray("assets")
                var apkUrl: String? = null
                var apkName = ""
                var apkSize = 0L
                if (assets != null) {
                    for (i in 0 until assets.length()) {
                        val a = assets.getJSONObject(i)
                        val n = a.optString("name")
                        if (n.endsWith(".apk", true) && (apkUrl == null || n.contains("release", true))) {
                            apkUrl = a.optString("browser_download_url")
                            apkName = n
                            apkSize = a.optLong("size")
                        }
                    }
                }
                if (apkUrl == null) {
                    emit(msg("uptodate").put("info", "Rilis terbaru belum memiliki file APK"))
                    return@Thread
                }
                // Nama file: WorldOfDaxia-v3.4.12-c3412.apk  -> versionCode 3412
                val code = Regex("-c(\\d+)\\.apk$", RegexOption.IGNORE_CASE).find(apkName)?.groupValues?.get(1)?.toIntOrNull() ?: 0
                val tag = json.optString("tag_name")
                if (code > currentCode) {
                    latestUrl = apkUrl
                    latestSize = apkSize
                    emit(
                        msg("available").put("version", tag).put("code", code).put("size", apkSize)
                            .put("notes", json.optString("body").take(600))
                    )
                } else {
                    emit(msg("uptodate").put("version", tag))
                }
            } catch (e: Exception) {
                emit(msg("error").put("info", "Tidak bisa terhubung ke internet"))
            } finally {
                busy = false
            }
        }.start()
    }

    fun download() {
        val url = latestUrl ?: run { emit(msg("error").put("info", "Cek pembaruan dulu")); return }
        if (busy) return
        busy = true
        cancelled = false
        Thread {
            try {
                val dir = File(activity.cacheDir, "updates").apply { mkdirs() }
                dir.listFiles()?.forEach { it.delete() }
                val out = File(dir, "WorldOfDaxia-update.apk")
                val conn = open(url)
                val total = conn.contentLengthLong.takeIf { it > 0 } ?: latestSize
                var done = 0L
                var lastPct = -1
                conn.inputStream.use { input ->
                    out.outputStream().use { os ->
                        val buf = ByteArray(32 * 1024)
                        while (true) {
                            if (cancelled) { out.delete(); emit(msg("cancelled")); return@Thread }
                            val n = input.read(buf)
                            if (n < 0) break
                            os.write(buf, 0, n)
                            done += n
                            val pct = if (total > 0) (done * 100 / total).toInt() else 0
                            if (pct != lastPct) { lastPct = pct; emit(msg("progress").put("pct", pct).put("done", done).put("total", total)) }
                        }
                    }
                }
                if (total > 0 && done < total) { out.delete(); emit(msg("error").put("info", "Unduhan terputus, coba lagi")); return@Thread }
                pendingApk = out
                emit(msg("downloaded"))
                activity.runOnUiThread { install() }
            } catch (e: Exception) {
                emit(msg("error").put("info", "Unduhan gagal, periksa internet"))
            } finally {
                busy = false
            }
        }.start()
    }

    fun cancel() { cancelled = true }

    /** Dipanggil juga saat Activity kembali aktif (setelah pemain memberi izin "install aplikasi tidak dikenal"). */
    fun install() {
        val apk = pendingApk ?: return
        if (!apk.exists()) { pendingApk = null; return }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !activity.packageManager.canRequestPackageInstalls()) {
            emit(msg("needpermission"))
            val i = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${activity.packageName}"))
            activity.startActivity(i)
            return
        }
        val uri = FileProvider.getUriForFile(activity, "${activity.packageName}.fileprovider", apk)
        val i = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        pendingApk = null
        emit(msg("installing"))
        activity.startActivity(i)
    }

    fun hasPendingInstall() = pendingApk != null

    private fun open(url: String): HttpURLConnection {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 15000
        c.readTimeout = 30000
        c.instanceFollowRedirects = true
        c.setRequestProperty("User-Agent", "WorldOfDaxia-Updater")
        return c
    }

    private fun msg(state: String) = JSONObject().put("state", state)
}
