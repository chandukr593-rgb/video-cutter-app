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
import android.view.GestureDetector
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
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
    private var seekTextStroke: SeekBar? = null; private var tvTextStrokeVal: TextView? = null
    private var spinnerStrokeColor: Spinner? = null
    private var seekTextAlpha: SeekBar? = null; private var tvTextAlphaVal: TextView? = null
    private var seekStrokeAlpha: SeekBar? = null; private var tvStrokeAlphaVal: TextView? = null
    private var alightRulerView: AlightRulerView? = null
    private var textStrokeWidthPx = 4f
    private var textStrokeColorIdx = 0
    private var textOpacityPct = 100
    private var strokeOpacityPct = 100

    private var selectedVideoUri: Uri? = null; private var currentProjectPath = ""; private var lastExportedGalleryFile: File? = null
    private var loadedYoutubeUrl = ""; private var isBusyYouTube = false; private var ignoreNextPresetSelect = true
    private var currentYtTitle = ""; private var currentYtDesc = ""
    private var videoDurationMs = 0L; private var videoWidth = 1080; private var videoHeight = 1920; private var videoBitrate = 8_000_000
    private var overlayImgUri: Uri? = null; private var overlayVidUri: Uri? = null; private var overlayVidDurMs = 0L
    private var overlayNormX = 0.5f; private var overlayNormY = 0.5f; private var overlayScale = 0.35f; private var isMoveMode = true
    private var musicUri: Uri? = null

    private var exoPlayer: ExoPlayer? = null; private var overlayExoPlayer: ExoPlayer? = null
    private var loudnessEnhancer: LoudnessEnhancer? = null; private var overlayLoudness: LoudnessEnhancer? = null
    private var musicPreviewPlayer: MediaPlayer? = null
    private var isCompareBefore = false; private var isHoldingVideoForBefore = false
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
        uri?.let {
            val mime = contentResolver.getType(it) ?: ""
            if (mime.startsWith("video/")) setOverlayVideo(it) else setOverlayImage(it)
        }
    }
    private val pickMusicLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let { musicUri = it; tvMusicName.text = "Music: " + getDisplayName(it); prepareMusicPreview(it) } }
    private val storagePermLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted -> if (granted) startFinalExportToGallery() else toast("Storage permission chahiye") }
    private val notifPermLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) {}

    private fun <T : View> findByName(name: String): T? {
        val id = resources.getIdentifier(name, "id", packageName)
        return if (id != 0) findViewById<T>(id) else null
    }

    private fun findAlightRuler(root: View): AlightRulerView? {
        if (root is AlightRulerView) return root
        if (root is ViewGroup) {
            for (i in 0 until root.childCount) {
                findAlightRuler(root.getChildAt(i))?.let { return it }
            }
        }
        return null
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try {
            setContentView(R.layout.activity_main)
            UpdateManager.checkForMandatoryUpdate(this)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
            presetManager = PresetManager(this); bindViews(); setupEnhancedUi()
            tvFooterVersion.text = "Create By Chandu • v${BuildConfig.VERSION_NAME}"
            setupSpinners(); loadPresetsSpinner(); initPlayers()
            bgExecutor.execute {
                try {
                    YouTubeHelper.ensureInit(this)
                    val prefs = getSharedPreferences("yt_engine_prefs", MODE_PRIVATE)
                    if (System.currentTimeMillis() - prefs.getLong("last_ytdlp_update", 0L) > 24 * 60 * 60 * 1000L) {
                        try { YoutubeDL.getInstance().updateYoutubeDL(applicationContext); prefs.edit().putLong("last_ytdlp_update", System.currentTimeMillis()).apply() } catch (_: Exception) {}
                    }
                } catch (_: Exception) {}
            }
            setupListeners(); updateStorageUi(); updateNextButtonState(); refreshProjectsTab(); updateTransformModeUi()
            val openPath = intent?.getStringExtra("open_project_path") ?: ProjectStore.getLastProjectPath(this)
            if (!openPath.isNullOrEmpty()) loadProjectByPath(openPath)
        } catch (e: Exception) {
            AlertDialog.Builder(this).setTitle("Error").setMessage(e.message ?: "Error").setPositiveButton("OK", null).show()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent); setIntent(intent)
        intent.getStringExtra("open_project_path")?.let { loadProjectByPath(it); switchTab(true) }
    }

    override fun onResume() {
        super.onResume()
        try {
            updateStorageUi(); refreshProjectsTab(); UpdateManager.checkForMandatoryUpdate(this)
            attachServiceListener()
            if (VideoTaskService.isRunning) {
                isBusyYouTube = true; updateNextButtonState()
                ytProgressLayout.visibility = View.VISIBLE; ytProgressBar.progress = VideoTaskService.currentPct; tvYtStatus.text = VideoTaskService.currentStatus
            }
        } catch (_: Exception) {}
    }

    override fun onPause() { super.onPause(); VideoTaskService.listener = null; exoPlayer?.pause(); overlayExoPlayer?.pause(); syncMusicPlayback(false) }

    private fun attachServiceListener() {
        VideoTaskService.listener = { pct, status, finished, newPath, err ->
            if (!finished) {
                isBusyYouTube = true; updateNextButtonState(); ytProgressLayout.visibility = View.VISIBLE
                ytProgressBar.isIndeterminate = false; ytProgressBar.progress = pct; tvYtStatus.text = status
            } else {
                isBusyYouTube = false; ytProgressLayout.visibility = View.GONE; updateNextButtonState(); refreshProjectsTab(); updateStorageUi()
                if (err != null) toast(err) else if (!newPath.isNullOrEmpty()) loadProjectByPath(newPath)
            }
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

    private fun firstTitleView(header: LinearLayout, arrow: View): TextView? {
        for (i in 0 until header.childCount) {
            val v = header.getChildAt(i)
            if (v is TextView && v !== arrow) return v
        }
        return null
    }

    private fun detach(v: View?) { (v?.parent as? ViewGroup)?.removeView(v) }

    private fun safeHorizontalRow(v: View?, container: View): View? {
        val p = v?.parent as? LinearLayout
        return if (p != null && p.orientation == LinearLayout.HORIZONTAL && p !== container) p else v
    }

    private fun makeSubTabButton(title: String, active: Boolean): Button = Button(this).apply {
        text = title; textSize = 12f; setTypeface(null, Typeface.BOLD)
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, (40 * resources.displayMetrics.density).roundToInt()).apply { topMargin = 12 }
        setBackgroundColor(Color.parseColor(if (active) "#0284C7" else "#1E293B"))
        setTextColor(Color.parseColor(if (active) "#FFFFFF" else "#CBD5E1"))
    }

    private fun setupEnhancedUi() {
        firstTitleView(headerAdjust, arrowAdjust)?.let { tv ->
            val sb = SpannableStringBuilder("Color Adjust  &  Presets")
            val ampIdx = sb.indexOf("&")
            if (ampIdx >= 0) {
                sb.setSpan(BackgroundColorSpan(Color.parseColor("#0284C7")), ampIdx, ampIdx + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                sb.setSpan(ForegroundColorSpan(Color.WHITE), ampIdx, ampIdx + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
            tv.text = sb
        }

        firstTitleView(headerOverlay, arrowOverlay)?.text = "Text & Overlay"
        findByName<View>("switchTextBg")?.visibility = View.GONE

        btnPickOverlayMedia = findByName<Button>("btnPickOverlayMedia")
        if (btnPickOverlayMedia == null) {
            val oldImg = findByName<Button>("btnPickOverlayImg")
            findByName<Button>("btnPickOverlayVid")?.visibility = View.GONE
            findByName<Button>("btnClearOverlayMedia")?.visibility = View.GONE
            if (oldImg != null) {
                oldImg.text = "Pick Photo / Video"
                oldImg.setBackgroundColor(Color.parseColor("#0284C7"))
                btnPickOverlayMedia = oldImg
            }
        } else {
            btnPickOverlayMedia?.text = "Pick Photo / Video"
        }

        val existingRuler = findAlightRuler(contentOverlay)
        if (existingRuler != null) {
            if (existingRuler.parent !== overlayTouchPad) {
                detach(existingRuler)
                existingRuler.layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
                overlayTouchPad.addView(existingRuler, 0)
            }
            alightRulerView = existingRuler
        } else {
            alightRulerView = AlightRulerView(this).apply {
                layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
                visibility = View.GONE
            }
            overlayTouchPad.addView(alightRulerView, 0)
        }
        alightRulerView?.onScaleDrag = { newScale -> overlayScale = newScale; syncOverlayLayer(false) }

        val xmlSubOv = findByName<View>("contentSubOverlay")
        val xmlSubTxt = findByName<View>("contentSubText")
        if (xmlSubOv == null || xmlSubTxt == null) {
            val pickTarget = safeHorizontalRow(btnPickOverlayMedia, contentOverlay)
            val modeTarget = safeHorizontalRow(btnModeMove, contentOverlay)
            listOfNotNull(
                pickTarget, tvOverlayMediaName, tvOverlayVolVal, seekOverlayVideoVol,
                modeTarget, tvOverlayTransformInfo, overlayTouchPad, tvOverlayAlphaVal, seekOverlayAlpha,
                etOverlayText, spinnerTextColor, tvTextSizeVal, seekTextSize
            ).forEach { detach(it) }
            contentOverlay.removeAllViews()

            val btnOvTab = makeSubTabButton("▼  Overlay", true)
            val ovBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; visibility = View.VISIBLE; setPadding(0, 8, 0, 4) }
            listOfNotNull(pickTarget, tvOverlayMediaName, tvOverlayVolVal, seekOverlayVideoVol, modeTarget, tvOverlayTransformInfo, overlayTouchPad, tvOverlayAlphaVal, seekOverlayAlpha).forEach { ovBox.addView(it) }

            val btnTxtTab = makeSubTabButton("▶  Text", false)
            val txtBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; visibility = View.GONE; setPadding(0, 8, 0, 4) }
            txtBox.addView(etOverlayText); txtBox.addView(spinnerTextColor); txtBox.addView(tvTextSizeVal); txtBox.addView(seekTextSize)

            val tvTxtAlp = TextView(this).apply { text = "Text Opacity: 100%"; setTextColor(Color.parseColor("#E2E8F0")); textSize = 12f; setPadding(0, 10, 0, 2) }
            val sbTxtAlp = SeekBar(this).apply { max = 100; progress = 100 }
            val tvStrk = TextView(this).apply { text = "Text Stroke: 4"; setTextColor(Color.parseColor("#E2E8F0")); textSize = 12f; setPadding(0, 10, 0, 2) }
            val sbStrk = SeekBar(this).apply { max = 20; progress = 4 }
            val spStrkCol = Spinner(this).apply {
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, (38 * resources.displayMetrics.density).roundToInt()).apply { topMargin = 4 }
            }
            val tvStrkAlp = TextView(this).apply { text = "Stroke Opacity: 100%"; setTextColor(Color.parseColor("#E2E8F0")); textSize = 12f; setPadding(0, 10, 0, 2) }
            val sbStrkAlp = SeekBar(this).apply { max = 100; progress = 100 }
            txtBox.addView(tvTxtAlp); txtBox.addView(sbTxtAlp)
            txtBox.addView(tvStrk); txtBox.addView(sbStrk); txtBox.addView(spStrkCol)
            txtBox.addView(tvStrkAlp); txtBox.addView(sbStrkAlp)

            tvTextAlphaVal = tvTxtAlp; seekTextAlpha = sbTxtAlp
            tvTextStrokeVal = tvStrk; seekTextStroke = sbStrk; spinnerStrokeColor = spStrkCol
            tvStrokeAlphaVal = tvStrkAlp; seekStrokeAlpha = sbStrkAlp

            btnOvTab.setOnClickListener {
                ovBox.visibility = View.VISIBLE; txtBox.visibility = View.GONE
                btnOvTab.text = "▼  Overlay"; btnOvTab.setBackgroundColor(Color.parseColor("#0284C7")); btnOvTab.setTextColor(Color.WHITE)
                btnTxtTab.text = "▶  Text"; btnTxtTab.setBackgroundColor(Color.parseColor("#1E293B")); btnTxtTab.setTextColor(Color.parseColor("#CBD5E1"))
            }
            btnTxtTab.setOnClickListener {
                ovBox.visibility = View.GONE; txtBox.visibility = View.VISIBLE
                btnTxtTab.text = "▼  Text"; btnTxtTab.setBackgroundColor(Color.parseColor("#0284C7")); btnTxtTab.setTextColor(Color.WHITE)
                btnOvTab.text = "▶  Overlay"; btnOvTab.setBackgroundColor(Color.parseColor("#1E293B")); btnOvTab.setTextColor(Color.parseColor("#CBD5E1"))
            }
            contentOverlay.addView(btnOvTab); contentOverlay.addView(ovBox)
            contentOverlay.addView(btnTxtTab); contentOverlay.addView(txtBox)
        } else {
            seekTextStroke = findByName("seekTextStroke"); tvTextStrokeVal = findByName("tvTextStrokeVal")
            spinnerStrokeColor = findByName("spinnerStrokeColor")
            seekTextAlpha = findByName("seekTextAlpha"); tvTextAlphaVal = findByName("tvTextAlphaVal")
            seekStrokeAlpha = findByName("seekStrokeAlpha"); tvStrokeAlphaVal = findByName("tvStrokeAlphaVal")
            if (seekStrokeAlpha == null && xmlSubTxt is ViewGroup) {
                val tvStrkAlp = TextView(this).apply { text = "Stroke Opacity: 100%"; setTextColor(Color.parseColor("#E2E8F0")); textSize = 12f; setPadding(0, 10, 0, 2) }
                val sbStrkAlp = SeekBar(this).apply { max = 100; progress = 100 }
                xmlSubTxt.addView(tvStrkAlp); xmlSubTxt.addView(sbStrkAlp)
                tvStrokeAlphaVal = tvStrkAlp; seekStrokeAlpha = sbStrkAlp
            }
        }

        firstTitleView(headerMusic, arrowMusic)?.text = "Sound & Background Music"
        if (findByName<View>("contentSubSound") == null) {
            val musTarget = safeHorizontalRow(btnPickMusic, contentMusic)
            listOfNotNull(tvVideoVolVal, seekVideoVol, musTarget, tvMusicName, tvMusicVolVal, seekMusicVol).forEach { detach(it) }
            contentMusic.removeAllViews()

            val btnSndTab = makeSubTabButton("▼  Sound", true)
            val sndBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; visibility = View.VISIBLE; setPadding(0, 8, 0, 4) }
            sndBox.addView(tvVideoVolVal); sndBox.addView(seekVideoVol)

            val btnMusTab = makeSubTabButton("▶  Background Music", false)
            val musBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; visibility = View.GONE; setPadding(0, 8, 0, 4) }
            listOfNotNull(musTarget, tvMusicName, tvMusicVolVal, seekMusicVol).forEach { musBox.addView(it) }

            btnSndTab.setOnClickListener {
                sndBox.visibility = View.VISIBLE; musBox.visibility = View.GONE
                btnSndTab.text = "▼  Sound"; btnSndTab.setBackgroundColor(Color.parseColor("#0284C7")); btnSndTab.setTextColor(Color.WHITE)
                btnMusTab.text = "▶  Background Music"; btnMusTab.setBackgroundColor(Color.parseColor("#1E293B")); btnMusTab.setTextColor(Color.parseColor("#CBD5E1"))
            }
            btnMusTab.setOnClickListener {
                sndBox.visibility = View.GONE; musBox.visibility = View.VISIBLE
                btnMusTab.text = "▼  Background Music"; btnMusTab.setBackgroundColor(Color.parseColor("#0284C7")); btnMusTab.setTextColor(Color.WHITE)
                btnSndTab.text = "▶  Sound"; btnSndTab.setBackgroundColor(Color.parseColor("#1E293B")); btnSndTab.setTextColor(Color.parseColor("#CBD5E1"))
            }
            contentMusic.addView(btnSndTab); contentMusic.addView(sndBox)
            contentMusic.addView(btnMusTab); contentMusic.addView(musBox)
        }
    }

    private fun switchTab(editTab: Boolean) {
        tabEditContainer.visibility = if (editTab) View.VISIBLE else View.GONE
        tabProjectsContainer.visibility = if (editTab) View.GONE else View.VISIBLE
        btnTabEdit.setBackgroundColor(Color.parseColor(if (editTab) "#0284C7" else "#1E293B"))
        btnTabEdit.setTextColor(Color.parseColor(if (editTab) "#FFFFFF" else "#94A3B8"))
        btnTabProjects.setBackgroundColor(Color.parseColor(if (!editTab) "#0284C7" else "#1E293B"))
        btnTabProjects.setTextColor(Color.parseColor(if (!editTab) "#FFFFFF" else "#94A3B8"))
        if (!editTab) { exoPlayer?.pause(); overlayExoPlayer?.pause(); refreshProjectsTab() }
    }

    private fun refreshProjectsTab() {
        val list = ProjectStore.getProjects(this)
        projectsListContainer.removeAllViews()
        tvNoProjects.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
        for (proj in list) {
            val f = File(proj.filePath); if (!f.exists()) continue
            val card = MaterialCardView(this).apply {
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = 18 }
                radius = 28f; setCardBackgroundColor(Color.parseColor("#111827")); strokeColor = Color.parseColor("#24324D"); strokeWidth = 2; cardElevation = 0f
            }
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(22, 22, 22, 22) }
            val thumb = ImageView(this).apply {
                layoutParams = LinearLayout.LayoutParams(150, 190); scaleType = ImageView.ScaleType.CENTER_CROP; setBackgroundColor(Color.BLACK)
            }
            bgExecutor.execute {
                val r = MediaMetadataRetriever()
                val bmp = try { r.setDataSource(proj.filePath); r.getFrameAtTime(5_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC) } catch (_: Exception) { null }
                finally { try { r.release() } catch (_: Exception) {} }
                if (bmp != null) mainHandler.post { thumb.setImageBitmap(bmp) }
            }
            val info = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { marginStart = 24 } }
            val title = TextView(this).apply { text = proj.ytTitle.ifBlank { f.name }; setTextColor(Color.WHITE); textSize = 14f; setTypeface(null, Typeface.BOLD); maxLines = 2 }
            val cutMs = max(0L, proj.origDurationMs - EXACT_CUT_MS)
            val meta = TextView(this).apply {
                text = "Before: ${formatShortTime(proj.origDurationMs)} → Cut: ${formatShortTime(cutMs)}\nSize: ${StorageHelper.formatBytes(f.length())}"
                setTextColor(Color.parseColor("#4ADE80")); textSize = 11f; setPadding(0, 8, 0, 8)
            }
            val btnRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            val btnOpen = Button(this).apply { text = "Edit"; setBackgroundColor(Color.parseColor("#0284C7")); setTextColor(Color.WHITE); textSize = 11f; setOnClickListener { loadProjectByPath(proj.filePath); switchTab(true) } }
            val btnDel = Button(this).apply {
                text = "Delete"; setBackgroundColor(Color.parseColor("#B91C1C")); setTextColor(Color.WHITE); textSize = 11f
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { marginStart = 14 }
                setOnClickListener {
                    ProjectStore.deleteProject(this@MainActivity, proj.filePath)
                    if (currentProjectPath == proj.filePath) { currentProjectPath = ""; selectedVideoUri = null; previewSection.visibility = View.GONE }
                    refreshProjectsTab(); updateStorageUi(); toast("Project deleted!")
                }
            }
            btnRow.addView(btnOpen); btnRow.addView(btnDel)
            info.addView(title); info.addView(meta); info.addView(btnRow)
            row.addView(thumb); row.addView(info); card.addView(row)
            card.setOnClickListener { loadProjectByPath(proj.filePath); switchTab(true) }
            projectsListContainer.addView(card)
        }
    }

    private fun loadProjectByPath(path: String) {
        val f = File(path); if (!f.exists()) return
        val item = ProjectStore.getProjects(this).firstOrNull { it.filePath == path }
        currentProjectPath = path; ProjectStore.setLastProjectPath(this, path)
        currentYtTitle = item?.ytTitle ?: ""; currentYtDesc = item?.ytDesc ?: ""
        loadedYoutubeUrl = item?.ytUrl ?: ""
        if (!item?.ytUrl.isNullOrEmpty()) etYoutubeUrl.setText(item?.ytUrl)
        updateNextButtonState(); onVideoPicked(Uri.fromFile(f))
    }

    private fun setupSpinners() {
        spinnerTextColor.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, textColorNames)
        spinnerStrokeColor?.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, strokeColorNames.map { "Stroke: $it" })
    }
    private fun loadPresetsSpinner() {
        ignoreNextPresetSelect = true; presetsList = presetManager.getCustomPresets()
        spinnerPresets.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, if (presetsList.isEmpty()) listOf("Abhi koi saved preset nahi hai") else presetsList.map { it.name })
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun initPlayers() {
        val player = ExoPlayer.Builder(this).build().apply {
            repeatMode = Player.REPEAT_MODE_ONE
            addListener(object : Player.Listener {
                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    syncMusicPlayback(isPlaying)
                    overlayExoPlayer?.let { op -> if (isPlaying && !isCompareBefore && overlayVidUri != null && (exoPlayer?.currentPosition ?: 0L) < overlayVidDurMs) op.play() else op.pause() }
                }
                override fun onAudioSessionIdChanged(audioSessionId: Int) { setupLoudnessEnhancer(audioSessionId) }
            })
        }
        exoPlayer = player; playerView.useController = false; playerView.setKeepContentOnPlayerReset(true)
        playerView.setShutterBackgroundColor(Color.TRANSPARENT); playerView.player = player

        val ovPlayer = ExoPlayer.Builder(this).build().apply {
            repeatMode = Player.REPEAT_MODE_OFF
            addListener(object : Player.Listener {
                override fun onAudioSessionIdChanged(audioSessionId: Int) {
                    try { overlayLoudness?.release() } catch (_: Exception) {}; overlayLoudness = null
                    if (audioSessionId != C.AUDIO_SESSION_ID_UNSET && audioSessionId != 0) {
                        try { overlayLoudness = LoudnessEnhancer(audioSessionId); applyOverlayVolume() } catch (_: Exception) {}
                    }
                }
            })
        }
        overlayExoPlayer = ovPlayer; overlayPlayerView.useController = false; overlayPlayerView.setKeepContentOnPlayerReset(true)
        overlayPlayerView.setShutterBackgroundColor(Color.TRANSPARENT); overlayPlayerView.player = ovPlayer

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
        val cur = max(0L, p.currentPosition)
        val tot = if (isCompareBefore) videoDurationMs else max(0L, videoDurationMs - EXACT_CUT_MS)
        val tag = if (isCompareBefore) "Original" else "5s Cut"
        tvVideoTimePopup.text = "${formatShortTime(cur)} / ${formatShortTime(tot)}\n(${String.format(Locale.US, "%.1fs", tot / 1000.0)} $tag)"
        tvVideoTimePopup.visibility = View.VISIBLE; hideTimePopupRunnable?.let { mainHandler.removeCallbacks(it) }
        val r = Runnable { tvVideoTimePopup.visibility = View.GONE }; hideTimePopupRunnable = r; mainHandler.postDelayed(r, 2500L)
    }

    private fun setCompareState(before: Boolean) {
        if (isCompareBefore == before) return
        isCompareBefore = before; updateCompareUi(); refreshPreview(false)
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

    private fun applyOverlayVolume() {
        val op = overlayExoPlayer ?: return
        if (isCompareBefore) { op.volume = 0f; return }
        val vol = seekOverlayVideoVol.progress / 100f
        if (vol <= 1f) { op.volume = vol; try { overlayLoudness?.enabled = false } catch (_: Exception) {} }
        else { op.volume = 1f; try { overlayLoudness?.setTargetGain((2000.0 * log10(vol.toDouble())).roundToInt().coerceIn(0, 1200)); overlayLoudness?.enabled = true } catch (_: Exception) {} }
    }

    private fun updateNextButtonState() {
        val currentNorm = YouTubeHelper.normalizeUrl(YouTubeHelper.extractUrl(etYoutubeUrl.text.toString()))
        val sameAsLoaded = loadedYoutubeUrl.isNotEmpty() && currentNorm == loadedYoutubeUrl
        val enabled = !isBusyYouTube && !sameAsLoaded
        btnNextYt.isEnabled = enabled; btnNextYt.alpha = if (enabled) 1f else 0.45f
        btnNextYt.text = if (sameAsLoaded) "Already Loaded (Naya Link Dalein)" else "Next  →"
    }

    private fun setupCollapsible(header: LinearLayout, content: LinearLayout, arrow: TextView) {
        header.setOnClickListener { val o = content.visibility != View.VISIBLE; content.visibility = if (o) View.VISIBLE else View.GONE; arrow.text = if (o) "▲" else "▼" }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun setupListeners() {
        btnTabEdit.setOnClickListener { switchTab(true) }
        btnTabProjects.setOnClickListener { switchTab(false) }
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
            val u = YouTubeHelper.extractUrl(cb.primaryClip?.getItemAt(0)?.text?.toString() ?: "")
            if (u.isNotBlank()) etYoutubeUrl.setText(u) else toast("Clipboard khaali hai")
        }
        btnNextYt.setOnClickListener {
            val u = YouTubeHelper.extractUrl(etYoutubeUrl.text.toString())
            if (u.isEmpty() || (!u.contains("youtube.com") && !u.contains("youtu.be"))) { toast("Valid YouTube Link daalein!"); return@setOnClickListener }
            fetchQualitiesAndShowDialog(u)
        }
        btnPickVideo.setOnClickListener {
            try { pickVideoGalleryLauncher.launch(Intent(Intent.ACTION_PICK, MediaStore.Video.Media.EXTERNAL_CONTENT_URI).apply { type = "video/*" }) }
            catch (_: Exception) { pickVideoFallbackLauncher.launch(arrayOf("video/*")) }
        }

        spinnerPresets.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(p: AdapterView<*>?, v: View?, pos: Int, id: Long) {
                if (ignoreNextPresetSelect) { ignoreNextPresetSelect = false; return }
                if (pos in presetsList.indices) applyPreset(presetsList[pos])
            }
            override fun onNothingSelected(p: AdapterView<*>?) {}
        }
        btnApplyPreset.setOnClickListener {
            if (presetsList.isEmpty()) { toast("Pehle apna preset Save karein!"); return@setOnClickListener }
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
                        if (isCompareBefore) setCompareState(false)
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
        seekWarmth.setOnSeekBarChangeListener(onColorSeek { tvWarmthVal.text = "Warmth: ${it - 50}" })
        seekTint.setOnSeekBarChangeListener(onColorSeek { tvTintVal.text = "Tint: ${it - 50}" })
        seekHue.setOnSeekBarChangeListener(onColorSeek { tvHueVal.text = "Hue: ${it - 180}°" })

        btnModeMove.setOnClickListener { isMoveMode = true; updateTransformModeUi() }
        btnModeSize.setOnClickListener { isMoveMode = false; updateTransformModeUi() }
        var lastPadX = 0f; var lastPadY = 0f
        overlayTouchPad.setOnTouchListener { v, ev ->
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> { v.parent?.requestDisallowInterceptTouchEvent(true); lastPadX = ev.x; lastPadY = ev.y; true }
                MotionEvent.ACTION_MOVE -> {
                    v.parent?.requestDisallowInterceptTouchEvent(true)
                    val dx = ev.x - lastPadX; val dy = ev.y - lastPadY; lastPadX = ev.x; lastPadY = ev.y
                    if (isMoveMode) {
                        overlayNormX = (overlayNormX + dx / max(100f, v.width.toFloat())).coerceIn(0.05f, 0.95f)
                        overlayNormY = (overlayNormY + dy / max(100f, v.height.toFloat())).coerceIn(0.05f, 0.95f)
                    } else {
                        overlayScale = (overlayScale + dx / max(140f, v.width.toFloat())).coerceIn(0.10f, 0.95f)
                        alightRulerView?.setScaleValue(overlayScale)
                    }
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
                MotionEvent.ACTION_MOVE -> {
                    v.parent?.requestDisallowInterceptTouchEvent(true)
                    val dx = ev.rawX - lastOvX; val dy = ev.rawY - lastOvY; lastOvX = ev.rawX; lastOvY = ev.rawY
                    overlayNormX = (overlayNormX + dx / max(100f, previewStage.width.toFloat())).coerceIn(0.05f, 0.95f)
                    overlayNormY = (overlayNormY + dy / max(100f, previewStage.height.toFloat())).coerceIn(0.05f, 0.95f)
                    syncOverlayLayer(false); true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> { v.parent?.requestDisallowInterceptTouchEvent(false); true }
                else -> true
            }
        }

        etOverlayText.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) { syncOverlayLayer(true) }
            override fun beforeTextChanged(s: CharSequence?, st: Int, c: Int, a: Int) {}
            override fun onTextChanged(s: CharSequence?, st: Int, b: Int, c: Int) {}
        })
        spinnerTextColor.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(p: AdapterView<*>?, v: View?, pos: Int, id: Long) { syncOverlayLayer(true) }
            override fun onNothingSelected(p: AdapterView<*>?) {}
        }
        seekTextSize.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) { tvTextSizeVal.text = "Text Size: ${p + 16}"; syncOverlayLayer(true) }
            override fun onStartTrackingTouch(sb: SeekBar?) {}; override fun onStopTrackingTouch(sb: SeekBar?) {}
        })
        seekTextAlpha?.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                textOpacityPct = if ((sb?.max ?: 100) == 90) p + 10 else p
                tvTextAlphaVal?.text = "Text Opacity: $textOpacityPct%"
                syncOverlayLayer(true)
            }
            override fun onStartTrackingTouch(sb: SeekBar?) {}; override fun onStopTrackingTouch(sb: SeekBar?) {}
        })
        seekTextStroke?.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) { textStrokeWidthPx = p.toFloat(); tvTextStrokeVal?.text = "Text Stroke: $p"; syncOverlayLayer(true) }
            override fun onStartTrackingTouch(sb: SeekBar?) {}; override fun onStopTrackingTouch(sb: SeekBar?) {}
        })
        spinnerStrokeColor?.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(p: AdapterView<*>?, v: View?, pos: Int, id: Long) { textStrokeColorIdx = pos; syncOverlayLayer(true) }
            override fun onNothingSelected(p: AdapterView<*>?) {}
        }
        seekStrokeAlpha?.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                strokeOpacityPct = p
                tvStrokeAlphaVal?.text = "Stroke Opacity: $strokeOpacityPct%"
                syncOverlayLayer(true)
            }
            override fun onStartTrackingTouch(sb: SeekBar?) {}; override fun onStopTrackingTouch(sb: SeekBar?) {}
        })
        seekOverlayAlpha.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) { tvOverlayAlphaVal.text = "Overlay Opacity: ${p + 10}%"; syncOverlayLayer(false) }
            override fun onStartTrackingTouch(sb: SeekBar?) {}; override fun onStopTrackingTouch(sb: SeekBar?) {}
        })
        seekOverlayVideoVol.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) { tvOverlayVolVal.text = "Overlay Video Volume: $p%"; applyOverlayVolume() }
            override fun onStartTrackingTouch(sb: SeekBar?) {}; override fun onStopTrackingTouch(sb: SeekBar?) {}
        })

        btnPickOverlayMedia?.setOnClickListener { pickOverlayMediaLauncher.launch(arrayOf("image/*", "video/*")) }

        btnPickMusic.setOnClickListener { pickMusicLauncher.launch(arrayOf("audio/*")) }
        btnClearMusic.setOnClickListener { musicUri = null; tvMusicName.text = "No music selected"; releaseMusicPreview() }
        seekVideoVol.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) { tvVideoVolVal.text = "Original Video Volume (Boost up to 300%): $p%"; applyPreviewVolume() }
            override fun onStartTrackingTouch(sb: SeekBar?) {}; override fun onStopTrackingTouch(sb: SeekBar?) {}
        })
        seekMusicVol.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) { tvMusicVolVal.text = "Music Volume: $p%"; val mv = (p / 100f).coerceAtMost(1f); if (!isCompareBefore) musicPreviewPlayer?.setVolume(mv, mv) }
            override fun onStartTrackingTouch(sb: SeekBar?) {}; override fun onStopTrackingTouch(sb: SeekBar?) {}
        })

        btnCancelExport.setOnClickListener { cancelExport() }
        btnSaveToGallery.setOnClickListener {
            if (selectedVideoUri == null) { toast("Pehle video select karein!"); return@setOnClickListener }
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q && ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
                storagePermLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE); return@setOnClickListener
            }
            startFinalExportToGallery()
        }
        btnShareVideo.setOnClickListener {
            val f = lastExportedGalleryFile ?: File(currentProjectPath)
            if (!f.exists()) return@setOnClickListener
            val shareUri = FileProvider.getUriForFile(this, "$packageName.fileprovider", f)
            startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply { type = "video/mp4"; putExtra(Intent.EXTRA_STREAM, shareUri); addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION) }, "Share Video"))
        }
    }

    private fun updateTransformModeUi() {
        btnModeMove.setBackgroundColor(Color.parseColor(if (isMoveMode) "#22D3EE" else "#334155"))
        btnModeMove.setTextColor(Color.parseColor(if (isMoveMode) "#000000" else "#FFFFFF"))
        btnModeSize.setBackgroundColor(Color.parseColor(if (!isMoveMode) "#22D3EE" else "#334155"))
        btnModeSize.setTextColor(Color.parseColor(if (!isMoveMode) "#000000" else "#FFFFFF"))
        btnModeSize.text = "⤢ Size"
        alightRulerView?.visibility = if (isMoveMode) View.GONE else View.VISIBLE
        alightRulerView?.setScaleValue(overlayScale)
        tvTouchPadHint.visibility = if (isMoveMode) View.VISIBLE else View.GONE
        tvTouchPadHint.text = "Swipe here to move layer (X / Y)"
    }

    private fun setOverlayImage(uri: Uri) {
        try { contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) {}
        overlayVidUri = null; overlayExoPlayer?.stop(); overlayPlayerView.visibility = View.GONE
        tvOverlayVolVal.visibility = View.GONE; seekOverlayVideoVol.visibility = View.GONE
        overlayImgUri = uri; overlayImageView.setImageURI(uri); overlayImageView.visibility = View.VISIBLE
        tvOverlayMediaName.text = "Image: " + getDisplayName(uri)
        syncOverlayLayer(true)
    }

    private fun setOverlayVideo(uri: Uri) {
        try { contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) {}
        overlayImgUri = null; overlayImageView.visibility = View.GONE
        overlayVidUri = uri; overlayVidDurMs = getDurationMs(uri)
        overlayPlayerView.visibility = View.VISIBLE; tvOverlayVolVal.visibility = View.VISIBLE; seekOverlayVideoVol.visibility = View.VISIBLE
        tvOverlayMediaName.text = "Video: " + getDisplayName(uri) + " (${formatShortTime(overlayVidDurMs)})"
        overlayExoPlayer?.apply {
            stop(); setMediaItem(MediaItem.fromUri(uri)); prepare(); applyOverlayVolume()
            val pos = exoPlayer?.currentPosition ?: 0L
            if (pos < overlayVidDurMs) { seekTo(pos); if (exoPlayer?.isPlaying == true) play() }
        }
        syncOverlayLayer(true)
    }

    private fun renderTextStickerBitmap(text: String, textSizePx: Float): Bitmap {
        val textAlphaInt = ((textOpacityPct / 100f) * 255f).roundToInt().coerceIn(0, 255)
        val strokeAlphaInt = ((strokeOpacityPct / 100f) * 255f).roundToInt().coerceIn(0, 255)
        val boxAlphaInt = ((max(textOpacityPct, strokeOpacityPct) / 100f) * 166f).roundToInt().coerceIn(0, 170)
        val strokePx = textStrokeWidthPx * (textSizePx / 28f)
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textColorValues[spinnerTextColor.selectedItemPosition]; textSize = textSizePx
            typeface = Typeface.DEFAULT_BOLD; alpha = textAlphaInt
        }
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = strokeColorValues[textStrokeColorIdx.coerceIn(strokeColorValues.indices)]
            textSize = textSizePx; typeface = Typeface.DEFAULT_BOLD; alpha = strokeAlphaInt
            style = Paint.Style.STROKE; strokeWidth = strokePx; strokeJoin = Paint.Join.ROUND
        }
        val lines = text.split("\n"); var maxW = 10f; lines.forEach { maxW = max(maxW, fillPaint.measureText(it)) }
        val padX = textSizePx * 0.48f + strokePx; val padY = textSizePx * 0.32f + strokePx
        val bw = (maxW + padX * 2f).roundToInt().coerceAtLeast(16)
        val bh = (fillPaint.fontSpacing * lines.size + padY * 2f).roundToInt().coerceAtLeast(16)
        val bmp = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888); val c = Canvas(bmp)
        if (boxAlphaInt > 0) {
            c.drawRoundRect(RectF(0f, 0f, bw.toFloat(), bh.toFloat()), 16f, 16f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; alpha = boxAlphaInt })
        }
        var curY = padY - fillPaint.ascent()
        lines.forEach {
            if (strokePx > 0.2f && strokeAlphaInt > 0) c.drawText(it, padX, curY, strokePaint)
            if (textAlphaInt > 0) c.drawText(it, padX, curY, fillPaint)
            curY += fillPaint.fontSpacing
        }
        return bmp
    }

    private fun syncOverlayLayer(updateContent: Boolean) {
        val text = etOverlayText.text.toString().trim()
        val hasAny = text.isNotEmpty() || overlayImgUri != null || overlayVidUri != null
        tvOverlayTransformInfo.text = "X: ${(overlayNormX * 100).roundToInt()}%  •  Y: ${(overlayNormY * 100).roundToInt()}%  •  Size: ${(overlayScale * 100).roundToInt()}%"
        if (isCompareBefore || !hasAny) { overlayLayerBox.visibility = View.GONE; return }
        overlayLayerBox.visibility = View.VISIBLE
        val mediaAlpha = ((seekOverlayAlpha.progress + 10) / 100f).coerceIn(0.1f, 1f)
        overlayImageView.alpha = mediaAlpha; overlayPlayerView.alpha = mediaAlpha; overlayLayerBox.alpha = 1f

        if (updateContent) {
            if (text.isNotEmpty()) {
                val ts = (seekTextSize.progress + 16) * 0.95f
                val sticker = renderTextStickerBitmap(text, ts)
                overlayTextView.visibility = View.VISIBLE; overlayTextView.text = ""
                overlayTextView.background = BitmapDrawable(resources, sticker)
                overlayTextView.layoutParams = (overlayTextView.layoutParams as FrameLayout.LayoutParams).apply { width = sticker.width; height = sticker.height }
            } else overlayTextView.visibility = View.GONE
        }

        previewStage.post {
            val sw = max(100, previewStage.width); val sh = max(100, previewStage.height)
            val bw = (sw * overlayScale).roundToInt().coerceIn(80, sw)
            val bh = if (overlayVidUri != null || overlayImgUri != null) (bw * 1.15f).roundToInt().coerceIn(80, sh) else FrameLayout.LayoutParams.WRAP_CONTENT
            val lp = (overlayLayerBox.layoutParams as FrameLayout.LayoutParams).apply {
                width = bw; height = bh
                val estH = if (bh == FrameLayout.LayoutParams.WRAP_CONTENT) max(80, overlayLayerBox.height) else bh
                leftMargin = (overlayNormX * sw - bw / 2f).roundToInt().coerceIn(0, max(0, sw - bw))
                topMargin = (overlayNormY * sh - estH / 2f).roundToInt().coerceIn(0, max(0, sh - estH))
            }
            overlayLayerBox.layoutParams = lp
        }
    }

    private fun startGalleryService(uri: Uri) {
        isBusyYouTube = true; updateNextButtonState(); ytProgressLayout.visibility = View.VISIBLE
        ytProgressBar.progress = 5; tvYtStatus.text = "Importing..."
        attachServiceListener()
        ContextCompat.startForegroundService(this, Intent(this, VideoTaskService::class.java).apply { action = VideoTaskService.ACTION_GALLERY; putExtra("uri", uri.toString()) })
    }

    private fun fetchQualitiesAndShowDialog(rawUrl: String) {
        if (isBusyYouTube) return
        isBusyYouTube = true; updateNextButtonState()
        qualLoadingBox.visibility = View.VISIBLE; tvFetchingQualities.text = "Loading Qualities..."
        bgExecutor.execute {
            val meta = YouTubeHelper.fetchMetadata(this, rawUrl)
            val lenStr = YouTubeHelper.formatDurationSec(meta.durationSec)
            val labels = meta.options.map { it.label }.toTypedArray()
            mainHandler.post {
                qualLoadingBox.visibility = View.GONE
                if (isFinishing || isDestroyed) { isBusyYouTube = false; updateNextButtonState(); return@post }
                AlertDialog.Builder(this).setTitle("Quality Choose • Length: $lenStr")
                    .setItems(labels) { _, which ->
                        val chosen = meta.options[which]
                        ytProgressLayout.visibility = View.VISIBLE; ytProgressBar.progress = 1; tvYtStatus.text = "Starting... 1%"
                        attachServiceListener()
                        ContextCompat.startForegroundService(this, Intent(this, VideoTaskService::class.java).apply {
                            action = VideoTaskService.ACTION_YOUTUBE; putExtra("url", meta.cleanUrl); putExtra("formatId", chosen.formatId)
                            putExtra("qualityPx", chosen.qualityPx); putExtra("preferredClient", meta.usedClient)
                            putExtra("ytTitle", meta.title); putExtra("ytDesc", meta.desc)
                        })
                    }
                    .setOnCancelListener { isBusyYouTube = false; updateNextButtonState() }
                    .setNegativeButton("Cancel") { _, _ -> isBusyYouTube = false; updateNextButtonState() }
                    .show()
            }
        }
    }

    private fun showYtTitleDescDialog() {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(44, 24, 44, 16) }
        val lbl1 = TextView(this).apply { text = "1. TITLE"; setTextColor(Color.parseColor("#22D3EE")); textSize = 12f; setTypeface(null, Typeface.BOLD) }
        val tvT = TextView(this).apply { text = currentYtTitle.ifBlank { "(No Title)" }; setTextColor(Color.WHITE); textSize = 14f; setBackgroundColor(Color.parseColor("#1E293B")); setPadding(20, 16, 20, 16) }
        val btnCT = Button(this).apply { text = "Copy Title"; setBackgroundColor(Color.parseColor("#0284C7")); setTextColor(Color.WHITE); setOnClickListener { copyTextToClipboard("Title", currentYtTitle); toast("Title Copied!") } }
        val lbl2 = TextView(this).apply { text = "\n2. DESCRIPTION"; setTextColor(Color.parseColor("#FACC15")); textSize = 12f; setTypeface(null, Typeface.BOLD) }
        val tvD = TextView(this).apply { text = currentYtDesc.ifBlank { "(No Description)" }; setTextColor(Color.WHITE); textSize = 13f; setBackgroundColor(Color.parseColor("#1E293B")); setPadding(20, 16, 20, 16) }
        val scrollD = ScrollView(this).apply { layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 380); addView(tvD) }
        val btnCD = Button(this).apply { text = "Copy Description"; setBackgroundColor(Color.parseColor("#16A34A")); setTextColor(Color.WHITE); setOnClickListener { copyTextToClipboard("Description", currentYtDesc); toast("Description Copied!") } }
        box.addView(lbl1); box.addView(tvT); box.addView(btnCT); box.addView(lbl2); box.addView(scrollD); box.addView(btnCD)
        AlertDialog.Builder(this).setTitle("Title & Description").setView(box).setNegativeButton("Close", null).show()
    }

    private fun copyTextToClipboard(label: String, text: String) { (getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText(label, text)) }

    private fun showStorageCleanupDialog() {
        val total = StorageHelper.getTotalAppMediaBytes(this)
        AlertDialog.Builder(this).setTitle("Storage Khali Karein").setMessage("Total App Storage: ${StorageHelper.formatBytes(total)}")
            .setPositiveButton("Sab Khali Karein (${StorageHelper.formatBytes(total)})") { _, _ ->
                val freed = StorageHelper.clearEverything(this)
                currentProjectPath = ""; selectedVideoUri = null; currentYtTitle = ""; currentYtDesc = ""; loadedYoutubeUrl = ""
                previewSection.visibility = View.GONE; btnSaveToGallery.visibility = View.GONE; btnShareVideo.visibility = View.GONE
                updateStorageUi(); updateNextButtonState(); refreshProjectsTab(); toast("${StorageHelper.formatBytes(freed)} khali ho gaya!")
            }
            .setNeutralButton("Sirf Cache") { _, _ -> val freed = StorageHelper.clearCache(this) + StorageHelper.clearDownloads(this); updateStorageUi(); toast("${StorageHelper.formatBytes(freed)} khali!") }
            .setNegativeButton("Cancel", null).show()
    }

    private fun updateStorageUi() { tvStorageInfo.text = "Create By Chandu • ${StorageHelper.formatBytes(StorageHelper.getTotalAppMediaBytes(this))}" }

    private fun resetAllAdjustments() {
        seekBrightness.progress = 100; seekContrast.progress = 100; seekSaturation.progress = 100; seekLightness.progress = 100
        seekShadows.progress = 50; seekHighlights.progress = 50; seekWarmth.progress = 50; seekTint.progress = 50; seekHue.progress = 180
        seekVideoVol.progress = 100; seekMusicVol.progress = 80; applyPreviewVolume()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) applyLiveColorPreview() else schedulePreviewRefresh(true)
    }

    private fun applyPreset(p: AdjustPreset) {
        isCompareBefore = false; updateCompareUi()
        seekBrightness.progress = p.brightness; seekContrast.progress = p.contrast; seekSaturation.progress = p.saturation
        seekLightness.progress = p.lightness; seekShadows.progress = p.shadows; seekHighlights.progress = p.highlights
        seekWarmth.progress = p.warmth; seekTint.progress = p.tint; seekHue.progress = p.hue
        seekVideoVol.progress = p.videoVolume; seekMusicVol.progress = p.musicVolume
        tvVideoVolVal.text = "Original Video Volume (Boost up to 300%): ${p.videoVolume}%"; tvMusicVolVal.text = "Music Volume: ${p.musicVolume}%"
        applyPreviewVolume()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) applyLiveColorPreview() else schedulePreviewRefresh(true)
    }

    private fun showSavePresetDialog() {
        val input = EditText(this).apply { hint = "Preset ka naam likhein"; setPadding(40, 30, 40, 30) }
        AlertDialog.Builder(this).setTitle("Preset Ka Naam Likhein").setMessage("Color Adjust + Sound Volume sab save hoga:").setView(input).setPositiveButton("Save") { _, _ ->
            val name = input.text.toString().trim(); if (name.isEmpty()) { toast("Naam likhna zaroori hai"); return@setPositiveButton }
            presetManager.saveCustomPreset(AdjustPreset(name, seekBrightness.progress, seekContrast.progress, seekSaturation.progress, seekLightness.progress, seekShadows.progress, seekHighlights.progress, seekWarmth.progress, seekTint.progress, seekHue.progress, seekVideoVol.progress, seekMusicVol.progress))
            loadPresetsSpinner(); val pos = presetsList.indexOfFirst { it.name.equals(name, ignoreCase = true) }; if (pos >= 0) spinnerPresets.setSelection(pos)
            toast("Preset '$name' saved!")
        }.setNegativeButton("Cancel", null).show()
    }

    private fun adjustPlayerPreviewHeight() {
        val dp = if (videoHeight > videoWidth) 300 else 210; val px = (dp * resources.displayMetrics.density).roundToInt()
        if (previewStage.layoutParams.height != px) { previewStage.layoutParams.height = px; previewStage.requestLayout() }
    }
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

        if (videoDurationMs <= EXACT_CUT_MS) { toast("Video 5s se bada hona chahiye!"); previewSection.visibility = View.GONE; return }
        val cutMs = max(0L, videoDurationMs - EXACT_CUT_MS)
        val summary = "Before: ${formatShortTime(videoDurationMs)}  →  After 5s Cut: ${formatShortTime(cutMs)}"
        tvDurationCompare.text = summary; tvVideoInfo.text = "$summary (${videoWidth}x${videoHeight})"
        btnYtMetaIcon.visibility = if (currentYtTitle.isNotEmpty() || currentYtDesc.isNotEmpty()) View.VISIBLE else View.GONE
        adjustPlayerPreviewHeight(); isCompareBefore = false; updateCompareUi(); previewSection.visibility = View.VISIBLE
        btnSaveToGallery.visibility = View.VISIBLE; btnShareVideo.visibility = View.VISIBLE; refreshPreview(true)
    }

    private fun updateCompareUi() {
        if (isCompareBefore) {
            tvCompareBadge.text = "ORIGINAL (Full Before)"; tvCompareBadge.setTextColor(Color.parseColor("#F59E0B"))
            applyPreviewVolume(); applyOverlayVolume(); overlayLayerBox.visibility = View.GONE; musicPreviewPlayer?.pause()
        } else {
            tvCompareBadge.text = "EDITED (5s Cut)"; tvCompareBadge.setTextColor(Color.parseColor("#22D3EE"))
            applyPreviewVolume(); applyOverlayVolume(); syncOverlayLayer(false)
            if (exoPlayer?.isPlaying == true) syncMusicPlayback(true)
        }
    }

    private fun schedulePreviewRefresh(immediate: Boolean) {
        if (selectedVideoUri == null) return
        previewRefreshRunnable?.let { mainHandler.removeCallbacks(it) }
        val r = Runnable { refreshPreview(false) }; previewRefreshRunnable = r; mainHandler.postDelayed(r, if (immediate) 80L else 220L)
    }

    private fun refreshPreview(forceSeek: Boolean) {
        val uri = selectedVideoUri ?: return; val p = exoPlayer ?: return
        val cur = max(0L, p.currentPosition); val pos = if (forceSeek) 0L else cur; val shouldPlay = if (forceSeek) true else p.isPlaying
        p.stop()
        val fx = if (isCompareBefore || Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) emptyList() else buildColorEffects()
        p.setVideoEffects(fx)
        p.setMediaItem(if (isCompareBefore) MediaItem.fromUri(uri) else buildClippedMediaItem(uri))
        p.seekTo(pos); p.prepare(); applyPreviewVolume(); p.playWhenReady = shouldPlay
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) applyLiveColorPreview()
        overlayExoPlayer?.let { op ->
            if (!isCompareBefore && overlayVidUri != null && pos < overlayVidDurMs) { op.seekTo(pos); if (shouldPlay) op.play() else op.pause() } else op.pause()
        }
        syncOverlayLayer(true)
    }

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

    private fun buildColorEffects(): List<Effect> {
        val list = mutableListOf<Effect>()
        val shadows = (seekShadows.progress - 50) / 100f; val highlights = (seekHighlights.progress - 50) / 100f
        val br = ((seekBrightness.progress - 100) / 150f) + (shadows * 0.25f); if (abs(br) > 0.005f) list.add(Brightness(br.coerceIn(-0.8f, 0.8f)))
        val ct = ((seekContrast.progress - 100) / 120f) - (shadows * 0.15f) + (highlights * 0.18f); if (abs(ct) > 0.005f) list.add(Contrast(ct.coerceIn(-0.8f, 0.8f)))
        val sat = (seekSaturation.progress - 100).toFloat(); val light = ((seekLightness.progress - 100) * 0.6f) + (highlights * 28f) + (shadows * 12f); val hue = (seekHue.progress - 180).toFloat()
        if (abs(sat) > 0.1f || abs(light) > 0.1f || abs(hue) > 0.1f) list.add(HslAdjustment.Builder().adjustHue(hue).adjustSaturation(sat).adjustLightness(light.coerceIn(-100f, 100f)).build())
        val warmth = (seekWarmth.progress - 50) / 140f; val tint = (seekTint.progress - 50) / 140f
        if (abs(warmth) > 0.005f || abs(tint) > 0.005f) list.add(RgbAdjustment.Builder().setRedScale((1f + warmth + tint * 0.35f).coerceIn(0.4f, 1.6f)).setGreenScale((1f - tint * 0.65f).coerceIn(0.4f, 1.6f)).setBlueScale((1f - warmth + tint * 0.35f).coerceIn(0.4f, 1.6f)).build())
        return list
    }

    private fun buildTextImageOverlayBitmap(): Bitmap? {
        val text = etOverlayText.text.toString().trim(); if (text.isEmpty() && overlayImgUri == null) return null
        val scale = min(1f, 1280f / max(videoWidth, videoHeight).toFloat()); val cw = max(320, (videoWidth * scale).roundToInt()); val ch = max(320, (videoHeight * scale).roundToInt())
        val outBmp = Bitmap.createBitmap(cw, ch, Bitmap.Config.ARGB_8888); val canvas = Canvas(outBmp)
        val mediaAlphaInt = (((seekOverlayAlpha.progress + 10) / 100f) * 255f).roundToInt().coerceIn(25, 255)
        overlayImgUri?.let { uri ->
            try { contentResolver.openInputStream(uri)?.use { stream -> BitmapFactory.decodeStream(stream)?.let { src ->
                val tw = cw * overlayScale; val th = tw * (src.height.toFloat() / max(1, src.width).toFloat())
                val lx = (overlayNormX * cw - tw / 2f).coerceIn(0f, max(0f, cw - tw))
                val ty = (overlayNormY * ch - th / 2f).coerceIn(0f, max(0f, ch - th))
                canvas.drawBitmap(src, null, RectF(lx, ty, lx + tw, ty + th), Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { alpha = mediaAlphaInt }); src.recycle()
            } } } catch (_: Exception) {}
        }
        if (text.isNotEmpty()) {
            val ts = (seekTextSize.progress + 16) * (cw / 720f)
            val sticker = renderTextStickerBitmap(text, ts)
            val bx = (overlayNormX * cw - sticker.width / 2f).coerceIn(0f, max(0f, cw - sticker.width.toFloat()))
            val by = (overlayNormY * ch - sticker.height / 2f).coerceIn(0f, max(0f, ch - sticker.height.toFloat()))
            canvas.drawBitmap(sticker, bx, by, null); sticker.recycle()
        }
        return outBmp
    }

    private fun startFinalExportToGallery() {
        val uri = selectedVideoUri ?: return; exoPlayer?.pause(); overlayExoPlayer?.pause(); syncMusicPlayback(false); setExportUi(true)
        tvProgress.text = "Cutting 5s & Exporting..."; progressBar.progress = 2
        val vidVol = seekVideoVol.progress / 100f
        val audioProcs = if (abs(vidVol - 1.0f) > 0.01f) listOf<AudioProcessor>(VolumeAudioProcessor(vidVol)) else emptyList()
        val videoEffects = buildColorEffects().toMutableList()
        buildTextImageOverlayBitmap()?.let { videoEffects.add(OverlayEffect(ImmutableList.of(BitmapOverlay.createStaticBitmapOverlay(it)))) }

        val editedVideo = EditedMediaItem.Builder(buildClippedMediaItem(uri)).setEffects(Effects(audioProcs, videoEffects)).build()
        val stage1File = File(cacheDir, "stage1_${System.currentTimeMillis()}.mp4")
        val ef = DefaultEncoderFactory.Builder(this).setEnableFallback(true).setRequestedVideoEncoderSettings(VideoEncoderSettings.Builder().setBitrate(videoBitrate).build()).build()
        val tBuilder = Transformer.Builder(this).setVideoMimeType(MimeTypes.VIDEO_H264).setAudioMimeType(MimeTypes.AUDIO_AAC).setEncoderFactory(ef)
        if (videoEffects.isEmpty() && audioProcs.isEmpty() && musicUri == null) tBuilder.experimentalSetTrimOptimizationEnabled(true)

        val transformer = tBuilder.addListener(object : Transformer.Listener {
            override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                stopProgressPolling()
                val ovUri = overlayVidUri
                if (ovUri != null) applyVideoOverlayWithFFmpeg(stage1File, ovUri) else { setExportUi(false); saveFileToGallery(stage1File, true) }
            }
            override fun onError(composition: Composition, exportResult: ExportResult, exportException: ExportException) { stopProgressPolling(); stage1File.delete(); setExportUi(false); toast("Export Error: ${exportException.message}") }
        }).build()
        activeTransformer = transformer

        val mUri = musicUri
        if (mUri != null) {
            val dur = max(1000L, videoDurationMs - EXACT_CUT_MS); val mDur = getDurationMs(mUri); val musVol = seekMusicVol.progress / 100f; val items = mutableListOf<EditedMediaItem>()
            if (mDur > 0L) {
                var cov = 0L
                while (cov < dur) {
                    val rem = dur - cov; val ib = MediaItem.Builder().setUri(mUri)
                    if (rem < mDur) ib.setClippingConfiguration(MediaItem.ClippingConfiguration.Builder().setEndPositionMs(rem).build())
                    items.add(EditedMediaItem.Builder(ib.build()).setEffects(Effects(listOf(VolumeAudioProcessor(musVol)), emptyList())).build()); cov += min(mDur, rem)
                }
            }
            if (items.isNotEmpty()) transformer.start(Composition.Builder(listOf(EditedMediaItemSequence(editedVideo), EditedMediaItemSequence(items))).build(), stage1File.absolutePath)
            else transformer.start(editedVideo, stage1File.absolutePath)
        } else transformer.start(editedVideo, stage1File.absolutePath)
        startProgressPolling(transformer)
    }

    private fun applyVideoOverlayWithFFmpeg(mainFile: File, ovUri: Uri) {
        tvProgress.text = "Merging Overlay Video..."; progressBar.progress = 85
        bgExecutor.execute {
            val ovIn = File(cacheDir, "ov_in_${System.currentTimeMillis()}.mp4")
            val outFinal = File(cacheDir, "final_${System.currentTimeMillis()}.mp4")
            try {
                contentResolver.openInputStream(ovUri)?.use { inp -> FileOutputStream(ovIn).use { inp.copyTo(it) } }
                val ffmpegBin = File(applicationInfo.nativeLibraryDir, "libffmpeg.so")
                val libDirs = mutableListOf(applicationInfo.nativeLibraryDir)
                listOf(noBackupFilesDir, filesDir).forEach { root -> root.walkTopDown().maxDepth(5).filter { it.isDirectory && it.name == "lib" }.forEach { libDirs.add(it.absolutePath) } }

                val ovW = ((videoWidth * overlayScale).roundToInt() / 2) * 2
                val ovX = (overlayNormX * videoWidth - ovW / 2f).roundToInt().coerceIn(0, max(0, videoWidth - ovW))
                val ovY = (overlayNormY * videoHeight - ovW / 2f).roundToInt().coerceIn(0, max(0, videoHeight - ovW))
                val alpha = ((seekOverlayAlpha.progress + 10) / 100f).coerceIn(0.1f, 1f)
                val ovVol = seekOverlayVideoVol.progress / 100f
                val mainSec = String.format(Locale.US, "%.2f", max(1.0, (videoDurationMs - EXACT_CUT_MS) / 1000.0))

                val rOv = MediaMetadataRetriever()
                val hasOvAudio = try { rOv.setDataSource(ovIn.absolutePath); rOv.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO) == "yes" } catch (_: Exception) { false } finally { try { rOv.release() } catch (_: Exception) {} }

                val vFilter = if (alpha < 0.99f) "[1:v]scale=$ovW:-2,format=yuva420p,colorchannelmixer=aa=$alpha[ov];[0:v][ov]overlay=$ovX:$ovY:eof_action=pass[vout]"
                else "[1:v]scale=$ovW:-2[ov];[0:v][ov]overlay=$ovX:$ovY:eof_action=pass[vout]"
                val fc = if (hasOvAudio && ovVol > 0.01f) "$vFilter;[1:a]volume=$ovVol[oa];[0:a][oa]amix=inputs=2:duration=first:dropout_transition=0[aout]" else vFilter

                val codecs = listOf("libx264", "mpeg4")
                var success = false
                for (vc in codecs) {
                    val cmd = mutableListOf(ffmpegBin.absolutePath, "-y", "-i", mainFile.absolutePath, "-i", ovIn.absolutePath, "-filter_complex", fc, "-map", "[vout]")
                    if (hasOvAudio && ovVol > 0.01f) cmd.addAll(listOf("-map", "[aout]")) else cmd.addAll(listOf("-map", "0:a?"))
                    cmd.addAll(listOf("-t", mainSec, "-c:v", vc))
                    if (vc == "libx264") cmd.addAll(listOf("-preset", "ultrafast", "-crf", "20")) else cmd.addAll(listOf("-q:v", "4"))
                    cmd.addAll(listOf("-c:a", "aac", outFinal.absolutePath))
                    val pb = ProcessBuilder(cmd).redirectErrorStream(true)
                    pb.environment()["LD_LIBRARY_PATH"] = libDirs.joinToString(":")
                    val p = pb.start(); p.inputStream.bufferedReader().readText()
                    if (p.waitFor() == 0 && outFinal.exists() && outFinal.length() > 1000) { success = true; break }
                }
                mainHandler.post {
                    setExportUi(false); ovIn.delete(); mainFile.delete()
                    if (success) saveFileToGallery(outFinal, true) else { outFinal.delete(); toast("Overlay merge failed") }
                }
            } catch (e: Exception) {
                mainHandler.post { setExportUi(false); ovIn.delete(); mainFile.delete(); outFinal.delete(); toast("Overlay error: ${e.message}") }
            }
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
                }
            } else {
                @Suppress("DEPRECATION")
                val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES), "VideoCutter").apply { if (!exists()) mkdirs() }
                val dest = File(dir, outName); FileInputStream(file).use { inp -> FileOutputStream(dest).use { inp.copyTo(it) } }
                MediaScannerConnection.scanFile(this, arrayOf(dest.absolutePath), arrayOf("video/mp4"), null)
            }
            if (deleteAfter) file.delete()
            progressBar.visibility = View.VISIBLE; progressBar.progress = 100; tvProgress.visibility = View.VISIBLE
            tvProgress.text = "Saved to Gallery -> Movies/VideoCutter!"; toast("Saved to Gallery!")
        } catch (e: Exception) { toast("Gallery save failed: ${e.message}") }
    }

    private fun startProgressPolling(transformer: Transformer) {
        val holder = ProgressHolder()
        val r = object : Runnable {
            override fun run() {
                if (activeTransformer !== transformer) return
                if (transformer.getProgress(holder) == Transformer.PROGRESS_STATE_AVAILABLE) {
                    val pct = if (overlayVidUri != null) (holder.progress * 0.8f).toInt().coerceIn(0, 80) else holder.progress.coerceIn(0, 99)
                    progressBar.progress = pct; tvProgress.text = "Exporting... $pct%"
                }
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
        val r = MediaMetadataRetriever(); return try { r.setDataSource(this, uri); r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L } catch (_: Exception) { 0L } finally { try { r.release() } catch (_: Exception) {} }
    }
    private fun getDisplayName(uri: Uri): String {
        contentResolver.query(uri, null, null, null, null)?.use { c -> val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME); if (idx >= 0 && c.moveToFirst()) return c.getString(idx) ?: "file" }
        return uri.lastPathSegment ?: "file"
    }
    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
    override fun onDestroy() {
        super.onDestroy(); VideoTaskService.listener = null; stopProgressPolling(); previewRefreshRunnable?.let { mainHandler.removeCallbacks(it) }
        hideTimePopupRunnable?.let { mainHandler.removeCallbacks(it) }; try { activeTransformer?.cancel() } catch (_: Exception) {}
        try { loudnessEnhancer?.release() } catch (_: Exception) {}; try { overlayLoudness?.release() } catch (_: Exception) {}
        exoPlayer?.release(); exoPlayer = null; overlayExoPlayer?.release(); overlayExoPlayer = null; releaseMusicPreview(); bgExecutor.shutdownNow()
    }

    private class VolumeAudioProcessor(private val volume: Float) : BaseAudioProcessor() {
        override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat) =
            if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT) throw AudioProcessor.UnhandledAudioFormatException(inputAudioFormat) else inputAudioFormat
        override fun queueInput(inputBuffer: ByteBuffer) {
            if (inputBuffer.remaining() == 0) return; val out = replaceOutputBuffer(inputBuffer.remaining())
            while (inputBuffer.remaining() >= 2) out.putShort((inputBuffer.getShort() * volume).roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort())
            out.flip()
        }
    }
}

