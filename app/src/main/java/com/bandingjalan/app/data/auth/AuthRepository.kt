package com.bandingjalan.app.data.auth

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import okhttp3.OkHttpClient
import retrofit2.HttpException
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Auth boundary (FullApp spec §6). UI talks only to this interface;
 * [SupabaseAuthRepository] is the production impl, [FakeAuthRepository]
 * backs unit tests (spec §10).
 */
interface AuthRepository {
    val session: StateFlow<AuthSession?>
    val isConfigured: Boolean
    val hasDemoCredentials: Boolean get() = false

    /** Restores any persisted session; refreshes it if expired. Never throws. */
    suspend fun restore()

    suspend fun signIn(email: String, password: String): AuthSession

    suspend fun register(email: String, password: String): AuthSession

    /** One-tap demo sign-in (spec §6.1); presenter credentials via BuildConfig. */
    suspend fun signInDemo(): AuthSession

    suspend fun signOut()
}

class SupabaseAuthRepository(
    baseUrl: String,
    private val anonKey: String,
    private val demoEmail: String,
    private val demoPassword: String,
    private val store: SessionStore,
) : AuthRepository {

    override val isConfigured: Boolean = baseUrl.isNotBlank() && anonKey.isNotBlank()
    override val hasDemoCredentials: Boolean = demoEmail.isNotBlank() && demoPassword.isNotBlank()

    private val api: SupabaseAuthApi? = if (isConfigured) {
        val client = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .build()
        Retrofit.Builder()
            .baseUrl(baseUrl.trimEnd('/') + "/")
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(SupabaseAuthApi::class.java)
    } else {
        null
    }

    private val _session = MutableStateFlow<AuthSession?>(null)
    override val session: StateFlow<AuthSession?> = _session.asStateFlow()

    override suspend fun restore() {
        val stored = store.load() ?: run {
            _session.value = null
            return
        }
        if (!stored.isExpired() || stored.refreshToken == null) {
            _session.value = stored.takeIf { !it.isExpired() }
            if (stored.isExpired()) store.clear()
            return
        }
        // Expired but refreshable: one refresh attempt; failure = signed out (spec §8).
        try {
            val api = api ?: run {
                _session.value = null
                return
            }
            val refreshed = api.refreshGrant(anonKey, request = RefreshGrantRequest(stored.refreshToken))
            persist(refreshed, fallbackEmail = stored.email)
        } catch (e: Exception) {
            store.clear()
            _session.value = null
        }
    }

    override suspend fun signIn(email: String, password: String): AuthSession {
        val api = requireApi()
        return try {
            val response = api.passwordGrant(
                anonKey,
                request = PasswordGrantRequest(email.trim(), password),
            )
            persist(response, fallbackEmail = email.trim())
        } catch (e: HttpException) {
            throw mapHttp(e, isRegister = false)
        } catch (e: IOException) {
            throw AuthException(AuthErrorKind.Network, AuthMessages.NETWORK)
        }
    }

    override suspend fun register(email: String, password: String): AuthSession {
        val api = requireApi()
        val response = try {
            api.signUp(anonKey, SignUpRequest(email.trim(), password))
        } catch (e: HttpException) {
            throw mapHttp(e, isRegister = true)
        } catch (e: IOException) {
            throw AuthException(AuthErrorKind.Network, AuthMessages.NETWORK)
        }
        if (response?.access_token.isNullOrBlank()) {
            // Sign-up accepted but no session: email confirmation is on (D-FA3 says disable it).
            throw AuthException(
                AuthErrorKind.EmailConfirmationRequired,
                "Akun dibuat, tapi email harus dikonfirmasi dulu. " +
                    "Untuk demo, nonaktifkan \"Confirm email\" di dashboard Supabase (D-FA3).",
            )
        }
        return persist(response, fallbackEmail = email.trim())
    }

    override suspend fun signInDemo(): AuthSession {
        if (demoEmail.isBlank() || demoPassword.isBlank()) {
            throw AuthException(AuthErrorKind.NotConfigured, AuthMessages.DEMO_NOT_CONFIGURED)
        }
        return signIn(demoEmail, demoPassword)
    }

    override suspend fun signOut() {
        val current = _session.value
        _session.value = null
        store.clear()
        val api = api ?: return
        if (current != null) {
            try {
                api.logout(anonKey, "Bearer ${current.accessToken}")
            } catch (e: Exception) {
                // Best effort: local session is already gone (spec §8 never blocks).
            }
        }
    }

    private fun requireApi(): SupabaseAuthApi =
        api ?: throw AuthException(AuthErrorKind.NotConfigured, AuthMessages.NOT_CONFIGURED)

    private fun persist(response: AuthTokenResponse, fallbackEmail: String): AuthSession {
        val access = response.access_token
        val user = response.user
        if (access.isNullOrBlank() || user?.id.isNullOrBlank()) {
            throw AuthException(AuthErrorKind.Unknown, "Respons masuk tidak lengkap. Coba lagi.")
        }
        val expiresIn = response.expires_in?.toLong() ?: 3600L
        val session = AuthSession(
            userId = user.id!!,
            email = user.email ?: fallbackEmail,
            accessToken = access,
            refreshToken = response.refresh_token,
            expiresAtSec = System.currentTimeMillis() / 1000 + expiresIn,
        )
        store.save(session)
        _session.value = session
        return session
    }

    private fun mapHttp(e: HttpException, isRegister: Boolean): AuthException {
        val body = runCatching { e.response()?.errorBody()?.string().orEmpty() }.getOrDefault("")
        return when {
            isRegister && (e.code() == 422 || body.contains("already", ignoreCase = true)) ->
                AuthException(AuthErrorKind.AlreadyRegistered, "Email sudah terdaftar. Masuk saja.")
            e.code() == 400 || e.code() == 401 || e.code() == 422 ->
                if (isRegister) {
                    AuthException(AuthErrorKind.Unknown, "Pendaftaran ditolak server. Periksa email/kata sandi.")
                } else {
                    AuthException(AuthErrorKind.InvalidCredentials, "Email atau kata sandi salah.")
                }
            else -> AuthException(
                AuthErrorKind.Unknown,
                "Server bermasalah (HTTP ${e.code()}). Coba lagi.",
            )
        }
    }
}

