package com.example.spendamor

import android.os.Bundle
import android.util.Log
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.ListView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch

/**
 * Lets the user create and view spending categories.
 *
 * Categories are stored in Firestore under users/{uid}/categories and are
 * loaded fresh each time the screen opens or a new category is added.
 * They are used to populate the spinner in [BudgetGoalActivity] and as a
 * free-text field in [AddExpenseActivity].
 */
class CategoryActivity : AppCompatActivity() {

    companion object {
        private const val TAG = "CategoryActivity"
    }

    private lateinit var categoryInput: EditText
    private lateinit var addButton: Button
    private lateinit var categoryListView: ListView
    private lateinit var adapter: ArrayAdapter<String>

    // Backing list for the adapter; always updated by replacing its contents and notifying.
    private val categories = mutableListOf<String>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_category)
        Log.d(TAG, "onCreate")

        categoryInput    = findViewById(R.id.categoryInput)
        addButton        = findViewById(R.id.addCategoryBtn)
        categoryListView = findViewById(R.id.categoryList)

        adapter = ArrayAdapter(this, android.R.layout.simple_list_item_1, categories)
        categoryListView.adapter = adapter

        loadCategories()

        addButton.setOnClickListener {
            val name = categoryInput.text.toString().trim()
            if (name.isEmpty()) {
                Log.w(TAG, "Add tapped with blank category name")
                Toast.makeText(this, "Please enter a category name", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            Log.i(TAG, "Adding category '$name'")
            addButton.isEnabled = false   // prevent double-tap while the write is in flight
            lifecycleScope.launch {
                val success = FirestoreRepository.addCategory(name)
                addButton.isEnabled = true
                if (success) {
                    Log.i(TAG, "Category '$name' added — refreshing list")
                    categoryInput.text.clear()
                    Toast.makeText(this@CategoryActivity, "Category added!", Toast.LENGTH_SHORT).show()
                    loadCategories()
                } else {
                    Log.e(TAG, "Failed to add category '$name'")
                    Toast.makeText(this@CategoryActivity, "Failed to add category", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    /**
     * Fetches the current category list from Firestore and refreshes the ListView.
     * Called on screen open and after each successful add so the list is always current.
     */
    private fun loadCategories() {
        Log.d(TAG, "Loading categories")
        lifecycleScope.launch {
            val fetched = FirestoreRepository.getAllCategories()
            Log.d(TAG, "Loaded ${fetched.size} categories")
            categories.clear()
            categories.addAll(fetched)
            adapter.notifyDataSetChanged()
        }
    }
}
