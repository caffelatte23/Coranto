package io.github.caffelatte23.coranto

import android.app.Application
import io.github.caffelatte23.coranto.data.sync.SyncHost
import io.github.caffelatte23.coranto.data.sync.SyncRunner

open class CorantoApplication :
    Application(),
    SyncHost {
    val container by lazy { Container(this) }
    override val syncRunner: SyncRunner get() = container.syncRunner
}
