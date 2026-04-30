package com.example.spendamor

import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.ListView
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class CategoryActivity : AppCompatActivity() {

    private lateinit var dbHelper: DatabaseHelper
    private lateinit var categoryInput: EditText
    private lateinit var addButton: Button
    private lateinit var categoryListView: ListView
    private lateinit var adapter: ArrayAdapter<String>
    private val categories = mutableListOf<String>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_category)

        dbHelper = DatabaseHelper(this)
        categoryInput = findViewById(R.id.categoryInput)
        addButton = findViewById(R.id.addCategoryBtn)
        categoryListView = findViewById(R.id.categoryList)

        // Load existing categories
        categories.addAll(dbHelper.getAllCategories())

        adapter = ArrayAdapter(this, android.R.layout.simple_list_item_1, categories)
        categoryListView.adapter = adapter

        addButton.setOnClickListener {
            val categoryName = categoryInput.text.toString().trim()
            if (categoryName.isEmpty()) {
                Toast.makeText(this, "Please enter a category name", Toast.LENGTH_SHORT).show()
            } else {
                dbHelper.addCategory(categoryName)
                categories.clear()
                categories.addAll(dbHelper.getAllCategories())
                adapter.notifyDataSetChanged()
                categoryInput.text.clear()
                Toast.makeText(this, "Category added!", Toast.LENGTH_SHORT).show()
            }
        }
    }
}