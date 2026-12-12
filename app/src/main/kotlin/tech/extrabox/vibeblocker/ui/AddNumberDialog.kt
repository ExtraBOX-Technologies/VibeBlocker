package tech.extrabox.vibeblocker.ui

import android.app.Activity
import android.app.AlertDialog
import android.view.View
import android.view.WindowManager
import android.widget.EditText
import android.widget.RadioGroup
import android.widget.Toast
import java.time.Instant
import tech.extrabox.vibeblocker.R
import tech.extrabox.vibeblocker.VibeBlockerApp
import tech.extrabox.vibeblocker.list.Action
import tech.extrabox.vibeblocker.list.ListEntry

/**
 * The "Add a number" form, from the main screen or the list. It stays open until what was typed
 * can go on the list, and calls [onAdded] once it has.
 */
internal fun showAddNumberDialog(activity: Activity, onAdded: () -> Unit) {
    val app = VibeBlockerApp.from(activity)
    val form = View.inflate(activity, R.layout.dialog_add_number, null)
    val numberField = form.findViewById<EditText>(R.id.add_number)
    val actionGroup = form.findViewById<RadioGroup>(R.id.add_action)
    val descriptionField = form.findViewById<EditText>(R.id.add_description)
    val dialog = AlertDialog.Builder(activity)
        .setTitle(R.string.add_title)
        .setView(form)
        .setPositiveButton(R.string.add_button, null)
        .setNegativeButton(android.R.string.cancel, null)
        .create()
    dialog.setOnShowListener {
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val target = targetFrom(app = app, field = numberField)
            if (target != null) {
                val entry = ListEntry(
                    date = Instant.now(),
                    action = actionFrom(actionGroup),
                    target = target,
                    reporter = ListEntry.REPORTER_ME,
                    description = descriptionField.text.toString().trim(),
                )
                dialog.dismiss()
                app.background.execute {
                    app.repository.add(listOf(entry))
                    activity.runOnUiThread {
                        val action = actionLabel(app, entry.action)
                        val message = app.getString(R.string.added, target, action)
                        Toast.makeText(app, message, Toast.LENGTH_SHORT).show()
                        onAdded()
                    }
                }
            }
        }
    }
    dialog.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE)
    dialog.show()
    numberField.requestFocus()
}

/** The list target for what was typed in [field], or null after showing there why it can't be. */
private fun targetFrom(app: VibeBlockerApp, field: EditText): String? {
    val input = field.text.toString().trim()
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
    field.error = error?.let(app::getString)
    return target.takeIf { error == null }
}

private fun actionFrom(group: RadioGroup): Action {
    return when (group.checkedRadioButtonId) {
        R.id.add_silence -> Action.SILENCE
        R.id.add_allow -> Action.ALLOW
        else -> Action.REJECT
    }
}
