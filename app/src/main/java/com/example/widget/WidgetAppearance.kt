package com.example.widget

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import android.text.TextUtils
import android.util.LruCache
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.core.content.res.ResourcesCompat
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.glance.GlanceModifier
import androidx.glance.layout.Alignment
import androidx.glance.layout.RowScope
import androidx.glance.layout.Spacer
import androidx.glance.text.TextAlign
import com.example.R
import com.example.domain.calendar.DigitFormatter
import com.example.domain.model.AppFont
import kotlin.math.ceil
import kotlin.math.roundToInt

enum class WidgetFontSizeLevel(
    val code: Int,
    val labelFa: String,
    val scale: Float
) {
    SMALL(0, "کوچک", 0.88f),
    MEDIUM(1, "متوسط", 1.00f),
    LARGE(2, "بزرگ", 1.15f),
    EXTRA_LARGE(3, "خیلی بزرگ", 1.30f);

    companion object {
        fun fromCode(code: Int?): WidgetFontSizeLevel =
            entries.firstOrNull { it.code == code } ?: MEDIUM

        fun nearestForScale(scale: Float): WidgetFontSizeLevel =
            entries.minByOrNull { kotlin.math.abs(it.scale - scale) } ?: MEDIUM
    }
}

enum class WidgetThemeMode(
    val code: Int,
    val labelFa: String
) {
    SYSTEM(0, "سیستم"),
    DARK(1, "تاریک"),
    LIGHT(2, "روشن");

    fun resolveDarkTheme(context: Context): Boolean = when (this) {
        DARK -> true
        LIGHT -> false
        SYSTEM -> {
            val nightFlags = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
            nightFlags == Configuration.UI_MODE_NIGHT_YES
        }
    }

    companion object {
        fun fromCode(code: Int?): WidgetThemeMode =
            entries.firstOrNull { it.code == code } ?: SYSTEM
    }
}

data class WidgetAppearancePrefs(
    val fontSizeLevel: WidgetFontSizeLevel = WidgetFontSizeLevel.MEDIUM,
    val fontScale: Float = fontSizeLevel.scale,
    val bgOpacityPercent: Int = DEFAULT_OPACITY_PERCENT,
    val themeMode: WidgetThemeMode = WidgetThemeMode.SYSTEM
) {
    companion object {
        const val MIN_OPACITY_PERCENT = 25
        const val MAX_OPACITY_PERCENT = 100
        const val DEFAULT_OPACITY_PERCENT = 88
        const val MIN_FONT_SCALE = 0.80f
        const val MAX_FONT_SCALE = 1.35f

        val KEY_FONT_SIZE_LEVEL = intPreferencesKey("widget_font_size_level")
        val KEY_FONT_SCALE = floatPreferencesKey("widget_font_scale")
        val KEY_BG_OPACITY_PERCENT = intPreferencesKey("widget_bg_opacity_percent")
        val KEY_THEME_MODE = intPreferencesKey("widget_theme_mode")

        // Exam widget keys
        val KEY_EXAM_DISPLAY_COUNT = intPreferencesKey("exam_display_count")
        val KEY_EXAM_PAGE_INDEX = intPreferencesKey("exam_page_index")
        val KEY_EXAM_SHOW_TIME = booleanPreferencesKey("exam_show_time")
        val KEY_EXAM_SHOW_LOCATION = booleanPreferencesKey("exam_show_location")
        val KEY_EXAM_SHOW_SEAT = booleanPreferencesKey("exam_show_seat")
        val KEY_EXAM_SHOW_REMINDER_BADGE = booleanPreferencesKey("exam_show_reminder_badge")

        // Class widget keys
        val KEY_CLASS_DISPLAY_COUNT = intPreferencesKey("class_display_count")
        val KEY_CLASS_DISPLAY_MODE = intPreferencesKey("class_display_mode")
        val KEY_CLASS_SHOW_INSTRUCTOR = booleanPreferencesKey("class_show_instructor")
        val KEY_CLASS_SHOW_LOCATION = booleanPreferencesKey("class_show_location")
        const val DEFAULT_CLASS_DISPLAY_COUNT = 3

        // Academic progress widget keys
        val KEY_PROGRESS_SHOW_TERM_GPA = booleanPreferencesKey("progress_show_term_gpa")
        val KEY_PROGRESS_SHOW_CUMULATIVE_GPA = booleanPreferencesKey("progress_show_cumulative_gpa")
        val KEY_PROGRESS_SHOW_PERCENT = booleanPreferencesKey("progress_show_percent")
        val KEY_PROGRESS_SHOW_CREDITS = booleanPreferencesKey("progress_show_credits")

        fun fromPreferences(prefs: Preferences): WidgetAppearancePrefs {
            val level = WidgetFontSizeLevel.fromCode(prefs[KEY_FONT_SIZE_LEVEL])
            val resolvedScale = (prefs[KEY_FONT_SCALE] ?: level.scale)
                .coerceIn(MIN_FONT_SCALE, MAX_FONT_SCALE)
            val resolvedLevel = if (prefs[KEY_FONT_SCALE] != null) {
                WidgetFontSizeLevel.nearestForScale(resolvedScale)
            } else {
                level
            }
            val opacity = (prefs[KEY_BG_OPACITY_PERCENT] ?: DEFAULT_OPACITY_PERCENT)
                .coerceIn(MIN_OPACITY_PERCENT, MAX_OPACITY_PERCENT)
            val theme = WidgetThemeMode.fromCode(prefs[KEY_THEME_MODE])
            return WidgetAppearancePrefs(
                fontSizeLevel = resolvedLevel,
                fontScale = resolvedScale,
                bgOpacityPercent = opacity,
                themeMode = theme
            )
        }
    }
}

