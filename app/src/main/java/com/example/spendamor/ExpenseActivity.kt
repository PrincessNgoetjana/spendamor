package com.example.spendamor

import android.os.Bundle
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class ExpenseActivity : AppCompatActivity() {

    companion object {
        val expenseList = mutableListOf<Expense>()
    }

    private lateinit var expenseContainer: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_expense)

        expenseContainer = findViewById(R.id.expenseContainer)

        showExpenses()
    }

    override fun onResume() {
        super.onResume()
        showExpenses()
    }

    private fun showExpenses() {
        expenseContainer.removeAllViews()

        if (expenseList.isEmpty()) {
            val emptyText = TextView(this)
            emptyText.text = "No expenses added yet."
            emptyText.textSize = 18f
            emptyText.setPadding(16, 16, 16, 16)
            expenseContainer.addView(emptyText)
            return
        }

        for (expense in expenseList) {
            val expenseText = TextView(this)

            expenseText.text =
                "Category: ${expense.category}\n" +
                        "Description: ${expense.description}\n" +
                        "Amount: R ${expense.amount}\n" +
                        "Date: ${expense.date}"

            expenseText.textSize = 16f
            expenseText.setPadding(16, 16, 16, 16)

            expenseContainer.addView(expenseText)
        }
    }
}