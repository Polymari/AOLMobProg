package com.bandingjalan.app.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.bandingjalan.app.AppContainer;
import com.bandingjalan.app.MainActivity;
import com.bandingjalan.app.R;
import com.bandingjalan.app.data.db.BudgetItemEntity;
import com.bandingjalan.app.data.db.DecisionEntity;
import com.bandingjalan.app.data.db.HomeOriginEntity;
import com.bandingjalan.app.data.db.PlaceEntity;
import com.bandingjalan.app.data.db.WeatherSnapshotEntity;
import com.bandingjalan.app.data.repository.LatLngPoint;
import com.bandingjalan.app.databinding.FragmentItineraryBinding;
import com.bandingjalan.app.databinding.ItemDailyWeatherBinding;
import com.bandingjalan.app.databinding.ItemPlaceRowBinding;
import com.bandingjalan.app.domain.Scoring;

import org.maplibre.android.maps.MapLibreMap;
import org.maplibre.android.maps.MapView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class ItineraryFragment extends Fragment {

    private static final String ARG_GROUP_ID = "group_id";

    @NonNull
    public static ItineraryFragment newInstance(long groupId) {
        ItineraryFragment f = new ItineraryFragment();
        Bundle args = new Bundle();
        args.putLong(ARG_GROUP_ID, groupId);
        f.setArguments(args);
        return f;
    }

    private FragmentItineraryBinding binding;
    private ItineraryViewModel viewModel;
    private DecisionEntity latestDecision;
    private HomeOriginEntity latestHome;
    private ItineraryViewModel.ItinerarySnapshot latestSnapshot;
    private List<LatLngPoint> latestRoute = Collections.emptyList();

    @Nullable private MapView mapView;
    @Nullable private MapLibreMap mapLibreMap;

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState
    ) {
        binding = FragmentItineraryBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        MainActivity act = (MainActivity) requireActivity();
        AppContainer c = act.getContainer();
        long groupId = requireArguments().getLong(ARG_GROUP_ID);

        viewModel = new ViewModelProvider(
                this,
                new SimpleViewModelFactory<>(() -> new ItineraryViewModel(
                        groupId, c.tripGroupRepository, c.candidateRepository, c.executors
                ))
        ).get(ItineraryViewModel.class);

        binding.btnBack.setOnClickListener(v -> act.goBack());

        View.OnClickListener shareAction = v -> {
            if (latestSnapshot == null) return;
            Intent intent = new Intent(Intent.ACTION_SEND);
            intent.setType("text/plain");
            intent.putExtra(Intent.EXTRA_SUBJECT, "Itinerary BandingJalan — " + latestSnapshot.candidate.name);
            intent.putExtra(Intent.EXTRA_TEXT, latestSnapshot.shareText);
            startActivity(Intent.createChooser(intent, "Bagikan itinerary"));
        };
        binding.btnItineraryCollab.setOnClickListener(v -> {
            if (latestSnapshot != null) {
                CollaborationDialogs.showTripCollabDialog(this, c, latestSnapshot.group);
            }
        });
        binding.btnItineraryShare.setOnClickListener(shareAction);
        binding.btnItinShareCta.setOnClickListener(shareAction);

        binding.btnItinNav.setOnClickListener(v -> {
            if (latestSnapshot != null && latestSnapshot.candidate.lat != null && latestSnapshot.candidate.lng != null) {
                MapHelper.openGoogleMapsNavigation(
                        requireContext(),
                        latestSnapshot.candidate.lat,
                        latestSnapshot.candidate.lng,
                        latestSnapshot.candidate.name
                );
            } else {
                Toast.makeText(requireContext(), "Koordinat destinasi belum tersedia.", Toast.LENGTH_SHORT).show();
            }
        });

        binding.btnItinExpandMap.setOnClickListener(v -> {
            if (latestSnapshot != null) {
                MapHelper.showFullScreenMapDialog(
                        requireContext(),
                        "Peta " + latestSnapshot.candidate.name,
                        buildPins(latestSnapshot),
                        latestRoute
                );
            }
        });

        viewModel.observeHomeOrigin().observe(getViewLifecycleOwner(), h -> {
            latestHome = h;
            viewModel.loadForDecision(latestDecision, latestHome);
        });
        viewModel.observeDecision().observe(getViewLifecycleOwner(), dec -> {
            latestDecision = dec;
            viewModel.loadForDecision(latestDecision, latestHome);
        });
        viewModel.getSnapshot().observe(getViewLifecycleOwner(), snap -> {
            latestSnapshot = snap;
            if (snap != null) {
                renderItinerary(snap);
            }
        });
        viewModel.getMedia().observe(getViewLifecycleOwner(), m -> {
            if (m != null && m.photoUrl != null) {
                ImageHelper.loadRemoteImage(binding.ivItinHero, m.photoUrl);
            }
        });
        viewModel.getRoutePoints().observe(getViewLifecycleOwner(), pts -> {
            latestRoute = pts != null ? pts : Collections.emptyList();
            if (latestSnapshot != null) {
                refreshMap(latestSnapshot);
            }
        });
    }

    private void renderItinerary(@NonNull ItineraryViewModel.ItinerarySnapshot snap) {
        binding.tvItinGroup.setText(snap.group.name + " · " + snap.group.peopleCount + " orang");
        binding.tvItinDest.setText(snap.candidate.name);
        String region = snap.candidate.admin1 != null ? " · " + snap.candidate.admin1 : "";
        binding.tvItinDateRegion.setText("Berangkat " + DateWeatherUi.formatIndonesianDate(snap.decision.plannedDate) + region);
        binding.tvItinDistance.setText("Jarak dari rumah: " + Scoring.formatDistance(snap.candidate.distanceM)
                + " · " + Scoring.formatDuration(snap.candidate.durationS) + " (tanpa macet)");

        binding.tvItinTotal.setText(UiUtils.formatCostOrEmpty(snap.totalCost));
        binding.tvItinSplit.setText(snap.perPersonCost != null
                ? "≈ " + Scoring.formatRupiah(snap.perPersonCost) + "/orang"
                : "");

        if (snap.totalCost <= 0L) {
            binding.tvItinBudgetBadge.setText("Belum diisi");
            binding.tvItinBudgetBadge.setBackgroundResource(R.drawable.bg_pill_muted);
            binding.tvItinBudgetBadge.setTextColor(ContextCompat.getColor(requireContext(), R.color.e3_muted));
        } else if (snap.budgetStatus.isWithinBudget) {
            binding.tvItinBudgetBadge.setText("Sisa " + Scoring.formatRupiah(snap.budgetStatus.diff));
            binding.tvItinBudgetBadge.setBackgroundResource(R.drawable.bg_pill_olive);
            binding.tvItinBudgetBadge.setTextColor(ContextCompat.getColor(requireContext(), R.color.e3_olive_text));
        } else {
            binding.tvItinBudgetBadge.setText("Lebih " + Scoring.formatRupiah(snap.budgetStatus.diff));
            binding.tvItinBudgetBadge.setBackgroundResource(R.drawable.bg_pill_error);
            binding.tvItinBudgetBadge.setTextColor(ContextCompat.getColor(requireContext(), R.color.e3_error));
        }

        boolean hasCoords = snap.candidate.lat != null && snap.candidate.lng != null;
        binding.btnItinNav.setEnabled(hasCoords);

        // Places
        binding.llItinPlaces.removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(requireContext());
        if (snap.places.isEmpty()) {
            binding.llItinPlaces.addView(mutedLine("Belum ada tempat singgah tercatat."));
        } else {
            int idx = 1;
            for (PlaceEntity p : snap.places) {
                ItemPlaceRowBinding row = ItemPlaceRowBinding.inflate(inflater, binding.llItinPlaces, false);
                row.tvPlaceRowName.setText(idx + ". " + p.name);
                row.tvPlaceRowMeta.setText((p.category.isEmpty() ? "Tempat" : p.category) + " · " + Scoring.formatRupiah(p.estCost));
                row.btnPlaceRowDelete.setVisibility(View.GONE);
                if (p.lat != null && p.lng != null) {
                    row.btnPlaceRowNav.setVisibility(View.VISIBLE);
                    row.btnPlaceRowNav.setOnClickListener(v -> MapHelper.openGoogleMapsPlace(requireContext(), p.lat, p.lng, p.name));
                }
                binding.llItinPlaces.addView(row.getRoot());
                idx++;
            }
        }

        // Budgets
        binding.llItinBudgets.removeAllViews();
        if (snap.budgetItems.isEmpty()) {
            binding.llItinBudgets.addView(mutedLine("Belum ada rincian biaya tercatat."));
        } else {
            for (BudgetItemEntity b : snap.budgetItems) {
                TextView tv = new TextView(requireContext());
                tv.setText("• " + b.label + " (" + b.qty + " × " + Scoring.formatRupiah(b.estCost) + ") = "
                        + Scoring.formatRupiah(b.estCost * (long) b.qty));
                tv.setTextAppearance(R.style.TextAppearance_BandingJalan_Body);
                tv.setPadding(0, 6, 0, 6);
                binding.llItinBudgets.addView(tv);
            }
        }

        // Weather
        binding.llItinWeather.removeAllViews();
        if (snap.weather.isEmpty()) {
            binding.llItinWeather.addView(mutedLine("Cuaca belum pernah disimpan untuk destinasi ini."));
        } else {
            long maxFetched = 0L;
            for (WeatherSnapshotEntity w : snap.weather) {
                if (w.fetchedAt > maxFetched) maxFetched = w.fetchedAt;
            }
            binding.tvItinWeatherHeader.setText("Cuaca tersimpan · " + DateWeatherUi.formatFetchedAt(maxFetched));
            int startIdx = Math.max(0, snap.weather.size() - 7);
            for (int i = startIdx; i < snap.weather.size(); i++) {
                WeatherSnapshotEntity w = snap.weather.get(i);
                ItemDailyWeatherBinding row = ItemDailyWeatherBinding.inflate(inflater, binding.llItinWeather, false);
                row.tvDayDate.setText(DateWeatherUi.shortWeatherDate(w.date));
                row.ivDayIcon.setImageResource(DateWeatherUi.weatherIconRes(w.weatherCode, true));
                row.ivDayIcon.setColorFilter(ContextCompat.getColor(requireContext(), DateWeatherUi.weatherTintRes(w.weatherCode, true)));
                row.tvDayCond.setText(Scoring.weatherCodeLabel(w.weatherCode));
                row.tvDayRain.setText(w.precipProb != null ? ("Hujan " + w.precipProb + "%") : "");
                String temps = (w.tempMin != null && w.tempMax != null)
                        ? (Math.round(w.tempMin) + "° / " + Math.round(w.tempMax) + "°")
                        : "—";
                row.tvDayTemps.setText(temps);
                binding.llItinWeather.addView(row.getRoot());
            }
        }

        refreshMap(snap);
    }

    @NonNull
    private TextView mutedLine(@NonNull String text) {
        TextView tv = new TextView(requireContext());
        tv.setText(text);
        tv.setTextAppearance(R.style.TextAppearance_BandingJalan_Muted);
        tv.setPadding(0, 4, 0, 4);
        return tv;
    }

    @NonNull
    private List<MapHelper.MapPin> buildPins(@NonNull ItineraryViewModel.ItinerarySnapshot snap) {
        List<MapHelper.MapPin> pins = new ArrayList<>();
        if (latestHome != null) {
            pins.add(new MapHelper.MapPin("home", "Asal: " + latestHome.name, latestHome.lat, latestHome.lng, MapHelper.PinKind.HOME));
        }
        if (snap.candidate.lat != null && snap.candidate.lng != null) {
            pins.add(new MapHelper.MapPin("win", snap.candidate.name, snap.candidate.lat, snap.candidate.lng, MapHelper.PinKind.WINNER));
        }
        for (PlaceEntity p : snap.places) {
            if (p.lat != null && p.lng != null) {
                pins.add(new MapHelper.MapPin("p-" + p.id, p.name, p.lat, p.lng, MapHelper.PinKind.PLACE));
            }
        }
        return pins;
    }

    private void refreshMap(@NonNull ItineraryViewModel.ItinerarySnapshot snap) {
        if (binding == null) return;
        if (snap.candidate.lat == null || snap.candidate.lng == null) {
            binding.cardItinMap.setVisibility(View.GONE);
            return;
        }
        binding.cardItinMap.setVisibility(View.VISIBLE);
        List<MapHelper.MapPin> pins = buildPins(snap);
        if (mapView == null) {
            mapView = MapHelper.createTextureMapView(requireContext());
            binding.flItinMapHost.removeAllViews();
            binding.flItinMapHost.addView(mapView);
            mapView.onCreate(null);
            mapView.onStart();
            mapView.onResume();
            mapView.getMapAsync(map -> {
                mapLibreMap = map;
                MapHelper.renderMap(map, pins, latestRoute, null);
            });
        } else if (mapLibreMap != null) {
            MapHelper.updateMapData(mapLibreMap, pins, latestRoute);
        }
    }

    @Override
    public void onStart() {
        super.onStart();
        if (mapView != null) mapView.onStart();
    }

    @Override
    public void onResume() {
        super.onResume();
        if (mapView != null) mapView.onResume();
    }

    @Override
    public void onPause() {
        if (mapView != null) mapView.onPause();
        super.onPause();
    }

    @Override
    public void onStop() {
        if (mapView != null) mapView.onStop();
        super.onStop();
    }

    @Override
    public void onLowMemory() {
        super.onLowMemory();
        if (mapView != null) mapView.onLowMemory();
    }

    @Override
    public void onDestroyView() {
        if (mapView != null) {
            mapView.onDestroy();
            mapView = null;
            mapLibreMap = null;
        }
        super.onDestroyView();
        binding = null;
    }
}
