package ir.gyahban.app

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView

// ---- پالت (ui-ux-pro-max Organic Biophilic) ----
val C_GREEN = Color.parseColor("#15803D")
val C_GREEN2 = Color.parseColor("#059669")
val C_AMBER = Color.parseColor("#D97706")
val C_AMBER_BG = Color.parseColor("#FFFBEB")
val C_RED = Color.parseColor("#DC2626")
val C_RED_BG = Color.parseColor("#FEF2F2")
val C_BG = Color.parseColor("#F0FDF4")
val C_CARD = Color.WHITE
val C_INK = Color.parseColor("#0F172A")
val C_MUTED = Color.parseColor("#475569")
val C_FAINT = Color.parseColor("#94A3B8")
val C_BORDER = Color.parseColor("#E2EFE7")
val C_SOFT = Color.parseColor("#F0F7F3")
val C_GREEN_BG = Color.parseColor("#ECFDF5")

// ---- اسکیل تایپوگرافی (3 سایز بدنه: ۱۲/۱۴/۱۶ + تیتر ۲۰/۲۴) ----
const val TS_XS = 12f
const val TS_S = 14f
const val TS_M = 16f
const val TS_L = 20f
const val TS_XL = 24f

// ---- اسکیل فاصله (از MASTER: ۴/۸/۱۶/۲۴/۳۲) ----
const val SP_XS = 6
const val SP_S = 8
const val SP_M = 16
const val SP_L = 24
const val SP_XL = 32

fun fReg(ctx: Context): Typeface = Typeface.createFromAsset(ctx.assets, "fonts/regular.ttf")
fun fMed(ctx: Context): Typeface = Typeface.createFromAsset(ctx.assets, "fonts/medium.ttf")
fun fBold(ctx: Context): Typeface = Typeface.createFromAsset(ctx.assets, "fonts/bold.ttf")

fun dp(ctx: Context, v: Int): Int = (v * ctx.resources.displayMetrics.density).toInt()

fun tvFa(ctx: Context, text: String, sp: Float, color: Int, bold: Boolean = false): TextView {
    val t = TextView(ctx)
    t.text = text
    t.textSize = sp
    t.setTextColor(color)
    t.typeface = if (bold) fBold(ctx) else fMed(ctx)
    t.layoutDirection = View.LAYOUT_DIRECTION_RTL
    t.includeFontPadding = false
    return t
}

/**
 * متن لاتین/نام علمی: جهت متن LTR (تا لاتین درست خوانده شود) ولی تراز به لبه راست،
 * مثل متن فارسی — چون در طراحی RTL همه متن‌ها باید از راست شروع شوند.
 */
fun tvLat(ctx: Context, text: String, sp: Float, color: Int, bold: Boolean = false): TextView {
    val t = tvFa(ctx, text, sp, color, bold)
    t.layoutDirection = View.LAYOUT_DIRECTION_LTR
    t.gravity = Gravity.RIGHT
    return t
}

fun roundBg(ctx: Context, color: Int, radiusDp: Int): android.graphics.drawable.GradientDrawable {
    val g = android.graphics.drawable.GradientDrawable()
    g.setColor(color)
    g.cornerRadius = dp(ctx, radiusDp).toFloat()
    return g
}

fun roundStroke(ctx: Context, color: Int, radiusDp: Int, strokeColor: Int): android.graphics.drawable.GradientDrawable {
    val g = roundBg(ctx, color, radiusDp)
    g.setStroke(dp(ctx, 1), strokeColor)
    return g
}

/** leaf line icon (Phosphor-style outline), drawn on Canvas — no emoji */
class LeafIconView(ctx: Context, private val style: Int = 0) : View(ctx) {
    override fun onDraw(c: Canvas) {
        super.onDraw(c)
        val w = width.toFloat(); val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        c.save()
        val cx = w / 2f
        val dark = Color.parseColor("#15803D")
        val light = Color.parseColor("#86EFAC")
        val stem = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = dark; strokeWidth = w * 0.045f + 1f
            style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND
        }
        val baseY = h * 0.82f
        val topY = h * 0.22f
        val mainPath = Path().apply {
            moveTo(cx, baseY)
            quadTo(cx + w * 0.02f, (baseY + topY) / 2, cx, topY)
        }
        c.drawPath(mainPath, stem)
        val n = when (style % 4) { 0 -> 4; 1 -> 5; 2 -> 3; else -> 6 }
        for (i in 0 until n) {
            val t = if (n > 1) i.toFloat() / (n - 1) else 0f
            val by = baseY - (baseY - topY) * (0.18f + 0.8f * t)
            val side = if (i % 2 == 0) -1f else 1f
            val len = w * (0.34f - 0.1f * t)
            val ang = side * (42f + t * 14f)
            c.save()
            c.translate(cx, by)
            c.rotate(ang)
            val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (i % 2 == 0) dark else Color.parseColor("#16A34A")
                style = Paint.Style.FILL
            }
            val lp = Path().apply {
                moveTo(0f, 0f)
                quadTo(len * 0.55f, -len * 0.42f, 0f, -len)
                quadTo(-len * 0.55f, -len * 0.42f, 0f, 0f)
                close()
            }
            c.drawPath(lp, fill)
            val vein = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = light; strokeWidth = len * 0.045f + 0.6f
                style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND
            }
            val vp = Path().apply {
                moveTo(0f, -len * 0.12f)
                quadTo(len * 0.04f, -len * 0.5f, 0f, -len * 0.9f)
            }
            c.drawPath(vp, vein)
            c.restore()
        }
        val len = w * 0.22f
        c.save()
        c.translate(cx, topY + len * 0.5f)
        c.rotate(if (style % 2 == 0) -6f else 6f)
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#16A34A"); style = Paint.Style.FILL
        }
        val lp = Path().apply {
            moveTo(0f, 0f)
            quadTo(len * 0.5f, -len * 0.42f, 0f, -len)
            quadTo(-len * 0.5f, -len * 0.42f, 0f, 0f)
            close()
        }
        c.drawPath(lp, fill)
        c.restore()
        // pot
        val potW = w * 0.4f
        val potTop = h * 0.82f
        val potPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#D97706") }
        val potPath = Path().apply {
            moveTo(cx - potW / 2, potTop)
            lineTo(cx + potW / 2, potTop)
            lineTo(cx + potW * 0.38f, h * 0.985f)
            quadTo(cx, h * 1.0f, cx - potW * 0.38f, h * 0.985f)
            close()
        }
        c.drawPath(potPath, potPaint)
        val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#B45309") }
        val rim = RectF(cx - potW * 0.58f, potTop - h * 0.045f, cx + potW * 0.58f, potTop + h * 0.015f)
        c.drawRoundRect(rim, h * 0.018f, h * 0.018f, rimPaint)
        c.restore()
    }
}

