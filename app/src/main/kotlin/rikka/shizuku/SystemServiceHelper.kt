package rikka.shizuku

import android.annotation.SuppressLint
import android.os.IBinder
import android.os.Parcel
import android.text.TextUtils
import android.util.Log
import java.lang.reflect.Field
import java.lang.reflect.InvocationTargetException
import java.lang.reflect.Method

@SuppressLint("PrivateApi")
object SystemServiceHelper {
    private val SYSTEM_SERVICE_CACHE: MutableMap<String, IBinder?> = HashMap()
    private val TRANSACT_CODE_CACHE: MutableMap<String, Int> = HashMap()
    private var getService: Method? = null

    init {
        try {
            val sm = Class.forName("android.os.ServiceManager")
            getService = sm.getMethod("getService", String::class.java)
        } catch (e: ClassNotFoundException) {
            Log.w("SystemServiceHelper", Log.getStackTraceString(e))
        } catch (e: NoSuchMethodException) {
            Log.w("SystemServiceHelper", Log.getStackTraceString(e))
        }
    }

    @JvmStatic
    fun getSystemService(name: String): IBinder? {
        var binder = SYSTEM_SERVICE_CACHE[name]
        if (binder == null) {
            try {
                binder = getService?.invoke(null, name) as? IBinder
            } catch (e: IllegalAccessException) {
                Log.w("SystemServiceHelper", Log.getStackTraceString(e))
            } catch (e: InvocationTargetException) {
                Log.w("SystemServiceHelper", Log.getStackTraceString(e))
            }
            SYSTEM_SERVICE_CACHE[name] = binder
        }
        return binder
    }

    @Deprecated("Use ShizukuBinderWrapper instead")
    @JvmStatic
    fun getTransactionCode(className: String, methodName: String): Int? {
        val fieldName = "TRANSACTION_$methodName"
        val key = "$className.$fieldName"

        val cached = TRANSACT_CODE_CACHE[key]
        if (cached != null) return cached

        try {
            val cls = Class.forName(className)
            var declaredField: Field? = null
            try {
                declaredField = cls.getDeclaredField(fieldName)
            } catch (_: NoSuchFieldException) {
                for (f in cls.declaredFields) {
                    if (f.type != Int::class.javaPrimitiveType) continue
                    val n = f.name
                    if (n.startsWith("${fieldName}_") && TextUtils.isDigitsOnly(n.substring(fieldName.length + 1))) {
                        declaredField = f
                        break
                    }
                }
            }
            if (declaredField == null) return null
            declaredField.isAccessible = true
            val value = declaredField.getInt(cls)
            TRANSACT_CODE_CACHE[key] = value
            return value
        } catch (e: ClassNotFoundException) {
            e.printStackTrace()
        } catch (e: IllegalAccessException) {
            e.printStackTrace()
        }
        return null
    }

    @Deprecated("Use ShizukuBinderWrapper instead")
    @JvmStatic
    fun obtainParcel(serviceName: String, interfaceName: String, methodName: String): Parcel {
        return obtainParcel(serviceName, interfaceName, "$interfaceName\$Stub", methodName)
    }

    @Deprecated("Use ShizukuBinderWrapper instead")
    @JvmStatic
    fun obtainParcel(serviceName: String, interfaceName: String, className: String, methodName: String): Parcel {
        throw UnsupportedOperationException(
            "Direct use of Shizuku#transactRemote is no longer supported, please use ShizukuBinderWrapper"
        )
    }
}
