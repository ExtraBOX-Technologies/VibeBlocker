package tech.extrabox.vibeblocker.ui

import android.app.Activity
import android.app.AlertDialog
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.widget.EditText
import android.widget.ListView
import android.widget.TextView
import java.time.Instant
import java.util.Locale
import tech.extrabox.vibeblocker.R
import tech.extrabox.vibeblocker.VibeBlockerApp
import tech.extrabox.vibeblocker.list.Action
import tech.extrabox.vibeblocker.list.ListEntry

/** Every number and range as it stands now, newest first, each changeable with a tap. */
class ListActivity : Activity() {

    private val app: VibeBlockerApp
        get() = VibeBlockerApp.from(this)

    private var allEntries: List<ListEntry> = emptyList()

    private lateinit var titleView: TextView
    private lateinit var filter: EditText
    private lateinit var empty: TextView
    private lateinit var adapter: TwoLineAdapter<ListEntry>

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_list)
        titleView = findViewById(R.id.title)
        filter = findViewById(R.id.filter)
        empty = findViewById(R.id.empty)
        empty.setText(R.string.list_empty)
        adapter = TwoLineAdapter(
            context = this,
            firstLine = { entry ->
                getString(R.string.list_line, entry.target, actionLabel(this, entry.action))
            },
            secondLine = { entry ->
                listOf(entry.description, formatTime(entry.date))
                    .filter { it.isNotEmpty() }
                    .joinToString(separator = " · ")
            },
        )
        val listView = findViewById<ListView>(R.id.entries)
        listView.adapter = adapter
        listView.setOnItemClickListener { _, _, position, _ ->
            offerChanges(adapter.getItem(position))
        }
        filter.addTextChangedListener(FilterWatcher { showFiltered() })
    }

    override fun onResume() {
        super.onResume()
        load()
    }

    private fun load() {
        app.background.execute {
            val entries = app.repository.rules().latest()
            runOnUiThread {
                allEntries = entries
                val count = entries.size
                titleView.text = resources.getQuantityString(R.plurals.list_count, count, count)
                showFiltered()
            }
        }
    }

    private fun showFiltered() {
        val query = filter.text.toString().trim().lowercase(Locale.getDefault())
        val digits = query.filter { it.isDigit() }
        adapter.items = when {
            query.isEmpty() -> allEntries
            else -> allEntries.filter { entry ->
                (digits.isNotEmpty() && digits in entry.target) ||
                    query in entry.description.lowercase(Locale.getDefault())
            }
        }
        empty.visibility = if (allEntries.isEmpty()) View.VISIBLE else View.GONE
    }

    private fun offerChanges(entry: ListEntry) {
        val otherActions = Action.entries.filter { it != entry.action }
        val labels = otherActions.map { getString(R.string.change_to, actionLabel(this, it)) } +
            getString(R.string.copy_number)
        AlertDialog.Builder(this)
            .setTitle(entry.target)
            .setItems(labels.toTypedArray()) { _, which ->
                when (val action = otherActions.getOrNull(which)) {
                    null -> copyNumber(this, entry.target)
                    else -> change(entry = entry, action = action)
                }
            }
            .show()
    }

    private fun change(entry: ListEntry, action: Action) {
        val changed = entry.copy(
            date = Instant.now(),
            action = action,
            reporter = ListEntry.REPORTER_ME,
        )
        app.background.execute {
            app.repository.add(listOf(changed))
            runOnUiThread { load() }
        }
    }

    private class FilterWatcher(private val onChange: () -> Unit) : TextWatcher {
        override fun beforeTextChanged(text: CharSequence?, start: Int, count: Int, after: Int) {
        }

        override fun onTextChanged(text: CharSequence?, start: Int, before: Int, count: Int) {
        }

        override fun afterTextChanged(text: Editable?) {
            onChange()
        }
    }
}