/** large decorative plant illustration for cards/empty states */
class PlantView(ctx: Context, private val seed: Int = 0) : View(ctx) {
    override fun onDraw(c: Canvas) {
        super.onDraw(c)
        val w = width.toFloat(); val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val cx = w / 2f
        val greens = intArrayOf(
            Color.parseColor("#15803D"), Color.parseColor("#16A34A"),
            Color.parseColor("#059669"), Color.parseColor("#22C55E")
        )
        val stem = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#15803D"); strokeWidth = w * 0.014f + 1f
            style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND
        }
        val baseY = h * 0.72f
        val topY = h * 0.30f
        val path = Path().apply {
            moveTo(cx, baseY)
            quadTo(cx + w * 0.015f, (baseY + topY) / 2, cx, topY)
        }
        c.drawPath(path, stem)
        val n = 5 + (kotlin.math.abs(seed) % 3)
        for (i in 0 until n) {
            val t = if (n > 1) i.toFloat() / (n - 1) else 0f
            val by = baseY - (baseY - topY) * (0.08f + 0.55f * t)
            val side = if (i % 2 == 0) -1f else 1f
            val len = w * (0.24f - 0.07f * t) * (1f + ((kotlin.math.abs(seed) + i) % 3) * 0.05f)
            c.save()
            c.translate(cx, by)
            c.rotate(side * (38f + t * 14f))
            val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = greens[i % greens.size]; style = Paint.Style.FILL
            }
            val lp = Path().apply {
                moveTo(0f, 0f)
                quadTo(len * 0.55f, -len * 0.44f, 0f, -len)
                quadTo(-len * 0.55f, -len * 0.44f, 0f, 0f)
                close()
            }
            c.drawPath(lp, fill)
            val vein = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#BBF7D0"); strokeWidth = len * 0.045f + 0.5f
                style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND
            }
            val vp = Path().apply {
                moveTo(0f, -len * 0.1f)
                quadTo(len * 0.05f, -len * 0.5f, 0f, -len * 0.9f)
            }
            c.drawPath(vp, vein)
            c.restore()
        }
        val len = w * 0.22f
        c.save()
        c.translate(cx, topY + len * 0.55f)
        c.rotate(if (seed % 2 == 0) -8f else 8f)
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#16A34A"); style = Paint.Style.FILL
        }
        val lp = Path().apply {
            moveTo(0f, 0f)
            quadTo(len * 0.5f, -len * 0.44f, 0f, -len)
            quadTo(-len * 0.5f, -len * 0.44f, 0f, 0f)
            close()
        }
        c.drawPath(lp, fill)
        c.restore()
        val potW = w * 0.34f
        val potTop = h * 0.74f
        val potPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#D97706") }
        val pp = Path().apply {
            moveTo(cx - potW / 2, potTop)
            lineTo(cx + potW / 2, potTop)
            lineTo(cx + potW * 0.38f, potTop + h * 0.2f)
            quadTo(cx, potTop + h * 0.22f, cx - potW * 0.38f, potTop + h * 0.2f)
            close()
        }
        c.drawPath(pp, potPaint)
        val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#B45309") }
        val rim = RectF(cx - potW * 0.58f, potTop - h * 0.045f, cx + potW * 0.58f, potTop + h * 0.016f)
        c.drawRoundRect(rim, h * 0.016f, h * 0.016f, rimPaint)
        val soilPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#78350F") }
        val soil = RectF(cx - potW * 0.5f, potTop - h * 0.036f, cx + potW * 0.5f, potTop - h * 0.012f)
        c.drawRoundRect(soil, h * 0.01f, h * 0.01f, soilPaint)
    }
}

fun cardView(ctx: Context): LinearLayout {
    val l = LinearLayout(ctx)
    l.orientation = LinearLayout.VERTICAL
    l.background = roundBg(ctx, C_CARD, 20)
    l.elevation = dp(ctx, 1).toFloat()
    l.clipChildren = true
    l.clipToPadding = false
    return l
}

fun pressScale(ctx: Context, v: View) {
    v.setOnTouchListener { view, ev ->
        when (ev.action) {
            android.view.MotionEvent.ACTION_DOWN ->
                view.animate().scaleX(0.97f).scaleY(0.97f).setDuration(110).start()
            android.view.MotionEvent.ACTION_UP, android.view.MotionEvent.ACTION_CANCEL ->
                view.animate().scaleX(1f).scaleY(1f).setDuration(160).start()
        }
        false
    }
}
