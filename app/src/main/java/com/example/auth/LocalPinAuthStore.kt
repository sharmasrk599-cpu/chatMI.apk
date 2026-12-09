package com.example.auth

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import java.security.MessageDigest
import java.security.SecureRandom

private val Context.pinAuthDataStore: DataStore<Preferences> by preferencesDataStore(name = "chatmi_pin_auth_prefs")

/**
 * Stores salted SHA-256 hashes of the user's 6-digit numeric PIN keyed by their normalized
 * username (Email ID or canonical Mobile Number) alongside their verified Google account link.
 * Never persists raw PIN digits in plaintext.
 */
class LocalPinAuthStore(private val appContext: Context) {

    private fun hashKey(normalizedIdentifier: String): Preferences.Key<String> =
        stringPreferencesKey("pin_hash_${sha256Hex(normalizedIdentifier.lowercase())}")

    private fun saltKey(normalizedIdentifier: String): Preferences.Key<String> =
        stringPreferencesKey("pin_salt_${sha256Hex(normalizedIdentifier.lowercase())}")

    private fun linkedEmailKey(normalizedIdentifier: String): Preferences.Key<String> =
        stringPreferencesKey("linked_email_${sha256Hex(normalizedIdentifier.lowercase())}")

    suspend fun hasAccount(normalizedIdentifier: String): Boolean {
        val prefs = appContext.pinAuthDataStore.data
            .catch { emit(emptyPreferences()) }
            .first()
        return !prefs[hashKey(normalizedIdentifier)].isNullOrBlank()
    }

    suspend fun savePinAccount(
        normalizedIdentifier: String,
        sixDigitPin: String,
        linkedGoogleEmail: String
    ) {
        val salt = generateSaltHex()
        val digest = sha256Hex("$salt:$normalizedIdentifier:$sixDigitPin")
        appContext.pinAuthDataStore.edit { prefs ->
            prefs[saltKey(normalizedIdentifier)] = salt
            prefs[hashKey(normalizedIdentifier)] = digest
            if (linkedGoogleEmail.isNotBlank()) {
                prefs[linkedEmailKey(normalizedIdentifier)] = linkedGoogleEmail.lowercase()
            }
        }
    }

    suspend fun verifyPin(normalizedIdentifier: String, sixDigitPin: String): Boolean {
        val prefs = appContext.pinAuthDataStore.data
            .catch { emit(emptyPreferences()) }
            .first()
        val storedHash = prefs[hashKey(normalizedIdentifier)] ?: return false
        val storedSalt = prefs[saltKey(normalizedIdentifier)] ?: return false
        val candidateHash = sha256Hex("$storedSalt:$normalizedIdentifier:$sixDigitPin")
        return constantTimeEquals(storedHash, candidateHash)
    }

    private fun generateSaltHex(): String {
        val bytes = ByteArray(16)
        SecureRandom().nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    private fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    private fun constantTimeEquals(a: String, b: String): Boolean {
        if (a.length != b.length) return false
        var diff = 0
        for (i in a.indices) {
            diff = diff or (a[i].code xor b[i].code)
        }
        return diff == 0
    }
}
