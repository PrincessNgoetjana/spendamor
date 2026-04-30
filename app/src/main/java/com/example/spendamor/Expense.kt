package com.example.spendamor

data class Expense(
    val category: String,
    val description: String,
    val amount: Double,
    val date: String,
    val startTime: String,
    val endTime: String,
    val imageUri: String? = null
)