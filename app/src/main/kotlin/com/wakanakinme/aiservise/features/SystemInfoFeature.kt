package com.wakanakinme.aiservise.features

import android.content.Context
import android.view.View
import com.wakanakinme.aiservise.overlay.InfoPanelView
import com.wakanakinme.aiservise.overlay.MenuHost

/** The Info page of the menu: RAM, CPU, power in watts, battery temperature and the RAM cleaner. */
class SystemInfoFeature : Feature() {
    override fun id(): String = "sysinfo"
    override fun title(): String = "Info sistem dan RAM"
    override fun description(): String =
        "Halaman Info di menu bola: pemakaian RAM, CPU (butuh Shizuku atau Root), daya dalam Watt (+ saat mengisi, − saat dipakai), suhu baterai, dan tombol Bersihkan RAM. Hanya mengukur saat halaman Info dibuka, jadi tidak membebani HP."

    override fun menuPage(): Int = PAGE_INFO
    override fun menuOrder(): Int = 10

    override fun status(c: Context): Status =
        Status.ok("Siap · diperbarui hanya saat halaman Info dibuka")

    override fun menuRows(host: MenuHost): View = InfoPanelView(host)
}
