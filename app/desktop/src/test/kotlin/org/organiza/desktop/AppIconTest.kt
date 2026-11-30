package org.organiza.desktop

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import kotlin.test.Test
import kotlin.test.assertSame
import org.organiza.feature.blocker.rememberAppIcon

@OptIn(ExperimentalTestApi::class)
class AppIconTest {
    @Test
    fun `a row that shows another app shows that app's icon, even one drawn before`() = runDesktopComposeUiTest {
        val icons = mapOf("test.icon.mail" to ImageBitmap(1, 1), "test.icon.maps" to ImageBitmap(2, 2))
        var pkg by mutableStateOf("test.icon.mail")
        var shown: ImageBitmap? = null
        setContent { shown = rememberAppIcon(pkg) { icons[it] } }

        waitUntil { shown != null }
        pkg = "test.icon.maps"
        waitUntil { shown === icons["test.icon.maps"] }
        // Both are drawn now; the rows of Metrics swap apps when another device's minutes reorder them.
        pkg = "test.icon.mail"
        waitForIdle()
        assertSame(icons["test.icon.mail"], shown)
    }
}
