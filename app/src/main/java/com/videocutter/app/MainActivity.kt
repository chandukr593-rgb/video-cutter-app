package com.videocutter.app

import android.Manifest
import android.annotation.SuppressLint
import android.content.*
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.*
import android.graphics.drawable.BitmapDrawable
import android.media.*
import android.media.audiofx.LoudnessEnhancer
import android.net.Uri
import android.os.*
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.text.Editable
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.TextWatcher
import android.text.style.BackgroundColorSpan
import android.text.style.ForegroundColorSpan
import android.util.AttributeSet
import android.view.*
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.AppCompatTextView
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.media3.common.*
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.*
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.transformer.*
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.google.android.material.card.MaterialCardView
import com.google.common.collect.ImmutableList
import com.yausername.youtubedl_android.YoutubeDL
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.util.Locale
import java.util.concurrent.Executors
import kotlin.math.*

@OptIn(UnstableApi::class)
class MainActivity : AppCompatActivity() {

    companion object { private const val EXACT_CUT_MS = 5000L }

    private lateinit var tvStorageInfo: TextView; private lateinit var btnCleanStorage: Button
    private lateinit var tabEditContainer: View; private lateinit var tabProjectsContainer: View
    private lateinit var btnTabEdit: Button; private lateinit var btnTabProjects: Button
    private lateinit var projectsListContainer: LinearLayout; private lateinit var tvNoProjects: TextView
    private lateinit var etYoutubeUrl: EditText; private lateinit var btnPasteUrl: Button; private lateinit var btnNextYt: Button
    private lateinit var qualLoadingBox: View; private lateinit var tvFetchingQualities: TextView
    private lateinit var ytProgressLayout: LinearLayout; private lateinit var ytProgressBar: ProgressBar; private lateinit var tvYtStatus: TextView
    private lateinit var btnPickVideo: Button; private lateinit var tvVideoInfo: TextView
    private lateinit var previewSection: View; private lateinit var previewStage: FrameLayout
    private lateinit var playerView: PlayerView; private lateinit var overlayLayerBox: FrameLayout
    private lateinit var overlayPlayerView: PlayerView; private lateinit var overlayImageView: ImageView; private lateinit var overlayTextView: TextView
    private lateinit var btnHoldCompareIcon: ImageButton; private lateinit var btnYtMetaIcon: ImageButton
    private lateinit var tvVideoTimePopup: TextView; private lateinit var tvCompareBadge: TextView
    private lateinit var tvDurationCompare: TextView; private lateinit var tvFooterVersion: TextView

    private lateinit var headerAdjust: LinearLayout; private lateinit var arrowAdjust: TextView; private lateinit var contentAdjust: LinearLayout
    private lateinit var spinnerPresets: Spinner; private lateinit var btnApplyPreset: Button; private lateinit var btnSavePreset: Button
    private lateinit var btnDeletePreset: Button; private lateinit var btnResetAdjust: Button
    private lateinit var seekBrightness: SeekBar; private lateinit var tvBrightnessVal: TextView
    private lateinit var seekContrast: SeekBar; private lateinit var tvContrastVal: TextView
    private lateinit var seekSaturation: SeekBar; private lateinit var tvSaturationVal: TextView

    private lateinit var headerOverlay: LinearLayout; private lateinit var arrowOverlay: TextView; private lateinit var contentOverlay: LinearLayout
    private lateinit var etOverlayText: EditText; private lateinit var spinnerTextColor: Spinner
    private lateinit var seekTextSize: SeekBar; private lateinit var tvTextSizeVal: TextView
    private lateinit var tvOverlayMediaName: TextView; private lateinit var tvOverlayVolVal: TextView; private lateinit var seekOverlayVideoVol: SeekBar
    private lateinit var btnModeMove: Button; private lateinit var btnModeSize: Button
    private lateinit var tvOverlayTransformInfo: TextView; private lateinit var overlayTouchPad: FrameLayout; private lateinit var tvTouchPadHint: TextView
    private lateinit var seekOverlayAlpha: SeekBar; private lateinit var tvOverlayAlphaVal: TextView

    private lateinit var headerMusic: LinearLayout; private lateinit var arrowMusic: TextView; private lateinit var contentMusic: LinearLayout
    private lateinit var btnPickMusic: Button; private lateinit var btnClearMusic: Button; private lateinit var tvMusicName: TextView
    private lateinit var seekVideoVol: SeekBar; private lateinit var tvVideoVolVal: TextView; private lateinit var seekMusicVol: SeekBar; private lateinit var tvMusicVolVal: TextView
    private lateinit var btnCancelExport: Button; private lateinit var progressBar: ProgressBar; private lateinit var tvProgress: TextView
    private lateinit var btnSaveToGallery: Button; private lateinit var btnShareVideo: Button

    private var btnPickOverlayMedia: Button? = null
    private var seekTextStroke: SeekBar? = null; private var tvTextStrokeVal: TextView? = null; private var spinnerStrokeColor: Spinner? = null
    private var seekTextAlpha: SeekBar? = null; private var tvTextAlphaVal: TextView? = null
    private var seekStrokeAlpha: SeekBar? = null; private var tvStrokeAlphaVal: TextView? = null
    private var alightRulerView: AlightRulerView? = null
    private var ratioButtons = mutableListOf<Pair<String, Button>>()
    private var textStrokeWidthPx = 4f; private var textStrokeColorIdx = 0; private var textOpacityPct = 100; private var strokeOpacityPct = 100

    private var selectedVideoUri: Uri? = null; private var currentProjectPath = ""
    private var lastExportedGalleryFile: File? = null; private var lastExportedGalleryUri: Uri? = null
    private var loadedYoutubeUrl = ""; private var isBusyYouTube = false; private var ignoreNextPresetSelect = true
    private var currentYtTitle = ""; private var currentYtDesc = ""
    private var videoDurationMs = 0L; private var videoWidth = 1080; private var videoHeight = 1920; private var videoBitrate = 8_000_000

    private var overlayImgUri: Uri? = null; private var overlayVidUri: Uri? = null; private var overlayVidDurMs = 0L
    private var overlaySrcW = 1080; private var overlaySrcH = 1080; private var overlayCropRect = RectF(0f, 0f, 1f, 1f)
    private var hasSavedCropState = false; private var savedCropZoom = 1f; private var savedCropBoxNorm: RectF? = null
    private var selectedRatioLabel = "Free"; private var overlayCroppedBmp: Bitmap? = null
    private var overlayNormX = 0.5f; private var overlayNormY = 0.5f; private var overlayScale = 0.35f; private var isMoveMode = true; private var musicUri: Uri? = null
    private var lastOvW = -1; private var lastOvH = -1; private var lastTextRenderMs = 0L

    private var exoPlayer: ExoPlayer? = null; private var overlayExoPlayer: ExoPlayer? = null
    private var loudnessEnhancer: LoudnessEnhancer? = null; private var overlayLoudness: LoudnessEnhancer? = null
    private var musicPreviewPlayer: MediaPlayer? = null; private var isCompareBefore = false; private var isHoldingVideoForBefore = false
    private var hadVideoEffects = false; private var resumePlaybackAfterPause = false
    private var activeTransformer: Transformer? = null
    private val mainHandler = Handler(Looper.getMainLooper()); private val bgExecutor = Executors.newFixedThreadPool(3)
    private val thumbCache = HashMap<String, Bitmap>()
    private var progressRunnable: Runnable? = null; private var previewRefreshRunnable: Runnable? = null; private var hideTimePopupRunnable: Runnable? = null
    private lateinit var presetManager: PresetManager; private var presetsList: List<AdjustPreset> = emptyList()

    private val textColorNames = arrayOf("White", "Yellow", "Red", "Cyan", "Green", "Black")
    private val textColorValues = intArrayOf(Color.WHITE, Color.YELLOW, Color.parseColor("#FF4444"), Color.CYAN, Color.parseColor("#22C55E"), Color.BLACK)
    private val strokeColorNames = arrayOf("Black", "White", "Yellow", "Red", "Cyan", "Green")
    private val strokeColorValues = intArrayOf(Color.BLACK, Color.WHITE, Color.YELLOW, Color.parseColor("#FF4444"), Color.CYAN, Color.parseColor("#22C55E"))

    private val pickVideoGalleryLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { res -> res.data?.data?.let { startGalleryService(it) } }
    private val pickVideoFallbackLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let { startGalleryService(it) } }
    private val pickOverlayGalleryLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { res -> res.data?.data?.let { handleOverlayMediaPicked(it) } }
    private val pickOverlayMediaLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let { handleOverlayMediaPicked(it) } }
    private val pickMusicLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let { musicUri = it; tvMusicName.text = "Music: " + getDisplayName(it); prepareMusicPreview(it) } }
    private val storagePermLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted -> if (granted) startFinalExportToGallery() else toast("Storage permission chahiye") }
    private val notifPermLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) {}

    private fun <T : View> findByName(name: String): T? { val id = resources.getIdentifier(name, "id", packageName); return if (id != 0) findViewById<T>(id) else null }
    private fun findAlightRuler(root: View): AlightRulerView? {
        if (root is AlightRulerView) return root
        if (root is ViewGroup) for (i in 0 until root.childCount) findAlightRuler(root.getChildAt(i))?.let { return it }
        return null
    }
    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).roundToInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try {
            setContentView(R.layout.activity_main)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            presetManager = PresetManager(this); bindViews(); setupEnhancedUi()
            tvFooterVersion.text = "Create By Chandu • v${BuildConfig.VERSION_NAME}"
            setupSpinners(); loadPresetsSpinner(); initPlayers()
            setupListeners(); updateStorageUi(); updateNextButtonState(); updateRatioButtonsUi(); updateTransformModeUi()
            UpdateManager.checkForMandatoryUpdate(this)
            mainHandler.post {
                val openPath = intent?.getStringExtra("open_project_path") ?: ProjectStore.getLastProjectPath(this)
                if (!openPath.isNullOrEmpty()) loadProjectByPath(openPath)
            }
            mainHandler.postDelayed({
                Thread {
                    try {
                        YouTubeHelper.ensureInit(this)
                        val prefs = getSharedPreferences("yt_engine_prefs", MODE_PRIVATE)
                        if (System.currentTimeMillis() - prefs.getLong("last_ytdlp_update", 0L) > 86_400_000L) {
                            try { YoutubeDL.getInstance().updateYoutubeDL(applicationContext); prefs.edit().putLong("last_ytdlp_update", System.currentTimeMillis()).apply() } catch (_: Exception) {}
                        }
                    } catch (_: Exception) {}
                }.start()
            }, 1500L)
        } catch (e: Exception) {
            val loc = e.stackTrace.firstOrNull()?.let { "\n(${it.fileName}:${it.lineNumber})" } ?: ""
            AlertDialog.Builder(this).setTitle("Error").setMessage((e.message ?: "Error") + loc).setPositiveButton("OK", null).show()
        }
    }

    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); setIntent(intent); intent.getStringExtra("open_project_path")?.let { loadProjectByPath(it); switchTab(true) } }
    override fun onResume() {
        super.onResume()
        try {
            updateStorageUi()
            if (tabProjectsContainer.visibility == View.VISIBLE) refreshProjectsTab()
            attachServiceListener()
            if (VideoTaskService.isRunning) { isBusyYouTube = true; updateNextButtonState(); ytProgressLayout.visibility = View.VISIBLE; ytProgressBar.progress = VideoTaskService.currentPct; tvYtStatus.text = VideoTaskService.currentStatus }
            if (resumePlaybackAfterPause && selectedVideoUri != null && tabEditContainer.visibility == View.VISIBLE) {
                resumePlaybackAfterPause = false
                exoPlayer?.let { p ->
                    if (p.playbackState == Player.STATE_IDLE) p.prepare()
                    p.playWhenReady = true
                    p.play()
                }
            }
        } catch (_: Exception) {}
    }
    override fun onPause() {
        super.onPause()
        resumePlaybackAfterPause = exoPlayer?.isPlaying == true
        VideoTaskService.listener = null
        exoPlayer?.pause(); overlayExoPlayer?.pause(); syncMusicPlayback(false)
    }

    private fun attachServiceListener() {
        VideoTaskService.listener = { pct, status, finished, newPath, err ->
            if (!finished) { isBusyYouTube = true; updateNextButtonState(); ytProgressLayout.visibility = View.VISIBLE; ytProgressBar.isIndeterminate = false; ytProgressBar.progress = pct; tvYtStatus.text = status }
            else { isBusyYouTube = false; ytProgressLayout.visibility = View.GONE; updateNextButtonState(); if (tabProjectsContainer.visibility == View.VISIBLE) refreshProjectsTab(); updateStorageUi(); if (err != null) toast(err) else if (!newPath.isNullOrEmpty()) loadProjectByPath(newPath) }
        }
    }

    private fun bindViews() {
        tvStorageInfo = findViewById(R.id.tvStorageInfo); btnCleanStorage = findViewById(R.id.btnCleanStorage)
        tabEditContainer = findViewById(R.id.tabEditContainer); tabProjectsContainer = findViewById(R.id.tabProjectsContainer)
        btnTabEdit = findViewById(R.id.btnTabEdit); btnTabProjects = findViewById(R.id.btnTabProjects)
        projectsListContainer = findViewById(R.id.projectsListContainer); tvNoProjects = findViewById(R.id.tvNoProjects)
        etYoutubeUrl = findViewById(R.id.etYoutubeUrl); btnPasteUrl = findViewById(R.id.btnPasteUrl); btnNextYt = findViewById(R.id.btnNextYt)
        qualLoadingBox = findViewById(R.id.qualLoadingBox); tvFetchingQualities = findViewById(R.id.tvFetchingQualities)
        ytProgressLayout = findViewById(R.id.ytProgressLayout); ytProgressBar = findViewById(R.id.ytProgressBar); tvYtStatus = findViewById(R.id.tvYtStatus)
        btnPickVideo = findViewById(R.id.btnPickVideo); tvVideoInfo = findViewById(R.id.tvVideoInfo)
        previewSection = findViewById(R.id.previewSection); previewStage = findViewById(R.id.previewStage)
        playerView = findViewById(R.id.playerView); overlayLayerBox = findViewById(R.id.overlayLayerBox)
        overlayPlayerView = findViewById(R.id.overlayPlayerView); overlayImageView = findViewById(R.id.overlayImageView); overlayTextView = findViewById(R.id.overlayTextView)
        btnHoldCompareIcon = findViewById(R.id.btnHoldCompareIcon); btnYtMetaIcon = findViewById(R.id.btnYtMetaIcon)
        tvVideoTimePopup = findViewById(R.id.tvVideoTimePopup); tvCompareBadge = findViewById(R.id.tvCompareBadge)
        tvDurationCompare = findViewById(R.id.tvDurationCompare); tvFooterVersion = findViewById(R.id.tvFooterVersion)
        headerAdjust = findViewById(R.id.headerAdjust); arrowAdjust = findViewById(R.id.arrowAdjust); contentAdjust = findViewById(R.id.contentAdjust)
        spinnerPresets = findViewById(R.id.spinnerPresets); btnApplyPreset = findViewById(R.id.btnApplyPreset); btnSavePreset = findViewById(R.id.btnSavePreset)
        btnDeletePreset = findViewById(R.id.btnDeletePreset); btnResetAdjust = findViewById(R.id.btnResetAdjust)
        seekBrightness = findViewById(R.id.seekBrightness); tvBrightnessVal = findViewById(R.id.tvBrightnessVal)
        seekContrast = findViewById(R.id.seekContrast); tvContrastVal = findViewById(R.id.tvContrastVal)
        seekSaturation = findViewById(R.id.seekSaturation); tvSaturationVal = findViewById(R.id.tvSaturationVal)
        headerOverlay = findViewById(R.id.headerOverlay); arrowOverlay = findViewById(R.id.arrowOverlay); contentOverlay = findViewById(R.id.contentOverlay)
        etOverlayText = findViewById(R.id.etOverlayText); spinnerTextColor = findViewById(R.id.spinnerTextColor)
        seekTextSize = findViewById(R.id.seekTextSize); tvTextSizeVal = findViewById(R.id.tvTextSizeVal)
        tvOverlayMediaName = findViewById(R.id.tvOverlayMediaName); tvOverlayVolVal = findViewById(R.id.tvOverlayVolVal); seekOverlayVideoVol = findViewById(R.id.seekOverlayVideoVol)
        btnModeMove = findViewById(R.id.btnModeMove); btnModeSize = findViewById(R.id.btnModeSize)
        tvOverlayTransformInfo = findViewById(R.id.tvOverlayTransformInfo); overlayTouchPad = findViewById(R.id.overlayTouchPad); tvTouchPadHint = findViewById(R.id.tvTouchPadHint)
        seekOverlayAlpha = findViewById(R.id.seekOverlayAlpha); tvOverlayAlphaVal = findViewById(R.id.tvOverlayAlphaVal)
        headerMusic = findViewById(R.id.headerMusic); arrowMusic = findViewById(R.id.arrowMusic); contentMusic = findViewById(R.id.contentMusic)
        btnPickMusic = findViewById(R.id.btnPickMusic); btnClearMusic = findViewById(R.id.btnClearMusic); tvMusicName = findViewById(R.id.tvMusicName)
        seekVideoVol = findViewById(R.id.seekVideoVol); tvVideoVolVal = findViewById(R.id.tvVideoVolVal); seekMusicVol = findViewById(R.id.seekMusicVol); tvMusicVolVal = findViewById(R.id.tvMusicVolVal)
        btnCancelExport = findViewById(R.id.btnCancelExport); progressBar = findViewById(R.id.progressBar); tvProgress = findViewById(R.id.tvProgress)
        btnSaveToGallery = findViewById(R.id.btnSaveToGallery); btnShareVideo = findViewById(R.id.btnShareVideo)
    }

    private fun firstTitleView(header: LinearLayout, arrow: View): TextView? = (0 until header.childCount).map { header.getChildAt(it) }.firstOrNull { it is TextView && it !== arrow } as? TextView
    private fun detach(v: View?) { (v?.parent as? ViewGroup)?.removeView(v) }
    private fun safeRow(v: View?, container: View): View? = (v?.parent as? LinearLayout)?.takeIf { it.orientation == LinearLayout.HORIZONTAL && it !== container } ?: v
    private fun makeSubTabButton(title: String) = Button(this).apply {
        text = title; textSize = 12f; setTypeface(null, Typeface.BOLD)
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(40)).apply { topMargin = dp(8) }
        setBackgroundColor(Color.parseColor("#1E293B")); setTextColor(Color.parseColor("#CBD5E1"))
    }
    private fun makeSectionCard() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL; setBackgroundColor(Color.parseColor("#0B1120"))
        setPadding(dp(10), dp(10), dp(10), dp(10))
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(8) }
    }
    private fun makeLabel(t: String, topDp: Int = 8) = TextView(this).apply { text = t; setTextColor(Color.parseColor("#E2E8F0")); textSize = 12f; setPadding(0, dp(topDp), 0, dp(2)) }
