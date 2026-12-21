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
    const val ITEM_IMAGES_BUCKET = "item-images"
    const val DEFAULT_SUPABASE_URL = "https://babpfnqoxblwqmrqfsqp.supabase.co"
    const val DEFAULT_SUPABASE_ANON_KEY = "sb_publishable_x-daWgqNVa0njgJQNGw28g_cw7BfI97"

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
        get() = sanitizeUrl(BuildConfig.SUPABASE_URL).ifBlank { DEFAULT_SUPABASE_URL }

    private val buildConfigAnonKey: String
        get() = sanitizeKey(BuildConfig.SUPABASE_ANON_KEY).ifBlank { DEFAULT_SUPABASE_ANON_KEY }

    private val envUrl: String
        get() = sanitizeUrl(BuildConfig.ENV_SUPABASE_URL).ifBlank { DEFAULT_SUPABASE_URL }

    private val envAnonKey: String
        get() = sanitizeKey(BuildConfig.ENV_SUPABASE_ANON_KEY).ifBlank { DEFAULT_SUPABASE_ANON_KEY }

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
            isValidUrl(sanitizeUrl(BuildConfig.SUPABASE_URL)) && isValidAnonKey(sanitizeKey(BuildConfig.SUPABASE_ANON_KEY)) ->
                SupabaseCredentialSource.BUILD_CONFIG
            isValidUrl(sanitizeUrl(BuildConfig.ENV_SUPABASE_URL)) && isValidAnonKey(sanitizeKey(BuildConfig.ENV_SUPABASE_ANON_KEY)) ->
                SupabaseCredentialSource.ENVIRONMENT
            isValidUrl(DEFAULT_SUPABASE_URL) && isValidAnonKey(DEFAULT_SUPABASE_ANON_KEY) ->
                SupabaseCredentialSource.BUILD_CONFIG
            else -> SupabaseCredentialSource.UNCONFIGURED
        }

    val rawUrl: String
        get() = when {
            isValidUrl(runtimeOverrideUrl) -> runtimeOverrideUrl
            isValidUrl(buildConfigUrl) -> buildConfigUrl
            isValidUrl(envUrl) -> envUrl
            else -> DEFAULT_SUPABASE_URL
        }

    val anonKey: String
        get() = when {
            isValidAnonKey(runtimeOverrideAnonKey) -> runtimeOverrideAnonKey
            isValidAnonKey(buildConfigAnonKey) -> buildConfigAnonKey
            isValidAnonKey(envAnonKey) -> envAnonKey
            else -> DEFAULT_SUPABASE_ANON_KEY
        }

    val isConfigured: Boolean
        get() = isValidUrl(rawUrl) && isValidAnonKey(anonKey)

    val safeBaseUrl: String
        get() = if (isConfigured) "$rawUrl/" else "https://placeholder.supabase.co/"

    val publicStoragePrefix: String
        get() = "$rawUrl/storage/v1/object/public/$STORAGE_BUCKET/"

    const val CUSTOMER_LOGIN_DOMAIN = "mandikhata.app"

    const val SCHEMA_SQL_SNIPPET: String = """-- Run in Supabase SQL Editor (full script in supabase_schema.sql)
-- 1. Tables: wholesaler_settings, customers, items, bills, bill_items,
--            transactions, online_orders, online_order_items
-- 2. Zero-price RPCs: get_customer_portal_status, get_customer_catalog,
--                     place_customer_online_order
-- 3. Strict RLS + Realtime on public.online_orders
-- 4. Storage bucket: 'customer-photos' scoped to auth.uid()
-- 5. Auth -> Providers -> Enable Google OAuth & Email (disable Confirm Email for instant IDs)"""
}
