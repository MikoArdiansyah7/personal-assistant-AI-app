package com.wakanakinme.aiservise.launcher

import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import androidx.core.graphics.withSave
import kotlin.math.roundToInt

/**
 * Renders optional iPhone 17 / 18 Pro Max Liquid Glass app icons in four styles:
 * 0 = Original system icon
 * 1 = Squircle iPhone (uniform 23% squircle crop with subtle top glass specular rim)
 * 2 = Dark Glass (iOS Dark Titanium obsidian squircle + crisp foreground)
 * 3 = Tinted Glass (iOS Liquid Tinted frosted squircle + monochrome titanium tint)
 */
object IosIconRenderer {
    const val STYLE_ORIGINAL = 0
    const val STYLE_SQUIRCLE = 1
    const val STYLE_DARK_GLASS = 2
    const val STYLE_TINTED_GLASS = 3
    const val STYLE_ANDROID_18 = 4
    const val STYLE_WAIFU_PASTEL = 5
    const val STYLE_ORIGIN_OS = 6

    val STYLE_LABELS = listOf("Asli HP", "Squircle", "Dark Glass", "Tinted", "Android 18", "Waifu", "OriginOS 7")
    val TINT_LABELS = listOf("Titanium Perak", "Biru Pasifik", "Oranye Desert", "Zamrud", "Ungu Cosmic")
    val TINT_COLORS = intArrayOf(
        0xFFE4E8F0.toInt(), // Titanium Silver
        0xFF64B5FF.toInt(), // Pacific Blue
        0xFFFF9F4A.toInt(), // Desert Titanium Amber
        0xFF5CE09A.toInt(), // Aurora Emerald
        0xFFC59BFF.toInt(), // Cosmic Violet
    )

    fun tintColorFor(index: Int): Int =
        TINT_COLORS[index.coerceIn(0, TINT_COLORS.lastIndex)]

    fun renderAppIcon(
        pm: PackageManager,
        drawable: Drawable,
        style: Int,
        tintColor: Int,
        sizePx: Int = 144,
    ): Bitmap {
        val out = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        val s = sizePx.toFloat()

        if (style == STYLE_ORIGINAL) {
            if (Build.VERSION.SDK_INT >= 26 && drawable is AdaptiveIconDrawable) {
                drawable.setBounds(0, 0, sizePx, sizePx)
                drawable.draw(c)
            } else {
                val pad = (s * 0.04f).roundToInt()
                val avail = (sizePx - pad * 2).coerceAtLeast(1)
                val iw = drawable.intrinsicWidth
                val ih = drawable.intrinsicHeight
                if (iw > 0 && ih > 0 && iw != ih) {
                    val scale = minOf(avail.toFloat() / iw.toFloat(), avail.toFloat() / ih.toFloat())
                    val w = (iw * scale).roundToInt().coerceAtLeast(1)
                    val h = (ih * scale).roundToInt().coerceAtLeast(1)
                    val left = (sizePx - w) / 2
                    val top = (sizePx - h) / 2
                    drawable.setBounds(left, top, left + w, top + h)
                } else {
                    drawable.setBounds(pad, pad, sizePx - pad, sizePx - pad)
                }
                drawable.draw(c)
            }
            return out
        }

        val radius = s * 0.23f
        val rect = RectF(0f, 0f, s, s)
        val squircle = Path().apply {
            addRoundRect(rect, radius, radius, Path.Direction.CW)
        }

        when (style) {
            STYLE_SQUIRCLE -> {
                c.withSave {
                    c.clipPath(squircle)
                    if (Build.VERSION.SDK_INT >= 26 && drawable is AdaptiveIconDrawable) {
                        val bleed = (s * 0.14f).roundToInt()
                        val bg = drawable.background
                        val fg = drawable.foreground
                        if (bg != null && fg != null) {
                            bg.setBounds(-bleed, -bleed, sizePx + bleed, sizePx + bleed)
                            bg.draw(c)
                            fg.setBounds(-bleed, -bleed, sizePx + bleed, sizePx + bleed)
                            fg.draw(c)
                        } else {
                            drawable.setBounds(0, 0, sizePx, sizePx)
                            drawable.draw(c)
                        }
                    } else {
                        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            shader = LinearGradient(
                                0f, 0f, 0f, s,
                                0xFF1F242E.toInt(),
                                0xFF11141B.toInt(),
                                Shader.TileMode.CLAMP,
                            )
                        }
                        c.drawRect(rect, bgPaint)
                        val pad = (s * 0.10f).roundToInt()
                        drawable.setBounds(pad, pad, sizePx - pad, sizePx - pad)
                        drawable.draw(c)
                    }
                    drawGlassBorder(c, rect, radius, s, strongRim = false)
                }
            }

            STYLE_DARK_GLASS -> {
                c.withSave {
                    c.clipPath(squircle)
                    val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        shader = LinearGradient(
                            0f, 0f, 0f, s,
                            0xFF1E222B.toInt(),
                            0xFF0A0C10.toInt(),
                            Shader.TileMode.CLAMP,
                        )
                    }
                    c.drawRect(rect, bgPaint)
                    drawDarkOrTintedForeground(c, drawable, sizePx, tint = null)
                    drawGlassBorder(c, rect, radius, s, strongRim = true)
                }
            }

