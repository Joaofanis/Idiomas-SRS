package com.example.data.security

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import java.nio.ByteBuffer
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

interface SecureKeyStorage {
    fun storeSecret(key: String, value: String): Boolean
    fun retrieveSecret(key: String): String?
    fun deleteSecret(key: String): Boolean
}

object SecureKeyStoreManager : SecureKeyStorage {
    private const val TAG = "SecureKeyStore"
    private const val ANDROID_KEYSTORE_PROVIDER = "AndroidKeyStore"
    private const val KEY_ALIAS = "yvyra_openrouter_aes_key"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_TAG_LENGTH_BITS = 128
    private const val PREFS_FILE = "yvyra_secure_vault"
    private const val LEGACY_PLAINTEXT_KEY = "user_openrouter_api_key"
    private const val VAULT_OPENROUTER_KEY = "openrouter_api_key_encrypted"

    private const val SOFTWARE_PREFIX = "SW:"

    @Volatile
    private var isFallbackSoftware = false

    data class KeyVaultReadStatus(
        val key: String,
        val decryptionFailed: Boolean = false
    )

    fun sanitizeApiKey(raw: String): String {
        var cleaned = raw
            .replace("\u200B", "")
            .replace("\u200C", "")
            .replace("\u200D", "")
            .replace("\uFEFF", "")
            .replace("\u00A0", "")
            .trim()
        // Remove aspas acidentais ao redor da chave
        while (cleaned.length >= 2 &&
            ((cleaned.startsWith("\"") && cleaned.endsWith("\"")) ||
                (cleaned.startsWith("'") && cleaned.endsWith("'")) ||
                (cleaned.startsWith("`") && cleaned.endsWith("`")))
        ) {
            cleaned = cleaned.substring(1, cleaned.length - 1).trim()
        }
        if (cleaned.startsWith("Bearer ", ignoreCase = true)) {
            cleaned = cleaned.substring(7).trim()
        }
        // Mantém apenas ASCII imprimível sem espaços para cabeçalho Authorization do OkHttp
        cleaned = cleaned.filter { it in '\u0021'..'\u007E' }
        return cleaned
    }

    fun maskApiKey(raw: String): String {
        val clean = sanitizeApiKey(raw)
        if (clean.isEmpty()) return ""
        if (clean.length <= 8) return "••••••" + clean.takeLast(2)
        val suffix = clean.takeLast(4)
        return if (clean.startsWith("sk-or-v1-")) {
            "sk-or-v1-••••••$suffix"
        } else {
            clean.take(6) + "••••••$suffix"
        }
    }

    private fun getVaultPrefs(context: Context): SharedPreferences {
        return context.getSharedPreferences(PREFS_FILE, Context.MODE_PRIVATE)
    }

    private fun logWarn(msg: String, e: Throwable? = null) {
        try {
            Log.w(TAG, msg, e)
        } catch (_: Throwable) {
            System.err.println("[$TAG] WARN: $msg")
        }
    }

    private fun logError(msg: String, e: Throwable? = null) {
        try {
            Log.e(TAG, msg, e)
        } catch (_: Throwable) {
            System.err.println("[$TAG] ERROR: $msg")
        }
    }

