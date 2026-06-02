package com.example.spendamor

import android.app.DatePickerDialog
import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.FileProvider
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Lets the user export their Firestore expenses as a CSV file for any period
 * they choose.
 *
 * Period selection mirrors [GraphActivity] — four presets (this month / last
 * 30 / last 90 / all time) plus a free-form dd/MM/yyyy range.  Once a range
 * is chosen the view shows a preview count so the user knows how many rows
 * will be exported before tapping the button.
 *
 * CSV columns: Date, Category, Description, Amount, Start Time, End Time.
 * Description values are double-quoted and internal quotes are escaped so the
 * file opens correctly in Excel and Google Sheets.
 *
 * The file is written to [Context.getCacheDir]/exports/ and shared via
 * [FileProvider] (no WRITE_EXTERNAL_STORAGE permission required).
 */
class ExportActivity : AppCompatActivity() {

    companion object { private const val TAG = "ExportActivity" }

    private lateinit var startDateInput: EditText
    private lateinit var endDateInput: EditText
    private lateinit var btnApply: Button
    private lateinit var btnThisMonth: Button
    private lateinit var btnLast30: Button
    private lateinit var btnLast90: Button
    private lateinit var btnAllTime: Button
    private lateinit var btnExport: Button
    private lateinit var tvPreviewCount: TextView
    private lateinit var tvPeriodLabel: TextView

