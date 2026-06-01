package com.example.spendamor

import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.graphics.Typeface
import android.os.Bundle
import android.util.Log
import android.view.Gravity
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.cardview.widget.CardView
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/**
 * Analyses the current user's Firestore data for the current calendar month
 * and surfaces a set of plain-language insight cards.
 *
 * Insight types generated:
 *   - Monthly summary (total spent, category count, overall budget %)
 *   - Top spending category
 *   - Largest single transaction
 *   - Over-budget warnings (one per category that exceeds its max goal)
 *   - Close-to-limit warnings (80–99 % of max goal used)
 *   - Below-minimum notices (spending below the min goal, or zero)
 *   - All-on-track confirmation (shown only when every goal is healthy)
 *   - "No goals set" prompt when the user has no budget goals yet
 *
 * Cards are built programmatically so the number and type of insights
 * can vary at runtime without a fixed list of XML views.
 */
class InsightsActivity : AppCompatActivity() {

    companion object { private const val TAG = "InsightsActivity" }

    private lateinit var tvMonth: TextView
    private lateinit var insightContainer: LinearLayout

    private val dateFmt  = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
    private val monthFmt = SimpleDateFormat("MMMM yyyy",  Locale.getDefault())

    // ── Insight model ─────────────────────────────────────────────────────────

    private enum class InsightType { GOOD, WARNING, DANGER, INFO }

    private data class Insight(
        val type:    InsightType,
        val emoji:   String,
        val title:   String,
        val message: String
    )

