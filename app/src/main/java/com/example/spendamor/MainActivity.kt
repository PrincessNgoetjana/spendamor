findViewById<Button>(R.id.btnAdd).setOnClickListener {
    startActivity(Intent(this, AddExpenseActivity::class.java))
}

findViewById<Button>(R.id.btnView).setOnClickListener {
    startActivity(Intent(this, ExpenseActivity::class.java))
}

findViewById<Button>(R.id.btnBudget).setOnClickListener {
    startActivity(Intent(this, BudgetGoalActivity::class.java))
}

findViewById<Button>(R.id.btnCategory).setOnClickListener {
    startActivity(Intent(this, CategoryActivity::class.java))
}