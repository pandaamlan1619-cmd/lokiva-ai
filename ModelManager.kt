package com.lokiva.app

import android.app.ActivityManager
import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Build
import java.io.File

class ModelManager(private val context: Context) {
    private val url = "https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm/resolve/main/gemma-4-E2B-it.litertlm"
    private val dir = context.getExternalFilesDir(null)!!
    private val part = File(dir, "model.part")
    val model = File(dir, "model.litertlm")
    private val downloads = context.getSystemService(DownloadManager::class.java)
    private val prefs = context.getSharedPreferences("model", Context.MODE_PRIVATE)

    /** Returns why this phone can't run the model, or null if it can try. */
    fun problem(): String? {
        val mem = ActivityManager.MemoryInfo()
        context.getSystemService(ActivityManager::class.java).getMemoryInfo(mem)
        return when {
            "arm64-v8a" !in Build.SUPPORTED_ABIS -> "This phone needs a 64-bit ARM processor."
            mem.totalMem < 5_000_000_000L -> "This model needs a phone with 6 GB of RAM or more."
            !model.exists() && !part.exists() && dir.usableSpace < 4_000_000_000L -> "Free at least 4 GB of storage."
            else -> null
        }
    }

    fun start() {
        part.delete()
        val request = DownloadManager.Request(Uri.parse(url))
            .setTitle("LOKIVA AI model")
            .setAllowedOverMetered(false)
            .setDestinationInExternalFilesDir(context, null, part.name)
        prefs.edit().putLong("id", downloads.enqueue(request)).apply()
    }

    /** Status text for an active download, or null when none is running. */
    fun poll(): String? {
        val id = prefs.getLong("id", -1)
        if (id < 0) return null
        downloads.query(DownloadManager.Query().setFilterById(id)).use { c ->
            if (!c.moveToFirst()) { prefs.edit().clear().apply(); return null }
            fun num(col: String) = c.getLong(c.getColumnIndexOrThrow(col))
            when (num(DownloadManager.COLUMN_STATUS).toInt()) {
                DownloadManager.STATUS_SUCCESSFUL -> { part.renameTo(model); prefs.edit().clear().apply(); return null }
                DownloadManager.STATUS_FAILED -> { prefs.edit().clear().apply(); return "Download failed. Tap Download to retry." }
                DownloadManager.STATUS_PAUSED, DownloadManager.STATUS_PENDING -> return "Waiting for Wi-Fi…"
                else -> {
                    val done = num(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)
                    val total = num(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)
                    return if (total > 0) "Downloading ${done * 100 / total}%" else "Starting…"
                }
            }
        }
    }

    fun delete() {
        val id = prefs.getLong("id", -1)
        if (id >= 0) downloads.remove(id)
        prefs.edit().clear().apply(); part.delete(); model.delete()
    }
}
