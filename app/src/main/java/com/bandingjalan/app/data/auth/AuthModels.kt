package com.bandingjalan.app.data.auth

import android.content.Context

/** Persisted auth session (FullApp spec §6.2). Survives force-stop/relaunch. */
data class AuthSession(
    val userId: String,
    val email: String,
    val accessToken: String,
    val refreshToken: String?,
    val expiresAtSec: Long,
) {
    fun isExpired(nowSec: Long = System.currentTimeMillis() / 1000): Boolean =
        expiresAtSec in 1..nowSec
}

enum class AuthErrorKind {
    NotConfigured,
    InvalidCredentials,
    AlreadyRegistered,
    EmailConfirmationRequired,
    Network,
    Unknown,
}

/** User-facing auth failure; [message] is already Indonesian UI copy. */
class AuthException(val kind: AuthErrorKind, message: String) : Exception(message)

/** SharedPreferences-backed session persistence (spec §6.2: SDK-persisted session parity). */
class SessionStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("auth_session", Context.MODE_PRIVATE)

    fun save(session: AuthSession) {
        prefs.edit()
            .putString(KEY_USER_ID, session.userId)
            .putString(KEY_EMAIL, session.email)
            .putString(KEY_ACCESS, session.accessToken)
            .putString(KEY_REFRESH, session.refreshToken)
            .putLong(KEY_EXPIRES, session.expiresAtSec)
            .apply()
    }

    fun load(): AuthSession? {
        val userId = prefs.getString(KEY_USER_ID, null)
        val email = prefs.getString(KEY_EMAIL, null)
        val access = prefs.getString(KEY_ACCESS, null)
        if (userId.isNullOrBlank() || email.isNullOrBlank() || access.isNullOrBlank()) return null
        return AuthSession(
            userId = userId,
            email = email,
            accessToken = access,
            refreshToken = prefs.getString(KEY_REFRESH, null),
            expiresAtSec = prefs.getLong(KEY_EXPIRES, 0L),
        )
    }

    fun clear() {
        prefs.edit().clear().apply()
    }

    private companion object {
        const val KEY_USER_ID = "user_id"
        const val KEY_EMAIL = "email"
        const val KEY_ACCESS = "access_token"
        const val KEY_REFRESH = "refresh_token"
        const val KEY_EXPIRES = "expires_at_sec"
    }
}

object AuthMessages {
    const val NOT_CONFIGURED =
        "Backend belum dikonfigurasi. Tambahkan SUPABASE_URL & SUPABASE_PUBLISHABLE_KEY ke local.properties."
    const val DEMO_NOT_CONFIGURED =
        "Akun demo belum diatur. Tambahkan DEMO_EMAIL & DEMO_PASSWORD ke local.properties."
    const val NETWORK = "Tidak ada koneksi — coba lagi."
}
