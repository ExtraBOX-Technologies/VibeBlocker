package tech.extrabox.vibeblocker.screening

import java.io.File
import java.nio.file.Files
import java.time.Instant
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test

class ScreeningLogTest {

    private val folder: File = Files.createTempDirectory("vibeblocker-log-test").toFile()
    private val log = ScreeningLog(File(folder, "log.tsv"))

    @After
    fun deleteFiles() {
        folder.deleteRecursively()
    }

    @Test
    fun readsBackNewestFirst() {
        val first = LogEntry(
            time = Instant.parse("2026-12-11T10:00:00Z"),
            verdict = Verdict.REJECT,
            reason = Reason.LISTED,
            number = "+27000000001",
            matchedTarget = "+27000000001",
            description = "Spam",
        )
        val second = LogEntry(
            time = Instant.parse("2026-12-11T11:00:00Z"),
            verdict = Verdict.SILENCE,
            reason = Reason.UNKNOWN_CALLER,
            number = null,
            matchedTarget = null,
            description = "",
        )

        log.record(first)
        log.record(second)

        assertEquals(listOf(second, first), log.newestFirst())
    }
}
