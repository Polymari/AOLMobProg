package com.bandingjalan.app.ui;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Typeface;
import android.text.InputFilter;
import android.text.InputType;
import android.view.Gravity;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.bandingjalan.app.AppContainer;
import com.bandingjalan.app.R;
import com.bandingjalan.app.data.db.TripGroupEntity;
import com.bandingjalan.app.data.sync.CollaborationRepository;
import com.bandingjalan.app.data.sync.SyncRunResult;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

/** Reusable Material dialogs for collaborative trip invite codes and joining shared trips. */
public final class CollaborationDialogs {

    private CollaborationDialogs() {}

    public static void showTripCollabDialog(
            @NonNull Fragment fragment,
            @NonNull AppContainer container,
            @NonNull TripGroupEntity group
    ) {
        if (!fragment.isAdded()) return;
        Context ctx = fragment.requireContext();
        if (container.collaborationRepository == null || container.syncRunner == null) {
            Toast.makeText(ctx, "Kolaborasi memerlukan koneksi cloud Supabase.", Toast.LENGTH_SHORT).show();
            return;
        }
        String userId = container.currentUserId();
        if (userId.trim().isEmpty()) {
            Toast.makeText(ctx, "Masuk ke akun terlebih dahulu.", Toast.LENGTH_SHORT).show();
            return;
        }

        AlertDialog loading = new MaterialAlertDialogBuilder(ctx)
                .setTitle("Menyiapkan kolaborasi...")
                .setMessage("Menyinkronkan trip \"" + group.name + "\" dan mengambil kode undangan.")
                .setCancelable(false)
                .create();
        loading.show();

        container.executors.networkIo().execute(() -> {
            try {
                // Ensure the trip exists in Supabase before creating/fetching its invite code.
                container.syncRunner.syncNow(userId);
                CollaborationRepository.InviteInfo info =
                        container.collaborationRepository.getOrCreateInvite(group.uuid);
                container.executors.mainThread().execute(() -> {
                    loading.dismiss();
                    if (!fragment.isAdded()) return;
                    presentInviteInfoDialog(fragment, container, group, info);
                });
            } catch (Exception e) {
                String msg = e.getMessage() != null && !e.getMessage().trim().isEmpty()
                        ? e.getMessage()
                        : UiErrorMapper.toUserMessage(e);
                container.executors.mainThread().execute(() -> {
                    loading.dismiss();
                    if (!fragment.isAdded()) return;
                    Toast.makeText(fragment.requireContext(), msg, Toast.LENGTH_LONG).show();
                });
            }
        });
    }

    private static void presentInviteInfoDialog(
            @NonNull Fragment fragment,
            @NonNull AppContainer container,
            @NonNull TripGroupEntity group,
            @NonNull CollaborationRepository.InviteInfo info
    ) {
        Context ctx = fragment.requireContext();
        float d = ctx.getResources().getDisplayMetrics().density;
        int p20 = Math.round(20 * d);
        int p12 = Math.round(12 * d);
        int p8 = Math.round(8 * d);

        LinearLayout root = new LinearLayout(ctx);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(p20, p12, p20, p8);

        TextView subtitle = new TextView(ctx);
        subtitle.setText("Bagikan kode ini ke teman. Setelah bergabung, semua anggota bisa mengedit destinasi, budget, tempat singgah, dan keputusan bersama.");
        subtitle.setTextAppearance(R.style.TextAppearance_BandingJalan_Muted);
        root.addView(subtitle);

        TextView codeView = new TextView(ctx);
        codeView.setText(CollaborationRepository.formatCodeDisplay(info.code));
        codeView.setTextSize(28f);
        codeView.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        codeView.setLetterSpacing(0.14f);
        codeView.setGravity(Gravity.CENTER);
        codeView.setTextColor(ContextCompat.getColor(ctx, R.color.e3_terracotta));
        codeView.setBackgroundResource(R.drawable.bg_surface_tinted);
        codeView.setPadding(p12, p12, p12, p12);
        LinearLayout.LayoutParams codeLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        codeLp.topMargin = p12;
        codeView.setLayoutParams(codeLp);
        codeView.setOnClickListener(v -> copyCode(ctx, info.code));
        root.addView(codeView);

        TextView membersHeader = new TextView(ctx);
        membersHeader.setText("Anggota kolaborasi (" + info.members.size() + ")");
        membersHeader.setTextAppearance(R.style.TextAppearance_BandingJalan_SectionTitle);
        LinearLayout.LayoutParams mhLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        mhLp.topMargin = p20;
        membersHeader.setLayoutParams(mhLp);
        root.addView(membersHeader);

        if (info.members.isEmpty()) {
            TextView empty = new TextView(ctx);
            empty.setText("Belum ada anggota lain yang bergabung.");
            empty.setTextAppearance(R.style.TextAppearance_BandingJalan_Muted);
            empty.setPadding(0, p8 / 2, 0, 0);
            root.addView(empty);
        } else {
            for (CollaborationRepository.TripMember m : info.members) {
                TextView row = new TextView(ctx);
                String roleLabel = "owner".equalsIgnoreCase(m.role) ? "Pemilik" : "Editor";
                row.setText("• " + m.email + " (" + roleLabel + ")");
                row.setTextAppearance(R.style.TextAppearance_BandingJalan_Body);
                row.setPadding(0, p8 / 2, 0, p8 / 2);
                root.addView(row);
            }
        }

        new MaterialAlertDialogBuilder(ctx)
                .setTitle("Kolaborasi · " + group.name)
                .setView(root)
                .setPositiveButton("Bagikan undangan", (dialog, which) -> {
                    String inviteText = "Ayo rencanakan trip \"" + group.name
                            + "\" bareng di BandingJalan!\n\n"
                            + "Buka aplikasi BandingJalan → ketuk \"Gabung\" di Beranda → masukkan kode:\n"
                            + info.code;
                    Intent share = new Intent(Intent.ACTION_SEND);
                    share.setType("text/plain");
                    share.putExtra(Intent.EXTRA_SUBJECT, "Undangan Kolaborasi BandingJalan — " + group.name);
                    share.putExtra(Intent.EXTRA_TEXT, inviteText);
                    fragment.startActivity(Intent.createChooser(share, "Bagikan kode kolaborasi"));
                })
                .setNeutralButton("Salin kode", (dialog, which) -> copyCode(ctx, info.code))
                .setNegativeButton("Tutup", null)
                .show();
    }

