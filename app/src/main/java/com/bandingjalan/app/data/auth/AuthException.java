package com.bandingjalan.app.data.auth;

import androidx.annotation.NonNull;

/** User-facing auth failure; message is already Indonesian UI copy. */
public final class AuthException extends Exception {
    @NonNull public final AuthErrorKind kind;

    public AuthException(@NonNull AuthErrorKind kind, @NonNull String message) {
        super(message);
        this.kind = kind;
    }
}
