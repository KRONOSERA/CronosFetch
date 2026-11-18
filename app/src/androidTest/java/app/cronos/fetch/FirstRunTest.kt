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
            val blocked = app.cronos.fetch.util.DownloadUtil.fetchVideoInfoFromUrl("https://media.w3.org/2010/05/bunny/trailer.mp4").exceptionOrNull()
            assertTrue(blocked is IllegalStateException)
            assertEquals(context.getString(R.string.download_notice_title), blocked?.message)
            compose.onNodeWithText(context.getString(R.string.download_notice_confirm)).performClick()
            assertTrue(consent.getLong("acknowledged_at_millis", 0L) > 0L)
            assertEquals(currentMajor(context), consent.getInt("major", -1))
        }
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.waitForIdle()
            compose.onNodeWithText(context.getString(R.string.download_notice_title)).assertDoesNotExist()
            assertTrue(app.cronos.fetch.util.DownloadConsent.isAcknowledged())
        }
    }
    @Test fun aDifferentMajorRequiresAcknowledgmentAndRetainsItsPriorRecord() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val consent = context.getSharedPreferences("download_consent_v1", Context.MODE_PRIVATE)
        val major = currentMajor(context)
        val priorMajor = major + 1
        val priorTimestamp = 1700000000000L
        assertTrue(consent.edit().clear().putInt("major", priorMajor)
            .putLong("acknowledged_at_millis", priorTimestamp)
            .putLong("acknowledged_major_${priorMajor}_at_millis", priorTimestamp).commit())
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.onNodeWithText(context.getString(R.string.download_notice_title)).assertIsDisplayed()
            assertFalse(app.cronos.fetch.util.DownloadConsent.isAcknowledged())
            compose.onNodeWithText(context.getString(R.string.download_notice_confirm)).performClick()
            assertTrue(app.cronos.fetch.util.DownloadConsent.isAcknowledged())
            assertEquals(priorTimestamp, consent.getLong("acknowledged_major_${priorMajor}_at_millis", 0L))
        }
    }

    private fun currentMajor(context: Context): Int =
        context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()
            .substringBefore('.').toInt()
}
