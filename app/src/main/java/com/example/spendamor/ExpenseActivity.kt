package com.example.spendamor

import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ExpenseActivity : AppCompatActivity() {

    private lateinit var expenseContainer: LinearLayout
    private lateinit var startDateInput: EditText
    private lateinit var endDateInput: EditText
    private lateinit var filterButton: Button
    private lateinit var categoryTotalsText: TextView

    private val dateFormat = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_expense)

        expenseContainer = findViewById(R.id.expenseContainer)
        startDateInput = findViewById(R.id.startDateInput)
        endDateInput = findViewById(R.id.endDateInput)
        filterButton = findViewById(R.id.filterButton)
        categoryTotalsText = findViewById(R.id.categoryTotalsText)

        filterButton.setOnClickListener {
            filterExpensesByDate()
        }

        showExpenses(DatabaseHelper(this).getAllExpenses())
    }

    override fun onResume() {
        super.onResume()
        showExpenses(DatabaseHelper(this).getAllExpenses())
    }

    private fun filterExpensesByDate() {
        val startText = startDateInput.text.toString().trim()
        val endText = endDateInput.text.toString().trim()

        if (startText.isEmpty() || endText.isEmpty()) {
            Toast.makeText(this, "Enter start and end dates", Toast.LENGTH_SHORT).show()
            return
        }

        val startDate = parseDate(startText)
        val endDate = parseDate(endText)

        if (startDate == null || endDate == null) {
            Toast.makeText(this, "Use date format dd/MM/yyyy", Toast.LENGTH_SHORT).show()
            return
        }

        val allExpenses = DatabaseHelper(this).getAllExpenses()

        val filteredExpenses = allExpenses.filter { expense ->
            val expenseDate = parseDate(expense.date)
            expenseDate != null && !expenseDate.before(startDate) && !expenseDate.after(endDate)
        }

        showExpenses(filteredExpenses)
        showTotalsPerCategory(filteredExpenses)
    }

    private fun showTotalsPerCategory(expenses: List<Expense>) {
        if (expenses.isEmpty()) {
            categoryTotalsText.text = "No expenses found for selected period."
            return
        }

        val totals = expenses.groupBy { it.category }
            .mapValues { entry -> entry.value.sumOf { it.amount } }

        val result = StringBuilder()
        result.append("Total spent per category:\n\n")

        for ((category, total) in totals) {
            result.append("$category: R ${String.format("%.2f", total)}\n")
        }

        categoryTotalsText.text = result.toString()
    }

    private fun showExpenses(expenseList: List<Expense>) {
        expenseContainer.removeAllViews()

        if (expenseList.isEmpty()) {
            val emptyText = TextView(this)
            emptyText.text = "No expenses added yet."
            emptyText.textSize = 18f
            emptyText.setTextColor(Color.DKGRAY)
            emptyText.setPadding(16, 30, 16, 16)
            expenseContainer.addView(emptyText)
            return
        }

        for (expense in expenseList) {
            val card = LinearLayout(this)
            card.orientation = LinearLayout.VERTICAL
            card.setPadding(24, 24, 24, 24)
            card.setBackgroundColor(Color.WHITE)

            val cardParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            cardParams.setMargins(0, 0, 0, 18)
            card.layoutParams = cardParams

            val expenseText = TextView(this)
            expenseText.text =
                "Category: ${expense.category}\n" +
                        "Description: ${expense.description}\n" +
                        "Amount: R ${String.format("%.2f", expense.amount)}\n" +
                        "Date: ${expense.date}\n" +
                        "Time: ${expense.startTime} - ${expense.endTime}"

            expenseText.textSize = 16f
            expenseText.setTextColor(Color.rgb(23, 26, 31))

            card.addView(expenseText)

            if (!expense.imageUri.isNullOrEmpty()) {
                val imageView = ImageView(this)
                imageView.setImageURI(Uri.parse(expense.imageUri))
                imageView.layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    300
                )
                imageView.scaleType = ImageView.ScaleType.CENTER_CROP
                imageView.setPadding(0, 16, 0, 0)
                card.addView(imageView)
            }

            expenseContainer.addView(card)
        }
    }

    private fun parseDate(dateText: String): Date? {
        return try {
            dateFormat.parse(dateText)
        } catch (e: Exception) {
            null
        }
    }
}