private fun setupEnhancedUi() {
        firstTitleView(headerAdjust, arrowAdjust)?.let { tv ->
            val sb = SpannableStringBuilder("Color Adjust  &  Presets"); val i = sb.indexOf("&")
            if (i >= 0) { sb.setSpan(BackgroundColorSpan(Color.parseColor("#0284C7")), i, i + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE); sb.setSpan(ForegroundColorSpan(Color.WHITE), i, i + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE) }
            tv.text = sb
        }
        listOf(R.id.tvLightnessVal, R.id.seekLightness, R.id.tvShadowsVal, R.id.seekShadows, R.id.tvHighlightsVal, R.id.seekHighlights, R.id.tvWarmthVal, R.id.seekWarmth, R.id.tvTintVal, R.id.seekTint, R.id.tvHueVal, R.id.seekHue).forEach { findViewById<View>(it)?.visibility = View.GONE }

        firstTitleView(headerOverlay, arrowOverlay)?.text = "Text & Overlay"
        findByName<View>("switchTextBg")?.visibility = View.GONE
        previewStage.clipChildren = true; previewStage.clipToPadding = true
        overlayLayerBox.clipChildren = true; overlayLayerBox.clipToPadding = true

        btnPickOverlayMedia = findByName<Button>("btnPickOverlayMedia")?.apply { text = "Pick Photo / Video" } ?: run {
            findByName<Button>("btnPickOverlayVid")?.visibility = View.GONE; findByName<Button>("btnClearOverlayMedia")?.visibility = View.GONE
            findByName<Button>("btnPickOverlayImg")?.apply { text = "Pick Photo / Video"; setBackgroundColor(Color.parseColor("#0284C7")) }
        }

        val existingRuler = findAlightRuler(contentOverlay); detach(existingRuler)
        alightRulerView = (existingRuler ?: AlightRulerView(this)).apply {
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
            visibility = View.GONE; setScaleValue(overlayScale)
            onScaleDrag = { s -> overlayScale = s; syncOverlayLayer(false) }
        }

        val modeTarget = safeRow(btnModeMove, contentOverlay)
        if (modeTarget is LinearLayout) {
            modeTarget.removeAllViews()
            modeTarget.addView(btnModeSize, LinearLayout.LayoutParams(0, dp(38), 1f).apply { marginEnd = dp(6) })
            modeTarget.addView(btnModeMove, LinearLayout.LayoutParams(0, dp(38), 1f).apply { marginStart = dp(6) })
        }

        val pickTarget = safeRow(btnPickOverlayMedia, contentOverlay)
        listOfNotNull(pickTarget, tvOverlayMediaName, tvOverlayVolVal, seekOverlayVideoVol, modeTarget, tvOverlayTransformInfo, overlayTouchPad, tvOverlayAlphaVal, seekOverlayAlpha, etOverlayText, spinnerTextColor, tvTextSizeVal, seekTextSize).forEach { detach(it) }
        contentOverlay.removeAllViews()

        val ovBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(0, dp(4), 0, dp(4)) }
        pickTarget?.let { ovBox.addView(it) }; ovBox.addView(tvOverlayMediaName)
        ovBox.addView(TextView(this).apply { text = "Overlay Frame / Crop:"; setTextColor(Color.parseColor("#94A3B8")); textSize = 11f; setPadding(0, dp(6), 0, dp(4)) })
        val ratioRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        ratioButtons.clear()
        listOf("Free", "1:1", "9:16", "16:9", "4:5", "✂️").forEachIndexed { idx, lbl ->
            val b = Button(this).apply {
                text = lbl; textSize = 10f; setPadding(0, 0, 0, 0); minWidth = 0; minimumWidth = 0
                layoutParams = LinearLayout.LayoutParams(0, dp(34), 1f).apply { if (idx > 0) marginStart = dp(4) }
                setOnClickListener { onRatioButtonClicked(lbl) }
            }
            ratioRow.addView(b)
            if (lbl != "✂️") ratioButtons.add(lbl to b) else { b.setBackgroundColor(Color.parseColor("#0284C7")); b.setTextColor(Color.WHITE) }
        }
        ovBox.addView(ratioRow); ovBox.addView(tvOverlayVolVal); ovBox.addView(seekOverlayVideoVol)
        ovBox.addView(tvOverlayAlphaVal); ovBox.addView(seekOverlayAlpha)

        val btnOvAdjTab = makeSubTabButton("▶  OVERLAY ADJUST (Size & X/Y)")
        val ovAdjBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; visibility = View.GONE; setPadding(0, dp(6), 0, dp(4)) }
        modeTarget?.let { ovAdjBox.addView(it) }
        ovAdjBox.addView(tvOverlayTransformInfo)
        overlayTouchPad.layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(115)).apply { topMargin = dp(4) }
        overlayTouchPad.addView(alightRulerView, 0)
        ovAdjBox.addView(overlayTouchPad)
        ovBox.addView(btnOvAdjTab); ovBox.addView(ovAdjBox)

        val btnTxtTab = makeSubTabButton("▶  TEXT")
        val txtBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; visibility = View.GONE; setPadding(0, dp(8), 0, dp(4)) }
        txtBox.addView(etOverlayText)

        val slidersSec = makeSectionCard()
        slidersSec.addView(TextView(this).apply { text = "SIZE & OPACITY"; setTextColor(Color.parseColor("#22D3EE")); textSize = 11f; setTypeface(null, Typeface.BOLD); setPadding(0, 0, 0, dp(4)) })
        val tvTxtAlp = makeLabel("Text Opacity: 100%"); val sbTxtAlp = SeekBar(this).apply { max = 100; progress = 100 }
        val tvStrk = makeLabel("Text Stroke: 4"); val sbStrk = SeekBar(this).apply { max = 20; progress = 4 }
        val tvStrkAlp = makeLabel("Stroke Opacity: 100%"); val sbStrkAlp = SeekBar(this).apply { max = 100; progress = 100 }
        slidersSec.addView(tvTextSizeVal); slidersSec.addView(seekTextSize)
        slidersSec.addView(tvTxtAlp); slidersSec.addView(sbTxtAlp)
        slidersSec.addView(tvStrk); slidersSec.addView(sbStrk)
        slidersSec.addView(tvStrkAlp); slidersSec.addView(sbStrkAlp)

        val colorsSec = makeSectionCard()
        colorsSec.addView(TextView(this).apply { text = "COLORS"; setTextColor(Color.parseColor("#FACC15")); textSize = 11f; setTypeface(null, Typeface.BOLD); setPadding(0, 0, 0, dp(4)) })
        val spStrkCol = Spinner(this).apply { layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(38)).apply { topMargin = dp(2) } }
        colorsSec.addView(makeLabel("Text Color:", 2)); colorsSec.addView(spinnerTextColor)
        colorsSec.addView(makeLabel("Stroke Color:", 6)); colorsSec.addView(spStrkCol)

        txtBox.addView(slidersSec); txtBox.addView(colorsSec)
        tvTextAlphaVal = tvTxtAlp; seekTextAlpha = sbTxtAlp; tvTextStrokeVal = tvStrk; seekTextStroke = sbStrk; spinnerStrokeColor = spStrkCol; tvStrokeAlphaVal = tvStrkAlp; seekStrokeAlpha = sbStrkAlp

        btnOvAdjTab.setOnClickListener {
            val open = ovAdjBox.visibility != View.VISIBLE
            ovAdjBox.visibility = if (open) View.VISIBLE else View.GONE
            btnOvAdjTab.text = if (open) "▲  OVERLAY ADJUST (Size & X/Y)" else "▶  OVERLAY ADJUST (Size & X/Y)"
            btnOvAdjTab.setBackgroundColor(Color.parseColor(if (open) "#0284C7" else "#1E293B")); btnOvAdjTab.setTextColor(Color.parseColor(if (open) "#FFFFFF" else "#CBD5E1"))
            if (open && txtBox.visibility == View.VISIBLE) { txtBox.visibility = View.GONE; btnTxtTab.text = "▶  TEXT"; btnTxtTab.setBackgroundColor(Color.parseColor("#1E293B")); btnTxtTab.setTextColor(Color.parseColor("#CBD5E1")) }
        }
        btnTxtTab.setOnClickListener {
            val open = txtBox.visibility != View.VISIBLE
            txtBox.visibility = if (open) View.VISIBLE else View.GONE
            btnTxtTab.text = if (open) "▲  TEXT" else "▶  TEXT"
            btnTxtTab.setBackgroundColor(Color.parseColor(if (open) "#0284C7" else "#1E293B")); btnTxtTab.setTextColor(Color.parseColor(if (open) "#FFFFFF" else "#CBD5E1"))
            if (open && ovAdjBox.visibility == View.VISIBLE) { ovAdjBox.visibility = View.GONE; btnOvAdjTab.text = "▶  OVERLAY ADJUST (Size & X/Y)"; btnOvAdjTab.setBackgroundColor(Color.parseColor("#1E293B")); btnOvAdjTab.setTextColor(Color.parseColor("#CBD5E1")) }
        }
        contentOverlay.addView(ovBox); contentOverlay.addView(btnTxtTab); contentOverlay.addView(txtBox)

        firstTitleView(headerMusic, arrowMusic)?.text = "Sound & Background Music"
        val musTarget = safeRow(btnPickMusic, contentMusic)
        listOfNotNull(tvVideoVolVal, seekVideoVol, musTarget, tvMusicName, tvMusicVolVal, seekMusicVol).forEach { detach(it) }
        contentMusic.removeAllViews()
        val sndBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(0, dp(4), 0, dp(4)) }
        sndBox.addView(tvVideoVolVal); sndBox.addView(seekVideoVol)
        val btnMusTab = makeSubTabButton("▶  BACKGROUND MUSIC")
        val musBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; visibility = View.GONE; setPadding(0, dp(8), 0, dp(4)) }
        listOfNotNull(musTarget, tvMusicName, tvMusicVolVal, seekMusicVol).forEach { musBox.addView(it) }
        btnMusTab.setOnClickListener {
            val open = musBox.visibility != View.VISIBLE
            sndBox.visibility = if (open) View.GONE else View.VISIBLE; musBox.visibility = if (open) View.VISIBLE else View.GONE
            btnMusTab.text = if (open) "▲  BACKGROUND MUSIC (Tap for Sound)" else "▶  BACKGROUND MUSIC"
            btnMusTab.setBackgroundColor(Color.parseColor(if (open) "#0284C7" else "#1E293B")); btnMusTab.setTextColor(Color.parseColor(if (open) "#FFFFFF" else "#CBD5E1"))
        }
        contentMusic.addView(sndBox); contentMusic.addView(btnMusTab); contentMusic.addView(musBox)
    }

    private fun updateTransformModeUi() {
        btnModeSize.backgroundTintList = ColorStateList.valueOf(Color.parseColor(if (!isMoveMode) "#22D3EE" else "#334155"))
        btnModeSize.setTextColor(Color.parseColor(if (!isMoveMode) "#000000" else "#FFFFFF")); btnModeSize.text = "⤢ Size"
        btnModeMove.backgroundTintList = ColorStateList.valueOf(Color.parseColor(if (isMoveMode) "#22D3EE" else "#334155"))
        btnModeMove.setTextColor(Color.parseColor(if (isMoveMode) "#000000" else "#FFFFFF")); btnModeMove.text = "✥ Move (X / Y)"
        alightRulerView?.visibility = if (isMoveMode) View.GONE else View.VISIBLE
        alightRulerView?.setScaleValue(overlayScale)
        tvTouchPadHint.visibility = if (isMoveMode) View.VISIBLE else View.GONE
        tvTouchPadHint.text = "Swipe here to move layer (X / Y)"
    }

    private fun updateRatioButtonsUi() = ratioButtons.forEach { (l, b) -> val s = l == selectedRatioLabel; b.setBackgroundColor(Color.parseColor(if (s) "#22D3EE" else "#1E293B")); b.setTextColor(Color.parseColor(if (s) "#000000" else "#E2E8F0")) }
    private fun ratioValueForLabel(lbl: String) = when (lbl) { "1:1" -> 1f; "9:16" -> 9f / 16f; "16:9" -> 16f / 9f; "4:5" -> 4f / 5f; else -> 0f }

    private fun onRatioButtonClicked(lbl: String) {
        if (lbl != "✂️") { selectedRatioLabel = lbl; updateRatioButtonsUi() }
        if (overlayImgUri == null && overlayVidUri == null) return
        openOverlayCropDialog(selectedRatioLabel)
    }

    private fun loadOverlaySampleBitmap(): Bitmap? {
        overlayImgUri?.let { uri ->
            return try {
                contentResolver.openInputStream(uri)?.use { s ->
                    val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }; BitmapFactory.decodeStream(s, null, o)
                    val sample = (max(o.outWidth, o.outHeight) / 1080).coerceAtLeast(1)
                    contentResolver.openInputStream(uri)?.use { s2 -> BitmapFactory.decodeStream(s2, null, BitmapFactory.Options().apply { inSampleSize = sample }) }
                }
            } catch (_: Exception) { null }
        }
        overlayVidUri?.let { uri -> val r = MediaMetadataRetriever(); return try { r.setDataSource(this, uri); r.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC) } catch (_: Exception) { null } finally { try { r.release() } catch (_: Exception) {} } }
        return null
    }

    private fun openOverlayCropDialog(initRatio: String) {
        val sampleBmp = loadOverlaySampleBitmap() ?: run { toast("Overlay media load nahi hua"); return }
        var dlgRatio = initRatio
        val cropView = OverlayCropView(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(340))
            setImageAndState(sampleBmp, overlayCropRect, ratioValueForLabel(dlgRatio), hasSavedCropState, savedCropZoom, savedCropBoxNorm)
        }
        val dlgRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, 0, 0, dp(8)) }
        val dlgBtns = mutableListOf<Pair<String, Button>>()
        fun refreshBtns() = dlgBtns.forEach { (l, b) -> b.setBackgroundColor(Color.parseColor(if (l == dlgRatio) "#22D3EE" else "#1E293B")); b.setTextColor(Color.parseColor(if (l == dlgRatio) "#000000" else "#FFFFFF")) }
        listOf("Free", "1:1", "9:16", "16:9", "4:5").forEachIndexed { idx, l ->
            val b = Button(this).apply {
                text = l; textSize = 11f; setPadding(0, 0, 0, 0); minWidth = 0; minimumWidth = 0
                layoutParams = LinearLayout.LayoutParams(0, dp(36), 1f).apply { if (idx > 0) marginStart = dp(4) }
                setOnClickListener { dlgRatio = l; refreshBtns(); cropView.setAspectRatio(ratioValueForLabel(l)) }
            }
            dlgRow.addView(b); dlgBtns.add(l to b)
        }
        refreshBtns()
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(Color.parseColor("#0F172A")); setPadding(dp(14), dp(12), dp(14), dp(8)); addView(dlgRow); addView(cropView) }
        AlertDialog.Builder(this).setTitle("Overlay Frame & Crop").setView(root)
            .setNeutralButton("Cancel") { _, _ -> cropView.clearBitmap(); sampleBmp.recycle() }
            .setPositiveButton("Apply Crop") { _, _ ->
                overlayCropRect = cropView.getNormalizedCropRect(); hasSavedCropState = true
                savedCropZoom = cropView.getCurrentZoom(); savedCropBoxNorm = cropView.getNormalizedViewCropBox()
                selectedRatioLabel = dlgRatio; updateRatioButtonsUi(); applyOverlayCropToPreview()
                cropView.clearBitmap(); sampleBmp.recycle()
            }
            .setOnCancelListener { cropView.clearBitmap(); sampleBmp.recycle() }.show()
    }

    private fun applyOverlayCropToPreview() {
        overlayCroppedBmp?.recycle(); overlayCroppedBmp = null
        overlayImgUri?.let { uri ->
            bgExecutor.execute {
                var cropped: Bitmap? = null; var sw = 1; var sh = 1
                try {
                    contentResolver.openInputStream(uri)?.use { s ->
                        BitmapFactory.decodeStream(s)?.let { full ->
                            sw = max(1, full.width); sh = max(1, full.height)
                            val l = (overlayCropRect.left * full.width).roundToInt().coerceIn(0, full.width - 2)
                            val t = (overlayCropRect.top * full.height).roundToInt().coerceIn(0, full.height - 2)
                            val r = (overlayCropRect.right * full.width).roundToInt().coerceIn(l + 1, full.width)
                            val b = (overlayCropRect.bottom * full.height).roundToInt().coerceIn(t + 1, full.height)
                            cropped = Bitmap.createBitmap(full, l, t, r - l, b - t); if (cropped !== full) full.recycle()
                        }
                    }
                } catch (_: Exception) {}
                mainHandler.post {
                    if (isFinishing || isDestroyed || overlayImgUri != uri) { cropped?.recycle(); return@post }
                    overlaySrcW = sw; overlaySrcH = sh
                    cropped?.let { overlayCroppedBmp = it; overlayImageView.setImageBitmap(it); overlayImageView.scaleType = ImageView.ScaleType.FIT_XY }
                    syncOverlayLayer(true, true)
                }
            }
            return
        }
        syncOverlayLayer(true, true)
    }

    private fun switchTab(editTab: Boolean) {
        tabEditContainer.visibility = if (editTab) View.VISIBLE else View.GONE; tabProjectsContainer.visibility = if (editTab) View.GONE else View.VISIBLE
        btnTabEdit.setBackgroundColor(Color.parseColor(if (editTab) "#0284C7" else "#1E293B")); btnTabEdit.setTextColor(Color.parseColor(if (editTab) "#FFFFFF" else "#94A3B8"))
        btnTabProjects.setBackgroundColor(Color.parseColor(if (!editTab) "#0284C7" else "#1E293B")); btnTabProjects.setTextColor(Color.parseColor(if (!editTab) "#FFFFFF" else "#94A3B8"))
        if (!editTab) { exoPlayer?.pause(); overlayExoPlayer?.pause(); syncMusicPlayback(false); refreshProjectsTab() }
    }

    private fun refreshProjectsTab() {
        val list = ProjectStore.getProjects(this); projectsListContainer.removeAllViews(); tvNoProjects.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
        for (proj in list) {
            val f = File(proj.filePath); if (!f.exists()) continue
            val card = MaterialCardView(this).apply { layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = 18 }; radius = 28f; setCardBackgroundColor(Color.parseColor("#111827")); strokeColor = Color.parseColor("#24324D"); strokeWidth = 2; cardElevation = 0f }
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(22, 22, 22, 22) }
            val thumb = ImageView(this).apply { layoutParams = LinearLayout.LayoutParams(150, 190); scaleType = ImageView.ScaleType.CENTER_CROP; setBackgroundColor(Color.BLACK) }
            val cached = thumbCache[proj.filePath]
            if (cached != null) thumb.setImageBitmap(cached) else bgExecutor.execute {
                val r = MediaMetadataRetriever()
                val bmp = try { r.setDataSource(proj.filePath); r.getFrameAtTime(5_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC) } catch (_: Exception) { null } finally { try { r.release() } catch (_: Exception) {} }
                if (bmp != null) mainHandler.post { thumbCache[proj.filePath] = bmp; thumb.setImageBitmap(bmp) }
            }
            val info = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { marginStart = 24 } }
            val title = TextView(this).apply { text = proj.ytTitle.ifBlank { f.name }; setTextColor(Color.WHITE); textSize = 14f; setTypeface(null, Typeface.BOLD); maxLines = 2 }
            val cutMs = max(0L, proj.origDurationMs - EXACT_CUT_MS)
            val meta = TextView(this).apply { text = "Before: ${formatShortTime(proj.origDurationMs)} → Cut: ${formatShortTime(cutMs)}\nSize: ${StorageHelper.formatBytes(f.length())}"; setTextColor(Color.parseColor("#4ADE80")); textSize = 11f; setPadding(0, 8, 0, 8) }
            val btnRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            val btnOpen = Button(this).apply { text = "Edit"; setBackgroundColor(Color.parseColor("#0284C7")); setTextColor(Color.WHITE); textSize = 11f; setOnClickListener { loadProjectByPath(proj.filePath); switchTab(true) } }
            val btnDel = Button(this).apply { text = "Delete"; setBackgroundColor(Color.parseColor("#B91C1C")); setTextColor(Color.WHITE); textSize = 11f; layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { marginStart = 14 }; setOnClickListener { thumbCache.remove(proj.filePath); ProjectStore.deleteProject(this@MainActivity, proj.filePath); if (currentProjectPath == proj.filePath) { currentProjectPath = ""; selectedVideoUri = null; previewSection.visibility = View.GONE }; refreshProjectsTab(); updateStorageUi(); toast("Project deleted!") } }
            btnRow.addView(btnOpen); btnRow.addView(btnDel); info.addView(title); info.addView(meta); info.addView(btnRow)
            row.addView(thumb); row.addView(info); card.addView(row); card.setOnClickListener { loadProjectByPath(proj.filePath); switchTab(true) }; projectsListContainer.addView(card)
        }
    }

    private fun loadProjectByPath(path: String) {
        val f = File(path); if (!f.exists()) return
        val item = ProjectStore.getProjects(this).firstOrNull { it.filePath == path }
        currentProjectPath = path; ProjectStore.setLastProjectPath(this, path)
        currentYtTitle = item?.ytTitle ?: ""; currentYtDesc = item?.ytDesc ?: ""; loadedYoutubeUrl = item?.ytUrl ?: ""
        if (!item?.ytUrl.isNullOrEmpty()) etYoutubeUrl.setText(item?.ytUrl)
        updateNextButtonState(); onVideoPicked(Uri.fromFile(f))
    }

    private fun setupSpinners() {
        spinnerTextColor.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, textColorNames)
        spinnerStrokeColor?.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, strokeColorNames)
    }
    private fun loadPresetsSpinner() { ignoreNextPresetSelect = true; presetsList = presetManager.getCustomPresets(); spinnerPresets.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, if (presetsList.isEmpty()) listOf("Abhi koi saved preset nahi hai") else presetsList.map { it.name }) }
