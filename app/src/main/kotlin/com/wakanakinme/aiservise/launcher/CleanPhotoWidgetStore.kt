package com.wakanakinme.aiservise.launcher

import android.content.Context
import com.wakanakinme.aiservise.data.Prefs
import org.json.JSONArray
import org.json.JSONObject

const val CLEAN_PHOTO_WIDGET_PREFIX = "photo_clean:"
const val CLEAN_PHOTO_MAX_INSTANCES = 12

fun isCleanPhotoWidgetId(id: String): Boolean =
    id == "photo_clean" || id.startsWith(CLEAN_PHOTO_WIDGET_PREFIX)

fun cleanPhotoSlotKey(widgetId: String): String =
    when {
        widgetId == "photo_clean" -> "default"
        widgetId.startsWith(CLEAN_PHOTO_WIDGET_PREFIX) ->
            widgetId.removePrefix(CLEAN_PHOTO_WIDGET_PREFIX).trim().ifEmpty { "default" }
        else -> "default"
    }

fun cleanPhotoDisplayLabel(widgetId: String): String {
    if (widgetId == "photo_clean") return "Foto Bersih"
    val suffix = widgetId.removePrefix(CLEAN_PHOTO_WIDGET_PREFIX).trim()
    return if (suffix.isNotEmpty()) "Foto Bersih #$suffix" else "Foto Bersih"
}

/**
 * Configuration for one independent Clean Photo Widget instance.
 * Users can place multiple instances simultaneously on Home and/or DeX,
 * each with its own photo, manual crop, grid size, and Crop/Utuh display mode.
 */
data class CleanPhotoWidgetItem(
    val id: String,
    /** 0 = 4×4, 1 = 4×6 (tinggi), 2 = 6×4 (lebar), 3 = 2×2 (mini), 4 = Penuh */
    val aspect: Int = 0,
    /** 0 = Crop Penuh (isi petak), 1 = Utuh (tampilkan semua foto) */
    val scaleMode: Int = 0,
) {
    val slotKey: String get() = cleanPhotoSlotKey(id)
    val label: String get() = cleanPhotoDisplayLabel(id)
}

object CleanPhotoWidgetStore {
    fun load(ctx: Context): List<CleanPhotoWidgetItem> {
        val prefs = Prefs.get(ctx)
        val raw = prefs.launcherCleanPhotoItemsJson()
        if (raw.isNotBlank()) {
            val parsed = parseJson(raw)
            if (parsed.isNotEmpty()) return parsed
        }
        // One-time seamless migration from single legacy clean photo toggle
        if (prefs.launcherWidgetPhotoClean()) {
            val migrated = listOf(
                CleanPhotoWidgetItem(
                    id = "photo_clean",
                    aspect = prefs.launcherCleanPhotoAspect(),
                    scaleMode = prefs.launcherCleanPhotoScaleMode(),
                ),
            )
            save(ctx, migrated)
            return migrated
        }
        return emptyList()
    }

    fun save(ctx: Context, items: List<CleanPhotoWidgetItem>) {
        val prefs = Prefs.get(ctx)
        val arr = JSONArray()
        items.distinctBy { it.id }.take(CLEAN_PHOTO_MAX_INSTANCES).forEach { item ->
            arr.put(
                JSONObject()
                    .put("id", item.id)
                    .put("aspect", item.aspect.coerceIn(0, 4))
                    .put("scaleMode", item.scaleMode.coerceIn(0, 1)),
            )
        }
        prefs.setLauncherCleanPhotoItemsJson(arr.toString())
        prefs.setLauncherWidgetPhotoClean(items.isNotEmpty())
        items.firstOrNull()?.let { first ->
            prefs.setLauncherCleanPhotoAspect(first.aspect.coerceIn(0, 4))
            prefs.setLauncherCleanPhotoScaleMode(first.scaleMode.coerceIn(0, 1))
        }
    }

    fun nextNewId(existing: List<CleanPhotoWidgetItem>): String {
        val usedNumbers = existing.mapNotNull { item ->
            when {
                item.id == "photo_clean" -> 1
                item.id.startsWith(CLEAN_PHOTO_WIDGET_PREFIX) ->
                    item.id.removePrefix(CLEAN_PHOTO_WIDGET_PREFIX).toIntOrNull()
                else -> null
            }
        }.toSet()
        var n = 1
        while (n in usedNumbers) n++
        return if (n == 1 && existing.none { it.id == "photo_clean" }) {
            "photo_clean"
        } else {
            "$CLEAN_PHOTO_WIDGET_PREFIX$n"
        }
    }

    private fun parseJson(raw: String): List<CleanPhotoWidgetItem> {
        return try {
            val arr = JSONArray(raw)
            val out = ArrayList<CleanPhotoWidgetItem>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id").trim()
                if (id.isEmpty() || !isCleanPhotoWidgetId(id)) continue
                out.add(
                    CleanPhotoWidgetItem(
                        id = id,
                        aspect = obj.optInt("aspect", 0).coerceIn(0, 4),
                        scaleMode = obj.optInt("scaleMode", 0).coerceIn(0, 1),
                    ),
                )
            }
            out.distinctBy { it.id }.take(CLEAN_PHOTO_MAX_INSTANCES)
        } catch (_: Throwable) {
            emptyList()
        }
    }
}
