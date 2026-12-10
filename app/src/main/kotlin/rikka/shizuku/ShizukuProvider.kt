package rikka.shizuku

import android.content.BroadcastReceiver
import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ProviderInfo
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import android.util.Log
import androidx.core.content.ContextCompat
import moe.shizuku.api.BinderContainer
import rikka.sui.Sui

class ShizukuProvider : ContentProvider() {

    override fun attachInfo(context: Context, info: ProviderInfo) {
        super.attachInfo(context, info)
        if (info.multiprocess) throw IllegalStateException("android:multiprocess must be false")
        if (!info.exported) throw IllegalStateException("android:exported must be true")
        isProviderProcess = true
    }

    override fun onCreate(): Boolean {
        val ctx = context ?: return false
        if (enableSuiInitialization && !Sui.isSui()) {
            val result = Sui.init(ctx.packageName)
            Log.d(TAG, "Initialize Sui: $result")
        }
        return true
    }

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle? {
        if (Sui.isSui()) {
            Log.w(TAG, "Provider called when Sui is available. Are you using Shizuku and Sui at the same time?")
            return Bundle()
        }
        if (extras == null) return null
        extras.classLoader = BinderContainer::class.java.classLoader
        val reply = Bundle()
        when (method) {
            METHOD_SEND_BINDER -> handleSendBinder(extras)
            METHOD_GET_BINDER -> if (!handleGetBinder(reply)) return null
        }
        return reply
    }

    private fun handleSendBinder(extras: Bundle) {
        if (Shizuku.pingBinder()) {
            Log.d(TAG, "sendBinder is called when already a living binder")
            return
        }
        @Suppress("DEPRECATION")
        val container = extras.getParcelable<BinderContainer>(EXTRA_BINDER)
        val b = container?.binder
        val ctx = context
        if (container != null && b != null && ctx != null) {
            Log.d(TAG, "binder received")
            Shizuku.onBinderReceived(b, ctx.packageName)
            if (enableMultiProcess) {
                Log.d(TAG, "broadcast binder")
                val intent = Intent(ACTION_BINDER_RECEIVED)
                    .putExtra(EXTRA_BINDER, container)
                    .setPackage(ctx.packageName)
                ctx.sendBroadcast(intent)
            }
        }
    }

    private fun handleGetBinder(reply: Bundle): Boolean {
        val binder = Shizuku.getBinder()
        if (binder == null || !binder.pingBinder()) return false
        reply.putParcelable(EXTRA_BINDER, BinderContainer(binder))
        return true
    }

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?
    ): Cursor? = null

    override fun getType(uri: Uri): String? = null

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?
    ): Int = 0

    companion object {
        private const val TAG = "ShizukuProvider"
        const val METHOD_SEND_BINDER = "sendBinder"
        const val METHOD_GET_BINDER = "getBinder"
        const val ACTION_BINDER_RECEIVED = "moe.shizuku.api.action.BINDER_RECEIVED"
        private const val EXTRA_BINDER = "moe.shizuku.privileged.api.intent.extra.BINDER"
        const val PERMISSION = "moe.shizuku.manager.permission.API_V23"
        const val MANAGER_APPLICATION_ID = "moe.shizuku.privileged.api"

        private var enableMultiProcess = false
        private var isProviderProcess = false
        private var enableSuiInitialization = true

        @JvmStatic
        fun setIsProviderProcess(isProviderProcess: Boolean) {
            this.isProviderProcess = isProviderProcess
        }

        @JvmStatic
        fun enableMultiProcessSupport(isProviderProcess: Boolean) {
            Log.d(
                TAG,
                "Enable built-in multi-process support (from ${if (isProviderProcess) "provider process" else "non-provider process"})"
            )
            this.isProviderProcess = isProviderProcess
            enableMultiProcess = true
        }

        @JvmStatic
        fun disableAutomaticSuiInitialization() {
            enableSuiInitialization = false
        }

        @JvmStatic
        fun requestBinderForNonProviderProcess(context: Context) {
            if (isProviderProcess) return
            Log.d(TAG, "request binder in non-provider process")
            val receiver = object : BroadcastReceiver() {
                override fun onReceive(ctx: Context, intent: Intent) {
                    @Suppress("DEPRECATION")
                    val container = intent.getParcelableExtra<BinderContainer>(EXTRA_BINDER)
                    val b = container?.binder
                    if (b != null) {
                        Log.i(TAG, "binder received from broadcast")
                        Shizuku.onBinderReceived(b, ctx.packageName)
                    }
                }
            }
            ContextCompat.registerReceiver(
                context,
                receiver,
                IntentFilter(ACTION_BINDER_RECEIVED),
                ContextCompat.RECEIVER_NOT_EXPORTED
            )

            val reply = try {
                context.contentResolver.call(
                    Uri.parse("content://${context.packageName}.shizuku"),
                    METHOD_GET_BINDER,
                    null,
                    Bundle()
                )
            } catch (_: Throwable) {
                null
            }
            if (reply != null) {
                reply.classLoader = BinderContainer::class.java.classLoader
                @Suppress("DEPRECATION")
                val container = reply.getParcelable<BinderContainer>(EXTRA_BINDER)
                val b = container?.binder
                if (b != null) {
                    Log.i(TAG, "Binder received from other process")
                    Shizuku.onBinderReceived(b, context.packageName)
                }
            }
        }
    }
}
