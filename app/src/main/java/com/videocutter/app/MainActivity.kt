package com.videocutter.app

import android.Manifest
import android.app.Activity
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.media.MediaScannerConnection
import android.media.audiofx.LoudnessEnhancer
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.provider.Settings
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.SeekBar
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SwitchCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.media3.common.C
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BitmapOverlay
import androidx.media3.effect.Brightness
import androidx.media3.effect.Contrast
import androidx.media3.effect.HslAdjustment
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.RgbAdjustment
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.VideoEncoderSettings
import androidx.media3.ui.PlayerView
import com.google.common.collect.ImmutableList
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.nio.ByteBuffer
import java.util.Locale
import java.util.concurrent.Executors
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

object AppConfig {
    const val GITHUB_USER = "chandukr593-rgb"
    const val GITHUB_REPO = "video-cutter-app"
    const val GITHUB_BRANCH = "main"

    fun isConfigured(): Boolean {
        return GITHUB_USER.isNotBlank() && GITHUB_REPO.isNotBlank()
    }

    fun getVersionJsonUrl(): String {
        return "https://raw.githubusercontent.com/$GITHUB_USER/$GITHUB_REPO/$GITHUB_BRANCH/version.json"
    }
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
    val hue: Int
)

class PresetManager(context: Context) {

    private val prefs = context.getSharedPreferences("chandu_custom_presets", Context.MODE_PRIVATE)

    fun getCustomPresets(): MutableList<AdjustPreset> {
        val list = mutableListOf<AdjustPreset>()
        val raw = prefs.getString("custom_presets", "[]") ?: "[]"
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                list.add(
                    AdjustPreset(
                        name = o.getString("name"),
                        brightness = o.optInt("brightness", 100),
                        contrast = o.optInt("contrast", 100),
                        saturation = o.optInt("saturation", 100),
                        lightness = o.optInt("lightness", 100),
                        shadows = o.optInt("shadows", 50),
                        highlights = o.optInt("highlights", 50),
                        warmth = o.optInt("warmth", 50),
                        tint = o.optInt("tint", 50),
                        hue = o.optInt("hue", 180)
                    )
                )
            }
        } catch (_: Exception) {
        }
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
            val o = JSONObject().apply {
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
            }
            arr.put(o)
        }
        prefs.edit().putString("custom_presets", arr.toString()).apply()
    }
}

object StorageHelper {

    fun getDownloadsDir(context: Context): File {
        return File(context.filesDir, "yt_downloads").apply { if (!exists()) mkdirs() }
    }

    fun getDraftsDir(context: Context): File {
        return File(context.filesDir, "cut_drafts").apply { if (!exists()) mkdirs() }
    }

    fun getStoredVideos(context: Context): List<File> {
        val drafts = getDraftsDir(context).listFiles()?.filter { it.isFile && it.extension == "mp4" } ?: emptyList()
        val downloads = getDownloadsDir(context).listFiles()?.filter { it.isFile && it.extension == "mp4" } ?: emptyList()
        return (drafts + downloads).sortedByDescending { it.lastModified() }
    }

    fun getDirSizeBytes(dir: File): Long {
        if (!dir.exists()) return 0L
        var total = 0L
        dir.listFiles()?.forEach { f ->
            total += if (f.isDirectory) getDirSizeBytes(f) else f.length()
        }
        return total
    }

    fun getTotalAppMediaBytes(context: Context): Long {
        return getDirSizeBytes(getDownloadsDir(context)) +
            getDirSizeBytes(getDraftsDir(context)) +
            getDirSizeBytes(context.cacheDir)
    }

    fun clearDownloads(context: Context): Long {
        val freed = getDirSizeBytes(getDownloadsDir(context))
        getDownloadsDir(context).listFiles()?.forEach { it.deleteRecursively() }
        return freed
    }

    fun clearDrafts(context: Context): Long {
        val freed = getDirSizeBytes(getDraftsDir(context))
        getDraftsDir(context).listFiles()?.forEach { it.deleteRecursively() }
        return freed
    }

    fun clearCache(context: Context): Long {
        val freed = getDirSizeBytes(context.cacheDir)
        context.cacheDir.listFiles()?.forEach { it.deleteRecursively() }
        return freed
    }

    fun clearEverything(context: Context): Long {
        return clearDownloads(context) + clearDrafts(context) + clearCache(context)
    }

    fun formatBytes(bytes: Long): String {
        val mb = bytes / (1024.0 * 1024.0)
        return if (mb >= 1024.0) {
            String.format(Locale.US, "%.2f GB", mb / 1024.0)
        } else {
            String.format(Locale.US, "%.1f MB", mb)
        }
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
                val checkUrl = "${AppConfig.getVersionJsonUrl()}?t=${System.currentTimeMillis()}"
                val conn = (URL(checkUrl).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 8000
                    readTimeout = 8000
                }
                if (conn.responseCode != 200) return@execute

                val jsonStr = conn.inputStream.bufferedReader().use { it.readText() }
                conn.disconnect()

                val json = JSONObject(jsonStr)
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
            } catch (_: Exception) {
            }
        }
    }

    private fun showForceUpdateDialog(
        activity: Activity,
        versionName: String,
        apkUrl: String,
        changelog: String
    ) {
        if (activeDialog?.isShowing == true) return

        val container = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(50, 30, 50, 20)
        }
        val msgView = TextView(activity).apply {
            text = "Naya Update v$versionName GitHub par aa gaya hai!\n\n$changelog\n\nApp use karne ke liye update karna zaroori hai."
            textSize = 14f
        }
        val progressBar = ProgressBar(activity, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            visibility = View.GONE
        }
        val statusView = TextView(activity).apply {
            gravity = Gravity.CENTER_HORIZONTAL
            textSize = 12f
            visibility = View.GONE
        }
        container.addView(msgView)
        container.addView(progressBar)
        container.addView(statusView)

        val dialog = AlertDialog.Builder(activity)
            .setTitle("Mandatory Update Required")
            .setView(container)
            .setCancelable(false)
            .setPositiveButton("Update Now", null)
            .create()

        dialog.setCanceledOnTouchOutside(false)
        dialog.setOnShowListener {
            val btn = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
            btn.setOnClickListener {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                    !activity.packageManager.canRequestPackageInstalls()
                ) {
                    Toast.makeText(activity, "Allow 'Install Unknown Apps' then press Update again", Toast.LENGTH_LONG).show()
                    val intent = Intent(
                        Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:${activity.packageName}")
                    )
                    activity.startActivity(intent)
                    return@setOnClickListener
                }

                btn.isEnabled = false
                progressBar.visibility = View.VISIBLE
                statusView.visibility = View.VISIBLE
                statusView.text = "Downloading update..."
                downloadAndInstallApk(activity, apkUrl, progressBar, statusView, btn)
            }
        }

        activeDialog = dialog
        dialog.show()
    }

    private fun downloadAndInstallApk(
        activity: Activity,
        apkUrl: String,
        progressBar: ProgressBar,
        statusView: TextView,
        btn: Button
    ) {
        executor.execute {
            try {
                val apkFile = File(activity.cacheDir, "update.apk")
                if (apkFile.exists()) apkFile.delete()

                val conn = (URL(apkUrl).openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = true
                    connectTimeout = 15000
                    readTimeout = 30000
                }
                val totalLen = conn.contentLengthLong
                var downloaded = 0L

                conn.inputStream.use { input ->
                    FileOutputStream(apkFile).use { output ->
                        val buf = ByteArray(8192)
                        var read: Int
                        while (input.read(buf).also { read = it } != -1) {
                            output.write(buf, 0, read)
                            downloaded += read
                            if (totalLen > 0) {
                                val pct = ((downloaded * 100) / totalLen).toInt().coerceIn(0, 100)
                                mainHandler.post {
                                    progressBar.progress = pct
                                    statusView.text = "Downloading: $pct%"
                                }
                            }
                        }
                    }
                }
                conn.disconnect()

                mainHandler.post {
                    statusView.text = "Installing..."
                    btn.isEnabled = true
                    val apkUri = FileProvider.getUriForFile(
                        activity,
                        "${activity.packageName}.fileprovider",
                        apkFile
                    )
                    val installIntent = Intent(Intent.ACTION_VIEW).apply {
                        setDataAndType(apkUri, "application/vnd.android.package-archive")
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    activity.startActivity(installIntent)
                }
            } catch (e: Exception) {
                mainHandler.post {
                    btn.isEnabled = true
                    statusView.text = "Download failed: ${e.message}"
                }
            }
        }
    }
}

@OptIn(UnstableApi::class)
class MainActivity : AppCompatActivity() {

    companion object {
        private const val EXACT_CUT_MS = 5000L
    }

    private lateinit var tvStorageInfo: TextView
    private lateinit var btnCleanStorage: Button

