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
import java.util.Locale;

public class DashboardFragment extends Fragment {

    private FragmentDashboardBinding binding;
    private DashboardViewModel viewModel;
    private List<TripGroupEntity> latestGroups;
    private List<DecisionEntity> latestDecisions;
    private HomeOriginEntity latestHome;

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

        binding.cardHomeTile.setOnClickListener(v -> act.openTab(R.id.nav_profile));
        binding.cardVehicleTile.setOnClickListener(v -> act.openTab(R.id.nav_profile));
        binding.fabNewTrip.setOnClickListener(v -> act.openSetup(null));
        binding.btnCreateFirstTrip.setOnClickListener(v -> act.openSetup(null));

        viewModel.observeHomeOrigin().observe(getViewLifecycleOwner(), origin -> {
            latestHome = origin;
            if (origin != null) {
                binding.tvHomeTileValue.setText(origin.name);
                binding.tvHomeTileSub.setText(origin.admin1 != null ? origin.admin1 : "Tersimpan");
                viewModel.loadHomeWeather(origin, false);
            } else {
                binding.tvHomeTileValue.setText("Belum diatur");
                binding.tvHomeTileSub.setText("Ketuk untuk atur");
                binding.cardHomeWeather.setVisibility(View.GONE);
            }
        });

        viewModel.getHomeWeather().observe(getViewLifecycleOwner(), bundle -> {
            if (bundle == null || bundle.current == null || latestHome == null) {
                binding.cardHomeWeather.setVisibility(View.GONE);
                return;
            }
            LiveWeatherBundle.LiveCurrentWeather cur = bundle.current;
            binding.cardHomeWeather.setVisibility(View.VISIBLE);
            binding.tvHomeWeatherCity.setText("CUACA SAAT INI • " + latestHome.name.toUpperCase(Locale.ROOT));
            StringBuilder desc = new StringBuilder(Scoring.weatherCodeLabel(cur.weatherCode));
            if (cur.humidityPct != null) desc.append(" · Kelembapan ").append(cur.humidityPct).append("%");
            if (cur.windKmh != null) desc.append(" · Angin ").append(Math.round(cur.windKmh)).append(" km/j");
            binding.tvHomeWeatherDesc.setText(desc.toString());
            binding.tvHomeWeatherTemp.setText(Math.round(cur.tempC) + "°C");
            binding.ivHomeWeatherIcon.setImageResource(DateWeatherUi.weatherIconRes(cur.weatherCode, cur.isDay));
            binding.ivHomeWeatherIcon.setColorFilter(
                    ContextCompat.getColor(requireContext(), DateWeatherUi.weatherTintRes(cur.weatherCode, cur.isDay))
            );
        });

        viewModel.observeVehicle().observe(getViewLifecycleOwner(), vehicle -> {
            if (vehicle != null) {
                binding.tvVehicleTileValue.setText(String.format(Locale.US, "%.1f km/L", vehicle.consumptionKmpl));
                binding.tvVehicleTileSub.setText(Scoring.formatRupiah(vehicle.fuelPricePerLiter) + "/L");
            } else {
                binding.tvVehicleTileValue.setText("Belum diatur");
                binding.tvVehicleTileSub.setText("Untuk hitung bensin");
            }
        });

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

    private void renderTrips(@NonNull List<DashboardViewModel.TripSummary> summaries) {
        MainActivity act = (MainActivity) requireActivity();
        binding.tvTripsCount.setText(summaries.size() + " trip");
        binding.cardEmptyTrips.setVisibility(summaries.isEmpty() ? View.VISIBLE : View.GONE);

        // Highlight most recent decided trip
        DashboardViewModel.TripSummary recentDecided = null;
        for (DashboardViewModel.TripSummary s : summaries) {
            if (s.decision != null && s.winnerName != null) {
                recentDecided = s;
                break;
            }
        }
        if (recentDecided != null) {
            binding.cardRecentDecision.setVisibility(View.VISIBLE);
            binding.tvDecisionWinner.setText(recentDecided.winnerName);
            String dateLabel = DateWeatherUi.formatIndonesianDate(recentDecided.decision.plannedDate);
            binding.tvDecisionMeta.setText(recentDecided.group.name + " · " + dateLabel
                    + " · " + Scoring.formatRupiah(recentDecided.winnerTotal));
            long gid = recentDecided.group.id;
            binding.btnOpenDecision.setOnClickListener(v -> act.openItinerary(gid));
        } else {
            binding.cardRecentDecision.setVisibility(View.GONE);
        }

        binding.llTripsList.removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(requireContext());
        for (DashboardViewModel.TripSummary s : summaries) {
            ItemTripCardBinding item = ItemTripCardBinding.inflate(inflater, binding.llTripsList, false);
            item.tvTripName.setText(s.group.name);
            String meta = s.group.peopleCount + " orang · Budget " + Scoring.formatRupiah(s.group.totalBudget)
                    + " · " + s.candidateCount + " destinasi";
            item.tvTripMeta.setText(meta);

            if (!s.group.activityTags.trim().isEmpty()) {
                item.tvTripTags.setVisibility(View.VISIBLE);
                item.tvTripTags.setText("Minat: " + s.group.activityTags.replace(",", " · "));
            } else {
                item.tvTripTags.setVisibility(View.GONE);
            }

            if (s.decision != null && s.winnerName != null) {
                item.tvTripStatusPill.setText("Dipilih: " + s.winnerName);
                item.tvTripStatusPill.setBackgroundResource(R.drawable.bg_pill_olive);
                item.tvTripStatusPill.setTextColor(ContextCompat.getColor(requireContext(), R.color.e3_olive_text));
                item.btnTripPrimary.setText("Itinerary");
                item.btnTripPrimary.setOnClickListener(v -> act.openItinerary(s.group.id));
            } else {
                item.tvTripStatusPill.setText(s.candidateCount >= 2 ? "Siap bandingkan" : "Draft");
                item.tvTripStatusPill.setBackgroundResource(
                        s.candidateCount >= 2 ? R.drawable.bg_pill_terracotta : R.drawable.bg_pill_muted
                );
                item.tvTripStatusPill.setTextColor(ContextCompat.getColor(
                        requireContext(),
                        s.candidateCount >= 2 ? R.color.e3_terracotta_text : R.color.e3_muted
                ));
                item.btnTripPrimary.setText("Bandingkan");
                item.btnTripPrimary.setEnabled(s.candidateCount >= 2);
                item.btnTripPrimary.setOnClickListener(v -> act.openCompare(s.group.id));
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
