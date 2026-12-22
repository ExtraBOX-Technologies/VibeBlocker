package tech.extrabox.vibeblocker.ui

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.app.role.RoleManager
import android.content.Intent
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.CallLog.Calls
import android.provider.Settings
import android.view.View
import android.widget.Button
import android.widget.ListView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import java.time.Instant
import tech.extrabox.vibeblocker.R
import tech.extrabox.vibeblocker.VibeBlockerApp
import tech.extrabox.vibeblocker.list.Action
import tech.extrabox.vibeblocker.list.ListEntry
import tech.extrabox.vibeblocker.screening.HistoryCall
import tech.extrabox.vibeblocker.screening.Verdict
import tech.extrabox.vibeblocker.screening.callHistory

/**
 * The main switch, then the phone's calls, newest first, each showing whether it was blocked or
 * silenced. Tapping one blocks, silences or unblocks its number, or copies it. The list and the
 * settings are one tap away at the bottom.
 */
class MainActivity : Activity() {

    private val app: VibeBlockerApp
        get() = VibeBlockerApp.from(this)

    private val roleManager: RoleManager
        get() = getSystemService(RoleManager::class.java)

    private lateinit var screeningSwitch: Switch
    private lateinit var screeningStatus: TextView
    private lateinit var historyNote: TextView
    private lateinit var allowCallLog: Button
    private lateinit var openList: Button
    private lateinit var historyAdapter: TwoLineAdapter<HistoryRow>

