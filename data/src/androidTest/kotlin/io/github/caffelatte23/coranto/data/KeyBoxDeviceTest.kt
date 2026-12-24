package io.github.caffelatte23.coranto.data

import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

class KeyBoxDeviceTest {
    @Test fun reopensWithAndroidKeystore() =
        runBlocking {
            val dir = InstrumentationRegistry.getInstrumentation().targetContext.noBackupFilesDir
            val file = File(dir, "api_key")
            val box = KeyBox(file, ::keystoreKey)
            try {
                box.save("device-test")
                assertEquals("device-test", KeyBox(file, ::keystoreKey).load())
            } finally {
                box.clear()
            }
        }
}
