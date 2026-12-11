package rikka.shizuku

import android.content.ComponentName
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.Parcel
import android.os.RemoteException
import android.util.Log
import moe.shizuku.server.IShizukuApplication
import moe.shizuku.server.IShizukuService

object Shizuku {
    private var binder: IBinder? = null
    private var service: IShizukuService? = null

    private var serverUid = -1
    private var serverApiVersion = -1
    private var serverPatchVersion = -1
    private var serverContext: String? = null
    private var permissionGranted = false
    private var shouldShowRequestPermissionRationaleFlag = false
    private var preV11 = false
    private var binderReady = false

    fun interface OnBinderReceivedListener {
        fun onBinderReceived()
    }

    fun interface OnBinderDeadListener {
        fun onBinderDead()
    }

    fun interface OnRequestPermissionResultListener {
        fun onRequestPermissionResult(requestCode: Int, grantResult: Int)
    }

    private data class ListenerHolder<T>(
        val listener: T,
        val handler: Handler?
    )

    private val RECEIVED_LISTENERS = ArrayList<ListenerHolder<OnBinderReceivedListener>>()
    private val DEAD_LISTENERS = ArrayList<ListenerHolder<OnBinderDeadListener>>()
    private val PERMISSION_LISTENERS = ArrayList<ListenerHolder<OnRequestPermissionResultListener>>()
    private val MAIN_HANDLER = Handler(Looper.getMainLooper())

    private val SHIZUKU_APPLICATION: IShizukuApplication = object : IShizukuApplication.Stub() {
        override fun bindApplication(data: Bundle) {
            serverUid = data.getInt(ShizukuApiConstants.BIND_APPLICATION_SERVER_UID, -1)
            serverApiVersion = data.getInt(ShizukuApiConstants.BIND_APPLICATION_SERVER_VERSION, -1)
            serverPatchVersion = data.getInt(ShizukuApiConstants.BIND_APPLICATION_SERVER_PATCH_VERSION, -1)
            serverContext = data.getString(ShizukuApiConstants.BIND_APPLICATION_SERVER_SECONTEXT)
            permissionGranted = data.getBoolean(ShizukuApiConstants.BIND_APPLICATION_PERMISSION_GRANTED, false)
            shouldShowRequestPermissionRationaleFlag =
                data.getBoolean(ShizukuApiConstants.BIND_APPLICATION_SHOULD_SHOW_REQUEST_PERMISSION_RATIONALE, false)
            scheduleBinderReceivedListeners()
        }

        override fun dispatchRequestPermissionResult(requestCode: Int, data: Bundle) {
            val allowed = data.getBoolean(ShizukuApiConstants.REQUEST_PERMISSION_REPLY_ALLOWED, false)
            if (allowed) permissionGranted = true
            scheduleRequestPermissionResultListener(
                requestCode,
                if (allowed) PackageManager.PERMISSION_GRANTED else PackageManager.PERMISSION_DENIED
            )
        }

        override fun showPermissionConfirmation(
            requestUid: Int,
            requestPid: Int,
            requestPackageName: String,
            requestCode: Int
        ) {
            // non-app
        }
    }

    private val DEATH_RECIPIENT = IBinder.DeathRecipient {
        binderReady = false
        onBinderReceived(null, null)
    }

    @Throws(RemoteException::class)
    private fun attachApplicationV13(binder: IBinder, packageName: String?): Boolean {
        val args = Bundle().apply {
            putInt(ShizukuApiConstants.ATTACH_APPLICATION_API_VERSION, ShizukuApiConstants.SERVER_VERSION)
            putString(ShizukuApiConstants.ATTACH_APPLICATION_PACKAGE_NAME, packageName)
        }
        val data = Parcel.obtain()
        val reply = Parcel.obtain()
        return try {
            data.writeInterfaceToken("moe.shizuku.server.IShizukuService")
            data.writeStrongBinder(SHIZUKU_APPLICATION.asBinder())
            data.writeInt(1)
            args.writeToParcel(data, 0)
            val result = binder.transact(18, data, reply, 0)
            reply.readException()
            result
        } finally {
            reply.recycle()
            data.recycle()
        }
    }

    @Throws(RemoteException::class)
    private fun attachApplicationV11(binder: IBinder, packageName: String?): Boolean {
        val data = Parcel.obtain()
        val reply = Parcel.obtain()
        return try {
            data.writeInterfaceToken("moe.shizuku.server.IShizukuService")
            data.writeStrongBinder(SHIZUKU_APPLICATION.asBinder())
            data.writeString(packageName)
            val result = binder.transact(14, data, reply, 0)
            reply.readException()
            result
        } finally {
            reply.recycle()
            data.recycle()
        }
    }

