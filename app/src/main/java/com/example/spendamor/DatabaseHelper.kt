package com.example.spendamor

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class DatabaseHelper(context: Context) :
    SQLiteOpenHelper(context, "SpendAmorDB", null, 2) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE expenses (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                category TEXT,
                description TEXT,
                amount REAL,
                date TEXT,
                startTime TEXT,
                endTime TEXT,
                imageUri TEXT
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE categories (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS expenses")
        db.execSQL("DROP TABLE IF EXISTS categories")
        onCreate(db)
    }

    fun insertExpense(expense: Expense): Boolean {
        val db = writableDatabase
        val values = ContentValues()
        values.put("category", expense.category)
        values.put("description", expense.description)
        values.put("amount", expense.amount)
        values.put("date", expense.date)
        values.put("startTime", expense.startTime)
        values.put("endTime", expense.endTime)
        values.put("imageUri", expense.imageUri)
        val result = db.insert("expenses", null, values)
        return result != -1L
    }

    fun getAllExpenses(): MutableList<Expense> {
        val expenses = mutableListOf<Expense>()
        val db = readableDatabase
        val cursor = db.rawQuery("SELECT * FROM expenses", null)
        if (cursor.moveToFirst()) {
            do {
                val expense = Expense(
                    category = cursor.getString(1),
                    description = cursor.getString(2),
                    amount = cursor.getDouble(3),
                    date = cursor.getString(4),
                    startTime = cursor.getString(5),
                    endTime = cursor.getString(6),
                    imageUri = cursor.getString(7)
                )
                expenses.add(expense)
            } while (cursor.moveToNext())
        }
        cursor.close()
        return expenses
    }

    fun addCategory(name: String): Boolean {
        val db = writableDatabase
        val values = ContentValues()
        values.put("name", name)
        val result = db.insert("categories", null, values)
        return result != -1L
    }

    fun getAllCategories(): MutableList<String> {
        val categories = mutableListOf<String>()
        val db = readableDatabase
        val cursor = db.rawQuery("SELECT * FROM categories", null)
        if (cursor.moveToFirst()) {
            do {
                categories.add(cursor.getString(1))
            } while (cursor.moveToNext())
        }
        cursor.close()
        return categories
    }
}