package io.github.caffelatte23.coranto

import androidx.work.Configuration
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.WorkManagerTestInitHelper
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.rules.ExternalResource
import org.robolectric.RuntimeEnvironment

/** はじめにを終えた状態でアプリを動かすテストは、設定を直接書かずにこれを使う */
class OnboardedRule : ExternalResource() {
    private var started = false

    fun finishOnboarding() {
        val app = RuntimeEnvironment.getApplication() as CorantoApplication
        val config = Configuration.Builder().setExecutor(SynchronousExecutor()).build()
        WorkManagerTestInitHelper.initializeTestWorkManager(app, config)
        started = true
        val store = app.container.settingStore
        runBlocking { store.update { it.copy(onboarded = true) } }
        // 起動処理が書き込みのあとに設定を読む順番を、ここで必ず通す
        ensureSync(app, runBlocking { store.settings.first() })
    }

    override fun after() {
        if (started) WorkManagerTestInitHelper.closeWorkDatabase()
    }
}