    private lateinit var etYoutubeUrl: EditText
    private lateinit var btnPasteUrl: Button
    private lateinit var btnDownloadYt: Button
    private lateinit var ytProgressLayout: LinearLayout
    private lateinit var ytProgressBar: ProgressBar
    private lateinit var tvYtStatus: TextView

    private lateinit var btnPickVideo: Button
    private lateinit var btnAppDrafts: Button
    private lateinit var tvVideoInfo: TextView
    private lateinit var previewSection: LinearLayout
    private lateinit var playerView: PlayerView
    private lateinit var tvCompareBadge: TextView
    private lateinit var tvActiveAdjusts: TextView
    private lateinit var btnPreviewPlay: Button
    private lateinit var btnCompare: Button

    private lateinit var headerAdjust: LinearLayout
    private lateinit var arrowAdjust: TextView
    private lateinit var contentAdjust: LinearLayout
    private lateinit var spinnerPresets: Spinner
    private lateinit var btnApplyPreset: Button
    private lateinit var btnSavePreset: Button
    private lateinit var btnDeletePreset: Button
    private lateinit var btnResetAdjust: Button
    private lateinit var seekBrightness: SeekBar
    private lateinit var tvBrightnessVal: TextView
    private lateinit var seekContrast: SeekBar
    private lateinit var tvContrastVal: TextView
    private lateinit var seekSaturation: SeekBar
    private lateinit var tvSaturationVal: TextView
    private lateinit var seekLightness: SeekBar
    private lateinit var tvLightnessVal: TextView
    private lateinit var seekShadows: SeekBar
    private lateinit var tvShadowsVal: TextView
    private lateinit var seekHighlights: SeekBar
    private lateinit var tvHighlightsVal: TextView
    private lateinit var seekWarmth: SeekBar
    private lateinit var tvWarmthVal: TextView
    private lateinit var seekTint: SeekBar
    private lateinit var tvTintVal: TextView
    private lateinit var seekHue: SeekBar
    private lateinit var tvHueVal: TextView

    private lateinit var headerOverlay: LinearLayout
    private lateinit var arrowOverlay: TextView
    private lateinit var contentOverlay: LinearLayout
    private lateinit var etOverlayText: EditText
    private lateinit var spinnerTextColor: Spinner
    private lateinit var seekTextSize: SeekBar
    private lateinit var tvTextSizeVal: TextView
    private lateinit var switchTextBg: SwitchCompat
    private lateinit var btnPickOverlayImg: Button
    private lateinit var btnClearOverlayImg: Button
    private lateinit var tvOverlayImgName: TextView
    private lateinit var seekOverlayScale: SeekBar
    private lateinit var tvOverlayScaleVal: TextView
    private lateinit var spinnerOverlayPos: Spinner
    private lateinit var seekOverlayAlpha: SeekBar
    private lateinit var tvOverlayAlphaVal: TextView

    private lateinit var headerMusic: LinearLayout
    private lateinit var arrowMusic: TextView
    private lateinit var contentMusic: LinearLayout
    private lateinit var btnPickMusic: Button
    private lateinit var btnClearMusic: Button
    private lateinit var tvMusicName: TextView
    private lateinit var seekVideoVol: SeekBar
    private lateinit var tvVideoVolVal: TextView
    private lateinit var seekMusicVol: SeekBar
    private lateinit var tvMusicVolVal: TextView

    private lateinit var btnExport: Button
    private lateinit var btnCancelExport: Button
    private lateinit var progressBar: ProgressBar
    private lateinit var tvProgress: TextView
    private lateinit var tvResultInfo: TextView
    private lateinit var btnSaveToGallery: Button
    private lateinit var btnShareVideo: Button

    private var selectedVideoUri: Uri? = null
    private var currentDraftFile: File? = null
    private var isBaseAlreadyCut: Boolean = false
    private var saveToGalleryAfterExport: Boolean = false
    private var lastAutoPromptedUrl: String = ""

    private var videoDurationMs: Long = 0L
    private var videoWidth: Int = 1080
    private var videoHeight: Int = 1920
    private var videoBitrate: Int = 8_000_000

    private var overlayImgUri: Uri? = null
    private var musicUri: Uri? = null

    private var exoPlayer: ExoPlayer? = null
    private var loudnessEnhancer: LoudnessEnhancer? = null
    private var musicPreviewPlayer: MediaPlayer? = null
    private var isCompareBefore: Boolean = false

    private var activeTransformer: Transformer? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private val bgExecutor = Executors.newSingleThreadExecutor()
    @Volatile
    private var ytEngineReady = false
    private var progressRunnable: Runnable? = null
    private var previewRefreshRunnable: Runnable? = null

    private lateinit var presetManager: PresetManager
    private var presetsList: List<AdjustPreset> = emptyList()

    private val textColorNames = arrayOf("White", "Yellow", "Red", "Cyan", "Green", "Black")
    private val textColorValues = intArrayOf(
        Color.WHITE, Color.YELLOW, Color.parseColor("#FF4444"),
        Color.CYAN, Color.parseColor("#22C55E"), Color.BLACK
    )
    private val posOptions = arrayOf(
        "Bottom Center", "Top Center", "Center",
        "Top Left", "Top Right", "Bottom Left", "Bottom Right"
    )

