package com.bandingjalan.app.ui;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.bandingjalan.app.MainActivity;
import com.bandingjalan.app.databinding.FragmentOnboardingBinding;

public class OnboardingFragment extends Fragment {

    private static final String[] TITLES = {
            "Bandingkan 2–5 destinasi sekaligus",
            "Budget transparan & patungan otomatis",
            "Peta rute, cuaca live, dan itinerary offline"
    };

    private static final String[] BODIES = {
            "Cari kota, pantai, kafe, atau pilih titik langsung di peta. Jarak berkendara, waktu tempuh, dan cuaca live terisi otomatis.",
            "Catat rincian biaya, hitung perkiraan bensin dari profil kendaraan, dan lihat patungan per orang tanpa perlu spreadsheet.",
            "Bandingkan kandidat di daftar atau peta interaktif, tetapkan pemenang, lalu buka itinerary & navigasi kapan saja."
    };

    private FragmentOnboardingBinding binding;
    private int step = 0;

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState
    ) {
        binding = FragmentOnboardingBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        renderStep();
        binding.btnSkip.setOnClickListener(v -> finishOnboarding());
        binding.btnNext.setOnClickListener(v -> {
            if (step < TITLES.length - 1) {
                step++;
                renderStep();
            } else {
                finishOnboarding();
            }
        });
    }

    private void renderStep() {
        binding.tvStepBadge.setText("0" + (step + 1) + " / 0" + TITLES.length);
        binding.tvTitle.setText(TITLES[step]);
        binding.tvBody.setText(BODIES[step]);
        binding.btnNext.setText(step == TITLES.length - 1 ? "Mulai sekarang" : "Lanjut");
    }

    private void finishOnboarding() {
        MainActivity act = (MainActivity) requireActivity();
        act.markOnboardingSeen();
        act.openLogin();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
