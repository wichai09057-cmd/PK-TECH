package com.pktech.solar

import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.realtime.Realtime

/**
 * Shared online client. The mobile app uses only the public publishable key.
 * Never place a Supabase service_role/secret key in an Android application.
 */
object SupabaseProvider {
    private const val SUPABASE_URL = "https://xvpgmfuymjpcehktzrft.supabase.co"
    private const val SUPABASE_PUBLISHABLE_KEY = "sb_publishable_xVXBFtvZyiAl-7XrihC_DQ_qTTZg7PR"

    val client by lazy {
        createSupabaseClient(
            supabaseUrl = SUPABASE_URL,
            supabaseKey = SUPABASE_PUBLISHABLE_KEY
        ) {
            install(Auth)
            install(Postgrest)
            install(Realtime)
        }
    }
}
