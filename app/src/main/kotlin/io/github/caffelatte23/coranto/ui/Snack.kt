package io.github.caffelatte23.coranto.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.caffelatte23.coranto.R
import io.github.caffelatte23.coranto.Undo
import io.github.caffelatte23.coranto.theme.CorantoTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val SHOWN = 3_600L

/** 下に出る知らせ。一度に1つで、新しいものに置き換える */
@Stable
class SnackState {
    // 同じ文でも出し直せるように、data class にしない
    internal class Message(
        val text: String,
        val undo: Undo?,
    )

    internal var message by mutableStateOf<Message?>(null)

    fun show(
        text: String,
        undo: Undo? = null,
    ) {
        message = Message(text, undo)
    }
}

@Composable
fun SnackHost(
    state: SnackState,
    modifier: Modifier = Modifier,
) {
    val message = state.message
    val scope = rememberCoroutineScope()
    val colors = CorantoTheme.colors
    LaunchedEffect(message) {
        if (message != null) {
            delay(SHOWN)
            state.message = null
        }
    }
    // 読み上げに伝わるように、入れ物は出したままにする
    Box(modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }) {
        if (message == null) return@Box
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .background(colors.ink, RoundedCornerShape(10.dp))
                .padding(start = 16.dp, end = 6.dp, top = 2.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val style = CorantoTheme.type.button.copy(color = colors.bg)
            BasicText(
                message.text,
                Modifier.weight(1f).padding(vertical = 8.dp),
                style.copy(fontWeight = FontWeight.Normal),
            )
            val undo = message.undo ?: return@Row
            Box(
                Modifier
                    .heightIn(min = 48.dp)
                    .clickable(role = Role.Button) {
                        state.message = null
                        scope.launch { undo.run() }
                    }.padding(horizontal = 14.dp),
                Alignment.Center,
            ) {
                BasicText(stringResource(R.string.snack_undo), style = style)
            }
        }
    }
}