object WidgetVisualRenderer {

    // Bounded in-memory LRU bitmap cache (8 MB cap) to prevent re-rendering identical Glass/Ring/Font bitmaps.
    private val bitmapCache = object : LruCache<String, Bitmap>(8 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int =
            (value.allocationByteCount / 1024).coerceAtLeast(1)
    }

    private fun getOrBuild(key: String, builder: () -> Bitmap): Bitmap {
        val existing = bitmapCache.get(key)
        if (existing != null && !existing.isRecycled) {
            return existing
        }
        val created = builder()
        bitmapCache.put(key, created)
        return created
    }

    fun clearCache() {
        bitmapCache.evictAll()
    }

    fun isHostRtl(context: Context): Boolean =
        context.resources.configuration.layoutDirection == View.LAYOUT_DIRECTION_RTL

    /**
     * 30-day countdown ring fraction:
     * - >= 30 days remaining -> 1.0 (full circle)
     * - 1..29 days remaining -> proportional to remaining/30
     * - <= 0 days remaining -> 0.0 (today/imminent)
     */
    fun calculateThirtyDayRingFraction(daysRemaining: Long): Float =
        if (daysRemaining >= 30L) 1.0f else (daysRemaining.coerceAtLeast(0L) / 30f)

    fun renderExamGlassBackground(
        opacityPercent: Int,
        widthPx: Int = 520,
        heightPx: Int = 280,
        isDark: Boolean = true
    ): Bitmap {
        val op = opacityPercent.coerceIn(WidgetAppearancePrefs.MIN_OPACITY_PERCENT, 100)
        val key = "exam_bg|$isDark|$op|$widthPx|$heightPx"
        return getOrBuild(key) {
            val alphaFactor = op / 100f
            if (isDark) {
                renderGlassContainerBitmap(
                    widthPx = widthPx,
                    heightPx = heightPx,
                    cornerRadiusPx = 42f,
                    gradientColors = intArrayOf(
                        applyAlpha(0xFFE85D1A.toInt(), alphaFactor),
                        applyAlpha(0xFFA2246F.toInt(), alphaFactor),
                        applyAlpha(0xFF1F0B3F.toInt(), alphaFactor)
                    ),
                    borderColor = applyAlpha(0xFFFB923C.toInt(), (0.58f + 0.30f * alphaFactor).coerceAtMost(0.92f)),
                    topGlowColor = applyAlpha(0xFFFFFFFF.toInt(), 0.22f * alphaFactor + 0.06f)
                )
            } else {
                renderGlassContainerBitmap(
                    widthPx = widthPx,
                    heightPx = heightPx,
                    cornerRadiusPx = 42f,
                    gradientColors = intArrayOf(
                        applyAlpha(0xFFFFF5EB.toInt(), (0.72f + 0.28f * alphaFactor).coerceAtMost(1f)),
                        applyAlpha(0xFFFDEAF2.toInt(), (0.72f + 0.28f * alphaFactor).coerceAtMost(1f)),
                        applyAlpha(0xFFEEE8FF.toInt(), (0.72f + 0.28f * alphaFactor).coerceAtMost(1f))
                    ),
                    borderColor = applyAlpha(0xFFEA580C.toInt(), (0.38f + 0.35f * alphaFactor).coerceAtMost(0.75f)),
                    topGlowColor = applyAlpha(0xFFFFFFFF.toInt(), 0.55f)
                )
            }
        }
    }

