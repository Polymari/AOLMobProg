package com.bandingjalan.app.data.sync;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.bandingjalan.app.data.db.BandingJalanDatabase;
import com.bandingjalan.app.data.db.BudgetItemEntity;
import com.bandingjalan.app.data.db.CandidateEntity;
import com.bandingjalan.app.data.db.DbConstants;
import com.bandingjalan.app.data.db.DecisionEntity;
import com.bandingjalan.app.data.db.HomeOriginEntity;
import com.bandingjalan.app.data.db.PlaceEntity;
import com.bandingjalan.app.data.db.TombstoneEntity;
import com.bandingjalan.app.data.db.TripGroupEntity;
import com.bandingjalan.app.data.db.VehicleProfileEntity;
import com.bandingjalan.app.data.db.WeatherSnapshotEntity;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Wires Room rows into SyncEngine against the remote PostgREST data source. */
public final class RoomSyncRunner {
    private static final String TAG = "BandingJalanSync";

    private final SharedPreferences prefs;
    private final BandingJalanDatabase database;
    private final RemoteDataSource remote;
    private final SyncEngine engine;

    public RoomSyncRunner(
            @NonNull Context context,
            @NonNull BandingJalanDatabase database,
            @NonNull RemoteDataSource remote
    ) {
        this(context, database, remote, new SyncEngine(remote));
    }

    public RoomSyncRunner(
            @NonNull Context context,
            @NonNull BandingJalanDatabase database,
            @NonNull RemoteDataSource remote,
            @NonNull SyncEngine engine
    ) {
        this.prefs = context.getApplicationContext().getSharedPreferences("sync_state", Context.MODE_PRIVATE);
        this.database = database;
        this.remote = remote;
        this.engine = engine;
    }

    private String lastPullKey(@NonNull String userId) {
        return "last_pull_" + userId;
    }

    /** Resets the pull cursor so the next sync fetches full history (e.g. after joining a shared trip). */
    public void resetPullCursor(@NonNull String userId) {
        if (!userId.trim().isEmpty()) {
            prefs.edit().putLong(lastPullKey(userId), 0L).apply();
        }
    }

    @NonNull
    public SyncRunResult syncNow(@NonNull String userId) {
        if (userId.trim().isEmpty()) {
            return new SyncRunResult(false, "Belum masuk.");
        }
        try {
            List<SyncRecord> local = new ArrayList<>();
            List<TombstoneEntity> tombstoneEntities = new ArrayList<>();
            gatherLocal(userId, local, tombstoneEntities);

            List<SyncRecord> tombstoneRecords = new ArrayList<>(tombstoneEntities.size());
            for (TombstoneEntity t : tombstoneEntities) {
                tombstoneRecords.add(new SyncRecord(t.entityTable, t.uuid, t.deletedAt, true, true));
            }
            long lastPull = prefs.getLong(lastPullKey(userId), 0L);
            SyncOutcome outcome = engine.syncOnce(userId, local, tombstoneRecords, lastPull);
            int applied = applyRemoteRecords(outcome.plan.apply, userId);
            clearDirtyForPushed(outcome.pushedClean, userId);
            pushTombstones(userId, tombstoneEntities);
            prefs.edit().putLong(lastPullKey(userId), outcome.newLastPullAt).apply();
            return new SyncRunResult(true, outcome.acceptedPushes, applied, "Sinkronisasi selesai.");
        } catch (Exception e) {
            Log.w(TAG, "syncNow gagal untuk user: " + e.getMessage());
            return new SyncRunResult(false, "Sinkronisasi tertunda — coba lagi nanti.");
        }
    }

