# SpendAmor 

**SpendAmor** is a modern Android budget tracking application designed to help users manage their expenses efficiently. The app provides a clean dashboard interface, supports expense tracking with images, and allows users to monitor spending against budget goals.

---

##  Features

**User Login**

  * Simple login screen with username and password navigation

 **Add Expense**

  * Capture:

    * Category
    * Description
    * Amount
    * Date
    * Start & End Time
  * 📷 Attach an image to each expense

**View Expenses**

  * Display all expenses in a modern card-style layout
  * View images associated with expenses
  * See time and date information clearly

* **Filtering & Analytics**

  * Filter expenses by a user-selected date range
  * Calculate and display **total spending per category**

  **Budget Goals**

  * Set minimum and maximum monthly budget goals

  **Categories**

  * Create and manage expense categories

  Offline Storage**

  * All data is stored locally using **SQLite database**

* **Modern UI**

  * Dashboard-style home screen
  * Card-based layouts
  * Blue-themed clean design

---

## 🛠️ Technologies Used

* **Kotlin**
* **Android Studio**
* **SQLite (SQLiteOpenHelper)**
* XML Layouts
* Android SDK Components

---

## Project Structure

* `MainActivity` – Dashboard/Home screen
* `LoginActivity` – Login screen
* `AddExpenseActivity` – Add expense with image support
* `ExpenseActivity` – View and filter expenses
* `CategoryActivity` – Manage categories
* `BudgetGoalActivity` – Set budget goals
* `DatabaseHelper` – SQLite database operations
* `Expense.kt` – Data model

---

## 🚀 How to Run

1. Clone the repository:

   ```bash
   git clone https://github.com/EMGPMD/prog7313-part-2-late-submission-PrincessNgoetjana.git
   ```

2. Open the project in **Android Studio**

3. Build the project:

   ```text
   Build → Rebuild Project
   ```

4. Run the app on:

   * Emulator, or
   * Physical Android device

---

##Usage

1. Log into the application
2. Add a new expense (including image if needed)
3. View all expenses
4. Filter expenses by date range
5. View total spending per category
6. Manage categories and budget goals

---

## Demo

The application includes a demonstration video showcasing:

* Navigation between screens
* Adding expenses
* Filtering and analytics
* UI functionality

---

## Notes

* Date format must be:

  ```
  dd/MM/yyyy
  ```
* Example:

  ```
  30/04/2026
  ```

---

##Author

**Princess Ngoetjana - ST10092184**

---

