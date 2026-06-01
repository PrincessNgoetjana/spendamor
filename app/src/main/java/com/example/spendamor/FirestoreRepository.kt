package com.example.spendamor

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

/**
 * Single source of truth for all remote data access.
 *
 * Firestore data structure (all data is private per user):
 *
 *   users/{uid}                       ← profile document (stores username for lookup)
 *   users/{uid}/expenses/{auto-id}    ← individual expense records
 *   users/{uid}/categories/{auto-id}  ← user-defined category names
 *   users/{uid}/budgetGoals/{category} ← one document per category; category name = doc ID
 *                                         so re-saving a category overwrites rather than duplicates
 *
 * Auth strategy: Firebase Auth email/password is used, but the app only exposes a
 * "username" concept to the user.  The email is synthesised as username@spendamor.app
 * so the Firebase Auth API is satisfied while the user never needs to know or type
 * an email address.  This domain does not need to exist — Firebase does not validate
 * the domain portion of the email.
 *
 * All suspend functions return either a plain value (data classes / booleans) or a
 * nullable String where null = success and a non-null string = human-readable error
 * message suitable for showing in a Toast.  Callers never need to catch exceptions.
 */
object FirestoreRepository {

    private const val TAG = "FirestoreRepository"

    // Lazy init avoids a crash if Firebase is not yet initialised when the object is loaded.
    private val auth: FirebaseAuth       by lazy { FirebaseAuth.getInstance() }
    private val db:   FirebaseFirestore  by lazy { FirebaseFirestore.getInstance() }

    /** Throws if called while no user is signed in — every data method guards on this. */
    private val uid: String
        get() = auth.currentUser?.uid ?: error("User not authenticated")

    // ── Auth ─────────────────────────────────────────────────────────────────

    /** Returns true if Firebase has a persisted session for the current device. */
    fun isLoggedIn(): Boolean = auth.currentUser != null

    /** Clears the Firebase Auth session from this device. */
    fun signOut() {
        Log.i(TAG, "Signing out user uid=${auth.currentUser?.uid}")
        auth.signOut()
    }

    /**
     * Converts a plain username to an email-format string required by Firebase Auth.
     * Lower-casing ensures that "Alice" and "alice" map to the same account.
     */
    private fun emailFor(username: String) = "${username.lowercase()}@spendamor.app"

    /**
     * Creates a new Firebase Auth account and stores the chosen username in Firestore
     * so it can be shown in the UI.
     *
     * @return null on success; a human-readable error string on failure.
     */
    suspend fun registerUser(username: String, password: String): String? {
        Log.i(TAG, "Attempting to register username='$username'")
        return try {
            val result = auth.createUserWithEmailAndPassword(emailFor(username), password).await()
            val newUid = result.user!!.uid
            Log.d(TAG, "Firebase Auth account created uid=$newUid")

            // Store the username so the dashboard can display it without knowing the email.
            db.collection("users").document(newUid)
                .set(mapOf("username" to username))
                .await()
            Log.i(TAG, "Registration successful uid=$newUid username='$username'")
            null
        } catch (e: FirebaseAuthUserCollisionException) {
            // The synthesised email already exists → another user claimed this username.
            Log.w(TAG, "Registration blocked — username '$username' already taken")
            "Username already taken"
        } catch (e: FirebaseAuthWeakPasswordException) {
            // Firebase enforces ≥ 6 characters server-side; LoginActivity validates this
            // client-side first, but this catch handles any bypass of that check.
            Log.w(TAG, "Registration rejected — weak password for username='$username'")
            "Password must be at least 6 characters"
        } catch (e: Exception) {
            Log.e(TAG, "Registration failed for username='$username'", e)
            "Registration failed: ${e.message}"
        }
    }

    /**
     * Signs in using Firebase Auth.
     *
     * @return null on success; a human-readable error string on failure.
     */
    suspend fun loginUser(username: String, password: String): String? {
        Log.i(TAG, "Login attempt for username='$username'")
        return try {
            auth.signInWithEmailAndPassword(emailFor(username), password).await()
            Log.i(TAG, "Login successful for username='$username' uid=${auth.currentUser?.uid}")
            null
        } catch (e: FirebaseAuthInvalidCredentialsException) {
            // Wrong password — do not distinguish from "no such user" to prevent user enumeration.
            Log.w(TAG, "Login failed — invalid credentials for username='$username'")
            "Invalid username or password"
        } catch (e: FirebaseAuthInvalidUserException) {
            // No account exists for this synthesised email.
            Log.w(TAG, "Login failed — no account found for username='$username'")
            "Invalid username or password"
        } catch (e: Exception) {
            Log.e(TAG, "Login error for username='$username'", e)
            "Login failed: ${e.message}"
        }
    }

    // ── Expenses ──────────────────────────────────────────────────────────────

