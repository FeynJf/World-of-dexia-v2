package com.feynjf.daxia

import android.content.Context
import java.io.File

/**
 * Penyimpanan data game di memori internal aplikasi (filesDir/save).
 * - Tulis atomik (file sementara lalu rename) + cadangan .bak, jadi data tidak rusak saat app ditutup paksa.
 * - Bertahan saat aplikasi di-update (selama tanda tangan APK sama) dan ikut Android Auto Backup.
 */
class SaveStore(context: Context) {
    private val dir = File(context.filesDir, "save").apply { mkdirs() }

    private fun fileFor(key: String): File =
        File(dir, key.replace(Regex("[^A-Za-z0-9_.-]"), "_") + ".json")

    @Synchronized
    fun write(key: String, value: String): Boolean = try {
        val f = fileFor(key)
        val tmp = File(dir, f.name + ".tmp")
        val bak = File(dir, f.name + ".bak")
        tmp.writeText(value, Charsets.UTF_8)
        if (f.exists()) f.copyTo(bak, overwrite = true)
        if (!tmp.renameTo(f)) {
            f.delete()
            tmp.renameTo(f)
        }
        true
    } catch (e: Exception) {
        false
    }

    @Synchronized
    fun read(key: String): String? {
        val f = fileFor(key)
        val bak = File(dir, f.name + ".bak")
        return try {
            when {
                f.exists() && f.length() > 0 -> f.readText(Charsets.UTF_8)
                bak.exists() && bak.length() > 0 -> bak.readText(Charsets.UTF_8)
                else -> null
            }
        } catch (e: Exception) {
            try { if (bak.exists()) bak.readText(Charsets.UTF_8) else null } catch (e2: Exception) { null }
        }
    }

    @Synchronized
    fun remove(key: String) {
        val f = fileFor(key)
        f.delete(); File(dir, f.name + ".bak").delete(); File(dir, f.name + ".tmp").delete()
    }

    @Synchronized
    fun wipe() {
        dir.listFiles()?.forEach { it.delete() }
    }
}