    private void gatherLocal(
            @NonNull String userId,
            @NonNull List<SyncRecord> records,
            @NonNull List<TombstoneEntity> tombstonesOut
    ) {
        List<TripGroupEntity> groups = database.tripGroupDao().getAllForUserOnce(userId);
        Map<Long, String> groupUuidById = new HashMap<>();
        for (TripGroupEntity g : groups) {
            if (!isBlank(g.uuid)) {
                groupUuidById.put(g.id, g.uuid);
                records.add(SyncMappers.groupRecord(g));
            }
        }
        List<CandidateEntity> candidates = database.candidateDao().getForUserOnce(userId);
        Map<Long, String> candidateUuidById = new HashMap<>();
        for (CandidateEntity c : candidates) {
            if (!isBlank(c.uuid)) {
                candidateUuidById.put(c.id, c.uuid);
                String gu = groupUuidById.get(c.groupId);
                if (gu != null) {
                    records.add(SyncMappers.candidateRecord(c, gu));
                }
            }
        }
        for (PlaceEntity p : database.placeDao().getForUserOnce(userId)) {
            String cu = candidateUuidById.get(p.candidateId);
            if (cu != null && !isBlank(p.uuid)) {
                records.add(SyncMappers.placeRecord(p, cu));
            }
        }
        for (BudgetItemEntity b : database.budgetItemDao().getForUserOnce(userId)) {
            String cu = candidateUuidById.get(b.candidateId);
            if (cu != null && !isBlank(b.uuid)) {
                records.add(SyncMappers.budgetRecord(b, cu));
            }
        }
        for (WeatherSnapshotEntity w : database.weatherSnapshotDao().getForUserOnce(userId)) {
            String cu = candidateUuidById.get(w.candidateId);
            if (cu != null) {
                records.add(SyncMappers.weatherRecord(w, cu));
            }
        }
        for (DecisionEntity d : database.decisionDao().getAllForUserOnce(userId)) {
            String gu = groupUuidById.get(d.groupId);
            String cu = candidateUuidById.get(d.candidateId);
            if (gu != null && cu != null) {
                records.add(SyncMappers.decisionRecord(d, gu, cu));
            }
        }
        HomeOriginEntity home = database.homeOriginDao().getForUserOnce(userId);
        if (home != null && !isBlank(home.userId)) {
            records.add(SyncMappers.homeRecord(home));
        }
        VehicleProfileEntity vehicle = database.vehicleProfileDao().getForUserOnce(userId);
        if (vehicle != null && !isBlank(vehicle.userId)) {
            records.add(SyncMappers.vehicleRecord(vehicle));
        }
        for (TombstoneEntity t : database.tombstoneDao().getAllOnce()) {
            if (!isBlank(t.uuid)) {
                tombstonesOut.add(t);
            }
        }
    }

    private void pushTombstones(@NonNull String userId, @NonNull List<TombstoneEntity> tombstones) {
        if (tombstones.isEmpty()) return;
        try {
            List<SyncRecord> payload = new ArrayList<>(tombstones.size());
            for (TombstoneEntity t : tombstones) {
                payload.add(SyncMappers.tombstoneRecord(t));
            }
            remote.push(userId, payload);
            for (TombstoneEntity t : tombstones) {
                database.tombstoneDao().deleteByUuid(t.uuid, t.entityTable);
            }
        } catch (Exception e) {
            Log.w(TAG, "pushTombstones gagal (akan dicoba lagi): " + e.getMessage());
        }
    }

    private void clearDirtyForPushed(@NonNull List<SyncRecord> records, @NonNull String userId) {
        for (SyncRecord record : records) {
            try {
                switch (record.table) {
                    case "trip_group":
                        database.tripGroupDao().clearDirtyByUuid(record.uuid);
                        break;
                    case "candidate":
                        database.candidateDao().clearDirtyByUuid(record.uuid);
                        break;
                    case "place":
                        database.placeDao().clearDirtyByUuid(record.uuid);
                        break;
                    case "budget_item":
                        database.budgetItemDao().clearDirtyByUuid(record.uuid);
                        break;
                    case "home_origin":
                        database.homeOriginDao().clearDirtyForUser(userId);
                        break;
                    case "vehicle_profile":
                        database.vehicleProfileDao().clearDirtyForUser(userId);
                        break;
                    case "weather_snapshot": {
                        Map<String, Object> p = SyncMappers.parsePayload(record);
                        String cu = SyncMappers.pStr(p, "candidate_uuid");
                        String date = SyncMappers.pStr(p, "date");
                        CandidateEntity cand = cu != null ? database.candidateDao().getByUuidOnce(cu) : null;
                        if (cand != null && date != null) {
                            database.weatherSnapshotDao().clearDirty(cand.id, date);
                        }
                        break;
                    }
                    case "decision": {
                        TripGroupEntity g = database.tripGroupDao().getByUuidOnce(record.uuid);
                        if (g != null) {
                            database.decisionDao().clearDirtyForGroup(g.id);
                        }
                        break;
                    }
                    default:
                        break;
                }
            } catch (Exception e) {
                Log.w(TAG, "clearDirty " + record.getKey() + " gagal: " + e.getMessage());
            }
        }
    }

