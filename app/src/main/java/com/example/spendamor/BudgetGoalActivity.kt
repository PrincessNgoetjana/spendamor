package com.example.spendamor

import android.os.Bundle
import android.widget.*
import androidx.appcompat.app.AppCompatActivity

class BudgetGoalActivity : AppCompatActivity() {

    private lateinit var dbHelper: DatabaseHelper
    private lateinit var minInput: EditText
    private lateinit var maxInput: EditText
    private lateinit var saveBudgetBtn: Button
    private lateinit var categorySpinner: Spinner

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_budget_goal)

        dbHelper = DatabaseHelper(this)
        minInput = findViewById(R.id.minInput)
        maxInput = findViewById(R.id.maxInput)
        saveBudgetBtn = findViewById(R.id.saveBudgetBtn)

        // Add spinner programmatically
        val layout = findViewById<LinearLayout>(R.id.main)
            .getChildAt(0) as LinearLayout

        categorySpinner = Spinner(this)
        val categories = dbHelper.getAllCategories()
        categories.add(0, "Select Category")
        val spinnerAdapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, categories)
        categorySpinner.adapter = spinnerAdapter

        layout.addView(categorySpinner, 0)

        saveBudgetBtn.setOnClickListener {
            val min = minInput.text.toString().trim()
            val max = maxInput.text.toString().trim()
            val selectedCategory = categorySpinner.selectedItem.toString()

            if (min.isEmpty() || max.isEmpty()) {
                Toast.makeText(this, "Please enter min and max budget", Toast.LENGTH_SHORT).show()
            } else if (selectedCategory == "Select Category") {
                Toast.makeText(this, "Please select a category", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(this, "Budget saved for $selectedCategory!", Toast.LENGTH_SHORT).show()
                minInput.text.clear()
                maxInput.text.clear()
            }
        }
    }
}