/** In-memory double for unit tests (spec §10: no network, no Supabase). */
class FakeAuthRepository(
    initialUsers: Map<String, String> = emptyMap(),
    private val demoEmail: String? = null,
    private val demoPassword: String? = null,
    override val isConfigured: Boolean = true,
    var storedSession: AuthSession? = null,
) : AuthRepository {

    private val users = initialUsers.toMutableMap()
    private val _session = MutableStateFlow<AuthSession?>(null)
    override val session: StateFlow<AuthSession?> = _session.asStateFlow()

    override suspend fun restore() {
        _session.value = storedSession
    }

    override suspend fun signIn(email: String, password: String): AuthSession {
        if (!isConfigured) throw AuthException(AuthErrorKind.NotConfigured, AuthMessages.NOT_CONFIGURED)
        val trimmed = email.trim()
        if (users[trimmed] != password) {
            throw AuthException(AuthErrorKind.InvalidCredentials, "Email atau kata sandi salah.")
        }
        return openSession(trimmed)
    }

    override suspend fun register(email: String, password: String): AuthSession {
        if (!isConfigured) throw AuthException(AuthErrorKind.NotConfigured, AuthMessages.NOT_CONFIGURED)
        val trimmed = email.trim()
        if (users.containsKey(trimmed)) {
            throw AuthException(AuthErrorKind.AlreadyRegistered, "Email sudah terdaftar. Masuk saja.")
        }
        users[trimmed] = password
        return openSession(trimmed)
    }

    override suspend fun signInDemo(): AuthSession {
        val email = demoEmail
        val password = demoPassword
        if (email.isNullOrBlank() || password.isNullOrBlank()) {
            throw AuthException(AuthErrorKind.NotConfigured, AuthMessages.DEMO_NOT_CONFIGURED)
        }
        return signIn(email, password)
    }

    override suspend fun signOut() {
        _session.value = null
        storedSession = null
    }

    private fun openSession(email: String): AuthSession {
        val session = AuthSession(
            userId = "fake-$email",
            email = email,
            accessToken = "fake-token",
            refreshToken = "fake-refresh",
            expiresAtSec = Long.MAX_VALUE / 2,
        )
        storedSession = session
        _session.value = session
        return session
    }
}
