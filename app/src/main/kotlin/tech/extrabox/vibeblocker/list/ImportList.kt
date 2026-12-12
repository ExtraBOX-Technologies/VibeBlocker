package tech.extrabox.vibeblocker.list

import java.time.Instant

internal data class ImportResult(
    val entries: List<ListEntry>,
    val alreadyListed: Int,
    val notNumbers: List<String>,
    val emergencyNumbers: List<String>,
)

/**
 * Reads a plain list of numbers, one per line, into `reject` entries dated [now]. Numbers that
 * already have their own line are left alone: importing twice adds nothing, and a number you
 * allowed stays allowed.
 */
internal fun importNumbers(
    lines: List<String>,
    rules: Rules,
    now: Instant,
    description: String,
    normalize: (String) -> String?,
    isEmergency: (String) -> Boolean,
): ImportResult {
    val candidates = lines
        .map { it.removePrefix(BYTE_ORDER_MARK).trim() }
        .filter(::isDataLine)
    val emergencyNumbers = candidates.filter(isEmergency)
    val notEmergency = candidates - emergencyNumbers.toSet()
    val normalized = notEmergency.associateWith(normalize)
    val (listed, newNumbers) = normalized.values
        .filterNotNull()
        .distinct()
        .partition { number -> rules.exact(number) != null }
    return ImportResult(
        entries = newNumbers.map { number ->
            ListEntry(
                date = now,
                action = Action.REJECT,
                target = number,
                reporter = ListEntry.REPORTER_ME,
                description = description,
            )
        },
        alreadyListed = listed.size,
        notNumbers = normalized.filterValues { it == null }.keys.toList(),
        emergencyNumbers = emergencyNumbers,
    )
}
