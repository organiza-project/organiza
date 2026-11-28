package org.organiza.desktop

import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.exists
import kotlin.io.path.writeText
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals

class FreezerTest {
    private val record: Path = Files.createTempDirectory("organiza").resolve("frozen")
    private val child = ProcessBuilder("sleep", "60").start()
    private val pid = child.pid()
    private val started = child.info().startInstant().get().toEpochMilli()

    @AfterTest
    fun end() {
        ProcessBuilder("kill", "-CONT", pid.toString()).start().waitFor()
        child.destroy()
    }

    // The third field of /proc/<pid>/stat: T when stopped. Once continued it is S, or briefly R on a busy machine.
    private fun state(): Char = Files.readString(Path.of("/proc/$pid/stat")).substringAfterLast(')').trim().first()

    @Test
    fun `a frozen app is stopped until thawed, and the record goes with it`() {
        val freezer = Freezer(record)
        freezer.freeze(pid)
        assertEquals('T', state())
        assertEquals(listOf("$pid $started"), Files.readAllLines(record))
        freezer.thawAll()
        assertNotEquals('T', state(), "the process is still stopped")
        assertFalse(record.exists())
    }

    @Test
    fun `apps left frozen by a crash are thawed at the next start`() {
        ProcessBuilder("kill", "-STOP", pid.toString()).start().waitFor()
        record.writeText("$pid $started\n")
        Freezer(record).recover()
        assertNotEquals('T', state(), "the process is still stopped")
        assertFalse(record.exists())
    }

    @Test
    fun `a recorded process id now used by another process is left alone`() {
        ProcessBuilder("kill", "-STOP", pid.toString()).start().waitFor()
        record.writeText("$pid ${started - 60_000}\n")
        Freezer(record).recover()
        assertEquals('T', state())
        assertFalse(record.exists())
    }

    @Test
    fun `Organiza itself and the desktop shell are never frozen`() {
        val freezer = Freezer(record)
        freezer.freeze(ProcessHandle.current().pid())
        freezer.freeze(1)
        assertFalse(record.exists())
    }
}
