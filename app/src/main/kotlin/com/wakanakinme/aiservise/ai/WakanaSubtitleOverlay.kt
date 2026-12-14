package com.wakanakinme.aiservise.ai

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import com.wakanakinme.aiservise.core.Perms
import com.wakanakinme.aiservise.ui.overlay.Ui

/**
 * Floating bottom-of-screen Sakura Liquid Glass subtitle & status overlay for Wakana Kinme AI.
 * Displays real Indonesian speech translations, short JP expression, status phase, and quick buttons.
 */
class WakanaSubtitleOverlay(private val ctx: Context) {
    private val wm = ctx.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
    private var root: LinearLayout? = null
    private lateinit var phaseBadge: TextView
    private lateinit var jpText: TextView
    private lateinit var subtitleText: TextView
    private lateinit var actionNoteText: TextView
    private lateinit var listenBtn: TextView
    private var added = false
    private var collapsed = false

    fun sync(snap: WakanaUiSnapshot) {
        if (!snap.enabled || !Perms.canDrawOverlays(ctx) || wm == null) {
            destroy()
            return
        }
        ensureAttached()
        val r = root ?: return

        val (phaseLabel, phaseColor) = when (snap.phase) {
            WakanaPhase.SLEEPING -> "TERTIDUR" to 0xFF9EA7B3.toInt()
            WakanaPhase.PASSIVE_WAKE -> "SIAGA · PANGGIL \"WAKANA\"" to 0xFFFF9CE3.toInt()
            WakanaPhase.LISTENING_COMMAND -> "MENDENGARKAN ANATA…" to 0xFF5CE09A.toInt()
            WakanaPhase.THINKING -> "WAKANA BERPIKIR…" to 0xFF7FD0FF.toInt()
            WakanaPhase.SPEAKING -> "BERBICARA ♡" to 0xFFFFB8EB.toInt()
            WakanaPhase.ERROR -> "PERLU PERHATIAN" to 0xFFFF7A7A.toInt()
        }
        phaseBadge.text = phaseLabel
        phaseBadge.setTextColor(phaseColor)

        if (snap.jpLine.isNotBlank() && !collapsed) {
            jpText.text = snap.jpLine
            jpText.visibility = View.VISIBLE
        } else {
            jpText.visibility = View.GONE
        }

        val idLine = when {
            snap.errorText.isNotBlank() -> snap.errorText
            snap.subtitleId.isNotBlank() -> snap.subtitleId
            snap.phase == WakanaPhase.LISTENING_COMMAND -> "Iya Anata~ Wakana mendengarkan suaramu, suamiku…"
            snap.phase == WakanaPhase.THINKING -> "Sebentar ya Anata, Wakana proses dulu…"
            else -> "Panggil \"Wakana\" kapan saja atau ketuk Bicara / Ketik, Anata."
        }
        subtitleText.text = idLine
        subtitleText.setTextColor(if (snap.errorText.isNotBlank()) 0xFFFFB4B4.toInt() else Ui.WHITE)
        subtitleText.visibility = if (collapsed) View.GONE else View.VISIBLE

        if (snap.lastActionNote.isNotBlank() && !collapsed) {
            actionNoteText.text = "Aksi: ${snap.lastActionNote}"
            actionNoteText.visibility = View.VISIBLE
        } else {
            actionNoteText.visibility = View.GONE
        }

        listenBtn.text = if (snap.phase == WakanaPhase.LISTENING_COMMAND) "Mendengar…" else "Bicara"
        r.visibility = View.VISIBLE
    }

