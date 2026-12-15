package com.bandingjalan.app;

import static org.junit.Assert.*;

import android.content.Context;

import androidx.room.Room;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.bandingjalan.app.data.db.BandingJalanDatabase;
import com.bandingjalan.app.data.db.BudgetItemEntity;
import com.bandingjalan.app.data.db.CandidateEntity;
import com.bandingjalan.app.data.db.DbConstants;
import com.bandingjalan.app.data.db.PlaceEntity;
import com.bandingjalan.app.data.db.TombstoneEntity;
import com.bandingjalan.app.data.db.TripGroupEntity;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.List;

@RunWith(AndroidJUnit4.class)
public class RoomCascadeAndMigrationTest {

    private BandingJalanDatabase db;

    @Before
    public void setUp() {
        Context ctx = ApplicationProvider.getApplicationContext();
        db = Room.inMemoryDatabaseBuilder(ctx, BandingJalanDatabase.class)
                .allowMainThreadQueries()
                .build();
    }

    @After
    public void tearDown() {
        db.close();
    }

    @Test
    public void deleteGroupCascadesAndRecordsTombstones() {
        long now = System.currentTimeMillis();
        long gid = db.tripGroupDao().insert(new TripGroupEntity("Trip Test", 3, 1_500_000L, "alam", now, "u1", now, 1));
        long cid = db.candidateDao().insert(new CandidateEntity(gid, DbConstants.SOURCE_API, "Bogor", "Jawa Barat", -6.59, 106.80, "alam", now));
        db.placeDao().insert(new PlaceEntity(cid, "Kebun Raya", "alam", null, -6.59, 106.80, 25_000L, DbConstants.PLACE_SOURCE_MANUAL, now));
        db.budgetItemDao().insert(new BudgetItemEntity(cid, "Makan", 150_000L, 1, now));

        db.tripGroupDao().deleteWithTombstones(gid, now + 100L);

        assertNull(db.tripGroupDao().getByIdOnce(gid));
        assertTrue(db.candidateDao().getForGroupOnce(gid).isEmpty());
        assertTrue(db.placeDao().getForCandidateOnce(cid).isEmpty());
        assertTrue(db.budgetItemDao().getForCandidateOnce(cid).isEmpty());

        List<TombstoneEntity> tombstones = db.tombstoneDao().getAllOnce();
        assertEquals(4, tombstones.size());
    }
}
