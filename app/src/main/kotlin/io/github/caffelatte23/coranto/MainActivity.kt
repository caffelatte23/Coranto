package io.github.caffelatte23.coranto

import android.content.Intent
import android.os.BadParcelableException
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.caffelatte23.coranto.sources.sharedInput

sealed interface Incoming {
    class Share(
        val url: String,
    ) : Incoming

    class Tap(
        val articleId: Long,
    ) : Incoming
}

private fun incoming(intent: Intent): Incoming? =
    if (intent.action == NOTICE) {
        // Task 24 でまとめの日付を受け取るまでは、記事以外はホームへ戻す。
        val id =
            try {
                intent.getLongExtra(ARTICLE, 0L)
            } catch (_: BadParcelableException) {
                0L
            }
        Incoming.Tap(id)
    } else {
        sharedInput(intent)?.let { Incoming.Share(it) }
    }

class MainActivity : ComponentActivity() {
    private var request by mutableStateOf<Incoming?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // 回転や作り直し、履歴からの起動では、同じ共有をもう一度開かない
        val fromHistory = intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0
        if (savedInstanceState == null && !fromHistory) request = incoming(intent)
        setContent { CorantoApp(request, onConsume = { request = null }) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        incoming(intent)?.let { request = it }
    }
}
