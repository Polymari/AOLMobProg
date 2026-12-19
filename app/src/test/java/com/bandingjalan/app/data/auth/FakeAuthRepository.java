package com.bandingjalan.app.data.auth;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/** In-memory double for unit tests (no network, no Supabase). */
public final class FakeAuthRepository implements AuthRepository {
    private final Map<String, String> users;
    @Nullable private final String demoEmail;
    @Nullable private final String demoPassword;
    private final boolean configured;
    @Nullable public AuthSession storedSession;

    private final MutableLiveData<AuthSession> sessionLive = new MutableLiveData<>(null);
    @Nullable private AuthSession currentSession;

    public FakeAuthRepository(
            @NonNull Map<String, String> initialUsers,
            @Nullable String demoEmail,
            @Nullable String demoPassword,
            boolean configured,
            @Nullable AuthSession storedSession
    ) {
        this.users = new HashMap<>(initialUsers);
        this.demoEmail = demoEmail;
        this.demoPassword = demoPassword;
        this.configured = configured;
        this.storedSession = storedSession;
    }

    @Override
    public boolean isConfigured() {
        return configured;
    }

    @NonNull
    @Override
    public LiveData<AuthSession> observeSession() {
        return sessionLive;
    }

    @Nullable
    @Override
    public AuthSession getCurrentSession() {
        return currentSession;
    }

    private void setSession(@Nullable AuthSession session) {
        currentSession = session;
        sessionLive.setValue(session);
    }

    @Override
    public void restore() {
        setSession(storedSession);
    }

    @NonNull
    @Override
    public AuthSession signIn(@NonNull String email, @NonNull String password) throws AuthException {
        if (!configured) {
            throw new AuthException(AuthErrorKind.NOT_CONFIGURED, AuthMessages.NOT_CONFIGURED);
        }
        String trimmed = email.trim();
        if (!Objects.equals(users.get(trimmed), password)) {
            throw new AuthException(AuthErrorKind.INVALID_CREDENTIALS, "Email atau kata sandi salah.");
        }
        return openSession(trimmed);
    }

    @NonNull
    @Override
    public AuthSession register(@NonNull String email, @NonNull String password) throws AuthException {
        if (!configured) {
            throw new AuthException(AuthErrorKind.NOT_CONFIGURED, AuthMessages.NOT_CONFIGURED);
        }
        String trimmed = email.trim();
        if (users.containsKey(trimmed)) {
            throw new AuthException(AuthErrorKind.ALREADY_REGISTERED, "Email sudah terdaftar. Masuk saja.");
        }
        users.put(trimmed, password);
        return openSession(trimmed);
    }

    @NonNull
    @Override
    public AuthSession signInDemo() throws AuthException {
        if (demoEmail == null || demoEmail.trim().isEmpty()
                || demoPassword == null || demoPassword.trim().isEmpty()) {
            throw new AuthException(AuthErrorKind.NOT_CONFIGURED, AuthMessages.DEMO_NOT_CONFIGURED);
        }
        return signIn(demoEmail, demoPassword);
    }

    public final java.util.List<String> passwordResetEmails = new java.util.ArrayList<>();

    @NonNull
    @Override
    public AuthSession signInWithGoogleIdToken(@NonNull String idToken, @Nullable String rawNonce) throws AuthException {
        if (!configured) {
            throw new AuthException(AuthErrorKind.NOT_CONFIGURED, AuthMessages.NOT_CONFIGURED);
        }
        if (idToken.trim().isEmpty()) {
            throw new AuthException(AuthErrorKind.INVALID_CREDENTIALS, "Token Google tidak valid.");
        }
        return openSession("google-user@gmail.com");
    }

    @Override
    public void sendPasswordReset(@NonNull String email) throws AuthException {
        if (!configured) {
            throw new AuthException(AuthErrorKind.NOT_CONFIGURED, AuthMessages.NOT_CONFIGURED);
        }
        passwordResetEmails.add(email.trim());
    }

    @Override
    public void signOut() {
        storedSession = null;
        setSession(null);
    }

    @NonNull
    private AuthSession openSession(@NonNull String email) {
        AuthSession session = new AuthSession(
                "fake-" + email,
                email,
                "fake-token",
                "fake-refresh",
                Long.MAX_VALUE / 2L
        );
        storedSession = session;
        setSession(session);
        return session;
    }
}
