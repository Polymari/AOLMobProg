package com.bandingjalan.app.ui;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.bandingjalan.app.AppContainer;
import com.bandingjalan.app.MainActivity;
import com.bandingjalan.app.data.db.DecisionEntity;
import com.bandingjalan.app.data.db.TripGroupEntity;
import com.bandingjalan.app.databinding.FragmentHistoryBinding;
import com.bandingjalan.app.databinding.ItemTripCardBinding;
import com.bandingjalan.app.domain.Scoring;

import java.util.ArrayList;
import java.util.List;

public class HistoryFragment extends Fragment {

    private FragmentHistoryBinding binding;
    private DashboardViewModel viewModel;
    private List<TripGroupEntity> latestGroups;
    private List<DecisionEntity> latestDecisions;

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState
    ) {
        binding = FragmentHistoryBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        MainActivity act = (MainActivity) requireActivity();
        AppContainer c = act.getContainer();
        viewModel = new ViewModelProvider(
                this,
                new SimpleViewModelFactory<>(() -> new DashboardViewModel(
                        c.homeRepository, c.tripGroupRepository, c.candidateRepository, c.executors
                ))
        ).get(DashboardViewModel.class);

        viewModel.observeGroups().observe(getViewLifecycleOwner(), groups -> {
            latestGroups = groups;
            viewModel.rebuildSummaries(latestGroups, latestDecisions);
        });

        viewModel.observeAllDecisions().observe(getViewLifecycleOwner(), decisions -> {
            latestDecisions = decisions;
            viewModel.rebuildSummaries(latestGroups, latestDecisions);
        });

        viewModel.getTripSummaries().observe(getViewLifecycleOwner(), this::renderHistory);
    }

    private void renderHistory(@NonNull List<DashboardViewModel.TripSummary> all) {
        MainActivity act = (MainActivity) requireActivity();
        List<DashboardViewModel.TripSummary> decided = new ArrayList<>();
        for (DashboardViewModel.TripSummary s : all) {
            if (s.decision != null && s.winnerName != null) {
                decided.add(s);
            }
        }
        binding.cardHistoryEmpty.setVisibility(decided.isEmpty() ? View.VISIBLE : View.GONE);
        binding.llHistoryList.removeAllViews();

        LayoutInflater inflater = LayoutInflater.from(requireContext());
        for (DashboardViewModel.TripSummary s : decided) {
            ItemTripCardBinding item = ItemTripCardBinding.inflate(inflater, binding.llHistoryList, false);
            item.flTripBanner.setVisibility(View.VISIBLE);
            item.tvBannerDest.setText(s.winnerName);
            StringBuilder dateLine = new StringBuilder(DateWeatherUi.formatIndonesianDate(s.decision.plannedDate));
            if (s.winnerDistanceM != null) {
                dateLine.append(" · ").append(Scoring.formatDistance(s.winnerDistanceM));
                if (s.winnerDurationS != null) {
                    dateLine.append(" (").append(Scoring.formatDuration(s.winnerDurationS)).append(")");
                }
            }
            item.tvBannerDate.setText(dateLine.toString());
            ImageHelper.loadRemoteImage(item.ivTripBanner, s.winnerPhotoUrl);

            item.tvTripName.setText(s.group.name);
            item.tvTripStatusPill.setVisibility(View.GONE);
            item.tvTripMeta.setText(s.group.peopleCount + " orang · " + UiUtils.formatCostOrEmpty(s.winnerTotal));
            item.btnTripSetup.setText("Bandingkan");
            item.btnTripSetup.setOnClickListener(v -> act.openCompare(s.group.id));
            item.btnTripPrimary.setText("Buka Itinerary");
            item.btnTripPrimary.setOnClickListener(v -> act.openItinerary(s.group.id));
            item.btnTripDelete.setVisibility(View.GONE);
            binding.llHistoryList.addView(item.getRoot());
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
