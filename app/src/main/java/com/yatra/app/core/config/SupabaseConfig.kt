package com.yatra.app.core.config

import com.yatra.app.BuildConfig

/**
 * Runtime Supabase configuration sourced from non-secret BuildConfig fields
 * populated via local.properties or environment variables.
 *
 * SECURITY:
 * - Never embed a Supabase service_role key in the Android app.
 * - Only the public project URL and anon/publishable key belong in client config.
 * - Authorization and cross-tour isolation must be enforced on Supabase via RLS.
 */
data class SupabaseConfig(
    val url: String,
    val anonKey: String,
) {
    val isConfigured: Boolean
        get() = url.isNotBlank() &&
            anonKey.isNotBlank() &&
            (url.startsWith("https://") || url.startsWith("http://localhost")) &&
            !anonKey.contains("service_role", ignoreCase = true) &&
            !anonKey.startsWith("sb_secret_", ignoreCase = true)

    companion object {
        fun fromBuildConfig(): SupabaseConfig = SupabaseConfig(
            url = BuildConfig.SUPABASE_URL.trim().trimEnd('/'),
            anonKey = BuildConfig.SUPABASE_ANON_KEY.trim(),
        )
    }
}
