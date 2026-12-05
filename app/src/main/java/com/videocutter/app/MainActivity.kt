package com.videocutter.app

import android.Manifest
import android.content.ContentValues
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
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.text.Editable
import android.text.TextWatcher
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
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SwitchCompat
import androidx.core.content.ContextCompat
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
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

@OptIn(UnstableApi::class)
class MainActivity : AppCompatActivity() {

    companion object {
        private const val EXACT_CUT_MS = 5000L
    }

    private lateinit var btnPickVideo: Button
    private lateinit var tvVideoInfo: TextView
    private lateinit var previewSection: LinearLayout
    private lateinit var playerView: PlayerView
    private lateinit var tvCompareBadge: TextView
    private lateinit var btnPreviewPlay: Button
    private lateinit var btnCompare: Button

    private lateinit var headerAdjust: LinearLayout
    private lateinit var arrowAdjust: TextView
    private lateinit var contentAdjust: LinearLayout
    private lateinit var btnResetAdjust: Button
    private lateinit var seekBrightness: SeekBar
    private lateinit var tvBrightnessVal: TextView
    private lateinit var seekContrast: SeekBar
    private lateinit var tvContrastVal: TextView
    private lateinit var seekSaturation: SeekBar
    private lateinit var tvSaturationVal: TextView
    private lateinit var seekLightness: SeekBar
    private lateinit var tvLightnessVal: TextView
    private lateinit var seekHue: SeekBar
    private lateinit var tvHueVal: TextView
    private lateinit var seekWarmth: SeekBar
    private lateinit var tvWarmthVal: TextView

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
    private lateinit var btnShareVideo: Button

    private var selectedVideoUri: Uri? = null
    private var videoDurationMs: Long = 0L
    private var videoWidth: Int = 1080
    private var videoHeight: Int = 1920
    private var videoBitrate: Int = 8_000_000

    private var overlayImgUri: Uri? = null
    private var musicUri: Uri? = null
    private var lastSavedUri: Uri? = null

    private var exoPlayer: ExoPlayer? = null
    private var musicPreviewPlayer: MediaPlayer? = null
    private var isCompareBefore: Boolean = false

