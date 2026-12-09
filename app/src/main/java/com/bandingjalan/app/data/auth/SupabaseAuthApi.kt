package com.bandingjalan.app.data.auth

import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Query

data class AuthUserDto(val id: String? = null, val email: String? = null)

data class AuthTokenResponse(
    val access_token: String? = null,
    val refresh_token: String? = null,
    val expires_in: Int? = null,
    val user: AuthUserDto? = null,
)

data class SignUpRequest(val email: String, val password: String)

data class PasswordGrantRequest(val email: String, val password: String)

data class RefreshGrantRequest(val refresh_token: String)

/**
 * Supabase Auth REST surface used by FA-1c (same endpoints the supabase-kt
 * SDK calls; the thin Retrofit layer keeps the AuthRepository interface
 * swappable to the SDK in FA-3 without touching UI/ViewModels).
 */
interface SupabaseAuthApi {
    @POST("auth/v1/signup")
    suspend fun signUp(
        @Header("apikey") anonKey: String,
        @Body request: SignUpRequest,
    ): AuthTokenResponse?

    @POST("auth/v1/token")
    suspend fun passwordGrant(
        @Header("apikey") anonKey: String,
        @Query("grant_type") grantType: String = "password",
        @Body request: PasswordGrantRequest,
    ): AuthTokenResponse

    @POST("auth/v1/token")
    suspend fun refreshGrant(
        @Header("apikey") anonKey: String,
        @Query("grant_type") grantType: String = "refresh_token",
        @Body request: RefreshGrantRequest,
    ): AuthTokenResponse

    @POST("auth/v1/logout")
    suspend fun logout(
        @Header("apikey") anonKey: String,
        @Header("Authorization") bearer: String,
    )
}
