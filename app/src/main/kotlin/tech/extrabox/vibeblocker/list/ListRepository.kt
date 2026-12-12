package tech.extrabox.vibeblocker.list

internal enum class SyncStatus {
    SYNCED,
    NO_FOLDER,
    FOLDER_UNAVAILABLE,
}

/**
 * The list, kept in two places: [local], the app's private copy that call screening reads, and the
 * file in the folder you picked, which [sharedStore] returns (null until a folder is picked).
 *
 * Screening never waits on the picked folder, which may sit behind a slow sync app. Changes go to
 * the private copy first; [sync] then adds to each side the lines it lacks, so both end up holding
 * every line and neither ever loses one.
 */
internal class ListRepository(
    private val local: ListStore,
    private val sharedStore: () -> ListStore?,
) {

    fun rules(): Rules {
        return Rules.fromLines(local.readLines())
    }

    fun add(entries: List<ListEntry>): SyncStatus {
        local.appendLines(entries.map { it.toLine() })
        return sync()
    }

    fun sync(): SyncStatus {
        val shared = sharedStore() ?: return SyncStatus.NO_FOLDER
        return try {
            val sharedLines = shared.readLines().filter(::isDataLine).toSet()
            val localLines = local.readLines().filter(::isDataLine).toSet()
            local.appendLines((sharedLines - localLines).sorted())
            shared.appendLines((localLines - sharedLines).sorted())
            SyncStatus.SYNCED
        } catch (exception: Exception) {
            // Document providers fail in many ways: a revoked grant, an unmounted card, a sync app
            // that was uninstalled. All of them mean the folder can't be reached right now.
            SyncStatus.FOLDER_UNAVAILABLE
        }
    }

    fun exportText(): String {
        return mergeLines(local.readLines()).joinToString(separator = "") { "$it\n" }
    }
}
