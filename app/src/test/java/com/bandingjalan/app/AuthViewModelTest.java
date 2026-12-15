package com.bandingjalan.app;

import static org.junit.Assert.*;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import com.bandingjalan.app.data.auth.AuthSession;
import com.bandingjalan.app.data.auth.FakeAuthRepository;
import com.bandingjalan.app.ui.AuthViewModel;

import org.junit.Rule;
import org.junit.Test;

import java.util.Collections;

public class AuthViewModelTest {

    @Rule
    public final InstantTaskExecutorRule instantExecutorRule = new InstantTaskExecutorRule();

    @Test
    public void signInRegisterDemoAndSignOutFlow() {
        FakeAuthRepository repo = new FakeAuthRepository(
                Collections.singletonMap("demo@bandingjalan.app", "secret123"),
                "demo@bandingjalan.app",
                "secret123",
                true,
                null
        );
        AuthViewModel vm = new AuthViewModel(repo, AppExecutors.directForTests(), true);

        vm.restore();
        assertFalse(vm.currentState().restoring);
        assertNull(vm.currentState().session);

        // Validation error
        vm.signIn("not-an-email", "123");
        assertNotNull(vm.currentState().error);

        // Wrong password
        vm.signIn("demo@bandingjalan.app", "wrongpass");
        assertNull(vm.currentState().session);
        assertNotNull(vm.currentState().error);

        // Demo login succeeds
        vm.signInDemo();
        assertNotNull(vm.currentState().session);
        assertEquals("demo@bandingjalan.app", vm.currentState().session.email);

        // Sign out clears session
        vm.signOut();
        assertNull(vm.currentState().session);

        // Register new account
        vm.register("baru@bandingjalan.app", "pass1234", "pass1234");
        assertNotNull(vm.currentState().session);
        assertEquals("baru@bandingjalan.app", vm.currentState().session.email);
    }

    @Test
    public void restoreRecoversPersistedSession() {
        AuthSession stored = new AuthSession("u1", "saved@test.com", "tok", "ref", Long.MAX_VALUE / 2L);
        FakeAuthRepository repo = new FakeAuthRepository(Collections.emptyMap(), null, null, true, stored);
        AuthViewModel vm = new AuthViewModel(repo, AppExecutors.directForTests(), false);

        vm.restore();
        assertFalse(vm.currentState().restoring);
        assertEquals(stored, vm.currentState().session);
    }
}
