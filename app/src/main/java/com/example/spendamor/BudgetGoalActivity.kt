package com.example.spendamor

import android.os.Bundle
import android.util.Log
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.Spinner
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch

/**
 * Allows the user to set a monthly spending goal (min and max) per category.
 *
 * Goals are stored at users/{uid}/budgetGoals/{category} in Firestore, where the
 * category name is the document ID.  This means saving a goal for a category that
 * already has one overwrites it — intentional, since a category should only ever
 * have one active goal at a time.
 *
 * The spinner is populated from the user's saved categories so the goal and category
 * names are always consistent.
 */
class BudgetGoalActivity : AppCompatActivity() {

    companion object {
        private const val TAG = "BudgetGoalActivity"
    }

    private lateinit var minInput: EditText
    private lateinit var maxInput: EditText
    private lateinit var saveBudgetBtn: Button
    private lateinit var categorySpinner: Spinner

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_budget_goal)
        Log.d(TAG, "onCreate")

        minInput        = findViewById(R.id.minInput)
        maxInput        = findViewById(R.id.maxInput)
        saveBudgetBtn   = findViewById(R.id.saveBudgetBtn)
        categorySpinner = findViewById(R.id.categorySpinner)

        loadCategories()

        saveBudgetBtn.setOnClickListener {
            val minText  = minInput.text.toString().trim()
            val maxText  = maxInput.text.toString().trim()
            val category = categorySpinner.selectedItem?.toString() ?: ""

            when {
                minText.isEmpty() || maxText.isEmpty() -> {
                    Log.w(TAG, "Save attempted with blank min/max fields")
                    Toast.makeText(this, "Please enter min and max budget", Toast.LENGTH_SHORT).show()
                }
                category == "Select Category" -> {
                    Log.w(TAG, "Save attempted without selecting a category")
                    Toast.makeText(this, "Please select a category", Toast.LENGTH_SHORT).show()
                }
                else -> {
                    val min = minText.toDoubleOrNull()
                    val max = maxText.toDoubleOrNull()
                    if (min == null || max == null) {
                        Log.w(TAG, "Non-numeric value entered — min='$minText' max='$maxText'")
                        Toast.makeText(this, "Enter valid numbers", Toast.LENGTH_SHORT).show()
                        return@setOnClickListener
                    }
                    if (min > max) {
                        // A goal where the minimum exceeds the maximum is logically invalid.
                        Log.w(TAG, "Invalid goal: min ($min) > max ($max)")
                        Toast.makeText(this, "Minimum cannot exceed maximum", Toast.LENGTH_SHORT).show()
                        return@setOnClickListener
                    }

                    Log.i(TAG, "Saving goal: category='$category' min=$min max=$max")
                    saveBudgetBtn.isEnabled = false
                    lifecycleScope.launch {
                        val success = FirestoreRepository.saveBudgetGoal(
                            BudgetGoal(category = category, minAmount = min, maxAmount = max)
                        )
                        saveBudgetBtn.isEnabled = true
                        if (success) {
                            Log.i(TAG, "Budget goal saved for category='$category'")
                            Toast.makeText(
                                this@BudgetGoalActivity,
                                "Budget saved for $category!",
                                Toast.LENGTH_SHORT
                            ).show()
                            minInput.text.clear()
                            maxInput.text.clear()
                        } else {
                            Log.e(TAG, "Failed to save budget goal for category='$category'")
                            Toast.makeText(
                                this@BudgetGoalActivity,
                                "Failed to save budget",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                }
            }
        }
    }

    /**
     * Populates the category spinner from Firestore.
     * A "Select Category" placeholder is prepended so the spinner always has a
     * default state that the save-button validation can detect.
     */
    private fun loadCategories() {
        Log.d(TAG, "Loading categories for spinner")
        lifecycleScope.launch {
            val fetched = FirestoreRepository.getAllCategories()
            Log.d(TAG, "Spinner populated with ${fetched.size} categories")
            val items = mutableListOf("Select Category") + fetched
            categorySpinner.adapter = ArrayAdapter(
                this@BudgetGoalActivity,
                android.R.layout.simple_spinner_dropdown_item,
                items
            )
        }
    }
}
