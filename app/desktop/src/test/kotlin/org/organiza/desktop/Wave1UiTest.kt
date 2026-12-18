package org.organiza.desktop

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.test.waitUntilExactlyOneExists
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import org.organiza.app.OrganizaCore
import org.organiza.feature.sync.AccountPanel
import org.organiza.sync.BackendKind
import org.organiza.testing.FakeSecretStore
import org.organiza.ui.AccountView
import org.organiza.ui.Actions
import org.organiza.ui.AuthOverlay
import org.organiza.ui.DarkPalette
import org.organiza.ui.LightPalette
import org.organiza.ui.OrganizaRoot
import org.organiza.ui.OrganizaTheme
import org.organiza.ui.UiSnapshot
import org.organiza.ui.switchThumbColor
import org.organiza.ui.switchTrackColor

@OptIn(ExperimentalTestApi::class)
class Wave1UiTest {
    private val home: Path = Files.createTempDirectory("organiza-wave1")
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

    @Test
    fun `switch track and thumb visibly change between off and on in both dark and light mode`() {
        assertNotEquals(switchTrackColor(false, DarkPalette), switchTrackColor(true, DarkPalette))
        assertEquals(DarkPalette.primary, switchTrackColor(true, DarkPalette))
        assertNotEquals(switchThumbColor(false, DarkPalette), switchTrackColor(false, DarkPalette))
        assertNotEquals(switchTrackColor(false, LightPalette), switchTrackColor(true, LightPalette))
        assertEquals(LightPalette.primary, switchTrackColor(true, LightPalette))
        assertNotEquals(switchThumbColor(false, LightPalette), switchTrackColor(false, LightPalette))
    }

    @Test
    fun `copilot uses two balanced columns on a wide desktop window instead of hugging the left`() = runDesktopComposeUiTest(1440, 900) {
        core.onboarded = true
        setContent { OrganizaTheme { OrganizaRoot(core.uiState.value, actions) } }
        waitUntilExactlyOneExists(hasText("Home"), 5_000)
        onNodeWithContentDescription("Copilot").performClick()
        waitUntilExactlyOneExists(hasText("About me"), 5_000)
        val chatInput = onNodeWithText("Message the copilot").fetchSemanticsNode().boundsInRoot
        val aboutMe = onNodeWithText("About me").fetchSemanticsNode().boundsInRoot
        assertTrue(aboutMe.left > chatInput.right, "About me sits beside the chat on desktop, not stacked leaving empty right space")
    }

    @Test
    fun `profile names the section AI configuration and renders key fields directly under it above Account`() = runDesktopComposeUiTest(1440, 900) {
        val snapshot = UiSnapshot(
            onboarding = false,
            account = AccountView(kind = BackendKind.HOSTED, url = "https://hosted.example.org", hostedAvailable = true),
        )
        setContent { OrganizaTheme { OrganizaRoot(snapshot, actions) } }
        onNodeWithContentDescription("Profile").performClick()
        waitUntilExactlyOneExists(hasText("AI configuration"), 5_000)
        onNodeWithText("API configuration").assertDoesNotExist()
        onNodeWithText("AI configuration").performClick()
        waitUntilExactlyOneExists(hasText("Save key"), 5_000)
        val toggleBounds = onNodeWithText("AI configuration").fetchSemanticsNode().boundsInRoot
        val saveKeyBounds = onNodeWithText("Save key").fetchSemanticsNode().boundsInRoot
        val accountBounds = onNodeWithText("Account").fetchSemanticsNode().boundsInRoot
        assertTrue(saveKeyBounds.top > toggleBounds.bottom, "Key settings appear below AI configuration switch")
        assertTrue(
            saveKeyBounds.left == toggleBounds.left || kotlin.math.abs(saveKeyBounds.left - toggleBounds.left) < 40f,
            "Key settings stay in the same panel directly under AI configuration",
        )
        assertTrue(saveKeyBounds.top < accountBounds.top || saveKeyBounds.left != accountBounds.left, "Key settings do not fall under Account")
    }

    @Test
    fun `pressing enter in the password field submits sign-in`() = runComposeUiTest {
        var signedInEmail: String? = null
        var signedInPassword: String? = null
        val stubActions = object : Actions by actions {
            override fun signIn(email: String, password: String) {
                signedInEmail = email
                signedInPassword = password
            }
        }
        val account = AccountView(kind = BackendKind.SELF_HOSTED, url = "https://own.example.org")
        setContent { OrganizaTheme { Column { AccountPanel(account, stubActions) } } }
        onAllNodes(hasSetTextAction())[0].performTextInput("user@example.com")
        onAllNodes(hasSetTextAction())[1].performTextInput("secret123")
        onAllNodes(hasSetTextAction())[1].performKeyInput { pressKey(Key.Enter) }
        assertEquals("user@example.com", signedInEmail)
        assertEquals("secret123", signedInPassword)
    }

    @Test
    fun `sign-in loading and error render as full-screen overlays in OrganizaRoot`() = runComposeUiTest {
        var dismissed = false
        val stubActions = object : Actions by actions {
            override fun dismissAuthOverlay() {
                dismissed = true
            }
        }
        val loading = UiSnapshot(
            account = AccountView(
                kind = BackendKind.HOSTED,
                url = "https://hosted.example.org",
                busy = true,
                authOverlay = AuthOverlay.Loading("Signing in…", "Connecting to hosted.example.org"),
            ),
        )
        setContent { OrganizaTheme { OrganizaRoot(loading, stubActions) } }
        onNodeWithText("Signing in…").assertExists()
        onNodeWithText("Connecting to hosted.example.org").assertExists()

        val error = UiSnapshot(
            account = AccountView(
                kind = BackendKind.HOSTED,
                url = "https://hosted.example.org",
                authFailed = true,
                authMessage = "Wrong email or password",
                authOverlay = AuthOverlay.Error("Wrong email or password", "Check your email and password, then try again."),
            ),
        )
        setContent { OrganizaTheme { OrganizaRoot(error, stubActions) } }
        onNodeWithText("Wrong email or password").assertExists()
        onNodeWithText("Try again").performClick()
        assertTrue(dismissed)
    }
}