    @JvmStatic
    fun onBinderReceived(newBinder: IBinder?, packageName: String?) {
        if (binder === newBinder) return
        if (newBinder == null) {
            binder = null
            service = null
            serverUid = -1
            serverApiVersion = -1
            serverPatchVersion = -1
            serverContext = null
            permissionGranted = false
            shouldShowRequestPermissionRationaleFlag = false
            preV11 = false
            binderReady = false
            scheduleBinderDeadListeners()
        } else {
            binder?.unlinkToDeath(DEATH_RECIPIENT, 0)
            binder = newBinder
            service = IShizukuService.Stub.asInterface(newBinder)
            try {
                newBinder.linkToDeath(DEATH_RECIPIENT, 0)
            } catch (_: Throwable) {
                Log.i("ShizukuApplication", "attachApplication")
            }
            try {
                if (!attachApplicationV13(newBinder, packageName) && !attachApplicationV11(newBinder, packageName)) {
                    preV11 = true
                }
                Log.i("ShizukuApplication", "attachApplication")
            } catch (e: Throwable) {
                Log.w("ShizukuApplication", Log.getStackTraceString(e))
            }
            if (preV11) {
                binderReady = true
                scheduleBinderReceivedListeners()
            }
        }
    }

    @JvmStatic
    @JvmOverloads
    fun addBinderReceivedListener(listener: OnBinderReceivedListener, handler: Handler? = null) {
        addBinderReceivedListener(listener, false, handler)
    }

    @JvmStatic
    @JvmOverloads
    fun addBinderReceivedListenerSticky(listener: OnBinderReceivedListener, handler: Handler? = null) {
        addBinderReceivedListener(listener, true, handler)
    }

    private fun addBinderReceivedListener(
        listener: OnBinderReceivedListener,
        sticky: Boolean,
        handler: Handler?
    ) {
        if (sticky && binderReady) {
            when {
                handler != null -> handler.post { listener.onBinderReceived() }
                Looper.myLooper() == Looper.getMainLooper() -> listener.onBinderReceived()
                else -> MAIN_HANDLER.post { listener.onBinderReceived() }
            }
        }
        synchronized(RECEIVED_LISTENERS) {
            RECEIVED_LISTENERS.add(ListenerHolder(listener, handler))
        }
    }

    @JvmStatic
    fun removeBinderReceivedListener(listener: OnBinderReceivedListener): Boolean {
        synchronized(RECEIVED_LISTENERS) {
            return RECEIVED_LISTENERS.removeAll { it.listener === listener }
        }
    }

    private fun scheduleBinderReceivedListeners() {
        synchronized(RECEIVED_LISTENERS) {
            for (holder in RECEIVED_LISTENERS) {
                if (holder.handler != null) {
                    holder.handler.post { holder.listener.onBinderReceived() }
                } else if (Looper.myLooper() == Looper.getMainLooper()) {
                    holder.listener.onBinderReceived()
                } else {
                    MAIN_HANDLER.post { holder.listener.onBinderReceived() }
                }
            }
        }
        binderReady = true
    }

    @JvmStatic
    @JvmOverloads
    fun addBinderDeadListener(listener: OnBinderDeadListener, handler: Handler? = null) {
        synchronized(RECEIVED_LISTENERS) {
            DEAD_LISTENERS.add(ListenerHolder(listener, handler))
        }
    }

    @JvmStatic
    fun removeBinderDeadListener(listener: OnBinderDeadListener): Boolean {
        synchronized(RECEIVED_LISTENERS) {
            return DEAD_LISTENERS.removeAll { it.listener === listener }
        }
    }

    private fun scheduleBinderDeadListeners() {
        synchronized(RECEIVED_LISTENERS) {
            for (holder in DEAD_LISTENERS) {
                if (holder.handler != null) {
                    holder.handler.post { holder.listener.onBinderDead() }
                } else if (Looper.myLooper() == Looper.getMainLooper()) {
                    holder.listener.onBinderDead()
                } else {
                    MAIN_HANDLER.post { holder.listener.onBinderDead() }
                }
            }
        }
    }

    @JvmStatic
    @JvmOverloads
    fun addRequestPermissionResultListener(
        listener: OnRequestPermissionResultListener,
        handler: Handler? = null
    ) {
        synchronized(RECEIVED_LISTENERS) {
            PERMISSION_LISTENERS.add(ListenerHolder(listener, handler))
        }
    }

    @JvmStatic
    fun removeRequestPermissionResultListener(listener: OnRequestPermissionResultListener): Boolean {
        synchronized(RECEIVED_LISTENERS) {
            return PERMISSION_LISTENERS.removeAll { it.listener === listener }
        }
    }

