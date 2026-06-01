package com.example.spendamor

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.cardview.widget.CardView
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/**
 * Home screen / dashboard.
 *
 * Shows:
 *  - An all-time total spent figure in the hero card.
 *  - The sum of all category max-goals as the total budget figure.
 *  - A [GoalProgressView] that breaks down this-month spending against
 *    each category's min/max budget goal.
 *
 * Data is refreshed every time the screen becomes visible (onResume), so
 * changes made in any other activity are reflected immediately when the user
 * navigates back.
 */
class MainActivity : AppCompatActivity() {

    companion object {
        private const val TAG = "MainActivity"
    }

    private lateinit var tvTotalSpent: TextView
    private lateinit var tvExpensesTotal: TextView
    private lateinit var tvBudgetTotal: TextView
    private lateinit var tvGoalStatus: TextView
    private lateinit var goalProgressView: GoalProgressView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        Log.d(TAG, "onCreate")

        tvTotalSpent      = findViewById(R.id.tvTotalSpent)
        tvExpensesTotal   = findViewById(R.id.tvExpensesTotal)
        tvBudgetTotal     = findViewById(R.id.tvBudgetTotal)
        tvGoalStatus      = findViewById(R.id.tvGoalStatus)
        goalProgressView  = findViewById(R.id.goalProgressView)

        // Wire up navigation for every quick-action card.
        findViewById<CardView>(R.id.btnGoAddExpense).setOnClickListener {
            Log.i(TAG, "Navigating to AddExpenseActivity")
            startActivity(Intent(this, AddExpenseActivity::class.java))
        }
        findViewById<CardView>(R.id.btnGoExpenses).setOnClickListener {
            Log.i(TAG, "Navigating to ExpenseActivity")
            startActivity(Intent(this, ExpenseActivity::class.java))
        }
        findViewById<CardView>(R.id.btnGoBudgetGoal).setOnClickListener {
            Log.i(TAG, "Navigating to BudgetGoalActivity")
            startActivity(Intent(this, BudgetGoalActivity::class.java))
        }
        findViewById<CardView>(R.id.btnGoCategories).setOnClickListener {
            Log.i(TAG, "Navigating to CategoryActivity")
            startActivity(Intent(this, CategoryActivity::class.java))
        }
        findViewById<CardView>(R.id.btnGoGraph).setOnClickListener {
            Log.i(TAG, "Navigating to GraphActivity")
            startActivity(Intent(this, GraphActivity::class.java))
        }
        findViewById<TextView>(R.id.btnViewFullProgress).setOnClickListener {
            Log.i(TAG, "Navigating to GoalProgressActivity")
            startActivity(Intent(this, GoalProgressActivity::class.java))
        }
        findViewById<CardView>(R.id.btnGoInsights).setOnClickListener {
            Log.i(TAG, "Navigating to InsightsActivity")
            startActivity(Intent(this, InsightsActivity::class.java))
        }
        findViewById<CardView>(R.id.btnGoExport).setOnClickListener {
            Log.i(TAG, "Navigating to ExportActivity")
            startActivity(Intent(this, ExportActivity::class.java))
        }
    }

    override fun onResume() {
        super.onResume()
        Log.d(TAG, "onResume — refreshing dashboard")
        updateDashboard()
    }

    /**
     * Fetches fresh data from Firestore and populates all dashboard widgets.
     *
     * The hero card shows all-time totals so the user can see their cumulative
     * spending at a glance.  The goal-progress section is scoped to the current
     * calendar month because budget goals are intended as monthly limits.
     */
    private fun updateDashboard() {
        lifecycleScope.launch {
            Log.d(TAG, "Dashboard data fetch started")

            val allExpenses  = FirestoreRepository.getAllExpenses()
            val goals        = FirestoreRepository.getAllBudgetGoals()
            Log.d(TAG, "Fetched ${allExpenses.size} expenses and ${goals.size} goals")

            // All-time totals for the hero card.
            val totalSpent  = allExpenses.sumOf { it.amount }
            val totalBudget = goals.sumOf { it.maxAmount }
            tvTotalSpent.text    = "R %.2f".format(totalSpent)
            tvExpensesTotal.text = "R %.2f".format(totalSpent)
            tvBudgetTotal.text   = "R %.2f".format(totalBudget)
            Log.d(TAG, "All-time: spent=R${"%.2f".format(totalSpent)} budget=R${"%.2f".format(totalBudget)}")

            // Filter to this calendar month for the goal-progress indicator.
            val monthExpenses   = filterThisMonth(allExpenses)
            Log.d(TAG, "This-month expenses: ${monthExpenses.size} / ${allExpenses.size}")

            val spentByCategory = monthExpenses
                .groupBy { it.category }
                .mapValues { (_, list) -> list.sumOf { it.amount } }

            // Build one Entry per goal, defaulting spending to 0 for categories with no
            // transactions this month.  Sorted so highest-spending categories appear first.
            val entries = goals
                .filter { it.maxAmount > 0 }
                .map { goal ->
                    GoalProgressView.Entry(
                        category = goal.category,
                        amount   = spentByCategory[goal.category] ?: 0.0,
                        minGoal  = goal.minAmount,
                        maxGoal  = goal.maxAmount
                    )
                }
                .sortedByDescending { it.amount }

            goalProgressView.entries = entries
            Log.d(TAG, "GoalProgressView updated with ${entries.size} entries")

            // Summarise the overall health in the card header chip.
            tvGoalStatus.text = when {
                entries.isEmpty() -> "No goals set"
                else -> {
                    val over = entries.count { it.amount > it.maxGoal }
                    val low  = entries.count { it.amount < it.minGoal && it.amount > 0 }
                    val ok   = entries.size - over - low
                    when {
                        over > 0 -> "⚠ $over over budget"
                        low  > 0 -> "⚠ $low below minimum"
                        else     -> "✓ $ok / ${entries.size} on track"
                    }
                }
            }
            Log.d(TAG, "Goal status: ${tvGoalStatus.text}")
        }
    }

    /**
     * Filters a list of expenses to only those whose date falls within the
     * current calendar month and year.
     *
     * Expenses with unparseable dates are silently excluded rather than crashing,
     * since malformed data should never block the dashboard from loading.
     */
    private fun filterThisMonth(expenses: List<Expense>): List<Expense> {
        val fmt   = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
        val now   = Calendar.getInstance()
        val year  = now.get(Calendar.YEAR)
        val month = now.get(Calendar.MONTH)
        return expenses.filter { e ->
            try {
                val d  = fmt.parse(e.date) ?: return@filter false
                val dc = Calendar.getInstance().apply { time = d }
                dc.get(Calendar.YEAR) == year && dc.get(Calendar.MONTH) == month
            } catch (_: Exception) {
                Log.w(TAG, "Could not parse date '${e.date}' — expense excluded from this-month filter")
                false
            }
        }
    }
}
