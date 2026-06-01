package com.example.spendamor

import android.os.Bundle
import android.util.Log
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/**
 * Dedicated full-screen view of the user's spending progress against their
 * monthly budget goals.
 *
 * Shows:
 *   - A [BudgetRingView] donut indicating total spent / total max budget.
 *   - Three summary chips: on-track / over-budget / below-min category counts.
 *   - A [GoalProgressView] with one row per category.
 *
 * Data is scoped to the current calendar month (same logic as the dashboard)
 * and refreshed every time the screen resumes.
 */
class GoalProgressActivity : AppCompatActivity() {

    companion object { private const val TAG = "GoalProgressActivity" }

    private lateinit var tvMonth: TextView
    private lateinit var tvOverallStatus: TextView
    private lateinit var tvTotalSpent: TextView
    private lateinit var tvTotalBudget: TextView
    private lateinit var tvOnTrackCount: TextView
    private lateinit var tvOverCount: TextView
    private lateinit var tvUnderCount: TextView
    private lateinit var ringView: BudgetRingView
    private lateinit var goalProgressView: GoalProgressView

    private val monthFmt = SimpleDateFormat("MMMM yyyy", Locale.getDefault())
    private val dateFmt  = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_goal_progress)

        tvMonth          = findViewById(R.id.tvMonth)
        tvOverallStatus  = findViewById(R.id.tvOverallStatus)
        tvTotalSpent     = findViewById(R.id.tvTotalSpent)
        tvTotalBudget    = findViewById(R.id.tvTotalBudget)
        tvOnTrackCount   = findViewById(R.id.tvOnTrackCount)
        tvOverCount      = findViewById(R.id.tvOverCount)
        tvUnderCount     = findViewById(R.id.tvUnderCount)
        ringView         = findViewById(R.id.ringView)
        goalProgressView = findViewById(R.id.goalProgressView)

        tvMonth.text = monthFmt.format(Calendar.getInstance().time)
        Log.d(TAG, "onCreate")
    }

    override fun onResume() {
        super.onResume()
        Log.d(TAG, "onResume — refreshing progress data")
        loadProgress()
    }

    private fun loadProgress() {
        Log.d(TAG, "Loading progress data from Firestore")
        lifecycleScope.launch {
            val allExpenses = FirestoreRepository.getAllExpenses()
            val goals       = FirestoreRepository.getAllBudgetGoals()
            Log.d(TAG, "Fetched ${allExpenses.size} expenses, ${goals.size} goals")

            val monthExpenses   = filterThisMonth(allExpenses)
            val spentByCategory = monthExpenses
                .groupBy { it.category }
                .mapValues { (_, list) -> list.sumOf { it.amount } }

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

            val totalSpent  = entries.sumOf { it.amount }
            val totalBudget = goals.sumOf { it.maxAmount }
            val overCount   = entries.count { it.amount > it.maxGoal }
            val underCount  = entries.count { it.amount < it.minGoal && it.amount > 0 }
            val onTrackCount = entries.size - overCount - underCount

            ringView.spent       = totalSpent
            ringView.totalBudget = totalBudget

            tvTotalSpent.text   = "R %.2f".format(totalSpent)
            tvTotalBudget.text  = "R %.2f".format(totalBudget)
            tvOnTrackCount.text = onTrackCount.toString()
            tvOverCount.text    = overCount.toString()
            tvUnderCount.text   = underCount.toString()

            tvOverallStatus.text = when {
                goals.isEmpty()  -> "No goals set"
                overCount > 0    -> "⚠ $overCount over budget"
                underCount > 0   -> "⚠ $underCount below minimum"
                entries.isEmpty() -> "No goals set"
                else             -> "✓ All on track"
            }

            goalProgressView.entries = entries
            Log.d(TAG, "Progress: onTrack=$onTrackCount over=$overCount under=$underCount total=R${"%.2f".format(totalSpent)}")
        }
    }

    /**
     * Returns only the expenses whose date falls in the current calendar month.
     * Expenses with unparseable dates are silently skipped rather than crashing.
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
            } catch (_: Exception) {
                Log.w(TAG, "Skipping expense with unparseable date: '${e.date}'")
                false
            }
        }
    }
}