    public static void showJoinTripDialog(
            @NonNull Fragment fragment,
            @NonNull AppContainer container,
            @Nullable Runnable onSynced
    ) {
        if (!fragment.isAdded()) return;
        Context ctx = fragment.requireContext();
        if (container.collaborationRepository == null || container.syncRunner == null) {
            Toast.makeText(ctx, "Gabung trip memerlukan koneksi cloud Supabase.", Toast.LENGTH_SHORT).show();
            return;
        }
        String userId = container.currentUserId();
        if (userId.trim().isEmpty()) {
            Toast.makeText(ctx, "Masuk ke akun terlebih dahulu.", Toast.LENGTH_SHORT).show();
            return;
        }

        EditText input = new EditText(ctx);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS);
        input.setHint("Contoh: K7M4XP");
        input.setFilters(new InputFilter[]{new InputFilter.AllCaps(), new InputFilter.LengthFilter(10)});
        input.setGravity(Gravity.CENTER_HORIZONTAL);
        input.setTextSize(20f);
        input.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);

        int pad = Math.round(20 * ctx.getResources().getDisplayMetrics().density);
        FrameLayout wrapper = new FrameLayout(ctx);
        wrapper.setPadding(pad, pad / 2, pad, 0);
        wrapper.addView(input);

        new MaterialAlertDialogBuilder(ctx)
                .setTitle("Gabung trip kolaborasi")
                .setMessage("Masukkan kode undangan 6 karakter dari temanmu untuk ikut mengedit rencana perjalanan bersama.")
                .setView(wrapper)
                .setNegativeButton("Batal", null)
                .setPositiveButton("Gabung", (dialog, which) -> {
                    String rawCode = input.getText() != null ? input.getText().toString() : "";
                    executeJoin(fragment, container, userId, rawCode, onSynced);
                })
                .show();
    }

    private static void executeJoin(
            @NonNull Fragment fragment,
            @NonNull AppContainer container,
            @NonNull String userId,
            @NonNull String rawCode,
            @Nullable Runnable onSynced
    ) {
        if (!fragment.isAdded()) return;
        Context ctx = fragment.requireContext();
        AlertDialog loading = new MaterialAlertDialogBuilder(ctx)
                .setTitle("Bergabung ke trip...")
                .setMessage("Memverifikasi kode undangan dan menyinkronkan data trip.")
                .setCancelable(false)
                .create();
        loading.show();

        container.executors.networkIo().execute(() -> {
            try {
                CollaborationRepository.JoinResult joined =
                        container.collaborationRepository.joinByCode(rawCode);
                // Pull full shared trip history from Supabase into local Room.
                container.syncRunner.resetPullCursor(userId);
                SyncRunResult sync = container.syncRunner.syncNow(userId);
                container.executors.mainThread().execute(() -> {
                    loading.dismiss();
                    if (!fragment.isAdded()) return;
                    String msg = sync.ok
                            ? "Berhasil bergabung ke trip \"" + joined.groupName + "\"!"
                            : "Bergabung ke \"" + joined.groupName + "\", sinkronisasi akan dicoba ulang.";
                    Toast.makeText(fragment.requireContext(), msg, Toast.LENGTH_LONG).show();
                    if (onSynced != null) onSynced.run();
                });
            } catch (Exception e) {
                String msg = e.getMessage() != null && !e.getMessage().trim().isEmpty()
                        ? e.getMessage()
                        : UiErrorMapper.toUserMessage(e);
                container.executors.mainThread().execute(() -> {
                    loading.dismiss();
                    if (!fragment.isAdded()) return;
                    Toast.makeText(fragment.requireContext(), msg, Toast.LENGTH_LONG).show();
                });
            }
        });
    }

    private static void copyCode(@NonNull Context ctx, @NonNull String code) {
        ClipboardManager cm = (ClipboardManager) ctx.getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null) {
            cm.setPrimaryClip(ClipData.newPlainText("Kode Kolaborasi BandingJalan", code));
            Toast.makeText(ctx, "Kode " + code + " disalin.", Toast.LENGTH_SHORT).show();
        }
    }
}
