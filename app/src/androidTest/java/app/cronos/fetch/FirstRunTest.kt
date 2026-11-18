package app.cronos.fetch

import android.content.Context
import androidx.test.core.app.ActivityScenario
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import org.junit.Rule
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FirstRunTest {
    @get:Rule val compose = createEmptyComposeRule()
    @Test fun acknowledgmentIsRequiredAndPersistsAcrossLaunches() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val consent = context.getSharedPreferences("download_consent_v1", Context.MODE_PRIVATE)
        assertTrue(consent.edit().clear().commit())
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.onNodeWithText(context.getString(R.string.download_notice_title)).assertIsDisplayed()
            assertEquals(0L, consent.getLong("acknowledged_at_millis", 0L))
            compose.onNodeWithText(context.getString(R.string.download_notice_confirm)).performClick()
            assertTrue(consent.getLong("acknowledged_at_millis", 0L) > 0L)
            assertEquals(0, consent.getInt("major", -1))
        }
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.waitForIdle()
            compose.onNodeWithText(context.getString(R.string.download_notice_title)).assertDoesNotExist()
            assertTrue(app.cronos.fetch.util.DownloadConsent.isAcknowledged())
        }
    }
}
