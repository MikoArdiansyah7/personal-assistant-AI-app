package com.wakanakinme.aiservise.shizuku

import android.content.Context
import android.content.pm.PackageManager
import com.wakanakinme.aiservise.core.Dbg
import com.wakanakinme.aiservise.data.Prefs
import rikka.shizuku.Shizuku
import java.io.File
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.TimeUnit

/** Shizuku, ADB Root, and su Root connection state and permission handling. */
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

    @Volatile
    private var suProbed = false

    @Volatile
    private var suAvailable = false

    @Volatile
    private var suProbing = false

    private val KNOWN_PACKAGES = arrayOf(
        MANAGER_PACKAGE,
        "moe.shizuku.privileged.api.next",
        "com.shizuku.next",
    )

    private val SU_PATHS = arrayOf(
        "/system/bin/su",
        "/system/xbin/su",
        "/sbin/su",
        "/vendor/bin/su",
        "/debug_ramdisk/su",
        "/data/adb/ksu/bin/su",
        "/data/adb/ap/bin/su",
    )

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

    private fun findManagerPackage(c: Context): String? {
        for (pkg in KNOWN_PACKAGES) {
            try {
                c.packageManager.getPackageInfo(pkg, 0)
                return pkg
            } catch (_: Throwable) {
            }
        }
        return null
    }

    @JvmStatic
    fun hasSuBinary(): Boolean {
        for (p in SU_PATHS) {
            try {
                if (File(p).exists()) return true
            } catch (_: Throwable) {
            }
        }
        return false
    }

    @JvmStatic
    fun isSuRootAvailable(): Boolean = suAvailable

    @JvmStatic
    fun isSuProbed(): Boolean = suProbed

    @JvmStatic
    fun probeRootAsync(c: Context? = null, force: Boolean = false) {
        if (suProbing || (suProbed && !force)) return
        if (c != null && !Prefs.get(c).rootEnabled()) {
            suAvailable = false
            suProbed = true
            fire()
            return
        }
        suProbing = true
        Thread({
            var ok = false
            var p: Process? = null
            try {
                p = ProcessBuilder("su", "-c", "id").redirectErrorStream(true).start()
                val done = p.waitFor(2500, TimeUnit.MILLISECONDS)
                if (done && p.exitValue() == 0) {
                    val out = p.inputStream.bufferedReader().readText()
                    ok = out.contains("uid=0")
                } else {
                    p.destroyForcibly()
                }
            } catch (_: Throwable) {
                ok = false
            } finally {
                try {
                    p?.destroy()
                } catch (_: Throwable) {
                }
            }
            suAvailable = ok
            suProbed = true
            suProbing = false
            Dbg.d("root", "su root=$ok")
            fire()
        }, "wk-su-probe").apply {
            isDaemon = true
            start()
        }
    }

    @JvmStatic
    fun hasShellAccess(c: Context): Boolean {
        if (state(c) == READY) return true
        return Prefs.get(c).rootEnabled() && suAvailable
    }

    @JvmStatic
    fun isRootActive(c: Context): Boolean {
        if (state(c) == READY) {
            return try {
                Shizuku.getUid() == 0
            } catch (_: Throwable) {
                false
            }
        }
        return Prefs.get(c).rootEnabled() && suAvailable
    }

    @JvmStatic
    fun installed(c: Context): Boolean = findManagerPackage(c) != null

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
        READY -> "Terhubung · ${mode()}"
        else -> if (Prefs.get(c).rootEnabled() && suAvailable) {
            "Terhubung · Root (su uid 0)"
        } else {
            when (st) {
                NOT_INSTALLED -> "Shizuku belum terpasang"
                NOT_RUNNING -> "Shizuku belum berjalan"
                OUTDATED -> "Versi Shizuku terlalu lama, perbarui dulu"
                NO_PERMISSION -> "Shizuku berjalan, izin untuk aplikasi ini belum diberikan"
                else -> "Shizuku belum terhubung"
            }
        }
    }

    @JvmStatic
    fun mode(): String = try {
        val uid = Shizuku.getUid()
        val m = when (uid) {
            0 -> "ADB / Root (uid 0)"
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
        val pkg = findManagerPackage(c) ?: MANAGER_PACKAGE
        val i = c.packageManager.getLaunchIntentForPackage(pkg)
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
