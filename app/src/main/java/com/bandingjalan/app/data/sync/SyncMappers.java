package com.bandingjalan.app.data.sync;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.bandingjalan.app.data.db.BudgetItemEntity;
import com.bandingjalan.app.data.db.CandidateEntity;
import com.bandingjalan.app.data.db.DecisionEntity;
import com.bandingjalan.app.data.db.HomeOriginEntity;
import com.bandingjalan.app.data.db.PlaceEntity;
import com.bandingjalan.app.data.db.TombstoneEntity;
import com.bandingjalan.app.data.db.TripGroupEntity;
import com.bandingjalan.app.data.db.VehicleProfileEntity;
import com.bandingjalan.app.data.db.WeatherSnapshotEntity;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.reflect.TypeToken;

import java.lang.reflect.Type;
import java.text.SimpleDateFormat;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;

/** Room <-> Supabase PostgREST mapping helpers. */
public final class SyncMappers {

    private SyncMappers() {}

    public static final Map<String, String> CLOUD_TABLE;
    public static final Map<String, String> ON_CONFLICT;
    public static final List<String> ALL_RECORD_TABLES = Collections.unmodifiableList(Arrays.asList(
            "trip_group", "candidate", "place", "budget_item",
            "weather_snapshot", "decision", "home_origin", "vehicle_profile", "tombstone"
    ));

    static {
        Map<String, String> ct = new LinkedHashMap<>();
        ct.put("trip_group", "trip_groups");
        ct.put("candidate", "candidates");
        ct.put("place", "places");
        ct.put("budget_item", "budget_items");
        ct.put("weather_snapshot", "weather_snapshots");
        ct.put("decision", "decisions");
        ct.put("home_origin", "home_origins");
        ct.put("vehicle_profile", "vehicle_profiles");
        ct.put("tombstone", "tombstones");
        CLOUD_TABLE = Collections.unmodifiableMap(ct);

        Map<String, String> oc = new LinkedHashMap<>();
        oc.put("trip_groups", "uuid");
        oc.put("candidates", "uuid");
        oc.put("places", "uuid");
        oc.put("budget_items", "uuid");
        oc.put("weather_snapshots", "candidate_uuid,date");
        oc.put("decisions", "group_uuid");
        oc.put("home_origins", "user_id");
        oc.put("vehicle_profiles", "user_id");
        oc.put("tombstones", "uuid");
        ON_CONFLICT = Collections.unmodifiableMap(oc);
    }

    private static final Gson GSON = new Gson();
    private static final Type MAP_TYPE = new TypeToken<Map<String, Object>>() {}.getType();

    /** Apply order: parents before children (reverse for deletes). */
    public static int applyRank(@NonNull String table) {
        switch (table) {
            case "trip_group":
            case "home_origin":
            case "vehicle_profile":
                return 0;
            case "candidate":
                return 1;
            case "decision":
                return 2;
            default:
                return 3;
        }
    }

