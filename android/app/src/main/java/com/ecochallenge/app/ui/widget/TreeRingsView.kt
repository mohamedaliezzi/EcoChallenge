package com.ecochallenge.app.ui.widget

import android.content.Context
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import com.ecochallenge.app.R
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/** Coupe de tronc : un cerne par action validée par la modération, jusqu'à [MAX_RINGS] cernes dessinés. */
class TreeRingsView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {
    private val density = resources.displayMetrics.density
    private val mint = ContextCompat.getColor(context, R.color.emerald_mint)
    private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val core = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = mint }
    private val seed = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.5f * density
        color = ColorUtils.setAlphaComponent(mint, 130)
        pathEffect = DashPathEffect(floatArrayOf(4f * density, 5f * density), 0f)
    }

    var count: Int = 0
        set(value) { field = value.coerceAtLeast(0); invalidate() }

    override fun onDraw(canvas: Canvas) {
        val cx = width / 2f
        val cy = height / 2f
        val outer = min(width, height) / 2f * 0.9f
        canvas.drawCircle(cx, cy, 4f * density, core)
        if (count == 0) {
            canvas.drawPath(ringPath(cx, cy, outer * 0.55f, 0), seed)
            return
        }
        val rings = count.coerceAtMost(MAX_RINGS)
        val gap = min(outer / rings, 24f * density)
        for (index in 1..rings) {
            // Le dernier cerne, le plus récent, est le plus lumineux.
            val newest = index == rings
            ring.strokeWidth = (if (newest) 3f else 1.2f + (index % 3) * 0.6f) * density
            ring.color = ColorUtils.setAlphaComponent(mint, if (newest) 255 else 90 + 110 * index / rings)
            canvas.drawPath(ringPath(cx, cy, gap * index, index), ring)
        }
    }

    private fun ringPath(cx: Float, cy: Float, radius: Float, index: Int) = Path().apply {
        for (step in 0..72) {
            val angle = step * 2f * PI.toFloat() / 72
            val wobble = 1f + 0.035f * sin(angle * 3 + index * 0.18f) + 0.02f * sin(angle * 5 + 1.3f)
            val x = cx + cos(angle) * radius * wobble
            val y = cy + sin(angle) * radius * wobble
            if (step == 0) moveTo(x, y) else lineTo(x, y)
        }
        close()
    }

    companion object { const val MAX_RINGS = 24 }
}