    private val pickVideoGalleryLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        val uri = res.data?.data
        if (res.resultCode == RESULT_OK && uri != null) {
            isBaseAlreadyCut = false
            currentDraftFile = null
            onVideoPicked(uri)
        }
    }

    private val pickVideoFallbackLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            isBaseAlreadyCut = false
            currentDraftFile = null
            onVideoPicked(uri)
        }
    }

    private val pickImageGalleryLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        val uri = res.data?.data
        if (res.resultCode == RESULT_OK && uri != null) onOverlayImagePicked(uri)
    }

    private val pickImageFallbackLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) onOverlayImagePicked(uri)
    }

    private val pickMusicLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            musicUri = uri
            tvMusicName.text = "Music: " + getDisplayName(uri)
            prepareMusicPreview(uri)
        }
    }

    private val storagePermLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) onGallerySaveRequested() else toast("Gallery mein save karne ke liye storage permission chahiye")
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        presetManager = PresetManager(this)
        bindViews()
        setupSpinners()
        loadPresetsSpinner()
        initPlayer()
        initYouTubeEngineAsync()
        setupListeners()
        updateStorageUi()
        updateActiveAdjustsSummary()
        handleIncomingShareIntent(intent)
        UpdateManager.checkForMandatoryUpdate(this)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingShareIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        updateStorageUi()
        UpdateManager.checkForMandatoryUpdate(this)
    }

    private fun bindViews() {
        tvStorageInfo = findViewById(R.id.tvStorageInfo)
        btnCleanStorage = findViewById(R.id.btnCleanStorage)

        etYoutubeUrl = findViewById(R.id.etYoutubeUrl)
        btnPasteUrl = findViewById(R.id.btnPasteUrl)
        btnDownloadYt = findViewById(R.id.btnDownloadYt)
        ytProgressLayout = findViewById(R.id.ytProgressLayout)
        ytProgressBar = findViewById(R.id.ytProgressBar)
        tvYtStatus = findViewById(R.id.tvYtStatus)

        btnPickVideo = findViewById(R.id.btnPickVideo)
        btnAppDrafts = findViewById(R.id.btnAppDrafts)
        tvVideoInfo = findViewById(R.id.tvVideoInfo)
        previewSection = findViewById(R.id.previewSection)
        playerView = findViewById(R.id.playerView)
        tvCompareBadge = findViewById(R.id.tvCompareBadge)
        tvActiveAdjusts = findViewById(R.id.tvActiveAdjusts)
        btnPreviewPlay = findViewById(R.id.btnPreviewPlay)
        btnCompare = findViewById(R.id.btnCompare)

        headerAdjust = findViewById(R.id.headerAdjust)
        arrowAdjust = findViewById(R.id.arrowAdjust)
        contentAdjust = findViewById(R.id.contentAdjust)
        spinnerPresets = findViewById(R.id.spinnerPresets)
        btnApplyPreset = findViewById(R.id.btnApplyPreset)
        btnSavePreset = findViewById(R.id.btnSavePreset)
        btnDeletePreset = findViewById(R.id.btnDeletePreset)
        btnResetAdjust = findViewById(R.id.btnResetAdjust)
        seekBrightness = findViewById(R.id.seekBrightness)
        tvBrightnessVal = findViewById(R.id.tvBrightnessVal)
        seekContrast = findViewById(R.id.seekContrast)
        tvContrastVal = findViewById(R.id.tvContrastVal)
        seekSaturation = findViewById(R.id.seekSaturation)
        tvSaturationVal = findViewById(R.id.tvSaturationVal)
        seekLightness = findViewById(R.id.seekLightness)
        tvLightnessVal = findViewById(R.id.tvLightnessVal)
        seekShadows = findViewById(R.id.seekShadows)
        tvShadowsVal = findViewById(R.id.tvShadowsVal)
        seekHighlights = findViewById(R.id.seekHighlights)
        tvHighlightsVal = findViewById(R.id.tvHighlightsVal)
        seekWarmth = findViewById(R.id.seekWarmth)
        tvWarmthVal = findViewById(R.id.tvWarmthVal)
        seekTint = findViewById(R.id.seekTint)
        tvTintVal = findViewById(R.id.tvTintVal)
        seekHue = findViewById(R.id.seekHue)
        tvHueVal = findViewById(R.id.tvHueVal)

        headerOverlay = findViewById(R.id.headerOverlay)
        arrowOverlay = findViewById(R.id.arrowOverlay)
        contentOverlay = findViewById(R.id.contentOverlay)
        etOverlayText = findViewById(R.id.etOverlayText)
        spinnerTextColor = findViewById(R.id.spinnerTextColor)
        seekTextSize = findViewById(R.id.seekTextSize)
        tvTextSizeVal = findViewById(R.id.tvTextSizeVal)
        switchTextBg = findViewById(R.id.switchTextBg)
        btnPickOverlayImg = findViewById(R.id.btnPickOverlayImg)
        btnClearOverlayImg = findViewById(R.id.btnClearOverlayImg)
        tvOverlayImgName = findViewById(R.id.tvOverlayImgName)
        seekOverlayScale = findViewById(R.id.seekOverlayScale)
        tvOverlayScaleVal = findViewById(R.id.tvOverlayScaleVal)
        spinnerOverlayPos = findViewById(R.id.spinnerOverlayPos)
        seekOverlayAlpha = findViewById(R.id.seekOverlayAlpha)
        tvOverlayAlphaVal = findViewById(R.id.tvOverlayAlphaVal)

        headerMusic = findViewById(R.id.headerMusic)
        arrowMusic = findViewById(R.id.arrowMusic)
        contentMusic = findViewById(R.id.contentMusic)
        btnPickMusic = findViewById(R.id.btnPickMusic)
        btnClearMusic = findViewById(R.id.btnClearMusic)
        tvMusicName = findViewById(R.id.tvMusicName)
        seekVideoVol = findViewById(R.id.seekVideoVol)
        tvVideoVolVal = findViewById(R.id.tvVideoVolVal)
        seekMusicVol = findViewById(R.id.seekMusicVol)
        tvMusicVolVal = findViewById(R.id.tvMusicVolVal)

        btnExport = findViewById(R.id.btnExport)
        btnCancelExport = findViewById(R.id.btnCancelExport)
        progressBar = findViewById(R.id.progressBar)
        tvProgress = findViewById(R.id.tvProgress)
        tvResultInfo = findViewById(R.id.tvResultInfo)
        btnSaveToGallery = findViewById(R.id.btnSaveToGallery)
        btnShareVideo = findViewById(R.id.btnShareVideo)
    }

    private fun setupSpinners() {
        spinnerTextColor.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, textColorNames)
        spinnerOverlayPos.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, posOptions)
    }

    private fun loadPresetsSpinner() {
        presetsList = presetManager.getCustomPresets()
        val names = if (presetsList.isEmpty()) {
            listOf("Abhi koi saved preset nahi hai")
        } else {
            presetsList.map { it.name }
        }
        spinnerPresets.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, names)
    }

    private fun initPlayer() {
        val player = ExoPlayer.Builder(this).build()
        player.repeatMode = Player.REPEAT_MODE_ONE
        player.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                btnPreviewPlay.text = if (isPlaying) "Pause Preview" else "Play Preview"
                syncMusicPlayback(isPlaying)
            }

            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                setupLoudnessEnhancer(audioSessionId)
            }
        })
        exoPlayer = player
        playerView.useController = false
        playerView.player = player
        playerView.setOnClickListener {
            val p = exoPlayer ?: return@setOnClickListener
            if (p.isPlaying) p.pause() else p.play()
        }
    }

    private fun setupLoudnessEnhancer(sessionId: Int) {
        try { loudnessEnhancer?.release() } catch (_: Exception) {}
        loudnessEnhancer = null
        if (sessionId != C.AUDIO_SESSION_ID_UNSET && sessionId != 0) {
            try {
                loudnessEnhancer = LoudnessEnhancer(sessionId)
                applyPreviewVolume()
            } catch (_: Exception) {}
        }
    }

    private fun applyPreviewVolume() {
        val p = exoPlayer ?: return
        if (isCompareBefore) {
            p.volume = 1f
            try { loudnessEnhancer?.enabled = false } catch (_: Exception) {}
            return
        }
        val vol = seekVideoVol.progress / 100f
        if (vol <= 1f) {
            p.volume = vol
            try { loudnessEnhancer?.enabled = false } catch (_: Exception) {}
        } else {
            p.volume = 1f
            try {
                val gainMb = (2000.0 * log10(vol.toDouble())).roundToInt().coerceIn(0, 1500)
                loudnessEnhancer?.setTargetGain(gainMb)
                loudnessEnhancer?.enabled = true
            } catch (_: Exception) {}
        }
    }

    @Synchronized
    private fun ensureYouTubeEngineBlocking() {
        if (ytEngineReady) return
        YoutubeDL.getInstance().init(applicationContext)
        FFmpeg.getInstance().init(applicationContext)
        ytEngineReady = true
    }

    private fun initYouTubeEngineAsync() {
        bgExecutor.execute {
            try {
                ensureYouTubeEngineBlocking()
            } catch (_: Exception) {
            }
        }
    }

    private fun handleIncomingShareIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            val shared = intent.getStringExtra(Intent.EXTRA_TEXT) ?: return
            val cleanUrl = extractYoutubeUrl(shared)
            if (cleanUrl.contains("youtube.com") || cleanUrl.contains("youtu.be")) {
                lastAutoPromptedUrl = cleanUrl
                etYoutubeUrl.setText(cleanUrl)
                showQualityDialogAndDownload(cleanUrl)
            }
        }
    }

    private fun extractYoutubeUrl(raw: String): String {
        val urlRegex = Regex("(https?://(?:www\\.|m\\.)?(?:youtube\\.com|youtu\\.be)/\\S+)")
        return urlRegex.find(raw)?.value ?: raw.trim()
    }

    private fun normalizeYoutubeUrl(rawUrl: String): String {
        val shortsRegex = Regex("(?:youtube\\.com/shorts/)([A-Za-z0-9_-]{6,})")
        shortsRegex.find(rawUrl)?.groupValues?.getOrNull(1)?.let { id ->
            return "https://www.youtube.com/watch?v=$id"
        }
        val shortLinkRegex = Regex("(?:youtu\\.be/)([A-Za-z0-9_-]{6,})")
        shortLinkRegex.find(rawUrl)?.groupValues?.getOrNull(1)?.let { id ->
            return "https://www.youtube.com/watch?v=$id"
        }
        return rawUrl
    }

    private fun setupCollapsible(header: LinearLayout, content: LinearLayout, arrow: TextView) {
        header.setOnClickListener {
            val opening = content.visibility != View.VISIBLE
            content.visibility = if (opening) View.VISIBLE else View.GONE
            arrow.text = if (opening) "▲" else "▼"
        }
    }

    private fun setupListeners() {
        setupCollapsible(headerAdjust, contentAdjust, arrowAdjust)
        setupCollapsible(headerOverlay, contentOverlay, arrowOverlay)
        setupCollapsible(headerMusic, contentMusic, arrowMusic)

        btnCleanStorage.setOnClickListener { showStorageCleanupDialog() }

        etYoutubeUrl.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) {
                val raw = s?.toString() ?: return
                val cleanUrl = extractYoutubeUrl(raw)
                if ((cleanUrl.contains("youtube.com/") || cleanUrl.contains("youtu.be/")) &&
                    cleanUrl != lastAutoPromptedUrl
                ) {
                    lastAutoPromptedUrl = cleanUrl
                    showQualityDialogAndDownload(cleanUrl)
                }
            }
            override fun beforeTextChanged(s: CharSequence?, st: Int, c: Int, a: Int) {}
            override fun onTextChanged(s: CharSequence?, st: Int, b: Int, c: Int) {}
        })

        btnPasteUrl.setOnClickListener {
            val cb = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            val clipText = cb.primaryClip?.getItemAt(0)?.text?.toString() ?: ""
            val cleanUrl = extractYoutubeUrl(clipText)
            if (cleanUrl.contains("youtube.com") || cleanUrl.contains("youtu.be")) {
                lastAutoPromptedUrl = cleanUrl
                etYoutubeUrl.setText(cleanUrl)
                showQualityDialogAndDownload(cleanUrl)
            } else if (cleanUrl.isNotBlank()) {
                etYoutubeUrl.setText(cleanUrl)
                toast("Valid YouTube link paste karein")
            } else {
                toast("Clipboard khaali hai")
            }
        }

        btnDownloadYt.setOnClickListener {
            val url = extractYoutubeUrl(etYoutubeUrl.text.toString())
            if (url.isEmpty() || (!url.contains("youtube.com") && !url.contains("youtu.be"))) {
                toast("Valid YouTube Video Link daalein!")
                return@setOnClickListener
            }
            lastAutoPromptedUrl = url
            showQualityDialogAndDownload(url)
        }

        btnPickVideo.setOnClickListener {
            try {
                val intent = Intent(Intent.ACTION_PICK, MediaStore.Video.Media.EXTERNAL_CONTENT_URI)
                intent.type = "video/*"
                pickVideoGalleryLauncher.launch(intent)
            } catch (_: Exception) {
                pickVideoFallbackLauncher.launch(arrayOf("video/*"))
            }
        }

        btnAppDrafts.setOnClickListener { showInAppVideosDialog() }

        btnPreviewPlay.setOnClickListener {
            val p = exoPlayer ?: return@setOnClickListener
            if (p.isPlaying) {
                p.pause()
            } else {
                if (p.playbackState == Player.STATE_ENDED) p.seekTo(0)
                p.play()
            }
        }

        btnCompare.setOnClickListener {
            isCompareBefore = !isCompareBefore
            updateCompareUi()
            refreshPreview(forceSeek = false)
        }

        btnApplyPreset.setOnClickListener {
            if (presetsList.isEmpty()) {
                toast("Pehle apna ek preset bana kar Save karein!")
                return@setOnClickListener
            }
            val idx = spinnerPresets.selectedItemPosition
            if (idx in presetsList.indices) {
                applyPreset(presetsList[idx])
                toast("Applied: ${presetsList[idx].name}")
            }
        }

        btnSavePreset.setOnClickListener { showSavePresetDialog() }

        btnDeletePreset.setOnClickListener {
            if (presetsList.isEmpty()) return@setOnClickListener
            val idx = spinnerPresets.selectedItemPosition
            if (idx in presetsList.indices) {
                val p = presetsList[idx]
                presetManager.deleteCustomPreset(p.name)
                loadPresetsSpinner()
                toast("Deleted preset: ${p.name}")
            }
        }

        btnResetAdjust.setOnClickListener {
            resetAllAdjustments()
            isCompareBefore = false
            updateCompareUi()
            schedulePreviewRefresh(immediate = true)
        }

        val onSeek = { onUpdate: (Int) -> Unit, isAdjust: Boolean ->
            object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                    onUpdate(p)
                    if (isAdjust && fromUser) {
                        if (isCompareBefore) {
                            isCompareBefore = false
                            updateCompareUi()
                        }
                        updateActiveAdjustsSummary()
                        schedulePreviewRefresh(immediate = false)
                    }
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {
                    if (isAdjust) schedulePreviewRefresh(immediate = true)
                }
            }
        }

        seekBrightness.setOnSeekBarChangeListener(onSeek({ p -> tvBrightnessVal.text = "Brightness: ${p - 100}" }, true))
        seekContrast.setOnSeekBarChangeListener(onSeek({ p -> tvContrastVal.text = "Contrast: ${p - 100}" }, true))
        seekSaturation.setOnSeekBarChangeListener(onSeek({ p -> tvSaturationVal.text = "Saturation: ${p - 100}" }, true))
        seekLightness.setOnSeekBarChangeListener(onSeek({ p -> tvLightnessVal.text = "Exposure / Lightness: ${p - 100}" }, true))
        seekShadows.setOnSeekBarChangeListener(onSeek({ p -> tvShadowsVal.text = "Shadows: ${p - 50}" }, true))
        seekHighlights.setOnSeekBarChangeListener(onSeek({ p -> tvHighlightsVal.text = "Highlights: ${p - 50}" }, true))
        seekWarmth.setOnSeekBarChangeListener(onSeek({ p -> tvWarmthVal.text = "Warmth / Temperature: ${p - 50}" }, true))
        seekTint.setOnSeekBarChangeListener(onSeek({ p -> tvTintVal.text = "Tint (Green / Magenta): ${p - 50}" }, true))
        seekHue.setOnSeekBarChangeListener(onSeek({ p -> tvHueVal.text = "Hue / Color Shift: ${p - 180}°" }, true))

        etOverlayText.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) {
                isCompareBefore = false
                updateCompareUi()
                schedulePreviewRefresh(immediate = false)
            }
            override fun beforeTextChanged(s: CharSequence?, st: Int, c: Int, a: Int) {}
            override fun onTextChanged(s: CharSequence?, st: Int, b: Int, c: Int) {}
        })

        val itemSel = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(p: AdapterView<*>?, v: View?, pos: Int, id: Long) {
                isCompareBefore = false
                updateCompareUi()
                schedulePreviewRefresh(immediate = false)
            }
            override fun onNothingSelected(p: AdapterView<*>?) {}
        }
        spinnerTextColor.onItemSelectedListener = itemSel
        spinnerOverlayPos.onItemSelectedListener = itemSel
        switchTextBg.setOnCheckedChangeListener { _, _ ->
            isCompareBefore = false
            updateCompareUi()
            schedulePreviewRefresh(immediate = true)
        }

        seekTextSize.setOnSeekBarChangeListener(onSeek({ p -> tvTextSizeVal.text = "Text Size: ${p + 16}" }, true))
        seekOverlayScale.setOnSeekBarChangeListener(onSeek({ p -> tvOverlayScaleVal.text = "Image Overlay Size: ${p + 10}%" }, true))
        seekOverlayAlpha.setOnSeekBarChangeListener(onSeek({ p -> tvOverlayAlphaVal.text = "Overlay Opacity: ${p + 10}%" }, true))

        btnPickOverlayImg.setOnClickListener {
            try {
                val intent = Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI)
                intent.type = "image/*"
                pickImageGalleryLauncher.launch(intent)
            } catch (_: Exception) {
                pickImageFallbackLauncher.launch(arrayOf("image/*"))
            }
        }
        btnClearOverlayImg.setOnClickListener {
            overlayImgUri = null
            tvOverlayImgName.text = "No image overlay selected"
            schedulePreviewRefresh(immediate = true)
        }

        btnPickMusic.setOnClickListener { pickMusicLauncher.launch(arrayOf("audio/*")) }
        btnClearMusic.setOnClickListener {
            musicUri = null
            tvMusicName.text = "No music selected"
            releaseMusicPreview()
        }

        seekVideoVol.setOnSeekBarChangeListener(onSeek({ p ->
            tvVideoVolVal.text = "Original Video Volume (Boost up to 300%): $p%"
            applyPreviewVolume()
            updateActiveAdjustsSummary()
        }, false))
        seekMusicVol.setOnSeekBarChangeListener(onSeek({ p ->
            tvMusicVolVal.text = "Music Volume: $p%"
            val mv = (p / 100f).coerceAtMost(1f)
            if (!isCompareBefore) musicPreviewPlayer?.setVolume(mv, mv)
        }, false))

        btnExport.setOnClickListener {
            if (selectedVideoUri == null) {
                toast("Pehle YouTube link dalein ya video select karein")
                return@setOnClickListener
            }
            saveToGalleryAfterExport = false
            startExportToPrivateStorage()
        }

        btnCancelExport.setOnClickListener { cancelExport() }

        btnSaveToGallery.setOnClickListener {
            if (selectedVideoUri == null && currentDraftFile == null) {
                toast("Pehle video select/download karein!")
                return@setOnClickListener
            }
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
                ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED
            ) {
                storagePermLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                return@setOnClickListener
            }
            onGallerySaveRequested()
        }

        btnShareVideo.setOnClickListener {
            val draft = currentDraftFile ?: return@setOnClickListener
            if (!draft.exists()) return@setOnClickListener
            val shareUri = FileProvider.getUriForFile(this, "$packageName.fileprovider", draft)
            val share = Intent(Intent.ACTION_SEND).apply {
                type = "video/mp4"
                putExtra(Intent.EXTRA_STREAM, shareUri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(Intent.createChooser(share, "Share Video"))
        }
    }

    private fun onGallerySaveRequested() {
        val draft = currentDraftFile
        if (isBaseAlreadyCut && draft != null && draft.exists() && !hasPendingEdits()) {
            saveFileToGallery(draft)
        } else {
            saveToGalleryAfterExport = true
            startExportToPrivateStorage()
        }
    }

    private fun showQualityDialogAndDownload(url: String) {
        val labels = arrayOf("1080p Full HD (Best)", "720p HD", "480p SD", "360p Low (Data Saver)")
        val heights = intArrayOf(1080, 720, 480, 360)

        AlertDialog.Builder(this)
            .setTitle("Quality Choose Karein (Direct App Mein Aayega)")
            .setItems(labels) { _, which ->
                startYouTubeDownloadAndAutoCut(normalizeYoutubeUrl(url), heights[which], labels[which])
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun runYtDlpAttempt(
        cleanUrl: String,
        maxHeight: Int,
        qualityLabel: String,
        outTemplate: String,
        playerClient: String?
    ) {
        val formatSpec =
            "bestvideo[height<=$maxHeight][ext=mp4]+bestaudio[ext=m4a]/" +
                "bestvideo[height<=$maxHeight]+bestaudio/" +
                "best[height<=$maxHeight]/best"

        val request = YoutubeDLRequest(cleanUrl).apply {
            addOption("-f", formatSpec)
            addOption("--merge-output-format", "mp4")
            addOption("--no-playlist")
            if (!playerClient.isNullOrBlank()) {
                addOption("--extractor-args", "youtube:player_client=$playerClient")
            }
            addOption("-o", outTemplate)
        }

        YoutubeDL.getInstance().execute(request) { progress, etaInSeconds, line ->
            mainHandler.post {
                if (progress >= 0) {
                    ytProgressBar.isIndeterminate = false
                    ytProgressBar.progress = progress.toInt().coerceIn(0, 100)
                    tvYtStatus.text = "Downloading ($qualityLabel): ${progress.toInt()}% • ETA ${etaInSeconds}s"
                } else if (!line.isNullOrBlank()) {
                    tvYtStatus.text = line.take(65)
                }
            }
        }
    }

    private fun startYouTubeDownloadAndAutoCut(url: String, maxHeight: Int, qualityLabel: String) {
        btnDownloadYt.isEnabled = false
        ytProgressLayout.visibility = View.VISIBLE
        ytProgressBar.isIndeterminate = true
        tvYtStatus.text = "Preparing $qualityLabel..."

        bgExecutor.execute {
            try {
                ensureYouTubeEngineBlocking()
                val outDir = StorageHelper.getDownloadsDir(this)
                val outTemplate = File(outDir, "yt_raw_${System.currentTimeMillis()}.%(ext)s").absolutePath

                var lastErr: Exception? = null
                val clients = listOf("android_vr,tv", "web_safari,mweb", null)

                for ((idx, client) in clients.withIndex()) {
                    try {
                        if (idx == 1) {
                            mainHandler.post { tvYtStatus.text = "Updating YouTube engine & retrying..." }
                            try { YoutubeDL.getInstance().updateYoutubeDL(applicationContext) } catch (_: Exception) {}
                        }
                        runYtDlpAttempt(url, maxHeight, qualityLabel, outTemplate, client)
                        lastErr = null
                        break
                    } catch (e: Exception) {
                        lastErr = e
                    }
                }

                if (lastErr != null) throw lastErr

                val rawFile = outDir.listFiles()
                    ?.filter { it.isFile && it.extension == "mp4" }
                    ?.maxByOrNull { it.lastModified() }

                mainHandler.post {
                    if (rawFile != null && rawFile.exists()) {
                        autoCut5SecondsImmediately(rawFile)
                    } else {
                        btnDownloadYt.isEnabled = true
                        ytProgressLayout.visibility = View.GONE
                        toast("Download failed — MP4 nahi mili")
                    }
                }
            } catch (e: Exception) {
                mainHandler.post {
                    btnDownloadYt.isEnabled = true
                    ytProgressLayout.visibility = View.GONE
                    toast("YouTube Download Error: ${e.message}")
                }
            }
        }
    }

    private fun autoCut5SecondsImmediately(rawFile: File) {
        val ret = MediaMetadataRetriever()
        var dur = 0L
        var br = 12_000_000
        try {
            ret.setDataSource(rawFile.absolutePath)
            dur = ret.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            val origBr = ret.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toIntOrNull() ?: 0
            if (origBr > 0) br = origBr.coerceIn(5_000_000, 28_000_000)
        } catch (_: Exception) {
        } finally {
            try { ret.release() } catch (_: Exception) {}
        }

        if (dur <= EXACT_CUT_MS) {
            rawFile.delete()
            btnDownloadYt.isEnabled = true
            ytProgressLayout.visibility = View.GONE
            toast("Video 5 seconds se chhota hai!")
            return
        }

        ytProgressBar.isIndeterminate = false
        ytProgressBar.progress = 0
        tvYtStatus.text = "Auto-Cutting exact 5.000s..."

        val cutFile = File(StorageHelper.getDraftsDir(this), "cut5s_${System.currentTimeMillis()}.mp4")
        val clippedItem = buildClippedMediaItem(Uri.fromFile(rawFile))
        val edited = EditedMediaItem.Builder(clippedItem).build()

        val encoderFactory = DefaultEncoderFactory.Builder(this)
            .setRequestedVideoEncoderSettings(VideoEncoderSettings.Builder().setBitrate(br).build())
            .build()

        val transformer = Transformer.Builder(this)
            .setEncoderFactory(encoderFactory)
            .addListener(object : Transformer.Listener {
                override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                    stopProgressPolling()
                    rawFile.delete()
                    btnDownloadYt.isEnabled = true
                    ytProgressLayout.visibility = View.GONE

                    currentDraftFile = cutFile
                    isBaseAlreadyCut = true
                    resetAllAdjustments()
                    updateStorageUi()
                    onVideoPicked(Uri.fromFile(cutFile))

                    btnSaveToGallery.visibility = View.VISIBLE
                    btnShareVideo.visibility = View.VISIBLE
                    tvResultInfo.visibility = View.VISIBLE
                    tvResultInfo.text = "5.000s Cut Ready! (Gallery mein ABHI SAVE NAHI hua — Adjust karein ya Save to Gallery dabayein)"
                    toast("Video app mein aa gaya! Upar preview mein dekhein.")
                }

                override fun onError(composition: Composition, exportResult: ExportResult, exportException: ExportException) {
                    stopProgressPolling()
                    cutFile.delete()
                    rawFile.delete()
                    btnDownloadYt.isEnabled = true
                    ytProgressLayout.visibility = View.GONE
                    updateStorageUi()
                    toast("Auto-cut error: ${exportException.message}")
                }
            })
            .build()

        activeTransformer = transformer
        transformer.start(edited, cutFile.absolutePath)

        val holder = ProgressHolder()
        val r = object : Runnable {
            override fun run() {
                if (activeTransformer !== transformer) return
                if (transformer.getProgress(holder) == Transformer.PROGRESS_STATE_AVAILABLE) {
                    val pct = holder.progress.coerceIn(0, 99)
                    ytProgressBar.progress = pct
                    tvYtStatus.text = "Auto-Cutting 5.000s... $pct%"
                }
                mainHandler.postDelayed(this, 200)
            }
        }
        progressRunnable = r
        mainHandler.postDelayed(r, 200)
    }

    private fun showInAppVideosDialog() {
        val files = StorageHelper.getStoredVideos(this)
        if (files.isEmpty()) {
            toast("App storage bilkul khaali hai")
            return
        }
        val names = files.map { f ->
            "${f.name} (${StorageHelper.formatBytes(f.length())})"
        }.toTypedArray()

        AlertDialog.Builder(this)
            .setTitle("My App Videos (Gallery Mein Nahi Hai)")
            .setItems(names) { _, idx ->
                val chosen = files[idx]
                AlertDialog.Builder(this)
                    .setTitle(chosen.name)
                    .setItems(arrayOf("Load & Adjust / Preview", "Save to Gallery", "Delete (Free Space)")) { _, action ->
                        when (action) {
                            0 -> {
                                currentDraftFile = chosen
                                isBaseAlreadyCut = chosen.parentFile?.name == "cut_drafts"
                                onVideoPicked(Uri.fromFile(chosen))
                                if (isBaseAlreadyCut) {
                                    btnSaveToGallery.visibility = View.VISIBLE
                                    btnShareVideo.visibility = View.VISIBLE
                                }
                            }
                            1 -> saveFileToGallery(chosen)
                            2 -> {
                                chosen.delete()
                                if (currentDraftFile == chosen) currentDraftFile = null
                                updateStorageUi()
                                toast("Deleted! Space free ho gaya.")
                            }
                        }
                    }
                    .show()
            }
            .setNegativeButton("Close", null)
            .show()
    }

    private fun showStorageCleanupDialog() {
        val dlSize = StorageHelper.getDirSizeBytes(StorageHelper.getDownloadsDir(this))
        val draftSize = StorageHelper.getDirSizeBytes(StorageHelper.getDraftsDir(this))
        val cacheSize = StorageHelper.getDirSizeBytes(cacheDir)
        val total = dlSize + draftSize + cacheSize

        val msg = "Total App Storage: ${StorageHelper.formatBytes(total)}\n\n" +
            "• Cut Videos (Drafts): ${StorageHelper.formatBytes(draftSize)}\n" +
            "• Temp Downloads: ${StorageHelper.formatBytes(dlSize)}\n" +
            "• App Cache: ${StorageHelper.formatBytes(cacheSize)}"

        AlertDialog.Builder(this)
            .setTitle("1-Tap Storage Khali Karein")
            .setMessage(msg)
            .setPositiveButton("Sab Khali Karein (${StorageHelper.formatBytes(total)})") { _, _ ->
                val freed = StorageHelper.clearEverything(this)
                currentDraftFile = null
                selectedVideoUri = null
                previewSection.visibility = View.GONE
                btnSaveToGallery.visibility = View.GONE
                btnShareVideo.visibility = View.GONE
                tvResultInfo.visibility = View.GONE
                tvVideoInfo.text = "Storage bilkul khali ho gaya!"
                updateStorageUi()
                toast("${StorageHelper.formatBytes(freed)} space khali ho gaya!")
            }
            .setNeutralButton("Sirf Cache + Temp") { _, _ ->
                val freed = StorageHelper.clearDownloads(this) + StorageHelper.clearCache(this)
                updateStorageUi()
                toast("${StorageHelper.formatBytes(freed)} space khali ho gaya!")
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun updateStorageUi() {
        val total = StorageHelper.getTotalAppMediaBytes(this)
        tvStorageInfo.text = "App Storage Used: ${StorageHelper.formatBytes(total)} (Tap Clean Space to empty)"
    }

    private fun resetAllAdjustments() {
        seekBrightness.progress = 100
        seekContrast.progress = 100
        seekSaturation.progress = 100
        seekLightness.progress = 100
        seekShadows.progress = 50
        seekHighlights.progress = 50
        seekWarmth.progress = 50
        seekTint.progress = 50
        seekHue.progress = 180
        updateActiveAdjustsSummary()
    }

    private fun applyPreset(p: AdjustPreset) {
        isCompareBefore = false
        updateCompareUi()
        seekBrightness.progress = p.brightness
        seekContrast.progress = p.contrast
        seekSaturation.progress = p.saturation
        seekLightness.progress = p.lightness
        seekShadows.progress = p.shadows
        seekHighlights.progress = p.highlights
        seekWarmth.progress = p.warmth
        seekTint.progress = p.tint
        seekHue.progress = p.hue
        updateActiveAdjustsSummary()
        schedulePreviewRefresh(immediate = true)
    }

    private fun showSavePresetDialog() {
        val input = EditText(this).apply {
            hint = "Preset ka naam likhein (e.g. Chandu Look 1)"
        }
        AlertDialog.Builder(this)
            .setTitle("Apna Preset Save Karein")
            .setView(input)
            .setPositiveButton("Save") { _, _ ->
                val name = input.text.toString().trim()
                if (name.isEmpty()) {
                    toast("Preset ka naam likhna zaroori hai")
                    return@setPositiveButton
                }
                val newPreset = AdjustPreset(
                    name = name,
                    brightness = seekBrightness.progress,
                    contrast = seekContrast.progress,
                    saturation = seekSaturation.progress,
                    lightness = seekLightness.progress,
                    shadows = seekShadows.progress,
                    highlights = seekHighlights.progress,
                    warmth = seekWarmth.progress,
                    tint = seekTint.progress,
                    hue = seekHue.progress
                )
                presetManager.saveCustomPreset(newPreset)
                loadPresetsSpinner()
                val pos = presetsList.indexOfFirst { it.name.equals(name, ignoreCase = true) }
                if (pos >= 0) spinnerPresets.setSelection(pos)
                toast("Aapka preset '$name' save ho gaya!")
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun updateActiveAdjustsSummary() {
        val parts = mutableListOf<String>()
        if (seekBrightness.progress != 100) parts.add("Brightness ${seekBrightness.progress - 100}")
        if (seekContrast.progress != 100) parts.add("Contrast ${seekContrast.progress - 100}")
        if (seekSaturation.progress != 100) parts.add("Saturation ${seekSaturation.progress - 100}")
        if (seekLightness.progress != 100) parts.add("Exposure ${seekLightness.progress - 100}")
        if (seekShadows.progress != 50) parts.add("Shadows ${seekShadows.progress - 50}")
        if (seekHighlights.progress != 50) parts.add("Highlights ${seekHighlights.progress - 50}")
        if (seekWarmth.progress != 50) parts.add("Warmth ${seekWarmth.progress - 50}")
        if (seekTint.progress != 50) parts.add("Tint ${seekTint.progress - 50}")
        if (seekHue.progress != 180) parts.add("Hue ${seekHue.progress - 180}°")
        if (seekVideoVol.progress != 100) parts.add("Sound ${seekVideoVol.progress}%")

        tvActiveAdjusts.text = if (parts.isEmpty()) {
            "Live Adjustments: None (Original)"
        } else {
            "Live Adjust: " + parts.joinToString(" • ")
        }
    }

    private fun hasPendingEdits(): Boolean {
        return seekBrightness.progress != 100 ||
            seekContrast.progress != 100 ||
            seekSaturation.progress != 100 ||
            seekLightness.progress != 100 ||
            seekShadows.progress != 50 ||
            seekHighlights.progress != 50 ||
            seekHue.progress != 180 ||
            seekWarmth.progress != 50 ||
            seekTint.progress != 50 ||
            etOverlayText.text.toString().trim().isNotEmpty() ||
            overlayImgUri != null ||
            musicUri != null ||
            seekVideoVol.progress != 100
    }

    private fun onOverlayImagePicked(uri: Uri) {
        overlayImgUri = uri
        tvOverlayImgName.text = "Image: " + getDisplayName(uri)
        isCompareBefore = false
        updateCompareUi()
        schedulePreviewRefresh(immediate = true)
    }

    private fun adjustPlayerPreviewHeight() {
        val dpHeight = if (videoHeight > videoWidth) 320 else 210
        val px = (dpHeight * resources.displayMetrics.density).roundToInt()
        val lp = playerView.layoutParams
        if (lp.height != px) {
            lp.height = px
            playerView.layoutParams = lp
        }
    }

    private fun onVideoPicked(uri: Uri) {
        selectedVideoUri = uri
        val ret = MediaMetadataRetriever()
        try {
            ret.setDataSource(this, uri)
            videoDurationMs = ret.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            val rawW = ret.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 1080
            val rawH = ret.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 1920
            val rot = ret.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            if (rot == 90 || rot == 270) {
                videoWidth = rawH
                videoHeight = rawW
            } else {
                videoWidth = rawW
                videoHeight = rawH
            }
            val origBr = ret.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toIntOrNull() ?: 0
            videoBitrate = if (origBr > 0) origBr.coerceIn(5_000_000, 28_000_000) else {
                if (videoWidth * videoHeight >= 1920 * 1080) 14_000_000 else 8_000_000
            }
        } catch (e: Exception) {
            toast("Could not read video: ${e.message}")
            return
        } finally {
            try { ret.release() } catch (_: Exception) {}
        }

        if (!isBaseAlreadyCut && videoDurationMs <= EXACT_CUT_MS) {
            tvVideoInfo.text = "Too short (${formatMs(videoDurationMs)}). Must be > 5.000s!"
            previewSection.visibility = View.GONE
            return
        }

        tvVideoInfo.text = if (isBaseAlreadyCut) {
            "5s Already Cut (${videoWidth}x${videoHeight}) • Ready Duration: ${formatMs(videoDurationMs)}"
        } else {
            val newDur = videoDurationMs - EXACT_CUT_MS
            "Original: ${formatMs(videoDurationMs)} (${videoWidth}x${videoHeight}) -> 5s Cut Output: ${formatMs(newDur)}"
        }

        adjustPlayerPreviewHeight()
        isCompareBefore = false
        updateCompareUi()
        previewSection.visibility = View.VISIBLE
        refreshPreview(forceSeek = true)
    }

    private fun updateCompareUi() {
        if (isCompareBefore) {
            tvCompareBadge.text = "SHOWING: ORIGINAL (Before)"
            tvCompareBadge.setTextColor(Color.parseColor("#F59E0B"))
            btnCompare.text = "Show Edited (After)"
            applyPreviewVolume()
            musicPreviewPlayer?.pause()
        } else {
            tvCompareBadge.text = "SHOWING: EDITED (Live Adjust)"
            tvCompareBadge.setTextColor(Color.parseColor("#22D3EE"))
            btnCompare.text = "Show Original (Before)"
            applyPreviewVolume()
            if (exoPlayer?.isPlaying == true) syncMusicPlayback(true)
        }
    }

    private fun schedulePreviewRefresh(immediate: Boolean) {
        if (selectedVideoUri == null) return
        if (!isBaseAlreadyCut && videoDurationMs <= EXACT_CUT_MS) return
        previewRefreshRunnable?.let { mainHandler.removeCallbacks(it) }
        val r = Runnable { refreshPreview(forceSeek = false) }
        previewRefreshRunnable = r
        mainHandler.postDelayed(r, if (immediate) 80L else 200L)
    }

    private fun refreshPreview(forceSeek: Boolean) {
        val uri = selectedVideoUri ?: return
        val p = exoPlayer ?: return
        val pos = if (forceSeek) 0L else max(0L, p.currentPosition)
        val shouldPlay = if (forceSeek) true else p.isPlaying

        p.stop()
        p.clearMediaItems()
        p.setVideoEffects(if (isCompareBefore) emptyList() else buildVideoEffects())
        val item = if (isBaseAlreadyCut) MediaItem.fromUri(uri) else buildClippedMediaItem(uri)
        p.setMediaItem(item)
        p.seekTo(pos)
        p.prepare()
        applyPreviewVolume()
        p.playWhenReady = shouldPlay
    }

    private fun buildClippedMediaItem(uri: Uri): MediaItem {
        return MediaItem.Builder()
            .setUri(uri)
            .setClippingConfiguration(
                MediaItem.ClippingConfiguration.Builder()
                    .setStartPositionMs(EXACT_CUT_MS)
                    .build()
            )
            .build()
    }

    private fun prepareMusicPreview(uri: Uri) {
        releaseMusicPreview()
        try {
            val mp = MediaPlayer()
            mp.setDataSource(this, uri)
            mp.isLooping = true
            val v = (seekMusicVol.progress / 100f).coerceAtMost(1f)
            mp.setVolume(v, v)
            mp.prepare()
            musicPreviewPlayer = mp
            if (exoPlayer?.isPlaying == true && !isCompareBefore) mp.start()
        } catch (_: Exception) {
            releaseMusicPreview()
        }
    }

    private fun syncMusicPlayback(playing: Boolean) {
        val mp = musicPreviewPlayer ?: return
        try {
            if (playing && !isCompareBefore) {
                val v = (seekMusicVol.progress / 100f).coerceAtMost(1f)
                mp.setVolume(v, v)
                if (!mp.isPlaying) mp.start()
            } else {
                if (mp.isPlaying) mp.pause()
            }
        } catch (_: Exception) {}
    }

    private fun releaseMusicPreview() {
        try {
            musicPreviewPlayer?.stop()
            musicPreviewPlayer?.release()
        } catch (_: Exception) {}
        musicPreviewPlayer = null
    }

    private fun buildVideoEffects(): List<Effect> {
        val videoEffects = mutableListOf<Effect>()

        val shadows = (seekShadows.progress - 50) / 100f
        val highlights = (seekHighlights.progress - 50) / 100f

        val br = ((seekBrightness.progress - 100) / 150f) + (shadows * 0.25f)
        if (abs(br) > 0.005f) videoEffects.add(Brightness(br.coerceIn(-0.8f, 0.8f)))

        val ct = ((seekContrast.progress - 100) / 120f) - (shadows * 0.15f) + (highlights * 0.18f)
        if (abs(ct) > 0.005f) videoEffects.add(Contrast(ct.coerceIn(-0.8f, 0.8f)))

        val sat = (seekSaturation.progress - 100).toFloat()
        val light = ((seekLightness.progress - 100) * 0.6f) + (highlights * 28f) + (shadows * 12f)
        val hue = (seekHue.progress - 180).toFloat()
        if (abs(sat) > 0.1f || abs(light) > 0.1f || abs(hue) > 0.1f) {
            videoEffects.add(
                HslAdjustment.Builder()
                    .adjustHue(hue)
                    .adjustSaturation(sat)
                    .adjustLightness(light.coerceIn(-100f, 100f))
                    .build()
            )
        }

        val warmth = (seekWarmth.progress - 50) / 140f
        val tint = (seekTint.progress - 50) / 140f
        if (abs(warmth) > 0.005f || abs(tint) > 0.005f) {
            videoEffects.add(
                RgbAdjustment.Builder()
                    .setRedScale((1f + warmth + tint * 0.35f).coerceIn(0.4f, 1.6f))
                    .setGreenScale((1f - tint * 0.65f).coerceIn(0.4f, 1.6f))
                    .setBlueScale((1f - warmth + tint * 0.35f).coerceIn(0.4f, 1.6f))
                    .build()
            )
        }

        val overlayBmp = buildOverlayBitmap()
        if (overlayBmp != null) {
            videoEffects.add(OverlayEffect(ImmutableList.of(BitmapOverlay.createStaticBitmapOverlay(overlayBmp))))
        }
        return videoEffects
    }

    private fun buildOverlayBitmap(): Bitmap? {
        val text = etOverlayText.text.toString().trim()
        val hasImg = overlayImgUri != null
        if (text.isEmpty() && !hasImg) return null

        val maxSide = 1280f
        val scaleFactor = min(1f, maxSide / max(videoWidth, videoHeight).toFloat())
        val cw = max(320, (videoWidth * scaleFactor).roundToInt())
        val ch = max(320, (videoHeight * scaleFactor).roundToInt())

        val outBmp = Bitmap.createBitmap(cw, ch, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(outBmp)
        val alphaInt = (((seekOverlayAlpha.progress + 10) / 100f) * 255f).roundToInt().coerceIn(25, 255)
        val posIdx = spinnerOverlayPos.selectedItemPosition
        val margin = cw * 0.04f

        if (hasImg && overlayImgUri != null) {
            try {
                contentResolver.openInputStream(overlayImgUri!!)?.use { stream ->
                    val src = BitmapFactory.decodeStream(stream)
                    if (src != null) {
                        val targetW = cw * ((seekOverlayScale.progress + 10) / 100f)
                        val targetH = targetW * (src.height.toFloat() / max(1, src.width).toFloat())
                        val (lx, ty) = computeCoords(posIdx, cw.toFloat(), ch.toFloat(), targetW, targetH, margin)
                        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                            alpha = alphaInt
                        }
                        canvas.drawBitmap(src, null, RectF(lx, ty, lx + targetW, ty + targetH), paint)
                        src.recycle()
                    }
                }
            } catch (_: Exception) {}
        }

        if (text.isNotEmpty()) {
            val textSizePx = (seekTextSize.progress + 16) * (cw / 720f)
            val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = textColorValues[spinnerTextColor.selectedItemPosition]
                textSize = textSizePx
                typeface = Typeface.DEFAULT_BOLD
                alpha = alphaInt
                setShadowLayer(4f, 2f, 2f, Color.argb(180, 0, 0, 0))
            }
            val lines = text.split("\n")
            val lineH = textPaint.fontSpacing
            var maxLineW = 0f
            for (ln in lines) maxLineW = max(maxLineW, textPaint.measureText(ln))
            val padX = textSizePx * 0.45f
            val padY = textSizePx * 0.3f
            val boxW = maxLineW + padX * 2f
            val boxH = lineH * lines.size + padY * 2f

            val (bx, by) = computeCoords(posIdx, cw.toFloat(), ch.toFloat(), boxW, boxH, margin)
            if (switchTextBg.isChecked) {
                val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.BLACK
                    alpha = (alphaInt * 0.65f).roundToInt()
                }
                canvas.drawRoundRect(RectF(bx, by, bx + boxW, by + boxH), 14f, 14f, bgPaint)
            }
            var curY = by + padY - textPaint.ascent()
            for (ln in lines) {
                canvas.drawText(ln, bx + padX, curY, textPaint)
                curY += lineH
            }
        }
        return outBmp
    }

    private fun computeCoords(posIdx: Int, cw: Float, ch: Float, w: Float, h: Float, margin: Float): Pair<Float, Float> {
        val x = when (posIdx) {
            3, 5 -> margin
            4, 6 -> cw - w - margin
            else -> (cw - w) / 2f
        }
        val y = when (posIdx) {
            1, 3, 4 -> margin
            2 -> (ch - h) / 2f
            else -> ch - h - margin
        }
        return Pair(x.coerceIn(0f, max(0f, cw - w)), y.coerceIn(0f, max(0f, ch - h)))
    }

    private fun startExportToPrivateStorage() {
        val uri = selectedVideoUri ?: return
        exoPlayer?.pause()
        syncMusicPlayback(false)

        setExportUi(true)
        tvProgress.text = "Applying Adjustments & Sound Boost (${seekVideoVol.progress}%)..."
        progressBar.progress = 2

        val videoEffects = buildVideoEffects()
        val vidVol = seekVideoVol.progress / 100f
        val videoAudioProcs = if (abs(vidVol - 1.0f) > 0.01f) {
            listOf<AudioProcessor>(VolumeAudioProcessor(vidVol))
        } else {
            emptyList()
        }

        val mediaItem = if (isBaseAlreadyCut) MediaItem.fromUri(uri) else buildClippedMediaItem(uri)
        val editedVideo = EditedMediaItem.Builder(mediaItem)
            .setEffects(Effects(videoAudioProcs, videoEffects))
            .build()

        val draftFile = File(StorageHelper.getDraftsDir(this), "edited_${System.currentTimeMillis()}.mp4")

        val encoderFactory = DefaultEncoderFactory.Builder(this)
            .setRequestedVideoEncoderSettings(VideoEncoderSettings.Builder().setBitrate(videoBitrate).build())
            .build()

        val transformer = Transformer.Builder(this)
            .setEncoderFactory(encoderFactory)
            .addListener(object : Transformer.Listener {
                override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                    stopProgressPolling()
                    if (isBaseAlreadyCut && currentDraftFile != null && currentDraftFile != draftFile) {
                        currentDraftFile?.delete()
                    }
                    currentDraftFile = draftFile
                    isBaseAlreadyCut = true
                    onEditedDraftReady(draftFile)
                }

                override fun onError(composition: Composition, exportResult: ExportResult, exportException: ExportException) {
                    stopProgressPolling()
                    draftFile.delete()
                    setExportUi(false)
                    toast("Export Error: ${exportException.message}")
                }
            })
            .build()

        activeTransformer = transformer

        val mUri = musicUri
        if (mUri != null) {
            val trimmedDur = if (isBaseAlreadyCut) max(1000L, videoDurationMs) else max(1000L, videoDurationMs - EXACT_CUT_MS)
            val musicDur = getDurationMs(mUri)
            val musVol = seekMusicVol.progress / 100f
            val musicItems = mutableListOf<EditedMediaItem>()
            if (musicDur > 0L) {
                var covered = 0L
                while (covered < trimmedDur) {
                    val rem = trimmedDur - covered
                    val itemBuilder = MediaItem.Builder().setUri(mUri)
                    if (rem < musicDur) {
                        itemBuilder.setClippingConfiguration(
                            MediaItem.ClippingConfiguration.Builder().setEndPositionMs(rem).build()
                        )
                    }
                    val eMusic = EditedMediaItem.Builder(itemBuilder.build())
                        .setEffects(Effects(listOf(VolumeAudioProcessor(musVol)), emptyList()))
                        .build()
                    musicItems.add(eMusic)
                    covered += min(musicDur, rem)
                }
            }
            if (musicItems.isNotEmpty()) {
                val composition = Composition.Builder(
                    listOf(EditedMediaItemSequence(editedVideo), EditedMediaItemSequence(musicItems))
                ).build()
                transformer.start(composition, draftFile.absolutePath)
            } else {
                transformer.start(editedVideo, draftFile.absolutePath)
            }
        } else {
            transformer.start(editedVideo, draftFile.absolutePath)
        }

        startProgressPolling(transformer)
    }

    private fun onEditedDraftReady(draftFile: File) {
        updateStorageUi()
        setExportUi(false)
        progressBar.visibility = View.VISIBLE
        progressBar.progress = 100
        tvProgress.visibility = View.VISIBLE
        tvResultInfo.visibility = View.VISIBLE
        btnSaveToGallery.visibility = View.VISIBLE
        btnShareVideo.visibility = View.VISIBLE

        resetAllAdjustments()
        onVideoPicked(Uri.fromFile(draftFile))

        if (saveToGalleryAfterExport) {
            saveToGalleryAfterExport = false
            saveFileToGallery(draftFile)
        } else {
            tvProgress.text = "Edits App ke andar Save ho gaye! (Gallery mein ABHI SAVE NAHI hua)"
            tvResultInfo.text = "Final Size: ${StorageHelper.formatBytes(draftFile.length())} | Save karne ke liye neeche button dabayein"
            toast("App mein save ho gaya! Gallery ke liye 'SAVE TO GALLERY' dabayein.")
        }
    }

    private fun saveFileToGallery(file: File) {
        if (!file.exists()) {
            toast("Video file nahi mili")
            return
        }
        val outName = "VideoCutter_Chandu_${System.currentTimeMillis()}.mp4"
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val cv = ContentValues().apply {
                    put(MediaStore.Video.Media.DISPLAY_NAME, outName)
                    put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                    put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/VideoCutter")
                    put(MediaStore.Video.Media.IS_PENDING, 1)
                }
                val uri = contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, cv)
                if (uri != null) {
                    contentResolver.openOutputStream(uri)?.use { out ->
                        FileInputStream(file).use { inp -> inp.copyTo(out) }
                    }
                    cv.clear()
                    cv.put(MediaStore.Video.Media.IS_PENDING, 0)
                    contentResolver.update(uri, cv, null, null)
                }
            } else {
                @Suppress("DEPRECATION")
                val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES), "VideoCutter")
                if (!dir.exists()) dir.mkdirs()
                val dest = File(dir, outName)
                FileInputStream(file).use { inp ->
                    FileOutputStream(dest).use { out -> inp.copyTo(out) }
                }
                MediaScannerConnection.scanFile(this, arrayOf(dest.absolutePath), arrayOf("video/mp4"), null)
            }

            tvProgress.text = "Saved to Gallery -> Movies/VideoCutter!"
            AlertDialog.Builder(this)
                .setTitle("Gallery Mein Save Ho Gaya!")
                .setMessage("Video Movies/VideoCutter mein save ho chuka hai.\n\nKya aap app ka internal storage abhi khali karna chahte hain?")
                .setPositiveButton("Haan, Space Khali Karein") { _, _ ->
                    val freed = StorageHelper.clearEverything(this)
                    currentDraftFile = null
                    selectedVideoUri = null
                    previewSection.visibility = View.GONE
                    btnSaveToGallery.visibility = View.GONE
                    btnShareVideo.visibility = View.GONE
                    updateStorageUi()
                    toast("${StorageHelper.formatBytes(freed)} khali ho gaya!")
                }
                .setNegativeButton("Nahi, App Mein Rakhein", null)
                .show()
        } catch (e: Exception) {
            toast("Gallery save failed: ${e.message}")
        }
    }

    private fun startProgressPolling(transformer: Transformer) {
        val holder = ProgressHolder()
        val r = object : Runnable {
            override fun run() {
                if (activeTransformer !== transformer) return
                val state = transformer.getProgress(holder)
                if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                    val pct = holder.progress.coerceIn(0, 99)
                    progressBar.progress = pct
                    tvProgress.text = "Applying Edits... $pct%"
                }
                mainHandler.postDelayed(this, 250)
            }
        }
        progressRunnable = r
        mainHandler.postDelayed(r, 250)
    }

    private fun stopProgressPolling() {
        progressRunnable?.let { mainHandler.removeCallbacks(it) }
        progressRunnable = null
        activeTransformer = null
    }

    private fun cancelExport() {
        stopProgressPolling()
        try { activeTransformer?.cancel() } catch (_: Exception) {}
        setExportUi(false)
        toast("Cancelled")
    }

    private fun setExportUi(running: Boolean) {
        btnExport.isEnabled = !running
        btnPickVideo.isEnabled = !running
        btnDownloadYt.isEnabled = !running
        btnSaveToGallery.isEnabled = !running
        btnCancelExport.visibility = if (running) View.VISIBLE else View.GONE
        progressBar.visibility = if (running) View.VISIBLE else View.GONE
        tvProgress.visibility = if (running) View.VISIBLE else View.GONE
    }

    private fun getDurationMs(uri: Uri): Long {
        val ret = MediaMetadataRetriever()
        return try {
            ret.setDataSource(this, uri)
            ret.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        } catch (_: Exception) {
            0L
        } finally {
            try { ret.release() } catch (_: Exception) {}
        }
    }

    private fun getDisplayName(uri: Uri): String {
        contentResolver.query(uri, null, null, null, null)?.use { c ->
            val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && c.moveToFirst()) return c.getString(idx) ?: "file"
        }
        return uri.lastPathSegment ?: "file"
    }

    private fun formatMs(ms: Long): String {
        val totalSec = ms / 1000L
        val mins = totalSec / 60L
        val secs = totalSec % 60L
        val remMs = ms % 1000L
        return String.format(Locale.US, "%02d:%02d.%03d", mins, secs, remMs)
    }

    private fun toast(msg: String) {
        Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
    }

    override fun onPause() {
        super.onPause()
        exoPlayer?.pause()
        syncMusicPlayback(false)
    }

    override fun onDestroy() {
        super.onDestroy()
        stopProgressPolling()
        previewRefreshRunnable?.let { mainHandler.removeCallbacks(it) }
        try { activeTransformer?.cancel() } catch (_: Exception) {}
        try { loudnessEnhancer?.release() } catch (_: Exception) {}
        exoPlayer?.release()
        exoPlayer = null
        releaseMusicPreview()
        bgExecutor.shutdownNow()
    }

    private class VolumeAudioProcessor(private val volume: Float) : BaseAudioProcessor() {
        override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
            if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT) {
                throw AudioProcessor.UnhandledAudioFormatException(inputAudioFormat)
            }
            return inputAudioFormat
        }

        override fun queueInput(inputBuffer: ByteBuffer) {
            val remaining = inputBuffer.remaining()
            if (remaining == 0) return
            val out = replaceOutputBuffer(remaining)
            while (inputBuffer.remaining() >= 2) {
                val sample = inputBuffer.getShort()
                val scaled = (sample * volume).roundToInt()
                    .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                    .toShort()
                out.putShort(scaled)
            }
            out.flip()
        }
    }
}