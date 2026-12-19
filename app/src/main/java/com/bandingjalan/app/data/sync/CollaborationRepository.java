package com.bandingjalan.app.data.sync;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.TimeUnit;

import okhttp3.Interceptor;
import okhttp3.OkHttpClient;
import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.Response;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;
import retrofit2.http.Body;
import retrofit2.http.POST;

/** PostgREST RPC client for collaborative trip invite codes, joining, and member listing. */
public final class CollaborationRepository {

    public static final class TripMember {
        @NonNull public final String userId;
        @NonNull public final String email;
        @NonNull public final String role;

        public TripMember(@NonNull String userId, @NonNull String email, @NonNull String role) {
            this.userId = userId;
            this.email = email;
            this.role = role;
        }
    }

    public static final class InviteInfo {
        @NonNull public final String code;
        @NonNull public final List<TripMember> members;

        public InviteInfo(@NonNull String code, @NonNull List<TripMember> members) {
            this.code = code;
            this.members = members;
        }
    }

    public static final class JoinResult {
        @NonNull public final String groupUuid;
        @NonNull public final String groupName;
        @NonNull public final String code;

        public JoinResult(@NonNull String groupUuid, @NonNull String groupName, @NonNull String code) {
            this.groupUuid = groupUuid;
            this.groupName = groupName;
            this.code = code;
        }
    }

    private interface CollabApi {
        @POST("rpc/create_trip_invite")
        Call<JsonElement> createTripInvite(@Body JsonObject body);

        @POST("rpc/join_trip_by_code")
        Call<JsonObject> joinTripByCode(@Body JsonObject body);

        @POST("rpc/list_trip_members")
        Call<JsonArray> listTripMembers(@Body JsonObject body);
    }

    private final String baseUrl;
    private final String apiKey;
    private final PostgrestRemoteDataSource.TokenSupplier accessToken;
    private volatile CollabApi api;

    public CollaborationRepository(
            @NonNull String baseUrl,
            @NonNull String apiKey,
            @NonNull PostgrestRemoteDataSource.TokenSupplier accessToken
    ) {
        this.baseUrl = baseUrl;
        this.apiKey = apiKey;
        this.accessToken = accessToken;
    }

    private CollabApi getApi() {
        if (api == null) {
            synchronized (this) {
                if (api == null) {
                    Interceptor authInterceptor = chain -> {
                        String token = accessToken.getAccessToken();
                        if (token.trim().isEmpty()) {
                            throw new IOException("Sesi belum aktif. Masuk ulang terlebih dahulu.");
                        }
                        return chain.proceed(
                                chain.request().newBuilder()
                                        .header("apikey", apiKey)
                                        .header("Authorization", "Bearer " + token)
                                        .build()
                        );
                    };
                    OkHttpClient client = new OkHttpClient.Builder()
                            .connectTimeout(10, TimeUnit.SECONDS)
                            .readTimeout(15, TimeUnit.SECONDS)
                            .addInterceptor(authInterceptor)
                            .build();
                    api = new Retrofit.Builder()
                            .baseUrl(normalizeBaseUrl(baseUrl))
                            .client(client)
                            .addConverterFactory(GsonConverterFactory.create())
                            .build()
                            .create(CollabApi.class);
                }
            }
        }
        return api;
    }

    @NonNull
    public InviteInfo getOrCreateInvite(@NonNull String groupUuid) throws IOException {
        JsonObject req = new JsonObject();
        req.addProperty("p_group_uuid", groupUuid);

        Response<JsonElement> resp = getApi().createTripInvite(req).execute();
        if (!resp.isSuccessful() || resp.body() == null || !resp.body().isJsonPrimitive()) {
            throw new IOException(extractServerError(resp, "Gagal membuat kode undangan kolaborasi."));
        }
        String code = resp.body().getAsString().trim();
        List<TripMember> members = listMembers(groupUuid);
        return new InviteInfo(code, members);
    }

    @NonNull
    public JoinResult joinByCode(@NonNull String rawCode) throws IOException {
        String clean = normalizeCode(rawCode);
        if (clean.length() < 4) {
            throw new IOException("Masukkan kode undangan 6 karakter yang valid.");
        }
        JsonObject req = new JsonObject();
        req.addProperty("p_code", clean);

        Response<JsonObject> resp = getApi().joinTripByCode(req).execute();
        if (!resp.isSuccessful() || resp.body() == null) {
            throw new IOException(extractServerError(resp, "Kode undangan tidak ditemukan atau sudah tidak berlaku."));
        }
        JsonObject body = resp.body();
        String groupUuid = str(body, "group_uuid");
        String groupName = str(body, "group_name");
        String code = str(body, "code");
        if (groupUuid.isEmpty()) {
            throw new IOException("Respons gabung trip tidak lengkap.");
        }
        return new JoinResult(groupUuid, groupName.isEmpty() ? "Trip Bersama" : groupName, code.isEmpty() ? clean : code);
    }

    @NonNull
    public List<TripMember> listMembers(@NonNull String groupUuid) throws IOException {
        JsonObject req = new JsonObject();
        req.addProperty("p_group_uuid", groupUuid);

        Response<JsonArray> resp = getApi().listTripMembers(req).execute();
        if (!resp.isSuccessful() || resp.body() == null) {
            return Collections.emptyList();
        }
        List<TripMember> out = new ArrayList<>();
        for (JsonElement el : resp.body()) {
            if (!el.isJsonObject()) continue;
            JsonObject o = el.getAsJsonObject();
            String uid = str(o, "user_id");
            String email = str(o, "email");
            String role = str(o, "role");
            out.add(new TripMember(uid, email.isEmpty() ? "Anggota" : email, role.isEmpty() ? "editor" : role));
        }
        return out;
    }

    @NonNull
    public static String normalizeCode(@Nullable String raw) {
        if (raw == null) return "";
        return raw.replaceAll("[^A-Za-z0-9]", "").toUpperCase(java.util.Locale.US);
    }

    @NonNull
    public static String formatCodeDisplay(@NonNull String code) {
        String clean = normalizeCode(code);
        if (clean.length() == 6) {
            return clean.substring(0, 3) + " " + clean.substring(3);
        }
        return clean;
    }

    @NonNull
    private static String str(@NonNull JsonObject obj, @NonNull String key) {
        JsonElement el = obj.get(key);
        return (el != null && el.isJsonPrimitive()) ? el.getAsString() : "";
    }

    @NonNull
    private static String extractServerError(@NonNull Response<?> resp, @NonNull String fallback) {
        try {
            ResponseBody err = resp.errorBody();
            if (err != null) {
                String raw = err.string();
                JsonElement parsed = JsonParser.parseString(raw);
                if (parsed.isJsonObject()) {
                    String msg = str(parsed.getAsJsonObject(), "message");
                    if (!msg.isEmpty()) return msg;
                }
            }
        } catch (Exception ignored) {
        }
        return fallback;
    }

    @NonNull
    private static String normalizeBaseUrl(@NonNull String raw) {
        String trimmed = raw.trim();
        while (trimmed.endsWith("/")) {
            trimmed = trimmed.substring(0, trimmed.length() - 1);
        }
        return trimmed.endsWith("/rest/v1") ? (trimmed + "/") : (trimmed + "/rest/v1/");
    }
}
