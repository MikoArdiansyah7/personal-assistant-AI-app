package com.wakanakinme.aiservise.launcher

import android.content.Context
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import com.wakanakinme.aiservise.data.Prefs
import com.wakanakinme.aiservise.pro.FreeformWindowLauncher
import com.wakanakinme.aiservise.pro.FreeformWindowLauncher.AppOrientation
import com.wakanakinme.aiservise.pro.FreeformWindowLauncher.BoundsSpec
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Multi-window Workspace presets for Mode DeX (Horizontal Desktop).
 *
 * Lets the user save combinations of 1..5 apps along with their exact tiled or custom
 * floating window positions, then launch all of them cleanly in one tap without
 * covering the DeX bottom taskbar.
 */
object DesktopWorkspaceStore {
    const val MAX_PRESETS = 12
    const val MAX_APPS_PER_PRESET = 5

    const val LAYOUT_SPLIT = 0      // Kiri–Kanan (50/50, 1+2, 2x2)
    const val LAYOUT_FOCUS = 1      // Fokus 65/35 (utama kiri, pendamping kanan)
    const val LAYOUT_CASCADE = 2    // Tumpuk Rapi (floating pop-up bertingkat)
    const val LAYOUT_CUSTOM = 3     // Kustom (slider X, Y, Lebar, Tinggi per jendela)

    val LAYOUT_LABELS = listOf("Kiri–Kanan", "Fokus", "Tumpuk", "Kustom")

    data class WindowNormRect(
        val leftF: Float,
        val topF: Float,
        val widthF: Float,
        val heightF: Float,
    )

    data class WorkspaceSlot(
        val packageName: String,
        val activityName: String = "",
        val label: String = "",
        val leftF: Float = 0.02f,
        val topF: Float = 0.02f,
        val widthF: Float = 0.48f,
        val heightF: Float = 0.94f,
    )

    data class WorkspacePreset(
        val id: String = UUID.randomUUID().toString().take(8),
        val name: String,
        val layout: Int = LAYOUT_SPLIT,
        val slots: List<WorkspaceSlot>,
        val pinnedDesktop: Boolean = false,
        val pinnedTaskbar: Boolean = false,
    )

