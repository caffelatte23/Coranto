package io.github.caffelatte23.coranto.reader

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import io.github.caffelatte23.coranto.R

fun Context.talkIntent(
    title: String,
    url: String,
): Intent =
    Intent(Intent.ACTION_SEND)
        .setType("text/plain")
        .putExtra(Intent.EXTRA_TEXT, getString(R.string.claude_text, title, url))

fun talkToClaude(
    context: Context,
    title: String,
    url: String,
) {
    val send = context.talkIntent(title, url)
    try {
        context.startActivity(Intent(send).setPackage("com.anthropic.claude"))
    } catch (_: ActivityNotFoundException) {
        context.startActivity(Intent.createChooser(send, null))
    }
}
