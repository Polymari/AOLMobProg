package com.bandingjalan.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bandingjalan.app.data.auth.AuthException
import com.bandingjalan.app.data.auth.AuthRepository
import com.bandingjalan.app.data.auth.AuthSession
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class StartGraph { Splash, Auth, App }

/**
 * Cold-start routing decision (spec §6.1/§10, pure — unit tested):
 * still restoring -> splash (no login flash); session -> app; else auth.
 */
fun startGraphFor(session: AuthSession?, restored: Boolean): StartGraph = when {
    !restored -> StartGraph.Splash
    session != null -> StartGraph.App
    else -> StartGraph.Auth
}

/** Email shape check shared by login/register (spec §6.1 inline validation). */
fun isValidEmail(email: String): Boolean =
    Regex("""^[^\s@]+@[^\s@]+\.[^\s@]+$""").matches(email.trim())

/** Returns an Indonesian inline error, or null when the pair is acceptable. */
fun validateCredentials(email: String, password: String): String? = when {
    email.isBlank() -> "Email wajib diisi."
    !isValidEmail(email) -> "Format email belum valid."
    password.isEmpty() -> "Kata sandi wajib diisi."
    password.length < 6 -> "Kata sandi minimal 6 karakter."
    else -> null
}

data class AuthUiState(
    val session: AuthSession? = null,
    val restored: Boolean = false,
    val busy: Boolean = false,
    val message: String? = null,
)

/** Auth gate ViewModel (spec §6): validation here, network in the repository. */
class AuthViewModel(
    private val repository: AuthRepository,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Main,
) : ViewModel() {

    private val _state = MutableStateFlow(AuthUiState())
    val state: StateFlow<AuthUiState> = _state.asStateFlow()
    val isConfigured: Boolean get() = repository.isConfigured
    val hasDemoCredentials: Boolean get() = repository.hasDemoCredentials

    init {
        viewModelScope.launch(dispatcher) {
            repository.restore()
            _state.update {
                it.copy(session = repository.session.value, restored = true)
            }
        }
        viewModelScope.launch(dispatcher) {
            repository.session.collect { session ->
                _state.update { it.copy(session = session) }
            }
        }
    }

    fun login(email: String, password: String) {
        validateCredentials(email, password)?.let { fail(it); return }
        runAuth { repository.signIn(email, password) }
    }

    fun register(email: String, password: String) {
        validateCredentials(email, password)?.let { fail(it); return }
        runAuth { repository.register(email, password) }
    }

    fun loginDemo() {
        runAuth { repository.signInDemo() }
    }

    fun signOut() {
        viewModelScope.launch(dispatcher) {
            _state.update { it.copy(busy = true, message = null) }
            runCatching { repository.signOut() }
            _state.update { it.copy(busy = false, session = null, message = null) }
        }
    }

    fun clearMessage() {
        _state.update { it.copy(message = null) }
    }

    private fun fail(message: String) {
        _state.update { it.copy(message = message) }
    }

    private fun runAuth(block: suspend () -> AuthSession) {
        viewModelScope.launch(dispatcher) {
            _state.update { it.copy(busy = true, message = null) }
            try {
                block()
                _state.update { it.copy(busy = false, message = null) }
            } catch (e: AuthException) {
                // Round 5 (NNGroup): never surface a blank/jargon raw message.
                _state.update {
                    it.copy(busy = false, message = e.message?.takeIf { m -> m.isNotBlank() } ?: e.toUserMessage())
                }
            } catch (e: Exception) {
                _state.update { it.copy(busy = false, message = e.toUserMessage()) }
            }
        }
    }
}
