package rikka.shizuku

import android.os.RemoteException

object ShizukuSystemProperties {
    @Throws(RemoteException::class)
    @JvmStatic
    fun get(key: String): String? = Shizuku.requireService().getSystemProperty(key, null)

    @Throws(RemoteException::class)
    @JvmStatic
    fun get(key: String, def: String?): String? = Shizuku.requireService().getSystemProperty(key, def)

    @Throws(RemoteException::class)
    @JvmStatic
    fun getInt(key: String, def: Int): Int =
        Integer.decode(Shizuku.requireService().getSystemProperty(key, def.toString()))

    @Throws(RemoteException::class)
    @JvmStatic
    fun getLong(key: String, def: Long): Long =
        java.lang.Long.decode(Shizuku.requireService().getSystemProperty(key, def.toString()))

    @Throws(RemoteException::class)
    @JvmStatic
    fun getBoolean(key: String, def: Boolean): Boolean =
        java.lang.Boolean.parseBoolean(Shizuku.requireService().getSystemProperty(key, def.toString()))

    @Throws(RemoteException::class)
    @JvmStatic
    fun set(key: String, value: String?) {
        Shizuku.requireService().setSystemProperty(key, value)
    }
}
