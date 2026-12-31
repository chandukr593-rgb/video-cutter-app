package com.videocutter.app

import android.app.*
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.*
import android.provider.Settings
import androidx.core.app.NotificationCompat
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

class VideoTaskService : Service() {

    companion object {
        const val ACTION_YOUTUBE = "com.videocutter.app.ACTION_YOUTUBE"
        const val ACTION_GALLERY = "com.videocutter.app.ACTION_GALLERY"
        const val ACTION_FETCH_QUALITIES = "com.videocutter.app.ACTION_FETCH_QUALITIES"
        private const val CH_PROGRESS = "vc_progress_channel"
        private const val CH_DONE = "vc_done_channel"
        private const val NOTIF_PROGRESS_ID = 1001
        private const val NOTIF_DONE_BASE = 2000
        private const val NOTIF_READY_BASE = 3000

        @Volatile var isRunning = false
        @Volatile var currentPct = 0
        @Volatile var currentStatus = ""
        @Volatile var listener: ((pct: Int, status: String, finished: Boolean, newProjectPath: String?, error: String?) -> Unit)? = null
    }

    private val queue = ConcurrentLinkedQueue<Intent>()
    private val bgExecutor = Executors.newSingleThreadExecutor()
    private val metaExecutor = Executors.newCachedThreadPool()
    private val activeMetaCount = AtomicInteger(0)
    private val mainHandler = Handler(Looper.getMainLooper())
    private var tickerRunnable: Runnable? = null
    private var lastNotifMs = 0L
    private var notifSeq = 1

