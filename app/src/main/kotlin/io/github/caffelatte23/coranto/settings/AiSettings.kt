package io.github.caffelatte23.coranto.settings

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicSecureTextField
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldDecorator
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.caffelatte23.coranto.R
import io.github.caffelatte23.coranto.theme.CorantoTheme
import io.github.caffelatte23.coranto.ui.OutlineButton
import io.github.caffelatte23.coranto.ui.PrimaryButton
import io.github.caffelatte23.coranto.ui.Sheet
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
internal fun AiSettings(
    hasKey: Boolean,
    onSave: suspend (String) -> Unit,
) {
    var editing by remember { mutableStateOf(false) }
    val status = if (hasKey) R.string.ai_set else R.string.ai_unset
    SettingRow(stringResource(R.string.ai_key), value = stringResource(status)) { editing = true }
    if (editing) ApiKeyScreen({ editing = false }, onSave)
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
private fun Modifier.editorField(label: String) =
    fillMaxWidth()
        .border(1.dp, CorantoTheme.colors.mut, RoundedCornerShape(12.dp))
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
    Column(Modifier.padding(top = 16.dp)) {
        PrimaryButton(stringResource(R.string.ai_save), onSave, Modifier.fillMaxWidth(), enabled = enabled)
        OutlineButton(stringResource(R.string.ai_cancel), onClose, Modifier.padding(top = 8.dp).fillMaxWidth())
    }
}