@SuppressLint("ClickableViewAccessibility")
    private fun initPlayers() {
        exoPlayer = ExoPlayer.Builder(this).build().apply {
            repeatMode = Player.REPEAT_MODE_ONE
            addListener(object : Player.Listener {
                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    syncMusicPlayback(isPlaying)
                    overlayExoPlayer?.let { op ->
                        if (isPlaying && !isCompareBefore && overlayVidUri != null) {
                            val pos = max(0L, exoPlayer?.currentPosition ?: 0L)
                            if (pos < overlayVidDurMs) {
                                if (abs(op.currentPosition - pos) > 350L) op.seekTo(pos)
                                if (op.playbackState == Player.STATE_IDLE) op.prepare()
                                op.playWhenReady = true
                                op.play()
                            } else op.pause()
                        } else op.pause()
                    }
                }
                override fun onAudioSessionIdChanged(audioSessionId: Int) { setupLoudnessEnhancer(audioSessionId) }
            })
        }
        playerView.useController = false
        playerView.resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
        playerView.setKeepContentOnPlayerReset(false)
        playerView.setShutterBackgroundColor(Color.TRANSPARENT)
        playerView.player = exoPlayer

        overlayExoPlayer = ExoPlayer.Builder(this).build().apply {
            repeatMode = Player.REPEAT_MODE_OFF
            addListener(object : Player.Listener {
                override fun onAudioSessionIdChanged(audioSessionId: Int) { try { overlayLoudness?.release() } catch (_: Exception) {}; overlayLoudness = null; if (audioSessionId != C.AUDIO_SESSION_ID_UNSET && audioSessionId != 0) try { overlayLoudness = LoudnessEnhancer(audioSessionId); applyOverlayVolume() } catch (_: Exception) {} }
            })
        }
        overlayPlayerView.useController = false
        overlayPlayerView.setKeepContentOnPlayerReset(false)
        overlayPlayerView.setShutterBackgroundColor(Color.TRANSPARENT)
        overlayPlayerView.player = overlayExoPlayer

        val gd = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onDown(e: MotionEvent) = true
            override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
                exoPlayer?.let { p ->
                    if (p.isPlaying) {
                        p.pause()
                    } else {
                        if (p.playbackState == Player.STATE_ENDED) p.seekTo(0L)
                        if (p.playbackState == Player.STATE_IDLE) p.prepare()
                        p.playWhenReady = true
                        p.play()
                    }
                }
                return true
            }
            override fun onDoubleTap(e: MotionEvent): Boolean { showTempVideoTimeOverlay(); return true }
            override fun onLongPress(e: MotionEvent) { isHoldingVideoForBefore = true; setCompareState(true, forcePlay = true) }
        })
        playerView.setOnTouchListener { _, ev ->
            gd.onTouchEvent(ev)
            if ((ev.action == MotionEvent.ACTION_UP || ev.action == MotionEvent.ACTION_CANCEL) && isHoldingVideoForBefore) {
                isHoldingVideoForBefore = false; setCompareState(false, forcePlay = true)
            }
            true
        }
    }

    private fun showTempVideoTimeOverlay() {
        val p = exoPlayer ?: return; val cur = max(0L, p.currentPosition); val tot = if (isCompareBefore) videoDurationMs else max(0L, videoDurationMs - EXACT_CUT_MS)
        tvVideoTimePopup.text = "${formatShortTime(cur)} / ${formatShortTime(tot)}\n(${String.format(Locale.US, "%.1fs", tot / 1000.0)} ${if (isCompareBefore) "Original" else "5s Cut"})"
        tvVideoTimePopup.visibility = View.VISIBLE; hideTimePopupRunnable?.let { mainHandler.removeCallbacks(it) }
        val r = Runnable { tvVideoTimePopup.visibility = View.GONE }; hideTimePopupRunnable = r; mainHandler.postDelayed(r, 2500L)
    }

    private fun setCompareState(before: Boolean, forcePlay: Boolean = false) {
        if (isCompareBefore == before) return
        val cur = max(0L, exoPlayer?.currentPosition ?: 0L)
        val maxOrig = max(0L, videoDurationMs - 200L)
        val maxCut = max(0L, videoDurationMs - EXACT_CUT_MS - 200L)
        val mappedPos = if (before) (cur + EXACT_CUT_MS).coerceIn(0L, maxOrig) else (cur - EXACT_CUT_MS).coerceIn(0L, maxCut)
        isCompareBefore = before
        updateCompareUi()
        refreshPreview(false, mappedPos, forcePlay)
    }

    private fun shouldUseViewRenderEffect(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && playerView.videoSurfaceView is TextureView

    private fun applyLiveColorPreview() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        val surf = playerView.videoSurfaceView ?: return
        if (!shouldUseViewRenderEffect() || isCompareBefore) {
            surf.setRenderEffect(null)
            return
        }
        val brShift = ((seekBrightness.progress - 100) / 150f) * 255f
        val ct = (1f + ((seekContrast.progress - 100) / 120f)).coerceIn(0.2f, 2.2f)
        val sat = (1f + (seekSaturation.progress - 100) / 100f).coerceIn(0f, 2.5f)
        if (abs(brShift) < 0.5f && abs(ct - 1f) < 0.01f && abs(sat - 1f) < 0.01f) {
            surf.setRenderEffect(null)
            return
        }
        val cm = ColorMatrix().apply { setSaturation(sat) }
        val t = 128f * (1f - ct) + brShift
        cm.postConcat(ColorMatrix(floatArrayOf(ct, 0f, 0f, 0f, t, 0f, ct, 0f, 0f, t, 0f, 0f, ct, 0f, t, 0f, 0f, 0f, 1f, 0f)))
        surf.setRenderEffect(RenderEffect.createColorFilterEffect(ColorMatrixColorFilter(cm)))
    }

    private fun setupLoudnessEnhancer(id: Int) { try { loudnessEnhancer?.release() } catch (_: Exception) {}; loudnessEnhancer = null; if (id != C.AUDIO_SESSION_ID_UNSET && id != 0) try { loudnessEnhancer = LoudnessEnhancer(id); applyPreviewVolume() } catch (_: Exception) {} }
    private fun applyPreviewVolume() {
        val p = exoPlayer ?: return; if (isCompareBefore) { p.volume = 1f; try { loudnessEnhancer?.enabled = false } catch (_: Exception) {}; return }
        val vol = seekVideoVol.progress / 100f
        if (vol <= 1f) { p.volume = vol; try { loudnessEnhancer?.enabled = false } catch (_: Exception) {} }
        else { p.volume = 1f; try { loudnessEnhancer?.setTargetGain((2000.0 * log10(vol.toDouble())).roundToInt().coerceIn(0, 1500)); loudnessEnhancer?.enabled = true } catch (_: Exception) {} }
    }
    private fun applyOverlayVolume() {
        val op = overlayExoPlayer ?: return; if (isCompareBefore) { op.volume = 0f; return }
        val vol = seekOverlayVideoVol.progress / 100f
        if (vol <= 1f) { op.volume = vol; try { overlayLoudness?.enabled = false } catch (_: Exception) {} }
        else { op.volume = 1f; try { overlayLoudness?.setTargetGain((2000.0 * log10(vol.toDouble())).roundToInt().coerceIn(0, 1200)); overlayLoudness?.enabled = true } catch (_: Exception) {} }
    }

    private fun updateNextButtonState() {
        val cur = YouTubeHelper.normalizeUrl(YouTubeHelper.extractUrl(etYoutubeUrl.text.toString()))
        val same = loadedYoutubeUrl.isNotEmpty() && cur == loadedYoutubeUrl; val en = !isBusyYouTube && !same
        btnNextYt.isEnabled = en; btnNextYt.alpha = if (en) 1f else 0.45f; btnNextYt.text = if (same) "Already Loaded (Naya Link Dalein)" else "Next  →"
    }

    private fun setupAccordion(header: LinearLayout, content: LinearLayout, arrow: TextView) {
        val pairs = listOf(Triple(headerAdjust, contentAdjust, arrowAdjust), Triple(headerOverlay, contentOverlay, arrowOverlay), Triple(headerMusic, contentMusic, arrowMusic))
        header.setOnClickListener {
            val open = content.visibility != View.VISIBLE
            for ((_, c, a) in pairs) { if (c === content) { c.visibility = if (open) View.VISIBLE else View.GONE; a.text = if (open) "▲" else "▼" } else { c.visibility = View.GONE; a.text = "▼" } }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun setupListeners() {
        btnTabEdit.setOnClickListener { switchTab(true) }; btnTabProjects.setOnClickListener { switchTab(false) }
        setupAccordion(headerAdjust, contentAdjust, arrowAdjust); setupAccordion(headerOverlay, contentOverlay, arrowOverlay); setupAccordion(headerMusic, contentMusic, arrowMusic)
        btnCleanStorage.setOnClickListener { cleanStorageDirectly() }; btnYtMetaIcon.setOnClickListener { showYtTitleDescDialog() }
        btnHoldCompareIcon.setOnClickListener {
            if (selectedVideoUri == null) return@setOnClickListener
            setCompareState(!isCompareBefore, forcePlay = true)
        }
        etYoutubeUrl.addTextChangedListener(object : TextWatcher { override fun afterTextChanged(s: Editable?) { updateNextButtonState() }; override fun beforeTextChanged(s: CharSequence?, st: Int, c: Int, a: Int) {}; override fun onTextChanged(s: CharSequence?, st: Int, b: Int, c: Int) {} })
        btnPasteUrl.setOnClickListener { val u = YouTubeHelper.extractUrl((getSystemService(CLIPBOARD_SERVICE) as ClipboardManager).primaryClip?.getItemAt(0)?.text?.toString() ?: ""); if (u.isNotBlank()) etYoutubeUrl.setText(u) else toast("Clipboard khaali hai") }
        btnNextYt.setOnClickListener { val u = YouTubeHelper.extractUrl(etYoutubeUrl.text.toString()); if (u.isEmpty() || (!u.contains("youtube.com") && !u.contains("youtu.be"))) toast("Valid YouTube Link daalein!") else fetchQualitiesAndShowDialog(u) }
        btnPickVideo.setOnClickListener { try { pickVideoGalleryLauncher.launch(Intent(Intent.ACTION_PICK, MediaStore.Video.Media.EXTERNAL_CONTENT_URI).apply { type = "video/*" }) } catch (_: Exception) { pickVideoFallbackLauncher.launch(arrayOf("video/*")) } }

        spinnerPresets.onItemSelectedListener = object : AdapterView.OnItemSelectedListener { override fun onItemSelected(p: AdapterView<*>?, v: View?, pos: Int, id: Long) { if (ignoreNextPresetSelect) { ignoreNextPresetSelect = false; return }; if (pos in presetsList.indices) applyPreset(presetsList[pos]) }; override fun onNothingSelected(p: AdapterView<*>?) {} }
        btnApplyPreset.setOnClickListener { if (presetsList.isEmpty()) toast("Pehle apna preset Save karein!") else presetsList.getOrNull(spinnerPresets.selectedItemPosition)?.let { applyPreset(it); toast("Applied: ${it.name}") } }
        btnSavePreset.setOnClickListener { showSavePresetDialog() }
        btnDeletePreset.setOnClickListener { presetsList.getOrNull(spinnerPresets.selectedItemPosition)?.let { presetManager.deleteCustomPreset(it.name); loadPresetsSpinner(); toast("Preset deleted") } }
        btnResetAdjust.setOnClickListener { resetAllAdjustments(); setCompareState(false, forcePlay = true) }

        val onColorSeek = { onUpdate: (Int) -> Unit ->
            object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) { onUpdate(p); if (fromUser) { if (isCompareBefore) setCompareState(false); if (shouldUseViewRenderEffect()) applyLiveColorPreview() else schedulePreviewRefresh(false) } }
                override fun onStartTrackingTouch(sb: SeekBar?) {}; override fun onStopTrackingTouch(sb: SeekBar?) { if (!shouldUseViewRenderEffect()) schedulePreviewRefresh(true) }
            }
        }
        seekBrightness.setOnSeekBarChangeListener(onColorSeek { tvBrightnessVal.text = "Brightness: ${it - 100}" })
        seekContrast.setOnSeekBarChangeListener(onColorSeek { tvContrastVal.text = "Contrast: ${it - 100}" })
        seekSaturation.setOnSeekBarChangeListener(onColorSeek { tvSaturationVal.text = "Saturation: ${it - 100}" })

        btnModeSize.setOnClickListener { isMoveMode = false; updateTransformModeUi() }
        btnModeMove.setOnClickListener { isMoveMode = true; updateTransformModeUi() }
        var lastPadX = 0f; var lastPadY = 0f
        overlayTouchPad.setOnTouchListener { v, ev ->
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> { v.parent?.requestDisallowInterceptTouchEvent(true); lastPadX = ev.x; lastPadY = ev.y; true }
                MotionEvent.ACTION_MOVE -> {
                    v.parent?.requestDisallowInterceptTouchEvent(true); val dx = ev.x - lastPadX; val dy = ev.y - lastPadY; lastPadX = ev.x; lastPadY = ev.y
                    if (isMoveMode) { overlayNormX = (overlayNormX + (dx * 1.6f) / max(100f, v.width.toFloat())).coerceIn(0f, 1f); overlayNormY = (overlayNormY + (dy * 1.6f) / max(100f, v.height.toFloat())).coerceIn(0f, 1f) }
                    else { overlayScale = (overlayScale + (dx / max(150f, v.width.toFloat())) * if (overlayScale > 1f) 1.5f else 1f).coerceIn(0f, 3f); alightRulerView?.setScaleValue(overlayScale) }
                    syncOverlayLayer(false); true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> { v.parent?.requestDisallowInterceptTouchEvent(false); true }
                else -> true
            }
        }
        var lastOvX = 0f; var lastOvY = 0f
        overlayLayerBox.setOnTouchListener { v, ev ->
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> { v.parent?.requestDisallowInterceptTouchEvent(true); lastOvX = ev.rawX; lastOvY = ev.rawY; true }
                MotionEvent.ACTION_MOVE -> { v.parent?.requestDisallowInterceptTouchEvent(true); val dx = ev.rawX - lastOvX; val dy = ev.rawY - lastOvY; lastOvX = ev.rawX; lastOvY = ev.rawY; overlayNormX = (overlayNormX + dx / max(100f, previewStage.width.toFloat())).coerceIn(0f, 1f); overlayNormY = (overlayNormY + dy / max(100f, previewStage.height.toFloat())).coerceIn(0f, 1f); syncOverlayLayer(false); true }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> { v.parent?.requestDisallowInterceptTouchEvent(false); true }
                else -> true
            }
        }

        etOverlayText.addTextChangedListener(object : TextWatcher { override fun afterTextChanged(s: Editable?) { syncOverlayLayer(true, true) }; override fun beforeTextChanged(s: CharSequence?, st: Int, c: Int, a: Int) {}; override fun onTextChanged(s: CharSequence?, st: Int, b: Int, c: Int) {} })
        spinnerTextColor.onItemSelectedListener = object : AdapterView.OnItemSelectedListener { override fun onItemSelected(p: AdapterView<*>?, v: View?, pos: Int, id: Long) { syncOverlayLayer(true, true) }; override fun onNothingSelected(p: AdapterView<*>?) {} }
        seekTextSize.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener { override fun onProgressChanged(sb: SeekBar?, p: Int, u: Boolean) { tvTextSizeVal.text = "Text Size: ${p + 16}"; syncOverlayLayer(true, false) }; override fun onStartTrackingTouch(sb: SeekBar?) {}; override fun onStopTrackingTouch(sb: SeekBar?) { syncOverlayLayer(true, true) } })
        seekTextAlpha?.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener { override fun onProgressChanged(sb: SeekBar?, p: Int, u: Boolean) { textOpacityPct = p; tvTextAlphaVal?.text = "Text Opacity: $p%"; syncOverlayLayer(true, false) }; override fun onStartTrackingTouch(sb: SeekBar?) {}; override fun onStopTrackingTouch(sb: SeekBar?) { syncOverlayLayer(true, true) } })
        seekTextStroke?.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener { override fun onProgressChanged(sb: SeekBar?, p: Int, u: Boolean) { textStrokeWidthPx = p.toFloat(); tvTextStrokeVal?.text = "Text Stroke: $p"; syncOverlayLayer(true, false) }; override fun onStartTrackingTouch(sb: SeekBar?) {}; override fun onStopTrackingTouch(sb: SeekBar?) { syncOverlayLayer(true, true) } })
        spinnerStrokeColor?.onItemSelectedListener = object : AdapterView.OnItemSelectedListener { override fun onItemSelected(p: AdapterView<*>?, v: View?, pos: Int, id: Long) { textStrokeColorIdx = pos; syncOverlayLayer(true, true) }; override fun onNothingSelected(p: AdapterView<*>?) {} }
        seekStrokeAlpha?.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener { override fun onProgressChanged(sb: SeekBar?, p: Int, u: Boolean) { strokeOpacityPct = p; tvStrokeAlphaVal?.text = "Stroke Opacity: $p%"; syncOverlayLayer(true, false) }; override fun onStartTrackingTouch(sb: SeekBar?) {}; override fun onStopTrackingTouch(sb: SeekBar?) { syncOverlayLayer(true, true) } })
        seekOverlayAlpha.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener { override fun onProgressChanged(sb: SeekBar?, p: Int, u: Boolean) { tvOverlayAlphaVal.text = "Overlay Opacity: ${p + 10}%"; syncOverlayLayer(false) }; override fun onStartTrackingTouch(sb: SeekBar?) {}; override fun onStopTrackingTouch(sb: SeekBar?) {} })
        seekOverlayVideoVol.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener { override fun onProgressChanged(sb: SeekBar?, p: Int, u: Boolean) { tvOverlayVolVal.text = "Overlay Video Volume: $p%"; applyOverlayVolume() }; override fun onStartTrackingTouch(sb: SeekBar?) {}; override fun onStopTrackingTouch(sb: SeekBar?) {} })

        btnPickOverlayMedia?.setOnClickListener {
            try { pickOverlayGalleryLauncher.launch(Intent("android.provider.action.PICK_IMAGES")) }
            catch (_: Exception) {
                try { pickOverlayGalleryLauncher.launch(Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI).apply { type = "image/*"; putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("image/*", "video/*")) }) }
                catch (_: Exception) { pickOverlayMediaLauncher.launch(arrayOf("image/*", "video/*")) }
            }
        }
        btnPickMusic.setOnClickListener { pickMusicLauncher.launch(arrayOf("audio/*")) }
        btnClearMusic.setOnClickListener { musicUri = null; tvMusicName.text = "No music selected"; releaseMusicPreview() }
        seekVideoVol.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener { override fun onProgressChanged(sb: SeekBar?, p: Int, u: Boolean) { tvVideoVolVal.text = "Original Video Volume (Boost up to 300%): $p%"; applyPreviewVolume() }; override fun onStartTrackingTouch(sb: SeekBar?) {}; override fun onStopTrackingTouch(sb: SeekBar?) {} })
        seekMusicVol.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener { override fun onProgressChanged(sb: SeekBar?, p: Int, u: Boolean) { tvMusicVolVal.text = "Music Volume: $p%"; val mv = (p / 100f).coerceAtMost(1f); if (!isCompareBefore) musicPreviewPlayer?.setVolume(mv, mv) }; override fun onStartTrackingTouch(sb: SeekBar?) {}; override fun onStopTrackingTouch(sb: SeekBar?) {} })

        btnCancelExport.setOnClickListener { cancelExport() }
        btnSaveToGallery.setOnClickListener {
            if (selectedVideoUri == null) { toast("Pehle video select karein!"); return@setOnClickListener }
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q && ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) { storagePermLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE); return@setOnClickListener }
            startFinalExportToGallery()
        }
        btnShareVideo.setOnClickListener {
            val shareUri = lastExportedGalleryUri ?: run {
                val f = lastExportedGalleryFile ?: File(currentProjectPath)
                if (!f.exists()) { toast("Pehle Save to Gallery karein!"); return@setOnClickListener }
                FileProvider.getUriForFile(this, "$packageName.fileprovider", f)
            }
            startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply { type = "video/mp4"; putExtra(Intent.EXTRA_STREAM, shareUri); addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION) }, "Share Video"))
        }
    }

    private fun handleOverlayMediaPicked(uri: Uri) {
        hasSavedCropState = false; savedCropZoom = 1f; savedCropBoxNorm = null; selectedRatioLabel = "Free"; updateRatioButtonsUi()
        if ((contentResolver.getType(uri) ?: "").startsWith("video/")) setOverlayVideo(uri) else setOverlayImage(uri)
    }

    private fun setOverlayImage(uri: Uri) {
        try { contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) {}
        overlayVidUri = null; overlayExoPlayer?.stop(); overlayPlayerView.visibility = View.GONE; tvOverlayVolVal.visibility = View.GONE; seekOverlayVideoVol.visibility = View.GONE
        overlayImgUri = uri; overlayCropRect = RectF(0f, 0f, 1f, 1f); overlayImageView.visibility = View.VISIBLE
        tvOverlayMediaName.text = "Image: " + getDisplayName(uri); applyOverlayCropToPreview()
    }

    private fun setOverlayVideo(uri: Uri) {
        try { contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) {}
        overlayImgUri = null; overlayCroppedBmp?.recycle(); overlayCroppedBmp = null; overlayImageView.visibility = View.GONE
        overlayVidUri = uri; overlayCropRect = RectF(0f, 0f, 1f, 1f)
        overlayPlayerView.visibility = View.VISIBLE; tvOverlayVolVal.visibility = View.VISIBLE; seekOverlayVideoVol.visibility = View.VISIBLE
        tvOverlayMediaName.text = "Video: " + getDisplayName(uri)
        bgExecutor.execute {
            val r = MediaMetadataRetriever(); var dur = 0L; var sw = 1080; var sh = 1920
            try {
                r.setDataSource(this, uri); dur = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                val vw = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 1080; val vh = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 1920
                val rot = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
                if (rot == 90 || rot == 270) { sw = vh; sh = vw } else { sw = vw; sh = vh }
            } catch (_: Exception) {} finally { try { r.release() } catch (_: Exception) {} }
            mainHandler.post {
                if (isFinishing || isDestroyed || overlayVidUri != uri) return@post
                overlayVidDurMs = dur; overlaySrcW = sw; overlaySrcH = sh
                tvOverlayMediaName.text = "Video: " + getDisplayName(uri) + " (${formatShortTime(overlayVidDurMs)})"
                overlayExoPlayer?.apply {
                    stop(); setMediaItem(MediaItem.fromUri(uri)); prepare(); applyOverlayVolume()
                    val rawPos = max(0L, exoPlayer?.currentPosition ?: 0L)
                    val pos = if (isCompareBefore) max(0L, rawPos - EXACT_CUT_MS) else rawPos
                    if (!isCompareBefore && pos < overlayVidDurMs) { seekTo(pos); if (exoPlayer?.isPlaying == true) { playWhenReady = true; play() } }
                }
                syncOverlayLayer(true, true)
            }
        }
    }

    private fun renderTextStickerBitmap(text: String, textSizePx: Float): Bitmap {
        val tAlpha = ((textOpacityPct / 100f) * 255f).roundToInt().coerceIn(0, 255)
        val sAlpha = ((strokeOpacityPct / 100f) * 255f).roundToInt().coerceIn(0, 255)
        val bAlpha = ((max(textOpacityPct, strokeOpacityPct) / 100f) * 166f).roundToInt().coerceIn(0, 170)
        val strokePx = textStrokeWidthPx * (textSizePx / 28f)
        val fp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = textColorValues[spinnerTextColor.selectedItemPosition]; textSize = textSizePx; typeface = Typeface.DEFAULT_BOLD; alpha = tAlpha }
        val sp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = strokeColorValues[textStrokeColorIdx.coerceIn(strokeColorValues.indices)]; textSize = textSizePx; typeface = Typeface.DEFAULT_BOLD; alpha = sAlpha; style = Paint.Style.STROKE; strokeWidth = strokePx; strokeJoin = Paint.Join.ROUND }
        val lines = text.split("\n"); var maxW = 10f; lines.forEach { maxW = max(maxW, fp.measureText(it)) }
        val padX = textSizePx * 0.48f + strokePx; val padY = textSizePx * 0.32f + strokePx
        val bw = (maxW + padX * 2f).roundToInt().coerceAtLeast(16); val bh = (fp.fontSpacing * lines.size + padY * 2f).roundToInt().coerceAtLeast(16)
        val bmp = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888); val c = Canvas(bmp)
        if (bAlpha > 0) c.drawRoundRect(RectF(0f, 0f, bw.toFloat(), bh.toFloat()), 16f, 16f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; alpha = bAlpha })
        var y = padY - fp.ascent(); lines.forEach { if (strokePx > 0.2f && sAlpha > 0) c.drawText(it, padX, y, sp); if (tAlpha > 0) c.drawText(it, padX, y, fp); y += fp.fontSpacing }
        return bmp
    }

    private fun getCroppedOverlayAspect() = ((overlayCropRect.width() * max(1, overlaySrcW)).coerceAtLeast(1f) / (overlayCropRect.height() * max(1, overlaySrcH)).coerceAtLeast(1f)).coerceIn(0.2f, 5f)

    private fun syncOverlayLayer(updateContent: Boolean, forceTextRender: Boolean = false) {
        val text = etOverlayText.text.toString().trim(); val hasAny = text.isNotEmpty() || overlayImgUri != null || overlayVidUri != null
        tvOverlayTransformInfo.text = "X: ${(overlayNormX * 100).roundToInt()}%  •  Y: ${(overlayNormY * 100).roundToInt()}%  •  Size: ${(overlayScale * 100).roundToInt()}%"
        if (isCompareBefore || !hasAny || overlayScale <= 0.005f) { overlayLayerBox.visibility = View.GONE; return }
        overlayLayerBox.visibility = View.VISIBLE
        val mAlpha = ((seekOverlayAlpha.progress + 10) / 100f).coerceIn(0.1f, 1f)
        overlayImageView.alpha = mAlpha; overlayPlayerView.alpha = mAlpha; overlayLayerBox.alpha = 1f
        if (updateContent) {
            if (text.isNotEmpty()) {
                val now = SystemClock.uptimeMillis()
                if (forceTextRender || now - lastTextRenderMs >= 45L) {
                    lastTextRenderMs = now
                    val st = renderTextStickerBitmap(text, (seekTextSize.progress + 16) * 0.95f)
                    overlayTextView.visibility = View.VISIBLE; overlayTextView.text = ""; overlayTextView.background = BitmapDrawable(resources, st)
                    overlayTextView.layoutParams = (overlayTextView.layoutParams as FrameLayout.LayoutParams).apply { width = st.width; height = st.height }
                }
            } else overlayTextView.visibility = View.GONE
        }
        val sw = previewStage.width; val sh = previewStage.height
        if (sw <= 0 || sh <= 0) { previewStage.post { syncOverlayLayer(false) }; return }
        val bw = (sw * overlayScale).roundToInt().coerceAtLeast(1); val hasMedia = overlayVidUri != null || overlayImgUri != null
        val bh = if (hasMedia) (bw / getCroppedOverlayAspect()).roundToInt().coerceAtLeast(1) else FrameLayout.LayoutParams.WRAP_CONTENT
        if (bw != lastOvW || bh != lastOvH) {
            lastOvW = bw; lastOvH = bh
            overlayLayerBox.layoutParams = (overlayLayerBox.layoutParams as FrameLayout.LayoutParams).apply { width = bw; height = bh; leftMargin = 0; topMargin = 0; gravity = Gravity.TOP or Gravity.START }
        }
        val estH = if (bh == FrameLayout.LayoutParams.WRAP_CONTENT) max(20, max(overlayLayerBox.height, overlayTextView.layoutParams.height)) else bh
        overlayLayerBox.translationX = overlayNormX * sw - bw / 2f
        overlayLayerBox.translationY = overlayNormY * sh - estH / 2f
        if (overlayVidUri != null && bh > 0) {
            val cw = overlayCropRect.width().coerceIn(0.1f, 1f); val ch = overlayCropRect.height().coerceIn(0.1f, 1f)
            overlayPlayerView.scaleX = 1f / cw; overlayPlayerView.scaleY = 1f / ch
            overlayPlayerView.translationX = (0.5f - overlayCropRect.centerX()) * (bw / cw)
            overlayPlayerView.translationY = (0.5f - overlayCropRect.centerY()) * (bh / ch)
        } else { overlayPlayerView.scaleX = 1f; overlayPlayerView.scaleY = 1f; overlayPlayerView.translationX = 0f; overlayPlayerView.translationY = 0f }
    }
