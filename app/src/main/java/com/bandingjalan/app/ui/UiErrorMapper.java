package com.bandingjalan.app.ui;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.io.IOException;

import retrofit2.HttpException;

/** One user-facing Indonesian message per failure kind. */
public final class UiErrorMapper {

    private UiErrorMapper() {}

    @NonNull
    public static String toUserMessage(@Nullable Throwable t) {
        if (t == null) return "Terjadi kesalahan tak terduga. Coba lagi.";
        if (t instanceof HttpException) {
            return "Server bermasalah (HTTP " + ((HttpException) t).code()
                    + "). Data tersimpan tetap aman — coba lagi.";
        }
        if (t instanceof IOException) {
            return "Tidak ada koneksi internet. Data tersimpan tetap aman — coba lagi.";
        }
        if (t instanceof IllegalArgumentException) {
            String msg = t.getMessage();
            return (msg != null && !msg.trim().isEmpty()) ? msg : "Masukan belum valid.";
        }
        String msg = t.getMessage();
        return (msg != null && !msg.trim().isEmpty())
                ? "Terjadi kesalahan: " + msg
                : "Terjadi kesalahan tak terduga. Coba lagi.";
    }
}
