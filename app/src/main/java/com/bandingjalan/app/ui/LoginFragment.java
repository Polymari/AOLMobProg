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
import com.bandingjalan.app.databinding.FragmentLoginBinding;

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

        binding.btnDemo.setOnClickListener(v -> vm.signInDemo());
        binding.btnGoRegister.setOnClickListener(v -> act.openRegister());

        vm.getState().observe(getViewLifecycleOwner(), state -> {
            binding.btnLogin.setEnabled(!state.busy && state.isConfigured);
            binding.btnLogin.setText(state.busy ? "Memproses..." : "Masuk");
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
        });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