    fun renderExamGlassTile(
        opacityPercent: Int,
        isPrimary: Boolean = true,
        widthPx: Int = 460,
        heightPx: Int = 140,
        isDark: Boolean = true
    ): Bitmap {
        val op = opacityPercent.coerceIn(WidgetAppearancePrefs.MIN_OPACITY_PERCENT, 100)
        val key = "exam_tile|$isDark|$isPrimary|$op|$widthPx|$heightPx"
        return getOrBuild(key) {
            val alphaFactor = op / 100f
            if (isDark) {
                val fillAlpha = if (isPrimary) 0.18f + 0.14f * alphaFactor else 0.11f + 0.10f * alphaFactor
                val borderAlpha = if (isPrimary) 0.38f else 0.24f
                renderGlassContainerBitmap(
                    widthPx = widthPx,
                    heightPx = heightPx,
                    cornerRadiusPx = 28f,
                    gradientColors = intArrayOf(
                        applyAlpha(0xFFFFFFFF.toInt(), fillAlpha + 0.04f),
                        applyAlpha(0xFF2D1154.toInt(), fillAlpha + 0.22f)
                    ),
                    borderColor = applyAlpha(0xFFFFFFFF.toInt(), borderAlpha),
                    topGlowColor = applyAlpha(0xFFFFFFFF.toInt(), 0.16f)
                )
            } else {
                val baseAlpha = if (isPrimary) 0.68f else 0.50f
                renderGlassContainerBitmap(
                    widthPx = widthPx,
                    heightPx = heightPx,
                    cornerRadiusPx = 28f,
                    gradientColors = intArrayOf(
                        applyAlpha(0xFFFFFFFF.toInt(), (baseAlpha + 0.18f * alphaFactor).coerceAtMost(0.95f)),
                        applyAlpha(0xFFFDF2F8.toInt(), (baseAlpha + 0.12f * alphaFactor).coerceAtMost(0.92f))
                    ),
                    borderColor = applyAlpha(0xFFC026D3.toInt(), if (isPrimary) 0.30f else 0.18f),
                    topGlowColor = applyAlpha(0xFFFFFFFF.toInt(), 0.45f)
                )
            }
        }
    }

    fun renderClassGlassBackground(
        opacityPercent: Int,
        widthPx: Int = 520,
        heightPx: Int = 340,
        isDark: Boolean = true
    ): Bitmap {
        val op = opacityPercent.coerceIn(WidgetAppearancePrefs.MIN_OPACITY_PERCENT, 100)
        val key = "class_bg|$isDark|$op|$widthPx|$heightPx"
        return getOrBuild(key) {
            val alphaFactor = op / 100f
            if (isDark) {
                renderGlassContainerBitmap(
                    widthPx = widthPx,
                    heightPx = heightPx,
                    cornerRadiusPx = 42f,
                    gradientColors = intArrayOf(
                        applyAlpha(0xFF0A396B.toInt(), alphaFactor),
                        applyAlpha(0xFF0D5E82.toInt(), alphaFactor),
                        applyAlpha(0xFF081734.toInt(), alphaFactor)
                    ),
                    borderColor = applyAlpha(0xFF38BDF8.toInt(), (0.55f + 0.30f * alphaFactor).coerceAtMost(0.90f)),
                    topGlowColor = applyAlpha(0xFFBAE6FD.toInt(), 0.22f * alphaFactor + 0.06f)
                )
            } else {
                renderGlassContainerBitmap(
                    widthPx = widthPx,
                    heightPx = heightPx,
                    cornerRadiusPx = 42f,
                    gradientColors = intArrayOf(
                        applyAlpha(0xFFF0F9FF.toInt(), (0.72f + 0.28f * alphaFactor).coerceAtMost(1f)),
                        applyAlpha(0xFFE0F2FE.toInt(), (0.72f + 0.28f * alphaFactor).coerceAtMost(1f)),
                        applyAlpha(0xFFDBEAFE.toInt(), (0.72f + 0.28f * alphaFactor).coerceAtMost(1f))
                    ),
                    borderColor = applyAlpha(0xFF0284C7.toInt(), (0.36f + 0.32f * alphaFactor).coerceAtMost(0.74f)),
                    topGlowColor = applyAlpha(0xFFFFFFFF.toInt(), 0.55f)
                )
            }
        }
    }

