package org.organiza.sync

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.organiza.testing.FakeRelay

class SharedChangesTest {
    private val relay = FakeRelay()
    private val link = DeviceLink.create()
    private val phone = DeviceUsage(link, "phone", relay)
    private val laptop = DeviceUsage(link, "laptop", relay)

    @Test
    fun `habit changes reach the other device once and never come back to the sender`() {
        val changes = listOf(
            SharedChange("habit/h", 1_000, listOf("Read", "manual", null)),
            SharedChange("rpg_task/t", 1_000, null),
        )
        phone.share(changes)

        laptop.pull()
        assertEquals(changes, laptop.takeChanges())
        assertEquals(emptyList(), laptop.takeChanges())
        phone.pull()
        assertEquals(emptyList(), phone.takeChanges())
    }

    @Test
    fun `many changes are split into sealed messages the relay can hold, with no titles in sight`() {
        val changes = (1..400).map { SharedChange("rpg_task/task-$it", it.toLong(), listOf("todo", "Secret errand number $it", "1", null)) }
        phone.share(changes)

        val stored = relay.stored.getValue(link.mailboxId)
        assertTrue(stored.size > 1)
        assertTrue(stored.all { it.size <= 8192 })
        assertEquals(1, stored.map { it.size % 1024 }.toSet().size)
        stored.forEach { assertFalse("errand" in String(it, Charsets.ISO_8859_1)) }
        laptop.pull()
        assertEquals(changes, laptop.takeChanges())
    }

    @Test
    fun `changes are not read as usage, and the devices seen are known`() {
        phone.share(listOf(SharedChange("habit/h", 1_000, listOf("Read"))))
        assertEquals(emptyList(), laptop.pull())
        assertEquals(0, laptop.devices(LocalDate.now()))
        assertEquals(setOf("phone"), laptop.seen)
    }
}
