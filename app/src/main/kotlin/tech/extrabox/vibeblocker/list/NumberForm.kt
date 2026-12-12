package tech.extrabox.vibeblocker.list

/**
 * Puts [raw] in `+…` form without Android's number data: used when that data calls a number
 * invalid, as it does for ranges newer than the phone's copy of it. [nationalPrefixCode] is the
 * calling code that replaces a single leading 0, or null if unknown.
 */
internal fun plainE164(raw: String, nationalPrefixCode: String?): String? {
    val candidate = international(raw, nationalPrefixCode)
    return candidate?.takeIf { it.length - 1 in MIN_DIGITS..MAX_DIGITS }
}

/**
 * The list target for a typed range such as `087*` or `+2787*`, or null if it isn't one.
 */
internal fun rangeTarget(input: String, nationalPrefixCode: String?): String? {
    val trimmed = input.trim()
    val prefix = international(trimmed.removeSuffix(ListEntry.RANGE_MARK), nationalPrefixCode)
    val target = prefix?.plus(ListEntry.RANGE_MARK)
    return target?.takeIf { trimmed.endsWith(ListEntry.RANGE_MARK) && ListEntry.isValidTarget(it) }
}

private fun international(raw: String, nationalPrefixCode: String?): String? {
    val trimmed = raw.trim()
    val digits = trimmed.filter { it.isDigit() }
    val validCharacters = trimmed.all { it.isDigit() || it in ALLOWED_SEPARATORS }
    val candidate = when {
        !validCharacters -> null
        trimmed.startsWith("+") -> "+$digits"
        digits.startsWith("00") -> "+" + digits.drop(2)
        digits.startsWith("0") && nationalPrefixCode != null -> {
            "+" + nationalPrefixCode + digits.drop(1)
        }
        else -> null
    }
    return candidate?.let(::withoutTrunkZero)
}

// South African numbers are often written "+27 (0)82…"; the 0 is dialled only within the country
// and never follows +27 in a caller ID, so a list line keeping it would never match.
private fun withoutTrunkZero(number: String): String {
    return when {
        number.startsWith(SOUTH_AFRICA_TRUNK) -> {
            SOUTH_AFRICA + number.drop(SOUTH_AFRICA_TRUNK.length)
        }
        else -> number
    }
}

private const val ALLOWED_SEPARATORS = "+ -()./"
private const val MIN_DIGITS = 6
private const val MAX_DIGITS = 15
private const val SOUTH_AFRICA = "+27"
private const val SOUTH_AFRICA_TRUNK = "+270"
