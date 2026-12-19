package com.bandingjalan.app.data.auth;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import java.io.IOException;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;
import okhttp3.ResponseBody;
import retrofit2.Response;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

/** Live Supabase Auth implementation backed by SharedPreferences session persistence. */
public final class SupabaseAuthRepository implements AuthRepository {
    private final String supabaseUrl;
    private final String anonKey;
    private final String demoEmail;
    private final String demoPassword;
    private final SessionStore store;
    private volatile SupabaseAuthApi api;

    private final MutableLiveData<AuthSession> sessionLive = new MutableLiveData<>(null);
    private volatile AuthSession currentSession;

    public SupabaseAuthRepository(
            @NonNull String supabaseUrl,
            @NonNull String anonKey,
            @NonNull String demoEmail,
            @NonNull String demoPassword,
            @NonNull SessionStore store
    ) {
        this.supabaseUrl = supabaseUrl;
        this.anonKey = anonKey;
        this.demoEmail = demoEmail;
        this.demoPassword = demoPassword;
        this.store = store;
    }

    @Nullable
    private SupabaseAuthApi getApiOrNull() {
        if (!isConfigured()) return null;
        if (api == null) {
            synchronized (this) {
                if (api == null) {
                    String base = supabaseUrl.endsWith("/") ? supabaseUrl : (supabaseUrl + "/");
                    OkHttpClient client = new OkHttpClient.Builder()
                            .connectTimeout(10, TimeUnit.SECONDS)
                            .readTimeout(10, TimeUnit.SECONDS)
                            .build();
                    api = new Retrofit.Builder()
                            .baseUrl(base)
                            .client(client)
                            .addConverterFactory(GsonConverterFactory.create())
                            .build()
                            .create(SupabaseAuthApi.class);
                }
            }
        }
        return api;
    }

    @Override
    public boolean isConfigured() {
        return !isBlank(supabaseUrl) && !isBlank(anonKey);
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
        sessionLive.postValue(session);
    }

    @Override
    public void restore() {
        AuthSession saved = store.load();
        if (saved == null) {
            setSession(null);
            return;
        }
        SupabaseAuthApi client = getApiOrNull();
        if (saved.isExpired() && !isBlank(saved.refreshToken) && client != null) {
            try {
                Response<SupabaseAuthApi.AuthTokenResponse> resp = client.refreshGrant(
                        anonKey,
                        "refresh_token",
                        new SupabaseAuthApi.RefreshGrantRequest(saved.refreshToken)
                ).execute();
                if (resp.isSuccessful() && resp.body() != null) {
                    persist(resp.body(), saved.email);
                    return;
                }
                if (resp.code() == 400 || resp.code() == 401) {
                    store.clear();
                    setSession(null);
                    return;
                }
            } catch (Exception ignored) {
                // Offline: keep cached session so the app opens offline seamlessly.
            }
        }
        setSession(saved);
    }

    @NonNull
    @Override
    public AuthSession signIn(@NonNull String email, @NonNull String password) throws AuthException {
        SupabaseAuthApi client = requireApi();
        String trimmed = email.trim();
        try {
            Response<SupabaseAuthApi.AuthTokenResponse> resp = client.passwordGrant(
                    anonKey,
                    "password",
                    new SupabaseAuthApi.PasswordGrantRequest(trimmed, password)
            ).execute();
            if (!resp.isSuccessful() || resp.body() == null) {
                throw mapHttp(resp, false);
            }
            return persist(resp.body(), trimmed);
        } catch (AuthException e) {
            throw e;
        } catch (IOException e) {
            throw new AuthException(AuthErrorKind.NETWORK, AuthMessages.NETWORK);
        }
    }

    @NonNull
    @Override
    public AuthSession register(@NonNull String email, @NonNull String password) throws AuthException {
        SupabaseAuthApi client = requireApi();
        String trimmed = email.trim();
        try {
            Response<SupabaseAuthApi.AuthTokenResponse> resp = client.signUp(
                    anonKey,
                    new SupabaseAuthApi.SignUpRequest(trimmed, password)
            ).execute();
            if (!resp.isSuccessful()) {
                throw mapHttp(resp, true);
            }
            SupabaseAuthApi.AuthTokenResponse body = resp.body();
            if (body == null || isBlank(body.access_token)) {
                throw new AuthException(
                        AuthErrorKind.EMAIL_CONFIRMATION_REQUIRED,
                        "Akun dibuat, tapi email harus dikonfirmasi dulu. "
                                + "Untuk demo, nonaktifkan \"Confirm email\" di dashboard Supabase (D-FA3)."
                );
            }
            return persist(body, trimmed);
        } catch (AuthException e) {
            throw e;
        } catch (IOException e) {
            throw new AuthException(AuthErrorKind.NETWORK, AuthMessages.NETWORK);
        }
    }

