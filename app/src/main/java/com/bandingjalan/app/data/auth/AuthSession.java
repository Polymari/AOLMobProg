package com.bandingjalan.app.data.auth;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.Objects;

/** Persisted auth session. Survives force-stop/relaunch. */
public final class AuthSession {
    @NonNull public final String userId;
    @NonNull public final String email;
    @NonNull public final String accessToken;
    @Nullable public final String refreshToken;
    public final long expiresAtSec;

    public AuthSession(
            @NonNull String userId,
            @NonNull String email,
            @NonNull String accessToken,
            @Nullable String refreshToken,
            long expiresAtSec
    ) {
        this.userId = userId;
        this.email = email;
        this.accessToken = accessToken;
        this.refreshToken = refreshToken;
        this.expiresAtSec = expiresAtSec;
    }

    public boolean isExpired() {
        return isExpired(System.currentTimeMillis() / 1000L);
    }

    public boolean isExpired(long nowSec) {
        return expiresAtSec >= 1L && expiresAtSec <= nowSec;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof AuthSession)) return false;
        AuthSession that = (AuthSession) o;
        return expiresAtSec == that.expiresAtSec
                && userId.equals(that.userId)
                && email.equals(that.email)
                && accessToken.equals(that.accessToken)
                && Objects.equals(refreshToken, that.refreshToken);
    }

    @Override
    public int hashCode() {
        return Objects.hash(userId, email, accessToken, refreshToken, expiresAtSec);
    }
}
