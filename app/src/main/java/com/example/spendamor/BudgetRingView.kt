package com.example.spendamor

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.util.AttributeSet
import android.util.Log
import android.view.View

/**
 * Donut-ring indicator showing total month spending vs total max budget.
 *
 * The arc spans 270° (a ¾ circle, open at the bottom).  The fill arc is
 * colour-coded by health:
 *   ≤ 80 %  → emerald (comfortable)
 *   81–100 % → amber  (approaching limit)
 *   > 100 %  → rose   (over budget)
 *
 * Set [spent] and [totalBudget] to update the view.
 */
class BudgetRingView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    var spent: Double = 0.0
        set(value) {
            Log.d(TAG, "spent updated: R${"%.2f".format(value)}")
            field = value
            invalidate()
        }

    var totalBudget: Double = 0.0
        set(value) {
            Log.d(TAG, "totalBudget updated: R${"%.2f".format(value)}")
            field = value
            invalidate()
        }

    private val dp = context.resources.displayMetrics.density

    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color       = Color.parseColor("#EDE9FE")
        style       = Paint.Style.STROKE
        strokeCap   = Paint.Cap.ROUND
    }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style     = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val pctPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color     = Color.parseColor("#1E1B4B")
        textAlign = Paint.Align.CENTER
        typeface  = Typeface.DEFAULT_BOLD
    }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color     = Color.parseColor("#9CA3AF")
        textAlign = Paint.Align.CENTER
    }

    companion object { private const val TAG = "BudgetRingView" }

    private val START_ANGLE = 135f
    private val SWEEP_MAX   = 270f

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val desired = (160 * dp).toInt()
        val w = resolveSize(desired, widthMeasureSpec)
        setMeasuredDimension(w, w)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        val strokeW = 18f * dp
        trackPaint.strokeWidth = strokeW
        fillPaint.strokeWidth  = strokeW

        val inset = strokeW / 2f + 4f * dp
        val oval  = RectF(inset, inset, width - inset, height - inset)

        canvas.drawArc(oval, START_ANGLE, SWEEP_MAX, false, trackPaint)

        val pct   = if (totalBudget > 0) (spent / totalBudget).coerceAtLeast(0.0) else 0.0
        val sweep = (SWEEP_MAX * pct.coerceAtMost(1.0)).toFloat()

        fillPaint.color = when {
            totalBudget <= 0 -> Color.parseColor("#9CA3AF")
            pct > 1.0        -> Color.parseColor("#F43F5E")
            pct > 0.8        -> Color.parseColor("#F59E0B")
            else             -> Color.parseColor("#10B981")
        }
        if (sweep > 0f) canvas.drawArc(oval, START_ANGLE, sweep, false, fillPaint)

        val cx = width / 2f
        val cy = height / 2f

        pctPaint.textSize = 26f * dp
        val pctText = if (totalBudget > 0) "${(pct * 100).toInt()}%" else "—"
        canvas.drawText(pctText, cx, cy + 8f * dp, pctPaint)

        labelPaint.textSize = 10f * dp
        canvas.drawText("of budget", cx, cy + 24f * dp, labelPaint)
    }
}
