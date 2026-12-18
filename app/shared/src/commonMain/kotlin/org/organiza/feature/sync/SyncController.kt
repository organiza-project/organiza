package org.organiza.feature.sync

import java.util.concurrent.Executors
import org.organiza.ai.UrlConnectionTransport
import org.organiza.app.OrganizaCore
import org.organiza.ui.AccountView
import org.organiza.ui.AuthOverlay
import org.organiza.sync.AuthResult
import org.organiza.sync.AuthState
import org.organiza.sync.Backend
import org.organiza.sync.BackendCheck
import org.organiza.sync.BackendConfig
import org.organiza.sync.BackendKind
import org.organiza.sync.BackendProblem

/**
 * Holds the backend choice and its auth and sync pair (ADR-0015). Screens and device sync only see
 * [backend], so switching between local only, hosted and self-hosted changes nothing else.
 */
class SyncController(private val app: OrganizaCore) {
    private val prefs = app.platform.prefs(PREFERENCES)
    private val vault = app.platform.secrets
    private val transport = UrlConnectionTransport()

    // Sign-in can take seconds, so it runs here and never on the storage or main thread.
    private val network = Executors.newSingleThreadExecutor()

    @Volatile private var busy = false

    @Volatile private var authBusyTitle: String? = null

    /** The hosted project set at build time, or null when this build has none. */
    val hosted: BackendConfig.Supabase? = (
        BackendConfig.supabase(BackendKind.HOSTED, app.platform.hostedUrl, app.platform.hostedKey, app.platform.debug)
            as? BackendCheck.Valid
        )?.config

    @Volatile var backend: Backend = Backend.create(stored(), transport, vault, app.clock)
        private set

    /** Puts a test backend in place, such as two devices sharing a relay in memory. */
    fun useBackendForTesting(test: Backend) {
        backend = test
    }

    fun view(): AccountView {
        val config = backend.sync.backend as? BackendConfig.Supabase
        val host = config?.url.orEmpty().substringAfter("://").substringBefore('/')
        val currentAuth = auth
        val failed = currentAuth != null && currentAuth !in SUCCEEDED
        val overlay = when {
            authBusyTitle != null -> AuthOverlay.Loading(authBusyTitle!!, if (host.isNotEmpty()) "Connecting to $host" else "Connecting…")
            failed && !authOverlayDismissed -> AuthOverlay.Error(result(currentAuth), errorDetail(currentAuth))
            else -> null
        }
        return AccountView(
            kind = config?.kind,
            url = config?.url.orEmpty(),
            signedInAs = (backend.auth.state() as? AuthState.SignedIn)?.email,
            hostedAvailable = hosted != null,
            busy = busy,
            devicesLinked = app.devices.linked,
            otherDevices = app.devices.others(),
            deviceSync = app.devices.lastResult,
            authMessage = currentAuth?.let(::result),
            authFailed = failed,
            authOverlay = overlay,
        )
    }

    /** The last sign-in or sign-up result, kept for the form until the next attempt or backend change. */
    @Volatile private var auth: AuthResult? = null
    @Volatile private var authOverlayDismissed = false

    fun dismissAuthOverlay() {
        authOverlayDismissed = true
        app.requestUiRefresh()
    }

    fun choose(kind: BackendKind?, url: String, key: String) {
        val config: BackendConfig = when (kind) {
            null -> BackendConfig.LocalOnly
            BackendKind.HOSTED -> hosted ?: return app.showMessage("The hosted backend is not available in this build")
            BackendKind.SELF_HOSTED -> when (val check = BackendConfig.supabase(kind, url, key, app.platform.debug)) {
                is BackendCheck.Valid -> check.config
                is BackendCheck.Invalid -> return app.showMessage(problem(check.problem))
            }
        }
        onNetwork {
            auth = null
            backend.auth.signOut()
            save(config)
            backend = Backend.create(config, transport, vault, app.clock)
            app.showMessage(if (config == BackendConfig.LocalOnly) "Using this device only" else "Backend saved. Sign in to sync")
        }
    }

    fun signIn(email: String, password: String) = authenticate("Signing in…", email, password) { backend.auth.signIn(email, password) }

    fun signUp(email: String, password: String) = authenticate("Creating your account…", email, password) { backend.auth.signUp(email, password) }

