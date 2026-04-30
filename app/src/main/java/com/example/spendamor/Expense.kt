package com.example.spendamor

data class Expense(
    val category: String,
    val description: String,
    val amount: Double,
    val date: String,
    val imageUri: String? = null
)