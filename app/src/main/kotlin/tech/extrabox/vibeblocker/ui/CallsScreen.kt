package tech.extrabox.vibeblocker.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.text.format.DateFormat
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CallMade
import androidx.compose.material.icons.automirrored.rounded.CallMissed
import androidx.compose.material.icons.automirrored.rounded.CallReceived
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import tech.extrabox.vibeblocker.R
import tech.extrabox.vibeblocker.list.Action
import tech.extrabox.vibeblocker.screening.CallKind
import tech.extrabox.vibeblocker.screening.HistoryCall
import tech.extrabox.vibeblocker.screening.Verdict

/**
 * The main switch, then the phone's calls by day, newest first, each showing whether it was blocked
 * or silenced. Tapping one blocks, silences or unblocks its number, or copies it.
 */
@Composable
internal fun CallsScreen(model: AppViewModel, onAdd: () -> Unit) {
    val context = LocalContext.current
    val history = model.history
    val days = remember(history) { history.orEmpty().groupBy { dayOf(it.call) } }
    var chosen by remember { mutableStateOf<HistoryRow?>(null) }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = screenPadding()) {
        item("title") { ScreenTitle(stringResource(R.string.history_title), onAdd) }
        item("switch") { BlockingCard(model) }
        if (!model.isCallLogAllowed) {
            item("allow") { AllowCallLog() }
        } else if (history?.isEmpty() == true) {
            item("empty") {
                EmptyState(
                    icon = Icons.Rounded.Call,
                    title = stringResource(R.string.history_empty),
                    text = stringResource(R.string.history_empty_detail),
                )
            }
        }
        for ((day, rows) in days) {
            item(day.toString()) { SectionTitle(dayTitle(context, day)) }
            itemsIndexed(rows) { index, row ->
                CardSlice(isFirst = index == 0, isLast = index == rows.lastIndex) {
                    CallRow(row, onClick = { chosen = row }.takeIf { row.call.number != null })
                }
            }
        }
    }
    chosen?.let { row -> CallSheet(model, row, onClose = { chosen = null }) }
}

@Composable
private fun BlockingCard(model: AppViewModel) {
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { model.refreshSwitches() }
    val isOn = model.isRoleHeld && model.isScreeningOn
    // On means two things: the setting is on, and Android has made VibeBlocker the caller ID and
    // spam app in this profile. Turning the switch on asks for the role when it's missing.
    val onChange = { turnOn: Boolean ->
        model.turnScreening(turnOn)
        if (turnOn && !model.isRoleHeld) {
            launcher.launch(model.roleRequest())
        }
    }
    val status = when {
        !model.isRoleAvailable -> R.string.role_unavailable
        !model.isRoleHeld -> R.string.role_not_held
        !model.isScreeningOn -> R.string.screening_off
        else -> null
    }
    val colors = MaterialTheme.colorScheme
    Card(Modifier.padding(top = 14.dp)) {
        Row(
            Modifier
                .toggleable(
                    value = isOn,
                    enabled = model.isRoleAvailable,
                    role = Role.Switch,
                    onValueChange = onChange,
                )
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painterResource(R.drawable.ic_notification),
                contentDescription = null,
                modifier = Modifier.size(40.dp),
                tint = if (isOn) colors.primary else colors.primary.copy(alpha = 0.35f),
            )
            Column(Modifier.padding(horizontal = 14.dp).weight(1f)) {
                Text(
                    stringResource(R.string.screening_switch),
                    style = MaterialTheme.typography.titleLarge,
                )
                if (status != null) {
                    Detail(stringResource(status))
                }
            }
            Switch(isOn, onCheckedChange = null, enabled = model.isRoleAvailable)
        }
    }
}

@Composable
private fun AllowCallLog() {
    val activity = LocalActivity.current
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { isAllowed ->
        val canAskAgain = activity
            ?.shouldShowRequestPermissionRationale(Manifest.permission.READ_CALL_LOG) == true
        // Once Android stops showing its dialog, only its own settings can grant the permission.
        if (!isAllowed && !canAskAgain) {
            activity?.startActivity(appDetails(activity))
        }
    }
    Card(Modifier.padding(top = 14.dp)) {
        Column(Modifier.padding(18.dp)) {
            Detail(stringResource(R.string.call_log_needed))
            Button(
                { launcher.launch(Manifest.permission.READ_CALL_LOG) },
                Modifier.padding(top = 10.dp),
            ) { Text(stringResource(R.string.allow_call_log)) }
        }
    }
}

private fun appDetails(context: Context): Intent {
    val app = Uri.fromParts("package", context.packageName, null)
    return Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, app)
}

@Composable
private fun CallRow(row: HistoryRow, onClick: (() -> Unit)?) {
    val context = LocalContext.current
    val isBlocked = row.call.verdict == Verdict.REJECT
    val colors = MaterialTheme.colorScheme
    ListRow(
        title = callerName(context, row.call),
        icon = callIcon(row.call),
        iconTint = if (isBlocked) colors.error else colors.primary,
        detail = callDetails(context, row.call, row.listed?.action),
        onClick = onClick,
    )
}

private fun callIcon(call: HistoryCall): ImageVector {
    return when (call.verdict) {
        Verdict.REJECT -> Icons.Rounded.Block
        Verdict.SILENCE -> Icons.AutoMirrored.Rounded.VolumeOff
        Verdict.LET_THROUGH -> when (call.kind) {
            CallKind.ANSWERED -> Icons.AutoMirrored.Rounded.CallReceived
            CallKind.MISSED -> Icons.AutoMirrored.Rounded.CallMissed
            CallKind.DECLINED -> Icons.Rounded.CallEnd
            CallKind.BLOCKED -> Icons.Rounded.Block
            CallKind.OUTGOING -> Icons.AutoMirrored.Rounded.CallMade
        }
    }
}

internal fun actionIcon(action: Action): ImageVector {
    return when (action) {
        Action.REJECT -> Icons.Rounded.Block
        Action.SILENCE -> Icons.AutoMirrored.Rounded.VolumeOff
        Action.ALLOW -> Icons.Rounded.CheckCircle
    }
}

@Composable
private fun CallSheet(model: AppViewModel, row: HistoryRow, onClose: () -> Unit) {
    val context = LocalContext.current
    val number = row.call.number.orEmpty()
    ActionSheet(
        title = callerName(context, row.call),
        detail = callDetails(context, row.call, row.listed?.action),
        onClose = onClose,
    ) {
        for (action in model.actionsFor(row)) {
            val label = when (action) {
                Action.REJECT -> R.string.block_number
                Action.SILENCE -> R.string.silence_number
                Action.ALLOW -> R.string.unblock_number
            }
            ListRow(stringResource(label), icon = actionIcon(action), onClick = {
                onClose()
                model.putFromHistory(number, action)
            })
        }
        ListRow(
            stringResource(R.string.copy_number),
            icon = Icons.Rounded.ContentCopy,
            onClick = {
                onClose()
                copyNumber(context, number)
            },
        )
    }
}

private fun dayOf(call: HistoryCall): LocalDate {
    return call.time.atZone(ZoneId.systemDefault()).toLocalDate()
}

private fun dayTitle(context: Context, day: LocalDate): String {
    val today = LocalDate.now()
    val locale = Locale.getDefault()
    val fields = if (day.year == today.year) "EEEEdMMMM" else "dMMMMyyyy"
    return when (day) {
        today -> context.getString(R.string.today)
        today.minusDays(1) -> context.getString(R.string.yesterday)
        else -> DateTimeFormatter
            .ofPattern(DateFormat.getBestDateTimePattern(locale, fields), locale)
            .format(day)
    }
}
