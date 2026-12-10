package com.wakanakinme.aiservise.features

import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Handler
import android.os.Looper
import com.wakanakinme.aiservise.overlay.MenuHost
import com.wakanakinme.aiservise.ui.overlay.Icons
import com.wakanakinme.aiservise.ui.overlay.MenuKit

/** Torch tile on the Aksi page. */
class FlashlightFeature : Feature() {
    private var manager: CameraManager? = null
    private var callback: CameraManager.TorchCallback? = null

    override fun id(): String = "flashlight"
    override fun title(): String = "Senter"
    override fun description(): String = "Menyalakan atau mematikan lampu senter. Tidak butuh izin."
    override fun menuPage(): Int = PAGE_ACTIONS
    override fun menuOrder(): Int = 11

    override fun status(c: Context): Status {
        val cm = c.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
        return if (cm != null && findCamera(cm) != null) Status.ok("Siap")
        else Status.ok("Perangkat tidak punya lampu senter")
    }

    override fun menuTiles(host: MenuHost): List<MenuKit.Tile>? {
        val c = host.context()
        val mgr = c.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
        manager = mgr
        val cam = mgr?.let { findCamera(it) } ?: return null
        lateinit var tile: MenuKit.Tile
        tile = MenuKit.Tile(Icons.TORCH, "Senter", 13, true) {
            try {
                mgr.setTorchMode(cam, !tile.isActive())
            } catch (_: Throwable) {
                host.toast("Gagal mengubah senter")
            }
        }
        val cb = object : CameraManager.TorchCallback() {
            override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
                if (cam == cameraId) tile.setActive(enabled)
            }
        }
        callback = cb
        try {
            mgr.registerTorchCallback(cb, Handler(Looper.getMainLooper()))
        } catch (_: Throwable) {
        }
        return listOf(tile)
    }

    override fun onMenuClosed() {
        try {
            val m = manager
            val cb = callback
            if (m != null && cb != null) m.unregisterTorchCallback(cb)
        } catch (_: Throwable) {
        }
        callback = null
    }

    companion object {
        private fun findCamera(cm: CameraManager): String? {
            return try {
                var fallback: String? = null
                for (id in cm.cameraIdList) {
                    val ch = cm.getCameraCharacteristics(id)
                    val flash = ch.get(CameraCharacteristics.FLASH_INFO_AVAILABLE)
                    if (flash != true) continue
                    val facing = ch.get(CameraCharacteristics.LENS_FACING)
                    if (facing == CameraCharacteristics.LENS_FACING_BACK) return id
                    if (fallback == null) fallback = id
                }
                fallback
            } catch (_: Throwable) {
                null
            }
        }
    }
}
