package tech.extrabox.vibeblocker.ui

import android.Manifest
import android.app.Application
import android.app.role.RoleManager
import android.content.Intent
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.CallLog.Calls
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import java.time.Instant
import tech.extrabox.vibeblocker.R
import tech.extrabox.vibeblocker.VibeBlockerApp
import tech.extrabox.vibeblocker.list.Action
import tech.extrabox.vibeblocker.list.ImportResult
import tech.extrabox.vibeblocker.list.ListEntry
import tech.extrabox.vibeblocker.list.SyncStatus
import tech.extrabox.vibeblocker.list.importNumbers
import tech.extrabox.vibeblocker.screening.HistoryCall
import tech.extrabox.vibeblocker.screening.Verdict
import tech.extrabox.vibeblocker.screening.callHistory

internal enum class Tab {
    CALLS,
    LIST,
    SETTINGS,
}

/** A call, with the list line that decides its number now, if there is one. */
internal data class HistoryRow(val call: HistoryCall, val listed: ListEntry?)

/** Where the list file is kept, for the settings. */
internal data class FolderState(val status: SyncStatus, val name: String?)

/**
 * What the screens show, and what they can change. Files are read and written on the app's one
 * background thread; the state below may be set from there.
 */
internal class AppViewModel(application: Application) : AndroidViewModel(application) {

    private val app = VibeBlockerApp.from(application)
    private val roleManager = application.getSystemService(RoleManager::class.java)

    var tab by mutableStateOf(Tab.CALLS)

    /** Null until first read. */
    var history by mutableStateOf<List<HistoryRow>?>(null)
        private set
    var entries by mutableStateOf<List<ListEntry>?>(null)
        private set
    var folder by mutableStateOf<FolderState?>(null)
        private set
    var importResult by mutableStateOf<ImportResult?>(null)

    var isRoleAvailable by mutableStateOf(true)
        private set
    var isRoleHeld by mutableStateOf(true)
        private set
    var isScreeningOn by mutableStateOf(app.screeningOn)
        private set
    var isCallLogAllowed by mutableStateOf(app.callLog.isAllowed())
        private set
    var isSilencingUnknown by mutableStateOf(false)
        private set
    var isNotifying by mutableStateOf(true)
        private set

