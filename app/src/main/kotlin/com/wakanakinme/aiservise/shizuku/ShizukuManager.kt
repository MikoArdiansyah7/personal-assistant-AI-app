package com.wakanakinme.aiservise.shizuku

import android.content.Context
import android.content.pm.PackageManager
import com.wakanakinme.aiservise.core.Dbg
import rikka.shizuku.Shizuku
import java.util.concurrent.CopyOnWriteArrayList

/** Shizuku connection state and permission handling. */
object ShizukuManager {
    const val NOT_INSTALLED = 0
    const val NOT_RUNNING = 1
    const val OUTDATED = 2
    const val NO_PERMISSION = 3
    const val READY = 4
    const val MANAGER_PACKAGE = "moe.shizuku.privileged.api"
    private const val REQUEST_CODE = 7021

    fun interface Listener {
        fun onShizukuChanged()
    }

    private val LISTENERS = CopyOnWriteArrayList<Listener>()
    @Volatile
    private var inited = false

    @JvmStatic
    @Synchronized
    fun init() {
        if (inited) return
        inited = true
        Shizuku.addBinderReceivedListenerSticky(object : Shizuku.OnBinderReceivedListener {
            override fun onBinderReceived() {
                Dbg.d("shizuku", "binder diterima")
                fire()
            }
        })
        Shizuku.addBinderDeadListener(object : Shizuku.OnBinderDeadListener {
            override fun onBinderDead() {
                Dbg.d("shizuku", "binder terputus")
                fire()
            }
        })
        Shizuku.addRequestPermissionResultListener(object : Shizuku.OnRequestPermissionResultListener {
            override fun onRequestPermissionResult(requestCode: Int, grantResult: Int) {
                Dbg.d("shizuku", "hasil izin: $grantResult")
                fire()
            }
        })
    }

    @JvmStatic
    fun addListener(l: Listener) {
        LISTENERS.addIfAbsent(l)
    }

    @JvmStatic
    fun removeListener(l: Listener) {
        LISTENERS.remove(l)
    }

    private fun fire() {
        for (l in LISTENERS) l.onShizukuChanged()
    }

    @JvmStatic
    fun installed(c: Context): Boolean = try {
        c.packageManager.getPackageInfo(MANAGER_PACKAGE, 0)
        true
    } catch (_: Throwable) {
        false
    }

    @JvmStatic
    fun state(c: Context): Int = try {
        if (!Shizuku.pingBinder()) {
            if (installed(c)) NOT_RUNNING else NOT_INSTALLED
        } else if (Shizuku.isPreV11()) {
            OUTDATED
        } else if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
            READY
        } else {
            NO_PERMISSION
        }
    } catch (_: Throwable) {
        NOT_RUNNING
    }

    @JvmStatic
    fun describe(c: Context, st: Int): String = when (st) {
        NOT_INSTALLED -> "Shizuku belum terpasang"
        NOT_RUNNING -> "Shizuku belum berjalan"
        OUTDATED -> "Versi Shizuku terlalu lama, perbarui dulu"
        NO_PERMISSION -> "Shizuku berjalan, izin untuk aplikasi ini belum diberikan"
        else -> "Terhubung · ${mode()}"
    }

    @JvmStatic
    fun mode(): String = try {
        val uid = Shizuku.getUid()
        val m = when (uid) {
            0 -> "root"
            2000 -> "ADB (shell)"
            else -> "uid $uid"
        }
        "$m · API ${Shizuku.getVersion()}"
    } catch (_: Throwable) {
        "?"
    }

    @JvmStatic
    fun requestPermission(): Boolean = try {
        if (!Shizuku.pingBinder() || Shizuku.isPreV11()) {
            false
        } else if (Shizuku.shouldShowRequestPermissionRationale()) {
            false
        } else {
            Shizuku.requestPermission(REQUEST_CODE)
            true
        }
    } catch (t: Throwable) {
        Dbg.d("shizuku", "requestPermission gagal: $t")
        false
    }

    @JvmStatic
    fun openManager(c: Context): Boolean = try {
        val i = c.packageManager.getLaunchIntentForPackage(MANAGER_PACKAGE)
        if (i == null) {
            false
        } else {
            i.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            c.startActivity(i)
            true
        }
    } catch (_: Throwable) {
        false
    }
}
