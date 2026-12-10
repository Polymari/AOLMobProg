package com.bandingjalan.app.data.sync

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.http.QueryMap
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Live FA-3 transport: Supabase PostgREST over the §4 cloud schema.
 * Every table is RLS-gated to its owner; the publishable/anon key alone
 * grants nothing — requests carry the signed-in user's access token.
 * Failures throw [IOException]; the sync runner leaves dirty flags set
 * (spec §5.3: sync is never on a user-visible path, never dialogs).
 */
class PostgrestRemoteDataSource(
    baseUrl: String,
    private val apiKey: String,
    private val accessToken: () -> String,
) : RemoteDataSource {

    private interface PostgrestApi {
        @GET("{table}")
        suspend fun getRows(
            @Path("table") table: String,
            @QueryMap options: Map<String, String>,
        ): List<JsonObject>

        @POST("{table}")
        suspend fun upsert(
            @Path("table") table: String,
            @Query("on_conflict") onConflict: String,
            @Header("Prefer") prefer: String,
            @Body rows: List<JsonObject>,
        ): Response<Unit>
    }

    private val api: PostgrestApi by lazy {
        val authInterceptor = Interceptor { chain ->
            val token = accessToken()
            if (token.isBlank()) throw IOException("Sesi tidak tersedia untuk sinkronisasi.")
            chain.proceed(
                chain.request().newBuilder()
                    .header("apikey", apiKey)
                    .header("Authorization", "Bearer $token")
                    .build(),
            )
        }
        val client = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .addInterceptor(authInterceptor)
            .build()
        Retrofit.Builder()
            // PostgREST lives under /rest/v1/ — SUPABASE_URL is the project root.
            .baseUrl(normalizeBaseUrl(baseUrl))
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(PostgrestApi::class.java)
    }

    override suspend fun pull(userId: String, sinceEpochMs: Long): List<SyncRecord> {
        if (userId.isBlank()) throw IOException("Sesi tidak tersedia untuk sinkronisasi.")
        val sinceIso = SyncMappers.epochMsToIso(sinceEpochMs)
        val out = mutableListOf<SyncRecord>()
        for (recordTable in SyncMappers.ALL_RECORD_TABLES) {
            val cloudTable = SyncMappers.CLOUD_TABLE.getValue(recordTable)
            val filterCol = if (recordTable == "tombstone") "deleted_at" else "updated_at"
            val rows = api.getRows(
                cloudTable,
                mapOf(
                    "select" to "*",
                    "user_id" to "eq.$userId",
                    filterCol to "gt.$sinceIso",
                    "order" to "$filterCol.asc",
                    "limit" to "1000",
                ),
            )
            for (row in rows) {
                out += if (recordTable == "tombstone") {
                    SyncMappers.deletedRecordFromTombstoneRow(row)
                } else {
                    SyncMappers.recordFromCloudRow(recordTable, row)
                }
            }
        }
        return out
    }

    override suspend fun push(userId: String, records: List<SyncRecord>): Int {
        if (userId.isBlank()) throw IOException("Sesi tidak tersedia untuk sinkronisasi.")
        var accepted = 0
        // groupBy preserves encounter order (planner already put parents first).
        for ((recordTable, tableRecords) in records.groupBy { it.table }) {
            val cloudTable = SyncMappers.CLOUD_TABLE[recordTable]
                ?: throw IOException("Tabel tidak dikenal: $recordTable")
            val rows = tableRecords.map { record ->
                val row = try {
                    JsonParser.parseString(record.payload).asJsonObject
                } catch (e: Exception) {
                    JsonObject()
                }
                row.addProperty("user_id", userId)
                row.addProperty("updated_at", SyncMappers.epochMsToIso(record.updatedAt))
                if (recordTable == "tombstone") {
                    row.addProperty("deleted_at", SyncMappers.epochMsToIso(record.updatedAt))
                }
                row
            }
            val response = api.upsert(
                cloudTable,
                SyncMappers.ON_CONFLICT.getValue(cloudTable),
                "resolution=merge-duplicates,return=minimal",
                rows,
            )
            if (!response.isSuccessful) {
                throw IOException("Push $cloudTable gagal (HTTP ${response.code()}).")
            }
            accepted += tableRecords.size
        }
        return accepted
    }

    private fun normalizeBaseUrl(raw: String): String {
        val trimmed = raw.trim().trimEnd('/')
        return if (trimmed.endsWith("/rest/v1")) "$trimmed/" else "$trimmed/rest/v1/"
    }
}
