package com.wakanakinme.aiservise.features

import android.content.Context
import android.content.Intent
import com.wakanakinme.aiservise.data.Prefs
import com.wakanakinme.aiservise.overlay.MenuHost
import com.wakanakinme.aiservise.record.RecordPermissionActivity
import com.wakanakinme.aiservise.record.RecorderService
import com.wakanakinme.aiservise.record.RecorderText
import com.wakanakinme.aiservise.ui.overlay.Icons
import com.wakanakinme.aiservise.ui.overlay.MenuKit

/** Screen recorder: a Rekam tile on the Layar page, and full settings in the app. */
class RecorderFeature : Feature() {
    private var sync: Runnable? = null

    override fun id(): String = "recorder"
    override fun title(): String = "Perekam layar"
    override fun description(): String =
        "Merekam layar ke video MP4, dengan suara internal dan/atau mikrofon. Ukuran, bit rate, pengodean, frame rate, audio, file baru otomatis dan lokasi simpan diatur di Pengaturan perekam layar. Mulai dan berhenti lewat tombol Rekam di menu bola (halaman Layar) atau dari dashboard; Android menanyakan izin merekam layar setiap kali mulai. Suara internal butuh Android 10 ke atas; di Android 8 dan 9 yang bisa direkam hanya mikrofon."

    override fun menuPage(): Int = PAGE_SCREEN
    override fun menuOrder(): Int = 33

    override fun status(c: Context): Status = if (RecorderService.running) {
        Status.ok("Sedang merekam")
    } else {
        Status.ok("Siap · ${RecorderText.line(Prefs.get(c))}")
    }

    override fun menuTiles(host: MenuHost): List<MenuKit.Tile> {
        val c = host.context()
        lateinit var tile: MenuKit.Tile
        tile = MenuKit.Tile(Icons.REC, "Rekam", 4, true) {
            if (RecorderService.running) {
                RecorderService.stop(c)
                host.toast("Perekaman dihentikan, file disimpan")
                return@Tile
            }
            val i = Intent(c, RecordPermissionActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            host.launch(i)
        }
        tile.setActive(RecorderService.running)
        val listener = Runnable { tile.setActive(RecorderService.running) }
        sync = listener
        RecorderService.addListener(listener)
        return listOf(tile)
    }

    override fun onMenuClosed() {
        sync?.let { RecorderService.removeListener(it) }
        sync = null
    }
}
