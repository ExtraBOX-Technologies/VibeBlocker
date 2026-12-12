package tech.extrabox.vibeblocker.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.TextView
import android.widget.Toast
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import tech.extrabox.vibeblocker.R
import tech.extrabox.vibeblocker.list.Action

internal fun copyNumber(context: Context, number: String) {
    val clipboard = context.getSystemService(ClipboardManager::class.java)
    clipboard.setPrimaryClip(ClipData.newPlainText(number, number))
    Toast.makeText(context, R.string.copied, Toast.LENGTH_SHORT).show()
}

internal fun formatTime(instant: Instant): String {
    return DateTimeFormatter
        .ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
        .withZone(ZoneId.systemDefault())
        .format(instant)
}

internal fun actionLabel(context: Context, action: Action): String {
    val label = when (action) {
        Action.REJECT -> R.string.action_reject
        Action.SILENCE -> R.string.action_silence
        Action.ALLOW -> R.string.action_allow
    }
    return context.getString(label)
}

/** A plain two-line list, using the platform's own row layout. */
internal class TwoLineAdapter<T>(
    private val context: Context,
    private val firstLine: (T) -> String,
    private val secondLine: (T) -> String,
) : BaseAdapter() {

    var items: List<T> = emptyList()
        set(value) {
            field = value
            notifyDataSetChanged()
        }

    override fun getCount(): Int {
        return items.size
    }

    override fun getItem(position: Int): T {
        return items[position]
    }

    override fun getItemId(position: Int): Long {
        return position.toLong()
    }

    override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
        val view = convertView ?: LayoutInflater
            .from(context)
            .inflate(android.R.layout.simple_list_item_2, parent, false)
        val item = items[position]
        view.findViewById<TextView>(android.R.id.text1).text = firstLine(item)
        view.findViewById<TextView>(android.R.id.text2).text = secondLine(item)
        return view
    }
}