    private val callLogObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) {
            loadHistory()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        screeningSwitch = findViewById(R.id.screening_switch)
        screeningStatus = findViewById(R.id.screening_status)
        historyNote = findViewById(R.id.history_note)
        allowCallLog = findViewById(R.id.allow_call_log)
        openList = findViewById(R.id.open_list)

        historyAdapter = TwoLineAdapter(
            context = this,
            firstLine = { row -> callHeadline(this, row.call) },
            secondLine = { row -> callDetails(this, row.call, row.listed?.action) },
        )
        val historyView = findViewById<ListView>(R.id.history)
        historyView.adapter = historyAdapter
        historyView.setOnItemClickListener { _, _, position, _ ->
            offerActions(historyAdapter.getItem(position))
        }
        allowCallLog.setOnClickListener {
            requestPermissions(arrayOf(Manifest.permission.READ_CALL_LOG), REQUEST_CALL_LOG)
        }

        openList.setOnClickListener { startActivity(Intent(this, ListActivity::class.java)) }
        findViewById<Button>(R.id.open_add).setOnClickListener {
            showAddNumberDialog(this) {
                loadHistory()
                loadListCount()
            }
        }
        findViewById<Button>(R.id.open_settings).setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }

        app.blockNotifier.createChannel()
        if (savedInstanceState == null) {
            askForPermissions()
        }
    }

    override fun onResume() {
        super.onResume()
        showScreening()
        loadHistory()
        loadListCount()
        app.screeningLog.onRecorded = { runOnUiThread(::loadHistory) }
        if (app.callLog.isAllowed()) {
            contentResolver.registerContentObserver(Calls.CONTENT_URI, true, callLogObserver)
        }
    }

    override fun onPause() {
        super.onPause()
        app.screeningLog.onRecorded = null
        contentResolver.unregisterContentObserver(callLogObserver)
    }

    // Once Android stops showing its dialog, only its own settings can grant the permission.
    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray,
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        val canAskAgain = shouldShowRequestPermissionRationale(Manifest.permission.READ_CALL_LOG)
        if (requestCode == REQUEST_CALL_LOG && !app.callLog.isAllowed() && !canAskAgain) {
            val appDetails = Uri.fromParts("package", packageName, null)
            startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, appDetails))
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQUEST_ROLE) {
            showScreening()
        }
    }

    // On means two things: the setting is on, and Android has made VibeBlocker the caller ID and
    // spam app in this profile. Turning the switch on asks for the role when it's missing.
    private fun showScreening() {
        val available = roleManager.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING)
        val held = available && roleManager.isRoleHeld(RoleManager.ROLE_CALL_SCREENING)
        screeningSwitch.setOnCheckedChangeListener(null)
        screeningSwitch.isEnabled = available
        screeningSwitch.isChecked = held && app.screeningOn
        screeningSwitch.setOnCheckedChangeListener { _, isChecked -> onSwitchChanged(isChecked) }
        val status = when {
            !available -> R.string.role_unavailable
            !held -> R.string.role_not_held
            !app.screeningOn -> R.string.screening_off
            else -> null
        }
        screeningStatus.visibility = if (status == null) View.GONE else View.VISIBLE
        status?.let(screeningStatus::setText)
    }

    private fun onSwitchChanged(isChecked: Boolean) {
        app.screeningOn = isChecked
        if (isChecked && !roleManager.isRoleHeld(RoleManager.ROLE_CALL_SCREENING)) {
            val intent = roleManager.createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING)
            startActivityForResult(intent, REQUEST_ROLE)
        } else {
            showScreening()
        }
    }

    private fun askForPermissions() {
        val wanted = buildList {
            add(Manifest.permission.READ_CALL_LOG)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        val missing = wanted.filter { checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }
        if (missing.isNotEmpty()) {
            requestPermissions(missing.toTypedArray(), REQUEST_AT_START)
        }
    }

    private fun loadHistory() {
        app.background.execute {
            val rules = app.repository.rules()
            val rows = callHistory(
                calls = app.callLog.calls(),
                screened = app.screeningLog.newestFirst(),
            ).map { call -> HistoryRow(call = call, listed = call.number?.let(rules::match)) }
            runOnUiThread { showHistory(rows) }
        }
    }

    private fun showHistory(rows: List<HistoryRow>) {
        historyAdapter.items = rows
        val note = when {
            !app.callLog.isAllowed() -> R.string.call_log_needed
            rows.isEmpty() -> R.string.history_empty
            else -> null
        }
        historyNote.visibility = if (note == null) View.GONE else View.VISIBLE
        note?.let(historyNote::setText)
        allowCallLog.visibility = if (app.callLog.isAllowed()) View.GONE else View.VISIBLE
    }

    private fun loadListCount() {
        app.background.execute {
            app.repository.sync()
            val count = app.repository.rules().size
            runOnUiThread { openList.text = getString(R.string.open_list, count) }
        }
    }

    private fun offerActions(row: HistoryRow) {
        val number = row.call.number
        if (number == null) {
            Toast.makeText(this, R.string.log_withheld, Toast.LENGTH_SHORT).show()
        } else {
            val actions = actionsFor(row = row, number = number)
            val labels = actions.map { action ->
                when (action) {
                    Action.REJECT -> getString(R.string.block_number)
                    Action.SILENCE -> getString(R.string.silence_number)
                    Action.ALLOW -> getString(R.string.unblock_number)
                }
            } + getString(R.string.copy_number)
            AlertDialog.Builder(this)
                .setTitle(listOfNotNull(row.call.name, number).joinToString(separator = "\n"))
                .setItems(labels.toTypedArray()) { _, which ->
                    when (val action = actions.getOrNull(which)) {
                        null -> copyNumber(this, number)
                        else -> putOnList(number = number, action = action)
                    }
                }
                .show()
        }
    }

    // Short codes and emergency numbers can't go on the list, so they can only be copied.
    private fun actionsFor(row: HistoryRow, number: String): List<Action> {
        val current = row.listed?.action
        val isBlocked = when (current) {
            null -> row.call.verdict != Verdict.LET_THROUGH
            else -> current != Action.ALLOW
        }
        return when {
            !ListEntry.isValidTarget(number) || app.phoneNumbers.isEmergency(number) -> emptyList()
            isBlocked -> listOf(Action.ALLOW, Action.REJECT, Action.SILENCE) - setOfNotNull(current)
            else -> listOf(Action.REJECT, Action.SILENCE)
        }
    }

    private fun putOnList(number: String, action: Action) {
        app.background.execute {
            val known = app.repository.rules().exact(number)?.description.orEmpty()
            val entry = ListEntry(
                date = Instant.now(),
                action = action,
                target = number,
                reporter = ListEntry.REPORTER_ME,
                description = known.ifEmpty { getString(R.string.from_history_description) },
            )
            app.repository.add(listOf(entry))
            runOnUiThread {
                loadHistory()
                loadListCount()
            }
        }
        val message = getString(R.string.added, number, actionLabel(this, action))
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    /** A call, with the list line that decides its number now, if there is one. */
    private data class HistoryRow(val call: HistoryCall, val listed: ListEntry?)

    companion object {
        private const val REQUEST_ROLE = 1
        private const val REQUEST_AT_START = 2
        private const val REQUEST_CALL_LOG = 3
    }
}
