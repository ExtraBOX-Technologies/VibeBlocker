package tech.extrabox.vibeblocker.list

import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.time.Instant
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ListRepositoryTest {

    private val folder: File = Files.createTempDirectory("vibeblocker-test").toFile()
    private val local = FileListStore(File(folder, "local.txt"))
    private val shared = FileListStore(File(folder, "shared.txt"))

    @After
    fun deleteFiles() {
        folder.deleteRecursively()
    }

    private fun entry(number: String, description: String): ListEntry {
        return ListEntry(
            date = Instant.parse("2026-12-11T10:00:00Z"),
            action = Action.REJECT,
            target = number,
            reporter = ListEntry.REPORTER_ME,
            description = description,
        )
    }

    private fun dataLines(store: ListStore): Set<String> {
        return store.readLines().filter(::isDataLine).toSet()
    }

    @Test
    fun keepsAddingToTheAppsOwnCopyWithoutAFolder() {
        val repository = ListRepository(local = local, sharedStore = { null })

        val status = repository.add(listOf(entry("+27000000001", "Spam")))

        assertEquals(SyncStatus.NO_FOLDER, status)
        assertEquals(Action.REJECT, repository.rules().match("+27000000001")?.action)
    }

    @Test
    fun pickingAFolderLaterCopiesEverythingIntoIt() {
        ListRepository(local = local, sharedStore = { null }).add(listOf(entry("+27000000001", "Spam")))

        val status = ListRepository(local = local, sharedStore = { shared }).sync()

        assertEquals(SyncStatus.SYNCED, status)
        assertEquals(dataLines(local), dataLines(shared))
    }

    @Test
    fun bothCopiesEndUpWithEveryLine() {
        local.appendLines(listOf(entry("+27000000001", "Added here").toLine()))
        shared.appendLines(listOf(entry("+27000000002", "Added in another profile").toLine()))

        ListRepository(local = local, sharedStore = { shared }).sync()

        assertEquals(2, dataLines(local).size)
        assertEquals(dataLines(local), dataLines(shared))
    }

    @Test
    fun syncingTwiceAddsNothing() {
        val repository = ListRepository(local = local, sharedStore = { shared })
        repository.add(listOf(entry("+27000000001", "Spam")))
        val before = local.readLines()

        repository.sync()

        assertEquals(before, local.readLines())
    }

    @Test
    fun anUnreachableFolderNeverLosesWhatWasAdded() {
        val broken = object : ListStore {
            override fun readLines(): List<String> {
                throw IOException("gone")
            }

            override fun appendLines(lines: List<String>) {
                throw IOException("gone")
            }
        }
        val repository = ListRepository(local = local, sharedStore = { broken })

        val status = repository.add(listOf(entry("+27000000001", "Spam")))

        assertEquals(SyncStatus.FOLDER_UNAVAILABLE, status)
        assertEquals(Action.REJECT, repository.rules().match("+27000000001")?.action)
    }

    @Test
    fun linesOnlyInTheFolderArriveEvenWhenWritingToItFails() {
        val otherPhone = entry("+27000000002", "Added on the other phone").toLine()
        val readOnly = object : ListStore {
            override fun readLines(): List<String> {
                return listOf(LIST_HEADER, otherPhone)
            }

            override fun appendLines(lines: List<String>) {
                throw IOException("read only")
            }
        }
        val repository = ListRepository(local = local, sharedStore = { readOnly })

        val status = repository.add(listOf(entry("+27000000001", "Spam")))

        assertEquals(SyncStatus.FOLDER_UNAVAILABLE, status)
        assertEquals(Action.REJECT, repository.rules().match("+27000000002")?.action)
    }

    @Test
    fun theFilesStartWithTheHeaderAndExportIsSorted() {
        val repository = ListRepository(local = local, sharedStore = { shared })
        repository.add(listOf(entry("+27000000002", "B"), entry("+27000000001", "A")))

        assertEquals(LIST_HEADER, shared.readLines().first())
        val exported = repository.exportText().lines()
        assertEquals(LIST_HEADER, exported.first())
        assertTrue(exported[1] < exported[2])
    }
}
