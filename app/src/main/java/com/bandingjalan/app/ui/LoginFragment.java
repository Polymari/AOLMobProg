package com.bandingjalan.app.ui;

import android.os.Bundle;
import android.text.InputType;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.bandingjalan.app.MainActivity;
import com.bandingjalan.app.data.auth.AuthMessages;
import com.bandingjalan.app.databinding.FragmentLoginBinding;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

public class LoginFragment extends Fragment {

    private FragmentLoginBinding binding;

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState
    ) {
        binding = FragmentLoginBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        MainActivity act = (MainActivity) requireActivity();
        AuthViewModel vm = act.getAuthViewModel();
        vm.clearError();

        binding.btnLogin.setOnClickListener(v -> {
            String email = binding.etEmail.getText() != null ? binding.etEmail.getText().toString() : "";
            String pass = binding.etPassword.getText() != null ? binding.etPassword.getText().toString() : "";
            vm.signIn(email, pass);
        });

        binding.btnForgotPassword.setOnClickListener(v -> showForgotPasswordDialog(vm));

        binding.btnGoogle.setOnClickListener(v -> {
            vm.setGoogleBusy(true);
            GoogleSignInHelper.requestGoogleIdToken(requireActivity(), new GoogleSignInHelper.Callback() {
                @Override
                public void onSuccess(@NonNull String idToken, @NonNull String rawNonce) {
                    vm.signInWithGoogleIdToken(idToken, rawNonce);
                }

                @Override
                public void onCancelled() {
                    vm.setGoogleBusy(false);
                }

                @Override
                public void onError(@NonNull String message) {
                    vm.reportError(message);
                }
            });
        });

        binding.btnDemo.setOnClickListener(v -> vm.signInDemo());
        binding.btnGoRegister.setOnClickListener(v -> act.openRegister());

        vm.getState().observe(getViewLifecycleOwner(), state -> {
            binding.btnLogin.setEnabled(!state.busy && state.isConfigured);
            binding.btnLogin.setText(state.busy ? "Memproses..." : "Masuk");
            binding.btnForgotPassword.setEnabled(!state.busy && state.isConfigured);

            boolean showGoogle = state.isGoogleConfigured && state.isConfigured;
            binding.llGoogleDivider.setVisibility(showGoogle ? View.VISIBLE : View.GONE);
            binding.btnGoogle.setVisibility(showGoogle ? View.VISIBLE : View.GONE);
            binding.btnGoogle.setEnabled(!state.busy);

            binding.btnDemo.setVisibility(state.isDemoConfigured && state.isConfigured ? View.VISIBLE : View.GONE);
            binding.btnDemo.setEnabled(!state.busy);

            if (!state.isConfigured) {
                binding.tvErrorBanner.setText(AuthMessages.NOT_CONFIGURED);
                binding.tvErrorBanner.setVisibility(View.VISIBLE);
            } else if (state.error != null) {
                binding.tvErrorBanner.setText(state.error);
                binding.tvErrorBanner.setVisibility(View.VISIBLE);
            } else {
                binding.tvErrorBanner.setVisibility(View.GONE);
            }

            if (state.notice != null) {
                binding.tvNoticeBanner.setText(state.notice);
                binding.tvNoticeBanner.setVisibility(View.VISIBLE);
            } else {
                binding.tvNoticeBanner.setVisibility(View.GONE);
            }
        });
    }

    private void showForgotPasswordDialog(@NonNull AuthViewModel vm) {
        EditText input = new EditText(requireContext());
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        input.setHint("Email akun BandingJalan");
        if (binding != null && binding.etEmail.getText() != null) {
            String prefill = binding.etEmail.getText().toString().trim();
            if (!prefill.isEmpty()) {
                input.setText(prefill);
                input.setSelection(prefill.length());
            }
        }
        int pad = Math.round(20 * getResources().getDisplayMetrics().density);
        FrameLayout wrapper = new FrameLayout(requireContext());
        wrapper.setPadding(pad, pad / 2, pad, 0);
        wrapper.addView(input);

        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Reset kata sandi")
                .setMessage("Masukkan email akunmu. Kami akan mengirim tautan untuk mengatur ulang kata sandi.")
                .setView(wrapper)
                .setNegativeButton("Batal", null)
                .setPositiveButton("Kirim tautan", (d, w) -> vm.sendPasswordReset(input.getText().toString()))
                .show();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
