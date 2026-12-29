package io.github.caffelatte23.coranto.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.ui.window.SecureFlagPolicy
import io.github.caffelatte23.coranto.R
import io.github.caffelatte23.coranto.theme.CorantoTheme

private const val DIM = 0.42f
private const val RISE = 200

/** 下から出すシート。別の窓なので、戻るボタンで閉じ、下の画面は読み上げない */
@Composable
fun Sheet(
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    secure: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val policy = if (secure) SecureFlagPolicy.SecureOn else SecureFlagPolicy.Inherit
    Dialog(onClose, DialogProperties(usePlatformDefaultWidth = false, securePolicy = policy)) {
        // 後ろの暗さは窓が描く
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect { window?.setDimAmount(DIM) }
        val rise = remember { Animatable(1f) }
        LaunchedEffect(Unit) { rise.animateTo(0f, tween(RISE)) }
        val close = stringResource(R.string.sheet_close)
        Box(modifier.fillMaxSize().safeDrawingPadding(), Alignment.BottomCenter) {
            // 外側を押しても閉じる
            val outside = Modifier.fillMaxSize().clickable(null, null, role = Role.Button, onClick = onClose)
            Box(outside.semantics { contentDescription = close })
            val colors = CorantoTheme.colors
            Column(
                Modifier
                    .fillMaxWidth()
                    .graphicsLayer { translationY = size.height * rise.value }
                    .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
                    .background(colors.bg)
                    // シートの中を押しても閉じない
                    .pointerInput(Unit) {}
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                val handle = Modifier.padding(top = 10.dp, bottom = 14.dp).size(36.dp, 4.dp)
                Box(handle.background(colors.hair, CircleShape))
                Column(Modifier.fillMaxWidth().padding(contentPadding), content = content)
            }
        }
    }
}