    public int applyRemoteRecords(@NonNull List<SyncRecord> records, @NonNull String userId) {
        if (records.isEmpty()) return 0;
        final int[] applied = {0};
        database.runInTransaction(() -> {
            List<SyncRecord> deletes = new ArrayList<>();
            List<SyncRecord> upserts = new ArrayList<>();
            for (SyncRecord r : records) {
                if (r.deleted) deletes.add(r);
                else upserts.add(r);
            }
            deletes.sort((a, b) -> Integer.compare(SyncMappers.applyRank(b.table), SyncMappers.applyRank(a.table)));
            for (SyncRecord r : deletes) {
                try {
                    if (applyDelete(r)) applied[0]++;
                } catch (Exception e) {
                    Log.w(TAG, "applyDelete " + r.getKey() + " gagal: " + e.getMessage());
                }
            }
            upserts.sort(Comparator.comparingInt(r -> SyncMappers.applyRank(r.table)));
            for (SyncRecord r : upserts) {
                try {
                    if (applyUpsert(r, userId)) applied[0]++;
                } catch (Exception e) {
                    Log.w(TAG, "applyUpsert " + r.getKey() + " gagal: " + e.getMessage());
                }
            }
        });
        return applied[0];
    }

    private boolean applyDelete(@NonNull SyncRecord record) {
        switch (record.table) {
            case "trip_group":
                database.tripGroupDao().deleteByUuid(record.uuid);
                break;
            case "candidate":
                database.candidateDao().deleteByUuid(record.uuid);
                break;
            case "place":
                database.placeDao().deleteByUuid(record.uuid);
                break;
            case "budget_item":
                database.budgetItemDao().deleteByUuid(record.uuid);
                break;
            case "weather_snapshot": {
                Map<String, Object> p = SyncMappers.parsePayload(record);
                String cu = SyncMappers.pStr(p, "candidate_uuid");
                String date = SyncMappers.pStr(p, "date");
                CandidateEntity cand = cu != null ? database.candidateDao().getByUuidOnce(cu) : null;
                if (cand != null && date != null) {
                    database.weatherSnapshotDao().deleteForCandidateDate(cand.id, date);
                }
                break;
            }
            case "decision": {
                TripGroupEntity g = database.tripGroupDao().getByUuidOnce(record.uuid);
                if (g != null) {
                    database.decisionDao().deleteForGroup(g.id);
                }
                break;
            }
            default:
                return false;
        }
        if (("trip_group".equals(record.table)
                || "candidate".equals(record.table)
                || "place".equals(record.table)
                || "budget_item".equals(record.table))
                && !isBlank(record.uuid)) {
            database.tombstoneDao().insertAll(
                    Collections.singletonList(new TombstoneEntity(record.uuid, record.table, record.updatedAt))
            );
        }
        return true;
    }

