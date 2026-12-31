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
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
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
import kotlin.math.max
import kotlin.math.min

object AppConfig {
    const val GITHUB_USER = "chandukr593-rgb"
    const val GITHUB_REPO = "video-cutter-app"
    const val GITHUB_BRANCH = "main"
    fun isConfigured(): Boolean = GITHUB_USER.isNotBlank() && GITHUB_REPO.isNotBlank()
    fun getVersionJsonUrl(): String = "https://raw.githubusercontent.com/$GITHUB_USER/$GITHUB_REPO/$GITHUB_BRANCH/version.json"
}

data class AdjustPreset(
    val name: String,
    val brightness: Int, val contrast: Int, val saturation: Int, val lightness: Int,
    val shadows: Int, val highlights: Int, val warmth: Int, val tint: Int, val hue: Int,
    val videoVolume: Int = 100, val musicVolume: Int = 80
)

class PresetManager(context: Context) {
    private val prefs = context.getSharedPreferences("chandu_custom_presets", Context.MODE_PRIVATE)

    fun getCustomPresets(): MutableList<AdjustPreset> {
        val list = mutableListOf<AdjustPreset>()
        try {
            val arr = JSONArray(prefs.getString("custom_presets", "[]") ?: "[]")
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                list.add(AdjustPreset(
                    o.getString("name"), o.optInt("brightness", 100), o.optInt("contrast", 100),
                    o.optInt("saturation", 100), o.optInt("lightness", 100), o.optInt("shadows", 50),
                    o.optInt("highlights", 50), o.optInt("warmth", 50), o.optInt("tint", 50),
                    o.optInt("hue", 180), o.optInt("videoVolume", 100), o.optInt("musicVolume", 80)
                ))
            }
        } catch (_: Exception) {}
        return list
    }

    fun saveCustomPreset(preset: AdjustPreset) {
        val list = getCustomPresets()
        list.removeAll { it.name.equals(preset.name, ignoreCase = true) }
        list.add(preset); persist(list)
    }

    fun deleteCustomPreset(name: String): Boolean {
        val list = getCustomPresets()
        val removed = list.removeAll { it.name == name }
        if (removed) persist(list); return removed
    }

    private fun persist(list: List<AdjustPreset>) {
        val arr = JSONArray()
        for (p in list) {
            arr.put(JSONObject().apply {
                put("name", p.name); put("brightness", p.brightness); put("contrast", p.contrast)
                put("saturation", p.saturation); put("lightness", p.lightness); put("shadows", p.shadows)
                put("highlights", p.highlights); put("warmth", p.warmth); put("tint", p.tint)
                put("hue", p.hue); put("videoVolume", p.videoVolume); put("musicVolume", p.musicVolume)
            })
        }
        prefs.edit().putString("custom_presets", arr.toString()).apply()
    }
}

data class ProjectItem(
    val filePath: String,
    val origDurationMs: Long,
    val ytTitle: String,
    val ytDesc: String,
    val ytUrl: String,
    val createdAt: Long
)

object ProjectStore {
    private fun prefs(c: Context) = c.getSharedPreferences("vc_projects_store", Context.MODE_PRIVATE)

    @Synchronized
    fun addOrUpdateProject(c: Context, item: ProjectItem) {
        val list = getProjects(c).toMutableList()
        list.removeAll { it.filePath == item.filePath }
        list.add(0, item)
        persist(c, list)
        setLastProjectPath(c, item.filePath)
    }

