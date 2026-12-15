package com.bandingjalan.app.data.auth;

public final class AuthMessages {
    private AuthMessages() {}

    public static final String NOT_CONFIGURED =
            "Backend belum dikonfigurasi. Tambahkan SUPABASE_URL & SUPABASE_PUBLISHABLE_KEY ke local.properties.";
    public static final String DEMO_NOT_CONFIGURED =
            "Akun demo belum diatur. Tambahkan DEMO_EMAIL & DEMO_PASSWORD ke local.properties.";
    public static final String NETWORK = "Tidak ada koneksi — coba lagi.";
}
