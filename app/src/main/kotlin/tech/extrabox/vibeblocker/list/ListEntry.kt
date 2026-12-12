package tech.extrabox.vibeblocker.list

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeParseException
import java.time.temporal.ChronoUnit

internal enum class Action(val token: String) {
    REJECT(token = "reject"),
    SILENCE(token = "silence"),
    ALLOW(token = "allow"),
    ;

    companion object {
        fun fromToken(token: String): Action? {
            return entries.firstOrNull { it.token == token }
        }
    }
}

/**
 * One line of the list: on [date], [reporter] said calls from [target] should get [action].
 *
 * [target] is a number in `+27…` form, or a range: a `+` prefix ending in `*`.
 */
internal data class ListEntry(
    val date: Instant,
    val action: Action,
    val target: String,
    val reporter: String,
    val description: String,
) {
    val isRange: Boolean
        get() = target.endsWith(RANGE_MARK)

    fun toLine(): String {
        val fields = listOf(
            date.truncatedTo(ChronoUnit.SECONDS).toString(),
            action.token,
            target,
            singleLine(reporter),
            singleLine(description),
        )
        return fields.joinToString(separator = FIELD_SEPARATOR)
    }

    companion object {
        const val RANGE_MARK = "*"
        const val REPORTER_ME = "me"
        private const val FIELD_SEPARATOR = "\t"
        private const val MIN_FIELDS = 3
        private const val MAX_FIELDS = 5
        private const val REPORTER_FIELD = 3
        private const val DESCRIPTION_FIELD = 4
        private val TARGET_PATTERN = Regex("""\+[0-9]{2,15}\*?""")
        private val LINE_BREAKS_AND_TABS = Regex("""[\t\r\n]+""")

        fun isValidTarget(target: String): Boolean {
            return TARGET_PATTERN.matches(target)
        }

        /** Returns null for blank lines, `#` comments and lines this version cannot read. */
        fun parse(line: String): ListEntry? {
            val fields = line
                .removePrefix(BYTE_ORDER_MARK)
                .trimEnd('\r')
                .split(FIELD_SEPARATOR, limit = MAX_FIELDS)
            val date = fields.firstOrNull()?.let(::parseDate)
            val action = fields.getOrNull(1)?.let(Action::fromToken)
            val target = fields.getOrNull(2)?.takeIf(::isValidTarget)
            return when {
                fields.size < MIN_FIELDS || date == null || action == null || target == null -> null
                else -> ListEntry(
                    date = date,
                    action = action,
                    target = target,
                    reporter = fields.getOrElse(REPORTER_FIELD) { "" }.trim(),
                    description = fields.getOrElse(DESCRIPTION_FIELD) { "" }.trim(),
                )
            }
        }

        private fun parseDate(text: String): Instant? {
            return try {
                Instant.parse(text)
            } catch (exception: DateTimeParseException) {
                parseDayOnly(text)
            }
        }

        // Accepted so a hand-written line dated just "2026-12-11" still counts.
        private fun parseDayOnly(text: String): Instant? {
            return try {
                LocalDate.parse(text).atStartOfDay(ZoneOffset.UTC).toInstant()
            } catch (exception: DateTimeParseException) {
                null
            }
        }

        private fun singleLine(text: String): String {
            return text.replace(LINE_BREAKS_AND_TABS, " ").trim()
        }
    }
}