private fun startGalleryService(uri: Uri) { isBusyYouTube = true; updateNextButtonState(); ytProgressLayout.visibility = View.VISIBLE; ytProgressBar.progress = 5; tvYtStatus.text = "Importing..."; attachServiceListener(); ContextCompat.startForegroundService(this, Intent(this, VideoTaskService::class.java).apply { action = VideoTaskService.ACTION_GALLERY; putExtra("uri", uri.toString()) }) }
    private fun fetchQualitiesAndShowDialog(rawUrl: String) {
        if (isBusyYouTube) return; isBusyYouTube = true; updateNextButtonState(); qualLoadingBox.visibility = View.VISIBLE; tvFetchingQualities.text = "Loading Qualities..."
        bgExecutor.execute {
            val meta = YouTubeHelper.fetchMetadata(this, rawUrl); val lenStr = YouTubeHelper.formatDurationSec(meta.durationSec); val labels = meta.options.map { it.label }.toTypedArray()
            mainHandler.post {
                qualLoadingBox.visibility = View.GONE; if (isFinishing || isDestroyed) { isBusyYouTube = false; updateNextButtonState(); return@post }
                AlertDialog.Builder(this).setTitle("Quality Choose • Length: $lenStr").setItems(labels) { _, w ->
                    val chosen = meta.options[w]; ytProgressLayout.visibility = View.VISIBLE; ytProgressBar.progress = 1; tvYtStatus.text = "Starting... 1%"; attachServiceListener()
                    ContextCompat.startForegroundService(this, Intent(this, VideoTaskService::class.java).apply { action = VideoTaskService.ACTION_YOUTUBE; putExtra("url", meta.cleanUrl); putExtra("formatId", chosen.formatId); putExtra("qualityPx", chosen.qualityPx); putExtra("preferredClient", meta.usedClient); putExtra("ytTitle", meta.title); putExtra("ytDesc", meta.desc) })
                }.setOnCancelListener { isBusyYouTube = false; updateNextButtonState() }.setNegativeButton("Cancel") { _, _ -> isBusyYouTube = false; updateNextButtonState() }.show()
            }
        }
    }

    private fun showYtTitleDescDialog() {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(44, 24, 44, 16) }
        val tvT = TextView(this).apply { text = currentYtTitle.ifBlank { "(No Title)" }; setTextColor(Color.WHITE); textSize = 14f; setBackgroundColor(Color.parseColor("#1E293B")); setPadding(20, 16, 20, 16) }
        val btnCT = Button(this).apply { text = "Copy Title"; setBackgroundColor(Color.parseColor("#0284C7")); setTextColor(Color.WHITE); setOnClickListener { copyTextToClipboard("Title", currentYtTitle); toast("Title Copied!") } }
        val tvD = TextView(this).apply { text = currentYtDesc.ifBlank { "(No Description)" }; setTextColor(Color.WHITE); textSize = 13f; setBackgroundColor(Color.parseColor("#1E293B")); setPadding(20, 16, 20, 16) }
        val btnCD = Button(this).apply { text = "Copy Description"; setBackgroundColor(Color.parseColor("#16A34A")); setTextColor(Color.WHITE); setOnClickListener { copyTextToClipboard("Description", currentYtDesc); toast("Description Copied!") } }
        box.addView(TextView(this).apply { text = "1. TITLE"; setTextColor(Color.parseColor("#22D3EE")); textSize = 12f; setTypeface(null, Typeface.BOLD) }); box.addView(tvT); box.addView(btnCT)
        box.addView(TextView(this).apply { text = "\n2. DESCRIPTION"; setTextColor(Color.parseColor("#FACC15")); textSize = 12f; setTypeface(null, Typeface.BOLD) }); box.addView(ScrollView(this).apply { layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 380); addView(tvD) }); box.addView(btnCD)
        AlertDialog.Builder(this).setTitle("Title & Description").setView(box).setNegativeButton("Close", null).show()
    }
    private fun copyTextToClipboard(l: String, t: String) { (getSystemService(CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText(l, t)) }

    private fun cleanStorageDirectly() {
        exoPlayer?.stop(); overlayExoPlayer?.stop(); releaseMusicPreview(); thumbCache.clear()
        ProjectStore.getProjects(this).toList().forEach { ProjectStore.deleteProject(this, it.filePath) }
        val freed = StorageHelper.clearEverything(this)
        currentProjectPath = ""; selectedVideoUri = null; lastExportedGalleryFile = null; lastExportedGalleryUri = null
        currentYtTitle = ""; currentYtDesc = ""; loadedYoutubeUrl = ""; etYoutubeUrl.setText("")
        overlayImgUri = null; overlayVidUri = null; overlayCroppedBmp?.recycle(); overlayCroppedBmp = null
        overlayCropRect = RectF(0f, 0f, 1f, 1f); hasSavedCropState = false; savedCropZoom = 1f; savedCropBoxNorm = null
        selectedRatioLabel = "Free"; updateRatioButtonsUi()
        overlayImageView.visibility = View.GONE; overlayPlayerView.visibility = View.GONE; tvOverlayMediaName.text = "No overlay media selected"
        musicUri = null; tvMusicName.text = "No music selected"
        previewSection.visibility = View.GONE; btnSaveToGallery.visibility = View.GONE; btnShareVideo.visibility = View.GONE
        updateStorageUi(); updateNextButtonState(); if (tabProjectsContainer.visibility == View.VISIBLE) refreshProjectsTab()
        toast("${StorageHelper.formatBytes(freed)} + All Projects cleared!")
    }

    private fun updateStorageUi() {
        bgExecutor.execute {
            val txt = "Create By Chandu • ${StorageHelper.formatBytes(StorageHelper.getTotalAppMediaBytes(this))}"
            mainHandler.post { if (!isFinishing && !isDestroyed) tvStorageInfo.text = txt }
        }
    }
    private fun resetAllAdjustments() { seekBrightness.progress = 100; seekContrast.progress = 100; seekSaturation.progress = 100; seekVideoVol.progress = 100; seekMusicVol.progress = 80; applyPreviewVolume(); if (shouldUseViewRenderEffect()) applyLiveColorPreview() else schedulePreviewRefresh(true) }
    private fun applyPreset(p: AdjustPreset) {
        isCompareBefore = false; updateCompareUi(); seekBrightness.progress = p.brightness; seekContrast.progress = p.contrast; seekSaturation.progress = p.saturation
        seekVideoVol.progress = p.videoVolume; seekMusicVol.progress = p.musicVolume
        tvVideoVolVal.text = "Original Video Volume (Boost up to 300%): ${p.videoVolume}%"; tvMusicVolVal.text = "Music Volume: ${p.musicVolume}%"; applyPreviewVolume()
        if (shouldUseViewRenderEffect()) applyLiveColorPreview() else schedulePreviewRefresh(true)
    }
    private fun showSavePresetDialog() {
        val input = EditText(this).apply { hint = "Preset ka naam likhein"; setPadding(40, 30, 40, 30) }
        AlertDialog.Builder(this).setTitle("Preset Ka Naam Likhein").setMessage("Color Adjust + Sound Volume sab save hoga:").setView(input).setPositiveButton("Save") { _, _ ->
            val n = input.text.toString().trim(); if (n.isEmpty()) { toast("Naam likhna zaroori hai"); return@setPositiveButton }
            presetManager.saveCustomPreset(AdjustPreset(n, seekBrightness.progress, seekContrast.progress, seekSaturation.progress, 100, 50, 50, 50, 50, 180, seekVideoVol.progress, seekMusicVol.progress))
            loadPresetsSpinner(); presetsList.indexOfFirst { it.name.equals(n, true) }.takeIf { it >= 0 }?.let { spinnerPresets.setSelection(it) }; toast("Preset '$n' saved!")
        }.setNegativeButton("Cancel", null).show()
    }

    private fun adjustPlayerPreviewFrame() {
        val parentView = previewStage.parent as? View
        val availW = (parentView?.width ?: 0).let {
            if (it > dp(80)) it - (parentView?.paddingLeft ?: 0) - (parentView?.paddingRight ?: 0)
            else resources.displayMetrics.widthPixels - dp(36)
        }.coerceAtLeast(dp(180))

        val aspect = videoWidth.toFloat() / max(1, videoHeight).toFloat()
        val maxH = when {
            aspect < 0.8f -> dp(380)
            aspect <= 1.15f -> dp(320)
            else -> dp(240)
        }
        var targetW = availW
        var targetH = (targetW / aspect).roundToInt()
        if (targetH > maxH) {
            targetH = maxH
            targetW = (targetH * aspect).roundToInt().coerceAtLeast(dp(120))
        }

        val lp = previewStage.layoutParams
        var changed = false
        if (lp.width != targetW) { lp.width = targetW; changed = true }
        if (lp.height != targetH) { lp.height = targetH; changed = true }
        if (lp is LinearLayout.LayoutParams && lp.gravity != Gravity.CENTER_HORIZONTAL) { lp.gravity = Gravity.CENTER_HORIZONTAL; changed = true }
        else if (lp is FrameLayout.LayoutParams && lp.gravity != Gravity.CENTER_HORIZONTAL) { lp.gravity = Gravity.CENTER_HORIZONTAL; changed = true }
        if (changed) {
            previewStage.layoutParams = lp
            previewStage.requestLayout()
            previewStage.post { syncOverlayLayer(false) }
        }
    }

    private fun formatShortTime(ms: Long) = String.format(Locale.US, "%02d:%02d", (ms / 1000L) / 60L, (ms / 1000L) % 60L)

    private fun onVideoPicked(uri: Uri) {
        selectedVideoUri = uri; lastExportedGalleryFile = null; lastExportedGalleryUri = null
        bgExecutor.execute {
            val ret = MediaMetadataRetriever(); var dur = 0L; var vw = 1080; var vh = 1920; var vbr = 8_000_000; var errMsg: String? = null
            try {
                ret.setDataSource(this, uri); dur = ret.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                val w = ret.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 1080; val h = ret.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 1920
                val rot = ret.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
                if (rot == 90 || rot == 270) { vw = h; vh = w } else { vw = w; vh = h }
                val br = ret.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toIntOrNull() ?: 0
                vbr = if (br > 0) br.coerceIn(4_000_000, 22_000_000) else if (vw * vh >= 2_073_600) 10_000_000 else 6_000_000
            } catch (e: Exception) { errMsg = e.message ?: "Error" } finally { try { ret.release() } catch (_: Exception) {} }
            mainHandler.post {
                if (isFinishing || isDestroyed || selectedVideoUri != uri) return@post
                if (errMsg != null) { toast("Video error: $errMsg"); return@post }
                videoDurationMs = dur; videoWidth = vw; videoHeight = vh; videoBitrate = vbr
                if (videoDurationMs <= EXACT_CUT_MS) { toast("Video 5s se bada hona chahiye!"); previewSection.visibility = View.GONE; return@post }
                val sum = "Before: ${formatShortTime(videoDurationMs)}  →  After 5s Cut: ${formatShortTime(max(0L, videoDurationMs - EXACT_CUT_MS))}"
                tvDurationCompare.text = sum; tvVideoInfo.text = "$sum (${videoWidth}x${videoHeight})"; btnYtMetaIcon.visibility = if (currentYtTitle.isNotEmpty() || currentYtDesc.isNotEmpty()) View.VISIBLE else View.GONE
                isCompareBefore = false; updateCompareUi(); previewSection.visibility = View.VISIBLE; btnSaveToGallery.visibility = View.VISIBLE; btnShareVideo.visibility = View.VISIBLE
                adjustPlayerPreviewFrame()
                previewStage.post { adjustPlayerPreviewFrame() }
                refreshPreview(true)
            }
        }
    }

    private fun updateCompareUi() {
        if (isCompareBefore) {
            tvCompareBadge.text = "ORIGINAL (Full Before)"; tvCompareBadge.setTextColor(Color.parseColor("#F59E0B"))
            btnHoldCompareIcon.setColorFilter(Color.parseColor("#F59E0B"))
            applyPreviewVolume(); applyOverlayVolume(); overlayLayerBox.visibility = View.GONE; musicPreviewPlayer?.pause()
        } else {
            tvCompareBadge.text = "EDITED (5s Cut)"; tvCompareBadge.setTextColor(Color.parseColor("#22D3EE"))
            btnHoldCompareIcon.clearColorFilter()
            applyPreviewVolume(); applyOverlayVolume(); syncOverlayLayer(false); if (exoPlayer?.isPlaying == true) syncMusicPlayback(true)
        }
    }

    private fun schedulePreviewRefresh(immediate: Boolean) { if (selectedVideoUri == null) return; previewRefreshRunnable?.let { mainHandler.removeCallbacks(it) }; val r = Runnable { refreshPreview(false) }; previewRefreshRunnable = r; mainHandler.postDelayed(r, if (immediate) 80L else 220L) }

    private fun refreshPreview(forceSeek: Boolean, customPosMs: Long? = null, forcePlay: Boolean = false) {
        val uri = selectedVideoUri ?: return; val p = exoPlayer ?: return
        val pos = customPosMs ?: if (forceSeek) 0L else max(0L, p.currentPosition)
        val play = forceSeek || forcePlay || p.isPlaying
        val effects = if (isCompareBefore || shouldUseViewRenderEffect()) emptyList() else buildColorEffects()
        if (effects.isNotEmpty() || hadVideoEffects) {
            p.setVideoEffects(effects)
            hadVideoEffects = effects.isNotEmpty()
        }
        p.setMediaItem(if (isCompareBefore) MediaItem.fromUri(uri) else buildClippedMediaItem(uri))
        p.seekTo(pos)
        p.prepare()
        applyPreviewVolume()
        p.playWhenReady = play
        if (play) p.play()
        applyLiveColorPreview()
        overlayExoPlayer?.let { op ->
            val ovPos = if (isCompareBefore) max(0L, pos - EXACT_CUT_MS) else pos
            if (!isCompareBefore && overlayVidUri != null && ovPos < overlayVidDurMs) {
                if (op.playbackState == Player.STATE_IDLE) op.prepare()
                op.seekTo(ovPos)
                op.playWhenReady = play
                if (play) op.play() else op.pause()
            } else op.pause()
        }
        syncOverlayLayer(true, true)
    }

    private fun buildClippedMediaItem(uri: Uri) = MediaItem.Builder().setUri(uri).setClippingConfiguration(MediaItem.ClippingConfiguration.Builder().setStartPositionMs(EXACT_CUT_MS).build()).build()
    private fun prepareMusicPreview(uri: Uri) { releaseMusicPreview(); try { val mp = MediaPlayer().apply { setDataSource(this@MainActivity, uri); isLooping = true; prepare() }; val v = (seekMusicVol.progress / 100f).coerceAtMost(1f); mp.setVolume(v, v); musicPreviewPlayer = mp; if (exoPlayer?.isPlaying == true && !isCompareBefore) mp.start() } catch (_: Exception) { releaseMusicPreview() } }
    private fun syncMusicPlayback(playing: Boolean) { val mp = musicPreviewPlayer ?: return; try { if (playing && !isCompareBefore) { val v = (seekMusicVol.progress / 100f).coerceAtMost(1f); mp.setVolume(v, v); if (!mp.isPlaying) mp.start() } else if (mp.isPlaying) mp.pause() } catch (_: Exception) {} }
    private fun releaseMusicPreview() { try { musicPreviewPlayer?.stop(); musicPreviewPlayer?.release() } catch (_: Exception) {}; musicPreviewPlayer = null }

    private fun buildColorEffects(): List<Effect> {
        val list = mutableListOf<Effect>()
        val br = (seekBrightness.progress - 100) / 150f; if (abs(br) > 0.005f) list.add(Brightness(br.coerceIn(-0.8f, 0.8f)))
        val ct = (seekContrast.progress - 100) / 120f; if (abs(ct) > 0.005f) list.add(Contrast(ct.coerceIn(-0.8f, 0.8f)))
        val sat = (seekSaturation.progress - 100).toFloat()
        if (abs(sat) > 0.1f) list.add(HslAdjustment.Builder().adjustSaturation(sat).build())
        return list
    }

    private fun buildTextImageOverlayBitmap(): Bitmap? {
        val text = etOverlayText.text.toString().trim(); if ((text.isEmpty() && overlayImgUri == null) || overlayScale <= 0.005f) return null
        val scale = min(1f, 1280f / max(videoWidth, videoHeight).toFloat()); val cw = max(320, (videoWidth * scale).roundToInt()); val ch = max(320, (videoHeight * scale).roundToInt())
        val outBmp = Bitmap.createBitmap(cw, ch, Bitmap.Config.ARGB_8888); val canvas = Canvas(outBmp)
        val mAlpha = (((seekOverlayAlpha.progress + 10) / 100f) * 255f).roundToInt().coerceIn(25, 255)
        overlayImgUri?.let { uri ->
            try { contentResolver.openInputStream(uri)?.use { s -> BitmapFactory.decodeStream(s)?.let { src ->
                val sl = (overlayCropRect.left * src.width).roundToInt().coerceIn(0, max(0, src.width - 2)); val st = (overlayCropRect.top * src.height).roundToInt().coerceIn(0, max(0, src.height - 2))
                val sr = (overlayCropRect.right * src.width).roundToInt().coerceIn(sl + 1, src.width); val sb = (overlayCropRect.bottom * src.height).roundToInt().coerceIn(st + 1, src.height)
                val tw = cw * overlayScale; val th = tw / getCroppedOverlayAspect(); val lx = overlayNormX * cw - tw / 2f; val ty = overlayNormY * ch - th / 2f
                canvas.drawBitmap(src, Rect(sl, st, sr, sb), RectF(lx, ty, lx + tw, ty + th), Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { alpha = mAlpha }); src.recycle()
            } } } catch (_: Exception) {}
        }
        if (text.isNotEmpty()) {
            val st = renderTextStickerBitmap(text, (seekTextSize.progress + 16) * (cw / 720f))
            canvas.drawBitmap(st, (overlayNormX * cw - st.width / 2f).coerceIn(0f, max(0f, cw - st.width.toFloat())), (overlayNormY * ch - st.height / 2f).coerceIn(0f, max(0f, ch - st.height.toFloat())), null); st.recycle()
        }
        return outBmp
    }

    private fun startFinalExportToGallery() {
        val uri = selectedVideoUri ?: return; exoPlayer?.pause(); overlayExoPlayer?.pause(); syncMusicPlayback(false); setExportUi(true)
        tvProgress.text = "Cutting 5s & Exporting..."; progressBar.progress = 2
        val vidVol = seekVideoVol.progress / 100f; val audioProcs = if (abs(vidVol - 1f) > 0.01f) listOf<AudioProcessor>(VolumeAudioProcessor(vidVol)) else emptyList()
        val videoEffects = buildColorEffects().toMutableList(); buildTextImageOverlayBitmap()?.let { videoEffects.add(OverlayEffect(ImmutableList.of(BitmapOverlay.createStaticBitmapOverlay(it)))) }
        val editedVideo = EditedMediaItem.Builder(buildClippedMediaItem(uri)).setEffects(Effects(audioProcs, videoEffects)).build()
        val stage1File = File(cacheDir, "stage1_${System.currentTimeMillis()}.mp4")
        val ef = DefaultEncoderFactory.Builder(this).setEnableFallback(true).setRequestedVideoEncoderSettings(VideoEncoderSettings.Builder().setBitrate(videoBitrate).build()).build()
        val tBuilder = Transformer.Builder(this).setVideoMimeType(MimeTypes.VIDEO_H264).setAudioMimeType(MimeTypes.AUDIO_AAC).setEncoderFactory(ef)
        if (videoEffects.isEmpty() && audioProcs.isEmpty() && musicUri == null) tBuilder.experimentalSetTrimOptimizationEnabled(true)
        val transformer = tBuilder.addListener(object : Transformer.Listener {
            override fun onCompleted(c: Composition, r: ExportResult) { stopProgressPolling(); val ov = overlayVidUri; if (ov != null && overlayScale > 0.005f) applyVideoOverlayWithFFmpeg(stage1File, ov) else { setExportUi(false); saveFileToGallery(stage1File, true) } }
            override fun onError(c: Composition, r: ExportResult, e: ExportException) { stopProgressPolling(); stage1File.delete(); setExportUi(false); toast("Export Error: ${e.message}") }
        }).build(); activeTransformer = transformer
        val mUri = musicUri
        if (mUri != null) {
            val dur = max(1000L, videoDurationMs - EXACT_CUT_MS); val mDur = getDurationMs(mUri); val musVol = seekMusicVol.progress / 100f; val items = mutableListOf<EditedMediaItem>()
            if (mDur > 0L) { var cov = 0L; while (cov < dur) { val rem = dur - cov; val ib = MediaItem.Builder().setUri(mUri); if (rem < mDur) ib.setClippingConfiguration(MediaItem.ClippingConfiguration.Builder().setEndPositionMs(rem).build()); items.add(EditedMediaItem.Builder(ib.build()).setEffects(Effects(listOf(VolumeAudioProcessor(musVol)), emptyList())).build()); cov += min(mDur, rem) } }
            if (items.isNotEmpty()) transformer.start(Composition.Builder(listOf(EditedMediaItemSequence(editedVideo), EditedMediaItemSequence(items))).build(), stage1File.absolutePath) else transformer.start(editedVideo, stage1File.absolutePath)
        } else transformer.start(editedVideo, stage1File.absolutePath)
        startProgressPolling(transformer)
    }

    private fun applyVideoOverlayWithFFmpeg(mainFile: File, ovUri: Uri) {
        tvProgress.text = "Merging Overlay Video..."; progressBar.progress = 85
        bgExecutor.execute {
            val ovIn = File(cacheDir, "ov_in_${System.currentTimeMillis()}.mp4"); val outFinal = File(cacheDir, "final_${System.currentTimeMillis()}.mp4")
            try {
                contentResolver.openInputStream(ovUri)?.use { inp -> FileOutputStream(ovIn).use { inp.copyTo(it) } }
                val ffmpegBin = File(applicationInfo.nativeLibraryDir, "libffmpeg.so"); val libDirs = mutableListOf(applicationInfo.nativeLibraryDir)
                listOf(noBackupFilesDir, filesDir).forEach { root -> root.walkTopDown().maxDepth(5).filter { it.isDirectory && it.name == "lib" }.forEach { libDirs.add(it.absolutePath) } }
                val ovW = max(2, ((videoWidth * overlayScale).roundToInt() / 2) * 2); val ovH = max(2, ((ovW / getCroppedOverlayAspect()).roundToInt() / 2) * 2)
                val ovX = (overlayNormX * videoWidth - ovW / 2f).roundToInt(); val ovY = (overlayNormY * videoHeight - ovH / 2f).roundToInt()
                val alpha = ((seekOverlayAlpha.progress + 10) / 100f).coerceIn(0.1f, 1f); val ovVol = seekOverlayVideoVol.progress / 100f
                val mainSec = String.format(Locale.US, "%.2f", max(1.0, (videoDurationMs - EXACT_CUT_MS) / 1000.0))
                val cw = overlayCropRect.width().coerceIn(0.05f, 1f); val ch = overlayCropRect.height().coerceIn(0.05f, 1f); val cx = overlayCropRect.left.coerceIn(0f, 1f - cw); val cy = overlayCropRect.top.coerceIn(0f, 1f - ch)
                val cropPrefix = if (cw < 0.995f || ch < 0.995f) "crop=trunc(iw*$cw/2)*2:trunc(ih*$ch/2)*2:trunc(iw*$cx/2)*2:trunc(ih*$cy/2)*2," else ""
                val rOv = MediaMetadataRetriever(); val hasOvAudio = try { rOv.setDataSource(ovIn.absolutePath); rOv.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO) == "yes" } catch (_: Exception) { false } finally { try { rOv.release() } catch (_: Exception) {} }
                val vFilter = if (alpha < 0.99f) "[1:v]${cropPrefix}scale=$ovW:$ovH,format=yuva420p,colorchannelmixer=aa=$alpha[ov];[0:v][ov]overlay=$ovX:$ovY:eof_action=pass[vout]" else "[1:v]${cropPrefix}scale=$ovW:$ovH[ov];[0:v][ov]overlay=$ovX:$ovY:eof_action=pass[vout]"
                val fc = if (hasOvAudio && ovVol > 0.01f) "$vFilter;[1:a]volume=$ovVol[oa];[0:a][oa]amix=inputs=2:duration=first:dropout_transition=0[aout]" else vFilter
                var success = false
                for (vc in listOf("libx264", "mpeg4")) {
                    val cmd = mutableListOf(ffmpegBin.absolutePath, "-y", "-i", mainFile.absolutePath, "-i", ovIn.absolutePath, "-filter_complex", fc, "-map", "[vout]")
                    if (hasOvAudio && ovVol > 0.01f) cmd.addAll(listOf("-map", "[aout]")) else cmd.addAll(listOf("-map", "0:a?"))
                    cmd.addAll(listOf("-t", mainSec, "-c:v", vc)); if (vc == "libx264") cmd.addAll(listOf("-preset", "ultrafast", "-crf", "20")) else cmd.addAll(listOf("-q:v", "4")); cmd.addAll(listOf("-c:a", "aac", outFinal.absolutePath))
                    val pb = ProcessBuilder(cmd).redirectErrorStream(true); pb.environment()["LD_LIBRARY_PATH"] = libDirs.joinToString(":"); val p = pb.start(); p.inputStream.bufferedReader().readText()
                    if (p.waitFor() == 0 && outFinal.exists() && outFinal.length() > 1000) { success = true; break }
                }
                mainHandler.post { setExportUi(false); ovIn.delete(); mainFile.delete(); if (success) saveFileToGallery(outFinal, true) else { outFinal.delete(); toast("Overlay merge failed") } }
            } catch (e: Exception) { mainHandler.post { setExportUi(false); ovIn.delete(); mainFile.delete(); outFinal.delete(); toast("Overlay error: ${e.message}") } }
        }
    }

    private fun saveFileToGallery(file: File, deleteAfter: Boolean) {
        if (!file.exists()) { toast("Video file nahi mili"); return }
        val outName = "VideoCutter_Chandu_${System.currentTimeMillis()}.mp4"
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val cv = ContentValues().apply { put(MediaStore.Video.Media.DISPLAY_NAME, outName); put(MediaStore.Video.Media.MIME_TYPE, "video/mp4"); put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/VideoCutter"); put(MediaStore.Video.Media.IS_PENDING, 1) }
                contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, cv)?.let { uri ->
                    contentResolver.openOutputStream(uri)?.use { out -> FileInputStream(file).use { it.copyTo(out) } }
                    cv.clear(); cv.put(MediaStore.Video.Media.IS_PENDING, 0); contentResolver.update(uri, cv, null, null)
                    lastExportedGalleryUri = uri; lastExportedGalleryFile = null
                }
            } else {
                @Suppress("DEPRECATION")
                val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES), "VideoCutter").apply { if (!exists()) mkdirs() }
                val dest = File(dir, outName); FileInputStream(file).use { inp -> FileOutputStream(dest).use { inp.copyTo(it) } }
                MediaScannerConnection.scanFile(this, arrayOf(dest.absolutePath), arrayOf("video/mp4"), null)
                lastExportedGalleryFile = dest; lastExportedGalleryUri = null
            }
            if (deleteAfter) file.delete(); progressBar.visibility = View.VISIBLE; progressBar.progress = 100; tvProgress.visibility = View.VISIBLE; tvProgress.text = "Saved to Gallery -> Movies/VideoCutter!"; toast("Saved to Gallery!")
        } catch (e: Exception) { toast("Gallery save failed: ${e.message}") }
    }

    private fun startProgressPolling(t: Transformer) {
        val holder = ProgressHolder()
        val r = object : Runnable {
            override fun run() {
                if (activeTransformer !== t) return
                if (t.getProgress(holder) == Transformer.PROGRESS_STATE_AVAILABLE) { val pct = if (overlayVidUri != null) (holder.progress * 0.8f).toInt().coerceIn(0, 80) else holder.progress.coerceIn(0, 99); progressBar.progress = pct; tvProgress.text = "Exporting... $pct%" }
                mainHandler.postDelayed(this, 200)
            }
        }
        progressRunnable = r; mainHandler.postDelayed(r, 200)
    }

    private fun stopProgressPolling() { progressRunnable?.let { mainHandler.removeCallbacks(it) }; progressRunnable = null; activeTransformer = null }
    private fun cancelExport() { stopProgressPolling(); try { activeTransformer?.cancel() } catch (_: Exception) {}; setExportUi(false); toast("Cancelled") }
    private fun setExportUi(r: Boolean) { btnPickVideo.isEnabled = !r; btnPasteUrl.isEnabled = !r; btnSaveToGallery.isEnabled = !r; btnCancelExport.visibility = if (r) View.VISIBLE else View.GONE; progressBar.visibility = if (r) View.VISIBLE else View.GONE; tvProgress.visibility = if (r) View.VISIBLE else View.GONE }
    private fun getDurationMs(uri: Uri): Long { val r = MediaMetadataRetriever(); return try { r.setDataSource(this, uri); r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L } catch (_: Exception) { 0L } finally { try { r.release() } catch (_: Exception) {} } }
    private fun getDisplayName(uri: Uri): String { contentResolver.query(uri, null, null, null, null)?.use { c -> val i = c.getColumnIndex(OpenableColumns.DISPLAY_NAME); if (i >= 0 && c.moveToFirst()) return c.getString(i) ?: "file" }; return uri.lastPathSegment ?: "file" }
    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
    override fun onDestroy() {
        super.onDestroy(); VideoTaskService.listener = null; stopProgressPolling(); previewRefreshRunnable?.let { mainHandler.removeCallbacks(it) }; hideTimePopupRunnable?.let { mainHandler.removeCallbacks(it) }
        try { activeTransformer?.cancel() } catch (_: Exception) {}; try { loudnessEnhancer?.release() } catch (_: Exception) {}; try { overlayLoudness?.release() } catch (_: Exception) {}
        overlayCroppedBmp?.recycle(); overlayCroppedBmp = null; thumbCache.clear(); exoPlayer?.release(); exoPlayer = null; overlayExoPlayer?.release(); overlayExoPlayer = null; releaseMusicPreview(); bgExecutor.shutdownNow()
    }

    private class VolumeAudioProcessor(private val volume: Float) : BaseAudioProcessor() {
        override fun onConfigure(f: AudioProcessor.AudioFormat) = if (f.encoding != C.ENCODING_PCM_16BIT) throw AudioProcessor.UnhandledAudioFormatException(f) else f
        override fun queueInput(b: ByteBuffer) { if (b.remaining() == 0) return; val out = replaceOutputBuffer(b.remaining()); while (b.remaining() >= 2) out.putShort((b.getShort() * volume).roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()); out.flip() }
    }
}

