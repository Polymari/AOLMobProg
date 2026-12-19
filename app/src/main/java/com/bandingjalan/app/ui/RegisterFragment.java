package com.bandingjalan.app.ui;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.bandingjalan.app.MainActivity;
import com.bandingjalan.app.data.auth.AuthMessages;
import com.bandingjalan.app.databinding.FragmentRegisterBinding;

public class RegisterFragment extends Fragment {

    private FragmentRegisterBinding binding;

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState
    ) {
        binding = FragmentRegisterBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        MainActivity act = (MainActivity) requireActivity();
        AuthViewModel vm = act.getAuthViewModel();
        vm.clearError();

        binding.btnRegister.setOnClickListener(v -> {
            String email = binding.etEmail.getText() != null ? binding.etEmail.getText().toString() : "";
            String pass = binding.etPassword.getText() != null ? binding.etPassword.getText().toString() : "";
            String confirm = binding.etConfirm.getText() != null ? binding.etConfirm.getText().toString() : "";
            vm.register(email, pass, confirm);
        });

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

        binding.btnGoLogin.setOnClickListener(v -> act.openLogin());

        vm.getState().observe(getViewLifecycleOwner(), state -> {
            binding.btnRegister.setEnabled(!state.busy && state.isConfigured);
            binding.btnRegister.setText(state.busy ? "Mendaftar..." : "Daftar");

            boolean showGoogle = state.isGoogleConfigured && state.isConfigured;
            binding.llGoogleDivider.setVisibility(showGoogle ? View.VISIBLE : View.GONE);
            binding.btnGoogle.setVisibility(showGoogle ? View.VISIBLE : View.GONE);
            binding.btnGoogle.setEnabled(!state.busy);

            if (!state.isConfigured) {
                binding.tvErrorBanner.setText(AuthMessages.NOT_CONFIGURED);
                binding.tvErrorBanner.setVisibility(View.VISIBLE);
            } else if (state.error != null) {
                binding.tvErrorBanner.setText(state.error);
                binding.tvErrorBanner.setVisibility(View.VISIBLE);
            } else {
                binding.tvErrorBanner.setVisibility(View.GONE);
            }
        });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
