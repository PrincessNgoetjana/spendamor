package com.example.spendamor

import android.app.DatePickerDialog
import android.os.Bundle
import android.util.Log
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Shows a bar chart of spending per category over a user-selected period.
 *
 * Each bar is coloured by budget status (emerald = on track, amber = below min,
 * rose = over max) and carries per-bar goal lines (dashed amber for min, dashed
 * rose for max) drawn by [CategoryBarChartView].
 *
 * Date filtering happens in-memory after a full Firestore fetch, which is fine
 * for the expected data volumes.  If the collection grows very large, a server-side
 * query with date range constraints would be the right optimisation.
 */
class GraphActivity : AppCompatActivity() {

    companion object {
        private const val TAG = "GraphActivity"
    }

    private lateinit var startDateInput: EditText
    private lateinit var endDateInput: EditText
    private lateinit var btnApply: Button
    private lateinit var btnThisMonth: Button
    private lateinit var btnLast30: Button
    private lateinit var btnLast90: Button
    private lateinit var btnAllTime: Button
    private lateinit var chartView: CategoryBarChartView
    private lateinit var tvTotalSpent: TextView
    private lateinit var tvCategoryCount: TextView
    private lateinit var tvBudgetStatus: TextView
    private lateinit var tvPeriodLabel: TextView

