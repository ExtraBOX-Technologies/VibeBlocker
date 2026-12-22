package tech.extrabox.vibeblocker.ui

import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.util.Locale
import tech.extrabox.vibeblocker.R
import tech.extrabox.vibeblocker.list.Action
import tech.extrabox.vibeblocker.list.ImportResult
import tech.extrabox.vibeblocker.list.ListEntry

/**
 * Every number and range as it stands now, newest first, each changeable with a tap. Numbers are
 * added, imported and exported from here.
 */
@Composable
internal fun ListScreen(model: AppViewModel, onAdd: () -> Unit) {
    val context = LocalContext.current
    val entries = model.entries
    var query by rememberSaveable { mutableStateOf("") }
    val shown = remember(entries, query) { entries.orEmpty().filter { matches(it, query) } }
    var chosen by remember { mutableStateOf<ListEntry?>(null) }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = screenPadding()) {
        item("title") {
            ScreenTitle(stringResource(R.string.list_title), onAdd)
            val count = entries?.size ?: 0
            Detail(pluralStringResource(R.plurals.list_count, count, count))
        }
        item("files") { FileButtons(model) }
        if (entries?.isEmpty() == true) {
            item("empty") {
                EmptyState(
                    icon = Icons.AutoMirrored.Rounded.FormatListBulleted,
                    title = stringResource(R.string.list_empty),
                    text = stringResource(R.string.list_empty_detail),
                )
            }
        } else {
            item("search") { SearchField(query, onQuery = { query = it }) }
            if (entries != null && shown.isEmpty()) {
                item("nothing") {
                    EmptyState(
                        icon = Icons.Rounded.Search,
                        title = stringResource(R.string.list_nothing_found),
                        text = stringResource(R.string.list_nothing_found_detail),
                    )
                }
            }
        }
        itemsIndexed(shown, key = { _, entry -> entry.target }) { index, entry ->
            CardSlice(isFirst = index == 0, isLast = index == shown.lastIndex) {
                val isRejected = entry.action == Action.REJECT
                val colors = MaterialTheme.colorScheme
                ListRow(
                    title = entry.target,
                    icon = actionIcon(entry.action),
                    iconTint = if (isRejected) colors.error else colors.primary,
                    detail = entryDetails(context, entry, formatDay(entry.date)),
                    onClick = { chosen = entry },
                )
            }
        }
    }
    chosen?.let { entry -> EntrySheet(model, entry, onClose = { chosen = null }) }
    model.importResult?.let { result ->
        ImportDialog(result, onClose = { model.importResult = null })
    }
}

private fun matches(entry: ListEntry, query: String): Boolean {
    val text = query.trim().lowercase(Locale.getDefault())
    val digits = text.filter { it.isDigit() }
    return text.isEmpty() ||
        (digits.isNotEmpty() && digits in entry.target) ||
        text in entry.description.lowercase(Locale.getDefault())
}

private fun entryDetails(context: Context, entry: ListEntry, date: String): String {
    return listOf(actionLabel(context, entry.action), entry.description, date)
        .filter { it.isNotEmpty() }
        .joinToString(separator = " · ")
}

@Composable
private fun FileButtons(model: AppViewModel) {
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) {
        it?.let(model::importFrom)
    }
    val saver = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain"),
    ) { it?.let(model::exportTo) }
    val fileName = stringResource(R.string.export_file_name, LocalDate.now().toString())
    Row(
        Modifier.padding(top = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        FileButton(Icons.Rounded.FileDownload, R.string.import_button) {
            picker.launch(arrayOf("text/*"))
        }
        FileButton(Icons.Rounded.FileUpload, R.string.export_button) { saver.launch(fileName) }
    }
}

@Composable
private fun FileButton(icon: ImageVector, label: Int, onClick: () -> Unit) {
    FilledTonalButton(onClick) {
        Icon(icon, null, Modifier.size(18.dp))
        Text(stringResource(label), Modifier.padding(start = 8.dp))
    }
}

@Composable
private fun SearchField(query: String, onQuery: (String) -> Unit) {
    val focusManager = LocalFocusManager.current
    val container = MaterialTheme.colorScheme.surfaceContainerHigh
    TextField(
        query,
        onQuery,
        Modifier.fillMaxWidth().padding(vertical = 14.dp),
        placeholder = { Text(stringResource(R.string.list_filter_hint)) },
        leadingIcon = { Icon(Icons.Rounded.Search, null) },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton({ onQuery("") }) {
                    Icon(Icons.Rounded.Clear, stringResource(R.string.clear))
                }
            }
        },
        singleLine = true,
        shape = CircleShape,
        colors = TextFieldDefaults.colors(
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            focusedContainerColor = container,
            unfocusedContainerColor = container,
        ),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions { focusManager.clearFocus() },
    )
}

@Composable
private fun EntrySheet(model: AppViewModel, entry: ListEntry, onClose: () -> Unit) {
    val context = LocalContext.current
    ActionSheet(
        title = entry.target,
        detail = entryDetails(context, entry, formatTime(entry.date)),
        onClose = onClose,
    ) {
        for (action in Action.entries.filter { it != entry.action }) {
            ListRow(
                stringResource(R.string.change_to, actionLabel(context, action)),
                icon = actionIcon(action),
                onClick = {
                    onClose()
                    model.change(entry, action)
                },
            )
        }
        ListRow(
            stringResource(R.string.copy_number),
            icon = Icons.Rounded.ContentCopy,
            onClick = {
                onClose()
                copyNumber(context, entry.target)
            },
        )
    }
}

@Composable
private fun ImportDialog(result: ImportResult, onClose: () -> Unit) {
    val summary = stringResource(
        R.string.import_summary,
        result.entries.size,
        result.alreadyListed,
        result.notNumbers.size,
        result.emergencyNumbers.size,
    )
    val examples = (result.notNumbers + result.emergencyNumbers).take(MAX_EXAMPLES)
    val unread = when {
        examples.isEmpty() -> ""
        else -> stringResource(R.string.import_examples, examples.joinToString(separator = "\n"))
    }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(R.string.import_title)) },
        text = { Text(summary + unread) },
        confirmButton = { TextButton(onClose) { Text(stringResource(android.R.string.ok)) } },
    )
}

private const val MAX_EXAMPLES = 5
