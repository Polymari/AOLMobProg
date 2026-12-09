# BandingJalan — Phase 0 Scaffold Notes

Created 2026-12-09. Shape = Android Studio **Empty Activity** template
(Kotlin + Jetpack Compose + Material 3), written by hand because this
machine's Android Studio ships no on-disk template files. All four planning
docs (Blueprint / PRD / TechSpec / TestPlan) sit untouched in the project root.

## Versions (TechSpec baseline, recorded at scaffold)

| Component | Version |
|---|---|
| Gradle (wrapper) | 8.9 |
| Android Gradle Plugin | 8.7.3 |
| Kotlin (+ Compose compiler plugin) | 2.0.21 |
| Compose BOM | 2024.12.01 |
| Activity Compose | 1.9.3 |
| Lifecycle (runtime-ktx) | 2.8.7 |
| compileSdk / targetSdk / minSdk | 35 / 35 / 24 |
| JDK used for CLI build | 18 (`C:\Program Files\Java\jdk-18.0.2.1`) |

Package: `com.bandingjalan.app` (placeholder — PRD open question Q5).
Room + Retrofit are **not** in Phase 0; they land in Phase 1 per TechSpec.

## Everything stays in this folder

`local.properties` points at the machine's existing SDK install
(`C:\Users\gioha\AppData\Local\Android\Sdk`) — the SDK itself is not copied.
Everything else build-related is project-local:

- `.gradle-user-home/` — Gradle wrapper distribution + dependency caches
  (set `GRADLE_USER_HOME` to this folder before running `gradlew`)
- `.gradle/`, `app/build/`, `build/` — project/build outputs (normal)
- `.user-home/` — redirected `user.home` / `ANDROID_USER_HOME` so the debug
  keystore etc. also stay inside the project during CLI builds

### Build from PowerShell (keeps caches in-folder)

```powershell
cd D:\VSC\AOLMobProg
$env:GRADLE_USER_HOME = "$PWD\.gradle-user-home"
$env:JAVA_HOME = 'C:\Program Files\Java\jdk-18.0.2.1'
$env:PATH = "$env:JAVA_HOME\bin;$env:PATH"
$env:ANDROID_USER_HOME = "$PWD\.user-home"
.\gradlew.bat --no-daemon "-Duser.home=$PWD\.user-home" testDebugUnitTest assembleDebug
```

Opening the project in Android Studio directly will use Studio's own Gradle
user home unless the same env vars are set before launching it; the CLI
commands above are the guaranteed in-folder path.

## Phase 0 exit gate

- [x] `testDebugUnitTest` passes (2026-12-09: 1 test, 0 failures)
- [x] `assembleDebug` produces `app/build/outputs/apk/debug/app-debug.apk` (9.03 MB, signed with the project-local keystore in `.user-home/.android/`)
- [x] APK installs/launches (API 35 emulator, verified during Phase 1 — see `PHASE1.md`)
- [x] Sources match the Empty Activity template shape

Next: Phase 1 (core APIs + Room) per PRD §5 rollout.
