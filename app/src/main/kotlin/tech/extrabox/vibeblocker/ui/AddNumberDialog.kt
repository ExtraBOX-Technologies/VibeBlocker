package tech.extrabox.vibeblocker.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import tech.extrabox.vibeblocker.R
import tech.extrabox.vibeblocker.list.Action

/** The "Add a number" form. It stays open until what was typed can go on the list. */
@Composable
internal fun AddNumberDialog(model: AppViewModel, onClose: () -> Unit) {
    val context = LocalContext.current
    var number by rememberSaveable { mutableStateOf("") }
    var action by rememberSaveable { mutableStateOf(Action.REJECT) }
    var description by rememberSaveable { mutableStateOf("") }
    var error by rememberSaveable { mutableStateOf<Int?>(null) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }

    val onAdd = {
        when (val typed = model.checkTyped(number)) {
            is TypedNumber.Refused -> error = typed.message
            is TypedNumber.Target -> {
                model.addTyped(typed.target, action, description.trim())
                onClose()
            }
        }
    }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(R.string.add_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TextField(
                    number,
                    {
                        number = it
                        error = null
                    },
                    Modifier.fillMaxWidth().focusRequester(focus),
                    singleLine = true,
                    isError = error != null,
                    placeholder = { Text(stringResource(R.string.add_number_hint)) },
                    supportingText = error?.let { { Text(stringResource(it)) } },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Phone,
                        imeAction = ImeAction.Next,
                    ),
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (option in Action.entries) {
                        FilterChip(
                            selected = option == action,
                            onClick = { action = option },
                            label = { Text(actionLabel(context, option)) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                        )
                    }
                }
                TextField(
                    description,
                    { description = it },
                    Modifier.fillMaxWidth(),
                    placeholder = { Text(stringResource(R.string.add_description_hint)) },
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        imeAction = ImeAction.Done,
                    ),
                )
            }
        },
        confirmButton = { TextButton(onAdd) { Text(stringResource(R.string.add_button)) } },
        dismissButton = {
            TextButton(onClose) { Text(stringResource(android.R.string.cancel)) }
        },
    )
}
