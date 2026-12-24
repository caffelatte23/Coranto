package io.github.caffelatte23.coranto.reader

import android.content.ActivityNotFoundException
import android.content.ContextWrapper
import android.content.Intent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class TalkToClaudeTest {
    @Test fun sharesOnlyThreeLinesAndFallsBackToChooser() {
        val text = RuntimeEnvironment.getApplication().talkIntent("題名", "https://example.com/")
        assertEquals(Intent.ACTION_SEND, text.action)
        assertEquals("text/plain", text.type)
        assertEquals("この記事について話したい。\n題名\nhttps://example.com/", text.getStringExtra(Intent.EXTRA_TEXT))
        val sent = mutableListOf<Intent>()
        val context =
            object : ContextWrapper(RuntimeEnvironment.getApplication()) {
                override fun startActivity(intent: Intent) {
                    sent += intent
                    if (sent.size == 1) throw ActivityNotFoundException()
                }
            }
        talkToClaude(context, "題名", "https://example.com/")
        assertEquals("com.anthropic.claude", sent.first().`package`)
        assertEquals(Intent.ACTION_CHOOSER, sent.last().action)
        val share = sent.last().getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
        assertNull(checkNotNull(share).`package`)
    }
}