    fun renderClassGlassTile(
        opacityPercent: Int,
        isOngoing: Boolean = false,
        isFinishedToday: Boolean = false,
        widthPx: Int = 460,
        heightPx: Int = 120,
        isDark: Boolean = true
    ): Bitmap {
        val op = opacityPercent.coerceIn(WidgetAppearancePrefs.MIN_OPACITY_PERCENT, 100)
        val key = "class_tile|$isDark|$isOngoing|$isFinishedToday|$op|$widthPx|$heightPx"
        return getOrBuild(key) {
            val alphaFactor = op / 100f
            if (isDark) {
                val colors = when {
                    isOngoing -> intArrayOf(
                        applyAlpha(0xFF16A34A.toInt(), 0.28f + 0.14f * alphaFactor),
                        applyAlpha(0xFF0B3C32.toInt(), 0.36f + 0.18f * alphaFactor)
                    )
                    isFinishedToday -> intArrayOf(
                        applyAlpha(0xFF94A3B8.toInt(), 0.08f + 0.04f * alphaFactor),
                        applyAlpha(0xFF0F172A.toInt(), 0.22f + 0.10f * alphaFactor)
                    )
                    else -> intArrayOf(
                        applyAlpha(0xFFFFFFFF.toInt(), 0.14f + 0.09f * alphaFactor),
                        applyAlpha(0xFF0B2545.toInt(), 0.28f + 0.14f * alphaFactor)
                    )
                }
                val border = when {
                    isOngoing -> applyAlpha(0xFF4ADE80.toInt(), 0.76f)
                    isFinishedToday -> applyAlpha(0xFF94A3B8.toInt(), 0.20f)
                    else -> applyAlpha(0xFF7DD3FC.toInt(), 0.34f)
                }
                renderGlassContainerBitmap(
                    widthPx = widthPx,
                    heightPx = heightPx,
                    cornerRadiusPx = 28f,
                    gradientColors = colors,
                    borderColor = border,
                    topGlowColor = applyAlpha(0xFFFFFFFF.toInt(), if (isOngoing) 0.20f else if (isFinishedToday) 0.06f else 0.14f)
                )
            } else {
                val colors = when {
                    isOngoing -> intArrayOf(
                        applyAlpha(0xFFDCFCE7.toInt(), (0.76f + 0.20f * alphaFactor).coerceAtMost(0.98f)),
                        applyAlpha(0xFFD1FAE5.toInt(), (0.72f + 0.20f * alphaFactor).coerceAtMost(0.95f))
                    )
                    isFinishedToday -> intArrayOf(
                        applyAlpha(0xFFF1F5F9.toInt(), 0.55f),
                        applyAlpha(0xFFE2E8F0.toInt(), 0.45f)
                    )
                    else -> intArrayOf(
                        applyAlpha(0xFFFFFFFF.toInt(), (0.70f + 0.22f * alphaFactor).coerceAtMost(0.95f)),
                        applyAlpha(0xFFE0F2FE.toInt(), (0.64f + 0.22f * alphaFactor).coerceAtMost(0.92f))
                    )
                }
                val border = when {
                    isOngoing -> applyAlpha(0xFF16A34A.toInt(), 0.60f)
                    isFinishedToday -> applyAlpha(0xFF94A3B8.toInt(), 0.28f)
                    else -> applyAlpha(0xFF0284C7.toInt(), 0.28f)
                }
                renderGlassContainerBitmap(
                    widthPx = widthPx,
                    heightPx = heightPx,
                    cornerRadiusPx = 28f,
                    gradientColors = colors,
                    borderColor = border,
                    topGlowColor = applyAlpha(0xFFFFFFFF.toInt(), 0.48f)
                )
            }
        }
    }

