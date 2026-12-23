package com.ecochallenge.app.ui.widget

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.util.AttributeSet
import android.view.View
import android.view.animation.DecelerateInterpolator
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import com.ecochallenge.app.R
import com.ecochallenge.app.util.UiKit
import kotlin.math.min

/** Couronne de feuilles : chaque feuille pousse avec la progression vers le niveau suivant. */
class LeafRingView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {
    private var shown = 0f
    private var target = 0f
    private var animator: ValueAnimator? = null
    private val leaf = Path()
    private val grown = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ContextCompat.getColor(context, R.color.emerald_mint) }
    private val crowned = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ContextCompat.getColor(context, R.color.emerald_gold) }
    private val dormant = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ContextCompat.getColor(context, R.color.colorHeroTrack) }
    private val disc = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ContextCompat.getColor(context, R.color.colorHeroChip) }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.colorOnHero)
        textAlign = Paint.Align.CENTER
        typeface = ResourcesCompat.getFont(context, R.font.manrope_bold)
    }

    var label: String = ""
        set(value) { field = value; invalidate() }

    /** @param fraction progression réelle dans le niveau courant, entre 0 et 1. */
    fun setProgress(fraction: Float) {
        val next = fraction.coerceIn(0f, 1f)
        if (next == target) return
        target = next
        animator?.cancel()
        if (UiKit.isReducedMotion(context) || !isShown) {
            shown = next
            invalidate()
            return
        }
        animator = ValueAnimator.ofFloat(shown, next).apply {
            duration = 250
            interpolator = DecelerateInterpolator()
            addUpdateListener { shown = it.animatedValue as Float; invalidate() }
            start()
        }
    }

    override fun onDetachedFromWindow() {
        animator?.cancel()
        shown = target
        super.onDetachedFromWindow()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        val size = min(w, h).toFloat()
        val length = size * 0.135f
        val half = size * 0.047f
        leaf.reset()
        leaf.moveTo(0f, 0f)
        leaf.cubicTo(half * 1.5f, -length * 0.25f, half * 1.2f, -length * 0.75f, 0f, -length)
        leaf.cubicTo(-half * 1.2f, -length * 0.75f, -half * 1.5f, -length * 0.25f, 0f, 0f)
        leaf.close()
    }

    override fun onDraw(canvas: Canvas) {
        val size = min(width, height).toFloat()
        val cx = width / 2f
        val cy = height / 2f
        val innerRadius = size * 0.355f
        canvas.drawCircle(cx, cy, size * 0.32f, disc)
        val filled = shown * LEAVES
        for (index in 0 until LEAVES) {
            canvas.save()
            canvas.rotate(index * 360f / LEAVES, cx, cy)
            canvas.translate(cx, cy - innerRadius)
            canvas.rotate(24f)
            canvas.drawPath(leaf, dormant)
            val growth = (filled - index).coerceIn(0f, 1f)
            if (growth > 0f) {
                canvas.scale(growth, growth)
                canvas.drawPath(leaf, if (index == LEAVES - 1) crowned else grown)
            }
            canvas.restore()
        }
        if (label.isNotEmpty()) {
            text.textSize = size * if (label.length > 2) 0.17f else 0.23f
            canvas.drawText(label, cx, cy - (text.ascent() + text.descent()) / 2f, text)
        }
    }

    private companion object { const val LEAVES = 24 }
}
