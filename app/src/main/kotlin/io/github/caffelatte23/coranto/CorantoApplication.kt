package io.github.caffelatte23.coranto

import android.app.Application

class CorantoApplication : Application() {
    val container by lazy { Container(this) }
}