    @NonNull
    @Override
    public AuthSession signInDemo() throws AuthException {
        if (isBlank(demoEmail) || isBlank(demoPassword)) {
            throw new AuthException(AuthErrorKind.NOT_CONFIGURED, AuthMessages.DEMO_NOT_CONFIGURED);
        }
        return signIn(demoEmail, demoPassword);
    }

    @NonNull
    @Override
    public AuthSession signInWithGoogleIdToken(@NonNull String idToken, @Nullable String rawNonce) throws AuthException {
        SupabaseAuthApi client = requireApi();
        if (isBlank(idToken)) {
            throw new AuthException(AuthErrorKind.UNKNOWN, "Token Google tidak valid. Coba lagi.");
        }
        try {
            Response<SupabaseAuthApi.AuthTokenResponse> resp = client.idTokenGrant(
                    anonKey,
                    "id_token",
                    new SupabaseAuthApi.IdTokenGrantRequest("google", idToken, isBlank(rawNonce) ? null : rawNonce)
            ).execute();
            if (!resp.isSuccessful() || resp.body() == null) {
                throw mapHttp(resp, false);
            }
            return persist(resp.body(), "");
        } catch (AuthException e) {
            throw e;
        } catch (IOException e) {
            throw new AuthException(AuthErrorKind.NETWORK, AuthMessages.NETWORK);
        }
    }

    @Override
    public void sendPasswordReset(@NonNull String email) throws AuthException {
        SupabaseAuthApi client = requireApi();
        String trimmed = email.trim();
        try {
            Response<Void> resp = client.recoverPassword(
                    anonKey,
                    new SupabaseAuthApi.RecoverPasswordRequest(trimmed)
            ).execute();
            if (!resp.isSuccessful()) {
                if (resp.code() == 429) {
                    throw new AuthException(AuthErrorKind.UNKNOWN, "Terlalu banyak permintaan. Tunggu beberapa menit lalu coba lagi.");
                }
                throw mapHttp(resp, false);
            }
        } catch (AuthException e) {
            throw e;
        } catch (IOException e) {
            throw new AuthException(AuthErrorKind.NETWORK, AuthMessages.NETWORK);
        }
    }

    @Override
    public void signOut() {
        AuthSession prev = currentSession;
        setSession(null);
        store.clear();
        SupabaseAuthApi client = getApiOrNull();
        if (client != null && prev != null) {
            try {
                client.logout(anonKey, "Bearer " + prev.accessToken).execute();
            } catch (Exception ignored) {
                // Best effort; local session is already cleared.
            }
        }
    }

    @NonNull
    private SupabaseAuthApi requireApi() throws AuthException {
        SupabaseAuthApi client = getApiOrNull();
        if (client == null) {
            throw new AuthException(AuthErrorKind.NOT_CONFIGURED, AuthMessages.NOT_CONFIGURED);
        }
        return client;
    }

    @NonNull
    private AuthSession persist(
            @NonNull SupabaseAuthApi.AuthTokenResponse response,
            @NonNull String fallbackEmail
    ) throws AuthException {
        String access = response.access_token;
        SupabaseAuthApi.AuthUserDto user = response.user;
        if (isBlank(access) || user == null || isBlank(user.id)) {
            throw new AuthException(AuthErrorKind.UNKNOWN, "Respons masuk tidak lengkap. Coba lagi.");
        }
        long expiresIn = response.expires_in != null ? response.expires_in.longValue() : 3600L;
        AuthSession session = new AuthSession(
                user.id,
                !isBlank(user.email) ? user.email : fallbackEmail,
                access,
                response.refresh_token,
                (System.currentTimeMillis() / 1000L) + expiresIn
        );
        store.save(session);
        setSession(session);
        return session;
    }

    @NonNull
    private AuthException mapHttp(@NonNull Response<?> resp, boolean isRegister) {
        String body = "";
        try {
            ResponseBody err = resp.errorBody();
            if (err != null) {
                body = err.string();
            }
        } catch (Exception ignored) {
        }
        int code = resp.code();
        if (isRegister && (code == 422 || body.toLowerCase(Locale.ROOT).contains("already"))) {
            return new AuthException(AuthErrorKind.ALREADY_REGISTERED, "Email sudah terdaftar. Masuk saja.");
        }
        if (code == 400 || code == 401 || code == 422) {
            if (isRegister) {
                return new AuthException(AuthErrorKind.UNKNOWN, "Pendaftaran ditolak server. Periksa email/kata sandi.");
            }
            return new AuthException(AuthErrorKind.INVALID_CREDENTIALS, "Email atau kata sandi salah.");
        }
        return new AuthException(AuthErrorKind.UNKNOWN, "Server bermasalah (HTTP " + code + "). Coba lagi.");
    }

    private static boolean isBlank(@Nullable String s) {
        return s == null || s.trim().isEmpty();
    }
}