class StrokeTextView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = android.R.attr.textViewStyle
) : AppCompatTextView(context, attrs, defStyleAttr) {
    private var strokeCol = Color.BLACK
    private var strokeW = 0f

    fun setStroke(color: Int, widthPx: Float) {
        strokeCol = color
        strokeW = widthPx
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        if (strokeW > 0.2f && text.isNotEmpty()) {
            val origColor = currentTextColor
            val p = paint
            p.style = Paint.Style.STROKE
            p.strokeWidth = strokeW
            p.strokeJoin = Paint.Join.ROUND
            setTextColor(strokeCol)
            super.onDraw(canvas)
            p.style = Paint.Style.FILL
            setTextColor(origColor)
        }
        super.onDraw(canvas)
    }
}

class AlightRulerView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {
    private var scaleVal = 0.35f
    private var lastTouchX = 0f
    var onScaleDrag: ((Float) -> Unit)? = null

    private val bgPaint = Paint().apply { color = Color.parseColor("#0B1120") }
    private val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#64748B"); strokeWidth = 3f }
    private val centerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#22D3EE"); strokeWidth = 5f }
    private val txtPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#4ADE80"); textSize = 30f; textAlign = Paint.Align.CENTER; typeface = Typeface.DEFAULT_BOLD }

    fun setScaleValue(s: Float) {
        scaleVal = s.coerceIn(0.10f, 0.95f)
        invalidate()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val cb = onScaleDrag ?: return super.onTouchEvent(event)
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                lastTouchX = event.x
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                val dx = event.x - lastTouchX
                lastTouchX = event.x
                scaleVal = (scaleVal + dx / max(140f, width.toFloat())).coerceIn(0.10f, 0.95f)
                invalidate()
                cb(scaleVal)
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                parent?.requestDisallowInterceptTouchEvent(false)
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat(); val h = height.toFloat(); val cx = w * 0.5f
        canvas.drawRect(0f, 0f, w, h, bgPaint)
        val step = 22f; val offset = (scaleVal * 800f) % step
        var x = -step + (cx % step) - offset
        while (x < w + step) {
            val dist = abs(x - cx) / max(1f, cx)
            val len = if (dist < 0.25f) h * 0.56f else h * 0.36f
            tickPaint.alpha = ((1f - dist * 0.65f) * 255f).roundToInt().coerceIn(50, 255)
            canvas.drawLine(x, (h - len) * 0.5f + 10f, x, (h + len) * 0.5f + 10f, tickPaint)
            x += step
        }
        canvas.drawLine(cx, 28f, cx, h - 8f, centerPaint)
        canvas.drawText("Size: ${(scaleVal * 100).roundToInt()}%", cx, 26f, txtPaint)
    }
}