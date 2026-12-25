package tech.extrabox.vibeblocker.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import tech.extrabox.vibeblocker.R
import tech.extrabox.vibeblocker.list.Action

/** Keeps Cancel visible even when the number and its actions need to scroll. */
@Composable
internal fun NumberActionDialog(
    number: String,
    title: String,
    detail: String,
    actions: List<Action>,
    labelFor: @Composable (Action) -> String,
    onAction: (Action) -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onClose,
        textContentColor = MaterialTheme.colorScheme.onSurface,
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(title, style = MaterialTheme.typography.titleLarge)
                Detail(detail, Modifier.padding(bottom = 10.dp))
                for (action in actions) {
                    ListRow(labelFor(action), icon = actionIcon(action), onClick = {
                        onClose()
                        onAction(action)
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
        },
        confirmButton = {
            TextButton(onClose) { Text(stringResource(android.R.string.cancel)) }
        },
    )
}
