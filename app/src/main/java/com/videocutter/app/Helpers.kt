package com.videocutter.app

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.core.content.FileProvider
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import java.util.concurrent.Executors

object AppConfig {
    const val GITHUB_USER = "chandukr593-rgb"
    const val GITHUB_REPO = "video-cutter-app"
    const val GITHUB_BRANCH = "main"

    fun isConfigured(): Boolean = GITHUB_USER.isNotBlank() && GITHUB_REPO.isNotBlank()

    fun getVersionJsonUrl(): String =
        "https://raw.githubusercontent.com/$GITHUB_USER/$GITHUB_REPO/$GITHUB_BRANCH/version.json"
}

data class AdjustPreset(
    val name: String,
    val brightness: Int,
    val contrast: Int,
    val saturation: Int,
    val lightness: Int,
    val shadows: Int,
    val highlights: Int,
    val warmth: Int,
    val tint: Int,
    val hue: Int,
    val videoVolume: Int = 100,
    val musicVolume: Int = 80
)

class PresetManager(context: Context) {
    private val prefs = context.getSharedPreferences("chandu_custom_presets", Context.MODE_PRIVATE)

    fun getCustomPresets(): MutableList<AdjustPreset> {
        val list = mutableListOf<AdjustPreset>()
        try {
            val arr = JSONArray(prefs.getString("custom_presets", "[]") ?: "[]")
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                list.add(
                    AdjustPreset(
                        o.getString("name"),
                        o.optInt("brightness", 100),
                        o.optInt("contrast", 100),
                        o.optInt("saturation", 100),
                        o.optInt("lightness", 100),
                        o.optInt("shadows", 50),
                        o.optInt("highlights", 50),
                        o.optInt("warmth", 50),
                        o.optInt("tint", 50),
                        o.optInt("hue", 180),
                        o.optInt("videoVolume", 100),
                        o.optInt("musicVolume", 80)
                    )
                )
            }
        } catch (_: Exception) {}
        return list
    }

    fun saveCustomPreset(preset: AdjustPreset) {
        val list = getCustomPresets()
        list.removeAll { it.name.equals(preset.name, ignoreCase = true) }
        list.add(preset)
        persist(list)
    }

    fun deleteCustomPreset(name: String): Boolean {
        val list = getCustomPresets()
        val removed = list.removeAll { it.name == name }
        if (removed) persist(list)
        return removed
    }

    private fun persist(list: List<AdjustPreset>) {
        val arr = JSONArray()
        for (p in list) {
            arr.put(JSONObject().apply {
                put("name", p.name)
                put("brightness", p.brightness)
                put("contrast", p.contrast)
                put("saturation", p.saturation)
                put("lightness", p.lightness)
                put("shadows", p.shadows)
                put("highlights", p.highlights)
                put("warmth", p.warmth)
                put("tint", p.tint)
                put("hue", p.hue)
                put("videoVolume", p.videoVolume)
                put("musicVolume", p.musicVolume)
            })
        }
        prefs.edit().putString("custom_presets", arr.toString()).apply()
    }
}

object StorageHelper {
    fun getDownloadsDir(c: Context) = File(c.filesDir, "yt_downloads").apply { if (!exists()) mkdirs() }
    fun getDraftsDir(c: Context) = File(c.filesDir, "cut_drafts").apply { if (!exists()) mkdirs() }

    fun saveVideoMeta(c: Context, fileName: String, title: String, desc: String) {
        val obj = JSONObject().apply { put("title", title); put("desc", desc) }
        c.getSharedPreferences("yt_video_meta", Context.MODE_PRIVATE).edit().putString(fileName, obj.toString()).apply()
    }

    fun getVideoMeta(c: Context, fileName: String): Pair<String, String>? {
        val raw = c.getSharedPreferences("yt_video_meta", Context.MODE_PRIVATE).getString(fileName, null) ?: return null
        return try { val obj = JSONObject(raw); Pair(obj.optString("title", ""), obj.optString("desc", "")) } catch (_: Exception) { null }
    }

    fun getDirSizeBytes(dir: File): Long {
        if (!dir.exists()) return 0L
        var total = 0L
        dir.listFiles()?.forEach { total += if (it.isDirectory) getDirSizeBytes(it) else it.length() }
        return total
    }

    fun getTotalAppMediaBytes(c: Context) =
        getDirSizeBytes(getDownloadsDir(c)) + getDirSizeBytes(getDraftsDir(c)) + getDirSizeBytes(c.cacheDir)

    fun clearDownloads(c: Context): Long {
        val f = getDirSizeBytes(getDownloadsDir(c))
        getDownloadsDir(c).listFiles()?.forEach { it.deleteRecursively() }
        return f
    }

    fun clearCache(c: Context): Long {
        val f = getDirSizeBytes(c.cacheDir)
        c.cacheDir.listFiles()?.forEach { it.deleteRecursively() }
        return f
    }

