package com.videocutter.app

import android.app.*
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.*
import androidx.annotation.OptIn
import androidx.core.app.NotificationCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.transformer.*
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.Executors
import kotlin.math.max

@OptIn(UnstableApi::class)
class VideoTaskService : Service() {

    companion object {
        const val ACTION_YOUTUBE = "com.videocutter.app.ACTION_YOUTUBE"
        const val ACTION_GALLERY = "com.videocutter.app.ACTION_GALLERY"
        private const val CH_PROGRESS = "vc_progress_channel"
        private const val CH_DONE = "vc_done_channel"
        private const val NOTIF_PROGRESS_ID = 1001
        private const val NOTIF_DONE_ID = 1002
        private const val EXACT_CUT_MS = 5000L

        @Volatile var isRunning = false
        @Volatile var currentPct = 0
        @Volatile var currentStatus = ""
        @Volatile var listener: ((pct: Int, status: String, finished: Boolean, error: String?) -> Unit)? = null

        fun getCompletedResult(context: Context): Bundle? {
            val p = context.getSharedPreferences("vc_bg_task", Context.MODE_PRIVATE)
            if (!p.getBoolean("done_pending", false)) return null
            val path = p.getString("done_path", null) ?: return null
            if (!File(path).exists()) { p.edit().putBoolean("done_pending", false).apply(); return null }
            return Bundle().apply {
                putString("path", path)
                putLong("orig_dur", p.getLong("done_orig_dur", 0L))
                putString("yt_title", p.getString("done_yt_title", "") ?: "")
                putString("yt_desc", p.getString("done_yt_desc", "") ?: "")
                putString("yt_url", p.getString("done_yt_url", "") ?: "")
            }
        }

        fun clearCompletedResult(context: Context) {
            context.getSharedPreferences("vc_bg_task", Context.MODE_PRIVATE).edit().putBoolean("done_pending", false).apply()
        }
    }