    private fun ensureAttached() {
        if (added || wm == null) return
        val card = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            val bg = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(0xEB231426.toInt(), 0xF00D0B14.toInt()),
            ).apply {
                cornerRadius = Ui.dp(ctx, 22f).toFloat()
                setStroke(Ui.dp(ctx, 1f), 0x80FF9CE3.toInt())
            }
            background = bg
            setPadding(Ui.dp(ctx, 14f), Ui.dp(ctx, 10f), Ui.dp(ctx, 14f), Ui.dp(ctx, 10f))
        }

        // Header row
        val header = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val title = TextView(ctx).apply {
            text = "♡ Wakana Kinme"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(0xFFFF9CE3.toInt())
        }
        header.addView(title, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT))

        phaseBadge = TextView(ctx).apply {
            text = "SIAGA"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(Ui.dp(ctx, 8f), 0, Ui.dp(ctx, 8f), 0)
            isSingleLine = true
            ellipsize = TextUtils.TruncateAt.END
        }
        header.addView(phaseBadge, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

        val foldBtn = pillButton("Lipat", 0x26FFFFFF, Ui.SILVER) {
            collapsed = !collapsed
            sync(WakanaAssistantState.current())
        }
        header.addView(foldBtn)
        card.addView(header)

        // Optional JP expression
        jpText = TextView(ctx).apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            setTypeface(null, Typeface.ITALIC)
            setTextColor(0xFFFFC8F0.toInt())
            setPadding(0, Ui.dp(ctx, 4f), 0, 0)
            visibility = View.GONE
        }
        card.addView(jpText)

        // Main Indonesian subtitle line
        subtitleText = TextView(ctx).apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
            setTextColor(Ui.WHITE)
            setLineSpacing(Ui.dp(ctx, 2f).toFloat(), 1f)
            setPadding(0, Ui.dp(ctx, 4f), 0, Ui.dp(ctx, 2f))
        }
        card.addView(subtitleText)

        // Action execution note
        actionNoteText = TextView(ctx).apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
            setTextColor(0xFF7FD0FF.toInt())
            setPadding(0, 0, 0, Ui.dp(ctx, 4f))
            visibility = View.GONE
        }
        card.addView(actionNoteText)

        // Controls row
        val btnRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END
            setPadding(0, Ui.dp(ctx, 6f), 0, 0)
        }
        listenBtn = pillButton("Bicara", 0x3D5CE09A, 0xFF5CE09A.toInt()) {
            WakanaVoiceService.triggerCommandListen(ctx)
        }
        val typeBtn = pillButton("Ketik", 0x3D7FD0FF, 0xFF7FD0FF.toInt()) {
            val i = Intent(ctx, WakanaPromptActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            try {
                ctx.startActivity(i)
            } catch (_: Throwable) {
            }
        }
        val sleepBtn = pillButton("Tidurkan", 0x3DFF7A7A, 0xFFFF9090.toInt()) {
            WakanaVoiceService.setEnabled(ctx, false)
        }
        val lpGap = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT,
        ).apply {
            marginEnd = Ui.dp(ctx, 8f)
        }
        btnRow.addView(listenBtn, lpGap)
        btnRow.addView(typeBtn, lpGap)
        btnRow.addView(sleepBtn)
        card.addView(btnRow)

        val outer = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(Ui.dp(ctx, 12f), 0, Ui.dp(ctx, 12f), Ui.dp(ctx, 18f))
            addView(card, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        }

        val type = if (Build.VERSION.SDK_INT >= 26) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
        }

        try {
            wm.addView(outer, lp)
            root = outer
            added = true
        } catch (_: Throwable) {
            root = null
            added = false
        }
    }

    private fun pillButton(label: String, bgArgb: Int, textArgb: Int, onClick: () -> Unit): TextView {
        return TextView(ctx).apply {
            text = label
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(textArgb)
            gravity = Gravity.CENTER
            minHeight = Ui.dp(ctx, 36f)
            setPadding(Ui.dp(ctx, 12f), Ui.dp(ctx, 6f), Ui.dp(ctx, 12f), Ui.dp(ctx, 6f))
            background = GradientDrawable().apply {
                setColor(bgArgb)
                cornerRadius = Ui.dp(ctx, 18f).toFloat()
                setStroke(Ui.dp(ctx, 1f), Color.argb(110, Color.red(textArgb), Color.green(textArgb), Color.blue(textArgb)))
            }
            contentDescription = label
            setOnClickListener { onClick() }
        }
    }

    fun destroy() {
        val r = root
        if (added && r != null && wm != null) {
            try {
                wm.removeViewImmediate(r)
            } catch (_: Throwable) {
            }
        }
        root = null
        added = false
    }
}
