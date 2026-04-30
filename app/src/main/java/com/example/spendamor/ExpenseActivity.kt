package com.example.spendamor

import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class ExpenseActivity : AppCompatActivity() {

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

        val db = DatabaseHelper(this)
        val expenseList = db.getAllExpenses()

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
                        "Amount: R ${expense.amount}\n" +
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
}