package io.github.caffelatte23.coranto

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.caffelatte23.coranto.sources.sharedInput

class MainActivity : ComponentActivity() {
    private var shared by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // 回転や作り直し、履歴からの起動では、同じ共有をもう一度開かない
        val fromHistory = intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0
        if (savedInstanceState == null && !fromHistory) shared = sharedInput(intent)
        setContent { CorantoApp(shared, onShareOpen = { shared = null }) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        sharedInput(intent)?.let { shared = it }
    }
}
