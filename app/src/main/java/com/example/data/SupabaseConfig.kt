package com.example.data

import com.example.BuildConfig

enum class SupabaseCredentialSource(val label: String) {
    RUNTIME_OVERRIDE("In-App Override"),
    BUILD_CONFIG("AI Studio Secrets (BuildConfig)"),
    ENVIRONMENT("Environment Variable"),
    UNCONFIGURED("Not Configured")
}

object SupabaseConfig {
    const val OAUTH_REDIRECT_URI = "mandikhata://auth-callback"
    const val STORAGE_BUCKET = "customer-photos"

    @Volatile
    private var runtimeOverrideUrl: String = ""

    @Volatile
    private var runtimeOverrideAnonKey: String = ""

    fun setRuntimeOverride(url: String?, anonKey: String?) {
        runtimeOverrideUrl = sanitizeUrl(url.orEmpty())
        runtimeOverrideAnonKey = sanitizeKey(anonKey.orEmpty())
    }

    fun clearRuntimeOverride() {
        runtimeOverrideUrl = ""
        runtimeOverrideAnonKey = ""
    }

    private fun sanitizeUrl(value: String): String =
        value.trim()
            .trim('"', '\'')
            .trim()
            .trimEnd('/')

    private fun sanitizeKey(value: String): String =
        value.trim()
            .trim('"', '\'')
            .trim()

    fun isValidUrl(url: String): Boolean {
        val clean = sanitizeUrl(url)
        return clean.startsWith("https://") &&
            clean.length > "https://a.b".length &&
            !clean.contains("YOUR_PROJECT_REF", ignoreCase = true) &&
            !clean.contains("placeholder.supabase.co", ignoreCase = true)
    }

    fun isValidAnonKey(key: String): Boolean {
        val clean = sanitizeKey(key)
        return clean.isNotBlank() &&
            clean.length >= 16 &&
            !clean.contains("YOUR_SUPABASE_ANON_KEY", ignoreCase = true)
    }

    private val buildConfigUrl: String
        get() = sanitizeUrl(BuildConfig.SUPABASE_URL)

    private val buildConfigAnonKey: String
        get() = sanitizeKey(BuildConfig.SUPABASE_ANON_KEY)

    private val envUrl: String
        get() = sanitizeUrl(BuildConfig.ENV_SUPABASE_URL)

    private val envAnonKey: String
        get() = sanitizeKey(BuildConfig.ENV_SUPABASE_ANON_KEY)

    val hasBuildConfigOrEnvSecrets: Boolean
        get() {
            val urlOk = isValidUrl(buildConfigUrl) || isValidUrl(envUrl)
            val keyOk = isValidAnonKey(buildConfigAnonKey) || isValidAnonKey(envAnonKey)
            return urlOk && keyOk
        }

    val activeSource: SupabaseCredentialSource
        get() = when {
            isValidUrl(runtimeOverrideUrl) && isValidAnonKey(runtimeOverrideAnonKey) ->
                SupabaseCredentialSource.RUNTIME_OVERRIDE
            isValidUrl(buildConfigUrl) && isValidAnonKey(buildConfigAnonKey) ->
                SupabaseCredentialSource.BUILD_CONFIG
            isValidUrl(envUrl) && isValidAnonKey(envAnonKey) ->
                SupabaseCredentialSource.ENVIRONMENT
            else -> SupabaseCredentialSource.UNCONFIGURED
        }

    val rawUrl: String
        get() = when {
            isValidUrl(runtimeOverrideUrl) -> runtimeOverrideUrl
            isValidUrl(buildConfigUrl) -> buildConfigUrl
            isValidUrl(envUrl) -> envUrl
            else -> ""
        }

    val anonKey: String
        get() = when {
            isValidAnonKey(runtimeOverrideAnonKey) -> runtimeOverrideAnonKey
            isValidAnonKey(buildConfigAnonKey) -> buildConfigAnonKey
            isValidAnonKey(envAnonKey) -> envAnonKey
            else -> ""
        }

    val isConfigured: Boolean
        get() = isValidUrl(rawUrl) && isValidAnonKey(anonKey)

    val safeBaseUrl: String
        get() = if (isConfigured) "$rawUrl/" else "https://placeholder.supabase.co/"

    val publicStoragePrefix: String
        get() = "$rawUrl/storage/v1/object/public/$STORAGE_BUCKET/"

    const val SCHEMA_SQL_SNIPPET: String = """-- Run in Supabase SQL Editor (full script in supabase_schema.sql)
-- 1. Tables: customers, items, bills, bill_items, transactions
-- 2. Strict RLS: auth.uid() = user_id on all tables
-- 3. Storage bucket: 'customer-photos' scoped to auth.uid()
-- 4. Auth -> URL Configuration -> Redirect URLs:
--    Add: mandikhata://auth-callback
-- 5. Auth -> Providers -> Enable Google OAuth"""
}
