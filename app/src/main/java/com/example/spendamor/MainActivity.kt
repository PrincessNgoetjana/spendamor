package com.example.spendamor

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.cardview.widget.CardView

class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        // Find dashboard cards
        val btnAdd = findViewById<CardView>(R.id.btnGoAddExpense)
        val btnView = findViewById<CardView>(R.id.btnGoExpenses)
        val btnBudget = findViewById<CardView>(R.id.btnGoBudgetGoal)
        val btnCategory = findViewById<CardView>(R.id.btnGoCategories)

        // Navigation
        btnAdd.setOnClickListener {
            startActivity(Intent(this, AddExpenseActivity::class.java))
        }

        btnView.setOnClickListener {
            startActivity(Intent(this, ExpenseActivity::class.java))
        }

        btnBudget.setOnClickListener {
            startActivity(Intent(this, BudgetGoalActivity::class.java))
        }

        btnCategory.setOnClickListener {
            startActivity(Intent(this, CategoryActivity::class.java))
        }
    }
}