    private val fmt = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_graph)
        Log.d(TAG, "onCreate")

        startDateInput  = findViewById(R.id.startDateInput)
        endDateInput    = findViewById(R.id.endDateInput)
        btnApply        = findViewById(R.id.btnApplyFilter)
        btnThisMonth    = findViewById(R.id.btnThisMonth)
        btnLast30       = findViewById(R.id.btnLast30)
        btnLast90       = findViewById(R.id.btnLast90)
        btnAllTime      = findViewById(R.id.btnAllTime)
        chartView       = findViewById(R.id.chartView)
        tvTotalSpent    = findViewById(R.id.tvTotalSpent)
        tvCategoryCount = findViewById(R.id.tvCategoryCount)
        tvBudgetStatus  = findViewById(R.id.tvBudgetStatus)
        tvPeriodLabel   = findViewById(R.id.tvPeriodLabel)

        startDateInput.setOnClickListener { showDatePicker(startDateInput) }
        endDateInput.setOnClickListener   { showDatePicker(endDateInput) }

        // Manual date range apply
        btnApply.setOnClickListener {
            val startText = startDateInput.text.toString().trim()
            val endText   = endDateInput.text.toString().trim()
            if (startText.isEmpty() || endText.isEmpty()) {
                Log.w(TAG, "Apply tapped with blank date fields")
                Toast.makeText(this, "Enter both start and end dates", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val start = parseDate(startText)
            val end   = parseDate(endText)
            if (start == null || end == null) {
                Log.w(TAG, "Date parse failed — start='$startText' end='$endText'")
                Toast.makeText(this, "Use format dd/MM/yyyy", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            Log.i(TAG, "Manual filter applied: $startText → $endText")
            loadChart(start, end, "$startText – $endText")
        }

        // Preset period shortcuts — each fills the date inputs and triggers a load.
        btnThisMonth.setOnClickListener { applyPreset(thisMonthRange(), "This month") }
        btnLast30.setOnClickListener    { applyPreset(lastNDays(30),    "Last 30 days") }
        btnLast90.setOnClickListener    { applyPreset(lastNDays(90),    "Last 90 days") }
        btnAllTime.setOnClickListener   { loadChart(null, null, "All time") }

        // Show this month's data by default so the chart isn't empty on first open.
        applyPreset(thisMonthRange(), "This month")
    }

    /**
     * Fills the date input fields with the supplied range, then loads the chart.
     * Keeps the inputs in sync with whatever range the chart is currently showing.
     */
    private fun applyPreset(range: Pair<Date, Date>, label: String) {
        startDateInput.setText(fmt.format(range.first))
        endDateInput.setText(fmt.format(range.second))
        Log.d(TAG, "Preset selected: '$label'")
        loadChart(range.first, range.second, label)
    }

    /**
     * Fetches expenses and goals from Firestore, filters by the given date range
     * (or returns all expenses if both dates are null), groups spending by category,
     * merges in per-category goals, and hands the result to [CategoryBarChartView].
     *
     * Bars are sorted descending by amount so the biggest spending categories
     * appear on the left — the most prominent position in a left-to-right chart.
     */
    private fun loadChart(startDate: Date?, endDate: Date?, periodLabel: String) {
        Log.i(TAG, "Loading chart for period: '$periodLabel'")
        tvPeriodLabel.text = periodLabel

        lifecycleScope.launch {
            val allExpenses = FirestoreRepository.getAllExpenses()
            val goals       = FirestoreRepository.getAllBudgetGoals()
            val goalsMap    = goals.associateBy { it.category }
            Log.d(TAG, "Chart data: ${allExpenses.size} expenses, ${goals.size} goals")

            // Filter by date range if one was provided; null means include everything.
            val filtered = if (startDate != null && endDate != null) {
                allExpenses.filter { e ->
                    val d = parseDate(e.date)
                    d != null && !d.before(startDate) && !d.after(endDate)
                }
            } else {
                allExpenses
            }
            Log.d(TAG, "Filtered to ${filtered.size} expenses for '$periodLabel'")

            val byCategory = filtered
                .groupBy { it.category }
                .mapValues { (_, expenses) -> expenses.sumOf { it.amount } }
                .entries
                .sortedByDescending { it.value }

            val barEntries = byCategory.map { (category, amount) ->
                val goal = goalsMap[category]
                CategoryBarChartView.BarEntry(
                    label   = category,
                    amount  = amount,
                    minGoal = goal?.minAmount,
                    maxGoal = goal?.maxAmount
                )
            }

            chartView.bars = barEntries

            val totalSpent     = byCategory.sumOf { it.value }
            val totalMaxBudget = goals.sumOf { it.maxAmount }
            // Count how many categories are over their individual max goal.
            val overCount      = barEntries.count { b -> b.maxGoal != null && b.amount > b.maxGoal }

            tvTotalSpent.text    = "R %.2f".format(totalSpent)
            tvCategoryCount.text = "${barEntries.size} categor${if (barEntries.size == 1) "y" else "ies"}"
            tvBudgetStatus.text  = when {
                goals.isEmpty()    -> "No budget goals set"
                overCount > 0      -> "⚠ $overCount categor${if (overCount == 1) "y" else "ies"} over budget"
                totalMaxBudget > 0 && totalSpent > totalMaxBudget ->
                    "⚠ Total budget exceeded"
                totalMaxBudget > 0 -> "✓ Within overall budget"
                else               -> "—"
            }
            Log.d(TAG, "Chart rendered: total=R${"%.2f".format(totalSpent)} overCount=$overCount")
        }
    }

    // ── Date helpers ──────────────────────────────────────────────────────────

    private fun showDatePicker(field: EditText) {
        val cal = Calendar.getInstance()
        DatePickerDialog(this, { _, year, month, day ->
            field.setText("%02d/%02d/%04d".format(day, month + 1, year))
        }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show()
    }

    private fun parseDate(text: String): Date? = try {
        fmt.parse(text)
    } catch (e: Exception) {
        Log.w(TAG, "Could not parse date: '$text'")
        null
    }

    /** Returns midnight on the first day of the current month through today. */
    private fun thisMonthRange(): Pair<Date, Date> {
        val cal = Calendar.getInstance()
        cal.set(Calendar.DAY_OF_MONTH, 1)
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        return Pair(cal.time, Date())
    }

    /** Returns a range from n days ago (inclusive) through today. */
    private fun lastNDays(n: Int): Pair<Date, Date> {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -n)
        return Pair(cal.time, Date())
    }
}
