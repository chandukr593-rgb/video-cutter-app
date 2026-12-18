package com.videocutter.app

import android.Manifest
import android.annotation.SuppressLint
import android.content.*
import android.content.pm.PackageManager
import android.graphics.*
import android.media.*
import android.media.audiofx.LoudnessEnhancer
import android.net.Uri
import android.os.*
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.text.Editable
import android.text.TextWatcher
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.View
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SwitchCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.media3.common.*
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.*
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.transformer.*
import androidx.media3.ui.PlayerView
import com.google.common.collect.ImmutableList
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.util.Locale
import java.util.concurrent.Executors
import kotlin.math.*

data class YtQualityOption(
    val qualityPx: Int,
    val formatId: String,
    val fps: Int,
    val totalBytes: Long,
    val label: String,
    val isAvc: Boolean
)

@OptIn(UnstableApi::class)
class MainActivity : AppCompatActivity() {

    companion object { private const val EXACT_CUT_MS = 5000L }

    private lateinit var tvStorageInfo: TextView; private lateinit var btnCleanStorage: Button
    private lateinit var etYoutubeUrl: EditText; private lateinit var btnPasteUrl: Button; private lateinit var btnNextYt: Button
    private lateinit var qualLoadingBox: View; private lateinit var tvFetchingQualities: TextView
    private lateinit var ytProgressLayout: LinearLayout; private lateinit var ytProgressBar: ProgressBar; private lateinit var tvYtStatus: TextView
    private lateinit var btnPickVideo: Button; private lateinit var tvVideoInfo: TextView
    private lateinit var previewSection: View; private lateinit var playerView: PlayerView
    private lateinit var btnHoldCompareIcon: ImageButton; private lateinit var btnYtMetaIcon: ImageButton
    private lateinit var tvVideoTimePopup: TextView; private lateinit var tvCompareBadge: TextView
    private lateinit var tvDurationCompare: TextView; private lateinit var tvActiveAdjusts: TextView
    private lateinit var btnPreviewPlay: Button; private lateinit var btnCompare: Button; private lateinit var tvFooterVersion: TextView

    private lateinit var headerAdjust: LinearLayout; private lateinit var arrowAdjust: TextView; private lateinit var contentAdjust: LinearLayout
    private lateinit var spinnerPresets: Spinner; private lateinit var btnApplyPreset: Button; private lateinit var btnSavePreset: Button
    private lateinit var btnDeletePreset: Button; private lateinit var btnResetAdjust: Button
    private lateinit var seekBrightness: SeekBar; private lateinit var tvBrightnessVal: TextView
    private lateinit var seekContrast: SeekBar; private lateinit var tvContrastVal: TextView
    private lateinit var seekSaturation: SeekBar; private lateinit var tvSaturationVal: TextView
    private lateinit var seekLightness: SeekBar; private lateinit var tvLightnessVal: TextView
    private lateinit var seekShadows: SeekBar; private lateinit var tvShadowsVal: TextView
    private lateinit var seekHighlights: SeekBar; private lateinit var tvHighlightsVal: TextView
    private lateinit var seekWarmth: SeekBar; private lateinit var tvWarmthVal: TextView
    private lateinit var seekTint: SeekBar; private lateinit var tvTintVal: TextView
    private lateinit var seekHue: SeekBar; private lateinit var tvHueVal: TextView

    private lateinit var headerOverlay: LinearLayout; private lateinit var arrowOverlay: TextView; private lateinit var contentOverlay: LinearLayout
    private lateinit var etOverlayText: EditText; private lateinit var spinnerTextColor: Spinner
    private lateinit var seekTextSize: SeekBar; private lateinit var tvTextSizeVal: TextView; private lateinit var switchTextBg: SwitchCompat
    private lateinit var btnPickOverlayImg: Button; private lateinit var btnClearOverlayImg: Button; private lateinit var tvOverlayImgName: TextView
    private lateinit var seekOverlayScale: SeekBar; private lateinit var tvOverlayScaleVal: TextView
    private lateinit var spinnerOverlayPos: Spinner; private lateinit var seekOverlayAlpha: SeekBar; private lateinit var tvOverlayAlphaVal: TextView

    private lateinit var headerMusic: LinearLayout; private lateinit var arrowMusic: TextView; private lateinit var contentMusic: LinearLayout
    private lateinit var btnPickMusic: Button; private lateinit var btnClearMusic: Button; private lateinit var tvMusicName: TextView
    private lateinit var seekVideoVol: SeekBar; private lateinit var tvVideoVolVal: TextView
    private lateinit var seekMusicVol: SeekBar; private lateinit var tvMusicVolVal: TextView

    private lateinit var btnCancelExport: Button; private lateinit var progressBar: ProgressBar
    private lateinit var tvProgress: TextView; private lateinit var tvResultInfo: TextView
    private lateinit var btnSaveToGallery: Button; private lateinit var btnShareVideo: Button

    private var selectedVideoUri: Uri? = null; private var currentDraftFile: File? = null
    private var loadedYoutubeUrl = ""; private var pendingYoutubeUrl = ""
    private var isBusyYouTube = false; private var ignoreNextPresetSelect = true
    private var currentYtTitle = ""; private var currentYtDesc = ""
    private var originalDurationMs = 0L; private var videoDurationMs = 0L
    private var videoWidth = 1080; private var videoHeight = 1920; private var videoBitrate = 8_000_000
    private var overlayImgUri: Uri? = null; private var musicUri: Uri? = null

    private var exoPlayer: ExoPlayer? = null; private var loudnessEnhancer: LoudnessEnhancer? = null
    private var musicPreviewPlayer: MediaPlayer? = null; private var isCompareBefore = false; private var isHoldingVideoForBefore = false
    private var activeTransformer: Transformer? = null
    private val mainHandler = Handler(Looper.getMainLooper()); private val bgExecutor = Executors.newSingleThreadExecutor()
    @Volatile private var ytEngineReady = false; @Volatile private var smoothProgress = 0
    private var progressRunnable: Runnable? = null; private var previewRefreshRunnable: Runnable? = null
    private var ytTickerRunnable: Runnable? = null; private var hideTimePopupRunnable: Runnable? = null
    private lateinit var presetManager: PresetManager; private var presetsList: List<AdjustPreset> = emptyList()

    private val textColorNames = arrayOf("White", "Yellow", "Red", "Cyan", "Green", "Black")
    private val textColorValues = intArrayOf(Color.WHITE, Color.YELLOW, Color.parseColor("#FF4444"), Color.CYAN, Color.parseColor("#22C55E"), Color.BLACK)
    private val posOptions = arrayOf("Bottom Center", "Top Center", "Center", "Top Left", "Top Right", "Bottom Left", "Bottom Right")

