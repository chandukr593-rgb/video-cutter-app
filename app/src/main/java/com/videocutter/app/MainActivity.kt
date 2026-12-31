package com.videocutter.app

import android.Manifest
import android.annotation.SuppressLint
import android.content.*
import android.content.pm.PackageManager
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
    private lateinit var seekLightness: SeekBar; private lateinit var tvLightnessVal: TextView
    private lateinit var seekShadows: SeekBar; private lateinit var tvShadowsVal: TextView
    private lateinit var seekHighlights: SeekBar; private lateinit var tvHighlightsVal: TextView
    private lateinit var seekWarmth: SeekBar; private lateinit var tvWarmthVal: TextView
    private lateinit var seekTint: SeekBar; private lateinit var tvTintVal: TextView
    private lateinit var seekHue: SeekBar; private lateinit var tvHueVal: TextView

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

    private var selectedVideoUri: Uri? = null; private var currentProjectPath = ""; private var lastExportedGalleryFile: File? = null
    private var loadedYoutubeUrl = ""; private var isBusyYouTube = false; private var ignoreNextPresetSelect = true
    private var currentYtTitle = ""; private var currentYtDesc = ""
    private var videoDurationMs = 0L; private var videoWidth = 1080; private var videoHeight = 1920; private var videoBitrate = 8_000_000

    private var overlayImgUri: Uri? = null; private var overlayVidUri: Uri? = null; private var overlayVidDurMs = 0L
    private var overlaySrcW = 1080; private var overlaySrcH = 1080; private var overlayCropRect = RectF(0f, 0f, 1f, 1f)
    private var selectedRatioLabel = "Free"; private var overlayCroppedBmp: Bitmap? = null
    private var overlayNormX = 0.5f; private var overlayNormY = 0.5f; private var overlayScale = 0.35f; private var musicUri: Uri? = null

    private var exoPlayer: ExoPlayer? = null; private var overlayExoPlayer: ExoPlayer? = null
    private var loudnessEnhancer: LoudnessEnhancer? = null; private var overlayLoudness: LoudnessEnhancer? = null
    private var musicPreviewPlayer: MediaPlayer? = null; private var isCompareBefore = false; private var isHoldingVideoForBefore = false
    private var activeTransformer: Transformer? = null
    private val mainHandler = Handler(Looper.getMainLooper()); private val bgExecutor = Executors.newSingleThreadExecutor()
    private var progressRunnable: Runnable? = null; private var previewRefreshRunnable: Runnable? = null; private var hideTimePopupRunnable: Runnable? = null
    private lateinit var presetManager: PresetManager; private var presetsList: List<AdjustPreset> = emptyList()

    private val textColorNames = arrayOf("White", "Yellow", "Red", "Cyan", "Green", "Black")
    private val textColorValues = intArrayOf(Color.WHITE, Color.YELLOW, Color.parseColor("#FF4444"), Color.CYAN, Color.parseColor("#22C55E"), Color.BLACK)
    private val strokeColorNames = arrayOf("Black", "White", "Yellow", "Red", "Cyan", "Green")
    private val strokeColorValues = intArrayOf(Color.BLACK, Color.WHITE, Color.YELLOW, Color.parseColor("#FF4444"), Color.CYAN, Color.parseColor("#22C55E"))

    private val pickVideoGalleryLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { res -> res.data?.data?.let { startGalleryService(it) } }
    private val pickVideoFallbackLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let { startGalleryService(it) } }
    private val pickOverlayMediaLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { if ((contentResolver.getType(it) ?: "").startsWith("video/")) setOverlayVideo(it) else setOverlayImage(it) }
    }
    private val pickMusicLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let { musicUri = it; tvMusicName.text = "Music: " + getDisplayName(it); prepareMusicPreview(it) } }
    private val storagePermLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted -> if (granted) startFinalExportToGallery() else toast("Storage permission chahiye") }
    private val notifPermLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) {}

    private fun <T : View> findByName(name: String): T? = resources.getIdentifier(name, "id", packageName).let { if (it != 0) findViewById(it) else null }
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
            UpdateManager.checkForMandatoryUpdate(this)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            presetManager = PresetManager(this); bindViews(); setupEnhancedUi()
            tvFooterVersion.text = "Create By Chandu • v${BuildConfig.VERSION_NAME}"
            setupSpinners(); loadPresetsSpinner(); initPlayers()
            bgExecutor.execute {
                try {
                    YouTubeHelper.ensureInit(this)
                    val prefs = getSharedPreferences("yt_engine_prefs", MODE_PRIVATE)
                    if (System.currentTimeMillis() - prefs.getLong("last_ytdlp_update", 0L) > 86_400_000L) {
                        try { YoutubeDL.getInstance().updateYoutubeDL(applicationContext); prefs.edit().putLong("last_ytdlp_update", System.currentTimeMillis()).apply() } catch (_: Exception) {}
                    }
                } catch (_: Exception) {}
            }
            setupListeners(); updateStorageUi(); updateNextButtonState(); refreshProjectsTab(); updateRatioButtonsUi()
            val openPath = intent?.getStringExtra("open_project_path") ?: ProjectStore.getLastProjectPath(this)
            if (!openPath.isNullOrEmpty()) loadProjectByPath(openPath)
        } catch (e: Exception) { AlertDialog.Builder(this).setTitle("Error").setMessage(e.message ?: "Error").setPositiveButton("OK", null).show() }
    }

    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); setIntent(intent); intent.getStringExtra("open_project_path")?.let { loadProjectByPath(it); switchTab(true) } }
    override fun onResume() {
        super.onResume()
        try {
            updateStorageUi(); refreshProjectsTab(); UpdateManager.checkForMandatoryUpdate(this); attachServiceListener()
            if (VideoTaskService.isRunning) { isBusyYouTube = true; updateNextButtonState(); ytProgressLayout.visibility = View.VISIBLE; ytProgressBar.progress = VideoTaskService.currentPct; tvYtStatus.text = VideoTaskService.currentStatus }
        } catch (_: Exception) {}
    }
    override fun onPause() { super.onPause(); VideoTaskService.listener = null; exoPlayer?.pause(); overlayExoPlayer?.pause(); syncMusicPlayback(false) }

    private fun attachServiceListener() {
        VideoTaskService.listener = { pct, status, finished, newPath, err ->
            if (!finished) { isBusyYouTube = true; updateNextButtonState(); ytProgressLayout.visibility = View.VISIBLE; ytProgressBar.isIndeterminate = false; ytProgressBar.progress = pct; tvYtStatus.text = status }
            else { isBusyYouTube = false; ytProgressLayout.visibility = View.GONE; updateNextButtonState(); refreshProjectsTab(); updateStorageUi(); if (err != null) toast(err) else if (!newPath.isNullOrEmpty()) loadProjectByPath(newPath) }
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
        seekLightness = findViewById(R.id.seekLightness); tvLightnessVal = findViewById(R.id.tvLightnessVal)
        seekShadows = findViewById(R.id.seekShadows); tvShadowsVal = findViewById(R.id.tvShadowsVal)
        seekHighlights = findViewById(R.id.seekHighlights); tvHighlightsVal = findViewById(R.id.tvHighlightsVal)
        seekWarmth = findViewById(R.id.seekWarmth); tvWarmthVal = findViewById(R.id.tvWarmthVal)
        seekTint = findViewById(R.id.seekTint); tvTintVal = findViewById(R.id.tvTintVal)
        seekHue = findViewById(R.id.seekHue); tvHueVal = findViewById(R.id.tvHueVal)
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
    private fun makeLabel(t: String, topDp: Int = 8) = TextView(this).apply { text = t; setTextColor(Color.parseColor("#E2E8F0")); textSize = 12f; setPadding(0, dp(topDp), 0, dp(2)) }
private fun setupEnhancedUi() {
        firstTitleView(headerAdjust, arrowAdjust)?.let { tv ->
            val sb = SpannableStringBuilder("Color Adjust  &  Presets"); val i = sb.indexOf("&")
            if (i >= 0) { sb.setSpan(BackgroundColorSpan(Color.parseColor("#0284C7")), i, i + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE); sb.setSpan(ForegroundColorSpan(Color.WHITE), i, i + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE) }
            tv.text = sb
        }
        firstTitleView(headerOverlay, arrowOverlay)?.text = "Text & Overlay"
        findByName<View>("switchTextBg")?.visibility = View.GONE
        overlayLayerBox.clipChildren = true; overlayLayerBox.clipToPadding = true

        btnPickOverlayMedia = findByName<Button>("btnPickOverlayMedia")?.apply { text = "Pick Photo / Video" } ?: run {
            findByName<Button>("btnPickOverlayVid")?.visibility = View.GONE; findByName<Button>("btnClearOverlayMedia")?.visibility = View.GONE
            findByName<Button>("btnPickOverlayImg")?.apply { text = "Pick Photo / Video"; setBackgroundColor(Color.parseColor("#0284C7")) }
        }

        val existingRuler = findAlightRuler(contentOverlay); detach(existingRuler)
        alightRulerView = (existingRuler ?: AlightRulerView(this)).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(64)).apply { topMargin = dp(6) }
            visibility = View.VISIBLE; setScaleValue(overlayScale)
            onScaleDrag = { s -> overlayScale = s; syncOverlayLayer(false) }
        }
        safeRow(btnModeMove, contentOverlay)?.visibility = View.GONE; btnModeMove.visibility = View.GONE; btnModeSize.visibility = View.GONE

        val pickTarget = safeRow(btnPickOverlayMedia, contentOverlay)
        listOfNotNull(pickTarget, tvOverlayMediaName, tvOverlayVolVal, seekOverlayVideoVol, tvOverlayTransformInfo, overlayTouchPad, tvOverlayAlphaVal, seekOverlayAlpha, etOverlayText, spinnerTextColor, tvTextSizeVal, seekTextSize).forEach { detach(it) }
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
        ovBox.addView(ratioRow); ovBox.addView(tvOverlayVolVal); ovBox.addView(seekOverlayVideoVol); ovBox.addView(tvOverlayTransformInfo)
        overlayTouchPad.layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(128)).apply { topMargin = dp(4) }
        tvTouchPadHint.visibility = View.VISIBLE; tvTouchPadHint.text = "Move (X / Y) — Swipe here"
        ovBox.addView(overlayTouchPad)
        ovBox.addView(TextView(this).apply { text = "Size (0% Hide ↔ 300% Big):"; setTextColor(Color.parseColor("#94A3B8")); textSize = 11f; setPadding(0, dp(6), 0, 0) })
        ovBox.addView(alightRulerView); ovBox.addView(tvOverlayAlphaVal); ovBox.addView(seekOverlayAlpha)

        val btnTxtTab = makeSubTabButton("▶  TEXT")
        val txtBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; visibility = View.GONE; setPadding(0, dp(8), 0, dp(4)) }
        txtBox.addView(etOverlayText); txtBox.addView(spinnerTextColor); txtBox.addView(tvTextSizeVal); txtBox.addView(seekTextSize)
        val tvTxtAlp = makeLabel("Text Opacity: 100%"); val sbTxtAlp = SeekBar(this).apply { max = 100; progress = 100 }
        val tvStrk = makeLabel("Text Stroke: 4"); val sbStrk = SeekBar(this).apply { max = 20; progress = 4 }
        val spStrkCol = Spinner(this).apply { layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(38)).apply { topMargin = dp(4) } }
        val tvStrkAlp = makeLabel("Stroke Opacity: 100%"); val sbStrkAlp = SeekBar(this).apply { max = 100; progress = 100 }
        txtBox.addView(tvTxtAlp); txtBox.addView(sbTxtAlp); txtBox.addView(tvStrk); txtBox.addView(sbStrk); txtBox.addView(spStrkCol); txtBox.addView(tvStrkAlp); txtBox.addView(sbStrkAlp)
        tvTextAlphaVal = tvTxtAlp; seekTextAlpha = sbTxtAlp; tvTextStrokeVal = tvStrk; seekTextStroke = sbStrk; spinnerStrokeColor = spStrkCol; tvStrokeAlphaVal = tvStrkAlp; seekStrokeAlpha = sbStrkAlp

        btnTxtTab.setOnClickListener {
            val open = txtBox.visibility != View.VISIBLE
            ovBox.visibility = if (open) View.GONE else View.VISIBLE; txtBox.visibility = if (open) View.VISIBLE else View.GONE
            btnTxtTab.text = if (open) "▲  TEXT (Tap for Overlay)" else "▶  TEXT"
            btnTxtTab.setBackgroundColor(Color.parseColor(if (open) "#0284C7" else "#1E293B")); btnTxtTab.setTextColor(Color.parseColor(if (open) "#FFFFFF" else "#CBD5E1"))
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

    private fun updateRatioButtonsUi() = ratioButtons.forEach { (l, b) -> val s = l == selectedRatioLabel; b.setBackgroundColor(Color.parseColor(if (s) "#22D3EE" else "#1E293B")); b.setTextColor(Color.parseColor(if (s) "#000000" else "#E2E8F0")) }
    private fun ratioValueForLabel(lbl: String) = when (lbl) { "1:1" -> 1f; "9:16" -> 9f / 16f; "16:9" -> 16f / 9f; "4:5" -> 4f / 5f; else -> 0f }

    private fun onRatioButtonClicked(lbl: String) {
        if (lbl != "✂️") { selectedRatioLabel = lbl; updateRatioButtonsUi() }
        if (overlayImgUri == null && overlayVidUri == null) { toast("Ratio $selectedRatioLabel set! Pehle Photo/Video Overlay chunein."); return }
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
        val cropView = OverlayCropView(this).apply { layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(320)); setImageAndRect(sampleBmp, overlayCropRect, ratioValueForLabel(dlgRatio)) }
        val tvZoom = makeLabel("Manual Zoom (Pinch ya Slider): 1.0x", 8)
        val seekZoom = SeekBar(this).apply { max = 300; progress = 0 }
        cropView.onZoomChanged = { z -> tvZoom.text = "Manual Zoom: ${String.format(Locale.US, "%.1fx", z)}"; val p = ((z - 1f) * 100f).roundToInt().coerceIn(0, 300); if (seekZoom.progress != p) seekZoom.progress = p }
        seekZoom.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) { if (fromUser) { val z = 1f + p / 100f; cropView.setZoomScale(z); tvZoom.text = "Manual Zoom: ${String.format(Locale.US, "%.1fx", z)}" } }
            override fun onStartTrackingTouch(sb: SeekBar?) {}; override fun onStopTrackingTouch(sb: SeekBar?) {}
        })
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
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(Color.parseColor("#0F172A")); setPadding(dp(14), dp(12), dp(14), dp(8)); addView(dlgRow); addView(cropView); addView(tvZoom); addView(seekZoom) }
        AlertDialog.Builder(this).setTitle("Overlay Frame & Crop").setView(root)
            .setPositiveButton("Apply Crop") { _, _ -> overlayCropRect = cropView.getNormalizedCropRect(); selectedRatioLabel = dlgRatio; updateRatioButtonsUi(); applyOverlayCropToPreview(); sampleBmp.recycle() }
            .setNeutralButton("Reset") { _, _ -> overlayCropRect = RectF(0f, 0f, 1f, 1f); selectedRatioLabel = "Free"; updateRatioButtonsUi(); applyOverlayCropToPreview(); sampleBmp.recycle() }
            .setNegativeButton("Cancel") { _, _ -> sampleBmp.recycle() }.setOnCancelListener { sampleBmp.recycle() }.show()
    }

    private fun applyOverlayCropToPreview() {
        overlayCroppedBmp?.recycle(); overlayCroppedBmp = null
        overlayImgUri?.let { uri ->
            try {
                contentResolver.openInputStream(uri)?.use { s ->
                    BitmapFactory.decodeStream(s)?.let { full ->
                        overlaySrcW = max(1, full.width); overlaySrcH = max(1, full.height)
                        val l = (overlayCropRect.left * full.width).roundToInt().coerceIn(0, full.width - 2)
                        val t = (overlayCropRect.top * full.height).roundToInt().coerceIn(0, full.height - 2)
                        val r = (overlayCropRect.right * full.width).roundToInt().coerceIn(l + 1, full.width)
                        val b = (overlayCropRect.bottom * full.height).roundToInt().coerceIn(t + 1, full.height)
                        val cropped = Bitmap.createBitmap(full, l, t, r - l, b - t); if (cropped !== full) full.recycle()
                        overlayCroppedBmp = cropped; overlayImageView.setImageBitmap(cropped); overlayImageView.scaleType = ImageView.ScaleType.FIT_XY
                    }
                }
            } catch (_: Exception) {}
        }
        syncOverlayLayer(true)
    }

    private fun switchTab(editTab: Boolean) {
        tabEditContainer.visibility = if (editTab) View.VISIBLE else View.GONE; tabProjectsContainer.visibility = if (editTab) View.GONE else View.VISIBLE
        btnTabEdit.setBackgroundColor(Color.parseColor(if (editTab) "#0284C7" else "#1E293B")); btnTabEdit.setTextColor(Color.parseColor(if (editTab) "#FFFFFF" else "#94A3B8"))
        btnTabProjects.setBackgroundColor(Color.parseColor(if (!editTab) "#0284C7" else "#1E293B")); btnTabProjects.setTextColor(Color.parseColor(if (!editTab) "#FFFFFF" else "#94A3B8"))
        if (!editTab) { exoPlayer?.pause(); overlayExoPlayer?.pause(); refreshProjectsTab() }
    }

    private fun refreshProjectsTab() {
        val list = ProjectStore.getProjects(this); projectsListContainer.removeAllViews(); tvNoProjects.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
        for (proj in list) {
            val f = File(proj.filePath); if (!f.exists()) continue
            val card = MaterialCardView(this).apply { layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = 18 }; radius = 28f; setCardBackgroundColor(Color.parseColor("#111827")); strokeColor = Color.parseColor("#24324D"); strokeWidth = 2; cardElevation = 0f }
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(22, 22, 22, 22) }
            val thumb = ImageView(this).apply { layoutParams = LinearLayout.LayoutParams(150, 190); scaleType = ImageView.ScaleType.CENTER_CROP; setBackgroundColor(Color.BLACK) }
            bgExecutor.execute { val r = MediaMetadataRetriever(); val bmp = try { r.setDataSource(proj.filePath); r.getFrameAtTime(5_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC) } catch (_: Exception) { null } finally { try { r.release() } catch (_: Exception) {} }; if (bmp != null) mainHandler.post { thumb.setImageBitmap(bmp) } }
            val info = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { marginStart = 24 } }
            val title = TextView(this).apply { text = proj.ytTitle.ifBlank { f.name }; setTextColor(Color.WHITE); textSize = 14f; setTypeface(null, Typeface.BOLD); maxLines = 2 }
            val cutMs = max(0L, proj.origDurationMs - EXACT_CUT_MS)
            val meta = TextView(this).apply { text = "Before: ${formatShortTime(proj.origDurationMs)} → Cut: ${formatShortTime(cutMs)}\nSize: ${StorageHelper.formatBytes(f.length())}"; setTextColor(Color.parseColor("#4ADE80")); textSize = 11f; setPadding(0, 8, 0, 8) }
            val btnRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            val btnOpen = Button(this).apply { text = "Edit"; setBackgroundColor(Color.parseColor("#0284C7")); setTextColor(Color.WHITE); textSize = 11f; setOnClickListener { loadProjectByPath(proj.filePath); switchTab(true) } }
            val btnDel = Button(this).apply { text = "Delete"; setBackgroundColor(Color.parseColor("#B91C1C")); setTextColor(Color.WHITE); textSize = 11f; layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { marginStart = 14 }; setOnClickListener { ProjectStore.deleteProject(this@MainActivity, proj.filePath); if (currentProjectPath == proj.filePath) { currentProjectPath = ""; selectedVideoUri = null; previewSection.visibility = View.GONE }; refreshProjectsTab(); updateStorageUi(); toast("Project deleted!") } }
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
        spinnerStrokeColor?.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, strokeColorNames.map { "Stroke: $it" })
    }
    private fun loadPresetsSpinner() { ignoreNextPresetSelect = true; presetsList = presetManager.getCustomPresets(); spinnerPresets.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, if (presetsList.isEmpty()) listOf("Abhi koi saved preset nahi hai") else presetsList.map { it.name }) }