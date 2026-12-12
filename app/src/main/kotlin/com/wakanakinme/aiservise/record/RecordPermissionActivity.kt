package com.wakanakinme.aiservise.record

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import com.wakanakinme.aiservise.data.Prefs

/**
 * Transparent screen that asks for the permissions a recording needs (microphone for any sound, storage on Android 8
 * and 9 when the default folder is used), then for Android's "start recording or casting" consent, and starts the
 * recorder service while keeping a foreground service binding until projection + VirtualDisplay are ready.
 */
class RecordPermissionActivity : ComponentActivity() {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var finishedAlready = false
    private var serviceBound = false

    private val serviceConn = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) = Unit
        override fun onServiceDisconnected(name: ComponentName?) {
            serviceBound = false
        }
    }

    private val finishTask = Runnable {
        if (!finishedAlready && !isFinishing && !isDestroyed) {
            finishedAlready = true
            unbindRecorder()
            finish()
        }
    }

    private val permsLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { results ->
            val audioDenied = results[Manifest.permission.RECORD_AUDIO] == false
            val storageDenied = results[Manifest.permission.WRITE_EXTERNAL_STORAGE] == false
            if (storageDenied) {
                Toast.makeText(
                    this,
                    "Izin penyimpanan ditolak. Izinkan, atau pilih folder lewat Pengaturan perekam layar.",
                    Toast.LENGTH_LONG
                ).show()
                finish()
                return@registerForActivityResult
            }
            if (audioDenied) {
                Toast.makeText(this, "Izin mikrofon ditolak, merekam tanpa suara", Toast.LENGTH_LONG).show()
            }
            askCapture()
        }

    private val captureLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
            val data = res.data
            if (res.resultCode == RESULT_OK && data != null) {
                RecorderService.setStartupCallback(finishTask)
                mainHandler.postDelayed(finishTask, 7000L)
                RecorderService.start(this, res.resultCode, data)
                try {
                    serviceBound = bindService(
                        Intent(this, RecorderService::class.java),
                        serviceConn,
                        Context.BIND_AUTO_CREATE
                    )
                } catch (_: Throwable) {
                    serviceBound = false
                }
            } else {
                Toast.makeText(this, "Perekaman dibatalkan", Toast.LENGTH_SHORT).show()
                finish()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(
            View(this).apply {
                alpha = 0f
            },
            ViewGroup.LayoutParams(1, 1)
        )
        if (savedInstanceState != null) return
        if (RecorderService.running) {
            finish()
            return
        }
        val cfg = RecorderConfig.fromPrefs(Prefs.get(this))
        Thread({
            try {
                EncoderProbe.probe(cfg.codec)
                EncoderProbe.probe(RecorderMath.CODEC_H264)
            } catch (_: Throwable) {
            }
        }, "wk-rec-warm").start()

        val need = ArrayList<String>()
        if (cfg.audioOn &&
            checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED
        ) {
            need.add(Manifest.permission.RECORD_AUDIO)
        }
        val needStorage = Build.VERSION.SDK_INT < 29 && cfg.folderUri.isEmpty() &&
            checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED
        if (needStorage) need.add(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        if (need.isEmpty()) askCapture() else permsLauncher.launch(need.toTypedArray())
    }

    override fun onDestroy() {
        mainHandler.removeCallbacks(finishTask)
        RecorderService.clearStartupCallback(finishTask)
        unbindRecorder()
        super.onDestroy()
    }

    private fun unbindRecorder() {
        if (!serviceBound) return
        serviceBound = false
        try {
            unbindService(serviceConn)
        } catch (_: Throwable) {
        }
    }

    private fun askCapture() {
        try {
            val m = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            captureLauncher.launch(m.createScreenCaptureIntent())
        } catch (_: Throwable) {
            Toast.makeText(this, "Tidak bisa membuka izin perekaman layar", Toast.LENGTH_LONG).show()
            finish()
        }
    }
}
