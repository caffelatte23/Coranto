package io.github.caffelatte23.coranto.data

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.GeneralSecurityException
import java.security.KeyStore
import java.security.ProviderException
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

private const val ALIAS = "api_key"
private const val PROVIDER = "AndroidKeyStore"
private const val BITS = 256
private const val TRANSFORMATION = "AES/GCM/NoPadding"
private const val IV = 12
private const val TAG = 128

@Synchronized
fun keystoreKey(): SecretKey {
    val store = KeyStore.getInstance(PROVIDER).apply { load(null) }
    val existing = store.getKey(ALIAS, null) as? SecretKey
    if (existing != null) return existing
    val spec =
        KeyGenParameterSpec
            .Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(BITS)
            .build()
    return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, PROVIDER).apply { init(spec) }.generateKey()
}

class KeyBox(
    private val file: File,
    private val key: () -> SecretKey,
) {
    private val mutex = Mutex()
    private val present = MutableStateFlow(file.isFile)
    val hasKey = present.asStateFlow()

    suspend fun save(value: String) =
        withContext(Dispatchers.IO) {
            val trimmed = value.trim()
            require(trimmed.isNotEmpty())
            mutex.withLock {
                val cipher = Cipher.getInstance(TRANSFORMATION)
                cipher.init(Cipher.ENCRYPT_MODE, key())
                check(cipher.iv.size == IV)
                val bytes = cipher.iv + cipher.doFinal(trimmed.toByteArray())
                val temp = File.createTempFile("api", ".tmp", file.absoluteFile.parentFile)
                try {
                    temp.writeBytes(bytes)
                    Files.move(
                        temp.toPath(),
                        file.toPath(),
                        StandardCopyOption.ATOMIC_MOVE,
                        StandardCopyOption.REPLACE_EXISTING,
                    )
                    present.value = true
                } finally {
                    Files.deleteIfExists(temp.toPath())
                }
            }
        }

    suspend fun load(): String? =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                val value =
                    try {
                        if (file.isFile) decrypt(file.readBytes()) else null
                    } catch (_: GeneralSecurityException) {
                        null
                    } catch (_: ProviderException) {
                        null
                    } catch (_: IOException) {
                        null
                    }
                if (value == null) remove()
                value
            }
        }

    private fun decrypt(bytes: ByteArray): String? {
        if (bytes.size <= IV + TAG / Byte.SIZE_BITS) return null
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(TAG, bytes, 0, IV))
        return cipher.doFinal(bytes, IV, bytes.size - IV).decodeToString()
    }

    suspend fun clear() = withContext(Dispatchers.IO) { mutex.withLock { remove() } }

    private fun remove() {
        Files.deleteIfExists(file.toPath())
        present.value = false
    }
}
