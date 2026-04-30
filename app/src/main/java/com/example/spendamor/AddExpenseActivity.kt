package com.example.spendamor

import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class AddExpenseActivity : AppCompatActivity() {

    private lateinit var categoryInput: EditText
    private lateinit var descriptionInput: EditText
    private lateinit var amountInput: EditText
    private lateinit var dateInput: EditText
    private lateinit var saveButton: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_add_expense)

        categoryInput = findViewById(R.id.categoryInput)
        descriptionInput = findViewById(R.id.descriptionInput)
        amountInput = findViewById(R.id.amountInput)
        dateInput = findViewById(R.id.dateInput)
        saveButton = findViewById(R.id.saveButton)

        saveButton.setOnClickListener {
            saveExpense()
        }
    }

    private fun saveExpense() {
        val category = categoryInput.text.toString().trim()
        val description = descriptionInput.text.toString().trim()
        val amountText = amountInput.text.toString().trim()
        val date = dateInput.text.toString().trim()

        if (category.isEmpty() || description.isEmpty() || amountText.isEmpty() || date.isEmpty()) {
            Toast.makeText(this, "Please fill in all fields", Toast.LENGTH_SHORT).show()
            return
        }

        val amount = amountText.toDoubleOrNull()

        if (amount == null) {
            Toast.makeText(this, "Enter a valid amount", Toast.LENGTH_SHORT).show()
            return
        }

        val expense = Expense(category, description, amount, date)
        ExpenseActivity.expenseList.add(expense)

        Toast.makeText(this, "Expense saved", Toast.LENGTH_SHORT).show()
        finish()
    }
}