package com.bandingjalan.app.ui;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.bandingjalan.app.AppContainer;
import com.bandingjalan.app.MainActivity;
import com.bandingjalan.app.R;
import com.bandingjalan.app.data.db.DecisionEntity;
import com.bandingjalan.app.data.db.HomeOriginEntity;
import com.bandingjalan.app.data.db.TripGroupEntity;
import com.bandingjalan.app.data.repository.LiveWeatherBundle;
import com.bandingjalan.app.databinding.FragmentDashboardBinding;
import com.bandingjalan.app.databinding.ItemTripCardBinding;
import com.bandingjalan.app.domain.Scoring;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.List;

public class DashboardFragment extends Fragment {

    private FragmentDashboardBinding binding;
    private DashboardViewModel viewModel;
    private List<TripGroupEntity> latestGroups;
    private List<DecisionEntity> latestDecisions;
    private HomeOriginEntity latestHome;
    private LiveWeatherBundle latestWeather;

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState
    ) {
        binding = FragmentDashboardBinding.inflate(inflater, container, false);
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

        binding.cardOriginWeather.setOnClickListener(v -> act.openTab(R.id.nav_profile));
        binding.llVehicleNudge.setOnClickListener(v -> act.openTab(R.id.nav_profile));
        binding.fabNewTrip.setOnClickListener(v -> act.openSetup(null));
        binding.btnCreateFirstTrip.setOnClickListener(v -> act.openSetup(null));

        binding.btnJoinTrip.setOnClickListener(v -> CollaborationDialogs.showJoinTripDialog(
                this,
                c,
                () -> viewModel.rebuildSummaries(latestGroups, latestDecisions)
        ));

        binding.btnSyncNow.setOnClickListener(v -> {
            if (c.syncRunner == null) {
                Toast.makeText(requireContext(), "Sinkronisasi cloud belum aktif.", Toast.LENGTH_SHORT).show();
                return;
            }
            String uid = c.currentUserId();
            if (uid.trim().isEmpty()) return;
            binding.btnSyncNow.setEnabled(false);
            c.executors.networkIo().execute(() -> {
                com.bandingjalan.app.data.sync.SyncRunResult res = c.syncRunner.syncNow(uid);
                c.executors.mainThread().execute(() -> {
                    if (binding == null) return;
                    binding.btnSyncNow.setEnabled(true);
                    Toast.makeText(requireContext(), res.message, Toast.LENGTH_SHORT).show();
                    if (res.ok && res.applied > 0) {
                        viewModel.rebuildSummaries(latestGroups, latestDecisions);
                    }
                });
            });
        });

        viewModel.observeHomeOrigin().observe(getViewLifecycleOwner(), origin -> {
            latestHome = origin;
            renderOriginWeatherStrip();
            if (origin != null) {
                viewModel.loadHomeWeather(origin, false);
            }
        });

        viewModel.getHomeWeather().observe(getViewLifecycleOwner(), bundle -> {
            latestWeather = bundle;
            renderOriginWeatherStrip();
        });

        viewModel.observeVehicle().observe(getViewLifecycleOwner(), vehicle ->
                binding.llVehicleNudge.setVisibility(vehicle == null ? View.VISIBLE : View.GONE));

        viewModel.observeGroups().observe(getViewLifecycleOwner(), groups -> {
            latestGroups = groups;
            viewModel.rebuildSummaries(latestGroups, latestDecisions);
        });

        viewModel.observeAllDecisions().observe(getViewLifecycleOwner(), decisions -> {
            latestDecisions = decisions;
            viewModel.rebuildSummaries(latestGroups, latestDecisions);
        });

        viewModel.getTripSummaries().observe(getViewLifecycleOwner(), this::renderTrips);

        viewModel.getMessage().observe(getViewLifecycleOwner(), msg -> {
            if (msg != null) {
                Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show();
                viewModel.clearMessage();
            }
        });
    }

    private void renderOriginWeatherStrip() {
        if (binding == null) return;
        if (latestHome == null) {
            binding.ivOriginWeatherIcon.setImageResource(R.drawable.ic_location);
            binding.ivOriginWeatherIcon.setColorFilter(ContextCompat.getColor(requireContext(), R.color.e3_terracotta));
            binding.tvOriginTitle.setText("Atur kota asal");
            binding.tvOriginSub.setText("Untuk hitung jarak rute & cuaca live");
            binding.tvOriginTemp.setVisibility(View.GONE);
            return;
        }
        if (latestWeather != null && latestWeather.current != null) {
            LiveWeatherBundle.LiveCurrentWeather cur = latestWeather.current;
            binding.ivOriginWeatherIcon.setImageResource(DateWeatherUi.weatherIconRes(cur.weatherCode, cur.isDay));
            binding.ivOriginWeatherIcon.setColorFilter(
                    ContextCompat.getColor(requireContext(), DateWeatherUi.weatherTintRes(cur.weatherCode, cur.isDay))
            );
            binding.tvOriginTitle.setText(latestHome.name + " · " + Scoring.weatherCodeLabel(cur.weatherCode));
            StringBuilder sub = new StringBuilder();
            if (cur.humidityPct != null) sub.append("Lembap ").append(cur.humidityPct).append("%");
            if (cur.windKmh != null) {
                if (sub.length() > 0) sub.append(" · ");
                sub.append("Angin ").append(Math.round(cur.windKmh)).append(" km/j");
            }
            binding.tvOriginSub.setText(sub.length() > 0 ? sub.toString() : "Kota asal aktif");
            binding.tvOriginTemp.setText(Math.round(cur.tempC) + "°");
            binding.tvOriginTemp.setVisibility(View.VISIBLE);
        } else {
            binding.ivOriginWeatherIcon.setImageResource(R.drawable.ic_location);
            binding.ivOriginWeatherIcon.setColorFilter(ContextCompat.getColor(requireContext(), R.color.e3_olive));
            binding.tvOriginTitle.setText("Berangkat dari " + latestHome.name);
            binding.tvOriginSub.setText(latestHome.admin1 != null ? latestHome.admin1 : "Ketuk untuk ubah");
            binding.tvOriginTemp.setVisibility(View.GONE);
        }
    }

    private void renderTrips(@NonNull List<DashboardViewModel.TripSummary> summaries) {
        MainActivity act = (MainActivity) requireActivity();
        binding.tvTripsCount.setText(summaries.size() + " trip");
        binding.cardEmptyTrips.setVisibility(summaries.isEmpty() ? View.VISIBLE : View.GONE);

        binding.llTripsList.removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(requireContext());
        for (DashboardViewModel.TripSummary s : summaries) {
            ItemTripCardBinding item = ItemTripCardBinding.inflate(inflater, binding.llTripsList, false);
            item.tvTripName.setText(s.group.name);

            if (s.decision != null && s.winnerName != null) {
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

                item.tvTripStatusPill.setVisibility(View.GONE);
                String costLabel = UiUtils.formatCostOrEmpty(s.winnerTotal);
                item.tvTripMeta.setText(s.group.peopleCount + " orang · Budget "
                        + Scoring.formatRupiah(s.group.totalBudget) + " · " + costLabel);
                item.btnTripPrimary.setText("Buka Itinerary");
                item.btnTripPrimary.setEnabled(true);
                item.btnTripPrimary.setOnClickListener(v -> act.openItinerary(s.group.id));
            } else {
                item.flTripBanner.setVisibility(View.GONE);
                item.tvTripStatusPill.setVisibility(View.VISIBLE);
                item.tvTripStatusPill.setText(s.candidateCount >= 2 ? "Siap bandingkan" : "Draft");
                item.tvTripStatusPill.setBackgroundResource(
                        s.candidateCount >= 2 ? R.drawable.bg_pill_terracotta : R.drawable.bg_pill_muted
                );
                item.tvTripStatusPill.setTextColor(ContextCompat.getColor(
                        requireContext(),
                        s.candidateCount >= 2 ? R.color.e3_terracotta_text : R.color.e3_muted
                ));
                item.tvTripMeta.setText(s.group.peopleCount + " orang · Budget "
                        + Scoring.formatRupiah(s.group.totalBudget) + " · " + s.candidateCount + " destinasi");
                item.btnTripPrimary.setText("Bandingkan");
                item.btnTripPrimary.setEnabled(s.candidateCount >= 2);
                item.btnTripPrimary.setOnClickListener(v -> act.openCompare(s.group.id));
            }

            if (!s.group.activityTags.trim().isEmpty()) {
                item.tvTripTags.setVisibility(View.VISIBLE);
                item.tvTripTags.setText(s.group.activityTags.replace(",", " · "));
            } else {
                item.tvTripTags.setVisibility(View.GONE);
            }

            item.btnTripSetup.setOnClickListener(v -> act.openSetup(s.group.id));
            item.btnTripDelete.setOnClickListener(v -> new MaterialAlertDialogBuilder(requireContext())
                    .setTitle("Hapus trip \"" + s.group.name + "\"?")
                    .setMessage("Semua kandidat destinasi, rincian biaya, dan itinerary untuk trip ini akan dihapus.")
                    .setNegativeButton("Batal", null)
                    .setPositiveButton("Hapus", (d, w) -> viewModel.deleteTrip(s.group.id))
                    .show());

            binding.llTripsList.addView(item.getRoot());
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
