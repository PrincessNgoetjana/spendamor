# SpendAmor

**SpendAmor** is a modern Android expense-tracking app built with Kotlin and Firebase. Users can record spending, set per-category budget goals, visualise progress, receive AI-style spending insights, and export their data as a CSV file.

---

## Features

### Authentication
- Username/password login and registration via Firebase Authentication
- Usernames are stored in Firestore; the app never exposes the underlying email to the user

### Add Expense
- Record category, description, amount, date, start and end time
- Optionally attach a receipt photo from the camera or gallery

### View Expenses
- Browse all expenses in a card-style list
- Dates, times, and category shown per entry

### Budget Goals
- Set a **minimum** and **maximum** monthly spending target per category
- Goals are stored in Firestore and used across all analytics screens

### Categories
- Create and manage custom spending categories
- Categories appear in all expense-entry and goal screens

### Analytics (Graph)
- Bar chart of amount spent per category for any user-selected period
- Preset period shortcuts: This Month / Last 30 Days / Last 90 Days / All Time
- Manual date-range input (dd/MM/yyyy format)
- Dashed amber line = min-goal threshold per bar
- Dashed rose line = max-goal threshold per bar
- Bars colour-coded: emerald (on track), amber (below min), rose (over max)

### Goal Progress
- Full-screen view of this month's spending against each category's min/max goal
- Donut ring showing total spent as a percentage of total max budget
- Summary chips: On track / Over budget / Below minimum category counts
- Per-category horizontal progress bars with goal-zone highlighting

---

## Custom Features

### 1 — Spending Insights

**Screen:** Insights (💡 icon on the home screen)

The Insights screen analyses the current user's Firestore data for the **current calendar month** and generates a set of plain-language insight cards. Each card has a colour-coded icon (emerald = good, amber = warning, rose = danger, purple = information) and a concise message.

**Insight types generated:**

| Type | Condition | Example message |
|------|-----------|-----------------|
| Monthly summary | Always shown when there are expenses | "You've spent R1 250.00 across 4 categories. That's 62% of your total max budget." |
| Top spending category | Always shown when there are expenses | "Food is your highest-spend category at R480.00 (38% of total)." |
| Largest transaction | Always shown when there are expenses | "R320.00 — Woolworths groceries (Food) on 28/05/2026." |
| Over budget | Spending > max goal for a category | "You've spent R580.00 in Entertainment — R80.00 over your R500.00 max goal." |
| Approaching limit | Spending 80–99% of max goal | "You're at 91% of your Transport max goal — only R45.00 remaining." |
| Below minimum | Spending < min goal (or zero) | "You've only spent R30.00 in Health so far — R70.00 below your R100.00 minimum." |
| All on track | No over/approaching/under issues | "Great work! All 5 budget goals are within their spending range this month." |
| No goals set | User has no budget goals | "Set min and max spending goals per category to unlock personalised advice." |

**Implementation details:**
- `InsightsActivity.kt` — fetches expenses and goals from Firestore, filters to the current calendar month, calls `buildInsights()` to produce a `List<Insight>`, then builds each card programmatically via `addInsightCard()`.
- `activity_insights.xml` — sky-blue header + `insightContainer` LinearLayout that receives the cards.
- No third-party charting library required; cards are plain `CardView` + `TextView` instances built with `GradientDrawable` coloured emoji boxes.
- Data is refreshed every time the screen resumes (`onResume`) so it stays in sync with newly added expenses.

---

### 2 — Export to CSV

**Screen:** Export (📤 icon on the home screen)

The Export screen lets the user download all expenses for a chosen period as a **comma-separated values (CSV) file** that opens correctly in Excel and Google Sheets.

**How to use:**

1. Select a period using the preset buttons (**Month / 30 days / 90 days / All**) or enter a custom date range in `dd/MM/yyyy` format and tap **Go**.
2. The preview line updates to show how many expenses are in the selected period.
3. Tap **Export as CSV** — the device's share sheet opens, allowing the file to be saved to Google Drive, emailed, sent via WhatsApp, or opened directly in a spreadsheet app.

