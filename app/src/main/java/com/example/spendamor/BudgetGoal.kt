package com.example.spendamor

/**
 * Represents a monthly spending goal for one category.
 *
 * [category] doubles as the Firestore document ID (see [FirestoreRepository.saveBudgetGoal]),
 * which means there is at most one active goal per category per user.  Saving a new goal
 * for an existing category silently overwrites the previous one.
 *
 * [minAmount] is the floor the user wants to stay above (e.g. "I should spend at least
 * R200 on Groceries this month").  [maxAmount] is the ceiling they must not exceed.
 */
data class BudgetGoal(
    val category:  String,
    val minAmount: Double,
    val maxAmount: Double
) {
    /**
     * Serialises the goal fields for Firestore.
     * The category is intentionally excluded — it is stored as the document ID,
     * not as a field, to avoid duplication and enable the upsert pattern in
     * [FirestoreRepository.saveBudgetGoal].
     */
    fun toMap(): Map<String, Any> = mapOf(
        "minAmount" to minAmount,
        "maxAmount" to maxAmount
    )
}
