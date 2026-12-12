package tech.extrabox.vibeblocker.screening

import java.io.File
import java.time.Instant
import java.time.format.DateTimeParseException
import java.time.temporal.ChronoUnit

internal data class LogEntry(
    val time: Instant,
    val verdict: Verdict,
    val reason: Reason,
    val number: String?,
    val matchedTarget: String?,
    val description: String,
) {
    fun toLine(): String {
        val fields = listOf(
            time.truncatedTo(ChronoUnit.SECONDS).toString(),
            verdict.name,
            reason.name,
            number.orEmpty(),
            matchedTarget.orEmpty(),
            description.replace(LINE_BREAKS_AND_TABS, " "),
        )
        return fields.joinToString(separator = "\t")
    }

    companion object {
        private val LINE_BREAKS_AND_TABS = Regex("""[\t\r\n]+""")
        private const val FIELD_COUNT = 6

        fun parse(line: String): LogEntry? {
            val fields = line.split("\t", limit = FIELD_COUNT)
            return try {
                LogEntry(
                    time = Instant.parse(fields[0]),
                    verdict = Verdict.valueOf(fields[1]),
                    reason = Reason.valueOf(fields[2]),
                    number = fields[3].ifEmpty { null },
                    matchedTarget = fields[4].ifEmpty { null },
                    description = fields[5],
                )
            } catch (exception: IndexOutOfBoundsException) {
                null
            } catch (exception: IllegalArgumentException) {
                null
            } catch (exception: DateTimeParseException) {
                null
            }
        }
    }
}

/** What screening rejected or silenced, kept only on this phone, so a wrong block can be caught. */
internal class ScreeningLog(private val file: File) {

    /** Told after each new entry, on the thread that wrote it, so an open log can show it at once. */
    @Volatile
    var onRecorded: (() -> Unit)? = null

    @Synchronized
    fun record(entry: LogEntry) {
        file.appendText(entry.toLine() + "\n", Charsets.UTF_8)
        if (file.length() > MAX_BYTES) {
            val kept = file.readLines(Charsets.UTF_8).takeLast(KEEP_LINES)
            file.writeText(kept.joinToString(separator = "") { "$it\n" }, Charsets.UTF_8)
        }
        onRecorded?.invoke()
    }

    @Synchronized
    fun newestFirst(): List<LogEntry> {
        return when {
            file.exists() -> file.readLines(Charsets.UTF_8).mapNotNull(LogEntry::parse).reversed()
            else -> emptyList()
        }
    }

    companion object {
        private const val MAX_BYTES = 512 * 1024L
        private const val KEEP_LINES = 2000
    }
}
