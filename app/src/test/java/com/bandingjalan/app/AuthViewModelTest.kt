package com.bandingjalan.app

import com.bandingjalan.app.data.auth.AuthSession
import com.bandingjalan.app.data.auth.FakeAuthRepository
import com.bandingjalan.app.ui.AuthViewModel
import com.bandingjalan.app.ui.StartGraph
import com.bandingjalan.app.ui.isValidEmail
import com.bandingjalan.app.ui.startGraphFor
import com.bandingjalan.app.ui.validateCredentials
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AuthViewModelTest {

    private val dispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun viewModel(fake: FakeAuthRepository = FakeAuthRepository()) =
        AuthViewModel(fake, dispatcher)

    // -- Pure routing/validation (spec §10) --

    @Test
    fun startGraph_splashWhileRestoring() {
        val session = AuthSession("u1", "a@b.co", "t", null, Long.MAX_VALUE / 2)
        assertEquals(StartGraph.Splash, startGraphFor(session, restored = false))
        assertEquals(StartGraph.Splash, startGraphFor(null, restored = false))
    }

    @Test
    fun startGraph_appWhenSessionElseAuth() {
        val session = AuthSession("u1", "a@b.co", "t", null, Long.MAX_VALUE / 2)
        assertEquals(StartGraph.App, startGraphFor(session, restored = true))
        assertEquals(StartGraph.Auth, startGraphFor(null, restored = true))
    }

    @Test
    fun validateCredentials_emailAndPasswordRules() {
        assertTrue(isValidEmail("sari@mail.id"))
        assertEquals(false, isValidEmail("bukan-email"))
        assertEquals(false, isValidEmail("a@b"))
        assertNotNull(validateCredentials("", "rahasia"))
        assertNotNull(validateCredentials("jelek", "rahasia"))
        assertNotNull(validateCredentials("a@b.co", "12345"))
        assertNull(validateCredentials("a@b.co", "rahasia"))
    }

    // -- ViewModel flows against the fake (spec §10) --

    @Test
    fun restore_withStoredSession_landsInApp() {
        val stored = AuthSession("u9", "lama@mail.id", "tok", "ref", Long.MAX_VALUE / 2)
        val vm = viewModel(FakeAuthRepository(storedSession = stored))
        assertEquals(true, vm.state.value.restored)
        assertEquals("lama@mail.id", vm.state.value.session?.email)
        assertEquals(StartGraph.App, startGraphFor(vm.state.value.session, vm.state.value.restored))
    }

    @Test
    fun login_invalidEmail_showsInlineMessage() {
        val vm = viewModel()
        vm.login("bukan-email", "rahasia")
        assertTrue(vm.state.value.message!!.contains("valid"))
        assertNull(vm.state.value.session)
    }

    @Test
    fun login_shortPassword_showsInlineMessage() {
        val vm = viewModel()
        vm.login("a@b.co", "123")
        assertTrue(vm.state.value.message!!.contains("6 karakter"))
    }

    @Test
    fun login_wrongCredentials_distinctMessage() {
        val vm = viewModel(FakeAuthRepository(initialUsers = mapOf("a@b.co" to "rahasia1")))
        vm.login("a@b.co", "salah-pass")
        assertTrue(vm.state.value.message!!.contains("salah"))
        assertNull(vm.state.value.session)
    }

    @Test
    fun login_success_setsSession() {
        val vm = viewModel(FakeAuthRepository(initialUsers = mapOf("a@b.co" to "rahasia1")))
        vm.login("a@b.co", "rahasia1")
        assertEquals("a@b.co", vm.state.value.session?.email)
        assertNull(vm.state.value.message)
    }

    @Test
    fun register_existingEmail_mapsToAlreadyRegistered() {
        val vm = viewModel(FakeAuthRepository(initialUsers = mapOf("a@b.co" to "rahasia1")))
        vm.register("a@b.co", "rahasia1")
        assertTrue(vm.state.value.message!!.contains("terdaftar"))
        assertNull(vm.state.value.session)
    }

    @Test
    fun register_newUser_opensSession() {
        val vm = viewModel()
        vm.register("baru@mail.id", "rahasia1")
        assertEquals("baru@mail.id", vm.state.value.session?.email)
    }

    @Test
    fun demo_notConfigured_message() {
        val vm = viewModel(FakeAuthRepository())
        vm.loginDemo()
        assertTrue(vm.state.value.message!!.contains("demo"))
        assertNull(vm.state.value.session)
    }

    @Test
    fun demo_configured_signsIn() {
        val fake = FakeAuthRepository(
            initialUsers = mapOf("demo@bandingjalan.app" to "demo1234"),
            demoEmail = "demo@bandingjalan.app",
            demoPassword = "demo1234",
        )
        val vm = viewModel(fake)
        vm.loginDemo()
        assertEquals("demo@bandingjalan.app", vm.state.value.session?.email)
    }

    @Test
    fun signOut_clearsSession() {
        val fake = FakeAuthRepository(initialUsers = mapOf("a@b.co" to "rahasia1"))
        val vm = viewModel(fake)
        vm.login("a@b.co", "rahasia1")
        assertNotNull(vm.state.value.session)
        vm.signOut()
        assertNull(vm.state.value.session)
        assertNull(fake.storedSession)
    }
}
