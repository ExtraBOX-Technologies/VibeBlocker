package tech.extrabox.vibeblocker.ui

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.ListView
import android.widget.TextView
import android.widget.Toast
import java.time.Instant
import java.time.LocalDate
import java.util.Locale
import tech.extrabox.vibeblocker.R
import tech.extrabox.vibeblocker.VibeBlockerApp
import tech.extrabox.vibeblocker.list.Action
import tech.extrabox.vibeblocker.list.ImportResult
import tech.extrabox.vibeblocker.list.ListEntry
import tech.extrabox.vibeblocker.list.importNumbers

/**
 * Every number and range as it stands now, newest first, each changeable with a tap. Numbers are
 * added, imported and exported from here.
 */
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
        findViewById<Button>(R.id.list_add).setOnClickListener {
            showAddNumberDialog(this) { load() }
        }
        findViewById<Button>(R.id.list_import).setOnClickListener { pickImportFile() }
        findViewById<Button>(R.id.list_export).setOnClickListener { pickExportFile() }
    }

    override fun onResume() {
        super.onResume()
        load()
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        val uri = data?.data.takeIf { resultCode == RESULT_OK }
        when (requestCode) {
            REQUEST_IMPORT -> uri?.let(::importFrom)
            REQUEST_EXPORT -> uri?.let(::exportTo)
        }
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

    private fun pickImportFile() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT)
            .addCategory(Intent.CATEGORY_OPENABLE)
            .setType("text/*")
        startActivityForResult(intent, REQUEST_IMPORT)
    }

    private fun importFrom(uri: Uri) {
        app.background.execute {
            val lines = runCatching {
                contentResolver.openInputStream(uri)?.use { stream ->
                    stream.readBytes().toString(Charsets.UTF_8).lines()
                }
            }.getOrNull()
            val result = lines?.let {
                importNumbers(
                    lines = it,
                    rules = app.repository.rules(),
                    now = Instant.now(),
                    description = getString(R.string.import_description),
                    normalize = app.phoneNumbers::normalizeTyped,
                    isEmergency = app.phoneNumbers::isEmergency,
                )
            }
            result?.let { app.repository.add(it.entries) }
            runOnUiThread { showImportResult(result) }
        }
    }

    private fun showImportResult(result: ImportResult?) {
        if (isFinishing || isDestroyed) {
            return
        }
        if (result == null) {
            Toast.makeText(this, R.string.file_failed, Toast.LENGTH_LONG).show()
        } else {
            val summary = getString(
                R.string.import_summary,
                result.entries.size,
                result.alreadyListed,
                result.notNumbers.size,
                result.emergencyNumbers.size,
            )
            val examples = (result.notNumbers + result.emergencyNumbers).take(MAX_EXAMPLES)
            val examplesText = examples.joinToString(separator = "\n")
            val message = when {
                examples.isEmpty() -> summary
                else -> summary + getString(R.string.import_examples, examplesText)
            }
            AlertDialog.Builder(this)
                .setTitle(R.string.import_title)
                .setMessage(message)
                .setPositiveButton(android.R.string.ok, null)
                .show()
            load()
        }
    }

    private fun pickExportFile() {
        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT)
            .addCategory(Intent.CATEGORY_OPENABLE)
            .setType("text/plain")
            .putExtra(
                Intent.EXTRA_TITLE,
                getString(R.string.export_file_name, LocalDate.now().toString()),
            )
        startActivityForResult(intent, REQUEST_EXPORT)
    }

    private fun exportTo(uri: Uri) {
        app.background.execute {
            val written = runCatching {
                val stream = requireNotNull(contentResolver.openOutputStream(uri, "wt")) {
                    "No stream for $uri"
                }
                stream.use { it.write(app.repository.exportText().toByteArray(Charsets.UTF_8)) }
            }.isSuccess
            runOnUiThread {
                val message = if (written) R.string.exported else R.string.file_failed
                Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
            }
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

    companion object {
        private const val REQUEST_IMPORT = 1
        private const val REQUEST_EXPORT = 2
        private const val MAX_EXAMPLES = 5
    }
}
