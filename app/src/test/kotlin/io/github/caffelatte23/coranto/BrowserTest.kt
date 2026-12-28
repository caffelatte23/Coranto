package io.github.caffelatte23.coranto

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ContextWrapper
import android.content.Intent
import android.os.Bundle
import androidx.browser.customtabs.CustomTabsIntent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class BrowserTest {
    private val activity = Robolectric.buildActivity(Activity::class.java).setup().get()

    private fun opened(
        url: String,
        dark: Boolean = false,
    ): Intent? {
        openArticle(activity, url, dark)
        return shadowOf(activity).nextStartedActivity
    }

    @Test fun opensCustomTab() {
        for (url in listOf("https://example.com/a", "http://example.com/b")) {
            val sent = checkNotNull(opened(url))
            assertEquals(Intent.ACTION_VIEW, sent.action)
            assertEquals(url, sent.dataString)
            assertEquals(CustomTabsIntent.COLOR_SCHEME_LIGHT, sent.scheme())
        }
        assertEquals(CustomTabsIntent.COLOR_SCHEME_DARK, checkNotNull(opened("https://example.com/", true)).scheme())
    }

    @Test fun otherSchemesAreIgnored() {
        for (url in listOf("javascript:alert(1)", "intent://example.com/#Intent;end", "file:///sdcard/a.html")) {
            assertNull(url, opened(url))
        }
    }

    @Test fun noBrowserShowsChooser() {
        val sent = mutableListOf<Intent>()
        val context =
            object : ContextWrapper(RuntimeEnvironment.getApplication()) {
                override fun startActivity(intent: Intent) = startActivity(intent, null)

                override fun startActivity(
                    intent: Intent,
                    options: Bundle?,
                ) {
                    sent += intent
                    if (intent.action == Intent.ACTION_VIEW) throw ActivityNotFoundException()
                }
            }

        openArticle(context, "https://example.com/", false)

        assertEquals(Intent.ACTION_CHOOSER, sent.last().action)
        val view = sent.last().getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
        assertEquals("https://example.com/", checkNotNull(view).dataString)
    }

    private fun Intent.scheme() = getIntExtra(CustomTabsIntent.EXTRA_COLOR_SCHEME, -1)
}