    /**
     * Writes a new expense document.  Firestore auto-generates the document ID so
     * there is no risk of key collisions between concurrent saves.
     */
    suspend fun addExpense(expense: Expense): Boolean {
        Log.d(TAG, "Saving expense: category='${expense.category}' amount=${expense.amount} date='${expense.date}'")
        return try {
            db.collection("users").document(uid)
                .collection("expenses")
                .add(expense.toMap())
                .await()
            Log.i(TAG, "Expense saved successfully for uid=$uid")
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to save expense for uid=$uid", e)
            false
        }
    }

    /**
     * Fetches all expenses for the signed-in user.
     * Documents with any missing required field are silently dropped via mapNotNull
     * rather than crashing — this tolerates documents written by older app versions
     * that may have had a different schema.
     */
    suspend fun getAllExpenses(): List<Expense> {
        Log.d(TAG, "Fetching all expenses for uid=$uid")
        return try {
            val docs = db.collection("users").document(uid)
                .collection("expenses")
                .get()
                .await()
                .documents

            val expenses = docs.mapNotNull { doc ->
                Expense(
                    category    = doc.getString("category")    ?: return@mapNotNull null,
                    description = doc.getString("description") ?: return@mapNotNull null,
                    amount      = doc.getDouble("amount")      ?: return@mapNotNull null,
                    date        = doc.getString("date")        ?: return@mapNotNull null,
                    startTime   = doc.getString("startTime")   ?: return@mapNotNull null,
                    endTime     = doc.getString("endTime")     ?: return@mapNotNull null,
                    imageUri    = doc.getString("imageUri")    // nullable — no receipt is valid
                )
            }
            Log.d(TAG, "Fetched ${expenses.size} expenses (${docs.size - expenses.size} skipped due to missing fields)")
            expenses
        } catch (e: Exception) {
            Log.e(TAG, "Failed to fetch expenses for uid=$uid", e)
            emptyList()
        }
    }

    // ── Categories ────────────────────────────────────────────────────────────

    /** Adds a new category.  Duplicate names are allowed at the Firestore level. */
    suspend fun addCategory(name: String): Boolean {
        Log.d(TAG, "Adding category '$name' for uid=$uid")
        return try {
            db.collection("users").document(uid)
                .collection("categories")
                .add(mapOf("name" to name))
                .await()
            Log.i(TAG, "Category '$name' added successfully")
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to add category '$name'", e)
            false
        }
    }

    /**
     * Returns category names sorted alphabetically so spinners and lists are
     * presented consistently regardless of insertion order.
     */
    suspend fun getAllCategories(): List<String> {
        Log.d(TAG, "Fetching categories for uid=$uid")
        return try {
            val categories = db.collection("users").document(uid)
                .collection("categories")
                .get()
                .await()
                .documents
                .mapNotNull { it.getString("name") }
                .sorted()
            Log.d(TAG, "Fetched ${categories.size} categories")
            categories
        } catch (e: Exception) {
            Log.e(TAG, "Failed to fetch categories for uid=$uid", e)
            emptyList()
        }
    }

    // ── Budget Goals ──────────────────────────────────────────────────────────

    /**
     * Upserts a budget goal.  The category name is used as the Firestore document ID,
     * so calling this twice for "Food" replaces the first goal rather than creating a
     * duplicate.  set() (not add()) is intentional here.
     */
    suspend fun saveBudgetGoal(goal: BudgetGoal): Boolean {
        Log.d(TAG, "Saving budget goal: category='${goal.category}' min=${goal.minAmount} max=${goal.maxAmount}")
        return try {
            db.collection("users").document(uid)
                .collection("budgetGoals")
                .document(goal.category)   // category as doc ID → natural upsert
                .set(goal.toMap())
                .await()
            Log.i(TAG, "Budget goal saved for category='${goal.category}'")
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to save budget goal for category='${goal.category}'", e)
            false
        }
    }

    /** Retrieves all budget goals.  The document ID is used as the category name. */
    suspend fun getAllBudgetGoals(): List<BudgetGoal> {
        Log.d(TAG, "Fetching budget goals for uid=$uid")
        return try {
            val goals = db.collection("users").document(uid)
                .collection("budgetGoals")
                .get()
                .await()
                .documents
                .mapNotNull { doc ->
                    BudgetGoal(
                        category  = doc.id,
                        minAmount = doc.getDouble("minAmount") ?: return@mapNotNull null,
                        maxAmount = doc.getDouble("maxAmount") ?: return@mapNotNull null
                    )
                }
            Log.d(TAG, "Fetched ${goals.size} budget goals")
            goals
        } catch (e: Exception) {
            Log.e(TAG, "Failed to fetch budget goals for uid=$uid", e)
            emptyList()
        }
    }
}
