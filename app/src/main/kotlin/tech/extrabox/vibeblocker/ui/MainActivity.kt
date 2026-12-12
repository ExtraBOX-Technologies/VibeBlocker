package tech.extrabox.vibeblocker.ui

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.app.role.RoleManager
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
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
import tech.extrabox.vibeblocker.screening.LogEntry

/**
 * The main switch, then what screening rejected or silenced, newest first, so a wrong block is easy
 * to spot and undo. The list and the settings are one tap away at the bottom.
 */
class MainActivity : Activity() {

    private val app: VibeBlockerApp
        get() = VibeBlockerApp.from(this)

    private val roleManager: RoleManager
        get() = getSystemService(RoleManager::class.java)

    private lateinit var screeningSwitch: Switch
    private lateinit var screeningStatus: TextView
    private lateinit var logEmpty: TextView
    private lateinit var openList: Button
    private lateinit var logAdapter: TwoLineAdapter<LogEntry>

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        screeningSwitch = findViewById(R.id.screening_switch)
        screeningStatus = findViewById(R.id.screening_status)
        logEmpty = findViewById(R.id.log_empty)
        openList = findViewById(R.id.open_list)

        logAdapter = TwoLineAdapter(
            context = this,
            firstLine = { entry -> logHeadline(this, entry) },
            secondLine = { entry ->
                listOf(formatTime(entry.time), logReason(this, entry))
                    .filter { it.isNotEmpty() }
                    .joinToString(separator = " · ")
            },
        )
        val logView = findViewById<ListView>(R.id.log)
        logView.adapter = logAdapter
        logView.setOnItemClickListener { _, _, position, _ ->
            offerActions(logAdapter.getItem(position))
        }

        openList.setOnClickListener { startActivity(Intent(this, ListActivity::class.java)) }
        findViewById<Button>(R.id.open_add).setOnClickListener {
            showAddNumberDialog(this) { loadListCount() }
        }
        findViewById<Button>(R.id.open_settings).setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }

        app.blockNotifier.createChannel()
        if (savedInstanceState == null) {
            askForNotifications()
        }
    }

    override fun onResume() {
        super.onResume()
        showScreening()
        loadLog()
        loadListCount()
        app.screeningLog.onRecorded = { runOnUiThread(::loadLog) }
    }

    override fun onPause() {
        super.onPause()
        app.screeningLog.onRecorded = null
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

    private fun askForNotifications() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val permission = Manifest.permission.POST_NOTIFICATIONS
            if (checkSelfPermission(permission) != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(arrayOf(permission), REQUEST_NOTIFICATIONS)
            }
        }
    }

    private fun loadLog() {
        app.background.execute {
            val entries = app.screeningLog.newestFirst()
            runOnUiThread {
                logAdapter.items = entries
                logEmpty.visibility = if (entries.isEmpty()) View.VISIBLE else View.GONE
            }
        }
    }

    private fun loadListCount() {
        app.background.execute {
            app.repository.sync()
            val count = app.repository.rules().size
            runOnUiThread { openList.text = getString(R.string.open_list, count) }
        }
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
        app.background.execute {
            app.repository.add(listOf(entry))
            runOnUiThread(::loadListCount)
        }
        val message = getString(R.string.added, number, actionLabel(this, Action.ALLOW))
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    companion object {
        private const val REQUEST_ROLE = 1
        private const val REQUEST_NOTIFICATIONS = 2
    }
}