    @NonNull
    public static String epochMsToIso(long ms) {
        SimpleDateFormat fmt = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US);
        fmt.setTimeZone(TimeZone.getTimeZone("UTC"));
        return fmt.format(new Date(ms));
    }

    public static long isoToEpochMs(@Nullable String s) {
        if (s == null || s.trim().isEmpty() || s.length() < 19) return 0L;
        try {
            SimpleDateFormat fmt = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US);
            fmt.setTimeZone(TimeZone.getTimeZone("UTC"));
            Date parsed = fmt.parse(s.substring(0, 19));
            if (parsed == null) return 0L;
            long base = parsed.getTime();
            long ms = 0L;
            int dot = s.indexOf('.', 19);
            if (dot >= 0) {
                StringBuilder frac = new StringBuilder();
                for (int i = dot + 1; i < s.length(); i++) {
                    char ch = s.charAt(i);
                    if (Character.isDigit(ch)) {
                        frac.append(ch);
                    } else {
                        break;
                    }
                }
                if (frac.length() > 0) {
                    while (frac.length() < 3) frac.append('0');
                    ms = Long.parseLong(frac.substring(0, 3));
                }
            }
            return base + ms;
        } catch (Exception e) {
            return 0L;
        }
    }

    @NonNull
    public static String toJson(@NonNull Map<String, Object> payload) {
        return GSON.toJson(payload);
    }

    @NonNull
    public static Map<String, Object> parsePayload(@NonNull SyncRecord record) {
        try {
            Map<String, Object> map = GSON.fromJson(record.payload, MAP_TYPE);
            return map != null ? map : Collections.emptyMap();
        } catch (Exception e) {
            return Collections.emptyMap();
        }
    }

    @Nullable
    public static String pStr(@NonNull Map<String, Object> map, @NonNull String key) {
        Object v = map.get(key);
        if (v == null) return null;
        return (v instanceof String) ? (String) v : v.toString();
    }

    @Nullable
    public static Long pLong(@NonNull Map<String, Object> map, @NonNull String key) {
        Object v = map.get(key);
        if (v instanceof Number) return ((Number) v).longValue();
        if (v instanceof String) {
            try {
                return (long) Double.parseDouble((String) v);
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }

    @Nullable
    public static Integer pInt(@NonNull Map<String, Object> map, @NonNull String key) {
        Long l = pLong(map, key);
        return l != null ? l.intValue() : null;
    }

    @Nullable
    public static Double pDouble(@NonNull Map<String, Object> map, @NonNull String key) {
        Object v = map.get(key);
        if (v instanceof Number) return ((Number) v).doubleValue();
        if (v instanceof String) {
            try {
                return Double.parseDouble((String) v);
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }

    @Nullable
    public static Long pEpoch(@NonNull Map<String, Object> map, @NonNull String key) {
        long ms = isoToEpochMs(pStr(map, key));
        return ms > 0L ? ms : null;
    }

    @NonNull
    public static Map<String, Object> groupPayload(@NonNull TripGroupEntity e) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("uuid", e.uuid);
        m.put("name", e.name);
        m.put("people_count", e.peopleCount);
        m.put("total_budget", e.totalBudget);
        m.put("activity_tags", e.activityTags);
        m.put("created_at", epochMsToIso(e.createdAt));
        m.put("updated_at", epochMsToIso(e.updatedAt));
        return m;
    }

    @NonNull
    public static Map<String, Object> candidatePayload(@NonNull CandidateEntity e, @NonNull String groupUuid) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("uuid", e.uuid);
        m.put("group_uuid", groupUuid);
        m.put("name", e.name);
        m.put("admin1", e.admin1);
        m.put("source", e.source);
        m.put("lat", e.lat);
        m.put("lng", e.lng);
        m.put("distance_m", e.distanceM);
        m.put("duration_s", e.durationS);
        m.put("tags", e.activityTags);
        m.put("expected_crowd", e.expectedCrowd);
        m.put("note", e.note);
        m.put("updated_at", epochMsToIso(e.updatedAt));
        return m;
    }

    @NonNull
    public static Map<String, Object> placePayload(@NonNull PlaceEntity e, @NonNull String candidateUuid) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("uuid", e.uuid);
        m.put("candidate_uuid", candidateUuid);
        m.put("name", e.name);
        m.put("category", e.category);
        m.put("est_cost", e.estCost);
        m.put("source", e.source);
        m.put("address", e.address);
        m.put("lat", e.lat);
        m.put("lng", e.lng);
        m.put("updated_at", epochMsToIso(e.updatedAt));
        return m;
    }

    @NonNull
    public static Map<String, Object> budgetPayload(@NonNull BudgetItemEntity e, @NonNull String candidateUuid) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("uuid", e.uuid);
        m.put("candidate_uuid", candidateUuid);
        m.put("label", e.label);
        m.put("est_cost", e.estCost);
        m.put("qty", e.qty);
        m.put("note", "");
        m.put("updated_at", epochMsToIso(e.updatedAt));
        return m;
    }

    @NonNull
    public static Map<String, Object> weatherPayload(@NonNull WeatherSnapshotEntity e, @NonNull String candidateUuid) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("candidate_uuid", candidateUuid);
        m.put("date", e.date);
        m.put("temp_min", e.tempMin);
        m.put("temp_max", e.tempMax);
        m.put("precip_prob", e.precipProb);
        m.put("weather_code", e.weatherCode);
        m.put("fetched_at", epochMsToIso(e.fetchedAt));
        m.put("updated_at", epochMsToIso(e.updatedAt));
        return m;
    }

    @NonNull
    public static Map<String, Object> decisionPayload(
            @NonNull DecisionEntity e,
            @NonNull String groupUuid,
            @NonNull String candidateUuid
    ) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("group_uuid", groupUuid);
        m.put("candidate_uuid", candidateUuid);
        m.put("date", e.plannedDate);
        m.put("created_at", epochMsToIso(e.createdAt));
        m.put("updated_at", epochMsToIso(e.updatedAt));
        return m;
    }

    @NonNull
    public static Map<String, Object> homePayload(@NonNull HomeOriginEntity e) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("name", e.name);
        m.put("admin1", e.admin1);
        m.put("lat", e.lat);
        m.put("lng", e.lng);
        m.put("updated_at", epochMsToIso(e.updatedAt));
        return m;
    }

    @NonNull
    public static Map<String, Object> vehiclePayload(@NonNull VehicleProfileEntity e) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("consumption_kmpl", e.consumptionKmpl);
        m.put("fuel_price_per_liter", e.fuelPricePerLiter);
        m.put("updated_at", epochMsToIso(e.updatedAt));
        return m;
    }

    @NonNull
    public static Map<String, Object> tombstonePayload(@NonNull TombstoneEntity t) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("uuid", t.uuid);
        m.put("entity_table", t.entityTable);
        m.put("deleted_at", epochMsToIso(t.deletedAt));
        return m;
    }

    @NonNull
    public static SyncRecord groupRecord(@NonNull TripGroupEntity e) {
        return new SyncRecord("trip_group", e.uuid, e.updatedAt, e.dirty == 1, false, toJson(groupPayload(e)));
    }

    @NonNull
    public static SyncRecord candidateRecord(@NonNull CandidateEntity e, @NonNull String groupUuid) {
        return new SyncRecord("candidate", e.uuid, e.updatedAt, e.dirty == 1, false, toJson(candidatePayload(e, groupUuid)));
    }

    @NonNull
    public static SyncRecord placeRecord(@NonNull PlaceEntity e, @NonNull String candidateUuid) {
        return new SyncRecord("place", e.uuid, e.updatedAt, e.dirty == 1, false, toJson(placePayload(e, candidateUuid)));
    }

    @NonNull
    public static SyncRecord budgetRecord(@NonNull BudgetItemEntity e, @NonNull String candidateUuid) {
        return new SyncRecord("budget_item", e.uuid, e.updatedAt, e.dirty == 1, false, toJson(budgetPayload(e, candidateUuid)));
    }

    @NonNull
    public static SyncRecord weatherRecord(@NonNull WeatherSnapshotEntity e, @NonNull String candidateUuid) {
        return new SyncRecord(
                "weather_snapshot",
                candidateUuid + "#" + e.date,
                e.updatedAt,
                e.dirty == 1,
                false,
                toJson(weatherPayload(e, candidateUuid))
        );
    }

    @NonNull
    public static SyncRecord decisionRecord(
            @NonNull DecisionEntity e,
            @NonNull String groupUuid,
            @NonNull String candidateUuid
    ) {
        return new SyncRecord("decision", groupUuid, e.updatedAt, e.dirty == 1, false, toJson(decisionPayload(e, groupUuid, candidateUuid)));
    }

    @NonNull
    public static SyncRecord homeRecord(@NonNull HomeOriginEntity e) {
        return new SyncRecord("home_origin", e.userId, e.updatedAt, e.dirty == 1, false, toJson(homePayload(e)));
    }

    @NonNull
    public static SyncRecord vehicleRecord(@NonNull VehicleProfileEntity e) {
        return new SyncRecord("vehicle_profile", e.userId, e.updatedAt, e.dirty == 1, false, toJson(vehiclePayload(e)));
    }

    @NonNull
    public static SyncRecord tombstoneRecord(@NonNull TombstoneEntity t) {
        return new SyncRecord("tombstone", t.uuid, t.deletedAt, true, false, toJson(tombstonePayload(t)));
    }

    @Nullable
    private static String jStr(@NonNull JsonObject row, @NonNull String key) {
        JsonElement el = row.get(key);
        if (el == null || !el.isJsonPrimitive()) return null;
        return el.getAsString();
    }

    @NonNull
    public static SyncRecord recordFromCloudRow(@NonNull String recordTable, @NonNull JsonObject row) {
        String uuid;
        switch (recordTable) {
            case "weather_snapshot": {
                String cu = jStr(row, "candidate_uuid");
                String dt = jStr(row, "date");
                uuid = (cu != null ? cu : "") + "#" + (dt != null ? dt : "");
                break;
            }
            case "decision": {
                String gu = jStr(row, "group_uuid");
                uuid = gu != null ? gu : "";
                break;
            }
            case "home_origin":
            case "vehicle_profile": {
                String uid = jStr(row, "user_id");
                uuid = uid != null ? uid : "";
                break;
            }
            default: {
                String u = jStr(row, "uuid");
                uuid = u != null ? u : "";
                break;
            }
        }
        long updatedAt = isoToEpochMs(jStr(row, "updated_at"));
        if (updatedAt <= 0L) updatedAt = isoToEpochMs(jStr(row, "fetched_at"));
        if (updatedAt <= 0L) updatedAt = isoToEpochMs(jStr(row, "created_at"));
        return new SyncRecord(recordTable, uuid, updatedAt, false, false, row.toString());
    }

    @NonNull
    public static SyncRecord deletedRecordFromTombstoneRow(@NonNull JsonObject row) {
        String entityTable = jStr(row, "entity_table");
        String uuid = jStr(row, "uuid");
        return new SyncRecord(
                entityTable != null ? entityTable : "",
                uuid != null ? uuid : "",
                isoToEpochMs(jStr(row, "deleted_at")),
                false,
                true,
                row.toString()
        );
    }
}