            STYLE_TINTED_GLASS -> {
                c.withSave {
                    c.clipPath(squircle)
                    val topTint = blendColor(0xFF181C24.toInt(), tintColor, 0.22f)
                    val botTint = blendColor(0xFF080A0E.toInt(), tintColor, 0.10f)
                    val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        shader = LinearGradient(0f, 0f, 0f, s, topTint, botTint, Shader.TileMode.CLAMP)
                    }
                    c.drawRect(rect, bgPaint)
                    drawDarkOrTintedForeground(c, drawable, sizePx, tint = tintColor)
                    drawGlassBorder(c, rect, radius, s, strongRim = true, tintEdge = tintColor)
                }
            }

            STYLE_ANDROID_18 -> {
                val m3Radius = s * 0.34f
                val m3Shape = Path().apply {
                    addRoundRect(rect, m3Radius, m3Radius, Path.Direction.CW)
                }
                c.withSave {
                    c.clipPath(m3Shape)
                    val accent = if (tintColor == TINT_COLORS[0]) 0xFF7FD0FF.toInt() else tintColor
                    val topM3 = blendColor(0xFF1C2738.toInt(), accent, 0.28f)
                    val botM3 = blendColor(0xFF111824.toInt(), accent, 0.14f)
                    val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        shader = LinearGradient(0f, 0f, s, s, topM3, botM3, Shader.TileMode.CLAMP)
                    }
                    c.drawRect(rect, bgPaint)
                    drawDarkOrTintedForeground(c, drawable, sizePx, tint = accent)
                    drawGlassBorder(c, rect, m3Radius, s, strongRim = true, tintEdge = accent)
                }
            }

            STYLE_WAIFU_PASTEL -> {
                c.withSave {
                    c.clipPath(squircle)
                    val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        shader = LinearGradient(
                            0f, 0f, s, s,
                            0xFF331D38.toInt(),
                            0xFF171326.toInt(),
                            Shader.TileMode.CLAMP,
                        )
                    }
                    c.drawRect(rect, bgPaint)
                    drawDarkOrTintedForeground(c, drawable, sizePx, tint = null)
                    drawGlassBorder(c, rect, radius, s, strongRim = true, tintEdge = 0xFFFF9CE3.toInt())
                }
            }

            STYLE_ORIGIN_OS -> {
                val originRadius = s * 0.28f
                val originShape = Path().apply {
                    addRoundRect(rect, originRadius, originRadius, Path.Direction.CW)
                }
                c.withSave {
                    c.clipPath(originShape)
                    val topGlass = 0x56FFFFFF
                    val midGlass = 0x26E6EDF7
                    val botGlass = 0x1A10141C
                    val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        shader = LinearGradient(
                            0f, 0f, 0f, s,
                            intArrayOf(topGlass, midGlass, botGlass),
                            floatArrayOf(0f, 0.50f, 1f),
                            Shader.TileMode.CLAMP,
                        )
                    }
                    c.drawRect(rect, bgPaint)

                    // Subtle soft crystal inner illumination behind the foreground glyph
                    val orbPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        shader = android.graphics.RadialGradient(
                            s * 0.34f,
                            s * 0.22f,
                            s * 0.68f,
                            0x42FFFFFF,
                            Color.TRANSPARENT,
                            Shader.TileMode.CLAMP,
                        )
                    }
                    c.drawRect(rect, orbPaint)

                    // Vibrant original foreground (keeps app identity clear and glossy)
                    if (Build.VERSION.SDK_INT >= 26 && drawable is AdaptiveIconDrawable) {
                        val fg = drawable.foreground
                        if (fg != null) {
                            val bleed = (s * 0.12f).roundToInt()
                            fg.setBounds(-bleed, -bleed, sizePx + bleed, sizePx + bleed)
                            fg.draw(c)
                        } else {
                            val pad = (s * 0.12f).roundToInt()
                            drawable.setBounds(pad, pad, sizePx - pad, sizePx - pad)
                            drawable.draw(c)
                        }
                    } else {
                        val pad = (s * 0.11f).roundToInt()
                        val iw = drawable.intrinsicWidth
                        val ih = drawable.intrinsicHeight
                        val avail = (sizePx - pad * 2).coerceAtLeast(1)
                        if (iw > 0 && ih > 0 && iw != ih) {
                            val scale = minOf(avail.toFloat() / iw.toFloat(), avail.toFloat() / ih.toFloat())
                            val w = (iw * scale).roundToInt().coerceAtLeast(1)
                            val h = (ih * scale).roundToInt().coerceAtLeast(1)
                            drawable.setBounds((sizePx - w) / 2, (sizePx - h) / 2, (sizePx + w) / 2, (sizePx + h) / 2)
                        } else {
                            drawable.setBounds(pad, pad, sizePx - pad, sizePx - pad)
                        }
                        drawable.draw(c)
                    }

                    // Glossy top specular sheen (Full Liquid Glass optical refraction)
                    val sheenRect = RectF(-s * 0.15f, -s * 0.28f, s * 1.15f, s * 0.44f)
                    val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        shader = LinearGradient(
                            0f, 0f, 0f, s * 0.44f,
                            0x5CFFFFFF,
                            0x00FFFFFF,
                            Shader.TileMode.CLAMP,
                        )
                    }
                    c.drawOval(sheenRect, sheenPaint)

                    // Crisp white vertical specular hairline rim
                    val rimW = (s * 0.022f).coerceAtLeast(1.6f)
                    val rimInset = rimW / 2f
                    val rimRect = RectF(rimInset, rimInset, s - rimInset, s - rimInset)
                    val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        this.style = Paint.Style.STROKE
                        strokeWidth = rimW
                        shader = LinearGradient(
                            0f, 0f, 0f, s,
                            intArrayOf(
                                0xB8FFFFFF.toInt(),
                                0x40FFFFFF,
                                0x22FFFFFF,
                            ),
                            floatArrayOf(0f, 0.45f, 1f),
                            Shader.TileMode.CLAMP,
                        )
                    }
                    c.drawRoundRect(rimRect, originRadius - rimInset, originRadius - rimInset, rimPaint)
                }
            }
        }
        return out
    }

    private fun drawDarkOrTintedForeground(
        canvas: Canvas,
        drawable: Drawable,
        sizePx: Int,
        tint: Int?,
    ) {
        val fgBitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val fgCanvas = Canvas(fgBitmap)
        val isAdaptive = Build.VERSION.SDK_INT >= 26 && drawable is AdaptiveIconDrawable
        if (isAdaptive) {
            val ad = drawable as AdaptiveIconDrawable
            val fg = ad.foreground
            if (fg != null) {
                val bleed = (sizePx * 0.14f).roundToInt()
                fg.setBounds(-bleed, -bleed, sizePx + bleed, sizePx + bleed)
                fg.draw(fgCanvas)
            } else {
                drawable.setBounds(0, 0, sizePx, sizePx)
                drawable.draw(fgCanvas)
            }
        } else {
            val pad = (sizePx * 0.14f).roundToInt()
            drawable.setBounds(pad, pad, sizePx - pad, sizePx - pad)
            drawable.draw(fgCanvas)
        }

        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        if (tint != null) {
            if (isAdaptive && (drawable as AdaptiveIconDrawable).foreground != null) {
                paint.colorFilter = PorterDuffColorFilter(tint, PorterDuff.Mode.SRC_ATOP)
            } else {
                // Monochrome luminance-preserving tint for legacy raster icons
                val r = Color.red(tint) / 255f
                val g = Color.green(tint) / 255f
                val b = Color.blue(tint) / 255f
                val cm = ColorMatrix().apply {
                    setSaturation(0f)
                    val scale = ColorMatrix(
                        floatArrayOf(
                            r * 1.15f, 0f, 0f, 0f, 10f,
                            0f, g * 1.15f, 0f, 0f, 10f,
                            0f, 0f, b * 1.15f, 0f, 10f,
                            0f, 0f, 0f, 1f, 0f,
                        ),
                    )
                    postConcat(scale)
                }
                paint.colorFilter = ColorMatrixColorFilter(cm)
            }
        } else if (!isAdaptive) {
            // Subtle dark-mode contrast lift so icons sit comfortably on dark obsidian glass
            val cm = ColorMatrix(
                floatArrayOf(
                    0.94f, 0f, 0f, 0f, 4f,
                    0f, 0.94f, 0f, 0f, 4f,
                    0f, 0f, 0.96f, 0f, 6f,
                    0f, 0f, 0f, 1f, 0f,
                ),
            )
            paint.colorFilter = ColorMatrixColorFilter(cm)
        }
        canvas.drawBitmap(fgBitmap, 0f, 0f, paint)
    }

    private fun drawGlassBorder(
        c: Canvas,
        rect: RectF,
        radius: Float,
        s: Float,
        strongRim: Boolean,
        tintEdge: Int? = null,
    ) {
        val strokeW = (s * 0.022f).coerceAtLeast(1.5f)
        val inset = strokeW / 2f
        val r = RectF(rect.left + inset, rect.top + inset, rect.right - inset, rect.bottom - inset)
        val topCol = if (tintEdge != null) {
            blendColor(0x55FFFFFF, tintEdge, 0.45f)
        } else if (strongRim) {
            0x44FFFFFF
        } else {
            0x28FFFFFF
        }
        val botCol = if (strongRim) 0x14FFFFFF else 0x0AFFFFFF
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = strokeW
            shader = LinearGradient(0f, 0f, 0f, s, topCol, botCol, Shader.TileMode.CLAMP)
        }
        c.drawRoundRect(r, radius - inset, radius - inset, p)
    }

    private fun blendColor(base: Int, overlay: Int, ratio: Float): Int {
        val inv = 1f - ratio
        val a = Color.alpha(base)
        val r = (Color.red(base) * inv + Color.red(overlay) * ratio).roundToInt().coerceIn(0, 255)
        val g = (Color.green(base) * inv + Color.green(overlay) * ratio).roundToInt().coerceIn(0, 255)
        val b = (Color.blue(base) * inv + Color.blue(overlay) * ratio).roundToInt().coerceIn(0, 255)
        return Color.argb(a, r, g, b)
    }
}
