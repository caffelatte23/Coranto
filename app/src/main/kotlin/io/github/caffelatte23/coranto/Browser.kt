package io.github.caffelatte23.coranto

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.browser.customtabs.CustomTabsIntent
import androidx.core.net.toUri

/** 記事を元のサイトで開く。外から来た URL は http と https だけを受け付ける */
fun openArticle(
    context: Context,
    url: String,
    dark: Boolean,
) {
    val uri = url.toUri()
    if (uri.scheme != "https" && uri.scheme != "http") return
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
        context.startActivity(Intent.createChooser(Intent(Intent.ACTION_VIEW, uri), null))
    }
}