    fun load(ctx: Context): List<WorkspacePreset> {
        val raw = Prefs.get(ctx).desktopWorkspacesJson()
        if (raw.isBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            val out = ArrayList<WorkspacePreset>(min(arr.length(), MAX_PRESETS))
            for (i in 0 until min(arr.length(), MAX_PRESETS)) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id").ifBlank { UUID.randomUUID().toString().take(8) }
                val name = obj.optString("name").trim().ifBlank { "Workspace ${i + 1}" }
                val layout = obj.optInt("layout", LAYOUT_SPLIT).coerceIn(0, LAYOUT_CUSTOM)
                val slotsArr = obj.optJSONArray("slots") ?: JSONArray()
                val slots = ArrayList<WorkspaceSlot>(min(slotsArr.length(), MAX_APPS_PER_PRESET))
                for (j in 0 until min(slotsArr.length(), MAX_APPS_PER_PRESET)) {
                    val s = slotsArr.optJSONObject(j) ?: continue
                    val pkg = s.optString("pkg").trim()
                    if (pkg.isEmpty()) continue
                    slots.add(
                        WorkspaceSlot(
                            packageName = pkg,
                            activityName = s.optString("act"),
                            label = s.optString("lbl"),
                            leftF = s.optDouble("lx", 0.02).toFloat().coerceIn(0f, 0.85f),
                            topF = s.optDouble("ty", 0.02).toFloat().coerceIn(0f, 0.85f),
                            widthF = s.optDouble("wf", 0.48).toFloat().coerceIn(0.18f, 1f),
                            heightF = s.optDouble("hf", 0.94).toFloat().coerceIn(0.20f, 1f),
                        ),
                    )
                }
                if (slots.isNotEmpty()) {
                    out.add(
                        WorkspacePreset(
                            id = id,
                            name = name,
                            layout = layout,
                            slots = slots,
                            pinnedDesktop = obj.optBoolean("pinDesk", false),
                            pinnedTaskbar = obj.optBoolean("pinBar", false),
                        ),
                    )
                }
            }
            out
        } catch (_: Throwable) {
            emptyList()
        }
    }

    fun saveAll(ctx: Context, presets: List<WorkspacePreset>) {
        val arr = JSONArray()
        for (p in presets.take(MAX_PRESETS)) {
            if (p.slots.isEmpty()) continue
            val obj = JSONObject().apply {
                put("id", p.id)
                put("name", p.name.trim().take(24).ifBlank { "Workspace" })
                put("layout", p.layout.coerceIn(0, LAYOUT_CUSTOM))
                put("pinDesk", p.pinnedDesktop)
                put("pinBar", p.pinnedTaskbar)
                val slotsArr = JSONArray()
                for (s in p.slots.take(MAX_APPS_PER_PRESET)) {
                    slotsArr.put(
                        JSONObject().apply {
                            put("pkg", s.packageName)
                            put("act", s.activityName)
                            put("lbl", s.label)
                            put("lx", s.leftF.coerceIn(0f, 0.85f).toDouble())
                            put("ty", s.topF.coerceIn(0f, 0.85f).toDouble())
                            put("wf", s.widthF.coerceIn(0.18f, 1f).toDouble())
                            put("hf", s.heightF.coerceIn(0.20f, 1f).toDouble())
                        },
                    )
                }
                put("slots", slotsArr)
            }
            arr.put(obj)
        }
        Prefs.get(ctx).setDesktopWorkspacesJson(arr.toString())
    }

    fun upsert(ctx: Context, preset: WorkspacePreset): List<WorkspacePreset> {
        val current = load(ctx).toMutableList()
        val idx = current.indexOfFirst { it.id == preset.id }
        if (idx >= 0) {
            current[idx] = preset
        } else {
            current.add(0, preset)
        }
        val trimmed = current.take(MAX_PRESETS)
        saveAll(ctx, trimmed)
        return trimmed
    }

    fun delete(ctx: Context, id: String): List<WorkspacePreset> {
        val next = load(ctx).filterNot { it.id == id }
        saveAll(ctx, next)
        return next
    }

    /**
     * Computes clean normalized rectangles (0f..1f inside the safe desktop area above the taskbar)
     * for both the live preview canvas and actual Freeform window launches.
     */
    fun computeNormRects(
        layout: Int,
        slots: List<WorkspaceSlot>,
    ): List<WindowNormRect> {
        val count = slots.size
        if (count <= 0) return emptyList()
        val gap = 0.015f

        if (layout == LAYOUT_CUSTOM) {
            return slots.map { s ->
                val wf = s.widthF.coerceIn(0.20f, 1f)
                val hf = s.heightF.coerceIn(0.24f, 1f)
                val lx = s.leftF.coerceIn(0f, 1f - wf)
                val ty = s.topF.coerceIn(0f, 1f - hf)
                WindowNormRect(lx, ty, wf, hf)
            }
        }

        if (count == 1) {
            return listOf(WindowNormRect(0.06f, 0.04f, 0.88f, 0.92f))
        }

        return when (layout) {
            LAYOUT_FOCUS -> {
                // Primary large window on the left (62%), companion windows stacked on the right (36.5%)
                val leftW = 0.62f
                val rightX = leftW + gap
                val rightW = 1f - rightX
                val out = ArrayList<WindowNormRect>(count)
                out.add(WindowNormRect(0f, 0f, leftW, 1f))
                val sideCount = count - 1
                val cellH = (1f - gap * (sideCount - 1)) / sideCount
                for (i in 0 until sideCount) {
                    out.add(WindowNormRect(rightX, i * (cellH + gap), rightW, cellH))
                }
                out
            }

            LAYOUT_CASCADE -> {
                // Staggered floating pop-up cards for quick overlapping multitasking
                val wf = when (count) {
                    2 -> 0.56f
                    3 -> 0.52f
                    else -> 0.48f
                }
                val hf = when (count) {
                    2 -> 0.78f
                    3 -> 0.72f
                    else -> 0.66f
                }
                val stepX = if (count > 1) (1f - wf) / (count - 1) else 0f
                val stepY = if (count > 1) (1f - hf) / (count - 1) else 0f
                List(count) { i ->
                    WindowNormRect(
                        leftF = (i * stepX).coerceIn(0f, 1f - wf),
                        topF = (i * stepY).coerceIn(0f, 1f - hf),
                        widthF = wf,
                        heightF = hf,
                    )
                }
            }

            else -> {
                // LAYOUT_SPLIT: 2 = 50/50, 3 = 3 balanced columns or 1+2, 4 = 2x2 grid, 5 = 3 top + 2 bottom
                when (count) {
                    2 -> {
                        val w = (1f - gap) / 2f
                        listOf(
                            WindowNormRect(0f, 0f, w, 1f),
                            WindowNormRect(w + gap, 0f, w, 1f),
                        )
                    }

                    3 -> {
                        val w = (1f - gap * 2) / 3f
                        listOf(
                            WindowNormRect(0f, 0f, w, 1f),
                            WindowNormRect(w + gap, 0f, w, 1f),
                            WindowNormRect((w + gap) * 2, 0f, w, 1f),
                        )
                    }

                    4 -> {
                        val w = (1f - gap) / 2f
                        val h = (1f - gap) / 2f
                        listOf(
                            WindowNormRect(0f, 0f, w, h),
                            WindowNormRect(w + gap, 0f, w, h),
                            WindowNormRect(0f, h + gap, w, h),
                            WindowNormRect(w + gap, h + gap, w, h),
                        )
                    }

                    else -> {
                        val h = (1f - gap) / 2f
                        val wTop = (1f - gap * 2) / 3f
                        val wBot = (1f - gap) / 2f
                        listOf(
                            WindowNormRect(0f, 0f, wTop, h),
                            WindowNormRect(wTop + gap, 0f, wTop, h),
                            WindowNormRect((wTop + gap) * 2, 0f, wTop, h),
                            WindowNormRect(0f, h + gap, wBot, h),
                            WindowNormRect(wBot + gap, h + gap, wBot, h),
                        )
                    }
                }
            }
        }
    }

    /**
     * Converts a normalized rect into actual screen pixel BoundsSpec keeping the bottom DeX taskbar
     * and top status bar area unobstructed.
     */
    fun toBoundsSpec(
        ctx: Context,
        norm: WindowNormRect,
    ): BoundsSpec {
        val (screenW, screenH) = FreeformWindowLauncher.readScreenSizePx(ctx)
        val density = ctx.resources.displayMetrics.density.coerceAtLeast(1f)
        val padX = (10f * density).roundToInt()
        val padTop = (28f * density).roundToInt()
        // Reserve space for the floating DeX taskbar (56dp + 14dp margin)
        val padBottom = (72f * density).roundToInt()
        val areaW = max(240, screenW - padX * 2)
        val areaH = max(200, screenH - padTop - padBottom)

        val minW = min(areaW, (FreeformWindowLauncher.MIN_CUSTOM_WIDTH_DP * density).roundToInt())
        val minH = min(areaH, (120f * density).roundToInt())

        val w = (areaW * norm.widthF).roundToInt().coerceIn(minW, areaW)
        val h = (areaH * norm.heightF).roundToInt().coerceIn(minH, areaH)
        val left = (padX + areaW * norm.leftF).roundToInt().coerceIn(padX, max(padX, padX + areaW - w))
        val top = (padTop + areaH * norm.topF).roundToInt().coerceIn(padTop, max(padTop, padTop + areaH - h))

        val orient = if (w >= h || Prefs.get(ctx).freeformForceAllHorizontal()) {
            AppOrientation.LANDSCAPE
        } else {
            AppOrientation.PORTRAIT
        }

        return BoundsSpec(
            rect = Rect(left, top, left + w, top + h),
            screenWidthPx = screenW,
            screenHeightPx = screenH,
            widthDp = (w / density).roundToInt(),
            heightDp = (h / density).roundToInt(),
            orientation = orient,
        )
    }

    /**
     * Launches every app in the preset into its exact saved Freeform position with staggered timing
     * so Android's WindowManager places each window reliably without dropping launches.
     */
    fun launchPreset(
        ctx: Context,
        preset: WorkspacePreset,
        appLookup: Map<String, LauncherAppEntry> = emptyMap(),
        staggerMs: Long = 240L,
        onComplete: ((launched: Int, total: Int) -> Unit)? = null,
    ) {
        val slots = preset.slots.take(MAX_APPS_PER_PRESET)
        if (slots.isEmpty()) {
            onComplete?.invoke(0, 0)
            return
        }
        val norms = computeNormRects(preset.layout, slots)
        val main = Handler(Looper.getMainLooper())
        var okCount = 0
        slots.forEachIndexed { idx, slot ->
            val fire = Runnable {
                val entry = appLookup[slot.packageName]
                val pkg = entry?.packageName ?: slot.packageName
                val act = entry?.activityName?.ifBlank { slot.activityName } ?: slot.activityName
                val label = entry?.label?.ifBlank { slot.label.ifBlank { pkg } } ?: slot.label.ifBlank { pkg }
                val spec = toBoundsSpec(ctx, norms[idx])
                val res = FreeformWindowLauncher.launchInFreeform(ctx, pkg, act, label, spec)
                if (res.success) okCount++
                if (idx == slots.lastIndex) {
                    onComplete?.invoke(okCount, slots.size)
                }
            }
            val delay = idx * staggerMs
            if (delay == 0L) fire.run() else main.postDelayed(fire, delay)
        }
    }
}