class StrokeTextView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null, defStyleAttr: Int = android.R.attr.textViewStyle) : AppCompatTextView(context, attrs, defStyleAttr) {
    private var strokeCol = Color.BLACK; private var strokeW = 0f
    fun setStroke(color: Int, widthPx: Float) { strokeCol = color; strokeW = widthPx; invalidate() }
    override fun onDraw(canvas: Canvas) {
        if (strokeW > 0.2f && text.isNotEmpty()) { val orig = currentTextColor; paint.style = Paint.Style.STROKE; paint.strokeWidth = strokeW; paint.strokeJoin = Paint.Join.ROUND; setTextColor(strokeCol); super.onDraw(canvas); paint.style = Paint.Style.FILL; setTextColor(orig) }
        super.onDraw(canvas)
    }
}

class AlightRulerView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null, defStyleAttr: Int = 0) : View(context, attrs, defStyleAttr) {
    private var scaleVal = 0.35f; private var lastTouchX = 0f; var onScaleDrag: ((Float) -> Unit)? = null
    private val bgPaint = Paint().apply { color = Color.parseColor("#0B1120") }
    private val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#64748B"); strokeWidth = 3f }
    private val centerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#22D3EE"); strokeWidth = 5f }
    private val txtPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#4ADE80"); textSize = 30f; textAlign = Paint.Align.CENTER; typeface = Typeface.DEFAULT_BOLD }
    fun setScaleValue(s: Float) { scaleVal = s.coerceIn(0f, 3f); invalidate() }
    override fun onTouchEvent(event: MotionEvent): Boolean {
        val cb = onScaleDrag ?: return super.onTouchEvent(event)
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> { parent?.requestDisallowInterceptTouchEvent(true); lastTouchX = event.x; return true }
            MotionEvent.ACTION_MOVE -> { parent?.requestDisallowInterceptTouchEvent(true); val dx = event.x - lastTouchX; lastTouchX = event.x; scaleVal = (scaleVal + (dx / max(150f, width.toFloat())) * if (scaleVal > 1f) 1.5f else 1f).coerceIn(0f, 3f); invalidate(); cb(scaleVal); return true }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> { parent?.requestDisallowInterceptTouchEvent(false); return true }
        }
        return super.onTouchEvent(event)
    }
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas); val w = width.toFloat(); val h = height.toFloat(); val cx = w * 0.5f; canvas.drawRect(0f, 0f, w, h, bgPaint)
        val step = 20f; var x = -step + (cx % step) - ((scaleVal * 650f) % step)
        while (x < w + step) { val d = abs(x - cx) / max(1f, cx); val len = if (d < 0.25f) h * 0.54f else h * 0.34f; tickPaint.alpha = ((1f - d * 0.65f) * 255f).roundToInt().coerceIn(50, 255); canvas.drawLine(x, (h - len) * 0.5f + 10f, x, (h + len) * 0.5f + 10f, tickPaint); x += step }
        canvas.drawLine(cx, 28f, cx, h - 8f, centerPaint); canvas.drawText(if (scaleVal <= 0.005f) "Size: 0% (Hidden)" else "Size: ${(scaleVal * 100).roundToInt()}%", cx, 26f, txtPaint)
    }
}

