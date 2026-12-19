package com.bandingjalan.app;

import static org.junit.Assert.*;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import com.bandingjalan.app.data.auth.AuthSession;
import com.bandingjalan.app.data.auth.FakeAuthRepository;
import com.bandingjalan.app.data.sync.CollaborationRepository;
import com.bandingjalan.app.ui.AuthViewModel;
import com.bandingjalan.app.ui.GoogleSignInHelper;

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

    @Test
    public void googleIdTokenAndPasswordResetFlow() {
        FakeAuthRepository repo = new FakeAuthRepository(Collections.emptyMap(), null, null, true, null);
        AuthViewModel vm = new AuthViewModel(repo, AppExecutors.directForTests(), false, true);

        assertTrue(vm.currentState().isGoogleConfigured);

        // Invalid reset email shows error
        vm.sendPasswordReset("invalid-email");
        assertNotNull(vm.currentState().error);
        assertNull(vm.currentState().notice);

        // Valid reset email sends recovery notice
        vm.sendPasswordReset("user@gmail.com");
        assertNull(vm.currentState().error);
        assertNotNull(vm.currentState().notice);
        assertEquals(Collections.singletonList("user@gmail.com"), repo.passwordResetEmails);

        // Google ID token sign-in opens session
        vm.signInWithGoogleIdToken("sample-google-jwt", "raw-nonce-123");
        assertNotNull(vm.currentState().session);
        assertEquals("google-user@gmail.com", vm.currentState().session.email);

        // SHA-256 nonce helper produces expected 64-char hex digest
        assertEquals(
                "2cf24dba5fb0a30e26e83b2ac5b9e29e1b161e5c1fa7425e73043362938b9824",
                GoogleSignInHelper.sha256Hex("hello")
        );

        // Collaboration invite code normalization & display formatting
        assertEquals("K7M4XP", CollaborationRepository.normalizeCode(" k7m-4xp "));
        assertEquals("K7M 4XP", CollaborationRepository.formatCodeDisplay("k7m4xp"));
    }
}
