package com.wakanakinme.aiservise.ui.overlay

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/** Geometric line icons drawn with sharp joins. Everything lives in a -1..1 box scaled to the requested size. */
object Icons {
    const val HOME = 1
    const val BACK = 2
    const val RECENTS = 3
    const val BELL = 4
    const val QS = 5
    const val LOCK = 6
    const val SHOT = 7
    const val POWER = 8
    const val VOLUME = 9
    const val BRIGHT = 10
    const val ROTATE = 11
    const val BELL_OFF = 12
    const val HZ = 13
    const val TORCH = 14
    const val APP = 15
    const val HIDE = 16
    const val CLOSE = 17
    const val CHECK = 18
    const val FPS = 19
    const val CLOCK = 20
    const val PROFILE = 21
    const val GRID = 22
    const val INFO = 23
    const val SHIELD = 24
    const val REC = 25
    const val CAMERA = 26
    const val MOON = 27
    const val WAVE = 28
    const val WAKANA_AI = 29

    @JvmStatic
    fun draw(c: Canvas, id: Int, cx: Float, cy: Float, size: Float, p: Paint) {
        val u = size / 2f
        val oldStyle = p.style
        val oldW = p.strokeWidth
        c.save()
        c.translate(cx, cy)
        c.scale(u, u)
        p.style = Paint.Style.STROKE
        p.strokeWidth = 0.17f
        p.strokeJoin = Paint.Join.MITER
        p.strokeCap = Paint.Cap.BUTT
        p.strokeMiter = 4f
        val a = Path()
        when (id) {
            HOME -> {
                a.moveTo(-0.9f, -0.05f); a.lineTo(0f, -0.85f); a.lineTo(0.9f, -0.05f)
                c.drawPath(a, p)
                a.reset(); a.moveTo(-0.6f, -0.25f); a.lineTo(-0.6f, 0.8f); a.lineTo(0.6f, 0.8f); a.lineTo(0.6f, -0.25f)
                c.drawPath(a, p)
                a.reset(); a.moveTo(-0.18f, 0.8f); a.lineTo(-0.18f, 0.35f); a.lineTo(0.18f, 0.35f); a.lineTo(0.18f, 0.8f)
                c.drawPath(a, p)
            }
            BACK -> {
                a.moveTo(0.4f, -0.8f); a.lineTo(-0.45f, 0f); a.lineTo(0.4f, 0.8f)
                c.drawPath(a, p)
            }
            RECENTS -> c.drawRect(-0.68f, -0.68f, 0.68f, 0.68f, p)
            BELL, BELL_OFF -> {
                a.moveTo(-0.75f, 0.5f); a.lineTo(-0.5f, 0.3f); a.lineTo(-0.5f, -0.15f)
                a.arcTo(RectF(-0.5f, -0.8f, 0.5f, 0.2f), 180f, 180f)
                a.lineTo(0.5f, 0.3f); a.lineTo(0.75f, 0.5f); a.close()
                c.drawPath(a, p)
                c.drawLine(-0.18f, 0.82f, 0.18f, 0.82f, p)
                if (id == BELL_OFF) c.drawLine(-0.85f, -0.85f, 0.85f, 0.85f, p)
            }
            QS -> {
                c.drawLine(-0.85f, -0.4f, 0.85f, -0.4f, p)
                c.drawLine(-0.85f, 0.4f, 0.85f, 0.4f, p)
                p.style = Paint.Style.FILL
                c.drawCircle(0.3f, -0.4f, 0.3f, p)
                c.drawCircle(-0.3f, 0.4f, 0.3f, p)
            }
            LOCK -> {
                c.drawRect(-0.65f, -0.05f, 0.65f, 0.85f, p)
                a.moveTo(-0.38f, -0.05f); a.lineTo(-0.38f, -0.4f)
                a.arcTo(RectF(-0.38f, -0.8f, 0.38f, -0.02f), 180f, 180f)
                a.lineTo(0.38f, -0.05f)
                c.drawPath(a, p)
                p.style = Paint.Style.FILL
                c.drawCircle(0f, 0.4f, 0.11f, p)
            }
            SHOT -> {
                a.moveTo(-0.85f, -0.4f); a.lineTo(-0.85f, -0.85f); a.lineTo(-0.4f, -0.85f)
                a.moveTo(0.4f, -0.85f); a.lineTo(0.85f, -0.85f); a.lineTo(0.85f, -0.4f)
                a.moveTo(-0.85f, 0.4f); a.lineTo(-0.85f, 0.85f); a.lineTo(-0.4f, 0.85f)
                a.moveTo(0.4f, 0.85f); a.lineTo(0.85f, 0.85f); a.lineTo(0.85f, 0.4f)
                c.drawPath(a, p)
                p.style = Paint.Style.FILL
                c.drawCircle(0f, 0f, 0.2f, p)
            }
            POWER -> {
                c.drawArc(RectF(-0.7f, -0.55f, 0.7f, 0.85f), -60f, 300f, false, p)
                c.drawLine(0f, -0.9f, 0f, -0.05f, p)
            }
            VOLUME -> {
                a.moveTo(-0.85f, -0.25f); a.lineTo(-0.45f, -0.25f); a.lineTo(0f, -0.65f)
                a.lineTo(0f, 0.65f); a.lineTo(-0.45f, 0.25f); a.lineTo(-0.85f, 0.25f); a.close()
                c.drawPath(a, p)
                c.drawArc(RectF(-0.35f, -0.45f, 0.55f, 0.45f), -50f, 100f, false, p)
                c.drawArc(RectF(-0.7f, -0.82f, 0.9f, 0.82f), -50f, 100f, false, p)
            }
            BRIGHT -> {
                c.drawCircle(0f, 0f, 0.3f, p)
                for (k in 0 until 8) {
                    val ang = Math.PI / 4 * k
                    val cs = cos(ang).toFloat()
                    val sn = sin(ang).toFloat()
                    c.drawLine(cs * 0.55f, sn * 0.55f, cs * 0.88f, sn * 0.88f, p)
                }
            }
            ROTATE -> {
                c.drawArc(RectF(-0.62f, -0.62f, 0.62f, 0.62f), -30f, 270f, false, p)
                val th = Math.toRadians(240.0)
                val px = (0.62 * cos(th)).toFloat()
                val py = (0.62 * sin(th)).toFloat()
                val tx = -sin(th)
                val ty = cos(th)
                for (s in intArrayOf(-1, 1)) {
                    val ang = atan2(-ty, -tx) + s * Math.toRadians(40.0)
                    c.drawLine(px, py, px + (0.42 * cos(ang)).toFloat(), py + (0.42 * sin(ang)).toFloat(), p)
                }
            }
            HZ -> {
                c.drawRect(-0.85f, -0.6f, 0.85f, 0.6f, p)
                a.moveTo(-0.5f, 0.1f); a.lineTo(-0.2f, 0.1f); a.lineTo(-0.05f, -0.28f)
                a.lineTo(0.15f, 0.32f); a.lineTo(0.3f, 0.1f); a.lineTo(0.5f, 0.1f)
                c.drawPath(a, p)
            }
            TORCH -> {
                a.moveTo(-0.4f, -0.88f); a.lineTo(0.4f, -0.88f); a.lineTo(0.22f, -0.35f); a.lineTo(-0.22f, -0.35f); a.close()
                c.drawPath(a, p)
                c.drawRect(-0.22f, -0.35f, 0.22f, 0.88f, p)
                p.style = Paint.Style.FILL
                c.drawCircle(0f, 0.1f, 0.1f, p)
            }
            APP -> {
                a.moveTo(-0.88f, -0.6f); a.lineTo(-0.45f, 0.62f); a.lineTo(0f, -0.15f)
                a.lineTo(0.45f, 0.62f); a.lineTo(0.88f, -0.6f)
                c.drawPath(a, p)
            }
            HIDE -> {
                a.moveTo(-0.92f, 0f); a.quadTo(0f, -0.9f, 0.92f, 0f); a.quadTo(0f, 0.9f, -0.92f, 0f)
                c.drawPath(a, p)
                c.drawCircle(0f, 0f, 0.27f, p)
                c.drawLine(-0.75f, 0.75f, 0.75f, -0.75f, p)
            }
            CLOSE -> {
                c.drawLine(-0.7f, -0.7f, 0.7f, 0.7f, p)
                c.drawLine(0.7f, -0.7f, -0.7f, 0.7f, p)
            }
            CHECK -> {
                a.moveTo(-0.75f, 0.05f); a.lineTo(-0.25f, 0.6f); a.lineTo(0.78f, -0.55f)
                c.drawPath(a, p)
            }
            FPS -> {
                c.drawArc(RectF(-0.85f, -0.85f, 0.85f, 0.85f), 135f, 270f, false, p)
                c.drawLine(0f, 0.1f, 0.5f, -0.4f, p)
                p.style = Paint.Style.FILL
                c.drawCircle(0f, 0.1f, 0.14f, p)
            }
            CLOCK -> {
                c.drawCircle(0f, 0f, 0.8f, p)
                c.drawLine(0f, 0f, 0f, -0.5f, p)
                c.drawLine(0f, 0f, 0.4f, 0.22f, p)
            }
            PROFILE -> {
                c.drawCircle(0f, -0.35f, 0.32f, p)
                c.drawArc(RectF(-0.72f, 0.12f, 0.72f, 1.5f), 180f, 180f, false, p)
            }
            GRID -> {
                c.drawRect(-0.82f, -0.82f, -0.1f, -0.1f, p)
                c.drawRect(0.1f, -0.82f, 0.82f, -0.1f, p)
                c.drawRect(-0.82f, 0.1f, -0.1f, 0.82f, p)
                c.drawRect(0.1f, 0.1f, 0.82f, 0.82f, p)
            }
            INFO -> {
                c.drawCircle(0f, 0f, 0.82f, p)
                c.drawLine(0f, -0.02f, 0f, 0.46f, p)
                p.style = Paint.Style.FILL
                c.drawCircle(0f, -0.36f, 0.1f, p)
            }
            SHIELD -> {
                a.moveTo(0f, -0.9f); a.lineTo(0.75f, -0.55f); a.lineTo(0.7f, 0.12f)
                a.quadTo(0.55f, 0.65f, 0f, 0.92f)
                a.quadTo(-0.55f, 0.65f, -0.7f, 0.12f)
                a.lineTo(-0.75f, -0.55f); a.close()
                c.drawPath(a, p)
                c.drawLine(-0.3f, 0.02f, -0.05f, 0.3f, p)
                c.drawLine(-0.05f, 0.3f, 0.36f, -0.2f, p)
            }
            REC -> {
                c.drawCircle(0f, 0f, 0.86f, p)
                p.style = Paint.Style.FILL
                c.drawCircle(0f, 0f, 0.4f, p)
            }
            CAMERA -> {
                a.moveTo(-0.82f, -0.35f); a.lineTo(-0.36f, -0.35f); a.lineTo(-0.22f, -0.65f)
                a.lineTo(0.22f, -0.65f); a.lineTo(0.36f, -0.35f); a.lineTo(0.82f, -0.35f)
                a.lineTo(0.82f, 0.65f); a.lineTo(-0.82f, 0.65f); a.close()
                c.drawPath(a, p)
                c.drawCircle(0f, 0.14f, 0.28f, p)
            }
            MOON -> {
                c.drawArc(RectF(-0.72f, -0.72f, 0.72f, 0.72f), 55f, 250f, false, p)
                c.drawArc(RectF(-0.35f, -0.68f, 0.78f, 0.56f), 115f, -155f, false, p)
            }
            WAVE -> {
                a.moveTo(-0.88f, 0f)
                a.quadTo(-0.44f, -0.72f, 0f, 0f)
                a.quadTo(0.44f, 0.72f, 0.88f, 0f)
                c.drawPath(a, p)
            }
            WAKANA_AI -> {
                c.drawRoundRect(RectF(-0.34f, -0.86f, 0.34f, 0.14f), 0.34f, 0.34f, p)
                c.drawArc(RectF(-0.62f, -0.35f, 0.62f, 0.45f), 0f, 180f, false, p)
                c.drawLine(0f, 0.45f, 0f, 0.84f, p)
                c.drawLine(-0.36f, 0.84f, 0.36f, 0.84f, p)
            }
        }
        c.restore()
        p.style = oldStyle
        p.strokeWidth = oldW
    }
}
