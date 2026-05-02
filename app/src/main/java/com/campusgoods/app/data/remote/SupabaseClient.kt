package com.campusgoods.app.data.remote

import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.realtime.Realtime
import io.github.jan.supabase.storage.Storage

object SupabaseClient {
    // Replace with your Supabase project URL and anon key
    private const val SUPABASE_URL = "https://upeafyfleufmwmrekyiv.supabase.co"
    private const val SUPABASE_ANON_KEY = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJpc3MiOiJzdXBhYmFzZSIsInJlZiI6InVwZWFmeWZsZXVmbXdtcmVreWl2Iiwicm9sZSI6ImFub24iLCJpYXQiOjE3NzY2NjU5NzgsImV4cCI6MjA5MjI0MTk3OH0.dui8ecVsJjVfQ7ZpYpAY6vEg6TqrAzm9h4DOlElB7Eo"

    val client = createSupabaseClient(
        supabaseUrl = SUPABASE_URL,
        supabaseKey = SUPABASE_ANON_KEY
    ) {
        install(Auth)
        install(Postgrest)
        install(Storage)
        install(Realtime)
    }
}
