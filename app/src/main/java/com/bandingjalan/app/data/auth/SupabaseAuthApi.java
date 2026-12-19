package com.bandingjalan.app.data.auth;

import androidx.annotation.Nullable;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.Header;
import retrofit2.http.POST;
import retrofit2.http.Query;

/** Supabase Auth REST contract. */
public interface SupabaseAuthApi {

    final class AuthUserDto {
        @Nullable public String id;
        @Nullable public String email;
    }

    final class AuthTokenResponse {
        @Nullable public String access_token;
        @Nullable public String refresh_token;
        @Nullable public Integer expires_in;
        @Nullable public AuthUserDto user;
    }

    final class SignUpRequest {
        public final String email;
        public final String password;

        public SignUpRequest(String email, String password) {
            this.email = email;
            this.password = password;
        }
    }

    final class PasswordGrantRequest {
        public final String email;
        public final String password;

        public PasswordGrantRequest(String email, String password) {
            this.email = email;
            this.password = password;
        }
    }

    final class RefreshGrantRequest {
        public final String refresh_token;

        public RefreshGrantRequest(String refreshToken) {
            this.refresh_token = refreshToken;
        }
    }

    final class IdTokenGrantRequest {
        public final String provider;
        public final String id_token;
        @Nullable public final String nonce;

        public IdTokenGrantRequest(String provider, String idToken, @Nullable String nonce) {
            this.provider = provider;
            this.id_token = idToken;
            this.nonce = nonce;
        }
    }

    final class RecoverPasswordRequest {
        public final String email;

        public RecoverPasswordRequest(String email) {
            this.email = email;
        }
    }

    @POST("auth/v1/signup")
    Call<AuthTokenResponse> signUp(
            @Header("apikey") String anonKey,
            @Body SignUpRequest request
    );

    @POST("auth/v1/token")
    Call<AuthTokenResponse> passwordGrant(
            @Header("apikey") String anonKey,
            @Query("grant_type") String grantType,
            @Body PasswordGrantRequest request
    );

    @POST("auth/v1/token")
    Call<AuthTokenResponse> refreshGrant(
            @Header("apikey") String anonKey,
            @Query("grant_type") String grantType,
            @Body RefreshGrantRequest request
    );

    @POST("auth/v1/token")
    Call<AuthTokenResponse> idTokenGrant(
            @Header("apikey") String anonKey,
            @Query("grant_type") String grantType,
            @Body IdTokenGrantRequest request
    );

    @POST("auth/v1/recover")
    Call<Void> recoverPassword(
            @Header("apikey") String anonKey,
            @Body RecoverPasswordRequest request
    );

    @POST("auth/v1/logout")
    Call<Void> logout(
            @Header("apikey") String anonKey,
            @Header("Authorization") String bearer
    );
}