    // The result shows full-screen so it is impossible to miss, and also stays under the form after dismissing.
    private fun authenticate(title: String, email: String, password: String, attempt: () -> AuthResult) {
        auth = null
        authOverlayDismissed = false
        authBusyTitle = title
        onNetwork {
            try {
                val outcome = try {
                    attempt()
                } catch (_: RuntimeException) {
                    AuthResult.UNAVAILABLE
                }
                auth = outcome
                if (outcome == AuthResult.SIGNED_IN) {
                    val url = (backend.sync.backend as? BackendConfig.Supabase)?.url.orEmpty()
                    app.devices.autoLink(email, password, url)
                }
            } finally {
                authBusyTitle = null
            }
        }
    }

    /** Deletes the account and its cloud data. The phone's own data stays (ADR-0020). */
    fun deleteAccount() = onNetwork { app.showMessage(result(backend.auth.deleteAccount())) }

    fun signOut() = onNetwork {
        auth = null
        backend.auth.signOut()
        app.showMessage("Signed out")
    }

    private fun onNetwork(work: () -> Unit) {
        busy = true
        app.requestUiRefresh()
        network.execute {
            try {
                work()
            } catch (failure: RuntimeException) {
                app.platform.log("sync work failed: ${failure.javaClass.simpleName}")
                app.showMessage("Sync error")
            } finally {
                busy = false
                app.requestUiRefresh()
            }
        }
    }

    private fun stored(): BackendConfig {
        val kind = prefs.string(KIND)?.let { runCatching { BackendKind.valueOf(it) }.getOrNull() }
        return when (kind) {
            null -> BackendConfig.LocalOnly
            BackendKind.HOSTED -> hosted ?: BackendConfig.LocalOnly
            BackendKind.SELF_HOSTED -> (
                BackendConfig.supabase(kind, prefs.string(URL).orEmpty(), prefs.string(KEY).orEmpty(), app.platform.debug)
                    as? BackendCheck.Valid
                )?.config ?: BackendConfig.LocalOnly
        }
    }

    private fun save(config: BackendConfig) {
        prefs.clear()
        if (config is BackendConfig.Supabase) {
            // Only a self-hosted project is stored. The hosted one always comes from the build.
            val selfHosted = config.kind == BackendKind.SELF_HOSTED
            prefs.put(mapOf(KIND to config.kind.name, URL to config.url.takeIf { selfHosted }, KEY to config.anonKey.takeIf { selfHosted }))
        }
    }

    private fun problem(problem: BackendProblem) = when (problem) {
        BackendProblem.MALFORMED_URL -> "That is not a project URL"
        BackendProblem.INSECURE_URL -> "The project URL must start with https://"
        BackendProblem.SECRET_KEY -> "That is a secret key. Use the anon or publishable key, never the service role key"
        BackendProblem.MALFORMED_KEY -> "That does not look like an anon or publishable key"
    }

    private fun result(result: AuthResult) = when (result) {
        AuthResult.SIGNED_IN -> "Signed in"
        AuthResult.CHECK_EMAIL -> "Check your email to confirm the account, then sign in"
        AuthResult.WRONG_CREDENTIALS -> "Wrong email or password"
        AuthResult.WEAK_PASSWORD -> "Choose a longer password"
        AuthResult.EMAIL_TAKEN -> "That email already has an account. Sign in instead"
        AuthResult.INVALID_EMAIL -> "That email address is not valid"
        AuthResult.RATE_LIMITED -> "Too many attempts. Try again in a few minutes"
        AuthResult.UNAVAILABLE -> "The backend could not be reached"
        AuthResult.REFUSED -> "The backend refused the request"
        AuthResult.NOT_SUPPORTED -> "Choose a backend first"
        AuthResult.DELETED -> "Account and cloud data deleted. Nothing of yours is left on the backend"
    }

    private fun errorDetail(result: AuthResult) = when (result) {
        AuthResult.WRONG_CREDENTIALS -> "Check that your email and password are correct, then try again."
        AuthResult.WEAK_PASSWORD -> "Use at least 8 characters for your password."
        AuthResult.EMAIL_TAKEN -> "Switch to Sign in and use your existing password."
        AuthResult.INVALID_EMAIL -> "Enter a valid email address, like name@example.com."
        AuthResult.RATE_LIMITED -> "Wait a few minutes before trying to sign in again."
        AuthResult.UNAVAILABLE -> "Check your internet connection and backend URL, then try again."
        AuthResult.REFUSED -> "The server rejected the request. Check your backend configuration."
        AuthResult.NOT_SUPPORTED -> "Turn on a sync backend before signing in."
        else -> "Please try again."
    }

    private companion object {
        const val PREFERENCES = "organiza_backend"
        const val KIND = "kind"
        const val URL = "url"
        const val KEY = "anon_key"
        val SUCCEEDED = setOf(AuthResult.SIGNED_IN, AuthResult.CHECK_EMAIL)
    }
}
