package io.github.caffelatte23.coranto.sources

import android.content.Intent
import android.os.BadParcelableException
import io.github.caffelatte23.coranto.data.feed.sharedUrl

private const val LONGEST = 2048

/** 共有で開いたのでなければ null。URL が取り出せなければ空文字（入力欄が空の追加画面を開く） */
fun sharedInput(intent: Intent): String? {
    if (intent.action != Intent.ACTION_SEND) return null
    // 外から来る値なので、読めなくても落とさない
    val text =
        try {
            intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()
        } catch (_: BadParcelableException) {
            null
        }
    return text?.let(::sharedUrl)?.takeIf { it.length <= LONGEST }.orEmpty()
}
