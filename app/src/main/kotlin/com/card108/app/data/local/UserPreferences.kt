package com.card108.app.data.local

import android.content.Context
import java.util.UUID

class UserPreferences(context: Context) {
    private val prefs = context.getSharedPreferences("card108_prefs", Context.MODE_PRIVATE)

    var playerName: String
        get() = prefs.getString("player_name", "Игрок") ?: "Игрок"
        set(value) {
            prefs.edit().putString("player_name", value.trim().take(18).ifBlank { "Игрок" }).apply()
        }

    var onlineServerUrl: String
        get() = prefs.getString("online_server_url", DEFAULT_SERVER_URL) ?: DEFAULT_SERVER_URL
        set(value) {
            val cleaned = value.trim().ifBlank { DEFAULT_SERVER_URL }
            prefs.edit().putString("online_server_url", cleaned).apply()
        }

    val sessionToken: String
        get() {
            val existing = prefs.getString("session_token", null)
            if (!existing.isNullOrBlank()) return existing
            val generated = UUID.randomUUID().toString()
            prefs.edit().putString("session_token", generated).apply()
            return generated
        }

    companion object {
        const val DEFAULT_SERVER_URL = "ws://YOUR_VPS_IP:8080/ws"
    }
}