    fun renderProgressGlassBackground(
        opacityPercent: Int,
        widthPx: Int = 520,
        heightPx: Int = 340,
        isDark: Boolean = true
    ): Bitmap {
        val op = opacityPercent.coerceIn(WidgetAppearancePrefs.MIN_OPACITY_PERCENT, 100)
        val key = "prog_bg|$isDark|$op|$widthPx|$heightPx"
        return getOrBuild(key) {
            val alphaFactor = op / 100f
            if (isDark) {
                renderGlassContainerBitmap(
                    widthPx = widthPx,
                    heightPx = heightPx,
                    cornerRadiusPx = 42f,
                    gradientColors = intArrayOf(
                        applyAlpha(0xFF311B6B.toInt(), alphaFactor),
                        applyAlpha(0xFF11356B.toInt(), alphaFactor),
                        applyAlpha(0xFF0B4F6C.toInt(), alphaFactor)
                    ),
                    borderColor = applyAlpha(0xFF5EEAD4.toInt(), (0.50f + 0.30f * alphaFactor).coerceAtMost(0.88f)),
                    topGlowColor = applyAlpha(0xFFA7F3D0.toInt(), 0.20f * alphaFactor + 0.06f)
                )
            } else {
                renderGlassContainerBitmap(
                    widthPx = widthPx,
                    heightPx = heightPx,
                    cornerRadiusPx = 42f,
                    gradientColors = intArrayOf(
                        applyAlpha(0xFFF3F0FF.toInt(), (0.74f + 0.26f * alphaFactor).coerceAtMost(1f)),
                        applyAlpha(0xFFE0F2FE.toInt(), (0.74f + 0.26f * alphaFactor).coerceAtMost(1f)),
                        applyAlpha(0xFFCCFBF1.toInt(), (0.74f + 0.26f * alphaFactor).coerceAtMost(1f))
                    ),
                    borderColor = applyAlpha(0xFF0D9488.toInt(), (0.36f + 0.34f * alphaFactor).coerceAtMost(0.76f)),
                    topGlowColor = applyAlpha(0xFFFFFFFF.toInt(), 0.56f)
                )
            }
        }
    }

    fun renderProgressGlassTile(
        opacityPercent: Int,
        highlighted: Boolean = false,
        widthPx: Int = 460,
        heightPx: Int = 140,
        isDark: Boolean = true
    ): Bitmap {
        val op = opacityPercent.coerceIn(WidgetAppearancePrefs.MIN_OPACITY_PERCENT, 100)
        val key = "prog_tile|$isDark|$highlighted|$op|$widthPx|$heightPx"
        return getOrBuild(key) {
            val alphaFactor = op / 100f
            if (isDark) {
                val fillAlpha = if (highlighted) 0.20f + 0.14f * alphaFactor else 0.13f + 0.10f * alphaFactor
                renderGlassContainerBitmap(
                    widthPx = widthPx,
                    heightPx = heightPx,
                    cornerRadiusPx = 28f,
                    gradientColors = intArrayOf(
                        applyAlpha(0xFFFFFFFF.toInt(), fillAlpha + 0.04f),
                        applyAlpha(0xFF13224A.toInt(), fillAlpha + 0.22f)
                    ),
                    borderColor = applyAlpha(
                        if (highlighted) 0xFF5EEAD4.toInt() else 0xFFA5B4FC.toInt(),
                        if (highlighted) 0.48f else 0.28f
                    ),
                    topGlowColor = applyAlpha(0xFFFFFFFF.toInt(), 0.16f)
                )
            } else {
                renderGlassContainerBitmap(
                    widthPx = widthPx,
                    heightPx = heightPx,
                    cornerRadiusPx = 28f,
                    gradientColors = intArrayOf(
                        applyAlpha(0xFFFFFFFF.toInt(), (0.70f + 0.22f * alphaFactor).coerceAtMost(0.95f)),
                        applyAlpha(0xFFECFEFF.toInt(), (0.64f + 0.20f * alphaFactor).coerceAtMost(0.92f))
                    ),
                    borderColor = applyAlpha(
                        if (highlighted) 0xFF0D9488.toInt() else 0xFF6366F1.toInt(),
                        if (highlighted) 0.36f else 0.22f
                    ),
                    topGlowColor = applyAlpha(0xFFFFFFFF.toInt(), 0.50f)
                )
            }
        }
    }