    @Synchronized
    fun getProjects(c: Context): List<ProjectItem> {
        val raw = prefs(c).getString("projects", "[]") ?: "[]"
        val valid = mutableListOf<ProjectItem>()
        var changed = false
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val fp = o.getString("filePath")
                if (File(fp).exists()) {
                    valid.add(ProjectItem(fp, o.optLong("origDurationMs", 0L), o.optString("ytTitle", ""), o.optString("ytDesc", ""), o.optString("ytUrl", ""), o.optLong("createdAt", 0L)))
                } else changed = true
            }
        } catch (_: Exception) {}
        if (changed) persist(c, valid)
        return valid
    }

    @Synchronized
    fun deleteProject(c: Context, filePath: String) {
        try { File(filePath).delete() } catch (_: Exception) {}
        val list = getProjects(c).filter { it.filePath != filePath }
        persist(c, list)
        if (getLastProjectPath(c) == filePath) setLastProjectPath(c, list.firstOrNull()?.filePath ?: "")
    }

    @Synchronized
    fun clearAll(c: Context) {
        prefs(c).edit().clear().apply()
    }

    fun setLastProjectPath(c: Context, path: String) {
        prefs(c).edit().putString("last_project_path", path).apply()
    }

    fun getLastProjectPath(c: Context): String? {
        val p = prefs(c).getString("last_project_path", null) ?: return null
        return if (p.isNotEmpty() && File(p).exists()) p else null
    }

    private fun persist(c: Context, list: List<ProjectItem>) {
        val arr = JSONArray()
        for (p in list) {
            arr.put(JSONObject().apply {
                put("filePath", p.filePath); put("origDurationMs", p.origDurationMs)
                put("ytTitle", p.ytTitle); put("ytDesc", p.ytDesc)
                put("ytUrl", p.ytUrl); put("createdAt", p.createdAt)
            })
        }
        prefs(c).edit().putString("projects", arr.toString()).apply()
    }
}

data class YtQualityOption(
    val qualityPx: Int, val formatId: String, val fps: Int, val totalBytes: Long, val label: String, val isAvc: Boolean
)

data class YtMetadataResult(
    val cleanUrl: String, val title: String, val desc: String, val durationSec: Long,
    val options: List<YtQualityOption>, val usedClient: String?
)

object YouTubeHelper {
    @Volatile private var engineInit = false

    @Synchronized
    fun ensureInit(c: Context) {
        if (engineInit) return
        YoutubeDL.getInstance().init(c.applicationContext)
        FFmpeg.getInstance().init(c.applicationContext)
        engineInit = true
    }

    fun extractUrl(raw: String) =
        Regex("(https?://(?:www\\.|m\\.)?(?:youtube\\.com|youtu\\.be)/\\S+)").find(raw)?.value ?: raw.trim()

    fun normalizeUrl(rawUrl: String): String {
        Regex("(?:youtube\\.com/shorts/)([A-Za-z0-9_-]{6,})").find(rawUrl)?.groupValues?.getOrNull(1)?.let { return "https://www.youtube.com/watch?v=$it" }
        Regex("(?:youtu\\.be/)([A-Za-z0-9_-]{6,})").find(rawUrl)?.groupValues?.getOrNull(1)?.let { return "https://www.youtube.com/watch?v=$it" }
        return rawUrl
    }

    fun formatDurationSec(sec: Long): String {
        if (sec <= 0L) return "Unknown"
        val h = sec / 3600L; val m = (sec % 3600L) / 60L; val s = sec % 60L
        return if (h > 0) String.format(Locale.US, "%02d:%02d:%02d", h, m, s)
        else String.format(Locale.US, "%02d:%02d", m, s)
    }

