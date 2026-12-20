package com.example.security

import android.content.Context
import android.net.Uri
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.example.database.VaultDao
import com.example.database.VaultItemEntity
import com.example.storage.StorageEngine
import com.example.utils.FileUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec

/**
 * Security engine providing:
 * - Android Keystore AES-256-GCM authenticated encryption (zero hardcoded keys)
 * - Salted PBKDF2WithHmacSHA256 PIN hashing & constant-time verification
 * - BiometricPrompt authentication wrapper
 * - Atomic Safe Folder vault import, decrypt-export, restore, and delete
 */
class CryptoSecurityManager(
    private val context: Context,
    private val storageEngine: StorageEngine,
    private val vaultDao: VaultDao
) {
    companion object {
        private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
        private const val VAULT_KEY_ALIAS = "nexfileo_vault_aes256_key"
        private const val AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_TAG_BITS = 128
        private const val PBKDF2_ITERATIONS = 120_000
        private const val PBKDF2_KEY_BITS = 256
    }

    private fun getOrCreateVaultKey(): SecretKey {
        val keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        val existing = keyStore.getKey(VAULT_KEY_ALIAS, null)
        if (existing is SecretKey) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
        val spec = KeyGenParameterSpec.Builder(
            VAULT_KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setRandomizedEncryptionRequired(true)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    fun hashPin(pin: String): Pair<String, String> {
        val salt = ByteArray(16)
        SecureRandom().nextBytes(salt)
        val hash = derivePbkdf2(pin, salt)
        return Base64.encodeToString(hash, Base64.NO_WRAP) to Base64.encodeToString(salt, Base64.NO_WRAP)
    }

    fun verifyPin(pin: String, storedHashBase64: String?, storedSaltBase64: String?): Boolean {
        if (storedHashBase64.isNullOrBlank() || storedSaltBase64.isNullOrBlank()) return false
        return try {
            val salt = Base64.decode(storedSaltBase64, Base64.NO_WRAP)
            val expected = Base64.decode(storedHashBase64, Base64.NO_WRAP)
            val actual = derivePbkdf2(pin, salt)
            MessageDigest.isEqual(expected, actual)
        } catch (_: Exception) {
            false
        }
    }

    private fun derivePbkdf2(pin: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(pin.toCharArray(), salt, PBKDF2_ITERATIONS, PBKDF2_KEY_BITS)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        return factory.generateSecret(spec).encoded
    }

    fun canUseBiometric(): Boolean {
        val manager = BiometricManager.from(context)
        val result = manager.canAuthenticate(
            BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.BIOMETRIC_WEAK
        )
        return result == BiometricManager.BIOMETRIC_SUCCESS
    }

    fun promptBiometric(
        activity: FragmentActivity,
        title: String,
        subtitle: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val executor = ContextCompat.getMainExecutor(activity)
        val prompt = BiometricPrompt(
            activity,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    onSuccess()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    if (errorCode != BiometricPrompt.ERROR_USER_CANCELED &&
                        errorCode != BiometricPrompt.ERROR_NEGATIVE_BUTTON
                    ) {
                        onError(errString.toString())
                    }
                }

                override fun onAuthenticationFailed() {
                    onError("Biometric not recognized. Try again or use PIN.")
                }
            }
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            .setNegativeButtonText("Use PIN")
            .build()
        prompt.authenticate(info)
    }

    suspend fun importFileToVault(sourceFile: File, deleteOriginal: Boolean = false): Result<VaultItemEntity> =
        withContext(Dispatchers.IO) {
            runCatching {
                require(sourceFile.exists() && sourceFile.isFile) { "Source file not found" }
                val id = UUID.randomUUID().toString()
                val encName = "vault_$id.enc"
                val destFile = File(storageEngine.vaultRoot, encName)
                val tempFile = File(storageEngine.vaultRoot, ".tmp_$id")
                val sha = FileUtils.computeSha256(sourceFile).orEmpty()
                val mime = FileUtils.detectMimeType(sourceFile.name)
                val cat = FileUtils.detectCategory(sourceFile.name, false).name
                val origSize = sourceFile.length()

                val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
                cipher.init(Cipher.ENCRYPT_MODE, getOrCreateVaultKey())
                val ivBase64 = Base64.encodeToString(cipher.iv, Base64.NO_WRAP)

                try {
                    FileInputStream(sourceFile).use { fis ->
                        FileOutputStream(tempFile).use { fos ->
                            val buf = ByteArray(16 * 1024)
                            var read = fis.read(buf)
                            while (read != -1) {
                                val encrypted = cipher.update(buf, 0, read)
                                if (encrypted != null) fos.write(encrypted)
                                read = fis.read(buf)
                            }
                            val finalBytes = cipher.doFinal()
                            if (finalBytes != null) fos.write(finalBytes)
                            fos.fd.sync()
                        }
                    }
                    check(tempFile.renameTo(destFile)) { "Failed finalizing encrypted file" }
                    val entity = VaultItemEntity(
                        id = id,
                        displayName = FileUtils.sanitizeFileName(sourceFile.name),
                        originalPath = sourceFile.absolutePath,
                        encryptedFileName = encName,
                        mimeType = mime,
                        category = cat,
                        originalSizeBytes = origSize,
                        ivBase64 = ivBase64,
                        sha256Hex = sha
                    )
                    vaultDao.insert(entity)
                    if (deleteOriginal) sourceFile.delete()
                    entity
                } catch (e: Exception) {
                    tempFile.delete()
                    destFile.delete()
                    throw e
                }
            }
        }

    suspend fun importUriToVault(uri: Uri): Result<VaultItemEntity> = withContext(Dispatchers.IO) {
        val temp = storageEngine.importUri(uri, File(context.cacheDir, "vault_stage").apply { mkdirs() })
            .getOrElse { return@withContext Result.failure(it) }
        try {
            importFileToVault(temp, deleteOriginal = true)
        } finally {
            temp.delete()
        }
    }

    suspend fun decryptVaultItemToFile(item: VaultItemEntity, outputFile: File): Result<File> =
        withContext(Dispatchers.IO) {
            runCatching {
                val encFile = File(storageEngine.vaultRoot, item.encryptedFileName)
                require(encFile.exists()) { "Encrypted vault blob missing" }
                val iv = Base64.decode(item.ivBase64, Base64.NO_WRAP)
                val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
                cipher.init(Cipher.DECRYPT_MODE, getOrCreateVaultKey(), GCMParameterSpec(GCM_TAG_BITS, iv))

                outputFile.parentFile?.mkdirs()
                val temp = File(outputFile.parentFile, ".dec_${System.nanoTime()}")
                try {
                    FileInputStream(encFile).use { fis ->
                        FileOutputStream(temp).use { fos ->
                            val buf = ByteArray(16 * 1024)
                            var read = fis.read(buf)
                            while (read != -1) {
                                val dec = cipher.update(buf, 0, read)
                                if (dec != null) fos.write(dec)
                                read = fis.read(buf)
                            }
                            val finalBytes = cipher.doFinal()
                            if (finalBytes != null) fos.write(finalBytes)
                            fos.fd.sync()
                        }
                    }
                    check(temp.renameTo(outputFile)) { "Failed finalizing decrypted file" }
                    outputFile
                } catch (e: Exception) {
                    temp.delete()
                    throw e
                }
            }
        }

    suspend fun restoreVaultItem(item: VaultItemEntity): Result<File> = withContext(Dispatchers.IO) {
        val targetDir = when (item.category) {
            "IMAGES" -> storageEngine.imagesDir
            "VIDEOS" -> storageEngine.videosDir
            "AUDIO" -> storageEngine.audioDir
            "DOCUMENTS", "CODE" -> storageEngine.documentsDir
            else -> storageEngine.downloadsDir
        }
        val dest = FileUtils.uniqueTargetFile(targetDir, item.displayName)
        val result = decryptVaultItemToFile(item, dest)
        if (result.isSuccess) {
            File(storageEngine.vaultRoot, item.encryptedFileName).delete()
            vaultDao.deleteById(item.id)
        }
        result
    }

    suspend fun deleteVaultItem(item: VaultItemEntity) = withContext(Dispatchers.IO) {
        File(storageEngine.vaultRoot, item.encryptedFileName).delete()
        vaultDao.deleteById(item.id)
    }
}
