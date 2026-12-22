package tech.extrabox.vibeblocker.ui

import android.Manifest
import android.content.Intent
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Switch
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import tech.extrabox.vibeblocker.R
import tech.extrabox.vibeblocker.list.SyncStatus

/** What changes rarely: unknown callers, notifications, and the folder the list file is kept in. */
@Composable
internal fun SettingsScreen(model: AppViewModel) {
    val context = LocalContext.current
    val contacts = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { isAllowed ->
        model.turnSilencingUnknown(isAllowed)
        if (!isAllowed) {
            Toast.makeText(context, R.string.contacts_needed, Toast.LENGTH_LONG).show()
        }
    }
    val folderPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree(),
    ) { it?.let(model::useFolder) }
    val onSilence = { isOn: Boolean ->
        when {
            isOn && !model.canReadContacts() -> {
                contacts.launch(Manifest.permission.READ_CONTACTS)
            }
            else -> model.turnSilencingUnknown(isOn)
        }
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(screenPadding()),
    ) {
        ScreenTitle(stringResource(R.string.settings_title))
        SectionTitle(stringResource(R.string.section_unknown))
        Card {
            ListRow(
                stringResource(R.string.silence_unknown),
                detail = stringResource(R.string.silence_unknown_summary),
                onClick = { onSilence(!model.isSilencingUnknown) },
            ) { Switch(model.isSilencingUnknown, onSilence) }
        }
        SectionTitle(stringResource(R.string.section_notifications))
        Card {
            val status = when {
                model.isNotifying -> R.string.notifications_on
                else -> R.string.notifications_off
            }
            ListRow(
                stringResource(R.string.notification_settings),
                detail = stringResource(status),
                onClick = {
                    val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                    context.startActivity(intent)
                },
            )
        }
        SectionTitle(stringResource(R.string.section_list_file))
        Card {
            val hasFolder = model.folder?.let { it.status != SyncStatus.NO_FOLDER } == true
            ListRow(
                stringResource(if (hasFolder) R.string.change_folder else R.string.pick_folder),
                detail = model.folder?.let { folderStatus(it) },
                onClick = { folderPicker.launch(null) },
            )
        }
    }
}

@Composable
private fun folderStatus(folder: FolderState): String {
    val name = folder.name ?: stringResource(R.string.folder_unnamed)
    return when (folder.status) {
        SyncStatus.NO_FOLDER -> stringResource(R.string.folder_none)
        SyncStatus.SYNCED -> stringResource(R.string.folder_synced, name)
        SyncStatus.FOLDER_UNAVAILABLE -> stringResource(R.string.folder_unavailable, name)
    }
}
