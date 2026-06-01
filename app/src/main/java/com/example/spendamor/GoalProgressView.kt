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
 * Stacked bar-indicator widget for the dashboard's "Budget progress" card.
 *
 * Renders one row per [Entry], where each row shows:
 *
 *   [Category Name]                     On track ✓
 *   [░░░░░░|▓▓▓▓▓▓▓▓▓▓▓▓▓▓|░░░░░░░░░░]
 *          R{min}          R{max}    R{amount}
 *
 * Track zones (drawn back-to-front):
 *   1. Light-purple background  — full bar width (0 → max × 1.35)
 *   2. Light-green goal zone    — from min to max (the "target band")
 *   3. Coloured spending fill   — from 0 to actual spending
 *
 * Fill colours:
 *   - Emerald  = spending within [min, max]  → on track
 *   - Amber    = spending below min goal     → under-spending
 *   - Rose     = spending above max goal     → over-budget
 *
 * Tick marks drawn over the fill:
 *   - White  = min goal boundary
 *   - Grey   = max goal boundary
 *
 * The view measures itself to exactly fit its entries ([onMeasure] returns
 * entries.size × ROW_H + 4 dp), so the parent card grows naturally.
 */
class GoalProgressView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    companion object { private const val TAG = "GoalProgressView" }

    /** Represents one category's spending against its budget goal. */
    data class Entry(
        val category: String,
        val amount:   Double,
        val minGoal:  Double,
        val maxGoal:  Double
    )

    var entries: List<Entry> = emptyList()
        set(value) {
            Log.d(TAG, "entries updated: ${value.size} entr${if (value.size == 1) "y" else "ies"}")
            field = value
            requestLayout()   // entries changing may change the view's height
            invalidate()
        }

    private val dp    = context.resources.displayMetrics.density
    private val ROW_H = 72f * dp   // vertical space allocated per row
    private val PAD_H = 14f * dp   // horizontal inset keeps content away from card edges

    // ── Status colours ────────────────────────────────────────────────────────
    private val colorEmerald  = Color.parseColor("#10B981")   // on track
    private val colorAmber    = Color.parseColor("#F59E0B")   // below minimum
    private val colorRose     = Color.parseColor("#F43F5E")   // over maximum
    private val colorTrack    = Color.parseColor("#EDE9FE")   // bar background
    private val colorGoalZone = Color.parseColor("#D1FAE5")   // target band highlight

    // ── Paints ────────────────────────────────────────────────────────────────
    private val namePaint    = Paint(Paint.ANTI_ALIAS_FLAG)
    private val statusPaint  = Paint(Paint.ANTI_ALIAS_FLAG)
    private val trackPaint   = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colorTrack }
    private val zonePaint    = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colorGoalZone }
    private val fillPaint    = Paint(Paint.ANTI_ALIAS_FLAG)
    private val minTickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color       = Color.WHITE
        strokeWidth = 1.5f * dp
        style       = Paint.Style.STROKE
    }
    private val maxTickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color       = Color.parseColor("#6B7280")
        strokeWidth = 1.5f * dp
        style       = Paint.Style.STROKE
    }
    private val scalePaint   = Paint(Paint.ANTI_ALIAS_FLAG)
    private val emptyPaint   = Paint(Paint.ANTI_ALIAS_FLAG)
    private val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color       = Color.parseColor("#F3F4F6")
        strokeWidth = dp
    }

    init {
        namePaint.apply {
            color    = Color.parseColor("#1E1B4B")
            textSize = 12f * dp
            typeface = Typeface.DEFAULT_BOLD
        }
        statusPaint.apply {
            textSize  = 11f * dp
            textAlign = Paint.Align.RIGHT
            typeface  = Typeface.DEFAULT_BOLD
        }
        scalePaint.apply {
            color     = Color.parseColor("#9CA3AF")
            textSize  = 9f * dp
            textAlign = Paint.Align.CENTER
        }
        emptyPaint.apply {
            color     = Color.parseColor("#9CA3AF")
            textSize  = 12f * dp
            textAlign = Paint.Align.CENTER
        }
    }

    // ── Measure ───────────────────────────────────────────────────────────────

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        // Height is fully determined by the entry count — let it grow as goals are added.
        val desiredH = if (entries.isEmpty()) (52f * dp).toInt()
                       else (entries.size * ROW_H + 4f * dp).toInt()
        setMeasuredDimension(
            MeasureSpec.getSize(widthMeasureSpec),
            resolveSize(desiredH, heightMeasureSpec)
        )
    }

    // ── Draw ──────────────────────────────────────────────────────────────────

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        if (entries.isEmpty()) {
            canvas.drawText(
                "No budget goals set for this month",
                width / 2f, height / 2f + 4f * dp, emptyPaint
            )
            return
        }

        val barL   = PAD_H
        val barR   = width - PAD_H
        val barW   = barR - barL
        val barH   = 13f * dp
        val corner = 6.5f * dp

        for ((i, entry) in entries.withIndex()) {
            if (entry.maxGoal <= 0) continue   // skip logically invalid entries

            val y0 = i * ROW_H   // top of this row

            // The bar represents 0 → maxGoal × 1.35.
            // The 35 % overhead means an over-budget bar still has room to grow rather
            // than hitting the edge — giving the user a sense of how far over they are.
            val scale    = entry.maxGoal * 1.35
            val minF     = (entry.minGoal / scale).toFloat().coerceIn(0f, 1f)
            val maxF     = (entry.maxGoal / scale).toFloat().coerceIn(0f, 1f)
            val spendF   = (entry.amount  / scale).toFloat().coerceIn(0f, 1f)

            // Determine fill colour and status text based on goal thresholds.
            val (fillColor, statusText) = when {
                entry.amount > entry.maxGoal ->
                    Pair(colorRose,    "Over budget  ✗")
                entry.amount < entry.minGoal ->
                    Pair(colorAmber,   "Below min  ⚠")
                else ->
                    Pair(colorEmerald, "On track  ✓")
            }

            // ── Row 1: labels ─────────────────────────────────────────────────
            val textY = y0 + 15f * dp
            canvas.drawText(entry.category, barL, textY, namePaint)
            statusPaint.color = fillColor
            canvas.drawText(statusText, barR, textY, statusPaint)

            // ── Row 2: bar ────────────────────────────────────────────────────
            val barTop = y0 + 22f * dp
            val barBot = barTop + barH

            // Layer 1: background track.
            canvas.drawRoundRect(RectF(barL, barTop, barR, barBot), corner, corner, trackPaint)

            // Layer 2: goal zone (min → max) highlighted in light green.
            val zoneL = barL + barW * minF
            val zoneR = barL + barW * maxF
            if (zoneR > zoneL) {
                canvas.drawRect(RectF(zoneL, barTop, zoneR, barBot), zonePaint)
            }

            // Layer 3: spending fill (0 → spending %).
            if (spendF > 0f) {
                fillPaint.color = fillColor
                val fillRight = (barL + barW * spendF).coerceAtLeast(barL + corner)
                canvas.drawRoundRect(RectF(barL, barTop, fillRight, barBot), corner, corner, fillPaint)
                // Fill in the right-side rounded corner gap so the fill looks flat on the right.
                if (fillRight < barR - corner) {
                    canvas.drawRect(RectF(fillRight - corner, barTop, fillRight, barBot), fillPaint)
                }
            }

            // Layer 4: tick marks drawn on top of the fill so they are always visible.
            if (entry.minGoal > 0) {
                val mx = barL + barW * minF
                canvas.drawLine(mx, barTop - 2f * dp, mx, barBot + 2f * dp, minTickPaint)
            }
            val mxX = barL + barW * maxF
            canvas.drawLine(mxX, barTop - 2f * dp, mxX, barBot + 2f * dp, maxTickPaint)

            // ── Row 3: scale labels at min, max, and actual amount ────────────
            val scaleY = barBot + 14f * dp

            if (entry.minGoal > 0) {
                scalePaint.textAlign = Paint.Align.CENTER
                canvas.drawText("R${fmt(entry.minGoal)}", barL + barW * minF, scaleY, scalePaint)
            }
            scalePaint.textAlign = Paint.Align.CENTER
            canvas.drawText("R${fmt(entry.maxGoal)}", barL + barW * maxF, scaleY, scalePaint)

            // Amount shown right-aligned using the status colour for instant readability.
            statusPaint.color = fillColor
            statusPaint.textAlign = Paint.Align.RIGHT
            canvas.drawText("R${fmt(entry.amount)}", barR, scaleY, statusPaint)

            // ── Divider ───────────────────────────────────────────────────────
            if (i < entries.lastIndex) {
                val divY = y0 + ROW_H - 1f * dp
                canvas.drawLine(barL, divY, barR, divY, dividerPaint)
            }
        }
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    /** Formats a monetary value compactly — values ≥ 1000 are shown as "1.5k". */
    private fun fmt(v: Double): String = when {
        v >= 10_000 -> String.format("%.0fk", v / 1_000)
        v >= 1_000  -> String.format("%.1fk", v / 1_000)
        else        -> String.format("%.0f", v)
    }
}
