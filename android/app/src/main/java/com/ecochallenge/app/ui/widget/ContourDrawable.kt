package com.ecochallenge.app.ui.widget

import android.content.Context
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.drawable.Drawable
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import com.ecochallenge.app.R
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Relief en courbes de niveau, signature visuelle d'EcoChallenge.
 * La graine fixe le dessin : un même défi garde toujours le même paysage.
 */
class ContourDrawable(
    context: Context,
    seed: Long,
    private val backgroundColor: Int = ContextCompat.getColor(context, R.color.colorHero),
    lineColor: Int = ContextCompat.getColor(context, R.color.emerald_mint)
) : Drawable() {
    private val density = context.resources.displayMetrics.density
    private val random = kotlin.random.Random(seed)
    private val focusX = 0.68f + random.nextFloat() * 0.3f
    private val focusY = random.nextFloat() * 0.5f
    private val phases = FloatArray(HARMONICS) { random.nextFloat() * 2f * PI.toFloat() }
    private val lines = mutableListOf<Path>()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = density
        color = ColorUtils.setAlphaComponent(lineColor, 38)
    }
    private val strongPaint = Paint(paint).apply {
        strokeWidth = 1.4f * density
        color = ColorUtils.setAlphaComponent(lineColor, 72)
    }

    override fun onBoundsChange(bounds: Rect) {
        lines.clear()
        if (bounds.isEmpty) return
        val cx = bounds.left + bounds.width() * focusX
        val cy = bounds.top + bounds.height() * focusY
        val reach = hypot(bounds.width().toFloat(), bounds.height().toFloat())
        var radius = 14f * density
        while (radius < reach) {
            lines += contour(cx, cy, radius)
            radius += 15f * density
        }
    }

    private fun contour(cx: Float, cy: Float, radius: Float) = Path().apply {
        for (step in 0..STEPS) {
            val angle = step * 2f * PI.toFloat() / STEPS
            var distortion = 1f
            for (h in 0 until HARMONICS) {
                distortion += sin(angle * (h + 2) + phases[h] + radius / (90f * density)) * 0.09f / (h + 1)
            }
            val x = cx + cos(angle) * radius * distortion * 1.25f
            val y = cy + sin(angle) * radius * distortion
            if (step == 0) moveTo(x, y) else lineTo(x, y)
        }
        close()
    }

    override fun draw(canvas: Canvas) {
        val save = canvas.save()
        canvas.clipRect(bounds)
        canvas.drawColor(backgroundColor)
        // Une courbe maîtresse toutes les cinq lignes, comme sur une carte topographique.
        lines.forEachIndexed { index, path -> canvas.drawPath(path, if (index % 5 == 2) strongPaint else paint) }
        canvas.restoreToCount(save)
    }

    override fun setAlpha(alpha: Int) = Unit
    override fun setColorFilter(colorFilter: ColorFilter?) = Unit
    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.OPAQUE

    private companion object {
        const val STEPS = 96
        const val HARMONICS = 4
    }
}