**CSV format:**

```
Date,Category,Description,Amount,Start Time,End Time
28/05/2026,Food,"Woolworths groceries",320.0,09:15,09:45
27/05/2026,Transport,"Uber to office",95.5,07:30,08:10
```

- Rows are sorted **newest first**.
- Description is double-quoted; any internal double-quote characters are escaped by doubling them (RFC 4180).
- No `WRITE_EXTERNAL_STORAGE` permission is required — the file is written to the app's internal cache directory (`cacheDir/exports/`) and shared through `FileProvider`.

**Implementation details:**
- `ExportActivity.kt` — mirrors the period-selection logic from `GraphActivity`; calls `FirestoreRepository.getAllExpenses()`, filters in-memory, builds the CSV string in `buildCsv()`, writes to `cacheDir/exports/<filename>.csv`, then fires an `ACTION_SEND` intent via `FileProvider`.
- `activity_export.xml` — emerald-themed header, period selector card, preview/export card, and a format-info card explaining which columns are included.
- `file_paths.xml` — updated to include `<cache-path name="exports" path="exports/" />` so `FileProvider` can serve files from that directory.
- The Export button is disabled until at least one expense is loaded for the selected period, preventing empty file exports.

---

## Tech Stack

| Component | Technology |
|-----------|-----------|
| Language | Kotlin |
| UI | XML layouts + AndroidX (AppCompat, CardView, Material) |
| Authentication | Firebase Authentication (email/password) |
| Database | Cloud Firestore |
| Coroutines | kotlinx-coroutines-android |
| File sharing | AndroidX FileProvider |
| Charts | Custom `View` subclasses (`CategoryBarChartView`, `GoalProgressView`, `BudgetRingView`) |
| Build system | Gradle (Kotlin DSL) |

---

## Project Structure

| File | Purpose |
|------|---------|
| `MainActivity` | Dashboard: totals, goal-progress widget, navigation |
| `LoginActivity` | Login and registration |
| `AddExpenseActivity` | Record a new expense with optional receipt photo |
| `ExpenseActivity` | Browse all recorded expenses |
| `CategoryActivity` | Create and manage spending categories |
| `BudgetGoalActivity` | Set per-category min/max monthly goals |
| `GraphActivity` | Bar chart of spending per category over a selected period |
| `GoalProgressActivity` | Full-screen goal progress with donut ring |
| `InsightsActivity` | **[Custom]** Month spending insights with plain-language cards |
| `ExportActivity` | **[Custom]** Export expenses to CSV via the share sheet |
| `FirestoreRepository` | Single source of truth for all Firestore reads/writes |
| `CategoryBarChartView` | Custom bar chart with per-bar goal lines |
| `GoalProgressView` | Custom progress-bar widget showing spend vs. min/max goal |
| `BudgetRingView` | Custom donut ring for overall budget progress |
| `Expense` / `BudgetGoal` | Data models with Firestore serialisation |

---

## How to Run

1. Clone the repository:
   ```bash
   git clone https://github.com/EMGPMD/prog7313-part-2-late-submission-PrincessNgoetjana.git
   ```
2. Open in **Android Studio** (Hedgehog or later).
3. Add your `google-services.json` to `app/` (Firebase project with Authentication and Firestore enabled).
4. Build and run on an emulator or physical device (API 24+).

---

## Usage

1. Register or log in with a username and password.
2. Create categories (e.g. Food, Transport, Entertainment).
3. Set min/max budget goals per category.
4. Add expenses throughout the month.
5. Check the **dashboard** for a quick progress overview.
6. Open **Analytics** for a bar chart across any date range.
7. Open **Goal Progress** for the donut ring and per-category breakdown.
8. Open **Insights** to read personalised spending advice for the current month.
9. Open **Export** to download your expenses as a CSV file.

---

## Date Format

All dates must be entered in `dd/MM/yyyy` format, e.g. `30/04/2026`.

## youtube link 
https://youtu.be/Mt2TXKGkuvo 

---

## Author

**Princess Ngoetjana — ST10092184**