    private fun renderGlassContainerBitmap(
        widthPx: Int,
        heightPx: Int,
        cornerRadiusPx: Float,
        gradientColors: IntArray,
        borderColor: Int,
        topGlowColor: Int
    ): Bitmap {
        val bmp = Bitmap.createBitmap(widthPx.coerceAtLeast(2), heightPx.coerceAtLeast(2), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val strokePad = 2f
        val rect = RectF(strokePad, strokePad, widthPx - strokePad, heightPx - strokePad)

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, widthPx.toFloat(), heightPx.toFloat(),
                gradientColors,
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(rect, cornerRadiusPx, cornerRadiusPx, fillPaint)

        val sheenRect = RectF(strokePad, strokePad, widthPx - strokePad, heightPx * 0.45f)
        val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, 0f, sheenRect.bottom,
                intArrayOf(topGlowColor, 0x00FFFFFF),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.save()
        val clipPath = android.graphics.Path().apply {
            addRoundRect(rect, cornerRadiusPx, cornerRadiusPx, android.graphics.Path.Direction.CW)
        }
        canvas.clipPath(clipPath)
        canvas.drawRect(sheenRect, sheenPaint)
        canvas.restore()

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.6f
            color = borderColor
        }
        canvas.drawRoundRect(rect, cornerRadiusPx, cornerRadiusPx, borderPaint)
        return bmp
    }