    override fun onBind(intent: Intent?): IBinder? = null
    override fun onCreate() { super.onCreate(); createChannels() }
    override fun onTaskRemoved(rootIntent: Intent?) {}

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent == null) return START_NOT_STICKY
        if (intent.action == ACTION_FETCH_QUALITIES) {
            val url = intent.getStringExtra("url") ?: ""
            if (url.isNotEmpty()) {
                activeMetaCount.incrementAndGet()
                if (!isRunning) startForegroundCompat(buildMetaNotif())
                runFetchQualitiesJob(url)
            }
            return START_NOT_STICKY
        }
        queue.add(intent)
        if (!isRunning) {
            isRunning = true; currentPct = 1; currentStatus = "Starting... 1%"
            startForegroundCompat(buildProgressNotif(1, currentStatus))
            processNext()
        } else {
            notifyUi(currentPct, "$currentStatus (Queued: ${queue.size})", false, null, null)
        }
        return START_NOT_STICKY
    }

    private fun runFetchQualitiesJob(url: String) {
        metaExecutor.execute {
            try {
                YouTubeHelper.ensureInit(this)
                val meta = YouTubeHelper.fetchMetadata(this, url)
                val lenStr = YouTubeHelper.formatDurationSec(meta.durationSec)
                val labels = meta.options.map { it.label }.toTypedArray()
                val formatIds = meta.options.map { it.formatId }.toTypedArray()
                val qualityPxs = meta.options.map { it.qualityPx }.toIntArray()
                mainHandler.post {
                    val nid = NOTIF_READY_BASE + (notifSeq++)
                    val popIntent = Intent(this, SharePopupActivity::class.java).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_MULTIPLE_TASK)
                        putExtra("show_ready_popup", true)
                        putExtra("notif_id", nid)
                        putExtra("cleanUrl", meta.cleanUrl)
                        putExtra("lenStr", lenStr)
                        putExtra("labels", labels)
                        putExtra("formatIds", formatIds)
                        putExtra("qualityPxs", qualityPxs)
                        putExtra("preferredClient", meta.usedClient)
                        putExtra("ytTitle", meta.title)
                        putExtra("ytDesc", meta.desc)
                    }
                    postReadyQualityNotif(nid, meta.title.ifBlank { "Video Ready ($lenStr)" }, "Tap karke Quality choose karein", popIntent)
                    val canPopup = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q || Settings.canDrawOverlays(this)
                    if (canPopup) { try { startActivity(popIntent) } catch (_: Exception) {} }
                    finishMetaJob()
                }
            } catch (e: Exception) {
                mainHandler.post { postDoneNotif("Quality Load Failed", e.message ?: "Error", null); finishMetaJob() }
            }
        }
    }

    private fun finishMetaJob() {
        val rem = activeMetaCount.decrementAndGet()
        if (!isRunning && queue.isEmpty() && rem <= 0) { stopForegroundCompat(); stopSelf() }
    }

    private fun processNext() {
        val job = queue.poll()
        if (job == null) {
            isRunning = false
            if (activeMetaCount.get() <= 0) { stopForegroundCompat(); stopSelf() } else startForegroundCompat(buildMetaNotif())
            return
        }
        when (job.action) {
            ACTION_YOUTUBE -> runYouTubeJob(job)
            ACTION_GALLERY -> runGalleryJob(job)
            else -> processNext()
        }
    }

    private fun runYouTubeJob(job: Intent) {
        val url = job.getStringExtra("url") ?: ""; val formatId = job.getStringExtra("formatId") ?: ""
        val qualityPx = job.getIntExtra("qualityPx", 1080); val preferredClient = job.getStringExtra("preferredClient")
        val ytTitle = job.getStringExtra("ytTitle") ?: ""; val ytDesc = job.getStringExtra("ytDesc") ?: ""
        currentPct = 1; startTicker(15, "Loading Video")

        bgExecutor.execute {
            try {
                YouTubeHelper.ensureInit(this)
                val projDir = StorageHelper.getProjectsDir(this); val stamp = System.currentTimeMillis()
                val outTemplate = File(projDir, "yt_${qualityPx}p_${stamp}.%(ext)s").absolutePath
                val formatSpec = if (formatId.isNotEmpty()) "$formatId+bestaudio[acodec^=mp4a]/$formatId+bestaudio/$formatId"
                else "bestvideo[vcodec^=avc1]+bestaudio[acodec^=mp4a]/bestvideo+bestaudio/best"

                var lastErr: Exception? = null
                val clients = listOf(preferredClient, null, "youtube:player_client=web_safari,tv", "youtube:player_client=android_vr").distinct()
                for (c in clients) {
                    try {
                        val req = YoutubeDLRequest(url).apply {
                            addOption("-f", formatSpec); addOption("--merge-output-format", "mp4"); addOption("-N", "8")
                            addOption("--no-playlist"); addOption("--no-mtime"); addOption("--no-part"); addOption("--socket-timeout", "12")
                            if (!c.isNullOrBlank()) addOption("--extractor-args", c); addOption("-o", outTemplate)
                        }
                        YoutubeDL.getInstance().execute(req) { progress, _, _ ->
                            if (progress >= 0) {
                                val mapped = (16 + (progress * 0.80f)).toInt().coerceIn(currentPct, 96)
                                if (mapped > currentPct) { stopTicker(); updateProgress(mapped, if (mapped >= 95) "Finalizing... $mapped%" else "Downloading... $mapped%") }
                            }
                        }
                        lastErr = null; break
                    } catch (e: Exception) { lastErr = e }
                }
                if (lastErr != null) throw lastErr

                val dlFile = projDir.listFiles()?.filter { it.isFile && it.name.contains("_$stamp") && it.extension == "mp4" }?.maxByOrNull { it.lastModified() }
                    ?: projDir.listFiles()?.filter { it.isFile && it.extension == "mp4" }?.maxByOrNull { it.lastModified() }

                mainHandler.post {
                    stopTicker()
                    if (dlFile != null && dlFile.exists()) {
                        val durMs = readDuration(dlFile.absolutePath)
                        ProjectStore.addOrUpdateProject(this, ProjectItem(dlFile.absolutePath, durMs, ytTitle, ytDesc, url, System.currentTimeMillis()))
                        postDoneNotif("Successful! Video Ready", ytTitle.ifBlank { "Tap karke Edit karein" }, dlFile.absolutePath)
                        notifyUi(100, "Successful!", true, dlFile.absolutePath, null)
                    } else {
                        postDoneNotif("Download Failed", "MP4 file nahi mili", null); notifyUi(0, "Download failed", true, null, "Download failed")
                    }
                    processNext()
                }
            } catch (e: Exception) {
                mainHandler.post { stopTicker(); postDoneNotif("Download Failed", e.message ?: "Error", null); notifyUi(0, "Error", true, null, "Error: ${e.message}"); processNext() }
            }
        }
    }

    private fun runGalleryJob(job: Intent) {
        val uriStr = job.getStringExtra("uri") ?: ""; if (uriStr.isEmpty()) { processNext(); return }
        updateProgress(10, "Importing Gallery Video... 10%")
        bgExecutor.execute {
            try {
                val dest = File(StorageHelper.getProjectsDir(this), "gal_${System.currentTimeMillis()}.mp4")
                contentResolver.openInputStream(Uri.parse(uriStr))?.use { inp -> FileOutputStream(dest).use { out -> inp.copyTo(out) } }
                mainHandler.post {
                    if (dest.exists() && dest.length() > 0) {
                        val durMs = readDuration(dest.absolutePath)
                        ProjectStore.addOrUpdateProject(this, ProjectItem(dest.absolutePath, durMs, "Gallery Video", "", "", System.currentTimeMillis()))
                        notifyUi(100, "Ready!", true, dest.absolutePath, null)
                    } else notifyUi(0, "Import failed", true, null, "Gallery video read failed")
                    processNext()
                }
            } catch (e: Exception) { mainHandler.post { notifyUi(0, "Error", true, null, e.message); processNext() } }
        }
    }

    private fun readDuration(path: String): Long {
        val r = MediaMetadataRetriever()
        return try { r.setDataSource(path); r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L }
        catch (_: Exception) { 0L } finally { try { r.release() } catch (_: Exception) {} }
    }

    private fun startTicker(maxTarget: Int, label: String) {
        stopTicker()
        val r = object : Runnable {
            override fun run() { if (currentPct < maxTarget) updateProgress(currentPct + 1, "$label... ${currentPct + 1}%"); mainHandler.postDelayed(this, 240) }
        }
        tickerRunnable = r; mainHandler.post(r)
    }

    private fun stopTicker() { tickerRunnable?.let { mainHandler.removeCallbacks(it) }; tickerRunnable = null }

    private fun updateProgress(pct: Int, status: String) {
        currentPct = pct; currentStatus = status; notifyUi(pct, status, false, null, null)
        val now = System.currentTimeMillis()
        if (now - lastNotifMs > 350 || pct >= 99) {
            lastNotifMs = now
            (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).notify(NOTIF_PROGRESS_ID, buildProgressNotif(pct, status))
        }
    }

    private fun notifyUi(pct: Int, status: String, finished: Boolean, path: String?, err: String?) { mainHandler.post { listener?.invoke(pct, status, finished, path, err) } }
    private fun startForegroundCompat(n: Notification) { if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) startForeground(NOTIF_PROGRESS_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC) else startForeground(NOTIF_PROGRESS_ID, n) }
    private fun stopForegroundCompat() { if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) stopForeground(STOP_FOREGROUND_REMOVE) else @Suppress("DEPRECATION") stopForeground(true) }

    private fun buildMetaNotif(): Notification {
        val pi = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        return NotificationCompat.Builder(this, CH_PROGRESS).setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle("VideoCutter - Chandu").setContentText("Background me qualities load ho rahi hain...")
            .setProgress(0, 0, true).setOngoing(true).setOnlyAlertOnce(true).setContentIntent(pi).build()
    }

    private fun buildProgressNotif(pct: Int, text: String): Notification {
        val pi = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        return NotificationCompat.Builder(this, CH_PROGRESS).setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle("VideoCutter - Chandu ($pct%)").setContentText(text)
            .setProgress(100, pct, false).setOngoing(true).setOnlyAlertOnce(true).setContentIntent(pi).build()
    }

    private fun postReadyQualityNotif(nid: Int, title: String, msg: String, popIntent: Intent) {
        val pi = PendingIntent.getActivity(this, nid, popIntent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val n = NotificationCompat.Builder(this, CH_DONE).setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle(title).setContentText(msg).setAutoCancel(true).setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_CALL).setContentIntent(pi).setFullScreenIntent(pi, true).build()
        (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).notify(nid, n)
    }

    private fun postDoneNotif(title: String, msg: String, projectPath: String?) {
        val openIntent = Intent(this, MainActivity::class.java).apply { if (projectPath != null) putExtra("open_project_path", projectPath) }
        val pi = PendingIntent.getActivity(this, notifSeq, openIntent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val n = NotificationCompat.Builder(this, CH_DONE).setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle(title).setContentText(msg).setAutoCancel(true).setPriority(NotificationCompat.PRIORITY_HIGH).setContentIntent(pi).build()
        (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).notify(NOTIF_DONE_BASE + (notifSeq++), n)
    }

    private fun createChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(NotificationChannel(CH_PROGRESS, "Video Download Progress", NotificationManager.IMPORTANCE_LOW))
            nm.createNotificationChannel(NotificationChannel(CH_DONE, "Video Ready Alert", NotificationManager.IMPORTANCE_HIGH))
        }
    }

    override fun onDestroy() { super.onDestroy(); stopTicker(); bgExecutor.shutdownNow(); metaExecutor.shutdownNow() }
}