    private var activeTransformer: Transformer? = null
    private var tempOutputFile: File? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private var progressRunnable: Runnable? = null
    private var previewRefreshRunnable: Runnable? = null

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
        if (res.resultCode == RESULT_OK && uri != null) onVideoPicked(uri)
    }

    private val pickVideoFallbackLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) onVideoPicked(uri)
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
        if (granted) startExport() else toast("Storage permission required to save video")
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        bindViews()
        setupSpinners()
        initPlayer()
        setupListeners()
    }

    private fun bindViews() {
        btnPickVideo = findViewById(R.id.btnPickVideo)
        tvVideoInfo = findViewById(R.id.tvVideoInfo)
        previewSection = findViewById(R.id.previewSection)
        playerView = findViewById(R.id.playerView)
        tvCompareBadge = findViewById(R.id.tvCompareBadge)
        btnPreviewPlay = findViewById(R.id.btnPreviewPlay)
        btnCompare = findViewById(R.id.btnCompare)

        headerAdjust = findViewById(R.id.headerAdjust)
        arrowAdjust = findViewById(R.id.arrowAdjust)
        contentAdjust = findViewById(R.id.contentAdjust)
        btnResetAdjust = findViewById(R.id.btnResetAdjust)
        seekBrightness = findViewById(R.id.seekBrightness)
        tvBrightnessVal = findViewById(R.id.tvBrightnessVal)
        seekContrast = findViewById(R.id.seekContrast)
        tvContrastVal = findViewById(R.id.tvContrastVal)
        seekSaturation = findViewById(R.id.seekSaturation)
        tvSaturationVal = findViewById(R.id.tvSaturationVal)
        seekLightness = findViewById(R.id.seekLightness)
        tvLightnessVal = findViewById(R.id.tvLightnessVal)
        seekHue = findViewById(R.id.seekHue)
        tvHueVal = findViewById(R.id.tvHueVal)
        seekWarmth = findViewById(R.id.seekWarmth)
        tvWarmthVal = findViewById(R.id.tvWarmthVal)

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
        btnShareVideo = findViewById(R.id.btnShareVideo)
    }

    private fun setupSpinners() {
        spinnerTextColor.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, textColorNames)
        spinnerOverlayPos.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, posOptions)
    }

    private fun initPlayer() {
        val player = ExoPlayer.Builder(this).build()
        player.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                btnPreviewPlay.text = if (isPlaying) "Pause Preview" else "Preview Video"
                syncMusicPlayback(isPlaying)
            }
        })
        exoPlayer = player
        playerView.player = player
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

        btnPickVideo.setOnClickListener {
            try {
                val intent = Intent(Intent.ACTION_PICK, MediaStore.Video.Media.EXTERNAL_CONTENT_URI)
                intent.type = "video/*"
                pickVideoGalleryLauncher.launch(intent)
            } catch (_: Exception) {
                pickVideoFallbackLauncher.launch(arrayOf("video/*"))
            }
        }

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

        btnResetAdjust.setOnClickListener {
            seekBrightness.progress = 100
            seekContrast.progress = 100
            seekSaturation.progress = 100
            seekLightness.progress = 100
            seekHue.progress = 180
            seekWarmth.progress = 50
            schedulePreviewRefresh()
        }

        val onSeek = { onUpdate: (Int) -> Unit, refreshPreviewAfter: Boolean ->
            object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) { onUpdate(p) }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {
                    if (refreshPreviewAfter) schedulePreviewRefresh()
                }
            }
        }

        seekBrightness.setOnSeekBarChangeListener(onSeek({ p -> tvBrightnessVal.text = "Brightness: ${p - 100}" }, true))
        seekContrast.setOnSeekBarChangeListener(onSeek({ p -> tvContrastVal.text = "Contrast: ${p - 100}" }, true))
        seekSaturation.setOnSeekBarChangeListener(onSeek({ p -> tvSaturationVal.text = "Saturation: ${p - 100}" }, true))
        seekLightness.setOnSeekBarChangeListener(onSeek({ p -> tvLightnessVal.text = "Lightness / Exposure: ${p - 100}" }, true))
        seekHue.setOnSeekBarChangeListener(onSeek({ p -> tvHueVal.text = "Hue / Color Shift: ${p - 180}°" }, true))
        seekWarmth.setOnSeekBarChangeListener(onSeek({ p -> tvWarmthVal.text = "Warmth / Temperature: ${p - 50}" }, true))

        etOverlayText.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) { schedulePreviewRefresh() }
            override fun beforeTextChanged(s: CharSequence?, st: Int, c: Int, a: Int) {}
            override fun onTextChanged(s: CharSequence?, st: Int, b: Int, c: Int) {}
        })

        val itemSel = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(p: AdapterView<*>?, v: View?, pos: Int, id: Long) { schedulePreviewRefresh() }
            override fun onNothingSelected(p: AdapterView<*>?) {}
        }
        spinnerTextColor.onItemSelectedListener = itemSel
        spinnerOverlayPos.onItemSelectedListener = itemSel
        switchTextBg.setOnCheckedChangeListener { _, _ -> schedulePreviewRefresh() }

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
            schedulePreviewRefresh()
        }

        btnPickMusic.setOnClickListener { pickMusicLauncher.launch(arrayOf("audio/*")) }
        btnClearMusic.setOnClickListener {
            musicUri = null
            tvMusicName.text = "No music selected"
            releaseMusicPreview()
        }

        seekVideoVol.setOnSeekBarChangeListener(onSeek({ p ->
            tvVideoVolVal.text = "Original Video Volume: $p%"
            if (!isCompareBefore) exoPlayer?.volume = p / 100f
        }, false))
        seekMusicVol.setOnSeekBarChangeListener(onSeek({ p ->
            tvMusicVolVal.text = "Music Volume: $p%"
            val mv = p / 100f
            if (!isCompareBefore) musicPreviewPlayer?.setVolume(mv, mv)
        }, false))

        btnExport.setOnClickListener {
            if (selectedVideoUri == null) {
                toast("Please select a video first")
                return@setOnClickListener
            }
            if (videoDurationMs <= EXACT_CUT_MS) {
                toast("Video must be longer than 5.000 seconds!")
                return@setOnClickListener
            }
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
                ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED
            ) {
                storagePermLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                return@setOnClickListener
            }
            startExport()
        }

        btnCancelExport.setOnClickListener { cancelExport() }

        btnShareVideo.setOnClickListener {
            val uri = lastSavedUri ?: return@setOnClickListener
            val share = Intent(Intent.ACTION_SEND).apply {
                type = "video/mp4"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(Intent.createChooser(share, "Share Cut Video"))
        }
    }

    private fun onOverlayImagePicked(uri: Uri) {
        overlayImgUri = uri
        tvOverlayImgName.text = "Image: " + getDisplayName(uri)
        schedulePreviewRefresh()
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

        if (videoDurationMs <= EXACT_CUT_MS) {
            tvVideoInfo.text = "Too short (${formatMs(videoDurationMs)}). Must be > 5.000s!"
            previewSection.visibility = View.GONE
            return
        }

        val newDur = videoDurationMs - EXACT_CUT_MS
        tvVideoInfo.text = "Original: ${formatMs(videoDurationMs)} (${videoWidth}x${videoHeight})\n" +
            "Auto-Cut: Exact 5.000s Deleted -> Preview & Export: ${formatMs(newDur)}"

        isCompareBefore = false
        updateCompareUi()
        previewSection.visibility = View.VISIBLE
        tvResultInfo.visibility = View.GONE
        btnShareVideo.visibility = View.GONE
        refreshPreview(forceSeek = true)
    }

    private fun updateCompareUi() {
        if (isCompareBefore) {
            tvCompareBadge.text = "BEFORE (Original - No Edit)"
            tvCompareBadge.setTextColor(Color.parseColor("#F59E0B"))
            btnCompare.text = "Compare: After"
            exoPlayer?.volume = 1f
            musicPreviewPlayer?.pause()
        } else {
            tvCompareBadge.text = "AFTER (5s Cut + Edit)"
            tvCompareBadge.setTextColor(Color.parseColor("#22D3EE"))
            btnCompare.text = "Compare: Before"
            exoPlayer?.volume = seekVideoVol.progress / 100f
            if (exoPlayer?.isPlaying == true) syncMusicPlayback(true)
        }
    }

    private fun schedulePreviewRefresh() {
        if (selectedVideoUri == null || videoDurationMs <= EXACT_CUT_MS) return
        previewRefreshRunnable?.let { mainHandler.removeCallbacks(it) }
        val r = Runnable { refreshPreview(forceSeek = false) }
        previewRefreshRunnable = r
        mainHandler.postDelayed(r, 350)
    }

    private fun refreshPreview(forceSeek: Boolean) {
        val uri = selectedVideoUri ?: return
        val p = exoPlayer ?: return
        val pos = if (forceSeek) 0L else max(0L, p.currentPosition)
        val shouldPlay = if (forceSeek) false else p.isPlaying

        p.stop()
        p.clearMediaItems()
        p.setVideoEffects(if (isCompareBefore) emptyList() else buildVideoEffects())
        p.setMediaItem(buildClippedMediaItem(uri))
        p.seekTo(pos)
        p.prepare()
        p.volume = if (isCompareBefore) 1f else (seekVideoVol.progress / 100f)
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
            val v = seekMusicVol.progress / 100f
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
                val v = seekMusicVol.progress / 100f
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
        val br = (seekBrightness.progress - 100) / 150f
        if (br != 0f) videoEffects.add(Brightness(br.coerceIn(-0.8f, 0.8f)))

        val ct = (seekContrast.progress - 100) / 120f
        if (ct != 0f) videoEffects.add(Contrast(ct.coerceIn(-0.8f, 0.8f)))

        val sat = (seekSaturation.progress - 100).toFloat()
        val light = (seekLightness.progress - 100) * 0.6f
        val hue = (seekHue.progress - 180).toFloat()
        if (sat != 0f || light != 0f || hue != 0f) {
            videoEffects.add(
                HslAdjustment.Builder()
                    .adjustHue(hue)
                    .adjustSaturation(sat)
                    .adjustLightness(light)
                    .build()
            )
        }

        val warmth = (seekWarmth.progress - 50) / 140f
        if (warmth != 0f) {
            videoEffects.add(
                RgbAdjustment.Builder()
                    .setRedScale((1f + warmth).coerceIn(0.4f, 1.6f))
                    .setBlueScale((1f - warmth).coerceIn(0.4f, 1.6f))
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

    private fun startExport() {
        val uri = selectedVideoUri ?: return
        exoPlayer?.pause()
        syncMusicPlayback(false)

        setExportUi(true)
        tvProgress.text = "Preparing exact 5.000s cut & HD encoding..."
        progressBar.progress = 2

        val videoEffects = buildVideoEffects()
        val vidVol = seekVideoVol.progress / 100f
        val videoAudioProcs = if (vidVol < 0.99f) listOf<AudioProcessor>(VolumeAudioProcessor(vidVol)) else emptyList()

        val editedVideo = EditedMediaItem.Builder(buildClippedMediaItem(uri))
            .setEffects(Effects(videoAudioProcs, videoEffects))
            .build()

        val outFile = File(cacheDir, "cut5s_${System.currentTimeMillis()}.mp4")
        tempOutputFile = outFile

        val encoderFactory = DefaultEncoderFactory.Builder(this)
            .setRequestedVideoEncoderSettings(
                VideoEncoderSettings.Builder()
                    .setBitrate(videoBitrate)
                    .build()
            )
            .build()

        val transformer = Transformer.Builder(this)
            .setEncoderFactory(encoderFactory)
            .addListener(object : Transformer.Listener {
                override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                    stopProgressPolling()
                    saveToGalleryAndFinish(outFile)
                }

                override fun onError(composition: Composition, exportResult: ExportResult, exportException: ExportException) {
                    stopProgressPolling()
                    outFile.delete()
                    setExportUi(false)
                    toast("Export Error: ${exportException.message}")
                }
            })
            .build()

        activeTransformer = transformer

        val mUri = musicUri
        if (mUri != null) {
            val trimmedDur = max(1000L, videoDurationMs - EXACT_CUT_MS)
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
                            MediaItem.ClippingConfiguration.Builder()
                                .setEndPositionMs(rem)
                                .build()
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
                transformer.start(composition, outFile.absolutePath)
            } else {
                transformer.start(editedVideo, outFile.absolutePath)
            }
        } else {
            transformer.start(editedVideo, outFile.absolutePath)
        }

        startProgressPolling(transformer)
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
                    tvProgress.text = "Exporting HD Video... $pct%"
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
        tempOutputFile?.delete()
        setExportUi(false)
        toast("Export cancelled")
    }

    private fun saveToGalleryAndFinish(file: File) {
        var finalDur = 0L
        val ret = MediaMetadataRetriever()
        try {
            ret.setDataSource(file.absolutePath)
            finalDur = ret.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        } catch (_: Exception) {} finally {
            try { ret.release() } catch (_: Exception) {}
        }

        val outName = "VideoCutter_${System.currentTimeMillis()}.mp4"
        var savedUri: Uri? = null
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
                    savedUri = uri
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
                savedUri = Uri.fromFile(dest)
            }
        } catch (e: Exception) {
            setExportUi(false)
            toast("Save failed: ${e.message}")
            return
        } finally {
            file.delete()
        }

        lastSavedUri = savedUri
        setExportUi(false)
        progressBar.visibility = View.VISIBLE
        progressBar.progress = 100
        tvProgress.visibility = View.VISIBLE
        tvProgress.text = "100% Complete — Saved to Gallery (Movies/VideoCutter)"
        tvResultInfo.visibility = View.VISIBLE
        tvResultInfo.text = "Before: ${formatMs(videoDurationMs)} | Cut: 5.000s Deleted | Saved: ${formatMs(finalDur)}"
        btnShareVideo.visibility = if (savedUri != null) View.VISIBLE else View.GONE
        toast("Saved to Gallery -> Movies/VideoCutter!")
    }

    private fun setExportUi(running: Boolean) {
        btnExport.isEnabled = !running
        btnPickVideo.isEnabled = !running
        btnCancelExport.visibility = if (running) View.VISIBLE else View.GONE
        progressBar.visibility = if (running) View.VISIBLE else View.GONE
        tvProgress.visibility = if (running) View.VISIBLE else View.GONE
        if (running) {
            tvResultInfo.visibility = View.GONE
            btnShareVideo.visibility = View.GONE
        }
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
        exoPlayer?.release()
        exoPlayer = null
        releaseMusicPreview()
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
                val scaled = (sample * volume).roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                out.putShort(scaled)
            }
            out.flip()
        }
    }
}