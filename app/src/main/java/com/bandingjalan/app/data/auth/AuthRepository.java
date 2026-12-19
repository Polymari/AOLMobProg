package com.bandingjalan.app.data.auth;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;

/** Auth repository contract; blocking methods must be invoked off the main thread. */
public interface AuthRepository {
    boolean isConfigured();

    @NonNull
    LiveData<AuthSession> observeSession();

    @Nullable
    AuthSession getCurrentSession();

    void restore();

    @NonNull
    AuthSession signIn(@NonNull String email, @NonNull String password) throws AuthException;

    @NonNull
    AuthSession register(@NonNull String email, @NonNull String password) throws AuthException;

    @NonNull
    AuthSession signInDemo() throws AuthException;

    @NonNull
    AuthSession signInWithGoogleIdToken(@NonNull String idToken, @Nullable String rawNonce) throws AuthException;

    void sendPasswordReset(@NonNull String email) throws AuthException;

    void signOut();
}
