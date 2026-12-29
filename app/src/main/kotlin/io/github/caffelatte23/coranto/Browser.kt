package io.github.caffelatte23.coranto

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.browser.customtabs.CustomTabsIntent
import androidx.core.net.toUri

/** 記事を元のサイトで開く。外から来た URL は http と https だけを受け付ける */
fun openArticle(
    context: Context,
    url: String,
    dark: Boolean,
) {
    val uri = url.toUri()
    if (!uri.web()) return
    val scheme = if (dark) CustomTabsIntent.COLOR_SCHEME_DARK else CustomTabsIntent.COLOR_SCHEME_LIGHT
    val tab =
        CustomTabsIntent
            .Builder()
            .setColorScheme(scheme)
            .setShowTitle(true)
            .build()
    try {
        tab.launchUrl(context, uri)
    } catch (_: ActivityNotFoundException) {
        context.chooseViewer(uri)
    }
}

/** 記事を既定のブラウザで開く */
fun openInBrowser(
    context: Context,
    url: String,
) {
    val uri = url.toUri()
    if (!uri.web()) return
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, uri))
    } catch (_: ActivityNotFoundException) {
        context.chooseViewer(uri)
    }
}

private fun Uri.web() = scheme == "https" || scheme == "http"

private fun Context.chooseViewer(uri: Uri) = startActivity(Intent.createChooser(Intent(Intent.ACTION_VIEW, uri), null))
