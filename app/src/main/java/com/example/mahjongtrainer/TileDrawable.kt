package com.example.mahjongtrainer

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import kotlin.math.max

/**
 * 麻雀牌を1枚描く Drawable。画像ファイルを持たず、その場で描くので
 * どの解像度でもぼやけず、APKも小さいまま。
 *
 * 描画は牌の短辺を基準にした相対座標で行うので、bounds に好きな大きさを入れてよい。
 * 縦横比は 3:4 を想定している。
 */
class TileDrawable(private val tile: Int) : Drawable() {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.DEFAULT_BOLD
        textAlign = Paint.Align.CENTER
    }
    private val rect = RectF()

    override fun draw(canvas: Canvas) {
        val b = bounds
        val w = b.width().toFloat()
        val h = b.height().toFloat()
        if (w <= 0f || h <= 0f) return
        val left = b.left.toFloat()
        val top = b.top.toFloat()

        drawFace(canvas, left, top, w, h)

        // 絵柄を描く内側の領域
        val ix = left + w * 0.13f
        val iy = top + h * 0.09f
        val iw = w - w * 0.26f
        val ih = h - h * 0.18f

        when {
            tile < 9 -> drawCharacter(canvas, tile + 1, ix, iy, iw, ih)
            tile < 18 -> drawCircles(canvas, tile - 9 + 1, ix, iy, iw, ih)
            tile < 27 -> drawBamboo(canvas, tile - 18 + 1, ix, iy, iw, ih)
            else -> drawHonor(canvas, tile - 27, ix, iy, iw, ih)
        }
    }

    /** 牌の下地（象牙色の角丸＋枠＋下側の影） */
    private fun drawFace(canvas: Canvas, left: Float, top: Float, w: Float, h: Float) {
        val stroke = max(1f, w * 0.035f)
        val radius = w * 0.14f
        rect.set(left + stroke / 2f, top + stroke / 2f, left + w - stroke / 2f, top + h - stroke / 2f)

        paint.style = Paint.Style.FILL
        paint.color = IVORY
        canvas.drawRoundRect(rect, radius, radius, paint)

        paint.style = Paint.Style.STROKE
        paint.strokeWidth = stroke
        paint.color = BORDER
        canvas.drawRoundRect(rect, radius, radius, paint)

        paint.color = SHADOW
        paint.strokeWidth = max(1f, h * 0.015f)
        canvas.drawLine(left + w * 0.12f, top + h - stroke, left + w * 0.88f, top + h - stroke, paint)

        paint.style = Paint.Style.FILL
    }

    /** 萬子: 上に漢数字（青）、下に「萬」（赤） */
    private fun drawCharacter(canvas: Canvas, n: Int, ix: Float, iy: Float, iw: Float, ih: Float) {
        val cx = ix + iw / 2f
        centerText(canvas, NUMERALS[n - 1], cx, iy, iy + ih * 0.50f, ih * 0.46f, BLUE)
        centerText(canvas, "萬", cx, iy + ih * 0.48f, iy + ih, ih * 0.44f, RED)
    }

    /** 筒子 */
    private fun drawCircles(canvas: Canvas, n: Int, ix: Float, iy: Float, iw: Float, ih: Float) {
        val table = PIN[n - 1]
        var i = 0
        while (i < table.size) {
            val color = if (isRedCircle(n, i / 3)) RED else BLUE
            circle(canvas, ix + iw * table[i], iy + ih * table[i + 1], iw * table[i + 2], color)
            i += 3
        }
    }

    /** 索子 */
    private fun drawBamboo(canvas: Canvas, n: Int, ix: Float, iy: Float, iw: Float, ih: Float) {
        val table = SOU[n - 1]
        var i = 0
        while (i < table.size) {
            val color = if (isRedStick(n, i / 4)) RED else GREEN
            stick(
                canvas,
                ix + iw * table[i], iy + ih * table[i + 1],
                iw * table[i + 2], ih * table[i + 3],
                color
            )
            i += 4
        }
    }

    /** 字牌。白は枠だけ描く。 */
    private fun drawHonor(canvas: Canvas, index: Int, ix: Float, iy: Float, iw: Float, ih: Float) {
        if (index == 4) { // 白
            val m = iw * 0.12f
            rect.set(ix + m, iy + ih * 0.10f, ix + iw - m, iy + ih * 0.90f)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = max(2f, iw * 0.07f)
            paint.color = BLUE
            canvas.drawRoundRect(rect, iw * 0.10f, iw * 0.10f, paint)
            paint.style = Paint.Style.FILL
            return
        }
        val color = when (index) {
            5 -> GREEN   // 發
            6 -> RED     // 中
            else -> DARK // 東南西北
        }
        centerText(canvas, HONORS[index], ix + iw / 2f, iy, iy + ih, ih * 0.70f, color)
    }

    private fun circle(canvas: Canvas, cx: Float, cy: Float, r: Float, color: Int) {
        paint.color = color
        canvas.drawCircle(cx, cy, r, paint)
        paint.color = IVORY
        canvas.drawCircle(cx, cy, r * 0.55f, paint)
        paint.color = color
        canvas.drawCircle(cx, cy, r * 0.22f, paint)
    }

    private fun stick(canvas: Canvas, cx: Float, cy: Float, sw: Float, sh: Float, color: Int) {
        paint.color = color
        rect.set(cx - sw / 2f, cy - sh / 2f, cx + sw / 2f, cy + sh / 2f)
        canvas.drawRoundRect(rect, sw * 0.45f, sw * 0.45f, paint)

        // 竹の節
        paint.color = IVORY
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = max(1f, sh * 0.07f)
        for (f in NODE_POSITIONS) {
            val y = cy - sh / 2f + sh * f
            canvas.drawLine(cx - sw * 0.42f, y, cx + sw * 0.42f, y, paint)
        }
        paint.style = Paint.Style.FILL
    }

    private fun centerText(
        canvas: Canvas, text: String, cx: Float,
        top: Float, bottom: Float, size: Float, color: Int
    ) {
        textPaint.textSize = size
        textPaint.color = color
        val fm = textPaint.fontMetrics
        val y = (top + bottom) / 2f - (fm.ascent + fm.descent) / 2f
        canvas.drawText(text, cx, y, textPaint)
    }

    override fun setAlpha(alpha: Int) {
        paint.alpha = alpha
        textPaint.alpha = alpha
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        paint.colorFilter = colorFilter
        textPaint.colorFilter = colorFilter
    }

    @Suppress("OVERRIDE_DEPRECATION")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT

    override fun getIntrinsicWidth(): Int = 90
    override fun getIntrinsicHeight(): Int = 120

    companion object {
        private val IVORY = Color.rgb(253, 251, 243)
        private val BORDER = Color.rgb(140, 136, 124)
        private val SHADOW = Color.rgb(214, 208, 192)
        private val BLUE = Color.rgb(27, 61, 124)
        private val RED = Color.rgb(178, 34, 34)
        private val GREEN = Color.rgb(21, 110, 58)
        private val DARK = Color.rgb(40, 40, 44)

        private val NUMERALS = arrayOf("一", "二", "三", "四", "五", "六", "七", "八", "九")
        private val HONORS = arrayOf("東", "南", "西", "北", "白", "發", "中")
        private val NODE_POSITIONS = floatArrayOf(0.32f, 0.68f)

        /** 1筒の中心と5筒の真ん中は赤 */
        private fun isRedCircle(n: Int, i: Int): Boolean =
            (n == 1 && i == 0) || (n == 5 && i == 2)

        /** 5索の真ん中と7索の一番上は赤 */
        private fun isRedStick(n: Int, i: Int): Boolean =
            (n == 5 && i == 2) || (n == 7 && i == 0)

        /** 筒子の配置: 3個ずつ [中心x, 中心y, 半径]（内側領域に対する比率） */
        private val PIN = arrayOf(
            floatArrayOf(0.50f, 0.50f, 0.30f),
            floatArrayOf(0.50f, 0.24f, 0.165f, 0.50f, 0.76f, 0.165f),
            floatArrayOf(0.22f, 0.18f, 0.155f, 0.50f, 0.50f, 0.155f, 0.78f, 0.82f, 0.155f),
            floatArrayOf(
                0.27f, 0.25f, 0.165f, 0.73f, 0.25f, 0.165f,
                0.27f, 0.75f, 0.165f, 0.73f, 0.75f, 0.165f
            ),
            floatArrayOf(
                0.24f, 0.21f, 0.145f, 0.76f, 0.21f, 0.145f, 0.50f, 0.50f, 0.145f,
                0.24f, 0.79f, 0.145f, 0.76f, 0.79f, 0.145f
            ),
            floatArrayOf(
                0.28f, 0.17f, 0.135f, 0.72f, 0.17f, 0.135f,
                0.28f, 0.50f, 0.135f, 0.72f, 0.50f, 0.135f,
                0.28f, 0.83f, 0.135f, 0.72f, 0.83f, 0.135f
            ),
            floatArrayOf(
                0.22f, 0.13f, 0.115f, 0.50f, 0.22f, 0.115f, 0.78f, 0.31f, 0.115f,
                0.29f, 0.63f, 0.125f, 0.71f, 0.63f, 0.125f,
                0.29f, 0.88f, 0.125f, 0.71f, 0.88f, 0.125f
            ),
            floatArrayOf(
                0.30f, 0.12f, 0.11f, 0.70f, 0.12f, 0.11f,
                0.30f, 0.37f, 0.11f, 0.70f, 0.37f, 0.11f,
                0.30f, 0.63f, 0.11f, 0.70f, 0.63f, 0.11f,
                0.30f, 0.88f, 0.11f, 0.70f, 0.88f, 0.11f
            ),
            floatArrayOf(
                0.19f, 0.17f, 0.125f, 0.50f, 0.17f, 0.125f, 0.81f, 0.17f, 0.125f,
                0.19f, 0.50f, 0.125f, 0.50f, 0.50f, 0.125f, 0.81f, 0.50f, 0.125f,
                0.19f, 0.83f, 0.125f, 0.50f, 0.83f, 0.125f, 0.81f, 0.83f, 0.125f
            )
        )

        /** 索子の配置: 4個ずつ [中心x, 中心y, 幅, 高さ]（内側領域に対する比率） */
        private val SOU = arrayOf(
            floatArrayOf(0.50f, 0.50f, 0.32f, 0.82f),
            floatArrayOf(0.50f, 0.26f, 0.24f, 0.40f, 0.50f, 0.74f, 0.24f, 0.40f),
            floatArrayOf(
                0.50f, 0.20f, 0.22f, 0.34f,
                0.28f, 0.72f, 0.22f, 0.34f, 0.72f, 0.72f, 0.22f, 0.34f
            ),
            floatArrayOf(
                0.28f, 0.26f, 0.22f, 0.40f, 0.72f, 0.26f, 0.22f, 0.40f,
                0.28f, 0.74f, 0.22f, 0.40f, 0.72f, 0.74f, 0.22f, 0.40f
            ),
            floatArrayOf(
                0.24f, 0.22f, 0.20f, 0.34f, 0.76f, 0.22f, 0.20f, 0.34f,
                0.50f, 0.50f, 0.20f, 0.34f,
                0.24f, 0.78f, 0.20f, 0.34f, 0.76f, 0.78f, 0.20f, 0.34f
            ),
            floatArrayOf(
                0.28f, 0.17f, 0.20f, 0.27f, 0.72f, 0.17f, 0.20f, 0.27f,
                0.28f, 0.50f, 0.20f, 0.27f, 0.72f, 0.50f, 0.20f, 0.27f,
                0.28f, 0.83f, 0.20f, 0.27f, 0.72f, 0.83f, 0.20f, 0.27f
            ),
            floatArrayOf(
                0.50f, 0.13f, 0.20f, 0.22f,
                0.28f, 0.40f, 0.20f, 0.22f, 0.72f, 0.40f, 0.20f, 0.22f,
                0.28f, 0.64f, 0.20f, 0.22f, 0.72f, 0.64f, 0.20f, 0.22f,
                0.28f, 0.88f, 0.20f, 0.22f, 0.72f, 0.88f, 0.20f, 0.22f
            ),
            floatArrayOf(
                0.30f, 0.12f, 0.19f, 0.21f, 0.70f, 0.12f, 0.19f, 0.21f,
                0.30f, 0.37f, 0.19f, 0.21f, 0.70f, 0.37f, 0.19f, 0.21f,
                0.30f, 0.63f, 0.19f, 0.21f, 0.70f, 0.63f, 0.19f, 0.21f,
                0.30f, 0.88f, 0.19f, 0.21f, 0.70f, 0.88f, 0.19f, 0.21f
            ),
            floatArrayOf(
                0.19f, 0.17f, 0.18f, 0.28f, 0.50f, 0.17f, 0.18f, 0.28f, 0.81f, 0.17f, 0.18f, 0.28f,
                0.19f, 0.50f, 0.18f, 0.28f, 0.50f, 0.50f, 0.18f, 0.28f, 0.81f, 0.50f, 0.18f, 0.28f,
                0.19f, 0.83f, 0.18f, 0.28f, 0.50f, 0.83f, 0.18f, 0.28f, 0.81f, 0.83f, 0.18f, 0.28f
            )
        )
    }
}