    private fun scheduleRequestPermissionResultListener(requestCode: Int, result: Int) {
        synchronized(RECEIVED_LISTENERS) {
            for (holder in PERMISSION_LISTENERS) {
                if (holder.handler != null) {
                    holder.handler.post { holder.listener.onRequestPermissionResult(requestCode, result) }
                } else if (Looper.myLooper() == Looper.getMainLooper()) {
                    holder.listener.onRequestPermissionResult(requestCode, result)
                } else {
                    MAIN_HANDLER.post { holder.listener.onRequestPermissionResult(requestCode, result) }
                }
            }
        }
    }

    @JvmStatic
    fun requireService(): IShizukuService =
        service ?: throw IllegalStateException("binder haven't been received")

    @JvmStatic
    fun getBinder(): IBinder? = binder

    @JvmStatic
    fun pingBinder(): Boolean = binder != null && binder!!.pingBinder()

    private fun rethrowAsRuntimeException(e: RemoteException): RuntimeException = RuntimeException(e)

    @JvmStatic
    fun transactRemote(data: Parcel, reply: Parcel?, flags: Int) {
        try {
            requireService().asBinder().transact(ShizukuApiConstants.BINDER_TRANSACTION_transact, data, reply, flags)
        } catch (e: RemoteException) {
            throw rethrowAsRuntimeException(e)
        }
    }

    /** Public so shell commands (SurfaceFlinger, CPU, SafeVolume) can spawn a remote process cleanly. */
    @JvmStatic
    fun newProcess(cmd: Array<String>, env: Array<String>?, dir: String?): ShizukuRemoteProcess {
        return try {
            ShizukuRemoteProcess(requireService().newProcess(cmd, env, dir))
        } catch (e: RemoteException) {
            throw rethrowAsRuntimeException(e)
        }
    }

    @JvmStatic
    fun getUid(): Int {
        if (serverUid != -1) return serverUid
        serverUid = try {
            requireService().uid
        } catch (e: RemoteException) {
            throw rethrowAsRuntimeException(e)
        } catch (_: SecurityException) {
            return -1
        }
        return serverUid
    }

    @JvmStatic
    fun getVersion(): Int {
        if (serverApiVersion != -1) return serverApiVersion
        serverApiVersion = try {
            requireService().version
        } catch (e: RemoteException) {
            throw rethrowAsRuntimeException(e)
        } catch (_: SecurityException) {
            return -1
        }
        return serverApiVersion
    }

    @JvmStatic
    fun isPreV11(): Boolean = preV11

    @JvmStatic
    fun getLatestServiceVersion(): Int = ShizukuApiConstants.SERVER_VERSION

    @JvmStatic
    fun getSELinuxContext(): String? {
        if (serverContext != null) return serverContext
        serverContext = try {
            requireService().seLinuxContext
        } catch (e: RemoteException) {
            throw rethrowAsRuntimeException(e)
        } catch (_: SecurityException) {
            return null
        }
        return serverContext
    }

    class UserServiceArgs(@JvmField val componentName: ComponentName) {
        var versionCode = 1
        var processName: String? = null
        @JvmField var tag: String? = null
        var debuggable = false
        var daemon = true
        var use32BitAppProcess = false

        fun daemon(daemon: Boolean) = apply { this.daemon = daemon }
        fun tag(tag: String) = apply { this.tag = tag }
        fun version(versionCode: Int) = apply { this.versionCode = versionCode }
        fun debuggable(debuggable: Boolean) = apply { this.debuggable = debuggable }
        fun processNameSuffix(processNameSuffix: String?) = apply { this.processName = processNameSuffix }

        fun forAdd(): Bundle = Bundle().apply {
            putParcelable(ShizukuApiConstants.USER_SERVICE_ARG_COMPONENT, componentName)
            putBoolean(ShizukuApiConstants.USER_SERVICE_ARG_DEBUGGABLE, debuggable)
            putInt(ShizukuApiConstants.USER_SERVICE_ARG_VERSION_CODE, versionCode)
            putBoolean(ShizukuApiConstants.USER_SERVICE_ARG_DAEMON, daemon)
            putBoolean(ShizukuApiConstants.USER_SERVICE_ARG_USE_32_BIT_APP_PROCESS, use32BitAppProcess)
            putString(
                ShizukuApiConstants.USER_SERVICE_ARG_PROCESS_NAME,
                requireNotNull(processName) { "process name suffix must not be null" }
            )
            tag?.let { putString(ShizukuApiConstants.USER_SERVICE_ARG_TAG, it) }
        }

        fun forRemove(remove: Boolean): Bundle = Bundle().apply {
            putParcelable(ShizukuApiConstants.USER_SERVICE_ARG_COMPONENT, componentName)
            tag?.let { putString(ShizukuApiConstants.USER_SERVICE_ARG_TAG, it) }
            putBoolean(ShizukuApiConstants.USER_SERVICE_ARG_REMOVE, remove)
        }
    }

