package tech.extrabox.vibeblocker.list

import java.io.File

/** A list kept in a plain file, such as the app's private copy. */
internal class FileListStore(private val file: File) : ListStore {

    override fun readLines(): List<String> {
        return when {
            file.exists() -> file.readLines(Charsets.UTF_8)
            else -> emptyList()
        }
    }

    override fun appendLines(lines: List<String>) {
        if (lines.isNotEmpty()) {
            val existingText = when {
                file.exists() -> file.readText(Charsets.UTF_8)
                else -> ""
            }
            val addition = textToAppend(existingText = existingText, lines = lines)
            file.appendText(addition, Charsets.UTF_8)
        }
    }
}
