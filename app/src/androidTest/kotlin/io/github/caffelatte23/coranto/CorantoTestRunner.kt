package io.github.caffelatte23.coranto

import android.app.Application
import android.content.Context
import androidx.test.runner.AndroidJUnitRunner

class CorantoTestRunner : AndroidJUnitRunner() {
    override fun newApplication(
        cl: ClassLoader,
        className: String,
        context: Context,
    ): Application = super.newApplication(cl, CorantoApplication::class.java.name, context)
}
