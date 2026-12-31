package com.videocutter.app

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import java.util.concurrent.Executors

class SharePopupActivity : AppCompatActivity() {

    private val executor = Executors.newSingleThreadExecutor()
    private var loadingDialog: AlertDialog? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.setBackgroundDrawableResource(android.R.color.transparent)

        val sharedText = intent?.getStringExtra(Intent.EXTRA_TEXT) ?: ""
        val extracted = YouTubeHelper.extractUrl(sharedText)
        if (!extracted.contains("youtube.com") && !extracted.contains("youtu.be")) {
            Toast.makeText(this, "Valid YouTube link nahi mila", Toast.LENGTH_SHORT).show()
            finish(); return
        }

        // Lock this exact video URL immediately so scrolling next Reel never mixes it!
        val lockedUrl = YouTubeHelper.normalizeUrl(extracted)
        showLoadingPopup()

        executor.execute {
            val meta = YouTubeHelper.fetchMetadata(this, lockedUrl)
            runOnUiThread {
                loadingDialog?.dismiss()
                if (isFinishing || isDestroyed) return@runOnUiThread
                val lenStr = YouTubeHelper.formatDurationSec(meta.durationSec)
                val labels = meta.options.map { it.label }.toTypedArray()

                AlertDialog.Builder(this)
                    .setTitle("Quality Choose • Length: $lenStr")
                    .setItems(labels) { _, which ->
                        val chosen = meta.options[which]
                        ContextCompat.startForegroundService(this, Intent(this, VideoTaskService::class.java).apply {
                            action = VideoTaskService.ACTION_YOUTUBE
                            putExtra("url", meta.cleanUrl)
                            putExtra("formatId", chosen.formatId)
                            putExtra("qualityPx", chosen.qualityPx)
                            putExtra("preferredClient", meta.usedClient)
                            putExtra("ytTitle", meta.title)
                            putExtra("ytDesc", meta.desc)
                        })
                        Toast.makeText(this, "Background mein download shuru ho gaya ($lenStr)!", Toast.LENGTH_SHORT).show()
                        finish()
                    }
                    .setOnCancelListener { finish() }
                    .setNegativeButton("Cancel") { _, _ -> finish() }
                    .show()
            }
        }
    }

    private fun showLoadingPopup() {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL; setPadding(48, 36, 48, 36)
        }
        val bar = ProgressBar(this)
        val tv = TextView(this).apply {
            text = "Loading Video Qualities..."; setTextColor(Color.parseColor("#22D3EE")); textSize = 14f; setPadding(0, 20, 0, 0)
        }
        box.addView(bar); box.addView(tv)
        loadingDialog = AlertDialog.Builder(this).setView(box).setCancelable(true).setOnCancelListener { finish() }.show()
    }

    override fun onDestroy() {
        super.onDestroy(); loadingDialog?.dismiss(); executor.shutdownNow()
    }
}
