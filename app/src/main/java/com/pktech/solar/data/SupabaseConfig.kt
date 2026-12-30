package com.pktech.solar.data

import com.pktech.solar.BuildConfig

/**
 * Public client configuration for the PK TECH Supabase project.
 * The publishable key is intended for client apps; database access remains protected by RLS.
 * Never place a service_role/secret key in the Android application.
 */
object SupabaseConfig {
    const val URL: String = BuildConfig.SUPABASE_URL
    const val PUBLISHABLE_KEY: String = BuildConfig.SUPABASE_PUBLISHABLE_KEY
}