    fun clearEverything(c: Context): Long {
        val d = getDirSizeBytes(getDraftsDir(c))
        getDraftsDir(c).listFiles()?.forEach { it.deleteRecursively() }
        c.getSharedPreferences("yt_video_meta", Context.MODE_PRIVATE).edit().clear().apply()
        return clearDownloads(c) + d + clearCache(c)
    }

    fun formatBytes(bytes: Long): String {
        val mb = bytes / (1024.0 * 1024.0)
        return if (mb >= 1024.0) String.format(Locale.US, "%.2f GB", mb / 1024.0)
        else String.format(Locale.US, "%.1f MB", mb)
    }
}

object UpdateManager {
    private val executor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())
    private var activeDialog: AlertDialog? = null

    fun checkForMandatoryUpdate(activity: Activity) {
        if (!AppConfig.isConfigured()) return
        executor.execute {
            try {
                val conn = (URL("${AppConfig.getVersionJsonUrl()}?t=${System.currentTimeMillis()}").openConnection() as HttpURLConnection).apply {
                    connectTimeout = 8000; readTimeout = 8000
                }
                if (conn.responseCode != 200) return@execute
                val json = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
                conn.disconnect()
                val remoteCode = json.getInt("versionCode")
                val remoteName = json.optString("versionName", "$remoteCode")
                val apkUrl = json.getString("apkUrl")
                val changelog = json.optString("changelog", "New update available on GitHub.")
                if (remoteCode > BuildConfig.VERSION_CODE) {
                    mainHandler.post {
                        if (!activity.isFinishing && !activity.isDestroyed) {
                            showForceUpdateDialog(activity, remoteName, apkUrl, changelog)
                        }
                    }
                }
            } catch (_: Exception) {}
        }
    }

    private fun showForceUpdateDialog(activity: Activity, versionName: String, apkUrl: String, changelog: String) {
        if (activeDialog?.isShowing == true) return
        val box = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL; setPadding(50, 30, 50, 20) }
        val msg = TextView(activity).apply {
            text = "Naya Update v$versionName GitHub par aa gaya hai!\n\n$changelog\n\nApp use karne ke liye update zaroori hai."
            textSize = 14f
        }
        val bar = ProgressBar(activity, null, android.R.attr.progressBarStyleHorizontal).apply { max = 100; visibility = View.GONE }
        val st = TextView(activity).apply { gravity = Gravity.CENTER_HORIZONTAL; textSize = 12f; visibility = View.GONE }
        box.addView(msg); box.addView(bar); box.addView(st)

        val dialog = AlertDialog.Builder(activity)
            .setTitle("Mandatory Update Required")
            .setView(box)
            .setCancelable(false)
            .setPositiveButton("Update Now", null)
            .create()
        dialog.setCanceledOnTouchOutside(false)
        dialog.setOnShowListener {
            val btn = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
            btn.setOnClickListener {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !activity.packageManager.canRequestPackageInstalls()) {
                    Toast.makeText(activity, "Allow 'Install Unknown Apps' then press Update again", Toast.LENGTH_LONG).show()
                    activity.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${activity.packageName}")))
                    return@setOnClickListener
                }
                btn.isEnabled = false
                bar.visibility = View.VISIBLE; st.visibility = View.VISIBLE; st.text = "Fast downloading..."
                downloadAndInstallApk(activity, apkUrl, bar, st, btn)
            }
        }
        activeDialog = dialog; dialog.show()
    }

    private fun downloadAndInstallApk(activity: Activity, apkUrl: String, bar: ProgressBar, st: TextView, btn: Button) {
        executor.execute {
            try {
                val apkFile = File(activity.cacheDir, "update.apk")
                if (apkFile.exists()) apkFile.delete()
                val conn = (URL(apkUrl).openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = true; connectTimeout = 15000; readTimeout = 30000
                }
                val totalLen = conn.contentLengthLong
                var downloaded = 0L; var lastPct = -1
                BufferedInputStream(conn.inputStream, 65536).use { input ->
                    BufferedOutputStream(FileOutputStream(apkFile), 65536).use { output ->
                        val buf = ByteArray(65536)
                        var read: Int
                        while (input.read(buf).also { read = it } != -1) {
                            output.write(buf, 0, read)
                            downloaded += read
                            if (totalLen > 0) {
                                val pct = ((downloaded * 100) / totalLen).toInt().coerceIn(0, 100)
                                if (pct != lastPct) {
                                    lastPct = pct
                                    mainHandler.post { bar.progress = pct; st.text = "Downloading: $pct%" }
                                }
                            }
                        }
                        output.flush()
                    }
                }
                conn.disconnect()
                mainHandler.post {
                    st.text = "Installing..."
                    btn.isEnabled = true
                    val apkUri = FileProvider.getUriForFile(activity, "${activity.packageName}.fileprovider", apkFile)
                    activity.startActivity(Intent(Intent.ACTION_VIEW).apply {
                        setDataAndType(apkUri, "application/vnd.android.package-archive")
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                    })
                }
            } catch (e: Exception) {
                mainHandler.post { btn.isEnabled = true; st.text = "Download failed: ${e.message}" }
            }
        }
    }
}