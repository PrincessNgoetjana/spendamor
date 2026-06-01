package com.example.spendamor

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.util.AttributeSet
import android.util.Log
import android.view.View

/**
 * Custom bar-chart view used on the Analytics screen ([GraphActivity]).
 *
 * Renders one vertical bar per [BarEntry], with:
 *   - A colour-coded fill (emerald / amber / rose) based on the entry's budget status.
 *   - Per-bar horizontal dashed goal lines scoped to each bar's width:
 *       amber dashed line = min-goal threshold
 *       rose  dashed line = max-goal threshold
 *   - Category labels rotated -42° so longer names fit without overlapping.
 *   - Amount callouts above each bar, coloured to match the bar.
 *   - A Y-axis with four grid lines and right-aligned labels.
 *
 * The Y-axis ceiling is set to maxDataValue × 1.2 (20 % headroom) so bars do not
 * touch the top of the view and over-budget bars still have room to grow.
 *
 * Goal lines are intentionally scoped to each bar (not spanning the full chart width)
 * because goals are per-category — a chart-spanning line would imply a shared budget.
 */
class CategoryBarChartView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    companion object { private const val TAG = "CategoryBarChartView" }

    /**
     * One data point for the chart.
     *
     * [minGoal] and [maxGoal] are nullable — categories without a budget goal
     * simply render a plain bar with no goal lines.
     */
    data class BarEntry(
        val label:   String,
        val amount:  Double,
        val minGoal: Double?,
        val maxGoal: Double?
    )

    var bars: List<BarEntry> = emptyList()
        set(value) {
            Log.d(TAG, "bars updated: ${value.size} entr${if (value.size == 1) "y" else "ies"}")
            field = value
            invalidate()
        }

    private val dp = context.resources.displayMetrics.density

    // Vibrant palette — matches the app's colour scheme.  Cycles if there are more
    // categories than colours.
    private val palette = intArrayOf(
        Color.parseColor("#7C3AED"),
        Color.parseColor("#0EA5E9"),
        Color.parseColor("#10B981"),
        Color.parseColor("#F59E0B"),
        Color.parseColor("#4C1D95"),
        Color.parseColor("#0369A1"),
        Color.parseColor("#065F46"),
    )

    // ── Paints ────────────────────────────────────────────────────────────────
    private val gridPaint    = Paint(Paint.ANTI_ALIAS_FLAG)
    private val barPaint     = Paint(Paint.ANTI_ALIAS_FLAG)
    private val valuePaint   = Paint(Paint.ANTI_ALIAS_FLAG)
    private val labelPaint   = Paint(Paint.ANTI_ALIAS_FLAG)
    private val yLabelPaint  = Paint(Paint.ANTI_ALIAS_FLAG)
    private val minGoalPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val maxGoalPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val emptyPaint   = Paint(Paint.ANTI_ALIAS_FLAG)

    init {
        gridPaint.apply {
            color       = Color.parseColor("#E5E7EB")
            strokeWidth = dp
        }
        valuePaint.apply {
            textSize  = 9f * dp
            textAlign = Paint.Align.CENTER
            typeface  = Typeface.DEFAULT_BOLD
        }
        labelPaint.apply {
            color     = Color.parseColor("#6B7280")
            textSize  = 9f * dp
            textAlign = Paint.Align.RIGHT
        }
        yLabelPaint.apply {
            color     = Color.parseColor("#6B7280")
            textSize  = 9f * dp
            textAlign = Paint.Align.RIGHT
        }
        minGoalPaint.apply {
            color       = Color.parseColor("#F59E0B")   // amber — matches the app's budget-goal colour
            strokeWidth = 2.5f * dp
            style       = Paint.Style.STROKE
            // Dash pattern: 7 dp dash, 4 dp gap — visually distinct from the max line
            pathEffect  = DashPathEffect(floatArrayOf(7f * dp, 4f * dp), 0f)
        }
        maxGoalPaint.apply {
            color       = Color.parseColor("#F43F5E")   // rose — matches over-budget colour
            strokeWidth = 2.5f * dp
            style       = Paint.Style.STROKE
            pathEffect  = DashPathEffect(floatArrayOf(7f * dp, 4f * dp), 0f)
        }
        emptyPaint.apply {
            color     = Color.parseColor("#9CA3AF")
            textSize  = 13f * dp
            textAlign = Paint.Align.CENTER
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        if (bars.isEmpty()) {
            canvas.drawText("No expenses in this period", width / 2f, height / 2f, emptyPaint)
            return
        }

        // Chart area insets — padB is larger to accommodate rotated labels.
        val padL = 54f * dp
        val padR = 16f * dp
        val padT = 28f * dp
        val padB = 60f * dp

        val cL = padL
        val cR = width.toFloat() - padR
        val cT = padT
        val cB = height.toFloat() - padB
        val cW = cR - cL
        val cH = cB - cT

        // Y ceiling: highest value in the dataset (amount or either goal) + 20 % headroom.
        val dataMax = bars.maxOf { b ->
            maxOf(b.amount, b.maxGoal ?: 0.0, b.minGoal ?: 0.0)
        }
        val yMax = if (dataMax > 0) dataMax * 1.2 else 1.0

        // ── Grid lines + Y-axis labels ────────────────────────────────────────
        val gridSteps = 4
        for (i in 0..gridSteps) {
            val fraction = i.toFloat() / gridSteps
            val y        = cB - cH * fraction
            val value    = yMax * fraction
            canvas.drawLine(cL, y, cR, y, gridPaint)
            canvas.drawText("R${fmtY(value)}", cL - 5f * dp, y + 3.5f * dp, yLabelPaint)
        }

        // ── Bars ──────────────────────────────────────────────────────────────
        val slotW  = cW / bars.size
        val barW   = slotW * 0.58f   // bars occupy 58 % of the slot; the rest is spacing
        val radius = 7f * dp

        for ((i, bar) in bars.withIndex()) {
            val cx    = cL + slotW * i + slotW / 2f
            val left  = cx - barW / 2f
            val right = cx + barW / 2f

            // Colour based on goal status, falling back to the palette for bars without goals.
            val barColor = when {
                bar.maxGoal != null && bar.amount > bar.maxGoal ->
                    Color.parseColor("#F43F5E")   // rose  — over budget
                bar.minGoal != null && bar.amount < bar.minGoal ->
                    Color.parseColor("#9CA3AF")   // grey  — below minimum
                else ->
                    palette[i % palette.size]
            }

            val barH   = ((cH * (bar.amount / yMax)).toFloat()).coerceAtLeast(3f * dp)
            val barTop = cB - barH

            // Bar with rounded top corners (flat bottom against the baseline).
            barPaint.color = barColor
            canvas.drawRoundRect(RectF(left, barTop, right, cB), radius, radius, barPaint)
            // Fill the bottom-corner gaps so the bar looks flat at the baseline.
            canvas.drawRect(RectF(left, cB - radius, right, cB), barPaint)

            // Amount label above the bar.
            valuePaint.color = barColor
            canvas.drawText("R${fmtY(bar.amount)}", cx, barTop - 5f * dp, valuePaint)

            // Per-bar goal lines, extending 4 dp beyond each edge so they are legible
            // even when the bar is very narrow.
            val lineL = left  - 4f * dp
            val lineR = right + 4f * dp

            bar.minGoal?.let { minG ->
                if (minG > 0) {
                    val gy = cB - (cH * (minG / yMax)).toFloat()
                    canvas.drawLine(lineL, gy, lineR, gy, minGoalPaint)
                }
            }
            bar.maxGoal?.let { maxG ->
                if (maxG > 0) {
                    val gy = cB - (cH * (maxG / yMax)).toFloat()
                    canvas.drawLine(lineL, gy, lineR, gy, maxGoalPaint)
                }
            }

            // Rotated label: truncate to avoid overlap, then rotate -42° around the
            // baseline anchor so labels read diagonally below the bar.
            val maxLen    = when { bars.size <= 4 -> 11; bars.size <= 6 -> 8; else -> 6 }
            val labelText = bar.label.take(maxLen) + if (bar.label.length > maxLen) "…" else ""
            canvas.save()
            canvas.rotate(-42f, cx, cB + 10f * dp)
            labelPaint.textAlign = Paint.Align.RIGHT
            canvas.drawText(labelText, cx, cB + 10f * dp, labelPaint)
            canvas.restore()
        }
    }

    /**
     * Formats a Y-axis value compactly.
     * Values ≥ 1 000 are abbreviated ("1.5k") to prevent label overflow
     * in the narrow left margin.
     */
    private fun fmtY(v: Double): String = when {
        v >= 10_000 -> String.format("%.0fk", v / 1_000)
        v >= 1_000  -> String.format("%.1fk", v / 1_000)
        else        -> String.format("%.0f", v)
    }
}
