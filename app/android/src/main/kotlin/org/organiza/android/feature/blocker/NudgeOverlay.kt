package org.organiza.android.feature.blocker

import android.accessibilityservice.AccessibilityService
import android.graphics.PixelFormat
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import org.organiza.android.OrganizaApp
import org.organiza.feature.habits.HabitNudgeScreen
import org.organiza.ui.OrganizaTheme

/**
 * The habit pause (ADR-0043) over every app, owned by the accessibility service like the intervention
 * screen, so it needs no extra permission. Back does nothing; Done, the snooze or Skip close it.
 */
class NudgeOverlay(private val service: AccessibilityService, private val app: OrganizaApp) {
    private val windows = service.getSystemService(WindowManager::class.java)
    private var root: FrameLayout? = null
    private var owner: OverlayOwner? = null

    fun show(shown: Boolean) {
        if (shown && root == null) attach()
        if (!shown) close()
    }

    fun close() {
        root?.let(windows::removeView)
        root = null
        owner?.destroy()
        owner = null
    }

    private fun attach() {
        val lifecycle = OverlayOwner().also { owner = it }
        val core = app.core
        val compose = ComposeView(service).apply {
            setContent {
                OrganizaTheme {
                    core.uiState.value.nudge?.let { nudge ->
                        HabitNudgeScreen(nudge, { core.markHabit(it.name, true) }, core.nudges::snooze, core.nudges::skip)
                    }
                }
            }
        }
        val frame = BackBlockingFrame(service).apply {
            addView(compose)
            setViewTreeLifecycleOwner(lifecycle)
            setViewTreeSavedStateRegistryOwner(lifecycle)
        }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.OPAQUE,
        )
        windows.addView(frame, params)
        root = frame
    }
}
