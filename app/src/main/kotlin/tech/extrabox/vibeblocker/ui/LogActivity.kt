package tech.extrabox.vibeblocker.ui

import android.app.Activity
import android.app.AlertDialog
import android.os.Bundle
import android.view.View
import android.widget.ListView
import android.widget.TextView
import android.widget.Toast
import java.time.Instant
import tech.extrabox.vibeblocker.R
import tech.extrabox.vibeblocker.VibeBlockerApp
import tech.extrabox.vibeblocker.list.Action
import tech.extrabox.vibeblocker.list.ListEntry
import tech.extrabox.vibeblocker.screening.LogEntry
import tech.extrabox.vibeblocker.screening.Reason
import tech.extrabox.vibeblocker.screening.Verdict

/** What screening rejected or silenced, newest first, so a wrong block is easy to spot and undo. */
class LogActivity : Activity() {

    private val app: VibeBlockerApp
        get() = VibeBlockerApp.from(this)

    private lateinit var empty: TextView
    private lateinit var adapter: TwoLineAdapter<LogEntry>

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_list)
        findViewById<TextView>(R.id.title).setText(R.string.log_title)
        findViewById<View>(R.id.filter).visibility = View.GONE
        empty = findViewById(R.id.empty)
        empty.setText(R.string.log_empty)
        adapter = TwoLineAdapter(context = this, firstLine = ::firstLine, secondLine = ::secondLine)
        val listView = findViewById<ListView>(R.id.entries)
        listView.adapter = adapter
        listView.setOnItemClickListener { _, _, position, _ ->
            offerActions(adapter.getItem(position))
        }
    }

    override fun onResume() {
        super.onResume()
        app.background.execute {
            val entries = app.screeningLog.newestFirst()
            runOnUiThread {
                adapter.items = entries
                empty.visibility = if (entries.isEmpty()) View.VISIBLE else View.GONE
            }
        }
    }

    private fun firstLine(entry: LogEntry): String {
        val verdict = when (entry.verdict) {
            Verdict.REJECT -> getString(R.string.log_rejected)
            else -> getString(R.string.log_silenced)
        }
        val number = entry.number ?: getString(R.string.log_withheld)
        return getString(R.string.list_line, verdict, number)
    }

    private fun secondLine(entry: LogEntry): String {
        val why = when {
            entry.reason == Reason.UNKNOWN_CALLER -> getString(R.string.log_unknown_caller)
            entry.matchedTarget != null && entry.matchedTarget != entry.number -> {
                getString(R.string.log_matched, entry.matchedTarget)
            }
            else -> ""
        }
        return listOf(formatTime(entry.time), entry.description, why)
            .filter { it.isNotEmpty() }
            .joinToString(separator = " · ")
    }

    private fun offerActions(entry: LogEntry) {
        val number = entry.number
        if (number == null || !ListEntry.isValidTarget(number)) {
            Toast.makeText(this, R.string.log_withheld, Toast.LENGTH_SHORT).show()
        } else {
            val labels = arrayOf(getString(R.string.log_allow), getString(R.string.copy_number))
            AlertDialog.Builder(this)
                .setTitle(number)
                .setItems(labels) { _, which ->
                    when (which) {
                        0 -> allow(number)
                        else -> copyNumber(this, number)
                    }
                }
                .show()
        }
    }

    private fun allow(number: String) {
        val entry = ListEntry(
            date = Instant.now(),
            action = Action.ALLOW,
            target = number,
            reporter = ListEntry.REPORTER_ME,
            description = getString(R.string.log_allowed_description),
        )
        app.background.execute { app.repository.add(listOf(entry)) }
        val message = getString(R.string.added, number, actionLabel(this, Action.ALLOW))
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }
}
