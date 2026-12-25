package io.github.caffelatte23.coranto.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy
import io.github.caffelatte23.coranto.R
import io.github.caffelatte23.coranto.theme.CorantoTheme

/** 下から出すシート。別の窓なので、戻るボタンで閉じ、下の画面は読み上げない */
@Composable
fun Sheet(
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    secure: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val policy = if (secure) SecureFlagPolicy.SecureOn else SecureFlagPolicy.Inherit
    Dialog(onClose, DialogProperties(usePlatformDefaultWidth = false, securePolicy = policy)) {
        val close = stringResource(R.string.sheet_close)
        Box(modifier.fillMaxSize().safeDrawingPadding(), Alignment.BottomCenter) {
            // 外側を押しても閉じる
            val outside = Modifier.fillMaxSize().clickable(null, null, role = Role.Button, onClick = onClose)
            Box(outside.semantics { contentDescription = close })
            val colors = CorantoTheme.colors
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(colors.bg)
                    // シートの中を押しても閉じない
                    .pointerInput(Unit) {}
                    .verticalScroll(rememberScrollState()),
            ) {
                Box(Modifier.fillMaxWidth().height(3.dp).background(colors.ink))
                Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 16.dp), content = content)
            }
        }
    }
}
