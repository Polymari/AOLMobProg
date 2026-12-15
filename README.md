# BandingJalan

Android travel comparison and itinerary planning app built in **pure Java** with Material 3 XML Views, Room SQLite (offline-first), MapLibre Native maps, live weather, and Supabase Auth + PostgREST cloud sync.

## Features

- **Universal Place & Destination Search:** Search cities, cafes, beaches, parks, landmarks, or drop a pin directly on the map via Photon (OpenStreetMap) with Open-Meteo fallback.
- **Interactive Maps & Routing:** Embedded and full-screen MapLibre Native maps (`OpenFreeMap Liberty`), OSRM driving distance/duration and route polylines, drop-pin picker, and 1-tap Google Maps turn-by-turn navigation.
- **Live, Hourly & 7-Day Weather:** Real-time current conditions, 24-hour hourly strip, and 7-day daily forecast via Open-Meteo (cached offline in Room).
- **Destination Media & Nearby Discovery:** Cover photos and nearby Indonesian landmarks via the Indonesian Wikipedia API, loaded with Glide.
- **Budget & Group Split:** Per-candidate cost breakdown, automatic fuel cost estimator from vehicle profile, per-person split, activity fit %, and crowd ratings.
- **Offline Itinerary & Share:** Boarding-pass style offline itinerary with plain-text share sheet, backed by Room v2 and LWW cloud sync with Supabase.

## Tech Stack

- **Language:** Java 17 (zero Kotlin plugins or sources)
- **UI:** AndroidX AppCompat, Material 3 Views, ViewBinding, Fragments, Fraunces editorial typography
- **Architecture:** `ViewModel` + `LiveData` + Repository pattern + `AppExecutors`
- **Local Storage:** Room 2.6.1 (`bandingjalan.db`, v2 with `MIGRATION_1_2`)
- **Networking & Media:** Retrofit 2.11 + Gson, Glide 4.16, MapLibre Android SDK 11.8.0
- **Backend:** Supabase Auth + PostgREST (`supabase/migrations/20261209120000_fa3_cloud_schema.sql`)

## Setup (Android Studio)

1. Open this folder in Android Studio.
2. Add your Supabase project keys to `local.properties` (gitignored):
   ```properties
   sdk.dir=<path-to-android-sdk>
   SUPABASE_URL=https://<your-project>.supabase.co
   SUPABASE_PUBLISHABLE_KEY=<your-anon-or-publishable-key>

   # Optional (debug builds only — stripped in release builds)
   DEMO_EMAIL=demo@example.com
   DEMO_PASSWORD=your-demo-password
   ```
3. Sync Gradle and press **Run**, or run from the CLI:
   ```bash
   ./gradlew testDebugUnitTest assembleDebug
   ```