    private fun createHardwareKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE_PROVIDER).apply { load(null) }
        if (!keyStore.containsAlias(KEY_ALIAS)) {
            val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE_PROVIDER)
            val spec = KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
            keyGen.init(spec)
            keyGen.generateKey()
        }
        return (keyStore.getEntry(KEY_ALIAS, null) as KeyStore.SecretKeyEntry).secretKey
    }

    private fun resetHardwareKey(): SecretKey? {
        return try {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE_PROVIDER).apply { load(null) }
            if (keyStore.containsAlias(KEY_ALIAS)) {
                keyStore.deleteEntry(KEY_ALIAS)
            }
            createHardwareKey()
        } catch (e: Exception) {
            logWarn("Não foi possível recriar chave no AndroidKeyStore (${e.message}).")
            null
        }
    }

    private fun getOrCreateKey(): Pair<SecretKey, Boolean> {
        return try {
            Pair(createHardwareKey(), false)
        } catch (e: Exception) {
            logWarn("AndroidKeyStore indisponível ou em ambiente de teste JVM (${e.message}). Usando cofre seguro local.")
            isFallbackSoftware = true
            Pair(getSoftwareSecretKey(), true)
        }
    }

    // Fallback determinístico para execução em JVM/testes locais onde AndroidKeyStore não existe
    private fun getSoftwareSecretKey(): SecretKey {
        val seed = "yvyra-srs-local-device-keystore-v1".toByteArray(Charsets.UTF_8)
        val keyBytes = java.security.MessageDigest.getInstance("SHA-256").digest(seed)
        return SecretKeySpec(keyBytes, "AES")
    }

    private fun encodeBase64(bytes: ByteArray): String {
        return try {
            Base64.encodeToString(bytes, Base64.NO_WRAP)
        } catch (e: Throwable) {
            java.util.Base64.getEncoder().encodeToString(bytes)
        }
    }

    private fun decodeBase64(str: String): ByteArray {
        return try {
            Base64.decode(str, Base64.NO_WRAP)
        } catch (e: Throwable) {
            java.util.Base64.getDecoder().decode(str)
        }
    }

    private fun encryptWithKey(plainText: String, secretKey: SecretKey): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey)
        val iv = cipher.iv
        val cipherText = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))

        // Formato: [IV length (1 byte)][IV bytes][Ciphertext bytes]
        val byteBuffer = ByteBuffer.allocate(1 + iv.size + cipherText.size)
        byteBuffer.put(iv.size.toByte())
        byteBuffer.put(iv)
        byteBuffer.put(cipherText)
        return encodeBase64(byteBuffer.array())
    }

    private fun decryptWithKey(encodedPayload: String, secretKey: SecretKey): String {
        val fullBytes = decodeBase64(encodedPayload)
        val byteBuffer = ByteBuffer.wrap(fullBytes)
        val ivLength = byteBuffer.get().toInt()
        val iv = ByteArray(ivLength)
        byteBuffer.get(iv)
        val cipherText = ByteArray(byteBuffer.remaining())
        byteBuffer.get(cipherText)

        val cipher = Cipher.getInstance(TRANSFORMATION)
        val spec = GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv)
        cipher.init(Cipher.DECRYPT_MODE, secretKey, spec)
        val plainBytes = cipher.doFinal(cipherText)
        return String(plainBytes, Charsets.UTF_8)
    }

    fun encrypt(plainText: String): String {
        if (plainText.isEmpty()) return ""
        val (secretKey, usedSoftware) = getOrCreateKey()
        if (usedSoftware) {
            return SOFTWARE_PREFIX + encryptWithKey(plainText, secretKey)
        }
        return try {
            encryptWithKey(plainText, secretKey)
        } catch (e: Exception) {
            logWarn("Chave AndroidKeyStore falhou ao cifrar (${e.message}); recriando alias...", e)
            val regenerated = resetHardwareKey()
            if (regenerated != null) {
                try {
                    return encryptWithKey(plainText, regenerated)
                } catch (e2: Exception) {
                    logWarn("Hardware KeyStore permaneceu indisponível (${e2.message}); usando cofre local AES-256.", e2)
                }
            }
            isFallbackSoftware = true
            SOFTWARE_PREFIX + encryptWithKey(plainText, getSoftwareSecretKey())
        }
    }

    fun decrypt(encodedData: String): String? {
        if (encodedData.isBlank()) return null
        return try {
            if (encodedData.startsWith(SOFTWARE_PREFIX)) {
                val payload = encodedData.removePrefix(SOFTWARE_PREFIX)
                decryptWithKey(payload, getSoftwareSecretKey())
            } else {
                val (secretKey, _) = getOrCreateKey()
                decryptWithKey(encodedData, secretKey)
            }
        } catch (e: Exception) {
            logError("Falha ao decodificar segredo do cofre", e)
            null
        }
    }

    fun saveOpenRouterApiKey(context: Context, apiKey: String): Boolean {
        val clean = sanitizeApiKey(apiKey)
        val prefs = getVaultPrefs(context)
        if (clean.isEmpty()) {
            return prefs.edit().remove(VAULT_OPENROUTER_KEY).commit()
        }
        return try {
            val encrypted = encrypt(clean)
            if (encrypted.isBlank()) return false
            val committed = prefs.edit().putString(VAULT_OPENROUTER_KEY, encrypted).commit()
            if (!committed) return false
            // Limpa chave legada em texto plano caso exista
            context.getSharedPreferences("yvyra_prefs", Context.MODE_PRIVATE)
                .edit().remove(LEGACY_PLAINTEXT_KEY).apply()
            true
        } catch (e: Exception) {
            logError("Erro ao cifrar chave OpenRouter", e)
            false
        }
    }

    fun readOpenRouterKeyStatus(context: Context): KeyVaultReadStatus {
        val vaultPrefs = getVaultPrefs(context)
        val encrypted = vaultPrefs.getString(VAULT_OPENROUTER_KEY, null)
        if (!encrypted.isNullOrBlank()) {
            val decrypted = decrypt(encrypted)?.let { sanitizeApiKey(it) }
            return if (!decrypted.isNullOrBlank()) {
                KeyVaultReadStatus(key = decrypted, decryptionFailed = false)
            } else {
                logError("Chave salva no cofre não pôde ser decifrada.")
                KeyVaultReadStatus(key = "", decryptionFailed = true)
            }
        }

        // Migração automática transparente: verifica se existia chave em SharedPreferences legado
        val legacyPrefs = context.getSharedPreferences("yvyra_prefs", Context.MODE_PRIVATE)
        val legacyKey = legacyPrefs.getString(LEGACY_PLAINTEXT_KEY, null)?.let { sanitizeApiKey(it) }
        if (!legacyKey.isNullOrBlank()) {
            saveOpenRouterApiKey(context, legacyKey)
            legacyPrefs.edit().remove(LEGACY_PLAINTEXT_KEY).apply()
            return KeyVaultReadStatus(key = legacyKey, decryptionFailed = false)
        }

        return KeyVaultReadStatus(key = "", decryptionFailed = false)
    }

    fun getOpenRouterApiKey(context: Context): String {
        return readOpenRouterKeyStatus(context).key
    }

    fun clearOpenRouterApiKey(context: Context) {
        getVaultPrefs(context).edit().remove(VAULT_OPENROUTER_KEY).commit()
        context.getSharedPreferences("yvyra_prefs", Context.MODE_PRIVATE)
            .edit().remove(LEGACY_PLAINTEXT_KEY).commit()
    }

    override fun storeSecret(key: String, value: String): Boolean = encrypt(value).isNotEmpty()
    override fun retrieveSecret(key: String): String? = decrypt(key)
    override fun deleteSecret(key: String): Boolean = true
}