    private val callLogObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) {
            loadCalls()
        }
    }

    /** Reads everything afresh, since roles, permissions and calls change while we're away. */
    fun onResume() {
        refreshSwitches()
        loadCalls()
        syncList()
        app.screeningLog.onRecorded = ::loadCalls
        if (isCallLogAllowed) {
            app.contentResolver.registerContentObserver(Calls.CONTENT_URI, true, callLogObserver)
        }
    }

    fun onPause() {
        app.screeningLog.onRecorded = null
        app.contentResolver.unregisterContentObserver(callLogObserver)
    }

    fun refreshSwitches() {
        isRoleAvailable = roleManager.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING)
        isRoleHeld = isRoleAvailable && roleManager.isRoleHeld(RoleManager.ROLE_CALL_SCREENING)
        isScreeningOn = app.screeningOn
        isCallLogAllowed = app.callLog.isAllowed()
        isSilencingUnknown = app.silenceUnknownCallers && canReadContacts()
        isNotifying = app.blockNotifier.isShowing()
    }

    fun turnScreening(isOn: Boolean) {
        app.screeningOn = isOn
        refreshSwitches()
    }

    fun roleRequest(): Intent {
        return roleManager.createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING)
    }

    fun canReadContacts(): Boolean {
        val permission = app.checkSelfPermission(Manifest.permission.READ_CONTACTS)
        return permission == PackageManager.PERMISSION_GRANTED
    }

    fun turnSilencingUnknown(isOn: Boolean) {
        app.silenceUnknownCallers = isOn
        refreshSwitches()
    }

    private fun loadCalls() {
        app.background.execute {
            val rules = app.repository.rules()
            history = callHistory(
                calls = app.callLog.calls(),
                screened = app.screeningLog.newestFirst(),
            ).map { call -> HistoryRow(call = call, listed = call.number?.let(rules::match)) }
            entries = rules.latest()
        }
    }

    private fun syncList() {
        app.background.execute {
            val status = app.repository.sync()
            val name = app.folderStore()?.let { runCatching { it.folderName() }.getOrNull() }
            folder = FolderState(status = status, name = name)
            entries = app.repository.rules().latest()
        }
    }

    // Short codes and emergency numbers can't go on the list, so they can only be copied.
    fun actionsFor(row: HistoryRow): List<Action> {
        val number = row.call.number.orEmpty()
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

    /** Puts a number from the call history on the list, keeping any description it had there. */
    fun putFromHistory(number: String, action: Action) {
        app.background.execute {
            val known = app.repository.rules().exact(number)?.description.orEmpty()
            add(
                target = number,
                action = action,
                description = known.ifEmpty { app.getString(R.string.from_history_description) },
            )
        }
        val label = actionLabel(app, action)
        toast(app.getString(R.string.added, number, label), Toast.LENGTH_SHORT)
    }

    fun change(entry: ListEntry, action: Action) {
        app.background.execute {
            add(target = entry.target, action = action, description = entry.description)
        }
    }

    fun addTyped(target: String, action: Action, description: String) {
        app.background.execute {
            add(target = target, action = action, description = description)
        }
        val label = actionLabel(app, action)
        toast(app.getString(R.string.added, target, label), Toast.LENGTH_SHORT)
    }

    private fun add(target: String, action: Action, description: String) {
        val entry = ListEntry(
            date = Instant.now(),
            action = action,
            target = target,
            reporter = ListEntry.REPORTER_ME,
            description = description,
        )
        app.repository.add(listOf(entry))
        loadCalls()
    }

    fun importFrom(uri: Uri) {
        app.background.execute {
            val lines = runCatching {
                app.contentResolver.openInputStream(uri)?.use { stream ->
                    stream.readBytes().toString(Charsets.UTF_8).lines()
                }
            }.getOrNull()
            val result = lines?.let {
                importNumbers(
                    lines = it,
                    rules = app.repository.rules(),
                    now = Instant.now(),
                    description = app.getString(R.string.import_description),
                    normalize = app.phoneNumbers::normalizeTyped,
                    isEmergency = app.phoneNumbers::isEmergency,
                )
            }
            if (result == null) {
                toast(app.getString(R.string.file_failed), Toast.LENGTH_LONG)
            } else {
                app.repository.add(result.entries)
                importResult = result
                loadCalls()
            }
        }
    }

    fun exportTo(uri: Uri) {
        app.background.execute {
            val written = runCatching {
                val stream = requireNotNull(app.contentResolver.openOutputStream(uri, "wt")) {
                    "No stream for $uri"
                }
                stream.use { it.write(app.repository.exportText().toByteArray(Charsets.UTF_8)) }
            }.isSuccess
            val message = if (written) R.string.exported else R.string.file_failed
            toast(app.getString(message), Toast.LENGTH_SHORT)
        }
    }

    fun useFolder(treeUri: Uri) {
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        val resolver = app.contentResolver
        resolver.takePersistableUriPermission(treeUri, flags)
        app.folderUri
            ?.takeIf { it != treeUri }
            ?.let { old -> runCatching { resolver.releasePersistableUriPermission(old, flags) } }
        app.folderUri = treeUri
        syncList()
        loadCalls()
    }

    /** The list target for what was typed, or the message that says why it can't be one. */
    fun checkTyped(input: String): TypedNumber {
        val compact = input.filterNot { it.isWhitespace() || it == '-' || it == '(' || it == ')' }
        val isRange = compact.endsWith(ListEntry.RANGE_MARK)
        val target = when {
            isRange -> app.phoneNumbers.rangeTyped(compact)
            else -> app.phoneNumbers.normalizeTyped(compact)
        }
        return when {
            compact.isEmpty() -> TypedNumber.Refused(R.string.error_empty)
            app.phoneNumbers.isEmergency(compact) -> TypedNumber.Refused(R.string.error_emergency)
            target != null -> TypedNumber.Target(target)
            isRange -> TypedNumber.Refused(R.string.error_range)
            else -> TypedNumber.Refused(R.string.error_not_number)
        }
    }

    private fun toast(message: String, length: Int) {
        app.mainExecutor.execute { Toast.makeText(app, message, length).show() }
    }
}

internal sealed interface TypedNumber {
    data class Target(val target: String) : TypedNumber
    data class Refused(val message: Int) : TypedNumber
}
