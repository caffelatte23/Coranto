package io.github.caffelatte23.coranto

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.RoomDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.withTimeout

/** viewModelScope が動いたまま Main を戻すと落ちるので、止めきってから閉じる */
class TestViewModels {
    private val jobs = mutableListOf<Job>()

    fun <T : ViewModel> track(model: T) = model.also { jobs += it.viewModelScope.coroutineContext.job }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun close(
        db: RoomDatabase,
        vararg scopes: CoroutineScope,
    ) {
        runBlocking {
            withTimeout(
                10000,
            ) { (jobs + scopes.map { it.coroutineContext.job }).forEach { it.cancelAndJoin() } }
        }
        db.close()
        Dispatchers.resetMain()
    }
}
