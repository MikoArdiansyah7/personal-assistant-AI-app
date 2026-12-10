package rikka.shizuku

import java.util.Collections

internal object ShizukuServiceConnections {
    private val CACHE: MutableMap<String, ShizukuServiceConnection> = Collections.synchronizedMap(HashMap())

    @JvmStatic
    fun get(args: Shizuku.UserServiceArgs): ShizukuServiceConnection {
        val key = args.tag ?: args.componentName.className
        var connection = CACHE[key]
        if (connection == null) {
            connection = ShizukuServiceConnection(args)
            CACHE[key] = connection
        }
        return connection
    }

    @JvmStatic
    fun remove(connection: ShizukuServiceConnection) {
        val keys = ArrayList<String>()
        for ((key, value) in CACHE) {
            if (value === connection) keys.add(key)
        }
        for (key in keys) {
            CACHE.remove(key)
        }
    }
}
