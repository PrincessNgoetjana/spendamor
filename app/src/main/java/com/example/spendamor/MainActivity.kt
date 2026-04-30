package com.example.spendamor

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val btnAdd = findViewById<Button>(R.id.btnAdd)
        val btnView = findViewById<Button>(R.id.btnView)
        val btnBudget = findViewById<Button>(R.id.btnBudget)
        val btnCategory = findViewById<Button>(R.id.btnCategory)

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