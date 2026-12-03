package com.yatra.app.core.config

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SupabaseConfigTest {
    @Test
    fun acceptsHttpsUrlWithPublishableKey() {
        val config = SupabaseConfig(
            url = "https://example-project.supabase.co",
            anonKey = "sb_publishable_example_key",
        )
        assertTrue(config.isConfigured)
    }

    @Test
    fun rejectsBlankOrInsecureUrls() {
        assertFalse(SupabaseConfig("", "sb_publishable_example").isConfigured)
        assertFalse(SupabaseConfig("https://example.supabase.co", "").isConfigured)
        assertFalse(SupabaseConfig("http://example.supabase.co", "sb_publishable_example").isConfigured)
    }

    @Test
    fun rejectsServerSecretAndServiceRoleKeys() {
        assertFalse(
            SupabaseConfig("https://example.supabase.co", "sb_secret_not_for_client").isConfigured,
        )
        assertFalse(
            SupabaseConfig("https://example.supabase.co", "eyJ_service_role_token").isConfigured,
        )
    }
}