    @JvmStatic
    fun bindUserService(args: UserServiceArgs, conn: ServiceConnection) {
        val connection = ShizukuServiceConnections.get(args)
        connection.addConnection(conn)
        try {
            requireService().addUserService(connection, args.forAdd())
        } catch (e: RemoteException) {
            throw rethrowAsRuntimeException(e)
        }
    }

    @JvmStatic
    fun peekUserService(args: UserServiceArgs, conn: ServiceConnection): Int {
        val connection = ShizukuServiceConnections.get(args)
        connection.addConnection(conn)
        val result = try {
            val bundle = args.forAdd().apply {
                putBoolean(ShizukuApiConstants.USER_SERVICE_ARG_NO_CREATE, true)
            }
            requireService().addUserService(connection, bundle)
        } catch (e: RemoteException) {
            throw rethrowAsRuntimeException(e)
        }
        val atLeast13 = !isPreV11() && getVersion() >= 13
        if (atLeast13) return result
        return if (result == 0) 0 else -1
    }

    @JvmStatic
    fun unbindUserService(args: UserServiceArgs, conn: ServiceConnection?, remove: Boolean) {
        if (remove) {
            try {
                requireService().removeUserService(null, args.forRemove(true))
            } catch (e: RemoteException) {
                throw rethrowAsRuntimeException(e)
            }
        } else {
            val connection = ShizukuServiceConnections.get(args)
            if (getVersion() >= 14 || (getVersion() == 13 && getServerPatchVersion() >= 4)) {
                try {
                    requireService().removeUserService(connection, args.forRemove(false))
                } catch (e: RemoteException) {
                    throw rethrowAsRuntimeException(e)
                }
            }
            connection.clearConnections()
            ShizukuServiceConnections.remove(connection)
        }
    }

    @JvmStatic
    fun checkRemotePermission(permission: String?): Int {
        if (serverUid == 0) return PackageManager.PERMISSION_GRANTED
        return try {
            requireService().checkPermission(permission)
        } catch (e: RemoteException) {
            throw rethrowAsRuntimeException(e)
        }
    }

    @JvmStatic
    fun requestPermission(requestCode: Int) {
        try {
            requireService().requestPermission(requestCode)
        } catch (e: RemoteException) {
            throw rethrowAsRuntimeException(e)
        }
    }

    @JvmStatic
    fun checkSelfPermission(): Int {
        if (permissionGranted) return PackageManager.PERMISSION_GRANTED
        permissionGranted = try {
            requireService().checkSelfPermission()
        } catch (e: RemoteException) {
            throw rethrowAsRuntimeException(e)
        }
        return if (permissionGranted) PackageManager.PERMISSION_GRANTED else PackageManager.PERMISSION_DENIED
    }

    @JvmStatic
    fun shouldShowRequestPermissionRationale(): Boolean {
        if (permissionGranted) return false
        if (shouldShowRequestPermissionRationaleFlag) return true
        shouldShowRequestPermissionRationaleFlag = try {
            requireService().shouldShowRequestPermissionRationale()
        } catch (e: RemoteException) {
            throw rethrowAsRuntimeException(e)
        }
        return shouldShowRequestPermissionRationaleFlag
    }

    @JvmStatic
    fun exit() {
        try {
            requireService().exit()
        } catch (e: RemoteException) {
            throw rethrowAsRuntimeException(e)
        }
    }

    @JvmStatic
    fun attachUserService(binder: IBinder, options: Bundle) {
        try {
            requireService().attachUserService(binder, options)
        } catch (e: RemoteException) {
            throw rethrowAsRuntimeException(e)
        }
    }

    @JvmStatic
    fun dispatchPermissionConfirmationResult(
        requestUid: Int,
        requestPid: Int,
        requestCode: Int,
        data: Bundle
    ) {
        try {
            requireService().dispatchPermissionConfirmationResult(requestUid, requestPid, requestCode, data)
        } catch (e: RemoteException) {
            throw rethrowAsRuntimeException(e)
        }
    }

    @JvmStatic
    fun getFlagsForUid(uid: Int, mask: Int): Int {
        return try {
            requireService().getFlagsForUid(uid, mask)
        } catch (e: RemoteException) {
            throw rethrowAsRuntimeException(e)
        }
    }

    @JvmStatic
    fun updateFlagsForUid(uid: Int, mask: Int, value: Int) {
        try {
            requireService().updateFlagsForUid(uid, mask, value)
        } catch (e: RemoteException) {
            throw rethrowAsRuntimeException(e)
        }
    }

    @JvmStatic
    fun getServerPatchVersion(): Int = serverPatchVersion
}
