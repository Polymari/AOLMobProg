import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
}

// Supabase config comes from local.properties (never from source).
// Absent keys compile to empty strings -> the auth gate shows the honest
// "backend belum dikonfigurasi" state.
val localProps = Properties().apply {
    val f = rootProject.file("local.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}
fun localProp(name: String): String =
    localProps.getProperty(name, "").replace("\\", "\\\\").replace("\"", "\\\"")

android {
    namespace = "com.bandingjalan.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.bandingjalan.app"
        minSdk = 24
        targetSdk = 35
        versionCode = 5
        versionName = "2.3.0"

        buildConfigField("String", "SUPABASE_URL", "\"" + localProp("SUPABASE_URL") + "\"")
        buildConfigField(
            "String",
            "SUPABASE_ANON_KEY",
            "\"" + localProp("SUPABASE_ANON_KEY").ifBlank { localProp("SUPABASE_PUBLISHABLE_KEY") } + "\"",
        )
        buildConfigField("String", "GOOGLE_WEB_CLIENT_ID", "\"" + localProp("GOOGLE_WEB_CLIENT_ID") + "\"")

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        resourceConfigurations += listOf("en", "in", "id")
    }

    // Standard Android Studio default debug signing; optional release signing
    // reads local.properties (gitignored so secrets never enter the repository).
    signingConfigs {
        val releaseStorePath = localProp("RELEASE_STORE_FILE")
        if (releaseStorePath.isNotBlank()) {
            create("release") {
                storeFile = file(releaseStorePath)
                storePassword = localProp("RELEASE_STORE_PASSWORD")
                keyAlias = localProp("RELEASE_KEY_ALIAS")
                keyPassword = localProp("RELEASE_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        debug {
            buildConfigField("String", "DEMO_EMAIL", "\"" + localProp("DEMO_EMAIL") + "\"")
            buildConfigField("String", "DEMO_PASSWORD", "\"" + localProp("DEMO_PASSWORD") + "\"")
        }
        release {
            signingConfigs.findByName("release")?.let { signingConfig = it }
            buildConfigField("String", "DEMO_EMAIL", "\"\"")
            buildConfigField("String", "DEMO_PASSWORD", "\"\"")
            isMinifyEnabled = true
            isShrinkResources = true
            ndk {
                // Ship ARM ABIs for real Android devices; debug builds keep x86_64 for emulators.
                abiFilters += listOf("arm64-v8a", "armeabi-v7a")
            }
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        viewBinding = true
        buildConfig = true
    }

    lint {
        disable += "LogNotTimber"
    }

    packaging {
        jniLibs {
            useLegacyPackaging = true
        }
        resources {
            excludes += listOf(
                "/META-INF/{AL2.0,LGPL2.1}",
                "DebugProbesKt.bin",
            )
        }
    }
}

dependencies {
    implementation(libs.androidx.appcompat)
    implementation(libs.material)
    implementation(libs.androidx.activity)
    implementation(libs.androidx.constraintlayout)
    implementation(libs.androidx.fragment)
    implementation(libs.androidx.recyclerview)
    implementation(libs.androidx.lifecycle.viewmodel)
    implementation(libs.androidx.lifecycle.livedata)

    // Room (SQLite source of truth) + Retrofit (public APIs & Supabase)
    implementation(libs.androidx.room.runtime)
    annotationProcessor(libs.androidx.room.compiler)
    implementation(libs.retrofit)
    implementation(libs.retrofit.converter.gson)

    // Maps (MapLibre Native), Images (Glide), & Google Sign-In (Credential Manager)
    implementation(libs.maplibre.android)
    implementation(libs.glide)
    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.play.services.auth)
    implementation(libs.googleid)

    testImplementation(libs.junit)
    testImplementation(libs.androidx.arch.core.testing)
    androidTestImplementation(libs.androidx.room.testing)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
}