    fun fetchMetadata(c: Context, rawUrl: String): YtMetadataResult {
        ensureInit(c)
        val cleanUrl = normalizeUrl(rawUrl)
        val bestPerQuality = linkedMapOf<Int, YtQualityOption>()
        var titleFound = ""; var descFound = ""; var durSec = 0L; var usedClient: String? = null
        val clients = listOf(null, "youtube:player_client=web_safari,tv", "youtube:player_client=android_vr")

        for (cl in clients) {
            try {
                val req = YoutubeDLRequest(cleanUrl).apply {
                    addOption("--dump-single-json"); addOption("--skip-download"); addOption("--no-playlist"); addOption("--socket-timeout", "10")
                    if (!cl.isNullOrBlank()) addOption("--extractor-args", cl)
                }
                val outStr = YoutubeDL.getInstance().execute(req, null).out
                if (!outStr.isNullOrBlank()) {
                    val j = JSONObject(outStr)
                    titleFound = j.optString("title", titleFound)
                    descFound = j.optString("description", descFound)
                    val d = j.optLong("duration", 0L); if (d > 0L) durSec = d
                    val fmts = j.optJSONArray("formats")
                    var bestAudioSize = 0L
                    if (fmts != null) {
                        for (i in 0 until fmts.length()) {
                            val f = fmts.getJSONObject(i)
                            if (f.optString("vcodec", "none") == "none" && f.optString("acodec", "none") != "none") {
                                bestAudioSize = max(bestAudioSize, max(f.optLong("filesize", 0L), f.optLong("filesize_approx", 0L)))
                            }
                        }
                        for (i in 0 until fmts.length()) {
                            val f = fmts.getJSONObject(i)
                            val vc = f.optString("vcodec", "none"); val ac = f.optString("acodec", "none")
                            val w = f.optInt("width", 0); val h = f.optInt("height", 0)
                            val q = if (w > 0 && h > 0) min(w, h) else max(w, h)
                            if (vc != "none" && q >= 144) {
                                val fid = f.optString("format_id", ""); if (fid.isEmpty()) continue
                                val fps = f.optInt("fps", 0)
                                val rawSz = max(f.optLong("filesize", 0L), f.optLong("filesize_approx", 0L))
                                val totalSz = if (rawSz > 0L) rawSz + (if (ac == "none") bestAudioSize else 0L) else 0L
                                val isAvc = vc.startsWith("avc", ignoreCase = true)
                                val existing = bestPerQuality[q]
                                val better = existing == null || (q <= 1080 && isAvc && !existing.isAvc) || (fps > existing.fps) || (totalSz > existing.totalBytes && existing.totalBytes == 0L)
                                if (better) {
                                    val qName = when (q) {
                                        4320 -> "8K (4320p)"; 2880 -> "5K (2880p)"; 2160 -> "4K (2160p)"
                                        1440 -> "2K (1440p)"; 1080 -> "Full HD (1080p)"; 720 -> "HD (720p)"
                                        480 -> "SD (480p)"; 360 -> "Fast (360p)"; 240 -> "Low (240p)"; else -> "${q}p"
                                    }
                                    val fpsTxt = if (fps >= 48) " ${fps}FPS" else ""
                                    val szTxt = if (totalSz > 0L) " • ${StorageHelper.formatBytes(totalSz)}" else ""
                                    bestPerQuality[q] = YtQualityOption(q, fid, fps, totalSz, "$qName$fpsTxt$szTxt", isAvc)
                                }
                            }
                        }
                    }
                    if (bestPerQuality.size > 1) { usedClient = cl; break }
                }
            } catch (_: Exception) {}
        }

        val options = if (bestPerQuality.isNotEmpty()) bestPerQuality.values.sortedByDescending { it.qualityPx }
        else listOf(1080, 720, 480, 360).map { YtQualityOption(it, "", 30, 0L, "${it}p", true) }
        return YtMetadataResult(cleanUrl, titleFound, descFound, durSec, options, usedClient)
    }
}

object StorageHelper {
    fun getProjectsDir(c: Context) = File(c.filesDir, "projects").apply { if (!exists()) mkdirs() }
    fun getDownloadsDir(c: Context) = File(c.filesDir, "yt_downloads").apply { if (!exists()) mkdirs() }
    fun getDraftsDir(c: Context) = File(c.filesDir, "cut_drafts").apply { if (!exists()) mkdirs() }

    fun getDirSizeBytes(dir: File): Long {
        if (!dir.exists()) return 0L
        var total = 0L
        dir.listFiles()?.forEach { total += if (it.isDirectory) getDirSizeBytes(it) else it.length() }
        return total
    }

    fun getTotalAppMediaBytes(c: Context) =
        getDirSizeBytes(getProjectsDir(c)) + getDirSizeBytes(getDownloadsDir(c)) + getDirSizeBytes(getDraftsDir(c)) + getDirSizeBytes(c.cacheDir)

    fun clearDownloads(c: Context): Long {
        val f = getDirSizeBytes(getDownloadsDir(c)); getDownloadsDir(c).listFiles()?.forEach { it.deleteRecursively() }; return f
    }

    fun clearCache(c: Context): Long {
        val f = getDirSizeBytes(c.cacheDir); c.cacheDir.listFiles()?.forEach { it.deleteRecursively() }; return f
    }

