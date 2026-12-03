package com.yatra.app.auth.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.yatra.app.auth.domain.model.AccountStatus
import com.yatra.app.auth.domain.model.AuthSession
import com.yatra.app.auth.domain.model.UserProfile
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class StoredSessionRecord(
    val session: AuthSession,
    val profile: UserProfile,
)

/**
 * Abstraction for persisting authenticated session metadata and tokens securely.
 * Raw passwords are NEVER stored by any implementation.
 */
interface SessionStorage {
    fun save(record: StoredSessionRecord)
    fun load(): StoredSessionRecord?
    fun clear()
}

class InMemorySessionStorage : SessionStorage {
    private var current: StoredSessionRecord? = null

    override fun save(record: StoredSessionRecord) {
        current = record
    }

    override fun load(): StoredSessionRecord? = current

    override fun clear() {
        current = null
    }
}

/**
 * Keystore-encrypted SharedPreferences session storage (AES-GCM-256).
 * Only tokens and non-sensitive profile display metadata are stored; passwords are never persisted.
 */
class EncryptedSessionStorage(context: Context) : SessionStorage {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun save(record: StoredSessionRecord) {
        val encryptedAccess = encrypt(record.session.accessToken)
        val encryptedRefresh = record.session.refreshToken?.let(::encrypt)
        prefs.edit()
            .putString(KEY_USER_ID, record.session.userId)
            .putString(KEY_ACCESS_TOKEN, encryptedAccess)
            .putString(KEY_REFRESH_TOKEN, encryptedRefresh)
            .putLong(KEY_EXPIRES_AT, record.session.expiresAtEpochMillis)
            .putString(KEY_FULL_NAME, record.profile.fullName)
            .putString(KEY_PHONE, record.profile.phoneNumber)
            .putString(KEY_AVATAR_URL, record.profile.avatarUrl)
            .putString(KEY_ACCOUNT_STATUS, record.profile.accountStatus.wireValue)
            .putString(KEY_EMERGENCY_CONTACT, record.profile.emergencyContact)
            .apply()
    }

    override fun load(): StoredSessionRecord? {
        val userId = prefs.getString(KEY_USER_ID, null) ?: return null
        val encryptedAccess = prefs.getString(KEY_ACCESS_TOKEN, null) ?: return null
        val accessToken = decrypt(encryptedAccess) ?: run {
            clear()
            return null
        }
        val encryptedRefresh = prefs.getString(KEY_REFRESH_TOKEN, null)
        val refreshToken = encryptedRefresh?.let(::decrypt)
        val expiresAt = prefs.getLong(KEY_EXPIRES_AT, 0L)
        val fullName = prefs.getString(KEY_FULL_NAME, null) ?: "YATRA User"
        val phone = prefs.getString(KEY_PHONE, null) ?: ""
        val avatarUrl = prefs.getString(KEY_AVATAR_URL, null)
        val status = AccountStatus.fromWireValue(prefs.getString(KEY_ACCOUNT_STATUS, null))
        val emergencyContact = prefs.getString(KEY_EMERGENCY_CONTACT, null)

        return StoredSessionRecord(
            session = AuthSession(
                userId = userId,
                accessToken = accessToken,
                refreshToken = refreshToken,
                expiresAtEpochMillis = expiresAt,
            ),
            profile = UserProfile(
                id = userId,
                fullName = fullName,
                phoneNumber = phone,
                avatarUrl = avatarUrl,
                accountStatus = status,
                emergencyContact = emergencyContact,
            ),
        )
    }

    override fun clear() {
        prefs.edit().clear().apply()
    }

    private fun getOrCreateSecretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    private fun encrypt(plainText: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
        val iv = cipher.iv
        val cipherBytes = cipher.doFinal(plainText.toByteArray(StandardCharsets.UTF_8))
        val combined = ByteArray(1 + iv.size + cipherBytes.size)
        combined[0] = iv.size.toByte()
        System.arraycopy(iv, 0, combined, 1, iv.size)
        System.arraycopy(cipherBytes, 0, combined, 1 + iv.size, cipherBytes.size)
        return Base64.encodeToString(combined, Base64.NO_WRAP)
    }

    private fun decrypt(encoded: String): String? {
        return try {
            val combined = Base64.decode(encoded, Base64.NO_WRAP)
            if (combined.size < 2) return null
            val ivSize = combined[0].toInt() and 0xFF
            if (combined.size <= 1 + ivSize) return null
            val iv = combined.copyOfRange(1, 1 + ivSize)
            val cipherBytes = combined.copyOfRange(1 + ivSize, combined.size)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateSecretKey(), GCMParameterSpec(128, iv))
            String(cipher.doFinal(cipherBytes), StandardCharsets.UTF_8)
        } catch (_: Exception) {
            null
        }
    }

    private companion object {
        const val PREFS_NAME = "yatra_secure_session"
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val KEY_ALIAS = "yatra_session_aes_key"
        const val TRANSFORMATION = "AES/GCM/NoPadding"

        const val KEY_USER_ID = "user_id"
        const val KEY_ACCESS_TOKEN = "access_token"
        const val KEY_REFRESH_TOKEN = "refresh_token"
        const val KEY_EXPIRES_AT = "expires_at"
        const val KEY_FULL_NAME = "full_name"
        const val KEY_PHONE = "phone"
        const val KEY_AVATAR_URL = "avatar_url"
        const val KEY_ACCOUNT_STATUS = "account_status"
        const val KEY_EMERGENCY_CONTACT = "emergency_contact"
    }
}
