package com.bandingjalan.app.data.sync;

import androidx.annotation.NonNull;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import okhttp3.Interceptor;
import okhttp3.OkHttpClient;
import retrofit2.Call;
import retrofit2.Response;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;
import retrofit2.http.Body;
import retrofit2.http.GET;
import retrofit2.http.Header;
import retrofit2.http.POST;
import retrofit2.http.Path;
import retrofit2.http.Query;
import retrofit2.http.QueryMap;

/** Live Supabase PostgREST transport over the cloud schema. */
public final class PostgrestRemoteDataSource implements RemoteDataSource {

    public interface TokenSupplier {
        @NonNull
        String getAccessToken();
    }

    private interface PostgrestApi {
        @GET("{table}")
        Call<List<JsonObject>> getRows(
                @Path("table") String table,
                @QueryMap Map<String, String> options
        );

        @POST("{table}")
        Call<Void> upsert(
                @Path("table") String table,
                @Query("on_conflict") String onConflict,
                @Header("Prefer") String prefer,
                @Body List<JsonObject> rows
        );
    }

    private final String baseUrl;
    private final String apiKey;
    private final TokenSupplier accessToken;
    private volatile PostgrestApi api;

    public PostgrestRemoteDataSource(
            @NonNull String baseUrl,
            @NonNull String apiKey,
            @NonNull TokenSupplier accessToken
    ) {
        this.baseUrl = baseUrl;
        this.apiKey = apiKey;
        this.accessToken = accessToken;
    }

    private PostgrestApi getApi() {
        if (api == null) {
            synchronized (this) {
                if (api == null) {
                    Interceptor authInterceptor = chain -> {
                        String token = accessToken.getAccessToken();
                        if (token.trim().isEmpty()) {
                            throw new IOException("Sesi tidak tersedia untuk sinkronisasi.");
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
                            .create(PostgrestApi.class);
                }
            }
        }
        return api;
    }

    @NonNull
    @Override
    public List<SyncRecord> pull(@NonNull String userId, long sinceEpochMs) throws IOException {
        if (userId.trim().isEmpty()) {
            throw new IOException("Sesi tidak tersedia untuk sinkronisasi.");
        }
        String sinceIso = SyncMappers.epochMsToIso(sinceEpochMs);
        List<SyncRecord> out = new ArrayList<>();
        for (String recordTable : SyncMappers.ALL_RECORD_TABLES) {
            String cloudTable = SyncMappers.CLOUD_TABLE.get(recordTable);
            if (cloudTable == null) continue;
            String filterCol = "tombstone".equals(recordTable) ? "deleted_at" : "updated_at";
            Map<String, String> query = new LinkedHashMap<>();
            query.put("select", "*");
            // Personal tables remain strictly scoped by user_id; trip-scoped tables rely on
            // Supabase RLS (can_access_trip) so both owned and shared collaborative trips sync.
            if ("home_origin".equals(recordTable)
                    || "vehicle_profile".equals(recordTable)
                    || "tombstone".equals(recordTable)) {
                query.put("user_id", "eq." + userId);
            }
            query.put(filterCol, "gt." + sinceIso);
            query.put("order", filterCol + ".asc");
            query.put("limit", "1000");

            Response<List<JsonObject>> resp = getApi().getRows(cloudTable, query).execute();
            if (!resp.isSuccessful()) {
                throw new IOException("Pull " + cloudTable + " gagal (HTTP " + resp.code() + ").");
            }
            List<JsonObject> rows = resp.body();
            if (rows == null) continue;
            for (JsonObject row : rows) {
                if ("tombstone".equals(recordTable)) {
                    out.add(SyncMappers.deletedRecordFromTombstoneRow(row));
                } else {
                    out.add(SyncMappers.recordFromCloudRow(recordTable, row));
                }
            }
        }
        return out;
    }

    @Override
    public int push(@NonNull String userId, @NonNull List<SyncRecord> records) throws IOException {
        if (userId.trim().isEmpty()) {
            throw new IOException("Sesi tidak tersedia untuk sinkronisasi.");
        }
        int accepted = 0;
        Map<String, List<SyncRecord>> byTable = new LinkedHashMap<>();
        for (SyncRecord r : records) {
            byTable.computeIfAbsent(r.table, k -> new ArrayList<>()).add(r);
        }
        for (Map.Entry<String, List<SyncRecord>> entry : byTable.entrySet()) {
            String recordTable = entry.getKey();
            List<SyncRecord> tableRecords = entry.getValue();
            String cloudTable = SyncMappers.CLOUD_TABLE.get(recordTable);
            String onConflict = cloudTable != null ? SyncMappers.ON_CONFLICT.get(cloudTable) : null;
            if (cloudTable == null || onConflict == null) {
                throw new IOException("Tabel tidak dikenal: " + recordTable);
            }
            List<JsonObject> rows = new ArrayList<>(tableRecords.size());
            for (SyncRecord record : tableRecords) {
                JsonObject row;
                try {
                    row = JsonParser.parseString(record.payload).getAsJsonObject();
                } catch (Exception e) {
                    row = new JsonObject();
                }
                row.addProperty("user_id", userId);
                row.addProperty("updated_at", SyncMappers.epochMsToIso(record.updatedAt));
                if ("tombstone".equals(recordTable)) {
                    row.addProperty("deleted_at", SyncMappers.epochMsToIso(record.updatedAt));
                }
                rows.add(row);
            }
            Response<Void> resp = getApi().upsert(
                    cloudTable,
                    onConflict,
                    "resolution=merge-duplicates,return=minimal",
                    rows
            ).execute();
            if (!resp.isSuccessful()) {
                throw new IOException("Push " + cloudTable + " gagal (HTTP " + resp.code() + ").");
            }
            accepted += tableRecords.size();
        }
        return accepted;
    }

    private static String normalizeBaseUrl(@NonNull String raw) {
        String trimmed = raw.trim();
        while (trimmed.endsWith("/")) {
            trimmed = trimmed.substring(0, trimmed.length() - 1);
        }
        return trimmed.endsWith("/rest/v1") ? (trimmed + "/") : (trimmed + "/rest/v1/");
    }
}
