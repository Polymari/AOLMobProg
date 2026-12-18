package com.bandingjalan.app.ui;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.bandingjalan.app.MainActivity;
import com.bandingjalan.app.R;
import com.bandingjalan.app.databinding.FragmentOnboardingBinding;

public class OnboardingFragment extends Fragment {

    private static final String[] TITLES = {
            "Bandingkan beberapa tujuan sekaligus",
            "Patungan jelas tanpa spreadsheet",
            "Peta rute, cuaca, dan itinerary offline"
    };

    private static final String[] BODIES = {
            "Cari kota, pantai, kafe, atau pilih titik di peta. Jarak berkendara dan cuaca live langsung terisi.",
            "Catat estimasi biaya, hitung perkiraan bensin dari kendaraanmu, dan lihat biaya per orang otomatis.",
            "Pilih destinasi terbaik di daftar atau peta, lalu simpan itinerary agar tetap bisa dibuka tanpa sinyal."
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
        binding.tvTitle.setText(TITLES[step]);
        binding.tvBody.setText(BODIES[step]);
        binding.btnNext.setText(step == TITLES.length - 1 ? "Mulai sekarang" : "Lanjut");

        View[] dots = {binding.dot0, binding.dot1, binding.dot2};
        float density = getResources().getDisplayMetrics().density;
        for (int i = 0; i < dots.length; i++) {
            boolean active = i == step;
            LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) dots[i].getLayoutParams();
            lp.width = Math.round((active ? 24 : 8) * density);
            dots[i].setLayoutParams(lp);
            dots[i].setBackgroundResource(active ? R.drawable.bg_pill_terracotta : R.drawable.bg_pill_muted);
        }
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
