package io.github.caffelatte23.coranto.sources

import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import io.github.caffelatte23.coranto.R
import io.github.caffelatte23.coranto.ui.SnackState
import java.io.InputStream
import java.io.OutputStream

/** ファイルを選ぶ画面を開く関数を返す。取り消したら何もしない */
@Composable
fun rememberImport(onPick: (() -> InputStream?) -> Unit): () -> Unit {
    val resolver = LocalContext.current.contentResolver
    val picker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) onPick { resolver.openInputStream(uri) }
        }
    // 選ぶ画面がない端末では、開けなかったものとして知らせる
    return {
        try {
            // OPML の MIME タイプはアプリごとに違うので、絞らない
            picker.launch(arrayOf("*/*"))
        } catch (_: ActivityNotFoundException) {
            onPick { null }
        }
    }
}

@Composable
fun rememberExport(onPick: (() -> OutputStream?) -> Unit): () -> Unit {
    val resolver = LocalContext.current.contentResolver
    val picker =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/x-opml")) { uri ->
            // 同じ名前を上書きするときに、前の中身が後ろに残らないようにする
            if (uri != null) onPick { resolver.openOutputStream(uri, "wt") }
        }
    return {
        try {
            picker.launch("coranto.opml")
        } catch (_: ActivityNotFoundException) {
            onPick { null }
        }
    }
}

@Composable
fun OpmlSnack(
    notice: OpmlNotice?,
    onShow: () -> Unit,
    snack: SnackState,
) {
    val text =
        when (notice) {
            null -> null
            is OpmlNotice.Imported -> stringResource(R.string.opml_imported, notice.count)
            OpmlNotice.ImportFailed -> stringResource(R.string.opml_import_failed)
            OpmlNotice.Exported -> stringResource(R.string.opml_exported)
            OpmlNotice.ExportFailed -> stringResource(R.string.opml_export_failed)
        }
    val shown by rememberUpdatedState(onShow)
    LaunchedEffect(notice) {
        if (text != null) {
            snack.show(text)
            shown()
        }
    }
}