class OverlayCropView(context: Context) : View(context) {
    private var bmp: Bitmap? = null; private var imgRect = RectF(); private var cropBox = RectF(); private var targetAspect = 0f
    private var zoom = 1f; private var panX = 0f; private var panY = 0f; private var lastX = 0f; private var lastY = 0f; private var activeHandle = -1
    private val dimPaint = Paint().apply { color = Color.argb(165, 0, 0, 0) }
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#22D3EE"); style = Paint.Style.STROKE; strokeWidth = 5f }
    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(90, 255, 255, 255); strokeWidth = 2f }
    private val handlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
    private val scaleDet = ScaleGestureDetector(context, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
        override fun onScale(d: ScaleGestureDetector): Boolean { zoom = (zoom * d.scaleFactor).coerceIn(minZoomForBox(), 6f); clampPan(); invalidate(); return true }
    })

    private fun minZoomForBox(): Float = if (imgRect.width() <= 1f || imgRect.height() <= 1f) 1f else max(cropBox.width() / imgRect.width(), cropBox.height() / imgRect.height()).coerceAtLeast(1f)
    fun clearBitmap() { bmp = null; invalidate() }
    fun getCurrentZoom() = zoom
    fun getNormalizedViewCropBox() = RectF(cropBox.left / max(1f, width.toFloat()), cropBox.top / max(1f, height.toFloat()), cropBox.right / max(1f, width.toFloat()), cropBox.bottom / max(1f, height.toFloat()))

    fun setImageAndState(b: Bitmap, normRect: RectF, aspect: Float, hasSaved: Boolean, savedZoom: Float, savedViewBoxNorm: RectF?) {
        bmp = b; targetAspect = aspect
        post {
            val vw = max(1f, width.toFloat()); val vh = max(1f, height.toFloat()); val s = min((vw - 56f) / max(1, b.width), (vh - 56f) / max(1, b.height))
            val dw = b.width * s; val dh = b.height * s; val l = (vw - dw) * 0.5f; val t = (vh - dh) * 0.5f
            imgRect.set(l, t, l + dw, t + dh)
            if (targetAspect > 0f) {
                fitCropBoxToAspect()
                if (hasSaved) {
                    val nw = normRect.width().coerceIn(0.05f, 1f); val nh = normRect.height().coerceIn(0.05f, 1f)
                    zoom = max(cropBox.width() / (dw * nw), cropBox.height() / (dh * nh)).coerceIn(minZoomForBox(), 6f)
                    val zw = dw * zoom; val zh = dh * zoom
                    panX = (cropBox.left - normRect.left * zw) - (imgRect.centerX() - zw * 0.5f)
                    panY = (cropBox.top - normRect.top * zh) - (imgRect.centerY() - zh * 0.5f)
                } else { zoom = minZoomForBox(); panX = 0f; panY = 0f }
            } else {
                if (hasSaved && savedViewBoxNorm != null) {
                    cropBox.set(savedViewBoxNorm.left * vw, savedViewBoxNorm.top * vh, savedViewBoxNorm.right * vw, savedViewBoxNorm.bottom * vh)
                    zoom = savedZoom.coerceIn(minZoomForBox(), 6f)
                    val zw = dw * zoom; val zh = dh * zoom
                    panX = (cropBox.left - normRect.left * zw) - (imgRect.centerX() - zw * 0.5f)
                    panY = (cropBox.top - normRect.top * zh) - (imgRect.centerY() - zh * 0.5f)
                } else { cropBox.set(l + normRect.left * dw, t + normRect.top * dh, l + normRect.right * dw, t + normRect.bottom * dh); zoom = 1f; panX = 0f; panY = 0f }
            }
            clampPan(); invalidate()
        }
    }

    fun setAspectRatio(a: Float) {
        targetAspect = a
        if (targetAspect > 0f) { fitCropBoxToAspect(); zoom = minZoomForBox(); panX = 0f; panY = 0f }
        else { cropBox.set(imgRect); zoom = 1f; panX = 0f; panY = 0f }
        clampPan(); invalidate()
    }
    private fun fitCropBoxToAspect() {
        val vw = max(1f, width.toFloat()); val vh = max(1f, height.toFloat()); val mw = vw - 56f; val mh = vh - 56f
        if (targetAspect <= 0f) { cropBox.set(imgRect); return }
        val bw: Float; val bh: Float; if (mw / mh > targetAspect) { bh = mh; bw = bh * targetAspect } else { bw = mw; bh = bw / targetAspect }
        cropBox.set(vw * 0.5f - bw * 0.5f, vh * 0.5f - bh * 0.5f, vw * 0.5f + bw * 0.5f, vh * 0.5f + bh * 0.5f)
    }
    private fun zoomedImgRect() = RectF(imgRect.centerX() - imgRect.width() * 0.5f * zoom + panX, imgRect.centerY() - imgRect.height() * 0.5f * zoom + panY, imgRect.centerX() + imgRect.width() * 0.5f * zoom + panX, imgRect.centerY() + imgRect.height() * 0.5f * zoom + panY)
    private fun clampPan() {
        val zr = zoomedImgRect()
        if (zr.width() >= cropBox.width()) { if (zr.left > cropBox.left) panX -= (zr.left - cropBox.left); if (zr.right < cropBox.right) panX += (cropBox.right - zr.right) } else { panX += cropBox.centerX() - zr.centerX() }
        if (zr.height() >= cropBox.height()) { if (zr.top > cropBox.top) panY -= (zr.top - cropBox.top); if (zr.bottom < cropBox.bottom) panY += (cropBox.bottom - zr.bottom) } else { panY += cropBox.centerY() - zr.centerY() }
    }
    fun getNormalizedCropRect(): RectF {
        val zr = zoomedImgRect(); val w = max(1f, zr.width()); val h = max(1f, zr.height())
        val l = ((cropBox.left - zr.left) / w).coerceIn(0f, 0.95f); val t = ((cropBox.top - zr.top) / h).coerceIn(0f, 0.95f)
        return RectF(l, t, ((cropBox.right - zr.left) / w).coerceIn(l + 0.05f, 1f), ((cropBox.bottom - zr.top) / h).coerceIn(t + 0.05f, 1f))
    }
    override fun onTouchEvent(ev: MotionEvent): Boolean {
        scaleDet.onTouchEvent(ev)
        if (ev.pointerCount > 1 || scaleDet.isInProgress) {
            if (ev.actionMasked == MotionEvent.ACTION_POINTER_UP) { val idx = if (ev.actionIndex == 0) 1 else 0; if (idx < ev.pointerCount) { lastX = ev.getX(idx); lastY = ev.getY(idx) } }
            return true
        }
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                parent?.requestDisallowInterceptTouchEvent(true); lastX = ev.x; lastY = ev.y; activeHandle = 0
                if (targetAspect <= 0f) {
                    val tol = 44f
                    activeHandle = when {
                        abs(ev.x - cropBox.left) < tol && ev.y in cropBox.top..cropBox.bottom -> 1; abs(ev.y - cropBox.top) < tol && ev.x in cropBox.left..cropBox.right -> 2
                        abs(ev.x - cropBox.right) < tol && ev.y in cropBox.top..cropBox.bottom -> 3; abs(ev.y - cropBox.bottom) < tol && ev.x in cropBox.left..cropBox.right -> 4
                        else -> 0
                    }
                }
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = ev.x - lastX; val dy = ev.y - lastY; lastX = ev.x; lastY = ev.y; val zr = zoomedImgRect()
                when (activeHandle) {
                    1 -> cropBox.left = (cropBox.left + dx).coerceIn(max(24f, zr.left), cropBox.right - 60f)
                    2 -> cropBox.top = (cropBox.top + dy).coerceIn(max(24f, zr.top), cropBox.bottom - 60f)
                    3 -> cropBox.right = (cropBox.right + dx).coerceIn(cropBox.left + 60f, min(width - 24f, zr.right))
                    4 -> cropBox.bottom = (cropBox.bottom + dy).coerceIn(cropBox.top + 60f, min(height - 24f, zr.bottom))
                    else -> { panX += dx; panY += dy; clampPan() }
                }
                invalidate()
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> parent?.requestDisallowInterceptTouchEvent(false)
        }
        return true
    }
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas); canvas.drawColor(Color.parseColor("#020617")); val b = bmp ?: return; val zr = zoomedImgRect()
        canvas.drawBitmap(b, null, zr, null)
        canvas.drawRect(0f, 0f, width.toFloat(), cropBox.top, dimPaint); canvas.drawRect(0f, cropBox.bottom, width.toFloat(), height.toFloat(), dimPaint)
        canvas.drawRect(0f, cropBox.top, cropBox.left, cropBox.bottom, dimPaint); canvas.drawRect(cropBox.right, cropBox.top, width.toFloat(), cropBox.bottom, dimPaint)
        val w3 = cropBox.width() / 3f; val h3 = cropBox.height() / 3f
        canvas.drawLine(cropBox.left + w3, cropBox.top, cropBox.left + w3, cropBox.bottom, gridPaint); canvas.drawLine(cropBox.left + w3 * 2f, cropBox.top, cropBox.left + w3 * 2f, cropBox.bottom, gridPaint)
        canvas.drawLine(cropBox.left, cropBox.top + h3, cropBox.right, cropBox.top + h3, gridPaint); canvas.drawLine(cropBox.left, cropBox.top + h3 * 2f, cropBox.right, cropBox.top + h3 * 2f, gridPaint)
        canvas.drawRect(cropBox, borderPaint)
        if (targetAspect <= 0f) { canvas.drawCircle(cropBox.left, cropBox.centerY(), 11f, handlePaint); canvas.drawCircle(cropBox.right, cropBox.centerY(), 11f, handlePaint); canvas.drawCircle(cropBox.centerX(), cropBox.top, 11f, handlePaint); canvas.drawCircle(cropBox.centerX(), cropBox.bottom, 11f, handlePaint) }
    }
}