    private boolean applyUpsert(@NonNull SyncRecord record, @NonNull String userId) {
        Map<String, Object> p = SyncMappers.parsePayload(record);
        switch (record.table) {
            case "trip_group": {
                TripGroupEntity existing = database.tripGroupDao().getByUuidOnce(record.uuid);
                String name = SyncMappers.pStr(p, "name");
                if (name == null && existing != null) name = existing.name;
                if (name == null) return false;
                Integer people = SyncMappers.pInt(p, "people_count");
                Long budget = SyncMappers.pLong(p, "total_budget");
                String tags = SyncMappers.pStr(p, "activity_tags");
                Long created = SyncMappers.pEpoch(p, "created_at");
                TripGroupEntity entity = new TripGroupEntity(
                        existing != null ? existing.id : 0L,
                        name,
                        people != null ? people : (existing != null ? existing.peopleCount : 1),
                        budget != null ? budget : (existing != null ? existing.totalBudget : 0L),
                        tags != null ? tags : "",
                        created != null ? created : (existing != null ? existing.createdAt : record.updatedAt),
                        record.uuid,
                        userId,
                        record.updatedAt,
                        0
                );
                if (existing != null) database.tripGroupDao().update(entity);
                else database.tripGroupDao().insert(entity);
                return true;
            }
            case "candidate": {
                String groupUuid = SyncMappers.pStr(p, "group_uuid");
                if (groupUuid == null) return false;
                TripGroupEntity group = database.tripGroupDao().getByUuidOnce(groupUuid);
                if (group == null) return false;
                CandidateEntity existing = database.candidateDao().getByUuidOnce(record.uuid);
                String name = SyncMappers.pStr(p, "name");
                if (name == null && existing != null) name = existing.name;
                if (name == null) return false;
                String source = SyncMappers.pStr(p, "source");
                if (source == null) source = existing != null ? existing.source : DbConstants.SOURCE_API;
                String tags = SyncMappers.pStr(p, "tags");
                String note = SyncMappers.pStr(p, "note");
                CandidateEntity entity = new CandidateEntity(
                        existing != null ? existing.id : 0L,
                        group.id,
                        source,
                        name,
                        SyncMappers.pStr(p, "admin1"),
                        SyncMappers.pDouble(p, "lat"),
                        SyncMappers.pDouble(p, "lng"),
                        SyncMappers.pDouble(p, "distance_m"),
                        SyncMappers.pDouble(p, "duration_s"),
                        tags != null ? tags : "",
                        SyncMappers.pInt(p, "expected_crowd"),
                        note != null ? note : "",
                        existing != null ? existing.createdAt : record.updatedAt,
                        record.uuid,
                        record.updatedAt,
                        0
                );
                if (existing != null) database.candidateDao().update(entity);
                else database.candidateDao().insert(entity);
                return true;
            }
            case "place": {
                CandidateEntity cand = resolveCandidate(p);
                if (cand == null) return false;
                PlaceEntity existing = database.placeDao().getByUuidOnce(record.uuid);
                String name = SyncMappers.pStr(p, "name");
                if (name == null && existing != null) name = existing.name;
                if (name == null) return false;
                String cat = SyncMappers.pStr(p, "category");
                Long estCost = SyncMappers.pLong(p, "est_cost");
                String src = SyncMappers.pStr(p, "source");
                PlaceEntity entity = new PlaceEntity(
                        existing != null ? existing.id : 0L,
                        cand.id,
                        name,
                        cat != null ? cat : "",
                        SyncMappers.pStr(p, "address"),
                        SyncMappers.pDouble(p, "lat"),
                        SyncMappers.pDouble(p, "lng"),
                        estCost != null ? estCost : 0L,
                        src != null ? src : DbConstants.PLACE_SOURCE_MANUAL,
                        existing != null ? existing.note : "",
                        record.uuid,
                        record.updatedAt,
                        0
                );
                if (existing != null) database.placeDao().update(entity);
                else database.placeDao().insert(entity);
                return true;
            }
            case "budget_item": {
                CandidateEntity cand = resolveCandidate(p);
                if (cand == null) return false;
                BudgetItemEntity existing = database.budgetItemDao().getByUuidOnce(record.uuid);
                String label = SyncMappers.pStr(p, "label");
                if (label == null && existing != null) label = existing.label;
                if (label == null) return false;
                Long estCost = SyncMappers.pLong(p, "est_cost");
                Integer qty = SyncMappers.pInt(p, "qty");
                BudgetItemEntity entity = new BudgetItemEntity(
                        existing != null ? existing.id : 0L,
                        cand.id,
                        label,
                        estCost != null ? estCost : 0L,
                        qty != null ? qty : 1,
                        record.uuid,
                        record.updatedAt,
                        0
                );
                if (existing != null) database.budgetItemDao().update(entity);
                else database.budgetItemDao().insert(entity);
                return true;
            }
            case "weather_snapshot": {
                CandidateEntity cand = resolveCandidate(p);
                String date = SyncMappers.pStr(p, "date");
                if (cand == null || date == null) return false;
                long existingId = 0L;
                for (WeatherSnapshotEntity w : database.weatherSnapshotDao().getForCandidateOnce(cand.id)) {
                    if (date.equals(w.date)) {
                        existingId = w.id;
                        break;
                    }
                }
                Long fetchedAt = SyncMappers.pEpoch(p, "fetched_at");
                database.weatherSnapshotDao().upsertAll(Collections.singletonList(
                        new WeatherSnapshotEntity(
                                existingId,
                                cand.id,
                                date,
                                SyncMappers.pDouble(p, "temp_min"),
                                SyncMappers.pDouble(p, "temp_max"),
                                SyncMappers.pInt(p, "precip_prob"),
                                SyncMappers.pInt(p, "weather_code"),
                                fetchedAt != null ? fetchedAt : record.updatedAt,
                                record.updatedAt,
                                0
                        )
                ));
                return true;
            }
            case "decision": {
                TripGroupEntity group = database.tripGroupDao().getByUuidOnce(record.uuid);
                CandidateEntity cand = resolveCandidate(p);
                String date = SyncMappers.pStr(p, "date");
                if (group == null || cand == null || date == null) return false;
                Long createdAt = SyncMappers.pEpoch(p, "created_at");
                database.decisionDao().replaceDecision(
                        new DecisionEntity(
                                group.id,
                                cand.id,
                                date,
                                createdAt != null ? createdAt : record.updatedAt,
                                record.updatedAt,
                                0
                        )
                );
                return true;
            }
            case "home_origin": {
                HomeOriginEntity existing = database.homeOriginDao().getForUserOnce(userId);
                String name = SyncMappers.pStr(p, "name");
                if (name == null && existing != null) name = existing.name;
                Double lat = SyncMappers.pDouble(p, "lat");
                if (lat == null && existing != null) lat = existing.lat;
                Double lng = SyncMappers.pDouble(p, "lng");
                if (lng == null && existing != null) lng = existing.lng;
                if (name == null || lat == null || lng == null) return false;
                database.homeOriginDao().upsert(new HomeOriginEntity(
                        existing != null ? existing.id : 0L,
                        name,
                        SyncMappers.pStr(p, "admin1"),
                        lat,
                        lng,
                        userId,
                        record.updatedAt,
                        0
                ));
                return true;
            }
            case "vehicle_profile": {
                VehicleProfileEntity existing = database.vehicleProfileDao().getForUserOnce(userId);
                Double kmpl = SyncMappers.pDouble(p, "consumption_kmpl");
                if (kmpl == null && existing != null) kmpl = existing.consumptionKmpl;
                Long price = SyncMappers.pLong(p, "fuel_price_per_liter");
                if (price == null && existing != null) price = existing.fuelPricePerLiter;
                if (kmpl == null || price == null) return false;
                database.vehicleProfileDao().upsert(new VehicleProfileEntity(
                        existing != null ? existing.id : 0L,
                        kmpl,
                        price,
                        userId,
                        record.updatedAt,
                        0
                ));
                return true;
            }
            default:
                return false;
        }
    }

    @Nullable
    private CandidateEntity resolveCandidate(@NonNull Map<String, Object> payload) {
        String cu = SyncMappers.pStr(payload, "candidate_uuid");
        return cu != null ? database.candidateDao().getByUuidOnce(cu) : null;
    }

    private static boolean isBlank(@Nullable String s) {
        return s == null || s.trim().isEmpty();
    }
}