    // ── Lifecycle ─────────────────────────────────────────────────────────────

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_insights)

        tvMonth          = findViewById(R.id.tvInsightsMonth)
        insightContainer = findViewById(R.id.insightContainer)

        tvMonth.text = monthFmt.format(Calendar.getInstance().time)
        Log.d(TAG, "onCreate")
    }

    override fun onResume() {
        super.onResume()
        loadInsights()
    }

    // ── Data loading ──────────────────────────────────────────────────────────

    private fun loadInsights() {
        insightContainer.removeAllViews()
        Log.d(TAG, "Loading insights from Firestore")

        lifecycleScope.launch {
            val allExpenses = FirestoreRepository.getAllExpenses()
            val goals       = FirestoreRepository.getAllBudgetGoals()
            val expenses    = filterThisMonth(allExpenses)
            Log.d(TAG, "Month expenses: ${expenses.size} | goals: ${goals.size}")

            val insights = buildInsights(expenses, goals)
            Log.d(TAG, "Generated ${insights.size} insights")

            if (insights.isEmpty()) {
                addInsightCard(Insight(
                    InsightType.INFO, "💡",
                    "No data yet",
                    "Add some expenses this month to see personalised spending insights."
                ))
                return@launch
            }
            for (insight in insights) addInsightCard(insight)
        }
    }

    // ── Insight engine ────────────────────────────────────────────────────────

    private fun buildInsights(
        expenses: List<Expense>,
        goals:    List<BudgetGoal>
    ): List<Insight> {
        val result = mutableListOf<Insight>()

        if (expenses.isEmpty()) {
            result += Insight(
                InsightType.INFO, "💡",
                "No expenses this month",
                "You haven't recorded any expenses this month yet. Tap 'Add expense' to get started."
            )
            return result
        }

        val totalSpent     = expenses.sumOf { it.amount }
        val categoryCount  = expenses.map { it.category }.distinct().size
        val totalMaxBudget = goals.sumOf { it.maxAmount }

        // ── Overall summary ───────────────────────────────────────────────────
        val summaryMsg = buildString {
            append("You've spent R${"%.2f".format(totalSpent)} across ")
            append("$categoryCount categor${if (categoryCount == 1) "y" else "ies"} this month.")
            if (totalMaxBudget > 0) {
                val pct = (totalSpent / totalMaxBudget * 100).toInt()
                append(" That's $pct% of your total max budget.")
            }
        }
        result += Insight(InsightType.INFO, "📊", "Monthly summary", summaryMsg)

        // ── Top spending category ─────────────────────────────────────────────
        val byCategory = expenses
            .groupBy { it.category }
            .mapValues { (_, list) -> list.sumOf { it.amount } }
            .entries
            .sortedByDescending { it.value }

        val top    = byCategory.first()
        val topPct = if (totalSpent > 0) (top.value / totalSpent * 100).toInt() else 0
        result += Insight(
            InsightType.INFO, "🏆",
            "Top spending category",
            "${top.key} is your highest-spend category at R${"%.2f".format(top.value)} " +
                    "($topPct% of your total spending this month)."
        )

        // ── Largest single transaction ────────────────────────────────────────
        expenses.maxByOrNull { it.amount }?.let { biggest ->
            result += Insight(
                InsightType.INFO, "💳",
                "Largest single transaction",
                "R${"%.2f".format(biggest.amount)} — ${biggest.description} " +
                        "(${biggest.category}) on ${biggest.date}."
            )
        }

        // ── Goal-based insights ───────────────────────────────────────────────
        if (goals.isEmpty()) {
            result += Insight(
                InsightType.INFO, "🎯",
                "No budget goals set",
                "Set min and max spending goals per category in Budget Goals to unlock personalised advice."
            )
            return result
        }

        val goalsMap     = goals.associateBy { it.category }
        var overCount    = 0
        var underCount   = 0
        var warnCount    = 0
        var onTrackCount = 0

        for ((cat, spent) in byCategory) {
            val goal = goalsMap[cat] ?: continue
            when {
                spent > goal.maxAmount -> {
                    overCount++
                    val excess = spent - goal.maxAmount
                    result += Insight(
                        InsightType.DANGER, "🚨",
                        "Over budget: $cat",
                        "You've spent R${"%.2f".format(spent)} in $cat — " +
                                "R${"%.2f".format(excess)} over your R${"%.2f".format(goal.maxAmount)} max goal."
                    )
                }
                goal.maxAmount > 0 && spent / goal.maxAmount >= 0.8 -> {
                    warnCount++
                    val pct  = (spent / goal.maxAmount * 100).toInt()
                    val left = goal.maxAmount - spent
                    result += Insight(
                        InsightType.WARNING, "⚠️",
                        "Approaching limit: $cat",
                        "You're at $pct% of your $cat max goal — only R${"%.2f".format(left)} remaining."
                    )
                }
                spent < goal.minAmount && goal.minAmount > 0 -> {
                    underCount++
                    val shortfall = goal.minAmount - spent
                    result += Insight(
                        InsightType.WARNING, "📉",
                        "Below minimum: $cat",
                        "You've spent R${"%.2f".format(spent)} in $cat so far — " +
                                "R${"%.2f".format(shortfall)} below your R${"%.2f".format(goal.minAmount)} minimum."
                    )
                }
                else -> onTrackCount++
            }
        }

        // Categories with goals but no spending at all this month
        for (goal in goals) {
            if (byCategory.none { it.key == goal.category } && goal.minAmount > 0) {
                underCount++
                result += Insight(
                    InsightType.WARNING, "📉",
                    "No spending: ${goal.category}",
                    "You haven't recorded any ${goal.category} expenses this month. " +
                            "Your minimum goal is R${"%.2f".format(goal.minAmount)}."
                )
            }
        }

        if (overCount == 0 && warnCount == 0 && underCount == 0 && goals.isNotEmpty()) {
            result += Insight(
                InsightType.GOOD, "✅",
                "All goals on track",
                "Great work! All ${goals.size} budget goal${if (goals.size == 1) "" else "s"} " +
                        "are within their spending range this month."
            )
        }

        return result
    }

    // ── Card builder ──────────────────────────────────────────────────────────

    /**
     * Creates a [CardView] for [insight] and appends it to [insightContainer].
     *
     * Each card has a coloured rounded-square emoji box on the left (colour
     * determined by [InsightType]) and a title + message column on the right.
     * Cards are built entirely in code so the number of cards can vary at runtime
     * without a fixed set of XML views.
     */
    private fun addInsightCard(insight: Insight) {
        val dp   = resources.displayMetrics.density
        val dp4  = (4  * dp).toInt()
        val dp10 = (10 * dp).toInt()
        val dp12 = (12 * dp).toInt()
        val dp16 = (16 * dp).toInt()

        val (bgHex) = when (insight.type) {
            InsightType.GOOD    -> listOf("#D1FAE5")
            InsightType.WARNING -> listOf("#FEF3C7")
            InsightType.DANGER  -> listOf("#FFE4E6")
            InsightType.INFO    -> listOf("#EDE9FE")
        }

        val card = CardView(this).apply {
            radius        = 16f * dp
            cardElevation = 2f * dp
            setCardBackgroundColor(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).also {
                it.bottomMargin = dp10
            }
        }

        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity     = Gravity.CENTER_VERTICAL
            setPadding(dp16, dp16, dp16, dp16)
        }

        val emojiDrawable = GradientDrawable().apply {
            shape        = GradientDrawable.RECTANGLE
            cornerRadius = 12f * dp
            setColor(Color.parseColor(bgHex))
        }
        val emojiBox = TextView(this).apply {
            text       = insight.emoji
            textSize   = 20f
            gravity    = Gravity.CENTER
            background = emojiDrawable
            val size   = (48 * dp).toInt()
            layoutParams = LinearLayout.LayoutParams(size, size).also { it.rightMargin = dp12 }
        }

        val textCol = LinearLayout(this).apply {
            orientation  = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f)
        }

        val titleView = TextView(this).apply {
            text = insight.title
            textSize = 13f
            setTextColor(Color.parseColor("#1E1B4B"))
            setTypeface(typeface, Typeface.BOLD)
        }

        val msgView = TextView(this).apply {
            text = insight.message
            textSize = 12f
            setTextColor(Color.parseColor("#6B7280"))
            layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).also {
                it.topMargin = dp4
            }
        }

        textCol.addView(titleView)
        textCol.addView(msgView)
        row.addView(emojiBox)
        row.addView(textCol)
        card.addView(row)
        insightContainer.addView(card)
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    /**
     * Returns only the expenses whose date falls within the current calendar month.
     * Expenses with unparseable dates are silently excluded to avoid a crash
     * blocking the entire insights screen.
     */
    private fun filterThisMonth(expenses: List<Expense>): List<Expense> {
        val now   = Calendar.getInstance()
        val year  = now.get(Calendar.YEAR)
        val month = now.get(Calendar.MONTH)
        return expenses.filter { e ->
            try {
                val d  = dateFmt.parse(e.date) ?: return@filter false
                val dc = Calendar.getInstance().apply { time = d }
                dc.get(Calendar.YEAR) == year && dc.get(Calendar.MONTH) == month
            } catch (_: Exception) { false }
        }
    }
}
