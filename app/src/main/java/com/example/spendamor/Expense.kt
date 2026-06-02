package com.example.spendamor

import android.app.DatePickerDialog
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.cardview.widget.CardView
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.collections.iterator

/**
 * Represents a single recorded spending event.
 *
 * [imageUri] is optional — it holds the device-local content URI of a receipt
 * photo if one was attached.  It is stored as a String rather than a Uri so it
 * can be serialised to Firestore and reconstructed with Uri.parse() when needed.
 * Note that content URIs are device-specific and will not resolve on other devices.
 */
data class Expense(
    val category:    String,
    val description: String,
    val amount:      Double,
    val date:        String,   // stored as dd/MM/yyyy to match the input format
    val startTime:   String,
    val endTime:     String,
    val imageUri:    String? = null
) {
    /**
     * Converts this expense to a plain map for writing to Firestore.
     * The map may contain null values (imageUri); Firestore stores these as
     * null fields rather than omitting them, which simplifies reading.
     */
    fun toMap(): Map<String, Any?> = mapOf(
        "category"    to category,
        "description" to description,
        "amount"      to amount,
        "date"        to date,
        "startTime"   to startTime,
        "endTime"     to endTime,
        "imageUri"    to imageUri
    )
}

/**
 * Displays all of the user's recorded expenses and allows filtering by date range.
 *
 * Each expense is rendered as a dynamically-constructed card in [showExpenses].
 * The cards use a rotating colour palette so adjacent entries are visually distinct
 * without requiring a database-level colour field.
 *
 * When the date filter is applied, [showTotalsPerCategory] also updates the summary
 * card at the top of the screen to show per-category subtotals for the chosen period.
 */
class ExpenseActivity : AppCompatActivity() {

    companion object {
        private const val TAG = "ExpenseActivity"
    }

    private lateinit var expenseContainer: LinearLayout
    private lateinit var startDateInput: EditText
    private lateinit var endDateInput: EditText
    private lateinit var filterButton: Button
    private lateinit var categoryTotalsText: TextView