    private val bgExecutor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())
    private var tickerRunnable: Runnable? = null
    private var cutProgressRunnable: Runnable? = null
    private var activeTransformer: Transformer? = null
    private var lastNotifUpdateMs = 0L

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannels()
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        // Keep running even when user swipes app from Recent Apps!
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent == null) return START_NOT_STICKY
        isRunning = true
        currentPct = 1
        currentStatus = "Starting... 1%"
        startForegroundCompat(buildProgressNotif(1, currentStatus))
        notifyUi(1, currentStatus, false, null)

        when (intent.action) {
            ACTION_YOUTUBE -> {
                val url = intent.getStringExtra("url") ?: ""
                val formatId = intent.getStringExtra("formatId") ?: ""
                val qualityPx = intent.getIntExtra("qualityPx", 1080)
                val preferredClient = intent.getStringExtra("preferredClient")
                val ytTitle = intent.getStringExtra("ytTitle") ?: ""
                val ytDesc = intent.getStringExtra("ytDesc") ?: ""
                runYouTubeJob(url, formatId, qualityPx, preferredClient, ytTitle, ytDesc)
            }
            ACTION_GALLERY -> {
                val uriStr = intent.getStringExtra("uri") ?: ""
                if (uriStr.isNotEmpty()) runGalleryJob(Uri.parse(uriStr))
            }
        }
        return START_NOT_STICKY
    }

    private fun runYouTubeJob(url: String, formatId: String, qualityPx: Int, preferredClient: String?, ytTitle: String, ytDesc: String) {
        startTicker(14, "Loading Video")
        bgExecutor.execute {
            try {
                YoutubeDL.getInstance().init(applicationContext)
                FFmpeg.getInstance().init(applicationContext)
                val outDir = StorageHelper.getDownloadsDir(this)
                val outTemplate = File(outDir, "yt_${qualityPx}p_${System.currentTimeMillis()}.%(ext)s").absolutePath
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
                                val mapped = (15 + (progress * 0.65f)).toInt().coerceIn(currentPct, 80)
                                if (mapped > currentPct) {
                                    stopTicker()
                                    val txt = if (mapped >= 80) "Merging Audio & Video... 80%" else "Downloading... $mapped%"
                                    updateProgress(mapped, txt)
                                }
                            }
                        }
                        lastErr = null; break
                    } catch (e: Exception) { lastErr = e }
                }
                if (lastErr != null) throw lastErr

                val dlFile = outDir.listFiles()?.filter { it.isFile && it.extension == "mp4" }?.maxByOrNull { it.lastModified() }
                mainHandler.post {
                    stopTicker()
                    if (dlFile != null && dlFile.exists()) {
                        startFastCut5s(Uri.fromFile(dlFile), dlFile, max(81, currentPct), url, ytTitle, ytDesc, forceTranscode = false)
                    } else finishWithError("Download failed — MP4 nahi mili")
                }
            } catch (e: Exception) {
                mainHandler.post { stopTicker(); finishWithError("Error: ${e.message}") }
            }
        }
    }

    private fun runGalleryJob(srcUri: Uri) {
        updateProgress(5, "Preparing Video... 5%")
        bgExecutor.execute {
            try {
                val tempIn = File(cacheDir, "gal_in_${System.currentTimeMillis()}.mp4")
                contentResolver.openInputStream(srcUri)?.use { inp ->
                    FileOutputStream(tempIn).use { out -> inp.copyTo(out) }
                }
                mainHandler.post {
                    if (tempIn.exists() && tempIn.length() > 0) {
                        startFastCut5s(Uri.fromFile(tempIn), tempIn, 15, "", "", "", forceTranscode = false)
                    } else finishWithError("Gallery video read failed")
                }
            } catch (e: Exception) {
                mainHandler.post { finishWithError("Error: ${e.message}") }
            }
        }
    }

    private fun startFastCut5s(
        sourceUri: Uri, rawToDelete: File, startPct: Int,
        ytUrl: String, ytTitle: String, ytDesc: String, forceTranscode: Boolean
    ) {
        val ret = MediaMetadataRetriever(); var dur = 0L; var br = 10_000_000
        try {
            ret.setDataSource(this, sourceUri)
            dur = ret.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            val obr = ret.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toIntOrNull() ?: 0
            if (obr > 0) br = obr.coerceIn(4_000_000, 22_000_000)
        } catch (_: Exception) {} finally { try { ret.release() } catch (_: Exception) {} }

        if (dur <= EXACT_CUT_MS) { rawToDelete.delete(); finishWithError("Video 5 seconds se chhota hai!"); return }

        updateProgress(startPct, "Cutting 5s Video... $startPct%")
        val cutFile = File(StorageHelper.getDraftsDir(this), "cut5s_${System.currentTimeMillis()}.mp4")
        val clippedItem = MediaItem.Builder().setUri(sourceUri)
            .setClippingConfiguration(MediaItem.ClippingConfiguration.Builder().setStartPositionMs(EXACT_CUT_MS).build()).build()

        val tBuilder = Transformer.Builder(this).experimentalSetTrimOptimizationEnabled(true)
        if (forceTranscode) {
            val ef = DefaultEncoderFactory.Builder(this).setEnableFallback(true)
                .setRequestedVideoEncoderSettings(VideoEncoderSettings.Builder().setBitrate(br).build()).build()
            tBuilder.setVideoMimeType(MimeTypes.VIDEO_H264).setAudioMimeType(MimeTypes.AUDIO_AAC).setEncoderFactory(ef)
        }

        val transformer = tBuilder.addListener(object : Transformer.Listener {
            override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                stopCutPolling(); rawToDelete.delete()
                if (ytTitle.isNotEmpty() || ytDesc.isNotEmpty()) StorageHelper.saveVideoMeta(this@VideoTaskService, cutFile.name, ytTitle, ytDesc)
                getSharedPreferences("vc_bg_task", Context.MODE_PRIVATE).edit()
                    .putString("done_path", cutFile.absolutePath)
                    .putLong("done_orig_dur", dur)
                    .putString("done_yt_title", ytTitle)
                    .putString("done_yt_desc", ytDesc)
                    .putString("done_yt_url", ytUrl)
                    .putBoolean("done_pending", true)
                    .apply()
                finishSuccess()
            }
            override fun onError(composition: Composition, exportResult: ExportResult, exportException: ExportException) {
                stopCutPolling(); cutFile.delete()
                if (!forceTranscode) {
                    startFastCut5s(sourceUri, rawToDelete, startPct, ytUrl, ytTitle, ytDesc, forceTranscode = true)
                } else {
                    rawToDelete.delete(); finishWithError("Cut error: ${exportException.message}")
                }
            }
        }).build()

        activeTransformer = transformer
        transformer.start(EditedMediaItem.Builder(clippedItem).build(), cutFile.absolutePath)

        val holder = ProgressHolder()
        val r = object : Runnable {
            override fun run() {
                if (activeTransformer !== transformer) return
                if (transformer.getProgress(holder) == Transformer.PROGRESS_STATE_AVAILABLE) {
                    val p = (startPct + (holder.progress * ((100 - startPct) / 100f))).toInt().coerceIn(startPct, 99)
                    updateProgress(p, "Cutting 5s Video... $p%")
                }
                mainHandler.postDelayed(this, 220)
            }
        }
        cutProgressRunnable = r; mainHandler.postDelayed(r, 220)
    }

    private fun startTicker(maxTarget: Int, label: String) {
        stopTicker()
        val r = object : Runnable {
            override fun run() {
                if (currentPct < maxTarget) updateProgress(currentPct + 1, "$label... ${currentPct + 1}%")
                mainHandler.postDelayed(this, 260)
            }
        }
        tickerRunnable = r; mainHandler.post(r)
    }

    private fun stopTicker() { tickerRunnable?.let { mainHandler.removeCallbacks(it) }; tickerRunnable = null }
    private fun stopCutPolling() { cutProgressRunnable?.let { mainHandler.removeCallbacks(it) }; cutProgressRunnable = null; activeTransformer = null }

    private fun updateProgress(pct: Int, status: String) {
        currentPct = pct; currentStatus = status
        notifyUi(pct, status, false, null)
        val now = System.currentTimeMillis()
        if (now - lastNotifUpdateMs > 350 || pct >= 99) {
            lastNotifUpdateMs = now
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.notify(NOTIF_PROGRESS_ID, buildProgressNotif(pct, status))
        }
    }

    private fun finishSuccess() {
        isRunning = false; currentPct = 100; currentStatus = "Successful! Video Ready"
        stopForegroundCompat()
        postDoneNotification("Successful! Video Ready (100%)", "5s Cut Complete • Tap karke video dekhein & save karein")
        notifyUi(100, currentStatus, true, null)
        stopSelf()
    }

    private fun finishWithError(err: String) {
        isRunning = false; stopForegroundCompat()
        postDoneNotification("Video Failed", err)
        notifyUi(0, err, true, err)
        stopSelf()
    }

    private fun notifyUi(pct: Int, status: String, finished: Boolean, error: String?) {
        mainHandler.post { listener?.invoke(pct, status, finished, error) }
    }

    private fun startForegroundCompat(notif: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIF_PROGRESS_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else startForeground(NOTIF_PROGRESS_ID, notif)
    }

    private fun stopForegroundCompat() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) stopForeground(STOP_FOREGROUND_REMOVE) else @Suppress("DEPRECATION") stopForeground(true)
    }

    private fun buildProgressNotif(pct: Int, text: String): Notification {
        val pi = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        return NotificationCompat.Builder(this, CH_PROGRESS)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle("VideoCutter - Chandu ($pct%)")
            .setContentText(text)
            .setProgress(100, pct, false)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(pi)
            .build()
    }

    private fun postDoneNotification(title: String, msg: String) {
        val pi = PendingIntent.getActivity(this, 1, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val n = NotificationCompat.Builder(this, CH_DONE)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle(title)
            .setContentText(msg)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pi)
            .build()
        (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).notify(NOTIF_DONE_ID, n)
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(NotificationChannel(CH_PROGRESS, "Video Download & Cut Progress", NotificationManager.IMPORTANCE_LOW))
            nm.createNotificationChannel(NotificationChannel(CH_DONE, "Video Ready Notification", NotificationManager.IMPORTANCE_HIGH))
        }
    }

    override fun onDestroy() {
        super.onDestroy(); stopTicker(); stopCutPolling(); bgExecutor.shutdownNow()
    }
}
