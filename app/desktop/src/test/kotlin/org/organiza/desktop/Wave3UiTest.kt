package org.organiza.desktop

import java.nio.file.Files
import java.nio.file.Path
import java.time.LocalDate
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.organiza.app.OrganizaCore
import org.organiza.presentation.ReminderText
import org.organiza.presentation.WidgetItemKind
import org.organiza.storage.HabitFrequency
import org.organiza.storage.HabitPlan
import org.organiza.storage.RpgKind
import org.organiza.testing.FakeSecretStore

class Wave3UiTest {
    private val home: Path = Files.createTempDirectory("organiza-wave3")
    private val env = mapOf("HOME" to home.toString(), "XDG_DATA_HOME" to "$home/data", "XDG_CONFIG_HOME" to "$home/config")
    private val platform = DesktopPlatform(
        keyring = FakeSecretStore(),
        apps = emptyList(),
        env = env,
        database = home.resolve("data/organiza/organiza.db"),
        autostart = SystemdAutostart(home.resolve("config")),
    )
    private val core = OrganizaCore(platform).also { it.start() }
    private val app = DesktopApp(core, platform, FocusSource { null })
    private val actions = DesktopActions(core, app, platform, FocusSource { null })

    @AfterTest
    fun tearDown() {
        app.close()
    }

    private fun eventually(what: String, condition: () -> Boolean) {
        val until = System.nanoTime() + 5_000_000_000
        while (!condition()) {
            check(System.nanoTime() < until) { "timed out waiting for $what" }
            Thread.sleep(20)
        }
    }

    @Test
    fun `habits can be edited and removed from the core`() {
        actions.addHabitPlan("Read", HabitFrequency.DAILY, 1, 9 * 60, null, null)
        eventually("habit added") { core.uiState.value.home?.habits?.any { it.name == "Read" } == true }
        val habit = core.uiState.value.home!!.habits.first { it.name == "Read" }
        assertEquals(9 * 60, core.uiState.value.habitPlans[habit.id]?.reminderMinute)

        actions.updateHabit(habit.id, "Read 30 pages", HabitFrequency.WEEKLY, 5, 20 * 60, 30, null)
        eventually("habit updated") { core.uiState.value.home?.habits?.any { it.name == "Read 30 pages" } == true }
        assertEquals(HabitFrequency.WEEKLY, core.uiState.value.habitPlans[habit.id]?.frequency)
        assertEquals(5, core.uiState.value.habitPlans[habit.id]?.target)
        assertEquals(20 * 60, core.uiState.value.habitPlans[habit.id]?.reminderMinute)

        actions.removeHabit(habit.id)
        eventually("habit removed") { core.uiState.value.home?.habits?.none { it.id == habit.id } == true }
    }

    @Test
    fun `dailies and todos can be edited, get reminders, and appear in the full widget`() {
        actions.addHabitPlan("Meditate", HabitFrequency.DAILY, 1, null, null, null)
        actions.addQuest(RpgKind.DAILY, "Drink water", 10 * 60)
        actions.addQuest(RpgKind.TODO, "Pay rent", null)
        eventually("all three task types loaded in widget") {
            val w = core.uiState.value.widget
            w != null && w.habits.any { it.name == "Meditate" } &&
                w.dailies.any { it.title == "Drink water" } &&
                w.todos.any { it.title == "Pay rent" }
        }
        val daily = core.uiState.value.rpg.tasks.first { it.title == "Drink water" }
        assertEquals(10 * 60, daily.reminderMinute)

        // Daily reminder speaks while open and goes quiet once checked off.
        val openText = ReminderText.of(ReminderText.DAILY + daily.id, daily.title, core.uiState.value.widget, LocalDate.now())
        assertNotNull(openText)
        assertTrue(openText.contains("Drink water"))

        actions.updateQuest(daily.id, "Hydrate 2L", 11 * 60)
        eventually("daily updated") {
            core.uiState.value.rpg.tasks.any { it.id == daily.id && it.title == "Hydrate 2L" && it.reminderMinute == 11 * 60 }
        }

        actions.checkDaily(daily.id, true)
        eventually("daily checked in widget") { core.uiState.value.widget?.dailies?.first { it.id == daily.id }?.done == true }
        val doneText = ReminderText.of(ReminderText.DAILY + daily.id, "Hydrate 2L", core.uiState.value.widget, LocalDate.now())
        assertNull(doneText)

        // Full widget lists open items first across habits, dailies, and to-dos.
        val all = core.uiState.value.widget!!.allItems()
        assertEquals(setOf(WidgetItemKind.HABIT, WidgetItemKind.DAILY, WidgetItemKind.TODO), all.map { it.kind }.toSet())
        assertTrue(all.last().done, "Done daily sorts after open items")
    }
}
