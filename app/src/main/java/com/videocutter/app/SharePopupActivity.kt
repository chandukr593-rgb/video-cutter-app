package com.videocutter.app

import android.app.NotificationManager
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat

class SharePopupActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.setBackgroundDrawableResource(android.R.color.transparent)

        if (intent?.getBooleanExtra("show_ready_popup", false) == true) {
            val nid = intent.getIntExtra("notif_id", -1)
            if (nid >= 0) (getSystemService(NOTIFICATION_SERVICE) as NotificationManager).cancel(nid)
            showQualityDialog(intent)
            return
        }

        val sharedText = intent?.getStringExtra(Intent.EXTRA_TEXT) ?: ""
        val extracted = YouTubeHelper.extractUrl(sharedText)
        if (!extracted.contains("youtube.com") && !extracted.contains("youtu.be")) {
            Toast.makeText(this, "Valid YouTube link nahi mila", Toast.LENGTH_SHORT).show()
            finish(); return
        }

        val lockedUrl = YouTubeHelper.normalizeUrl(extracted)
        ContextCompat.startForegroundService(this, Intent(this, VideoTaskService::class.java).apply {
            action = VideoTaskService.ACTION_FETCH_QUALITIES
            putExtra("url", lockedUrl)
        })

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(this)) {
            AlertDialog.Builder(this)
                .setTitle("Auto Popup Permission")
                .setMessage("Qualities load hote hi YouTube ke upar auto popup dikhane ke liye 'Display over other apps' Allow karein (sirf 1 baar).")
                .setPositiveButton("Allow") { _, _ ->
                    startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
                    finish()
                }
                .setNegativeButton("Skip") { _, _ -> finish() }
                .setOnCancelListener { finish() }
                .show()
        } else {
            Toast.makeText(this, "Background me qualities load ho rahi hain...", Toast.LENGTH_SHORT).show()
            finish()
        }
    }

    private fun showQualityDialog(data: Intent) {
        val cleanUrl = data.getStringExtra("cleanUrl") ?: run { finish(); return }
        val lenStr = data.getStringExtra("lenStr") ?: ""
        val labels = data.getStringArrayExtra("labels") ?: run { finish(); return }
        val formatIds = data.getStringArrayExtra("formatIds") ?: emptyArray()
        val qualityPxs = data.getIntArrayExtra("qualityPxs") ?: IntArray(0)
        val preferredClient = data.getStringExtra("preferredClient")
        val ytTitle = data.getStringExtra("ytTitle") ?: ""
        val ytDesc = data.getStringExtra("ytDesc") ?: ""

        AlertDialog.Builder(this)
            .setTitle("Quality Choose • Length: $lenStr")
            .setItems(labels) { _, which ->
                val fId = formatIds.getOrNull(which) ?: ""
                val qPx = qualityPxs.getOrNull(which) ?: 1080
                ContextCompat.startForegroundService(this, Intent(this, VideoTaskService::class.java).apply {
                    action = VideoTaskService.ACTION_YOUTUBE
                    putExtra("url", cleanUrl)
                    putExtra("formatId", fId)
                    putExtra("qualityPx", qPx)
                    putExtra("preferredClient", preferredClient)
                    putExtra("ytTitle", ytTitle)
                    putExtra("ytDesc", ytDesc)
                })
                Toast.makeText(this, "Background mein download shuru ho gaya ($lenStr)!", Toast.LENGTH_SHORT).show()
                finish()
            }
            .setOnCancelListener { finish() }
            .setNegativeButton("Cancel") { _, _ -> finish() }
            .show()
    }
}