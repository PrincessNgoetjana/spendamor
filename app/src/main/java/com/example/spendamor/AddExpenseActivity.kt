package com.example.spendamor

import android.app.Activity
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.Spinner
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import java.util.Calendar

/**
 * Form for recording a new expense.
 *
 * All six text fields are required before the record is saved.  An optional
 * receipt image can be attached via the system image picker; its content URI
 * is stored as a string in Firestore so it can be displayed in [ExpenseActivity].
 *
 * Note: content URIs are device-local and will not resolve on another device,
 * so the image is effectively for personal reference only until cloud storage
 * is added.
 */
class AddExpenseActivity : AppCompatActivity() {

    companion object {
        private const val TAG            = "AddExpenseActivity"
        private const val IMAGE_PICK_CODE = 1
    }

    private lateinit var categorySpinner: Spinner
    private lateinit var descriptionInput: EditText
    private lateinit var amountInput: EditText
    private lateinit var dateInput: EditText
    private lateinit var startTimeInput: EditText
    private lateinit var endTimeInput: EditText
    private lateinit var saveButton: Button
    private lateinit var selectImageBtn: Button
    private lateinit var expenseImage: ImageView

    // Holds the URI of the image chosen by the user; null means no image selected.
    private var imageUri: Uri? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_add_expense)
        Log.d(TAG, "onCreate")

        categorySpinner  = findViewById(R.id.categoryInput)
        descriptionInput = findViewById(R.id.descriptionInput)
        amountInput      = findViewById(R.id.amountInput)
        dateInput        = findViewById(R.id.dateInput)
        startTimeInput   = findViewById(R.id.startTimeInput)
        endTimeInput     = findViewById(R.id.endTimeInput)
        saveButton       = findViewById(R.id.saveButton)
        selectImageBtn   = findViewById(R.id.selectImageBtn)
        expenseImage     = findViewById(R.id.expenseImage)

        loadCategories()

        dateInput.setOnClickListener      { showDatePicker(dateInput) }
        startTimeInput.setOnClickListener { showTimePicker(startTimeInput) }
        endTimeInput.setOnClickListener   { showTimePicker(endTimeInput) }

        selectImageBtn.setOnClickListener {
            Log.d(TAG, "Opening image picker")
            val intent = Intent(Intent.ACTION_PICK).apply { type = "image/*" }
            startActivityForResult(intent, IMAGE_PICK_CODE)
        }

        saveButton.setOnClickListener { saveExpense() }
    }

    private fun loadCategories() {
        lifecycleScope.launch {
            val fetched = FirestoreRepository.getAllCategories()
            val items = mutableListOf("Select Category") + fetched
            categorySpinner.adapter = ArrayAdapter(
                this@AddExpenseActivity,
                android.R.layout.simple_spinner_dropdown_item,
                items
            )
        }
    }

    private fun showDatePicker(field: EditText) {
        val cal = Calendar.getInstance()
        DatePickerDialog(this, { _, year, month, day ->
            field.setText("%02d/%02d/%04d".format(day, month + 1, year))
        }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show()
    }

    private fun showTimePicker(field: EditText) {
        val cal = Calendar.getInstance()
        TimePickerDialog(this, { _, hour, minute ->
            field.setText("%02d:%02d".format(hour, minute))
        }, cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE), true).show()
    }

    /** Receives the result from the system image picker. */
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == IMAGE_PICK_CODE && resultCode == Activity.RESULT_OK) {
            imageUri = data?.data
            expenseImage.setImageURI(imageUri)
            Log.d(TAG, "Image selected: uri=$imageUri")
        } else {
            Log.d(TAG, "Image picker returned without a selection (resultCode=$resultCode)")
        }
    }

    /**
     * Validates all fields, constructs an [Expense], and writes it to Firestore.
     * The save button is disabled for the duration of the async call to prevent
     * duplicate submissions.
     */
    private fun saveExpense() {
        val category    = categorySpinner.selectedItem?.toString() ?: ""
        val description = descriptionInput.text.toString().trim()
        val amountText  = amountInput.text.toString().trim()
        val date        = dateInput.text.toString().trim()
        val startTime   = startTimeInput.text.toString().trim()
        val endTime     = endTimeInput.text.toString().trim()

        // All fields are required — the UI enforces this before touching the network.
        if (category == "Select Category" || category.isEmpty() ||
            description.isEmpty() || amountText.isEmpty() ||
            date.isEmpty() || startTime.isEmpty() || endTime.isEmpty()) {
            Log.w(TAG, "Save attempted with blank fields")
            Toast.makeText(this, "Please fill in all fields", Toast.LENGTH_SHORT).show()
            return
        }

        val amount = amountText.toDoubleOrNull()
        if (amount == null) {
            Log.w(TAG, "Amount field could not be parsed as a number: '$amountText'")
            Toast.makeText(this, "Enter a valid amount", Toast.LENGTH_SHORT).show()
            return
        }

        Log.i(TAG, "Saving expense: category='$category' amount=$amount date='$date'")

        val expense = Expense(
            category    = category,
            description = description,
            amount      = amount,
            date        = date,
            startTime   = startTime,
            endTime     = endTime,
            imageUri    = imageUri?.toString()
        )

        saveButton.isEnabled = false
        lifecycleScope.launch {
            val success = FirestoreRepository.addExpense(expense)
            saveButton.isEnabled = true
            if (success) {
                Log.i(TAG, "Expense saved — finishing activity")
                Toast.makeText(this@AddExpenseActivity, "Expense saved", Toast.LENGTH_SHORT).show()
                finish()
            } else {
                Log.e(TAG, "Expense save returned false")
                Toast.makeText(this@AddExpenseActivity, "Failed to save expense", Toast.LENGTH_SHORT).show()
            }
        }
    }
}