    fun buildCountdownRingBitmap(
        daysRemaining: Long,
        px: Int = 180,
        isDark: Boolean = true
    ): Bitmap {
        val clampedDays = daysRemaining.coerceIn(0L, 30L)
        val key = "countdown_ring|$clampedDays|$px|$isDark"
        return getOrBuild(key) {
            val bmp = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            val strokeWidth = px * 0.105f
            val pad = strokeWidth / 2f + 6f
            val rect = RectF(pad, pad, px - pad, px - pad)

            val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                this.strokeWidth = strokeWidth
                color = if (isDark) {
                    android.graphics.Color.argb(68, 255, 255, 255)
                } else {
                    android.graphics.Color.argb(56, 15, 23, 42)
                }
                strokeCap = Paint.Cap.ROUND
            }
            canvas.drawArc(rect, 0f, 360f, false, trackPaint)

            val progressFraction = calculateThirtyDayRingFraction(daysRemaining)
            val sweepColors = intArrayOf(
                android.graphics.Color.parseColor("#FFFB923C"),
                android.graphics.Color.parseColor("#FFF43F5E"),
                android.graphics.Color.parseColor("#FFC084FC"),
                android.graphics.Color.parseColor("#FFFDE047")
            )
            if (progressFraction > 0f) {
                val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    this.strokeWidth = strokeWidth * 1.45f
                    strokeCap = Paint.Cap.ROUND
                    color = android.graphics.Color.argb(52, 251, 146, 60)
                }
                canvas.drawArc(rect, -90f, 360f * progressFraction, false, glowPaint)

                val sweepPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    this.strokeWidth = strokeWidth
                    strokeCap = Paint.Cap.ROUND
                    shader = SweepGradient(px / 2f, px / 2f, sweepColors, null)
                }
                canvas.drawArc(rect, -90f, 360f * progressFraction, false, sweepPaint)
            } else {
                // Today (0 days left): subtle top glowing pulse beacon while keeping 0% remaining arc
                val beaconPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.FILL
                    color = android.graphics.Color.parseColor("#FFF43F5E")
                }
                canvas.drawCircle(px / 2f, pad, strokeWidth * 0.62f, beaconPaint)
            }
            bmp
        }
    }

    fun renderProgressRingBitmap(
        fraction: Float,
        px: Int = 180,
        isDark: Boolean = true
    ): Bitmap {
        val clamped = fraction.coerceIn(0f, 1f)
        val pctBucket = (clamped * 100f).roundToInt()
        val key = "prog_ring|$pctBucket|$px|$isDark"
        return getOrBuild(key) {
            val bmp = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            val strokeWidth = px * 0.11f
            val pad = strokeWidth / 2f + 6f
            val rect = RectF(pad, pad, px - pad, px - pad)

            val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                this.strokeWidth = strokeWidth
                color = if (isDark) {
                    android.graphics.Color.argb(66, 255, 255, 255)
                } else {
                    android.graphics.Color.argb(48, 15, 23, 42)
                }
                strokeCap = Paint.Cap.ROUND
            }
            canvas.drawArc(rect, 0f, 360f, false, trackPaint)

            if (clamped > 0f) {
                val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    this.strokeWidth = strokeWidth * 1.45f
                    strokeCap = Paint.Cap.ROUND
                    color = android.graphics.Color.argb(56, 45, 212, 191)
                }
                canvas.drawArc(rect, -90f, 360f * clamped, false, glowPaint)

                val sweepPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    this.strokeWidth = strokeWidth
                    strokeCap = Paint.Cap.ROUND
                    shader = SweepGradient(
                        px / 2f,
                        px / 2f,
                        intArrayOf(
                            android.graphics.Color.parseColor("#FF2DD4BF"),
                            android.graphics.Color.parseColor("#FF38BDF8"),
                            android.graphics.Color.parseColor("#FFA855F7"),
                            android.graphics.Color.parseColor("#FF2DD4BF")
                        ),
                        null
                    )
                }
                canvas.drawArc(rect, -90f, 360f * clamped, false, sweepPaint)
            }
            bmp
        }
    }

    fun renderHorizontalProgressBarBitmap(
        fraction: Float,
        widthPx: Int = 360,
        heightPx: Int = 18,
        isDark: Boolean = true
    ): Bitmap {
        val clamped = fraction.coerceIn(0f, 1f)
        val pctBucket = (clamped * 100f).roundToInt()
        val key = "hbar|$pctBucket|$widthPx|$heightPx|$isDark"
        return getOrBuild(key) {
            val bmp = Bitmap.createBitmap(widthPx.coerceAtLeast(16), heightPx.coerceAtLeast(8), Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            val r = heightPx / 2f
            val trackRect = RectF(0f, 0f, widthPx.toFloat(), heightPx.toFloat())
            val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (isDark) {
                    android.graphics.Color.argb(64, 255, 255, 255)
                } else {
                    android.graphics.Color.argb(46, 15, 23, 42)
                }
            }
            canvas.drawRoundRect(trackRect, r, r, trackPaint)

            if (clamped > 0f) {
                val fillW = (widthPx * clamped).coerceAtLeast(heightPx.toFloat()).coerceAtMost(widthPx.toFloat())
                // Draw RTL fill anchored on right edge so progress visually grows from right in Persian UI
                val fillRect = RectF(widthPx - fillW, 0f, widthPx.toFloat(), heightPx.toFloat())
                val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        fillRect.left, 0f, fillRect.right, 0f,
                        intArrayOf(
                            android.graphics.Color.parseColor("#FFA855F7"),
                            android.graphics.Color.parseColor("#FF38BDF8"),
                            android.graphics.Color.parseColor("#FF2DD4BF")
                        ),
                        null,
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRoundRect(fillRect, r, r, fillPaint)
            }
            bmp
        }
    }

    /**
     * Renders text using the user's selected bundled [AppFont] (.ttf in res/font) onto a tightly
     * fitted cached Bitmap so Glance widgets visibly honor custom Persian fonts cleanly.
     */
    fun renderFontTextBitmap(
        context: Context,
        text: String,
        appFont: AppFont,
        textSizeSp: Float,
        colorArgb: Int,
        isBold: Boolean = false,
        maxWidthDp: Int = 220,
        maxLines: Int = 1,
        centered: Boolean = false
    ): Bitmap {
        val density = context.resources.displayMetrics.density.coerceAtLeast(1f)
        val scaledDensity = (context.resources.configuration.fontScale * density).coerceAtLeast(density)
        val maxWidthPx = (maxWidthDp * density).roundToInt().coerceAtLeast(32)
        val key = "txt|${appFont.name}|$isBold|${textSizeSp.roundToInt()}|$colorArgb|$maxWidthPx|$maxLines|$centered|$text"
        return getOrBuild(key) {
            val tf = resolveTypeface(context, appFont, isBold)
            val paint = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
                color = colorArgb
                textSize = textSizeSp * scaledDensity
                typeface = tf
            }
            val safeText = text.ifBlank { " " }
            val layout = StaticLayout.Builder.obtain(safeText, 0, safeText.length, paint, maxWidthPx)
                .setAlignment(if (centered) Layout.Alignment.ALIGN_CENTER else Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(0f, 1.0f)
                .setIncludePad(false)
                .setMaxLines(maxLines)
                .setEllipsize(TextUtils.TruncateAt.END)
                .setTextDirection(TextDirectionHeuristics.FIRSTSTRONG_RTL)
                .build()

            var maxLineW = 1
            for (i in 0 until layout.lineCount) {
                val w = ceil(layout.getLineWidth(i)).toInt()
                if (w > maxLineW) maxLineW = w
            }
            val outW = (maxLineW + 4).coerceIn(8, maxWidthPx)

            val finalLayout = if (outW < maxWidthPx) {
                StaticLayout.Builder.obtain(safeText, 0, safeText.length, paint, outW)
                    .setAlignment(if (centered) Layout.Alignment.ALIGN_CENTER else Layout.Alignment.ALIGN_NORMAL)
                    .setLineSpacing(0f, 1.0f)
                    .setIncludePad(false)
                    .setMaxLines(maxLines)
                    .setEllipsize(TextUtils.TruncateAt.END)
                    .setTextDirection(TextDirectionHeuristics.FIRSTSTRONG_RTL)
                    .build()
            } else {
                layout
            }
            val bmp = Bitmap.createBitmap(
                finalLayout.width.coerceAtLeast(4),
                finalLayout.height.coerceAtLeast(4),
                Bitmap.Config.ARGB_8888
            ).apply {
                this.density = context.resources.displayMetrics.densityDpi
            }
            val canvas = Canvas(bmp)
            finalLayout.draw(canvas)
            bmp
        }
    }

    private fun resolveTypeface(context: Context, appFont: AppFont, isBold: Boolean): Typeface {
        val resId = when (appFont) {
            AppFont.VAZIRMATN -> if (isBold) R.font.vazirmatn_bold else R.font.vazirmatn_medium
            AppFont.IBM_PLEX -> if (isBold) R.font.ibm_plex_sans_arabic_bold else R.font.ibm_plex_sans_arabic_medium
            AppFont.SAHEL -> if (isBold) R.font.sahel_bold else R.font.sahel_regular
            AppFont.SHABNAM -> if (isBold) R.font.shabnam_bold else R.font.shabnam_regular
        }
        return runCatching { ResourcesCompat.getFont(context, resId) }.getOrNull()
            ?: if (isBold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
    }

    private fun applyAlpha(argb: Int, factor: Float): Int {
        val baseAlpha = (argb ushr 24) and 0xFF
        val outAlpha = (baseAlpha * factor).toInt().coerceIn(0, 255)
        return (outAlpha shl 24) or (argb and 0x00FFFFFF)
    }

    fun formatPercentLabel(opacityPercent: Int, usePersianDigits: Boolean = true): String =
        "${DigitFormatter.formatNumber(opacityPercent, usePersianDigits)}٪"
}

/**
 * Helper to place an icon & text line pinned physically to the RIGHT edge of a widget card
 * regardless of whether the host Android launcher runs in Persian (RTL) or English (LTR).
 */
fun physicalRightHorizontalAlignment(isSystemRtl: Boolean): Alignment.Horizontal =
    if (isSystemRtl) Alignment.Start else Alignment.End

fun physicalRightTextAlign(): TextAlign = TextAlign.Right

@Composable
fun RowScope.physicalRtlSpacerIfNeeded(isSystemRtl: Boolean) {
    if (!isSystemRtl) {
        Spacer(modifier = GlanceModifier.defaultWeight())
    }
}

@Composable
fun RowScope.physicalRtlTrailingSpacerIfNeeded(isSystemRtl: Boolean) {
    if (isSystemRtl) {
        Spacer(modifier = GlanceModifier.defaultWeight())
    }
}

fun rtlOrderedPairPadding(): androidx.compose.ui.unit.Dp = 4.dp

val ExamTextPrimary = Color.White
val ExamTextWarm = Color(0xFFFFEDD5)
val ExamTextGold = Color(0xFFFDE68A)
val ExamTextMuted = Color(0xFFE9D5FF)
