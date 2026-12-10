package rikka.shizuku

import android.os.IBinder
import android.os.Parcel
import android.os.ParcelFileDescriptor
import android.os.Parcelable
import android.os.RemoteException
import android.util.ArraySet
import android.util.Log
import moe.shizuku.server.IRemoteProcess
import java.io.InputStream
import java.io.OutputStream
import java.util.Collections
import java.util.concurrent.TimeUnit

class ShizukuRemoteProcess : Process, Parcelable {
    private var remote: IRemoteProcess?
    private var os: OutputStream? = null
    private var `is`: InputStream? = null

    internal constructor(remote: IRemoteProcess) {
        this.remote = remote
        try {
            remote.asBinder().linkToDeath(
                IBinder.DeathRecipient {
                    this@ShizukuRemoteProcess.remote = null
                    Log.v(TAG, "remote process is dead")
                    CACHE.remove(this@ShizukuRemoteProcess)
                },
                0
            )
        } catch (e: RemoteException) {
            Log.e(TAG, "linkToDeath", e)
        }
        CACHE.add(this)
    }

    private constructor(`in`: Parcel) {
        remote = IRemoteProcess.Stub.asInterface(`in`.readStrongBinder())
    }

    override fun getOutputStream(): OutputStream {
        if (os == null) {
            try {
                os = ParcelFileDescriptor.AutoCloseOutputStream(remote!!.outputStream)
            } catch (e: RemoteException) {
                throw RuntimeException(e)
            }
        }
        return os!!
    }

    override fun getInputStream(): InputStream {
        if (`is` == null) {
            try {
                `is` = ParcelFileDescriptor.AutoCloseInputStream(remote!!.inputStream)
            } catch (e: RemoteException) {
                throw RuntimeException(e)
            }
        }
        return `is`!!
    }

    override fun getErrorStream(): InputStream {
        return try {
            ParcelFileDescriptor.AutoCloseInputStream(remote!!.errorStream)
        } catch (e: RemoteException) {
            throw RuntimeException(e)
        }
    }

    @Throws(InterruptedException::class)
    override fun waitFor(): Int {
        return try {
            remote!!.waitFor()
        } catch (e: RemoteException) {
            throw RuntimeException(e)
        }
    }

    override fun exitValue(): Int {
        return try {
            remote!!.exitValue()
        } catch (e: RemoteException) {
            throw RuntimeException(e)
        }
    }

    override fun destroy() {
        try {
            remote!!.destroy()
        } catch (e: RemoteException) {
            throw RuntimeException(e)
        }
    }

    fun alive(): Boolean {
        return try {
            remote!!.alive()
        } catch (e: RemoteException) {
            throw RuntimeException(e)
        }
    }

    @Throws(InterruptedException::class)
    fun waitForTimeout(timeout: Long, unit: TimeUnit): Boolean {
        return try {
            remote!!.waitForTimeout(timeout, unit.toString())
        } catch (e: RemoteException) {
            throw RuntimeException(e)
        }
    }

    fun asBinder(): IBinder = remote!!.asBinder()

    override fun describeContents(): Int = 0

    override fun writeToParcel(dest: Parcel, flags: Int) {
        dest.writeStrongBinder(remote!!.asBinder())
    }

    companion object {
        private val CACHE: MutableSet<ShizukuRemoteProcess> = Collections.synchronizedSet(ArraySet())
        private const val TAG = "ShizukuRemoteProcess"

        @JvmField
        val CREATOR: Parcelable.Creator<ShizukuRemoteProcess> = object : Parcelable.Creator<ShizukuRemoteProcess> {
            override fun createFromParcel(`in`: Parcel): ShizukuRemoteProcess = ShizukuRemoteProcess(`in`)
            override fun newArray(size: Int): Array<ShizukuRemoteProcess?> = arrayOfNulls(size)
        }
    }
}
