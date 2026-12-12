package tech.extrabox.vibeblocker.list

/**
 * Where lines of the list are kept. Every read and write of the list goes through one of these, so
 * a synced folder or a shared backend can sit behind the same two calls.
 *
 * Lines are only ever added: removing a number is a newer `allow` line, never a deletion. That is
 * what lets two copies merge without conflicts.
 */
internal interface ListStore {
    /** Every line as stored, comments and lines this version cannot read included. */
    fun readLines(): List<String>

    fun appendLines(lines: List<String>)
}
