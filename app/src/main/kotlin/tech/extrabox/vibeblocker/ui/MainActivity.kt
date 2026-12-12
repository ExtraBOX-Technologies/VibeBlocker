package tech.extrabox.vibeblocker.ui

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.app.role.RoleManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.RadioGroup
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import java.time.Instant
import java.time.LocalDate
import tech.extrabox.vibeblocker.R
import tech.extrabox.vibeblocker.VibeBlockerApp
import tech.extrabox.vibeblocker.list.Action
import tech.extrabox.vibeblocker.list.ImportResult
import tech.extrabox.vibeblocker.list.ListEntry
import tech.extrabox.vibeblocker.list.SyncStatus
import tech.extrabox.vibeblocker.list.importNumbers

class MainActivity : Activity() {

    private val app: VibeBlockerApp
        get() = VibeBlockerApp.from(this)

    private val roleManager: RoleManager
        get() = getSystemService(RoleManager::class.java)

    private lateinit var roleStatus: TextView
    private lateinit var roleButton: Button
    private lateinit var listCount: TextView
    private lateinit var folderStatus: TextView
    private lateinit var pickFolder: Button
    private lateinit var silenceUnknown: Switch
    private lateinit var numberField: EditText
    private lateinit var actionGroup: RadioGroup
    private lateinit var descriptionField: EditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        roleStatus = findViewById(R.id.role_status)
        roleButton = findViewById(R.id.role_button)
        listCount = findViewById(R.id.list_count)
        folderStatus = findViewById(R.id.folder_status)
        pickFolder = findViewById(R.id.pick_folder)
        silenceUnknown = findViewById(R.id.silence_unknown)
        numberField = findViewById(R.id.add_number)
        actionGroup = findViewById(R.id.add_action)
        descriptionField = findViewById(R.id.add_description)

