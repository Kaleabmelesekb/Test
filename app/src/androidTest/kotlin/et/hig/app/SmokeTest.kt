package et.hig.app

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import et.hig.core.LawParser
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import android.os.ParcelFileDescriptor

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

    /** The Article on screen must show exactly the words in the bundled law. */
    private fun assertShowsArticle(number: Int) {
        val article = checkNotNull(law.article(number))
        waitForTag("article-heading-$number")
        app.onNodeWithTag("article-heading-$number").assertTextEquals(article.heading)
        app.onNodeWithText(article.paragraphs.first()).assertExists()
    }

    @Test
    fun readerJourney() {
        waitForTag("goto-field")
        screenshot("01-library")

        app.onNodeWithTag("law-commercial-code-1243-2021").performClick()
        waitForTag("preamble")
        screenshot("02-contents")
        app.onNodeWithContentDescription("Back").performClick()

        waitForTag("goto-field")
        app.onNodeWithTag("goto-field").performTextInput("1")
        app.onNodeWithTag("goto-button").performClick()
        assertShowsArticle(1)
        screenshot("03-article-1")

        // Article 177 is misprinted in the source file, so it carries a warning.
        app.onNodeWithText("1 of ${law.articles.size}").performClick()
        app.onNode(hasSetTextAction()).performTextInput("177")
        app.onNodeWithText("Go").performClick()
        assertShowsArticle(177)
        app.onNodeWithText("About the source file (not part of the law)").assertExists()
        app.onNodeWithContentDescription("Bookmark").performClick()
        app.waitUntilAtLeastOneExists(hasContentDescription("Remove bookmark"), TIMEOUT)
        screenshot("04-article-177-note")
        app.onNodeWithContentDescription("Back").performClick()

        waitForTag("tab-search")
        app.onNodeWithTag("tab-search").performClick()
        app.onNodeWithTag("search-field").performTextInput("goodwill")
        app.onNodeWithTag("search-field").performImeAction()
        app.waitUntilAtLeastOneExists(hasText("results", substring = true), TIMEOUT)
        screenshot("05-search")

        app.onNodeWithTag("tab-study").performClick()
        app.onNodeWithTag("start-quiz").performClick()
        app.waitUntilAtLeastOneExists(hasText("Question 1 of 10"), TIMEOUT)
        screenshot("06-quiz")

        app.onNodeWithTag("tab-saved").performClick()
        app.waitUntilAtLeastOneExists(hasText(checkNotNull(law.article(177)).heading), TIMEOUT)
        screenshot("07-saved")

        app.onNodeWithTag("tab-settings").performClick()
        app.onNodeWithTag("theme-DARK").performClick()
        screenshot("08-settings-dark")
        app.onNodeWithTag("theme-SYSTEM").performClick()
    }

    private companion object {
        const val TIMEOUT = 30_000L
    }
}