    // Must match the date format used when expenses are saved in AddExpenseActivity.
    private val dateFormat = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())

    // Five-colour palette that cycles across expense cards; keeps adjacent cards distinct.
    private val accentColors = listOf(
        Color.parseColor("#F43F5E"),
        Color.parseColor("#0EA5E9"),
        Color.parseColor("#10B981"),
        Color.parseColor("#F59E0B"),
        Color.parseColor("#7C3AED"),
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_expense)
        Log.d(TAG, "onCreate")

        expenseContainer   = findViewById(R.id.expenseContainer)
        startDateInput     = findViewById(R.id.startDateInput)
        endDateInput       = findViewById(R.id.endDateInput)
        filterButton       = findViewById(R.id.filterButton)
        categoryTotalsText = findViewById(R.id.categoryTotalsText)

        startDateInput.setOnClickListener { showDatePicker(startDateInput) }
        endDateInput.setOnClickListener   { showDatePicker(endDateInput) }
        filterButton.setOnClickListener { filterExpensesByDate() }
    }

    override fun onResume() {
        super.onResume()
        // Load (and refresh) expenses every time the screen becomes visible.
        Log.d(TAG, "onResume — reloading expenses")
        lifecycleScope.launch {
            showExpenses(FirestoreRepository.getAllExpenses())
        }
    }

    /**
     * Reads the start/end date inputs, validates them, fetches all expenses from
     * Firestore, then filters in-memory.  In-memory filtering is acceptable because
     * the dataset is expected to remain small (<1000 records per user).
     */
    private fun filterExpensesByDate() {
        val startText = startDateInput.text.toString().trim()
        val endText   = endDateInput.text.toString().trim()

        if (startText.isEmpty() || endText.isEmpty()) {
            Log.w(TAG, "Filter attempted with blank date fields")
            Toast.makeText(this, "Enter start and end dates", Toast.LENGTH_SHORT).show()
            return
        }

        val startDate = parseDate(startText)
        val endDate   = parseDate(endText)

        if (startDate == null || endDate == null) {
            Log.w(TAG, "Date parse failed — start='$startText' end='$endText'")
            Toast.makeText(this, "Use date format dd/MM/yyyy", Toast.LENGTH_SHORT).show()
            return
        }

        Log.i(TAG, "Filtering expenses: $startText → $endText")
        filterButton.isEnabled = false
        lifecycleScope.launch {
            val allExpenses = FirestoreRepository.getAllExpenses()
            val filtered    = allExpenses.filter { expense ->
                val d = parseDate(expense.date)
                d != null && !d.before(startDate) && !d.after(endDate)
            }
            filterButton.isEnabled = true
            Log.d(TAG, "Filter result: ${filtered.size} / ${allExpenses.size} expenses match")
            showExpenses(filtered)
            showTotalsPerCategory(filtered)
        }
    }

    /**
     * Updates the category-totals summary card.
     * Groups the provided expenses by category and formats a multi-line string.
     */
    private fun showTotalsPerCategory(expenses: List<Expense>) {
        if (expenses.isEmpty()) {
            categoryTotalsText.text = "No expenses found for the selected period."
            Log.d(TAG, "showTotalsPerCategory: no expenses in range")
            return
        }

        val totals = expenses
            .groupBy { it.category }
            .mapValues { entry -> entry.value.sumOf { it.amount } }

        Log.d(TAG, "Category totals: ${totals.entries.joinToString { "${it.key}=R${it.value}" }}")

        val result = StringBuilder("💜  Totals by category\n\n")
        for ((category, total) in totals) {
            result.append("• $category:  R ${String.format("%.2f", total)}\n")
        }
        categoryTotalsText.text = result.toString()
    }

    /** Converts dp units to pixels using the device's display density. */
    private fun dpToPx(dp: Int): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, dp.toFloat(), resources.displayMetrics).toInt()

    /**
     * Clears the container and rebuilds it with one card per expense.
     *
     * Cards are built entirely in code (no XML item layout) so that each card's
     * accent colour can be set individually.  A GradientDrawable is used for the
     * accent bar and the amount badge so corner radii can be applied without a
     * separate drawable file per colour.
     */
    private fun showExpenses(expenseList: List<Expense>) {
        expenseContainer.removeAllViews()
        Log.d(TAG, "Rendering ${expenseList.size} expense cards")

        if (expenseList.isEmpty()) {
            val emptyText = TextView(this).apply {
                text = "No expenses added yet."
                textSize = 15f
                setTextColor(Color.parseColor("#6B7280"))
                gravity = Gravity.CENTER
                setPadding(dpToPx(16), dpToPx(32), dpToPx(16), dpToPx(16))
            }
            expenseContainer.addView(emptyText)
            return
        }

        for ((index, expense) in expenseList.withIndex()) {
            // Cycle through accent colours so consecutive cards are visually distinct.
            val accent = accentColors[index % accentColors.size]

            val cardView = CardView(this).apply {
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).also { it.setMargins(0, 0, 0, dpToPx(12)) }
                radius            = dpToPx(16).toFloat()
                cardElevation     = dpToPx(3).toFloat()
                setCardBackgroundColor(Color.WHITE)
            }

            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(dpToPx(16), dpToPx(16), dpToPx(16), dpToPx(16))
            }

            // Thin coloured vertical bar on the left edge — acts as a category colour marker.
            val accentBar = View(this).apply {
                layoutParams = LinearLayout.LayoutParams(dpToPx(5), LinearLayout.LayoutParams.MATCH_PARENT)
                    .also { it.setMargins(0, 0, dpToPx(12), 0) }
                background = GradientDrawable().also { gd ->
                    gd.setColor(accent)
                    gd.cornerRadius = dpToPx(4).toFloat()
                }
            }
            row.addView(accentBar)

            // Text block containing category, description, and date/time.
            val content = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }

            content.addView(TextView(this).apply {
                text      = expense.category.uppercase()
                textSize  = 11f
                typeface  = Typeface.DEFAULT_BOLD
                setTextColor(accent)
                setPadding(0, 0, 0, dpToPx(4))
            })
            content.addView(TextView(this).apply {
                text      = expense.description
                textSize  = 15f
                typeface  = Typeface.DEFAULT_BOLD
                setTextColor(Color.parseColor("#1E1B4B"))
                setPadding(0, 0, 0, dpToPx(6))
            })
            content.addView(TextView(this).apply {
                text      = "${expense.date}  ·  ${expense.startTime} – ${expense.endTime}"
                textSize  = 12f
                setTextColor(Color.parseColor("#6B7280"))
            })
            row.addView(content)

            // Pill-shaped amount badge in the accent colour, right-aligned.
            val amountBadge = TextView(this).apply {
                text      = "R ${String.format("%.2f", expense.amount)}"
                textSize  = 14f
                typeface  = Typeface.DEFAULT_BOLD
                setTextColor(Color.WHITE)
                setPadding(dpToPx(10), dpToPx(6), dpToPx(10), dpToPx(6))
                background = GradientDrawable().also { gd ->
                    gd.setColor(accent)
                    gd.cornerRadius = dpToPx(10).toFloat()
                }
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).also { lp ->
                    lp.gravity = Gravity.CENTER_VERTICAL
                    lp.setMargins(dpToPx(8), 0, 0, 0)
                }
            }
            row.addView(amountBadge)

            cardView.addView(row)

            // If a receipt image was attached, display it below the text row inside the same card.
            if (!expense.imageUri.isNullOrEmpty()) {
                Log.d(TAG, "Rendering receipt image for expense at index $index")
                val imageWrapper = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                }
                val imageView = ImageView(this).apply {
                    setImageURI(Uri.parse(expense.imageUri))
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, dpToPx(180)
                    )
                    scaleType = ImageView.ScaleType.CENTER_CROP
                }
                // Remove row from cardView first — a View can only have one parent.
                cardView.removeAllViews()
                imageWrapper.addView(row)
                imageWrapper.addView(imageView)
                cardView.addView(imageWrapper)
            }

            expenseContainer.addView(cardView)
        }
    }

    private fun showDatePicker(field: EditText) {
        val cal = Calendar.getInstance()
        DatePickerDialog(this, { _, year, month, day ->
            field.setText("%02d/%02d/%04d".format(day, month + 1, year))
        }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show()
    }

    /**
     * Parses a date string in dd/MM/yyyy format.
     * Returns null for malformed strings rather than throwing, so callers can
     * handle parse errors gracefully.
     */
    private fun parseDate(dateText: String): Date? {
        return try {
            dateFormat.parse(dateText)
        } catch (e: Exception) {
            Log.w(TAG, "Could not parse date: '$dateText'")
            null
        }
    }
}