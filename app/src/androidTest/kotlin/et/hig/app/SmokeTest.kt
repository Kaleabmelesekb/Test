package et.hig.app

import android.os.ParcelFileDescriptor
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import et.hig.core.LawParser
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Walks through the app on a real device or emulator and takes screenshots. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class SmokeTest {
    @get:Rule
    val app = createAndroidComposeRule<MainActivity>()

    private val law by lazy {
        val assets = InstrumentationRegistry.getInstrumentation().targetContext.assets
        LawParser.parse(
            assets.open("laws/commercial-code-1243-2021/law.tsv").bufferedReader().use { it.readText() },
        )
    }

    private fun shell(command: String) {
        val output = InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand(command)
        // Reading to the end waits for the command to finish.
        ParcelFileDescriptor.AutoCloseInputStream(output).use { it.readBytes() }
    }

    private fun screenshot(name: String) {
        app.waitForIdle()
        Thread.sleep(700)
        shell("mkdir -p /sdcard/Download/hig-shots")
        shell("screencap -p /sdcard/Download/hig-shots/$name.png")
    }

    private fun waitForTag(tag: String) = app.waitUntilAtLeastOneExists(hasTestTag(tag), TIMEOUT)

    /** The Article on screen must show exactly the heading in the bundled law. */
    private fun assertShowsArticle(number: Int) {
        waitForTag("article-$number")
        app.onNodeWithTag("article-$number").assertTextEquals(checkNotNull(law.article(number)).heading)
    }

    @Test
    fun readerJourney() {
        waitForTag("law-commercial-code-1243-2021")
        screenshot("01-codes")

        app.onNodeWithTag("law-commercial-code-1243-2021").performClick()
        waitForTag("unit-0")
        screenshot("02-titles")

        // A Title opens with all its Articles on one page.
        app.onNodeWithTag("unit-0").performClick()
        assertShowsArticle(1)
        screenshot("03-title-page")
        app.onNodeWithTag("bookmark-1").performClick()
        app.onNodeWithContentDescription("Back").performClick()
        waitForTag("unit-0")
        app.onNodeWithContentDescription("Back").performClick()

        waitForTag("law-commercial-code-1243-2021")
        app.onNodeWithContentDescription("Search").performClick()
        waitForTag("search-field")
        app.onNodeWithTag("search-field").performTextInput("177")
        app.onNodeWithTag("search-field").performImeAction()
        app.waitUntilAtLeastOneExists(hasText("result", substring = true), TIMEOUT)
        app.onNode(hasText(checkNotNull(law.article(177)).heading)).performClick()
        assertShowsArticle(177)
        screenshot("04-article-177")
        app.onNodeWithContentDescription("Back").performClick()
        waitForTag("search-field")
        app.onNodeWithContentDescription("Back").performClick()

        waitForTag("law-commercial-code-1243-2021")
        app.onNodeWithContentDescription("Bookmarks").performClick()
        app.waitUntilAtLeastOneExists(hasText(checkNotNull(law.article(1)).heading), TIMEOUT)
        screenshot("05-bookmarks")
    }

    private companion object {
        const val TIMEOUT = 30_000L
    }
}
