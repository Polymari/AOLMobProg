package com.bandingjalan.app.ui;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.bandingjalan.app.AppExecutors;
import com.bandingjalan.app.data.auth.AuthException;
import com.bandingjalan.app.data.auth.AuthRepository;
import com.bandingjalan.app.data.auth.AuthSession;

/** Auth gate ViewModel: cold-start session restore, sign in, register, demo sign-in, and sign out. */
public final class AuthViewModel extends ViewModel {

    public static final class UiState {
        public final boolean restoring;
        @Nullable public final AuthSession session;
        public final boolean busy;
        @Nullable public final String error;
        @Nullable public final String notice;
        public final boolean isConfigured;
        public final boolean isDemoConfigured;
        public final boolean isGoogleConfigured;

        public UiState(
                boolean restoring,
                @Nullable AuthSession session,
                boolean busy,
                @Nullable String error,
                @Nullable String notice,
                boolean isConfigured,
                boolean isDemoConfigured,
                boolean isGoogleConfigured
        ) {
            this.restoring = restoring;
            this.session = session;
            this.busy = busy;
            this.error = error;
            this.notice = notice;
            this.isConfigured = isConfigured;
            this.isDemoConfigured = isDemoConfigured;
            this.isGoogleConfigured = isGoogleConfigured;
        }
    }

    private final AuthRepository authRepository;
    private final AppExecutors executors;
    private final boolean isDemoConfigured;
    private final boolean isGoogleConfigured;
    private final MutableLiveData<UiState> state;

    public AuthViewModel(
            @NonNull AuthRepository authRepository,
            @NonNull AppExecutors executors,
            boolean isDemoConfigured
    ) {
        this(authRepository, executors, isDemoConfigured, false);
    }

    public AuthViewModel(
            @NonNull AuthRepository authRepository,
            @NonNull AppExecutors executors,
            boolean isDemoConfigured,
            boolean isGoogleConfigured
    ) {
        this.authRepository = authRepository;
        this.executors = executors;
        this.isDemoConfigured = isDemoConfigured;
        this.isGoogleConfigured = isGoogleConfigured;
        this.state = new MutableLiveData<>(new UiState(
                true,
                authRepository.getCurrentSession(),
                false,
                null,
                null,
                authRepository.isConfigured(),
                isDemoConfigured,
                isGoogleConfigured
        ));
    }

    @NonNull
    public LiveData<UiState> getState() {
        return state;
    }

    @NonNull
    public UiState currentState() {
        UiState s = state.getValue();
        return s != null ? s : new UiState(true, null, false, null, null, authRepository.isConfigured(), isDemoConfigured, isGoogleConfigured);
    }

    private void publish(boolean restoring, @Nullable AuthSession session, boolean busy, @Nullable String error) {
        publish(restoring, session, busy, error, null);
    }

    private void publish(
            boolean restoring,
            @Nullable AuthSession session,
            boolean busy,
            @Nullable String error,
            @Nullable String notice
    ) {
        UiState next = new UiState(
                restoring,
                session,
                busy,
                error,
                notice,
                authRepository.isConfigured(),
                isDemoConfigured,
                isGoogleConfigured
        );
        executors.mainThread().execute(() -> state.setValue(next));
    }

    public void restore() {
        publish(true, currentState().session, false, null);
        executors.networkIo().execute(() -> {
            authRepository.restore();
            publish(false, authRepository.getCurrentSession(), false, null);
        });
    }

    public void signIn(@NonNull String email, @NonNull String password) {
        String trimmed = email.trim();
        if (trimmed.isEmpty() || !trimmed.contains("@")) {
            publish(false, null, false, "Masukkan alamat email yang valid.");
            return;
        }
        if (password.length() < 6) {
            publish(false, null, false, "Kata sandi minimal 6 karakter.");
            return;
        }
        publish(false, currentState().session, true, null);
        executors.networkIo().execute(() -> {
            try {
                AuthSession session = authRepository.signIn(trimmed, password);
                publish(false, session, false, null);
            } catch (AuthException e) {
                publish(false, null, false, e.getMessage());
            } catch (Exception e) {
                publish(false, null, false, UiErrorMapper.toUserMessage(e));
            }
        });
    }

    public void register(@NonNull String email, @NonNull String password, @NonNull String confirmPassword) {
        String trimmed = email.trim();
        if (trimmed.isEmpty() || !trimmed.contains("@")) {
            publish(false, null, false, "Masukkan alamat email yang valid.");
            return;
        }
        if (password.length() < 6) {
            publish(false, null, false, "Kata sandi minimal 6 karakter.");
            return;
        }
        if (!password.equals(confirmPassword)) {
            publish(false, null, false, "Konfirmasi kata sandi tidak cocok.");
            return;
        }
        publish(false, currentState().session, true, null);
        executors.networkIo().execute(() -> {
            try {
                AuthSession session = authRepository.register(trimmed, password);
                publish(false, session, false, null);
            } catch (AuthException e) {
                publish(false, null, false, e.getMessage());
            } catch (Exception e) {
                publish(false, null, false, UiErrorMapper.toUserMessage(e));
            }
        });
    }

    public void signInDemo() {
        publish(false, currentState().session, true, null);
        executors.networkIo().execute(() -> {
            try {
                AuthSession session = authRepository.signInDemo();
                publish(false, session, false, null);
            } catch (AuthException e) {
                publish(false, null, false, e.getMessage());
            } catch (Exception e) {
                publish(false, null, false, UiErrorMapper.toUserMessage(e));
            }
        });
    }

    public void setGoogleBusy(boolean busy) {
        UiState cur = currentState();
        publish(false, cur.session, busy, null, null);
    }

    public void reportError(@NonNull String message) {
        UiState cur = currentState();
        publish(false, cur.session, false, message, null);
    }

    public void signInWithGoogleIdToken(@NonNull String idToken, @Nullable String rawNonce) {
        publish(false, currentState().session, true, null);
        executors.networkIo().execute(() -> {
            try {
                AuthSession session = authRepository.signInWithGoogleIdToken(idToken, rawNonce);
                publish(false, session, false, null);
            } catch (AuthException e) {
                publish(false, null, false, e.getMessage());
            } catch (Exception e) {
                publish(false, null, false, UiErrorMapper.toUserMessage(e));
            }
        });
    }

    public void sendPasswordReset(@NonNull String email) {
        String trimmed = email.trim();
        if (trimmed.isEmpty() || !trimmed.contains("@")) {
            publish(false, null, false, "Masukkan alamat email yang valid untuk reset kata sandi.");
            return;
        }
        publish(false, currentState().session, true, null);
        executors.networkIo().execute(() -> {
            try {
                authRepository.sendPasswordReset(trimmed);
                publish(
                        false,
                        null,
                        false,
                        null,
                        "Tautan reset kata sandi dikirim ke " + trimmed + ". Periksa kotak masuk atau folder spam."
                );
            } catch (AuthException e) {
                publish(false, null, false, e.getMessage());
            } catch (Exception e) {
                publish(false, null, false, UiErrorMapper.toUserMessage(e));
            }
        });
    }

    public void signOut() {
        publish(false, null, false, null);
        executors.networkIo().execute(authRepository::signOut);
    }

    public void clearError() {
        UiState cur = currentState();
        if (cur.error != null || cur.notice != null) {
            publish(cur.restoring, cur.session, cur.busy, null, null);
        }
    }
}