    fun clearEverything(c: Context): Long {
        val p = getDirSizeBytes(getProjectsDir(c)); getProjectsDir(c).listFiles()?.forEach { it.deleteRecursively() }
        val d = getDirSizeBytes(getDraftsDir(c)); getDraftsDir(c).listFiles()?.forEach { it.deleteRecursively() }
        ProjectStore.clearAll(c)
        return p + d + clearDownloads(c) + clearCache(c)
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
                val json = JSONObject(conn.inputStream.bufferedReader().use { it.readText() }); conn.disconnect()
                val remoteCode = json.getInt("versionCode")
                val remoteName = json.optString("versionName", "$remoteCode")
                val apkUrl = json.getString("apkUrl")
                val changelog = json.optString("changelog", "New update available.")
                if (remoteCode > BuildConfig.VERSION_CODE) {
                    mainHandler.post { if (!activity.isFinishing && !activity.isDestroyed) showForceUpdateDialog(activity, remoteName, apkUrl, changelog) }
                }
            } catch (_: Exception) {}
        }
    }

    private fun showForceUpdateDialog(activity: Activity, versionName: String, apkUrl: String, changelog: String) {
        if (activeDialog?.isShowing == true) return
        val box = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL; setPadding(50, 30, 50, 20) }
        val msg = TextView(activity).apply { text = "Naya Update v$versionName GitHub par aa gaya hai!\n\n$changelog\n\nApp use karne ke liye update zaroori hai."; textSize = 14f }
        val bar = ProgressBar(activity, null, android.R.attr.progressBarStyleHorizontal).apply { max = 100; visibility = View.GONE }
        val st = TextView(activity).apply { gravity = Gravity.CENTER_HORIZONTAL; textSize = 12f; visibility = View.GONE }
        box.addView(msg); box.addView(bar); box.addView(st)
        val dialog = AlertDialog.Builder(activity).setTitle("Mandatory Update Required").setView(box).setCancelable(false).setPositiveButton("Update Now", null).create()
        dialog.setCanceledOnTouchOutside(false)
        dialog.setOnShowListener {
            val btn = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
            btn.setOnClickListener {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !activity.packageManager.canRequestPackageInstalls()) {
                    Toast.makeText(activity, "Allow 'Install Unknown Apps' then press Update again", Toast.LENGTH_LONG).show()
                    activity.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${activity.packageName}")))
                    return@setOnClickListener
                }
                btn.isEnabled = false; bar.visibility = View.VISIBLE; st.visibility = View.VISIBLE; st.text = "Fast downloading..."
                downloadAndInstallApk(activity, apkUrl, bar, st, btn)
            }
        }
        activeDialog = dialog; dialog.show()
    }

    private fun downloadAndInstallApk(activity: Activity, apkUrl: String, bar: ProgressBar, st: TextView, btn: Button) {
        executor.execute {
            try {
                val apkFile = File(activity.cacheDir, "update.apk"); if (apkFile.exists()) apkFile.delete()
                val conn = (URL(apkUrl).openConnection() as HttpURLConnection).apply { instanceFollowRedirects = true; connectTimeout = 15000; readTimeout = 30000 }
                val totalLen = conn.contentLengthLong; var downloaded = 0L; var lastPct = -1
                BufferedInputStream(conn.inputStream, 65536).use { input ->
                    BufferedOutputStream(FileOutputStream(apkFile), 65536).use { output ->
                        val buf = ByteArray(65536); var read: Int
                        while (input.read(buf).also { read = it } != -1) {
                            output.write(buf, 0, read); downloaded += read
                            if (totalLen > 0) {
                                val pct = ((downloaded * 100) / totalLen).toInt().coerceIn(0, 100)
                                if (pct != lastPct) { lastPct = pct; mainHandler.post { bar.progress = pct; st.text = "Downloading: $pct%" } }
                            }
                        }
                        output.flush()
                    }
                }
                conn.disconnect()
                mainHandler.post {
                    st.text = "Installing..."; btn.isEnabled = true
                    val apkUri = FileProvider.getUriForFile(activity, "${activity.packageName}.fileprovider", apkFile)
                    activity.startActivity(Intent(Intent.ACTION_VIEW).apply {
                        setDataAndType(apkUri, "application/vnd.android.package-archive")
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                    })
                }
            } catch (e: Exception) { mainHandler.post { btn.isEnabled = true; st.text = "Download failed: ${e.message}" } }
        }
    }
}