package io.github.caffelatte23.coranto

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import androidx.lifecycle.compose.LifecycleResumeEffect
import io.github.caffelatte23.coranto.theme.CorantoTheme
import io.github.caffelatte23.coranto.ui.Sheet

private const val ASKED = "asked"

internal class NotificationPermission(
    val blocked: Boolean,
    val request: () -> Unit,
)

private fun Context.blocked(): Boolean {
    val manager = getSystemService(NotificationManager::class.java)
    val disabled = manager.getNotificationChannel(CHANNEL)?.importance == NotificationManager.IMPORTANCE_NONE
    val asked = getSharedPreferences(CHANNEL, Context.MODE_PRIVATE).getBoolean(ASKED, false)
    val denied =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
    return disabled || if (denied) asked else !manager.areNotificationsEnabled()
}

@Composable
internal fun rememberNotificationPermission(): NotificationPermission {
    val context = LocalContext.current
    val prefs = remember(context) { context.getSharedPreferences(CHANNEL, Context.MODE_PRIVATE) }
    var blocked by remember { mutableStateOf(context.blocked()) }
    var explain by rememberSaveable { mutableStateOf(false) }
    val launcher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            blocked = !granted || context.blocked()
        }
    LifecycleResumeEffect(context) {
        blocked = context.blocked()
        onPauseOrDispose {}
    }
    if (explain) {
        ExplainNotifications { allow ->
            explain = false
            prefs.edit { putBoolean(ASKED, true) }
            if (allow && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                blocked = true
            }
        }
    }
    return NotificationPermission(blocked) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !prefs.getBoolean(ASKED, false) &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            explain = true
        }
    }
}

@Composable
private fun ExplainNotifications(answer: (Boolean) -> Unit) {
    val colors = CorantoTheme.colors
    Sheet({ answer(false) }) {
        BasicText(stringResource(R.string.notice_label), style = CorantoTheme.type.section.copy(color = colors.ink))
        BasicText(
            stringResource(R.string.notice_reason),
            Modifier.padding(vertical = 16.dp),
            CorantoTheme.type.body.copy(color = colors.ink),
        )
        Box(
            Modifier.fillMaxWidth().heightIn(min = 52.dp).background(colors.ink).clickable(role = Role.Button) {
                answer(true)
            },
            Alignment.Center,
        ) {
            BasicText(stringResource(R.string.notice_allow), style = CorantoTheme.type.tile.copy(color = colors.bg))
        }
        Box(
            Modifier.fillMaxWidth().heightIn(min = 52.dp).clickable(role = Role.Button) { answer(false) },
            Alignment.Center,
        ) {
            BasicText(stringResource(R.string.notice_later), style = CorantoTheme.type.tile.copy(color = colors.ink))
        }
    }
}

@Composable
internal fun NotificationSettingsLink(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    BasicText(
        stringResource(R.string.notice_settings),
        modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(role = Role.Button) {
                context.startActivity(
                    Intent(
                        Settings.ACTION_APP_NOTIFICATION_SETTINGS,
                    ).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
                )
            }.padding(vertical = 12.dp),
        CorantoTheme.type.tile.copy(color = CorantoTheme.colors.ink),
    )
}
