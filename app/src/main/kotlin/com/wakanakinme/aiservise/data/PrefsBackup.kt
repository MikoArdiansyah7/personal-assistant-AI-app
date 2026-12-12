package com.wakanakinme.aiservise.data

import android.content.Context
import com.wakanakinme.aiservise.core.Diag
import org.json.JSONArray
import org.json.JSONObject

/**
 * Version-tolerant JSON backup & restore for user settings.
 *
 * Backups exported from older APK versions remain directly readable by newer APK
 * versions: existing keys restore cleanly, obsolete keys are harmlessly skipped,
 * and brand-new keys introduced in future updates retain their safe defaults.
 */
object PrefsBackup {
    private const val FORMAT_ID = "wakana_prefs_v1"
    private const val SCHEMA_VERSION = 1

    /**
     * Transient or UID-scoped keys that must not overwrite a fresh install:
     * - last_seen_version: lets newly updated APKs still display their changelog once
     * - rec_last_report: diagnostic text blob
     * - rec_folder_uri / rec_folder_label: SAF tree URI grants bound to the previous app UID
     */
    private val EXCLUDED_KEYS = setOf(
        "last_seen_version",
        "rec_last_report",
        "rec_folder_uri",
        "rec_folder_label",
    )

    private val METADATA_KEYS = setOf(
        "format",
        "schema",
        "appVersion",
        "versionCode",
        "exportedAt",
    )

    data class ExportResult(
        val json: String,
        val count: Int,
    )

    data class ImportResult(
        val success: Boolean,
        val restoredCount: Int,
        val sourceVersion: String?,
        val message: String,
    )

    fun exportJson(context: Context): ExportResult {
        val prefs = Prefs.get(context)
        val snapshot = prefs.rawPrefs().all
        val entriesObj = JSONObject()
        var count = 0

        for (key in snapshot.keys.sorted()) {
            if (key in EXCLUDED_KEYS) continue
            val value = snapshot[key] ?: continue
            val item = when (value) {
                is Boolean -> JSONObject().put("t", "b").put("v", value)
                is Int -> JSONObject().put("t", "i").put("v", value)
                is Float -> {
                    val d = value.toDouble()
                    if (!d.isFinite()) continue
                    JSONObject().put("t", "f").put("v", d)
                }
                is Long -> JSONObject().put("t", "l").put("v", value)
                is String -> JSONObject().put("t", "s").put("v", value)
                is Set<*> -> {
                    val arr = JSONArray()
                    for (elem in value) {
                        if (elem is String) arr.put(elem)
                    }
                    JSONObject().put("t", "ss").put("v", arr)
                }
                else -> null
            } ?: continue
            entriesObj.put(key, item)
            count++
        }

        val root = JSONObject()
            .put("format", FORMAT_ID)
            .put("schema", SCHEMA_VERSION)
            .put("appVersion", Diag.versionName(context))
            .put("versionCode", Diag.versionCode(context))
            .put("exportedAt", System.currentTimeMillis())
            .put("entries", entriesObj)

        return ExportResult(json = root.toString(2), count = count)
    }

    fun importJson(context: Context, rawJson: String): ImportResult {
        val root = try {
            JSONObject(rawJson.trim())
        } catch (_: Throwable) {
            return ImportResult(
                success = false,
                restoredCount = 0,
                sourceVersion = null,
                message = "File bukan JSON yang valid",
            )
        }

        val format = root.optString("format", "")
        if (format.isNotEmpty() && !format.startsWith("wakana_prefs")) {
            return ImportResult(
                success = false,
                restoredCount = 0,
                sourceVersion = null,
                message = "Format file cadangan tidak dikenali",
            )
        }

        val sourceVersion = root.optString("appVersion", "").takeIf { it.isNotBlank() }
        val entries = root.optJSONObject("entries") ?: root

        val editor = Prefs.get(context).rawPrefs().edit()
        var count = 0

        val keys = entries.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            if (key in EXCLUDED_KEYS || key in METADATA_KEYS) continue
            val raw = entries.opt(key) ?: continue
            if (raw === JSONObject.NULL) continue

            val applied = if (raw is JSONObject && raw.has("t") && raw.has("v")) {
                applyTypedEntry(editor, key, raw.optString("t"), raw.opt("v"))
            } else {
                applyUntypedEntry(editor, key, raw)
            }
            if (applied) count++
        }

        if (count == 0) {
            return ImportResult(
                success = false,
                restoredCount = 0,
                sourceVersion = sourceVersion,
                message = "Tidak ada pengaturan valid di dalam file JSON",
            )
        }

        editor.commit()
        val verNote = if (sourceVersion != null) " (dari v$sourceVersion)" else ""
        return ImportResult(
            success = true,
            restoredCount = count,
            sourceVersion = sourceVersion,
            message = "$count pengaturan dipulihkan$verNote",
        )
    }

    private fun applyTypedEntry(
        editor: android.content.SharedPreferences.Editor,
        key: String,
        type: String,
        value: Any?,
    ): Boolean {
        if (value == null || value === JSONObject.NULL) return false
        return when (type) {
            "b" -> {
                val b = when (value) {
                    is Boolean -> value
                    is String -> value.toBooleanStrictOrNull() ?: return false
                    else -> return false
                }
                editor.putBoolean(key, b)
                true
            }
            "i" -> {
                val i = (value as? Number)?.toInt()
                    ?: (value as? String)?.toIntOrNull()
                    ?: return false
                editor.putInt(key, i)
                true
            }
            "f" -> {
                val f = (value as? Number)?.toFloat()
                    ?: (value as? String)?.toFloatOrNull()
                    ?: return false
                if (!f.isFinite()) return false
                editor.putFloat(key, f)
                true
            }
            "l" -> {
                val l = (value as? Number)?.toLong()
                    ?: (value as? String)?.toLongOrNull()
                    ?: return false
                editor.putLong(key, l)
                true
            }
            "s" -> {
                editor.putString(key, value.toString())
                true
            }
            "ss" -> {
                val arr = value as? JSONArray ?: return false
                val set = LinkedHashSet<String>()
                for (idx in 0 until arr.length()) {
                    set.add(arr.optString(idx))
                }
                editor.putStringSet(key, set)
                true
            }
            else -> applyUntypedEntry(editor, key, value)
        }
    }

    private fun applyUntypedEntry(
        editor: android.content.SharedPreferences.Editor,
        key: String,
        value: Any,
    ): Boolean = when (value) {
        is Boolean -> {
            editor.putBoolean(key, value)
            true
        }
        is Int -> {
            editor.putInt(key, value)
            true
        }
        is Long -> {
            if (value in Int.MIN_VALUE..Int.MAX_VALUE) {
                editor.putInt(key, value.toInt())
            } else {
                editor.putLong(key, value)
            }
            true
        }
        is Double -> {
            editor.putFloat(key, value.toFloat())
            true
        }
        is String -> {
            editor.putString(key, value)
            true
        }
        is JSONArray -> {
            val set = LinkedHashSet<String>()
            for (idx in 0 until value.length()) {
                set.add(value.optString(idx))
            }
            editor.putStringSet(key, set)
            true
        }
        else -> false
    }
}
