# BandingJalan R8 / ProGuard keep rules

# Keep generic signatures and annotations required by Retrofit & Gson under R8 full mode.
-keepattributes Signature,InnerClasses,EnclosingMethod
-keepattributes RuntimeVisibleAnnotations,RuntimeVisibleParameterAnnotations

# Keep all Gson request/response DTO classes, fields, and constructors verbatim
# (many DTO fields rely on exact Java field names rather than @SerializedName).
-keep class com.bandingjalan.app.data.api.dto.** { *; }
-keep class com.bandingjalan.app.data.auth.SupabaseAuthApi$* { *; }

# Keep Gson TypeToken anonymous subclasses (e.g. SyncMappers.MAP_TYPE).
-keep class com.google.gson.reflect.TypeToken { *; }
-keep class * extends com.google.gson.reflect.TypeToken

# Keep Retrofit service interfaces and their annotated methods.
-keep interface com.bandingjalan.app.data.api.Apis$* { *; }
-keep interface com.bandingjalan.app.data.auth.SupabaseAuthApi { *; }
-keep interface com.bandingjalan.app.data.sync.PostgrestRemoteDataSource$PostgrestApi { *; }
-keep interface com.bandingjalan.app.data.sync.CollaborationRepository$CollabApi { *; }

# Keep Room database, DAOs, and entities safe under R8 full mode.
-keep class com.bandingjalan.app.data.db.** { *; }

# Keep source file names and line numbers for readable crash stack traces.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