    private val pickVideoGalleryLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        res.data?.data?.let { currentYtTitle = ""; currentYtDesc = ""; loadedYoutubeUrl = ""; updateNextButtonState(); autoCut5sOnLoad(it, null, 0) }
    }
    private val pickVideoFallbackLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { currentYtTitle = ""; currentYtDesc = ""; loadedYoutubeUrl = ""; updateNextButtonState(); autoCut5sOnLoad(it, null, 0) }
    }
    private val pickImageGalleryLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { res -> res.data?.data?.let { onOverlayImagePicked(it) } }
    private val pickImageFallbackLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let { onOverlayImagePicked(it) } }
    private val pickMusicLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { musicUri = it; tvMusicName.text = "Music: " + getDisplayName(it); prepareMusicPreview(it) }
    }
    private val storagePermLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) onGallerySaveRequested() else toast("Storage permission chahiye")
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try {
            setContentView(R.layout.activity_main)
            UpdateManager.checkForMandatoryUpdate(this)
            presetManager = PresetManager(this); bindViews()
            tvFooterVersion.text = "Create By Chandu • Private Mode • v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})"
            setupSpinners(); loadPresetsSpinner(); initPlayer()
            bgExecutor.execute {
                try {
                    ensureYouTubeEngineBlocking()
                    val prefs = getSharedPreferences("yt_engine_prefs", MODE_PRIVATE)
                    val lastUp = prefs.getLong("last_ytdlp_update", 0L)
                    if (System.currentTimeMillis() - lastUp > 24 * 60 * 60 * 1000L) {
                        try { YoutubeDL.getInstance().updateYoutubeDL(applicationContext); prefs.edit().putLong("last_ytdlp_update", System.currentTimeMillis()).apply() } catch (_: Exception) {}
                    }
                } catch (_: Exception) {}
            }
            setupListeners(); updateStorageUi(); updateActiveAdjustsSummary(); updateNextButtonState()
            handleIncomingShareIntent(intent)
        } catch (e: Exception) {
            AlertDialog.Builder(this).setTitle("Error Caught Safely").setMessage(e.message ?: "Unknown error").setPositiveButton("OK", null).show()
        }
    }

    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); setIntent(intent); try { handleIncomingShareIntent(intent) } catch (_: Exception) {} }
    override fun onResume() { super.onResume(); try { updateStorageUi(); UpdateManager.checkForMandatoryUpdate(this) } catch (_: Exception) {} }

    private fun bindViews() {
        tvStorageInfo = findViewById(R.id.tvStorageInfo); btnCleanStorage = findViewById(R.id.btnCleanStorage)
        etYoutubeUrl = findViewById(R.id.etYoutubeUrl); btnPasteUrl = findViewById(R.id.btnPasteUrl); btnNextYt = findViewById(R.id.btnNextYt)
        qualLoadingBox = findViewById(R.id.qualLoadingBox); tvFetchingQualities = findViewById(R.id.tvFetchingQualities)
        ytProgressLayout = findViewById(R.id.ytProgressLayout); ytProgressBar = findViewById(R.id.ytProgressBar); tvYtStatus = findViewById(R.id.tvYtStatus)
        btnPickVideo = findViewById(R.id.btnPickVideo); tvVideoInfo = findViewById(R.id.tvVideoInfo)
        previewSection = findViewById(R.id.previewSection); playerView = findViewById(R.id.playerView)
        btnHoldCompareIcon = findViewById(R.id.btnHoldCompareIcon); btnYtMetaIcon = findViewById(R.id.btnYtMetaIcon)
        tvVideoTimePopup = findViewById(R.id.tvVideoTimePopup); tvCompareBadge = findViewById(R.id.tvCompareBadge)
        tvDurationCompare = findViewById(R.id.tvDurationCompare); tvActiveAdjusts = findViewById(R.id.tvActiveAdjusts)
        btnPreviewPlay = findViewById(R.id.btnPreviewPlay); btnCompare = findViewById(R.id.btnCompare); tvFooterVersion = findViewById(R.id.tvFooterVersion)
        headerAdjust = findViewById(R.id.headerAdjust); arrowAdjust = findViewById(R.id.arrowAdjust); contentAdjust = findViewById(R.id.contentAdjust)
        spinnerPresets = findViewById(R.id.spinnerPresets); btnApplyPreset = findViewById(R.id.btnApplyPreset); btnSavePreset = findViewById(R.id.btnSavePreset)
        btnDeletePreset = findViewById(R.id.btnDeletePreset); btnResetAdjust = findViewById(R.id.btnResetAdjust)
        seekBrightness = findViewById(R.id.seekBrightness); tvBrightnessVal = findViewById(R.id.tvBrightnessVal)
        seekContrast = findViewById(R.id.seekContrast); tvContrastVal = findViewById(R.id.tvContrastVal)
        seekSaturation = findViewById(R.id.seekSaturation); tvSaturationVal = findViewById(R.id.tvSaturationVal)
        seekLightness = findViewById(R.id.seekLightness); tvLightnessVal = findViewById(R.id.tvLightnessVal)
        seekShadows = findViewById(R.id.seekShadows); tvShadowsVal = findViewById(R.id.tvShadowsVal)
        seekHighlights = findViewById(R.id.seekHighlights); tvHighlightsVal = findViewById(R.id.tvHighlightsVal)
        seekWarmth = findViewById(R.id.seekWarmth); tvWarmthVal = findViewById(R.id.tvWarmthVal)
        seekTint = findViewById(R.id.seekTint); tvTintVal = findViewById(R.id.tvTintVal)
        seekHue = findViewById(R.id.seekHue); tvHueVal = findViewById(R.id.tvHueVal)
        headerOverlay = findViewById(R.id.headerOverlay); arrowOverlay = findViewById(R.id.arrowOverlay); contentOverlay = findViewById(R.id.contentOverlay)
        etOverlayText = findViewById(R.id.etOverlayText); spinnerTextColor = findViewById(R.id.spinnerTextColor)
        seekTextSize = findViewById(R.id.seekTextSize); tvTextSizeVal = findViewById(R.id.tvTextSizeVal); switchTextBg = findViewById(R.id.switchTextBg)
        btnPickOverlayImg = findViewById(R.id.btnPickOverlayImg); btnClearOverlayImg = findViewById(R.id.btnClearOverlayImg); tvOverlayImgName = findViewById(R.id.tvOverlayImgName)
        seekOverlayScale = findViewById(R.id.seekOverlayScale); tvOverlayScaleVal = findViewById(R.id.tvOverlayScaleVal)
        spinnerOverlayPos = findViewById(R.id.spinnerOverlayPos); seekOverlayAlpha = findViewById(R.id.seekOverlayAlpha); tvOverlayAlphaVal = findViewById(R.id.tvOverlayAlphaVal)
        headerMusic = findViewById(R.id.headerMusic); arrowMusic = findViewById(R.id.arrowMusic); contentMusic = findViewById(R.id.contentMusic)
        btnPickMusic = findViewById(R.id.btnPickMusic); btnClearMusic = findViewById(R.id.btnClearMusic); tvMusicName = findViewById(R.id.tvMusicName)
        seekVideoVol = findViewById(R.id.seekVideoVol); tvVideoVolVal = findViewById(R.id.tvVideoVolVal)
        seekMusicVol = findViewById(R.id.seekMusicVol); tvMusicVolVal = findViewById(R.id.tvMusicVolVal)
        btnCancelExport = findViewById(R.id.btnCancelExport); progressBar = findViewById(R.id.progressBar)
        tvProgress = findViewById(R.id.tvProgress); tvResultInfo = findViewById(R.id.tvResultInfo)
        btnSaveToGallery = findViewById(R.id.btnSaveToGallery); btnShareVideo = findViewById(R.id.btnShareVideo)
    }

    private fun setupSpinners() {
        spinnerTextColor.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, textColorNames)
        spinnerOverlayPos.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, posOptions)
    }

    private fun loadPresetsSpinner() {
        ignoreNextPresetSelect = true
        presetsList = presetManager.getCustomPresets()
        val names = if (presetsList.isEmpty()) listOf("Abhi koi saved preset nahi hai") else presetsList.map { it.name }
        spinnerPresets.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, names)
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun initPlayer() {
        val player = ExoPlayer.Builder(this).build().apply {
            repeatMode = Player.REPEAT_MODE_ONE
            addListener(object : Player.Listener {
                override fun onIsPlayingChanged(isPlaying: Boolean) { btnPreviewPlay.text = if (isPlaying) "Pause Preview" else "Play Preview"; syncMusicPlayback(isPlaying) }
                override fun onAudioSessionIdChanged(audioSessionId: Int) { setupLoudnessEnhancer(audioSessionId) }
            })
        }
        exoPlayer = player; playerView.useController = false; playerView.setKeepContentOnPlayerReset(true)
        playerView.setShutterBackgroundColor(Color.TRANSPARENT); playerView.player = player
        val gd = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onDown(e: MotionEvent) = true
            override fun onSingleTapConfirmed(e: MotionEvent): Boolean { exoPlayer?.let { if (it.isPlaying) it.pause() else it.play() }; return true }
            override fun onDoubleTap(e: MotionEvent): Boolean { showTempVideoTimeOverlay(); return true }
            override fun onLongPress(e: MotionEvent) { isHoldingVideoForBefore = true; setCompareState(true) }
        })
        playerView.setOnTouchListener { _, ev ->
            gd.onTouchEvent(ev)
            if ((ev.action == MotionEvent.ACTION_UP || ev.action == MotionEvent.ACTION_CANCEL) && isHoldingVideoForBefore) { isHoldingVideoForBefore = false; setCompareState(false) }; true
        }
    }

    private fun showTempVideoTimeOverlay() {
        val p = exoPlayer ?: return
        val cur = max(0L, p.currentPosition); val tot = max(videoDurationMs, p.duration.coerceAtLeast(0L))
        tvVideoTimePopup.text = "${formatShortTime(cur)} / ${formatShortTime(tot)}\n(${String.format(Locale.US, "%.1fs", tot / 1000.0)} Cut Video)"
        tvVideoTimePopup.visibility = View.VISIBLE; hideTimePopupRunnable?.let { mainHandler.removeCallbacks(it) }
        val r = Runnable { tvVideoTimePopup.visibility = View.GONE }; hideTimePopupRunnable = r; mainHandler.postDelayed(r, 2500L)
    }

    private fun setCompareState(before: Boolean) {
        isCompareBefore = before; updateCompareUi()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) applyLiveColorPreview() else refreshPreview(false)
    }

    private fun applyLiveColorPreview() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        val surf = playerView.videoSurfaceView ?: return
        if (isCompareBefore) { surf.setRenderEffect(null); return }
        val shadows = (seekShadows.progress - 50) / 100f; val highlights = (seekHighlights.progress - 50) / 100f
        val brShift = (((seekBrightness.progress - 100) / 150f) + shadows * 0.25f) * 255f + (((seekLightness.progress - 100) * 0.6f) + highlights * 28f + shadows * 12f) * 2.1f
        val ct = (1f + ((seekContrast.progress - 100) / 120f) - shadows * 0.15f + highlights * 0.18f).coerceIn(0.2f, 2.2f)
        val sat = (1f + (seekSaturation.progress - 100) / 100f).coerceIn(0f, 2.5f)
        val warmth = (seekWarmth.progress - 50) / 140f; val tint = (seekTint.progress - 50) / 140f
        val r = (1f + warmth + tint * 0.35f).coerceIn(0.4f, 1.6f); val g = (1f - tint * 0.65f).coerceIn(0.4f, 1.6f); val b = (1f - warmth + tint * 0.35f).coerceIn(0.4f, 1.6f)
        val hueDeg = (seekHue.progress - 180).toFloat()
        val cm = ColorMatrix().apply { setSaturation(sat) }
        if (abs(hueDeg) > 0.5f) {
            val rad = Math.toRadians(hueDeg.toDouble()); val cosA = cos(rad).toFloat(); val sinA = sin(rad).toFloat()
            val lr = 0.213f; val lg = 0.715f; val lb = 0.072f
            cm.postConcat(ColorMatrix(floatArrayOf(
                lr + cosA * (1 - lr) - sinA * lr, lg - cosA * lg - sinA * lg, lb - cosA * lb + sinA * (1 - lb), 0f, 0f,
                lr - cosA * lr + sinA * 0.143f, lg + cosA * (1 - lg) + sinA * 0.140f, lb - cosA * lb - sinA * 0.283f, 0f, 0f,
                lr - cosA * lr - sinA * (1 - lr), lg - cosA * lg + sinA * lg, lb + cosA * (1 - lb) + sinA * lb, 0f, 0f,
                0f, 0f, 0f, 1f, 0f
            )))
        }
        val t = 128f * (1f - ct) + brShift
        cm.postConcat(ColorMatrix(floatArrayOf(ct * r, 0f, 0f, 0f, t, 0f, ct * g, 0f, 0f, t, 0f, 0f, ct * b, 0f, t, 0f, 0f, 0f, 1f, 0f)))
        surf.setRenderEffect(RenderEffect.createColorFilterEffect(ColorMatrixColorFilter(cm)))
    }

    private fun setupLoudnessEnhancer(sessionId: Int) {
        try { loudnessEnhancer?.release() } catch (_: Exception) {}; loudnessEnhancer = null
        if (sessionId != C.AUDIO_SESSION_ID_UNSET && sessionId != 0) { try { loudnessEnhancer = LoudnessEnhancer(sessionId); applyPreviewVolume() } catch (_: Exception) {} }
    }

    private fun applyPreviewVolume() {
        val p = exoPlayer ?: return
        if (isCompareBefore) { p.volume = 1f; try { loudnessEnhancer?.enabled = false } catch (_: Exception) {}; return }
        val vol = seekVideoVol.progress / 100f
        if (vol <= 1f) { p.volume = vol; try { loudnessEnhancer?.enabled = false } catch (_: Exception) {} }
        else { p.volume = 1f; try { loudnessEnhancer?.setTargetGain((2000.0 * log10(vol.toDouble())).roundToInt().coerceIn(0, 1500)); loudnessEnhancer?.enabled = true } catch (_: Exception) {} }
    }

    @Synchronized private fun ensureYouTubeEngineBlocking() {
        if (ytEngineReady) return; YoutubeDL.getInstance().init(applicationContext); FFmpeg.getInstance().init(applicationContext); ytEngineReady = true
    }

    private fun handleIncomingShareIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            val cleanUrl = extractYoutubeUrl(intent.getStringExtra(Intent.EXTRA_TEXT) ?: return)
            if (cleanUrl.contains("youtube.com") || cleanUrl.contains("youtu.be")) {
                etYoutubeUrl.setText(cleanUrl); fetchQualitiesAndShowDialog(cleanUrl)
            }
        }
    }

    private fun extractYoutubeUrl(raw: String) = Regex("(https?://(?:www\\.|m\\.)?(?:youtube\\.com|youtu\\.be)/\\S+)").find(raw)?.value ?: raw.trim()
    private fun normalizeYoutubeUrl(rawUrl: String): String {
        Regex("(?:youtube\\.com/shorts/)([A-Za-z0-9_-]{6,})").find(rawUrl)?.groupValues?.getOrNull(1)?.let { return "https://www.youtube.com/watch?v=$it" }
        Regex("(?:youtu\\.be/)([A-Za-z0-9_-]{6,})").find(rawUrl)?.groupValues?.getOrNull(1)?.let { return "https://www.youtube.com/watch?v=$it" }
        return rawUrl
    }

    private fun updateNextButtonState() {
        val currentNorm = normalizeYoutubeUrl(extractYoutubeUrl(etYoutubeUrl.text.toString()))
        val sameAsLoaded = loadedYoutubeUrl.isNotEmpty() && currentNorm == loadedYoutubeUrl
        val enabled = !isBusyYouTube && !sameAsLoaded
        btnNextYt.isEnabled = enabled
        btnNextYt.alpha = if (enabled) 1f else 0.45f
        btnNextYt.text = if (sameAsLoaded) "Already Loaded (Naya Link Dalein)" else "Next  →"
    }

    private fun setupCollapsible(header: LinearLayout, content: LinearLayout, arrow: TextView) {
        header.setOnClickListener { val o = content.visibility != View.VISIBLE; content.visibility = if (o) View.VISIBLE else View.GONE; arrow.text = if (o) "▲" else "▼" }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun setupListeners() {
        setupCollapsible(headerAdjust, contentAdjust, arrowAdjust); setupCollapsible(headerOverlay, contentOverlay, arrowOverlay); setupCollapsible(headerMusic, contentMusic, arrowMusic)
        btnCleanStorage.setOnClickListener { showStorageCleanupDialog() }
        btnYtMetaIcon.setOnClickListener { showYtTitleDescDialog() }
        btnHoldCompareIcon.setOnTouchListener { _, ev ->
            when (ev.action) { MotionEvent.ACTION_DOWN -> { setCompareState(true); true }; MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> { setCompareState(false); true }; else -> false }
        }
        etYoutubeUrl.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) { updateNextButtonState() }
            override fun beforeTextChanged(s: CharSequence?, st: Int, c: Int, a: Int) {}
            override fun onTextChanged(s: CharSequence?, st: Int, b: Int, c: Int) {}
        })
        btnPasteUrl.setOnClickListener {
            val cb = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            val u = extractYoutubeUrl(cb.primaryClip?.getItemAt(0)?.text?.toString() ?: "")
            if (u.isNotBlank()) etYoutubeUrl.setText(u) else toast("Clipboard khaali hai")
        }
        btnNextYt.setOnClickListener {
            val u = extractYoutubeUrl(etYoutubeUrl.text.toString())
            if (u.isEmpty() || (!u.contains("youtube.com") && !u.contains("youtu.be"))) { toast("Valid YouTube Link daalein!"); return@setOnClickListener }
            fetchQualitiesAndShowDialog(u)
        }
        btnPickVideo.setOnClickListener {
            try { pickVideoGalleryLauncher.launch(Intent(Intent.ACTION_PICK, MediaStore.Video.Media.EXTERNAL_CONTENT_URI).apply { type = "video/*" }) }
            catch (_: Exception) { pickVideoFallbackLauncher.launch(arrayOf("video/*")) }
        }
        btnPreviewPlay.setOnClickListener { exoPlayer?.let { if (it.isPlaying) it.pause() else it.play() } }
        btnCompare.setOnClickListener { setCompareState(!isCompareBefore) }
        spinnerPresets.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(p: AdapterView<*>?, v: View?, pos: Int, id: Long) {
                if (ignoreNextPresetSelect) { ignoreNextPresetSelect = false; return }
                if (pos in presetsList.indices) applyPreset(presetsList[pos])
            }
            override fun onNothingSelected(p: AdapterView<*>?) {}
        }
        btnApplyPreset.setOnClickListener {
            if (presetsList.isEmpty()) { toast("Pehle apna ek preset Save karein!"); return@setOnClickListener }
            val idx = spinnerPresets.selectedItemPosition; if (idx in presetsList.indices) { applyPreset(presetsList[idx]); toast("Applied: ${presetsList[idx].name}") }
        }
        btnSavePreset.setOnClickListener { showSavePresetDialog() }
        btnDeletePreset.setOnClickListener {
            val idx = spinnerPresets.selectedItemPosition; if (idx in presetsList.indices) { presetManager.deleteCustomPreset(presetsList[idx].name); loadPresetsSpinner(); toast("Preset deleted") }
        }
        btnResetAdjust.setOnClickListener { resetAllAdjustments(); setCompareState(false) }

        val onColorSeek = { onUpdate: (Int) -> Unit ->
            object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                    onUpdate(p)
                    if (fromUser) {
                        if (isCompareBefore) { isCompareBefore = false; updateCompareUi() }; updateActiveAdjustsSummary()
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) applyLiveColorPreview() else schedulePreviewRefresh(false)
                    }
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) { if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) schedulePreviewRefresh(true) }
            }
        }
        seekBrightness.setOnSeekBarChangeListener(onColorSeek { tvBrightnessVal.text = "Brightness: ${it - 100}" })
        seekContrast.setOnSeekBarChangeListener(onColorSeek { tvContrastVal.text = "Contrast: ${it - 100}" })
        seekSaturation.setOnSeekBarChangeListener(onColorSeek { tvSaturationVal.text = "Saturation: ${it - 100}" })
        seekLightness.setOnSeekBarChangeListener(onColorSeek { tvLightnessVal.text = "Exposure / Lightness: ${it - 100}" })
        seekShadows.setOnSeekBarChangeListener(onColorSeek { tvShadowsVal.text = "Shadows: ${it - 50}" })
        seekHighlights.setOnSeekBarChangeListener(onColorSeek { tvHighlightsVal.text = "Highlights: ${it - 50}" })
        seekWarmth.setOnSeekBarChangeListener(onColorSeek { tvWarmthVal.text = "Warmth / Temperature: ${it - 50}" })
        seekTint.setOnSeekBarChangeListener(onColorSeek { tvTintVal.text = "Tint (Green / Magenta): ${it - 50}" })
        seekHue.setOnSeekBarChangeListener(onColorSeek { tvHueVal.text = "Hue / Color Shift: ${it - 180}°" })

        val onOverlaySeek = { onUpdate: (Int) -> Unit ->
            object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) { onUpdate(p) }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) { schedulePreviewRefresh(true) }
            }
        }
        etOverlayText.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) { schedulePreviewRefresh(false) }
            override fun beforeTextChanged(s: CharSequence?, st: Int, c: Int, a: Int) {}; override fun onTextChanged(s: CharSequence?, st: Int, b: Int, c: Int) {}
        })
        val itemSel = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(p: AdapterView<*>?, v: View?, pos: Int, id: Long) { schedulePreviewRefresh(false) }
            override fun onNothingSelected(p: AdapterView<*>?) {}
        }
        spinnerTextColor.onItemSelectedListener = itemSel; spinnerOverlayPos.onItemSelectedListener = itemSel
        switchTextBg.setOnCheckedChangeListener { _, _ -> schedulePreviewRefresh(true) }
        seekTextSize.setOnSeekBarChangeListener(onOverlaySeek { tvTextSizeVal.text = "Text Size: ${it + 16}" })
        seekOverlayScale.setOnSeekBarChangeListener(onOverlaySeek { tvOverlayScaleVal.text = "Image Overlay Size: ${it + 10}%" })
        seekOverlayAlpha.setOnSeekBarChangeListener(onOverlaySeek { tvOverlayAlphaVal.text = "Overlay Opacity: ${it + 10}%" })
        btnPickOverlayImg.setOnClickListener {
            try { pickImageGalleryLauncher.launch(Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI).apply { type = "image/*" }) }
            catch (_: Exception) { pickImageFallbackLauncher.launch(arrayOf("image/*")) }
        }
        btnClearOverlayImg.setOnClickListener { overlayImgUri = null; tvOverlayImgName.text = "No image overlay selected"; schedulePreviewRefresh(true) }
        btnPickMusic.setOnClickListener { pickMusicLauncher.launch(arrayOf("audio/*")) }
        btnClearMusic.setOnClickListener { musicUri = null; tvMusicName.text = "No music selected"; releaseMusicPreview() }
        seekVideoVol.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) { tvVideoVolVal.text = "Original Video Volume (Boost up to 300%): $p%"; applyPreviewVolume(); updateActiveAdjustsSummary() }
            override fun onStartTrackingTouch(sb: SeekBar?) {}; override fun onStopTrackingTouch(sb: SeekBar?) {}
        })
        seekMusicVol.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) { tvMusicVolVal.text = "Music Volume: $p%"; val mv = (p / 100f).coerceAtMost(1f); if (!isCompareBefore) musicPreviewPlayer?.setVolume(mv, mv) }
            override fun onStartTrackingTouch(sb: SeekBar?) {}; override fun onStopTrackingTouch(sb: SeekBar?) {}
        })
        btnCancelExport.setOnClickListener { cancelExport() }
        btnSaveToGallery.setOnClickListener {
            if (selectedVideoUri == null && currentDraftFile == null) { toast("Pehle video select karein!"); return@setOnClickListener }
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q && ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
                storagePermLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE); return@setOnClickListener
            }
            onGallerySaveRequested()
        }
        btnShareVideo.setOnClickListener {
            val draft = currentDraftFile ?: return@setOnClickListener; if (!draft.exists()) return@setOnClickListener
            val shareUri = FileProvider.getUriForFile(this, "$packageName.fileprovider", draft)
            startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply { type = "video/mp4"; putExtra(Intent.EXTRA_STREAM, shareUri); addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION) }, "Share Video"))
        }
    }

    private fun showYtTitleDescDialog() {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(44, 24, 44, 16) }
        val lbl1 = TextView(this).apply { text = "1. VIDEO TITLE"; setTextColor(Color.parseColor("#22D3EE")); textSize = 12f; setTypeface(null, Typeface.BOLD) }
        val tvT = TextView(this).apply { text = currentYtTitle.ifBlank { "(No Title)" }; setTextColor(Color.WHITE); textSize = 14f; setBackgroundColor(Color.parseColor("#1E293B")); setPadding(20, 16, 20, 16) }
        val btnCT = Button(this).apply { text = "Copy Title (1-Click)"; setBackgroundColor(Color.parseColor("#0284C7")); setTextColor(Color.WHITE); setOnClickListener { copyTextToClipboard("YouTube Title", currentYtTitle); toast("Title Copied!") } }
        val lbl2 = TextView(this).apply { text = "\n2. VIDEO DESCRIPTION"; setTextColor(Color.parseColor("#FACC15")); textSize = 12f; setTypeface(null, Typeface.BOLD) }
        val tvD = TextView(this).apply { text = currentYtDesc.ifBlank { "(No Description)" }; setTextColor(Color.WHITE); textSize = 13f; setBackgroundColor(Color.parseColor("#1E293B")); setPadding(20, 16, 20, 16) }
        val scrollD = ScrollView(this).apply { layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 380); addView(tvD) }
        val btnCD = Button(this).apply { text = "Copy Description (1-Click)"; setBackgroundColor(Color.parseColor("#16A34A")); setTextColor(Color.WHITE); setOnClickListener { copyTextToClipboard("YouTube Description", currentYtDesc); toast("Description Copied!") } }
        box.addView(lbl1); box.addView(tvT); box.addView(btnCT); box.addView(lbl2); box.addView(scrollD); box.addView(btnCD)
        AlertDialog.Builder(this).setTitle("Title & Description").setView(box).setNegativeButton("Close", null).show()
    }

    private fun copyTextToClipboard(label: String, text: String) {
        (getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText(label, text))
    }

    private fun onGallerySaveRequested() {
        val draft = currentDraftFile
        if (draft != null && draft.exists() && !hasPendingEdits()) saveFileToGallery(draft) else startExportWithEditsAndSaveToGallery()
    }

    private fun fetchQualitiesAndShowDialog(rawUrl: String) {
        if (isBusyYouTube) return
        val cleanUrl = normalizeYoutubeUrl(rawUrl)
        pendingYoutubeUrl = cleanUrl
        isBusyYouTube = true; updateNextButtonState()
        qualLoadingBox.visibility = View.VISIBLE; tvFetchingQualities.text = "Finding all qualities..."

        bgExecutor.execute {
            val bestPerQuality = linkedMapOf<Int, YtQualityOption>()
            var titleFound = ""; var descFound = ""; var usedClient: String? = null
            try {
                ensureYouTubeEngineBlocking()
                val clients = listOf(null, "youtube:player_client=web_safari,tv", "youtube:player_client=android_vr")
                for (c in clients) {
                    try {
                        val req = YoutubeDLRequest(cleanUrl).apply {
                            addOption("--dump-single-json"); addOption("--skip-download"); addOption("--no-playlist"); addOption("--socket-timeout", "10")
                            if (!c.isNullOrBlank()) addOption("--extractor-args", c)
                        }
                        val outStr = YoutubeDL.getInstance().execute(req, null).out
                        if (!outStr.isNullOrBlank()) {
                            val j = JSONObject(outStr)
                            titleFound = j.optString("title", titleFound); descFound = j.optString("description", descFound)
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
                            if (bestPerQuality.size > 1) { usedClient = c; break }
                        }
                    } catch (_: Exception) {}
                }
            } catch (_: Exception) {}

            val options = if (bestPerQuality.isNotEmpty()) bestPerQuality.values.sortedByDescending { it.qualityPx }
            else listOf(1080, 720, 480, 360).map { YtQualityOption(it, "", 30, 0L, "${it}p", true) }
            val labels = options.map { it.label }.toTypedArray()

            mainHandler.post {
                qualLoadingBox.visibility = View.GONE
                if (isFinishing || isDestroyed) { isBusyYouTube = false; updateNextButtonState(); return@post }
                AlertDialog.Builder(this).setTitle("Quality Choose Karein")
                    .setItems(labels) { _, which ->
                        currentYtTitle = titleFound; currentYtDesc = descFound
                        startYouTubeDownloadFast(cleanUrl, options[which], usedClient)
                    }
                    .setOnCancelListener { isBusyYouTube = false; updateNextButtonState() }
                    .setNegativeButton("Cancel") { _, _ -> isBusyYouTube = false; updateNextButtonState() }
                    .show()
            }
        }
    }

    private fun startSmoothLoadingTicker(maxTarget: Int, label: String) {
        stopSmoothLoadingTicker()
        val r = object : Runnable {
            override fun run() {
                if (smoothProgress < maxTarget) {
                    smoothProgress++; ytProgressBar.isIndeterminate = false; ytProgressBar.progress = smoothProgress; tvYtStatus.text = "$label... $smoothProgress%"
                }
                mainHandler.postDelayed(this, 240)
            }
        }
        ytTickerRunnable = r; mainHandler.post(r)
    }

    private fun stopSmoothLoadingTicker() { ytTickerRunnable?.let { mainHandler.removeCallbacks(it) }; ytTickerRunnable = null }

    private fun runYtDlpAttempt(url: String, opt: YtQualityOption, outTemplate: String, extractorArgs: String?) {
        val formatSpec = if (opt.formatId.isNotEmpty()) "${opt.formatId}+bestaudio[acodec^=mp4a]/${opt.formatId}+bestaudio/${opt.formatId}"
        else "bestvideo[vcodec^=avc1]+bestaudio[acodec^=mp4a]/bestvideo+bestaudio/best"
        val req = YoutubeDLRequest(url).apply {
            addOption("-f", formatSpec); addOption("--merge-output-format", "mp4"); addOption("-N", "8")
            addOption("--no-playlist"); addOption("--no-mtime"); addOption("--no-part"); addOption("--socket-timeout", "10")
            if (!extractorArgs.isNullOrBlank()) addOption("--extractor-args", extractorArgs); addOption("-o", outTemplate)
        }
        YoutubeDL.getInstance().execute(req) { progress, _, _ ->
            if (progress >= 0) {
                val mapped = (15 + (progress * 0.65f)).toInt().coerceIn(smoothProgress, 80)
                if (mapped > smoothProgress) smoothProgress = mapped
                mainHandler.post {
                    stopSmoothLoadingTicker(); ytProgressBar.isIndeterminate = false; ytProgressBar.progress = smoothProgress
                    tvYtStatus.text = if (smoothProgress >= 80) "Merging Audio & Video... 80%" else "Downloading... $smoothProgress%"
                }
            }
        }
    }

    private fun startYouTubeDownloadFast(url: String, opt: YtQualityOption, preferredClient: String?) {
        ytProgressLayout.visibility = View.VISIBLE; smoothProgress = 1
        ytProgressBar.isIndeterminate = false; ytProgressBar.progress = 1; startSmoothLoadingTicker(14, "Loading Video")

        bgExecutor.execute {
            try {
                ensureYouTubeEngineBlocking()
                val outDir = StorageHelper.getDownloadsDir(this)
                val outTemplate = File(outDir, "yt_${opt.qualityPx}p_${System.currentTimeMillis()}.%(ext)s").absolutePath
                var lastErr: Exception? = null
                val argsList = listOf(preferredClient, null, "youtube:player_client=web_safari,tv", "youtube:player_client=android_vr").distinct()
                for (args in argsList) {
                    try { runYtDlpAttempt(url, opt, outTemplate, args); lastErr = null; break } catch (e: Exception) { lastErr = e }
                }
                if (lastErr != null) throw lastErr

                val dlFile = outDir.listFiles()?.filter { it.isFile && it.extension == "mp4" }?.maxByOrNull { it.lastModified() }
                mainHandler.post {
                    stopSmoothLoadingTicker()
                    if (dlFile != null && dlFile.exists()) autoCut5sOnLoad(Uri.fromFile(dlFile), dlFile, max(81, smoothProgress))
                    else { isBusyYouTube = false; updateNextButtonState(); ytProgressLayout.visibility = View.GONE; toast("Download failed") }
                }
            } catch (e: Exception) {
                mainHandler.post { stopSmoothLoadingTicker(); isBusyYouTube = false; updateNextButtonState(); ytProgressLayout.visibility = View.GONE; toast("Error: ${e.message}") }
            }
        }
    }

    private fun autoCut5sOnLoad(sourceUri: Uri, rawFileToDelete: File?, startPct: Int) {
        val ret = MediaMetadataRetriever(); var dur = 0L; var br = 10_000_000
        try {
            ret.setDataSource(this, sourceUri); dur = ret.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            val obr = ret.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toIntOrNull() ?: 0; if (obr > 0) br = obr.coerceIn(4_000_000, 22_000_000)
        } catch (_: Exception) {} finally { try { ret.release() } catch (_: Exception) {} }

        if (dur <= EXACT_CUT_MS) { rawFileToDelete?.delete(); isBusyYouTube = false; updateNextButtonState(); ytProgressLayout.visibility = View.GONE; toast("Video 5 seconds se chhota hai!"); return }
        originalDurationMs = dur; ytProgressLayout.visibility = View.VISIBLE
        ytProgressBar.isIndeterminate = false; ytProgressBar.progress = startPct; tvYtStatus.text = "Cutting 5s Video... $startPct%"

        val cutFile = File(StorageHelper.getDraftsDir(this), "cut5s_${System.currentTimeMillis()}.mp4")
        val encoderFactory = DefaultEncoderFactory.Builder(this).setEnableFallback(true).setRequestedVideoEncoderSettings(VideoEncoderSettings.Builder().setBitrate(br).build()).build()
        val transformer = Transformer.Builder(this).setVideoMimeType(MimeTypes.VIDEO_H264).setAudioMimeType(MimeTypes.AUDIO_AAC)
            .setEncoderFactory(encoderFactory).experimentalSetTrimOptimizationEnabled(true)
            .addListener(object : Transformer.Listener {
                override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                    stopProgressPolling(); rawFileToDelete?.delete(); ytProgressBar.progress = 100; tvYtStatus.text = "Ready! 100%"
                    isBusyYouTube = false; if (rawFileToDelete != null) loadedYoutubeUrl = pendingYoutubeUrl
                    updateNextButtonState(); ytProgressLayout.visibility = View.GONE
                    if (currentYtTitle.isNotEmpty() || currentYtDesc.isNotEmpty()) StorageHelper.saveVideoMeta(this@MainActivity, cutFile.name, currentYtTitle, currentYtDesc)
                    currentDraftFile = cutFile; resetAllAdjustments(); updateStorageUi(); onVideoPicked(Uri.fromFile(cutFile))
                }
                override fun onError(composition: Composition, exportResult: ExportResult, exportException: ExportException) {
                    stopProgressPolling(); cutFile.delete(); rawFileToDelete?.delete(); isBusyYouTube = false; updateNextButtonState(); ytProgressLayout.visibility = View.GONE
                    toast("Cut error: ${exportException.message}")
                }
            }).build()
        activeTransformer = transformer
        transformer.start(EditedMediaItem.Builder(buildClippedMediaItem(sourceUri)).build(), cutFile.absolutePath)

        val holder = ProgressHolder()
        val r = object : Runnable {
            override fun run() {
                if (activeTransformer !== transformer) return
                if (transformer.getProgress(holder) == Transformer.PROGRESS_STATE_AVAILABLE) {
                    val p = (startPct + (holder.progress * ((100 - startPct) / 100f))).toInt().coerceIn(startPct, 99)
                    ytProgressBar.progress = p; tvYtStatus.text = "Cutting 5s Video... $p%"
                }
                mainHandler.postDelayed(this, 180)
            }
        }
        progressRunnable = r; mainHandler.postDelayed(r, 180)
    }

    private fun showStorageCleanupDialog() {
        val total = StorageHelper.getTotalAppMediaBytes(this)
        AlertDialog.Builder(this).setTitle("1-Tap Storage Khali Karein").setMessage("Total App Storage Used: ${StorageHelper.formatBytes(total)}")
            .setPositiveButton("Sab Khali Karein (${StorageHelper.formatBytes(total)})") { _, _ ->
                val freed = StorageHelper.clearEverything(this)
                currentDraftFile = null; selectedVideoUri = null; originalDurationMs = 0L; currentYtTitle = ""; currentYtDesc = ""; loadedYoutubeUrl = ""
                previewSection.visibility = View.GONE; btnSaveToGallery.visibility = View.GONE; btnShareVideo.visibility = View.GONE; tvResultInfo.visibility = View.GONE
                tvVideoInfo.text = "Storage bilkul khali ho gaya!"; updateStorageUi(); updateNextButtonState(); toast("${StorageHelper.formatBytes(freed)} space khali ho gaya!")
            }
            .setNeutralButton("Sirf Cache + Temp") { _, _ -> val freed = StorageHelper.clearDownloads(this) + StorageHelper.clearCache(this); updateStorageUi(); toast("${StorageHelper.formatBytes(freed)} khali ho gaya!") }
            .setNegativeButton("Cancel", null).show()
    }

    private fun updateStorageUi() { tvStorageInfo.text = "Create By Chandu • ${StorageHelper.formatBytes(StorageHelper.getTotalAppMediaBytes(this))}" }

    private fun resetAllAdjustments() {
        seekBrightness.progress = 100; seekContrast.progress = 100; seekSaturation.progress = 100; seekLightness.progress = 100
        seekShadows.progress = 50; seekHighlights.progress = 50; seekWarmth.progress = 50; seekTint.progress = 50; seekHue.progress = 180
        seekVideoVol.progress = 100; seekMusicVol.progress = 80; applyPreviewVolume(); updateActiveAdjustsSummary()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) applyLiveColorPreview() else schedulePreviewRefresh(true)
    }

    private fun applyPreset(p: AdjustPreset) {
        isCompareBefore = false; updateCompareUi()
        seekBrightness.progress = p.brightness; seekContrast.progress = p.contrast; seekSaturation.progress = p.saturation
        seekLightness.progress = p.lightness; seekShadows.progress = p.shadows; seekHighlights.progress = p.highlights
        seekWarmth.progress = p.warmth; seekTint.progress = p.tint; seekHue.progress = p.hue
        seekVideoVol.progress = p.videoVolume; seekMusicVol.progress = p.musicVolume
        tvVideoVolVal.text = "Original Video Volume (Boost up to 300%): ${p.videoVolume}%"
        tvMusicVolVal.text = "Music Volume: ${p.musicVolume}%"
        applyPreviewVolume(); updateActiveAdjustsSummary()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) applyLiveColorPreview() else schedulePreviewRefresh(true)
    }

    private fun showSavePresetDialog() {
        val input = EditText(this).apply { hint = "Preset ka naam likhein (e.g. Chandu Mix)"; setPadding(40, 30, 40, 30) }
        AlertDialog.Builder(this).setTitle("Preset Ka Naam Likhein").setMessage("Ismein Color Adjust + Sound Volume sab save hoga:").setView(input).setPositiveButton("Save") { _, _ ->
            val name = input.text.toString().trim(); if (name.isEmpty()) { toast("Naam likhna zaroori hai"); return@setPositiveButton }
            presetManager.saveCustomPreset(AdjustPreset(name, seekBrightness.progress, seekContrast.progress, seekSaturation.progress, seekLightness.progress, seekShadows.progress, seekHighlights.progress, seekWarmth.progress, seekTint.progress, seekHue.progress, seekVideoVol.progress, seekMusicVol.progress))
            loadPresetsSpinner(); val pos = presetsList.indexOfFirst { it.name.equals(name, ignoreCase = true) }; if (pos >= 0) spinnerPresets.setSelection(pos)
            toast("Preset '$name' (Color + Volume) saved!")
        }.setNegativeButton("Cancel", null).show()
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
        tvActiveAdjusts.text = if (parts.isEmpty()) "Live Adjustments: None (Original)" else "Live Adjust: " + parts.joinToString(" • ")
    }

    private fun hasPendingEdits() = seekBrightness.progress != 100 || seekContrast.progress != 100 || seekSaturation.progress != 100 ||
        seekLightness.progress != 100 || seekShadows.progress != 50 || seekHighlights.progress != 50 || seekHue.progress != 180 ||
        seekWarmth.progress != 50 || seekTint.progress != 50 || etOverlayText.text.toString().trim().isNotEmpty() ||
        overlayImgUri != null || musicUri != null || seekVideoVol.progress != 100

    private fun onOverlayImagePicked(uri: Uri) { overlayImgUri = uri; tvOverlayImgName.text = "Image: " + getDisplayName(uri); isCompareBefore = false; updateCompareUi(); schedulePreviewRefresh(true) }
    private fun adjustPlayerPreviewHeight() {
        val dp = if (videoHeight > videoWidth) 310 else 210; val px = (dp * resources.displayMetrics.density).roundToInt()
        if (playerView.layoutParams.height != px) { playerView.layoutParams.height = px; playerView.requestLayout() }
    }
    private fun formatSec(ms: Long) = String.format(Locale.US, "%.1fs (%02d:%02d)", ms / 1000.0, (ms / 1000L) / 60L, (ms / 1000L) % 60L)
    private fun formatShortTime(ms: Long) = String.format(Locale.US, "%02d:%02d", (ms / 1000L) / 60L, (ms / 1000L) % 60L)

    private fun onVideoPicked(uri: Uri) {
        selectedVideoUri = uri; val ret = MediaMetadataRetriever()
        try {
            ret.setDataSource(this, uri); videoDurationMs = ret.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            val w = ret.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 1080
            val h = ret.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 1920
            val rot = ret.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            if (rot == 90 || rot == 270) { videoWidth = h; videoHeight = w } else { videoWidth = w; videoHeight = h }
            val br = ret.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toIntOrNull() ?: 0
            videoBitrate = if (br > 0) br.coerceIn(4_000_000, 22_000_000) else if (videoWidth * videoHeight >= 1920 * 1080) 10_000_000 else 6_000_000
        } catch (e: Exception) { toast("Video error: ${e.message}"); return } finally { try { ret.release() } catch (_: Exception) {} }

        val beforeMs = if (originalDurationMs > 0L) originalDurationMs else (videoDurationMs + EXACT_CUT_MS)
        val durSummary = "Before: ${formatSec(beforeMs)}  →  After 5s Cut: ${formatSec(videoDurationMs)}"
        tvDurationCompare.text = durSummary; tvVideoInfo.text = "$durSummary (${videoWidth}x${videoHeight})"
        btnYtMetaIcon.visibility = if (currentYtTitle.isNotEmpty() || currentYtDesc.isNotEmpty()) View.VISIBLE else View.GONE
        adjustPlayerPreviewHeight(); isCompareBefore = false; updateCompareUi(); previewSection.visibility = View.VISIBLE
        btnSaveToGallery.visibility = View.VISIBLE; btnShareVideo.visibility = View.VISIBLE; refreshPreview(true)
    }

    private fun updateCompareUi() {
        if (isCompareBefore) {
            tvCompareBadge.text = "ORIGINAL (Before)"; tvCompareBadge.setTextColor(Color.parseColor("#F59E0B")); btnCompare.text = "Show Edited (After)"
            applyPreviewVolume(); musicPreviewPlayer?.pause()
        } else {
            tvCompareBadge.text = "EDITED • 1-Tap=Pause • 2-Tap=Time • Hold=Before"; tvCompareBadge.setTextColor(Color.parseColor("#22D3EE")); btnCompare.text = "Show Original (Before)"
            applyPreviewVolume(); if (exoPlayer?.isPlaying == true) syncMusicPlayback(true)
        }
    }

    private fun schedulePreviewRefresh(immediate: Boolean) {
        if (selectedVideoUri == null) return
        previewRefreshRunnable?.let { mainHandler.removeCallbacks(it) }
        val r = Runnable { refreshPreview(false) }; previewRefreshRunnable = r; mainHandler.postDelayed(r, if (immediate) 80L else 220L)
    }

    private fun refreshPreview(forceSeek: Boolean) {
        val uri = selectedVideoUri ?: return; val p = exoPlayer ?: return
        val pos = if (forceSeek) 0L else max(0L, p.currentPosition); val shouldPlay = if (forceSeek) true else p.isPlaying
        p.stop()
        val fx = if (isCompareBefore) emptyList() else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) buildOverlayOnlyEffects() else buildVideoEffects()
        p.setVideoEffects(fx); p.setMediaItem(MediaItem.fromUri(uri))
        p.seekTo(pos); p.prepare(); applyPreviewVolume(); p.playWhenReady = shouldPlay
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) applyLiveColorPreview()
    }

    private fun buildOverlayOnlyEffects() = buildOverlayBitmap()?.let { listOf(OverlayEffect(ImmutableList.of(BitmapOverlay.createStaticBitmapOverlay(it)))) } ?: emptyList()
    private fun buildClippedMediaItem(uri: Uri) = MediaItem.Builder().setUri(uri).setClippingConfiguration(MediaItem.ClippingConfiguration.Builder().setStartPositionMs(EXACT_CUT_MS).build()).build()

    private fun prepareMusicPreview(uri: Uri) {
        releaseMusicPreview()
        try {
            val mp = MediaPlayer().apply { setDataSource(this@MainActivity, uri); isLooping = true; prepare() }
            val v = (seekMusicVol.progress / 100f).coerceAtMost(1f); mp.setVolume(v, v); musicPreviewPlayer = mp
            if (exoPlayer?.isPlaying == true && !isCompareBefore) mp.start()
        } catch (_: Exception) { releaseMusicPreview() }
    }
    private fun syncMusicPlayback(playing: Boolean) {
        val mp = musicPreviewPlayer ?: return
        try { if (playing && !isCompareBefore) { val v = (seekMusicVol.progress / 100f).coerceAtMost(1f); mp.setVolume(v, v); if (!mp.isPlaying) mp.start() } else if (mp.isPlaying) mp.pause() } catch (_: Exception) {}
    }
    private fun releaseMusicPreview() { try { musicPreviewPlayer?.stop(); musicPreviewPlayer?.release() } catch (_: Exception) {}; musicPreviewPlayer = null }

    private fun buildVideoEffects(): List<Effect> {
        val list = mutableListOf<Effect>()
        val shadows = (seekShadows.progress - 50) / 100f; val highlights = (seekHighlights.progress - 50) / 100f
        val br = ((seekBrightness.progress - 100) / 150f) + (shadows * 0.25f); if (abs(br) > 0.005f) list.add(Brightness(br.coerceIn(-0.8f, 0.8f)))
        val ct = ((seekContrast.progress - 100) / 120f) - (shadows * 0.15f) + (highlights * 0.18f); if (abs(ct) > 0.005f) list.add(Contrast(ct.coerceIn(-0.8f, 0.8f)))
        val sat = (seekSaturation.progress - 100).toFloat(); val light = ((seekLightness.progress - 100) * 0.6f) + (highlights * 28f) + (shadows * 12f); val hue = (seekHue.progress - 180).toFloat()
        if (abs(sat) > 0.1f || abs(light) > 0.1f || abs(hue) > 0.1f) list.add(HslAdjustment.Builder().adjustHue(hue).adjustSaturation(sat).adjustLightness(light.coerceIn(-100f, 100f)).build())
        val warmth = (seekWarmth.progress - 50) / 140f; val tint = (seekTint.progress - 50) / 140f
        if (abs(warmth) > 0.005f || abs(tint) > 0.005f) list.add(RgbAdjustment.Builder().setRedScale((1f + warmth + tint * 0.35f).coerceIn(0.4f, 1.6f)).setGreenScale((1f - tint * 0.65f).coerceIn(0.4f, 1.6f)).setBlueScale((1f - warmth + tint * 0.35f).coerceIn(0.4f, 1.6f)).build())
        buildOverlayBitmap()?.let { list.add(OverlayEffect(ImmutableList.of(BitmapOverlay.createStaticBitmapOverlay(it)))) }
        return list
    }

    private fun buildOverlayBitmap(): Bitmap? {
        val text = etOverlayText.text.toString().trim(); if (text.isEmpty() && overlayImgUri == null) return null
        val scale = min(1f, 1280f / max(videoWidth, videoHeight).toFloat()); val cw = max(320, (videoWidth * scale).roundToInt()); val ch = max(320, (videoHeight * scale).roundToInt())
        val outBmp = Bitmap.createBitmap(cw, ch, Bitmap.Config.ARGB_8888); val canvas = Canvas(outBmp)
        val alphaInt = (((seekOverlayAlpha.progress + 10) / 100f) * 255f).roundToInt().coerceIn(25, 255); val posIdx = spinnerOverlayPos.selectedItemPosition; val margin = cw * 0.04f
        overlayImgUri?.let { uri ->
            try { contentResolver.openInputStream(uri)?.use { stream -> BitmapFactory.decodeStream(stream)?.let { src ->
                val tw = cw * ((seekOverlayScale.progress + 10) / 100f); val th = tw * (src.height.toFloat() / max(1, src.width).toFloat())
                val (lx, ty) = computeCoords(posIdx, cw.toFloat(), ch.toFloat(), tw, th, margin)
                canvas.drawBitmap(src, null, RectF(lx, ty, lx + tw, ty + th), Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { alpha = alphaInt }); src.recycle()
            } } } catch (_: Exception) {}
        }
        if (text.isNotEmpty()) {
            val ts = (seekTextSize.progress + 16) * (cw / 720f)
            val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = textColorValues[spinnerTextColor.selectedItemPosition]; textSize = ts; typeface = Typeface.DEFAULT_BOLD; alpha = alphaInt; setShadowLayer(4f, 2f, 2f, Color.argb(180, 0, 0, 0)) }
            val lines = text.split("\n"); var maxW = 0f; lines.forEach { maxW = max(maxW, tp.measureText(it)) }
            val padX = ts * 0.45f; val padY = ts * 0.3f; val bw = maxW + padX * 2f; val bh = tp.fontSpacing * lines.size + padY * 2f
            val (bx, by) = computeCoords(posIdx, cw.toFloat(), ch.toFloat(), bw, bh, margin)
            if (switchTextBg.isChecked) canvas.drawRoundRect(RectF(bx, by, bx + bw, by + bh), 14f, 14f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; alpha = (alphaInt * 0.65f).roundToInt() })
            var curY = by + padY - tp.ascent(); lines.forEach { canvas.drawText(it, bx + padX, curY, tp); curY += tp.fontSpacing }
        }
        return outBmp
    }

    private fun computeCoords(posIdx: Int, cw: Float, ch: Float, w: Float, h: Float, margin: Float): Pair<Float, Float> {
        val x = when (posIdx) { 3, 5 -> margin; 4, 6 -> cw - w - margin; else -> (cw - w) / 2f }
        val y = when (posIdx) { 1, 3, 4 -> margin; 2 -> (ch - h) / 2f; else -> ch - h - margin }
        return Pair(x.coerceIn(0f, max(0f, cw - w)), y.coerceIn(0f, max(0f, ch - h)))
    }

    private fun startExportWithEditsAndSaveToGallery() {
        val uri = selectedVideoUri ?: return; exoPlayer?.pause(); syncMusicPlayback(false); setExportUi(true)
        tvProgress.text = "Applying Edits & Saving..."; progressBar.progress = 2
        val vidVol = seekVideoVol.progress / 100f
        val audioProcs = if (abs(vidVol - 1.0f) > 0.01f) listOf<AudioProcessor>(VolumeAudioProcessor(vidVol)) else emptyList()
        val editedVideo = EditedMediaItem.Builder(MediaItem.fromUri(uri)).setEffects(Effects(audioProcs, buildVideoEffects())).build()
        val outFile = File(StorageHelper.getDraftsDir(this), "edited_${System.currentTimeMillis()}.mp4")
        val encoderFactory = DefaultEncoderFactory.Builder(this).setEnableFallback(true).setRequestedVideoEncoderSettings(VideoEncoderSettings.Builder().setBitrate(videoBitrate).build()).build()
        val transformer = Transformer.Builder(this).setVideoMimeType(MimeTypes.VIDEO_H264).setAudioMimeType(MimeTypes.AUDIO_AAC).setEncoderFactory(encoderFactory)
            .addListener(object : Transformer.Listener {
                override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                    stopProgressPolling(); if (currentDraftFile != null && currentDraftFile != outFile) currentDraftFile?.delete()
                    currentDraftFile = outFile; setExportUi(false); resetAllAdjustments(); updateStorageUi(); saveFileToGallery(outFile)
                }
                override fun onError(composition: Composition, exportResult: ExportResult, exportException: ExportException) { stopProgressPolling(); outFile.delete(); setExportUi(false); toast("Export Error: ${exportException.message}") }
            }).build()
        activeTransformer = transformer
        val mUri = musicUri
        if (mUri != null) {
            val dur = max(1000L, videoDurationMs); val mDur = getDurationMs(mUri); val musVol = seekMusicVol.progress / 100f; val items = mutableListOf<EditedMediaItem>()
            if (mDur > 0L) {
                var cov = 0L
                while (cov < dur) {
                    val rem = dur - cov; val ib = MediaItem.Builder().setUri(mUri)
                    if (rem < mDur) ib.setClippingConfiguration(MediaItem.ClippingConfiguration.Builder().setEndPositionMs(rem).build())
                    items.add(EditedMediaItem.Builder(ib.build()).setEffects(Effects(listOf(VolumeAudioProcessor(musVol)), emptyList())).build()); cov += min(mDur, rem)
                }
            }
            if (items.isNotEmpty()) transformer.start(Composition.Builder(listOf(EditedMediaItemSequence(editedVideo), EditedMediaItemSequence(items))).build(), outFile.absolutePath)
            else transformer.start(editedVideo, outFile.absolutePath)
        } else transformer.start(editedVideo, outFile.absolutePath)
        startProgressPolling(transformer)
    }

    private fun saveFileToGallery(file: File) {
        if (!file.exists()) { toast("Video file nahi mili"); return }
        val outName = "VideoCutter_Chandu_${System.currentTimeMillis()}.mp4"
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val cv = ContentValues().apply { put(MediaStore.Video.Media.DISPLAY_NAME, outName); put(MediaStore.Video.Media.MIME_TYPE, "video/mp4"); put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/VideoCutter"); put(MediaStore.Video.Media.IS_PENDING, 1) }
                contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, cv)?.let { uri ->
                    contentResolver.openOutputStream(uri)?.use { out -> FileInputStream(file).use { it.copyTo(out) } }
                    cv.clear(); cv.put(MediaStore.Video.Media.IS_PENDING, 0); contentResolver.update(uri, cv, null, null)
                }
            } else {
                @Suppress("DEPRECATION")
                val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES), "VideoCutter").apply { if (!exists()) mkdirs() }
                val dest = File(dir, outName); FileInputStream(file).use { inp -> FileOutputStream(dest).use { inp.copyTo(it) } }
                MediaScannerConnection.scanFile(this, arrayOf(dest.absolutePath), arrayOf("video/mp4"), null)
            }
            progressBar.visibility = View.VISIBLE; progressBar.progress = 100; tvProgress.visibility = View.VISIBLE; tvProgress.text = "Saved to Gallery -> Movies/VideoCutter!"
            AlertDialog.Builder(this).setTitle("Gallery Mein Save Ho Gaya!").setMessage("Video Movies/VideoCutter mein save ho chuka hai.\n\nKya app ka internal storage abhi khali karein?")
                .setPositiveButton("Haan, Space Khali Karein") { _, _ ->
                    val freed = StorageHelper.clearEverything(this)
                    currentDraftFile = null; selectedVideoUri = null; originalDurationMs = 0L; currentYtTitle = ""; currentYtDesc = ""; loadedYoutubeUrl = ""
                    previewSection.visibility = View.GONE; btnSaveToGallery.visibility = View.GONE; btnShareVideo.visibility = View.GONE
                    updateStorageUi(); updateNextButtonState(); toast("${StorageHelper.formatBytes(freed)} khali ho gaya!")
                }.setNegativeButton("Nahi, App Mein Rakhein", null).show()
        } catch (e: Exception) { toast("Gallery save failed: ${e.message}") }
    }

    private fun startProgressPolling(transformer: Transformer) {
        val holder = ProgressHolder()
        val r = object : Runnable {
            override fun run() {
                if (activeTransformer !== transformer) return
                if (transformer.getProgress(holder) == Transformer.PROGRESS_STATE_AVAILABLE) { val pct = holder.progress.coerceIn(0, 99); progressBar.progress = pct; tvProgress.text = "Applying Edits & Saving... $pct%" }
                mainHandler.postDelayed(this, 200)
            }
        }
        progressRunnable = r; mainHandler.postDelayed(r, 200)
    }

    private fun stopProgressPolling() { progressRunnable?.let { mainHandler.removeCallbacks(it) }; progressRunnable = null; activeTransformer = null }
    private fun cancelExport() { stopProgressPolling(); try { activeTransformer?.cancel() } catch (_: Exception) {}; setExportUi(false); toast("Cancelled") }
    private fun setExportUi(running: Boolean) {
        btnPickVideo.isEnabled = !running; btnPasteUrl.isEnabled = !running; btnSaveToGallery.isEnabled = !running
        btnCancelExport.visibility = if (running) View.VISIBLE else View.GONE; progressBar.visibility = if (running) View.VISIBLE else View.GONE; tvProgress.visibility = if (running) View.VISIBLE else View.GONE
    }
    private fun getDurationMs(uri: Uri): Long {
        val ret = MediaMetadataRetriever()
        return try { ret.setDataSource(this, uri); ret.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L }
        catch (_: Exception) { 0L } finally { try { ret.release() } catch (_: Exception) {} }
    }
    private fun getDisplayName(uri: Uri): String {
        contentResolver.query(uri, null, null, null, null)?.use { c -> val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME); if (idx >= 0 && c.moveToFirst()) return c.getString(idx) ?: "file" }
        return uri.lastPathSegment ?: "file"
    }
    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
    override fun onPause() { super.onPause(); exoPlayer?.pause(); syncMusicPlayback(false) }
    override fun onDestroy() {
        super.onDestroy(); stopProgressPolling(); stopSmoothLoadingTicker(); previewRefreshRunnable?.let { mainHandler.removeCallbacks(it) }
        hideTimePopupRunnable?.let { mainHandler.removeCallbacks(it) }; try { activeTransformer?.cancel() } catch (_: Exception) {}; try { loudnessEnhancer?.release() } catch (_: Exception) {}
        exoPlayer?.release(); exoPlayer = null; releaseMusicPreview(); bgExecutor.shutdownNow()
    }

    private class VolumeAudioProcessor(private val volume: Float) : BaseAudioProcessor() {
        override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
            if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT) throw AudioProcessor.UnhandledAudioFormatException(inputAudioFormat)
            return inputAudioFormat
        }
        override fun queueInput(inputBuffer: ByteBuffer) {
            if (inputBuffer.remaining() == 0) return; val out = replaceOutputBuffer(inputBuffer.remaining())
            while (inputBuffer.remaining() >= 2) out.putShort((inputBuffer.getShort() * volume).roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort())
            out.flip()
        }
    }
}