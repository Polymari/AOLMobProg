package com.bandingjalan.app.ui;

import android.content.Context;
import android.os.CancellationSignal;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.credentials.Credential;
import androidx.credentials.CredentialManager;
import androidx.credentials.CredentialManagerCallback;
import androidx.credentials.CustomCredential;
import androidx.credentials.GetCredentialRequest;
import androidx.credentials.GetCredentialResponse;
import androidx.credentials.exceptions.GetCredentialCancellationException;
import androidx.credentials.exceptions.GetCredentialException;
import androidx.credentials.exceptions.NoCredentialException;

import com.bandingjalan.app.BuildConfig;
import com.google.android.libraries.identity.googleid.GetGoogleIdOption;
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.UUID;

/** Pure-Java wrapper around Android Credential Manager for Google Sign-In -> Supabase id_token. */
public final class GoogleSignInHelper {

    public interface Callback {
        void onSuccess(@NonNull String idToken, @NonNull String rawNonce);

        void onCancelled();

        void onError(@NonNull String message);
    }

    private GoogleSignInHelper() {}

    public static void requestGoogleIdToken(@NonNull Context activityContext, @NonNull Callback callback) {
        String webClientId = BuildConfig.GOOGLE_WEB_CLIENT_ID.trim();
        if (webClientId.isEmpty()) {
            callback.onError("Google Sign-In belum dikonfigurasi pada build ini.");
            return;
        }

        String rawNonce = UUID.randomUUID().toString();
        String hashedNonce = sha256Hex(rawNonce);

        GetGoogleIdOption googleIdOption = new GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(false)
                .setServerClientId(webClientId)
                .setAutoSelectEnabled(false)
                .setNonce(hashedNonce)
                .build();

        GetCredentialRequest request = new GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build();

        CredentialManager credentialManager = CredentialManager.create(activityContext);
        credentialManager.getCredentialAsync(
                activityContext,
                request,
                new CancellationSignal(),
                ContextCompat.getMainExecutor(activityContext),
                new CredentialManagerCallback<GetCredentialResponse, GetCredentialException>() {
                    @Override
                    public void onResult(@NonNull GetCredentialResponse result) {
                        Credential credential = result.getCredential();
                        if (credential instanceof CustomCredential
                                && GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL.equals(credential.getType())) {
                            try {
                                GoogleIdTokenCredential googleCred =
                                        GoogleIdTokenCredential.createFrom(credential.getData());
                                callback.onSuccess(googleCred.getIdToken(), rawNonce);
                            } catch (Exception e) {
                                callback.onError("Gagal membaca kredensial Google. Coba lagi.");
                            }
                        } else {
                            callback.onError("Jenis kredensial Google tidak dikenali.");
                        }
                    }

                    @Override
                    public void onError(@NonNull GetCredentialException e) {
                        if (e instanceof GetCredentialCancellationException) {
                            callback.onCancelled();
                        } else if (e instanceof NoCredentialException) {
                            callback.onError("Tidak ada akun Google yang tersedia di perangkat ini.");
                        } else {
                            callback.onError("Gagal masuk dengan Google. Pastikan Google Play Services aktif.");
                        }
                    }
                }
        );
    }

    @NonNull
    public static String sha256Hex(@NonNull String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(digest.length * 2);
            for (byte b : digest) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (Exception e) {
            return input;
        }
    }
}
