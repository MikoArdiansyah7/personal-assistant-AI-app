package rikka.shizuku

import android.content.ComponentName
import android.content.ServiceConnection
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.RemoteException
import moe.shizuku.server.IShizukuServiceConnection

internal class ShizukuServiceConnection(args: Shizuku.UserServiceArgs) : IShizukuServiceConnection.Stub() {
    private val connections: MutableSet<ServiceConnection> = HashSet()
    private val componentName: ComponentName = args.componentName
    private var binder: IBinder? = null
    private var dead = false

    fun addConnection(conn: ServiceConnection?) {
        if (conn != null) connections.add(conn)
    }

    fun removeConnection(conn: ServiceConnection?) {
        if (conn != null) connections.remove(conn)
    }

    fun clearConnections() {
        connections.clear()
    }

    override fun connected(binder: IBinder?) {
        MAIN_HANDLER.post {
            for (conn in connections) {
                conn.onServiceConnected(componentName, binder)
            }
        }
        this.binder = binder
        try {
            this.binder?.linkToDeath({ died() }, 0)
        } catch (_: RemoteException) {
        }
    }

    override fun died() {
        binder = null
        if (dead) return
        dead = true
        MAIN_HANDLER.post {
            for (conn in connections) {
                conn.onServiceDisconnected(componentName)
            }
            connections.clear()
            ShizukuServiceConnections.remove(this@ShizukuServiceConnection)
        }
    }

    companion object {
        private val MAIN_HANDLER = Handler(Looper.getMainLooper())
    }
}
