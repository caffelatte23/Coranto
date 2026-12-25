package io.github.caffelatte23.coranto.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicSecureTextField
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldDecorator
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.foundation.text.input.maxLengthTrim
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.caffelatte23.coranto.R
import io.github.caffelatte23.coranto.data.Settings
import io.github.caffelatte23.coranto.data.digest.StopReason
import io.github.caffelatte23.coranto.theme.CorantoTheme
import io.github.caffelatte23.coranto.ui.Sheet
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private const val LIMIT = 500

private enum class Editor { Enable, Key, Interest }

@Composable
internal fun AiSettings(
    settings: Settings,
    hasKey: Boolean,
    onToggle: (Boolean) -> Unit,
    onInterest: (String) -> Unit,
    reason: StopReason? = null,
    onSave: suspend (String, Boolean) -> Unit,
) {
    var editor by remember { mutableStateOf<Editor?>(null) }

    SwitchRow(stringResource(R.string.ai_digest), settings.aiOn && hasKey, { on ->
        if (on && !hasKey) editor = Editor.Enable else onToggle(on)
    })
    if (reason != null) FailureNote(reason)
    val status = if (hasKey) R.string.ai_set else R.string.ai_unset
    ValueRow(stringResource(R.string.ai_key), stringResource(status), { editor = Editor.Key })
    ValueRow(stringResource(R.string.ai_interest), "", { editor = Editor.Interest }, note = settings.interest)
    val close = { editor = null }
    when (editor) {
        Editor.Enable, Editor.Key -> {
            ApiKeyScreen(close) { value ->
                onSave(value, editor == Editor.Enable)
            }
        }

        Editor.Interest -> {
            InterestScreen(settings.interest, close, onInterest)
        }

        null -> {}
    }
}

@Composable
private fun FailureNote(reason: StopReason) {
    val message =
        when (reason) {
            StopReason.Key -> R.string.ai_check_key
            StopReason.Billing -> R.string.ai_check_billing
            StopReason.Bad -> R.string.ai_check_limit
        }
    BasicText(
        stringResource(message),
        Modifier.padding(vertical = 8.dp),
        CorantoTheme.type.meta.copy(color = CorantoTheme.colors.ink, fontSize = 13.sp, lineHeight = 21.sp),
    )
}

@Composable
private fun ApiKeyScreen(
    onClose: () -> Unit,
    save: suspend (String) -> Unit,
) {
    val field = remember { TextFieldState() }
    val scope = rememberCoroutineScope()
    var saving by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    val dismiss = { if (!saving) onClose() }
    Sheet(dismiss, secure = true) {
        val colors = CorantoTheme.colors
        val label = stringResource(R.string.ai_key)
        EditorTitle(label)
        BasicSecureTextField(
            state = field,
            modifier = Modifier.editorField(label),
            decorator = padded,
            enabled = !saving,
            textStyle = CorantoTheme.type.meta.copy(color = colors.ink, fontSize = 16.sp),
            cursorBrush = SolidColor(colors.ink),
            textObfuscationMode = TextObfuscationMode.Hidden,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
        )
        if (failed) {
            BasicText(
                stringResource(R.string.ai_failed),
                style = CorantoTheme.type.meta.copy(color = colors.ink),
            )
        }
        EditorButtons(dismiss, !saving && field.text.isNotBlank()) {
            saving = true
            scope.launch {
                runCatching { save(field.text.toString()) }.onSuccess { onClose() }.onFailure {
                    if (it is CancellationException || it is Error) throw it
                    failed = true
                    saving = false
                }
            }
        }
    }
}

@Composable
private fun InterestScreen(
    initial: String,
    onClose: () -> Unit,
    save: (String) -> Unit,
) {
    val field = remember { TextFieldState(initial) }
    Sheet(onClose) {
        val colors = CorantoTheme.colors
        val label = stringResource(R.string.ai_interest)
        EditorTitle(label)
        BasicTextField(
            state = field,
            modifier = Modifier.editorField(label),
            decorator = padded,
            textStyle = CorantoTheme.type.meta.copy(color = colors.ink, fontSize = 16.sp),
            cursorBrush = SolidColor(colors.ink),
            lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 3, maxHeightInLines = 6),
            inputTransformation = InputTransformation.maxLengthTrim(LIMIT),
        )
        BasicText("${field.text.length} / $LIMIT", style = CorantoTheme.type.meta.copy(color = colors.mut))
        EditorButtons(onClose, true) {
            save(field.text.toString())
            onClose()
        }
    }
}

@Composable
private fun Modifier.editorField(label: String) =
    fillMaxWidth()
        .border(2.dp, CorantoTheme.colors.ink)
        .semantics { contentDescription = label }

private val padded = TextFieldDecorator { inner -> Box(Modifier.padding(14.dp)) { inner() } }

@Composable
private fun EditorTitle(title: String) {
    BasicText(title, Modifier.padding(bottom = 12.dp), CorantoTheme.type.section.copy(color = CorantoTheme.colors.ink))
}

@Composable
private fun EditorButtons(
    onClose: () -> Unit,
    enabled: Boolean,
    onSave: () -> Unit,
) {
    val colors = CorantoTheme.colors
    Row(Modifier.fillMaxWidth().padding(top = 16.dp), Arrangement.spacedBy(12.dp)) {
        Box(
            Modifier.weight(1f).heightIn(min = 52.dp).clickable(role = Role.Button, onClick = onClose),
            Alignment.Center,
        ) {
            BasicText(stringResource(R.string.ai_cancel), style = CorantoTheme.type.tile.copy(color = colors.ink))
        }
        Box(
            Modifier
                .weight(1f)
                .heightIn(min = 52.dp)
                .background(if (enabled) colors.ink else colors.mut)
                .clickable(enabled, role = Role.Button, onClick = onSave),
            Alignment.Center,
        ) {
            BasicText(stringResource(R.string.ai_save), style = CorantoTheme.type.tile.copy(color = colors.bg))
        }
    }
}
