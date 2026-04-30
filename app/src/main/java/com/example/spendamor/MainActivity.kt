package com.example.spendamor

import android.content.Intent
import android.os.Bundle
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.cardview.widget.CardView

class MainActivity : AppCompatActivity() {

    private lateinit var dbHelper: DatabaseHelper

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        dbHelper = DatabaseHelper(this)

        // Find dashboard cards
        val btnAdd = findViewById<CardView>(R.id.btnGoAddExpense)
        val btnView = findViewById<CardView>(R.id.btnGoExpenses)
        val btnBudget = findViewById<CardView>(R.id.btnGoBudgetGoal)
        val btnCategory = findViewById<CardView>(R.id.btnGoCategories)

        // Find text views
        val tvTotalSpent = findViewById<TextView>(R.id.tvTotalSpent)
        val tvExpensesTotal = findViewById<TextView>(R.id.tvExpensesTotal)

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

    override fun onResume() {
        super.onResume()
        updateDashboard()
    }

    private fun updateDashboard() {
        val tvTotalSpent = findViewById<TextView>(R.id.tvTotalSpent)
        val tvExpensesTotal = findViewById<TextView>(R.id.tvExpensesTotal)

        val expenses = dbHelper.getAllExpenses()
        val total = expenses.sumOf { it.amount }

        tvTotalSpent.text = "R %.2f".format(total)
        tvExpensesTotal.text = "R %.2f".format(total)
    }
}