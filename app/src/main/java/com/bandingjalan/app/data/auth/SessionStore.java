package com.bandingjalan.app.data.auth;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/** SharedPreferences-backed session persistence. */
public final class SessionStore {
    private static final String KEY_USER_ID = "user_id";
    private static final String KEY_EMAIL = "email";
    private static final String KEY_ACCESS = "access_token";
    private static final String KEY_REFRESH = "refresh_token";
    private static final String KEY_EXPIRES = "expires_at_sec";

    private final SharedPreferences prefs;

    public SessionStore(@NonNull Context context) {
        this.prefs = context.getApplicationContext().getSharedPreferences("auth_session", Context.MODE_PRIVATE);
    }

    public void save(@NonNull AuthSession session) {
        prefs.edit()
                .putString(KEY_USER_ID, session.userId)
                .putString(KEY_EMAIL, session.email)
                .putString(KEY_ACCESS, session.accessToken)
                .putString(KEY_REFRESH, session.refreshToken)
                .putLong(KEY_EXPIRES, session.expiresAtSec)
                .apply();
    }

    @Nullable
    public AuthSession load() {
        String userId = prefs.getString(KEY_USER_ID, null);
        String email = prefs.getString(KEY_EMAIL, null);
        String access = prefs.getString(KEY_ACCESS, null);
        if (isBlank(userId) || isBlank(email) || isBlank(access)) {
            return null;
        }
        return new AuthSession(
                userId,
                email,
                access,
                prefs.getString(KEY_REFRESH, null),
                prefs.getLong(KEY_EXPIRES, 0L)
        );
    }

    public void clear() {
        prefs.edit().clear().apply();
    }

    private static boolean isBlank(@Nullable String s) {
        return s == null || s.trim().isEmpty();
    }
}
