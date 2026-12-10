package rikka.sui

import android.os.IBinder
import android.os.Parcel
import rikka.shizuku.Shizuku
import rikka.shizuku.SystemServiceHelper

object Sui {
    private const val BRIDGE_TRANSACTION_CODE = ('_'.code shl 24) or ('S'.code shl 16) or ('U'.code shl 8) or 'I'.code
    private const val BRIDGE_SERVICE_DESCRIPTOR = "android.app.IActivityManager"
    private const val BRIDGE_SERVICE_NAME = "activity"
    private const val BRIDGE_ACTION_GET_BINDER = 2

    private var isSuiFlag = false

    private fun requestBinder(): IBinder? {
        val binder = SystemServiceHelper.getSystemService(BRIDGE_SERVICE_NAME) ?: return null
        val data = Parcel.obtain()
        val reply = Parcel.obtain()
        try {
            data.writeInterfaceToken(BRIDGE_SERVICE_DESCRIPTOR)
            data.writeInt(BRIDGE_ACTION_GET_BINDER)
            binder.transact(BRIDGE_TRANSACTION_CODE, data, reply, 0)
            reply.readException()
            val received = reply.readStrongBinder()
            if (received != null) return received
        } catch (e: Throwable) {
            e.printStackTrace()
        } finally {
            data.recycle()
            reply.recycle()
        }
        return null
    }

    @JvmStatic
    fun isSui(): Boolean = isSuiFlag

    @JvmStatic
    fun init(packageName: String): Boolean {
        val binder = requestBinder()
        if (binder != null) {
            Shizuku.onBinderReceived(binder, packageName)
            isSuiFlag = true
            return true
        }
        isSuiFlag = false
        return false
    }
}