    private val dateFmt = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())

    private var currentExpenses: List<Expense> = emptyList()
    private var currentPeriodLabel = "This month"

    // ── Lifecycle ─────────────────────────────────────────────────────────────

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_export)

        startDateInput = findViewById(R.id.startDateInput)
        endDateInput   = findViewById(R.id.endDateInput)
        btnApply       = findViewById(R.id.btnApplyFilter)
        btnThisMonth   = findViewById(R.id.btnThisMonth)
        btnLast30      = findViewById(R.id.btnLast30)
        btnLast90      = findViewById(R.id.btnLast90)
        btnAllTime     = findViewById(R.id.btnAllTime)
        btnExport      = findViewById(R.id.btnExport)
        tvPreviewCount = findViewById(R.id.tvPreviewCount)
        tvPeriodLabel  = findViewById(R.id.tvPeriodLabel)

        startDateInput.setOnClickListener { showDatePicker(startDateInput) }
        endDateInput.setOnClickListener   { showDatePicker(endDateInput) }

        btnApply.setOnClickListener {
            val startText = startDateInput.text.toString().trim()
            val endText   = endDateInput.text.toString().trim()
            if (startText.isEmpty() || endText.isEmpty()) {
                Toast.makeText(this, "Enter both start and end dates", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val start = parseDate(startText)
            val end   = parseDate(endText)
            if (start == null || end == null) {
                Toast.makeText(this, "Use format dd/MM/yyyy", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            loadExpenses(start, end, "$startText – $endText")
        }

        btnThisMonth.setOnClickListener { applyPreset(thisMonthRange(), "This month") }
        btnLast30.setOnClickListener    { applyPreset(lastNDays(30),    "Last 30 days") }
        btnLast90.setOnClickListener    { applyPreset(lastNDays(90),    "Last 90 days") }
        btnAllTime.setOnClickListener   { loadExpenses(null, null, "All time") }
        btnExport.setOnClickListener    { exportCsv() }

        applyPreset(thisMonthRange(), "This month")
        Log.d(TAG, "onCreate")
    }

    // ── Period selection ──────────────────────────────────────────────────────

    /**
     * Fills the date input fields with the preset [range], then triggers a data
     * load.  Keeps the text inputs in sync with whatever range is currently active
     * so the user can see and fine-tune the dates that were applied.
     */
    private fun applyPreset(range: Pair<Date, Date>, label: String) {
        startDateInput.setText(dateFmt.format(range.first))
        endDateInput.setText(dateFmt.format(range.second))
        loadExpenses(range.first, range.second, label)
    }

    /**
     * Fetches all expenses from Firestore and filters to [startDate]–[endDate].
     * Passing null for both dates returns all expenses (all-time export).
     * Updates the preview count label and enables/disables the Export button
     * depending on whether the filtered list has any rows.
     */
    private fun loadExpenses(startDate: Date?, endDate: Date?, periodLabel: String) {
        currentPeriodLabel  = periodLabel
        tvPeriodLabel.text  = periodLabel
        tvPreviewCount.text = "Loading…"
        btnExport.isEnabled = false

        lifecycleScope.launch {
            val all = FirestoreRepository.getAllExpenses()
            currentExpenses = if (startDate != null && endDate != null) {
                all.filter { e ->
                    val d = parseDate(e.date)
                    d != null && !d.before(startDate) && !d.after(endDate)
                }
            } else {
                all
            }
            val n = currentExpenses.size
            tvPreviewCount.text = when {
                n == 0 -> "No expenses in this period"
                n == 1 -> "1 expense ready to export"
                else   -> "$n expenses ready to export"
            }
            btnExport.isEnabled = n > 0
            Log.d(TAG, "Loaded $n expenses for '$periodLabel'")
        }
    }

    // ── CSV export ────────────────────────────────────────────────────────────

    /**
     * Writes [currentExpenses] to a CSV file in [Context.getCacheDir]/exports/,
     * then fires an [Intent.ACTION_SEND] intent so the user can share the file
     * via any installed app (Drive, Gmail, WhatsApp, etc.).
     *
     * Uses [FileProvider] to create a content URI — no WRITE_EXTERNAL_STORAGE
     * permission is needed on any supported API level.
     */
    private fun exportCsv() {
        if (currentExpenses.isEmpty()) return

        val csv      = buildCsv(currentExpenses)
        val startStr = startDateInput.text.toString().replace("/", "")
        val endStr   = endDateInput.text.toString().replace("/", "")
        val filename = if (startStr.isNotEmpty() && endStr.isNotEmpty())
            "spendamor_${startStr}_to_${endStr}.csv"
        else
            "spendamor_all_time.csv"

        try {
            val exportsDir = File(cacheDir, "exports")
            exportsDir.mkdirs()
            val file = File(exportsDir, filename)
            file.writeText(csv, Charsets.UTF_8)

            val uri = FileProvider.getUriForFile(this, "${packageName}.fileprovider", file)
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/csv"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "SpendAmor Expenses — $currentPeriodLabel")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(Intent.createChooser(shareIntent, "Share expenses CSV"))
            Log.i(TAG, "CSV shared: $filename (${currentExpenses.size} rows)")
        } catch (e: Exception) {
            Log.e(TAG, "CSV export failed", e)
            Toast.makeText(this, "Export failed: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    /**
     * Builds a CSV string from [expenses].
     *
     * Description is double-quoted; internal double-quotes are escaped by
     * doubling them (RFC 4180 convention).  Category and other short fields
     * are left unquoted — they are validated on input to contain no commas.
     */
    private fun buildCsv(expenses: List<Expense>): String {
        val sb = StringBuilder()
        sb.appendLine("Date,Category,Description,Amount,Start Time,End Time")
        for (e in expenses.sortedWith(compareByDescending { it.date })) {
            val safeDesc = e.description.replace("\"", "\"\"")
            sb.appendLine("${e.date},${e.category},\"$safeDesc\",${e.amount},${e.startTime},${e.endTime}")
        }
        return sb.toString()
    }

    // ── Date helpers ──────────────────────────────────────────────────────────

    private fun showDatePicker(field: EditText) {
        val cal = Calendar.getInstance()
        DatePickerDialog(this, { _, year, month, day ->
            field.setText("%02d/%02d/%04d".format(day, month + 1, year))
        }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show()
    }

    /** Parses a dd/MM/yyyy string; returns null without throwing on malformed input. */
    private fun parseDate(text: String): Date? = try {
        dateFmt.parse(text)
    } catch (_: Exception) { null }

    /** Returns a date range from the first day of the current month through today. */
    private fun thisMonthRange(): Pair<Date, Date> {
        val cal = Calendar.getInstance()
        cal.set(Calendar.DAY_OF_MONTH, 1)
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        return Pair(cal.time, Date())
    }

    /** Returns a date range from [n] days ago through today (inclusive). */
    private fun lastNDays(n: Int): Pair<Date, Date> {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -n)
        return Pair(cal.time, Date())
    }
}
