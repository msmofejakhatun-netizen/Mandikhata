package com.example.data.auth

import android.content.Context
import android.util.Base64
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.SupabaseSession
import com.example.data.model.UserRole
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.security.MessageDigest
import java.security.SecureRandom

private val Context.mandiAuthDataStore by preferencesDataStore(name = "mandikhata_supabase_auth")

data class RuntimeSupabaseCredentials(
    val url: String = "",
    val anonKey: String = ""
)

class SessionStore(private val context: Context) {

    private object Keys {
        val ACCESS_TOKEN = stringPreferencesKey("access_token")
        val REFRESH_TOKEN = stringPreferencesKey("refresh_token")
        val EXPIRES_AT = longPreferencesKey("expires_at")
        val USER_ID = stringPreferencesKey("user_id")
        val EMAIL = stringPreferencesKey("email")
        val FULL_NAME = stringPreferencesKey("full_name")
        val AVATAR_URL = stringPreferencesKey("avatar_url")
        val USER_ROLE = stringPreferencesKey("user_role")
        val CUSTOMER_ID = stringPreferencesKey("customer_id")
        val PKCE_VERIFIER = stringPreferencesKey("pkce_verifier")
        val CUSTOM_SUPABASE_URL = stringPreferencesKey("custom_supabase_url")
        val CUSTOM_SUPABASE_ANON_KEY = stringPreferencesKey("custom_supabase_anon_key")
        val ONLINE_ORDER_ENABLED = booleanPreferencesKey("online_order_enabled")
        val ALERTED_ORDER_IDS = stringPreferencesKey("alerted_order_ids")
    }

    val sessionFlow: Flow<SupabaseSession?> = context.mandiAuthDataStore.data.map { prefs ->
        val token = prefs[Keys.ACCESS_TOKEN]
        val refresh = prefs[Keys.REFRESH_TOKEN]
        val userId = prefs[Keys.USER_ID]
        if (token.isNullOrBlank() || refresh.isNullOrBlank() || userId.isNullOrBlank()) {
            null
        } else {
            val savedRole = runCatching {
                UserRole.valueOf(prefs[Keys.USER_ROLE].orEmpty())
            }.getOrDefault(UserRole.WHOLESALER)
            SupabaseSession(
                accessToken = token,
                refreshToken = refresh,
                expiresAtEpochSec = prefs[Keys.EXPIRES_AT] ?: 0L,
                userId = userId,
                email = prefs[Keys.EMAIL].orEmpty(),
                fullName = prefs[Keys.FULL_NAME].orEmpty(),
                avatarUrl = prefs[Keys.AVATAR_URL]?.takeIf { it.isNotBlank() },
                role = savedRole,
                customerId = prefs[Keys.CUSTOMER_ID]?.takeIf { it.isNotBlank() }
            )
        }
    }

    val customCredentialsFlow: Flow<RuntimeSupabaseCredentials> = context.mandiAuthDataStore.data.map { prefs ->
        RuntimeSupabaseCredentials(
            url = prefs[Keys.CUSTOM_SUPABASE_URL].orEmpty(),
            anonKey = prefs[Keys.CUSTOM_SUPABASE_ANON_KEY].orEmpty()
        )
    }

    suspend fun getCustomCredentials(): RuntimeSupabaseCredentials = customCredentialsFlow.first()

    suspend fun saveCustomCredentials(url: String, anonKey: String) {
        context.mandiAuthDataStore.edit { prefs ->
            prefs[Keys.CUSTOM_SUPABASE_URL] = url.trim().trimEnd('/')
            prefs[Keys.CUSTOM_SUPABASE_ANON_KEY] = anonKey.trim()
        }
    }

    suspend fun clearCustomCredentials() {
        context.mandiAuthDataStore.edit { prefs ->
            prefs.remove(Keys.CUSTOM_SUPABASE_URL)
            prefs.remove(Keys.CUSTOM_SUPABASE_ANON_KEY)
        }
    }

    suspend fun getSession(): SupabaseSession? = sessionFlow.first()

    suspend fun saveSession(session: SupabaseSession) {
        context.mandiAuthDataStore.edit { prefs ->
            prefs[Keys.ACCESS_TOKEN] = session.accessToken
            prefs[Keys.REFRESH_TOKEN] = session.refreshToken
            prefs[Keys.EXPIRES_AT] = session.expiresAtEpochSec
            prefs[Keys.USER_ID] = session.userId
            prefs[Keys.EMAIL] = session.email
            prefs[Keys.FULL_NAME] = session.fullName
            if (session.avatarUrl != null) {
                prefs[Keys.AVATAR_URL] = session.avatarUrl
            } else {
                prefs.remove(Keys.AVATAR_URL)
            }
            prefs[Keys.USER_ROLE] = session.role.name
            if (session.customerId != null) {
                prefs[Keys.CUSTOMER_ID] = session.customerId
            } else {
                prefs.remove(Keys.CUSTOMER_ID)
            }
            prefs.remove(Keys.PKCE_VERIFIER)
        }
    }

    suspend fun clearSession() {
        context.mandiAuthDataStore.edit { prefs ->
            prefs.remove(Keys.ACCESS_TOKEN)
            prefs.remove(Keys.REFRESH_TOKEN)
            prefs.remove(Keys.EXPIRES_AT)
            prefs.remove(Keys.USER_ID)
            prefs.remove(Keys.EMAIL)
            prefs.remove(Keys.FULL_NAME)
            prefs.remove(Keys.AVATAR_URL)
            prefs.remove(Keys.USER_ROLE)
            prefs.remove(Keys.CUSTOMER_ID)
            prefs.remove(Keys.PKCE_VERIFIER)
        }
    }

    suspend fun createAndStorePkceChallenge(): String {
        val bytes = ByteArray(32)
        SecureRandom().nextBytes(bytes)
        val verifier = Base64.encodeToString(
            bytes,
            Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING
        )
        context.mandiAuthDataStore.edit { prefs ->
            prefs[Keys.PKCE_VERIFIER] = verifier
        }
        val digest = MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray(Charsets.US_ASCII))
        return Base64.encodeToString(
            digest,
            Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING
        )
    }

    suspend fun consumePkceVerifier(): String? {
        val verifier = context.mandiAuthDataStore.data.first()[Keys.PKCE_VERIFIER]
        context.mandiAuthDataStore.edit { prefs ->
            prefs.remove(Keys.PKCE_VERIFIER)
        }
        return verifier
    }

    suspend fun getOnlineOrderEnabled(): Boolean {
        return context.mandiAuthDataStore.data.first()[Keys.ONLINE_ORDER_ENABLED] ?: true
    }

    suspend fun setOnlineOrderEnabled(enabled: Boolean) {
        context.mandiAuthDataStore.edit { prefs ->
            prefs[Keys.ONLINE_ORDER_ENABLED] = enabled
        }
    }

    suspend fun getAlertedOrderIds(): Set<String> {
        val raw = context.mandiAuthDataStore.data.first()[Keys.ALERTED_ORDER_IDS].orEmpty()
        if (raw.isBlank()) return emptySet()
        return raw.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet()
    }

    suspend fun markOrderAlerted(orderId: String) {
        if (orderId.isBlank()) return
        context.mandiAuthDataStore.edit { prefs ->
            val current = prefs[Keys.ALERTED_ORDER_IDS].orEmpty()
                .split(",")
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .toMutableList()
            if (orderId !in current) {
                current.add(orderId)
                val trimmed = if (current.size > 120) current.takeLast(120) else current
                prefs[Keys.ALERTED_ORDER_IDS] = trimmed.joinToString(",")
            }
        }
    }
}
