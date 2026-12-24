package io.github.caffelatte23.coranto

import io.github.caffelatte23.coranto.data.body.BodyLoader
import io.github.caffelatte23.coranto.data.db.Article
import io.github.caffelatte23.coranto.data.db.ArticleDao
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** 直前の操作を、前の read_at と saved_at に戻す */
fun interface Undo {
    suspend fun run()
}

/** 保存と既読。画面を閉じても途中で止まらないように、[scope] で動かす */
class ArticleActions(
    private val articles: ArticleDao,
    private val bodies: BodyLoader,
    private val scope: CoroutineScope,
    private val clock: () -> Long,
) {
    /** 保存し直した記事は「これから」に入れるので、read_at を空にする。本文の取得は待たない */
    suspend fun save(
        id: Long,
        on: Boolean,
    ): Undo {
        val undo = change(id) { if (on) null to clock() else it.readAt to null }
        if (on) scope.launch { bodies.ensure(id) }
        return undo
    }

    suspend fun read(
        id: Long,
        on: Boolean,
    ): Undo = change(id) { (if (on) clock() else null) to it.savedAt }

    /** 読み終えた。すでに読んでいれば、その日時を残す */
    suspend fun finish(id: Long): Undo = change(id) { (it.readAt ?: clock()) to it.savedAt }

    /** あとで読むから外す。読んだ記録は残す */
    suspend fun remove(id: Long): Undo = change(id) { it.readAt to null }

    /** [next] は新しい read_at と saved_at */
    private suspend fun change(
        id: Long,
        next: (Article) -> Pair<Long?, Long?>,
    ): Undo =
        scope
            .async {
                val before = articles.byId(id).first() ?: return@async Undo {}
                val (readAt, savedAt) = next(before)
                if (readAt != before.readAt || savedAt != before.savedAt) articles.setMarks(id, readAt, savedAt)
                Undo { scope.async { articles.setMarks(id, before.readAt, before.savedAt) }.await() }
            }.await()
}
