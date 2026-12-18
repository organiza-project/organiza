package org.organiza.desktop

import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import org.organiza.app.OrganizaCore
import org.organiza.relay.Relay
import org.organiza.storage.HabitPlan
import org.organiza.sync.AuthRepository
import org.organiza.sync.AuthResult
import org.organiza.sync.AuthState
import org.organiza.sync.Backend
import org.organiza.sync.BackendConfig
import org.organiza.sync.SyncRepository
import org.organiza.testing.FakeRelay
import org.organiza.testing.FakeSecretStore

/** Two devices of one person, each a whole app core, linked through a relay in memory (ADR-0028, ADR-0042). */
class DeviceSyncTest {
    private val relay = FakeRelay()

    private object SignedIn : AuthRepository {
        override fun state(): AuthState = AuthState.SignedIn("me@example.org")
        override fun signUp(email: String, password: String): AuthResult = AuthResult.NOT_SUPPORTED
        override fun signIn(email: String, password: String): AuthResult = AuthResult.NOT_SUPPORTED
        override fun signOut() = Unit
        override fun accessToken(): String = "token"
        override fun deleteAccount(): AuthResult = AuthResult.NOT_SUPPORTED
    }

    private fun device(): OrganizaCore {
        val home = Files.createTempDirectory("organiza-device")
        val env = mapOf("HOME" to home.toString(), "XDG_DATA_HOME" to "$home/data", "XDG_CONFIG_HOME" to "$home/config")
        val platform = DesktopPlatform(
            keyring = FakeSecretStore(),
            apps = emptyList(),
            env = env,
            database = home.resolve("data/organiza/organiza.db"),
            autostart = SystemdAutostart(home.resolve("config")),
            // No shared machine id, so each core is a device of its own.
            machineFile = home.resolve("no-machine-id"),
        )
        val core = OrganizaCore(platform).also { it.start() }
        core.sync.useBackendForTesting(
            Backend(
                SignedIn,
                object : SyncRepository {
                    override val backend: BackendConfig = BackendConfig.LocalOnly
                    override fun relay(): Relay = this@DeviceSyncTest.relay
                },
            ),
        )
        return core
    }

    private fun eventually(what: String, seconds: Long = 20, condition: () -> Boolean) {
        val until = System.nanoTime() + seconds * 1_000_000_000
        while (!condition()) {
            check(System.nanoTime() < until) { "timed out waiting for $what" }
            Thread.sleep(50)
        }
    }

    private fun OrganizaCore.habits() = uiState.value.habits?.rows?.map { it.name }?.toSet().orEmpty()

    @Test
    fun `habits reach the other device, and linking sends each device's habits only as often as needed`() {
        val phone = device()
        val laptop = device()
        phone.addHabitPlan("Read", HabitPlan.DAILY)
        laptop.addHabitPlan("Run", HabitPlan.DAILY)
        eventually("both habits saved") { phone.habits() == setOf("Read") && laptop.habits() == setOf("Run") }

        phone.devices.link("")
        eventually("the phone's link") { relay.stored.values.sumOf { it.size } == 1 }
        laptop.devices.link(checkNotNull(phone.devices.code()))
        eventually("the phone's habit on the laptop") { laptop.habits() == setOf("Read", "Run") }
        phone.devices.soon()
        eventually("the laptop's habit on the phone") { phone.habits() == setOf("Read", "Run") }

        // A tick on one device shows on the other.
        val before = relay.stored.values.sumOf { it.size }
        laptop.markHabit("Read", true)
        eventually("the tick sent") { relay.stored.values.sumOf { it.size } > before }
        phone.devices.soon()
        eventually("the tick on the phone") { phone.uiState.value.habits?.rows?.first { it.name == "Read" }?.cells?.last()?.name == "MET" }

        // Once for each link, once more from the phone for the laptop that joined after it, and the tick.
        Thread.sleep(8_000)
        assertEquals(4, relay.stored.values.sumOf { it.size })
    }

    @Test
    fun `auto-linking from account credentials syncs two devices without copying a device code`() {
        val phone = device()
        val laptop = device()
        phone.addHabitPlan("Meditate", HabitPlan.DAILY)
        eventually("phone habit saved") { phone.habits() == setOf("Meditate") }

        phone.devices.autoLink("User@Example.com", "correct-horse-battery", "https://abc.supabase.co")
        laptop.devices.autoLink("user@example.com", "correct-horse-battery", "https://abc.supabase.co/")
        eventually("habit synced automatically without manual code") { laptop.habits() == setOf("Meditate") }
    }

    @Test
    fun `syncing keeps the higher device XP and HP instead of the lower device`() {
        val strong = device()
        val weak = device()
        // Strong device earns extra XP via focus session (local baseXp) + completed habit.
        strong.addHabitPlan("Deep Work", HabitPlan.DAILY)
        strong.markHabit("Deep Work", true)
        strong.onStores { stores ->
            val now = strong.clock.now()
            stores.rpg.addTask("t1", org.organiza.storage.RpgKind.TODO, "Ship feature", now)
            stores.rpg.complete("t1", now)
            stores.rpg.log(org.organiza.storage.RpgReason.TODO, "t1", java.time.LocalDate.now(), 150, 0, now, "todo:t1")
            // Local-only stayed-focused interventions contribute to baseXp on strong device.
            val pkg = (org.organiza.domain.PackageName.parse("linux.google_chrome") as org.organiza.domain.Parsed.Valid).value
            repeat(10) { i ->
                stores.interventions.record(
                    org.organiza.storage.StoredIntervention(
                        sessionId = null,
                        target = org.organiza.domain.port.BlockTarget.App(pkg),
                        choice = org.organiza.storage.InterventionChoice.STAYED,
                        reason = null,
                        note = null,
                        phraseId = null,
                        pause = java.time.Duration.ofSeconds(10),
                        passMinutes = null,
                        strict = false,
                        reflected = false,
                        at = now.minusSeconds(i.toLong()),
                    ),
                )
            }
        }
        strong.requestUiRefresh()
        // Weak device took damage on its own.
        weak.onStores { stores ->
            val now = weak.clock.now()
            stores.rpg.log(org.organiza.storage.RpgReason.HABIT_DOWN, null, java.time.LocalDate.now(), 0, -20, now.minusSeconds(60), "weak-loss")
        }
        weak.requestUiRefresh()
        eventually("strong has more XP and HP than weak") {
            val s = strong.uiState.value
            val w = weak.uiState.value
            (s.progression?.xp ?: 0) > (w.progression?.xp ?: 0) && s.rpg.hp > w.rpg.hp
        }
        val strongXp = strong.uiState.value.progression!!.xp
        val strongHp = strong.uiState.value.rpg.hp

        strong.devices.autoLink("hero@example.com", "passphrase-123", "https://abc.supabase.co")
        weak.devices.autoLink("hero@example.com", "passphrase-123", "https://abc.supabase.co")

        eventually("weak adopts strong device XP and HP") {
            val w = weak.uiState.value
            (w.progression?.xp ?: 0) >= strongXp && w.rpg.hp >= strongHp
        }
        // Strong device must not drop below its own XP or HP.
        assertEquals(true, (strong.uiState.value.progression?.xp ?: 0) >= strongXp)
        assertEquals(true, strong.uiState.value.rpg.hp >= strongHp)
    }
}