        roleButton.setOnClickListener { requestScreeningRole() }
        pickFolder.setOnClickListener {
            startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT_TREE), REQUEST_FOLDER)
        }
        findViewById<Button>(R.id.view_list).setOnClickListener {
            startActivity(Intent(this, ListActivity::class.java))
        }
        findViewById<Button>(R.id.view_log).setOnClickListener {
            startActivity(Intent(this, LogActivity::class.java))
        }
        findViewById<Button>(R.id.add_button).setOnClickListener { addFromForm() }
        findViewById<Button>(R.id.import_button).setOnClickListener { pickImportFile() }
        findViewById<Button>(R.id.export_button).setOnClickListener { pickExportFile() }
    }

    override fun onResume() {
        super.onResume()
        showRoleStatus()
        silenceUnknown.setOnCheckedChangeListener(null)
        silenceUnknown.isChecked = app.silenceUnknownCallers && hasContactsPermission()
        silenceUnknown.setOnCheckedChangeListener { _, isChecked ->
            onSilenceUnknownChanged(isChecked)
        }
        syncAndShowList()
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        val uri = data?.data.takeIf { resultCode == RESULT_OK }
        when (requestCode) {
            REQUEST_ROLE -> showRoleStatus()
            REQUEST_FOLDER -> uri?.let(::useFolder)
            REQUEST_IMPORT -> uri?.let(::importFrom)
            REQUEST_EXPORT -> uri?.let(::exportTo)
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray,
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQUEST_CONTACTS) {
            val granted = grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED
            app.silenceUnknownCallers = granted
            silenceUnknown.isChecked = granted
            if (!granted) {
                Toast.makeText(this, R.string.contacts_needed, Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun showRoleStatus() {
        val available = roleManager.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING)
        val held = available && roleManager.isRoleHeld(RoleManager.ROLE_CALL_SCREENING)
        roleStatus.setText(
            when {
                !available -> R.string.role_unavailable
                held -> R.string.role_held
                else -> R.string.role_not_held
            },
        )
        roleButton.visibility = if (available && !held) Button.VISIBLE else Button.GONE
    }

    private fun requestScreeningRole() {
        val intent = roleManager.createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING)
        startActivityForResult(intent, REQUEST_ROLE)
    }

    private fun onSilenceUnknownChanged(isChecked: Boolean) {
        when {
            !isChecked -> app.silenceUnknownCallers = false
            hasContactsPermission() -> app.silenceUnknownCallers = true
            else -> requestPermissions(arrayOf(Manifest.permission.READ_CONTACTS), REQUEST_CONTACTS)
        }
    }

    private fun hasContactsPermission(): Boolean {
        val permission = checkSelfPermission(Manifest.permission.READ_CONTACTS)
        return permission == PackageManager.PERMISSION_GRANTED
    }

    private fun syncAndShowList() {
        app.background.execute {
            val status = app.repository.sync()
            val count = app.repository.rules().size
            val folderName = app.folderStore()?.let { store ->
                runCatching { store.folderName() }.getOrNull()
            }
            runOnUiThread { showList(count = count, status = status, folderName = folderName) }
        }
    }

    private fun showList(count: Int, status: SyncStatus, folderName: String?) {
        listCount.text = resources.getQuantityString(R.plurals.list_count, count, count)
        val name = folderName ?: getString(R.string.folder_unnamed)
        folderStatus.text = when (status) {
            SyncStatus.NO_FOLDER -> getString(R.string.folder_none)
            SyncStatus.SYNCED -> getString(R.string.folder_synced, name)
            SyncStatus.FOLDER_UNAVAILABLE -> getString(R.string.folder_unavailable, name)
        }
        pickFolder.setText(
            when (status) {
                SyncStatus.NO_FOLDER -> R.string.pick_folder
                else -> R.string.change_folder
            },
        )
    }

    private fun useFolder(treeUri: Uri) {
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        contentResolver.takePersistableUriPermission(treeUri, flags)
        app.folderUri
            ?.takeIf { it != treeUri }
            ?.let { old ->
                runCatching { contentResolver.releasePersistableUriPermission(old, flags) }
            }
        app.folderUri = treeUri
        syncAndShowList()
    }

    private fun addFromForm() {
        val input = numberField.text.toString().trim()
        val target = targetFrom(input)
        if (target != null) {
            val entry = ListEntry(
                date = Instant.now(),
                action = selectedAction(),
                target = target,
                reporter = ListEntry.REPORTER_ME,
                description = descriptionField.text.toString().trim(),
            )
            app.background.execute {
                app.repository.add(listOf(entry))
                runOnUiThread {
                    val message = getString(R.string.added, target, actionLabel(this, entry.action))
                    Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
                    numberField.text.clear()
                    descriptionField.text.clear()
                    syncAndShowList()
                }
            }
        }
    }

    /** The list target for what was typed, or null after showing why it can't be one. */
    private fun targetFrom(input: String): String? {
        val compact = input.filterNot { it.isWhitespace() || it == '-' || it == '(' || it == ')' }
        val isRange = compact.endsWith(ListEntry.RANGE_MARK)
        val target = when {
            isRange -> app.phoneNumbers.rangeTyped(compact)
            else -> app.phoneNumbers.normalizeTyped(compact)
        }
        val error = when {
            compact.isEmpty() -> R.string.error_empty
            app.phoneNumbers.isEmergency(compact) -> R.string.error_emergency
            isRange && target == null -> R.string.error_range
            target == null -> R.string.error_not_number
            else -> null
        }
        numberField.error = error?.let(::getString)
        return target.takeIf { error == null }
    }

    private fun selectedAction(): Action {
        return when (actionGroup.checkedRadioButtonId) {
            R.id.add_silence -> Action.SILENCE
            R.id.add_allow -> Action.ALLOW
            else -> Action.REJECT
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
            syncAndShowList()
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

    companion object {
        private const val REQUEST_ROLE = 1
        private const val REQUEST_FOLDER = 2
        private const val REQUEST_IMPORT = 3
        private const val REQUEST_EXPORT = 4
        private const val REQUEST_CONTACTS = 5
        private const val MAX_EXAMPLES = 5
    }
}
