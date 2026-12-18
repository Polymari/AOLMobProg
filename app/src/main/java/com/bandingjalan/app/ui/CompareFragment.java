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
import com.bandingjalan.app.data.db.CandidateEntity;
import com.bandingjalan.app.data.db.DecisionEntity;
import com.bandingjalan.app.data.db.HomeOriginEntity;
import com.bandingjalan.app.data.db.TripGroupEntity;
import com.bandingjalan.app.data.repository.LatLngPoint;
import com.bandingjalan.app.databinding.FragmentCompareBinding;
import com.bandingjalan.app.databinding.ItemCompareCardBinding;
import com.bandingjalan.app.domain.Scoring;
import com.google.android.material.chip.Chip;
import com.google.android.material.datepicker.MaterialDatePicker;

import org.maplibre.android.maps.MapLibreMap;
import org.maplibre.android.maps.MapView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

public class CompareFragment extends Fragment {

    private static final String ARG_GROUP_ID = "group_id";

    @NonNull
    public static CompareFragment newInstance(long groupId) {
        CompareFragment f = new CompareFragment();
        Bundle args = new Bundle();
        args.putLong(ARG_GROUP_ID, groupId);
        f.setArguments(args);
        return f;
    }

    private FragmentCompareBinding binding;
    private CompareViewModel viewModel;
    private long groupId;

    private TripGroupEntity latestGroup;
    private List<CandidateEntity> latestCandidates = Collections.emptyList();
    private DecisionEntity latestDecision;
    private HomeOriginEntity latestHome;
    private List<CompareViewModel.CandidateScoreRow> latestRows = Collections.emptyList();
    private List<LatLngPoint> latestRoute = Collections.emptyList();
    private long selectedMapCandidateId = -1L;

    @Nullable private MapView mapView;
    @Nullable private MapLibreMap mapLibreMap;

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState
    ) {
        binding = FragmentCompareBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        MainActivity act = (MainActivity) requireActivity();
        AppContainer c = act.getContainer();
        groupId = requireArguments().getLong(ARG_GROUP_ID);

        viewModel = new ViewModelProvider(
                this,
                new SimpleViewModelFactory<>(() -> new CompareViewModel(
                        groupId, c.tripGroupRepository, c.candidateRepository, c.executors
                ))
        ).get(CompareViewModel.class);

        binding.btnBack.setOnClickListener(v -> act.goBack());

        binding.toggleCompareView.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (!isChecked) return;
            boolean mapMode = checkedId == R.id.btn_view_map;
            binding.scrollCompareList.setVisibility(mapMode ? View.GONE : View.VISIBLE);
            binding.llCompareMapMode.setVisibility(mapMode ? View.VISIBLE : View.GONE);
            if (mapMode) {
                ensureCompareMap();
            }
        });

        binding.btnCompareExpandMap.setOnClickListener(v -> MapHelper.showFullScreenMapDialog(
                requireContext(),
                latestGroup != null ? ("Peta " + latestGroup.name) : "Peta Perbandingan",
                buildComparePins(),
                latestRoute
        ));

        viewModel.observeGroup().observe(getViewLifecycleOwner(), g -> {
            latestGroup = g;
            if (g != null) {
                binding.tvCompareTitle.setText(g.name);
                binding.tvCompareSub.setText(g.peopleCount + " orang · Budget " + Scoring.formatRupiah(g.totalBudget));
            }
            viewModel.rebuildScores(latestGroup, latestCandidates, latestDecision);
        });
        viewModel.observeCandidates().observe(getViewLifecycleOwner(), list -> {
            latestCandidates = list != null ? list : Collections.emptyList();
            viewModel.backfillMissingDistances(latestHome, latestCandidates);
            viewModel.rebuildScores(latestGroup, latestCandidates, latestDecision);
        });
        viewModel.observeDecision().observe(getViewLifecycleOwner(), dec -> {
            latestDecision = dec;
            viewModel.rebuildScores(latestGroup, latestCandidates, latestDecision);
        });
        viewModel.observeHomeOrigin().observe(getViewLifecycleOwner(), h -> {
            latestHome = h;
            viewModel.backfillMissingDistances(latestHome, latestCandidates);
            refreshCompareMap();
        });
        viewModel.getScoreRows().observe(getViewLifecycleOwner(), rows -> {
            latestRows = rows != null ? rows : Collections.emptyList();
            renderScoreCards();
            renderMapChips();
            refreshCompareMap();
        });
        viewModel.getSelectedRoute().observe(getViewLifecycleOwner(), route -> {
            latestRoute = route != null ? route : Collections.emptyList();
            refreshCompareMap();
        });
        viewModel.getMessage().observe(getViewLifecycleOwner(), msg -> {
            if (msg != null) {
                Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show();
                viewModel.clearMessage();
            }
        });
    }

    private void renderScoreCards() {
        MainActivity act = (MainActivity) requireActivity();
        binding.llCompareCards.removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(requireContext());

        for (CompareViewModel.CandidateScoreRow row : latestRows) {
            ItemCompareCardBinding card = ItemCompareCardBinding.inflate(inflater, binding.llCompareCards, false);
            card.tvCmpName.setText(row.candidate.name);
            card.tvCmpWinnerBadge.setVisibility(row.isWinner ? View.VISIBLE : View.GONE);

            if (row.isWinner) {
                card.cardCmpRoot.setStrokeColor(ContextCompat.getColor(requireContext(), R.color.e3_olive));
                card.cardCmpRoot.setCardBackgroundColor(ContextCompat.getColor(requireContext(), R.color.e3_secondary_container));
            }

            if (row.totalCost <= 0L) {
                card.tvCmpBudgetPill.setText("Belum diisi");
                card.tvCmpBudgetPill.setBackgroundResource(R.drawable.bg_pill_muted);
                card.tvCmpBudgetPill.setTextColor(ContextCompat.getColor(requireContext(), R.color.e3_muted));
                card.pbCmpBudget.setVisibility(View.GONE);
            } else if (row.budgetStatus.isWithinBudget) {
                card.tvCmpBudgetPill.setText("Sisa " + Scoring.formatRupiah(row.budgetStatus.diff));
                card.tvCmpBudgetPill.setBackgroundResource(R.drawable.bg_pill_olive);
                card.tvCmpBudgetPill.setTextColor(ContextCompat.getColor(requireContext(), R.color.e3_olive_text));
                card.pbCmpBudget.setVisibility(View.VISIBLE);
                card.pbCmpBudget.setProgressTintList(ContextCompat.getColorStateList(requireContext(), R.color.e3_olive));
                card.pbCmpBudget.setProgress(Math.round(row.budgetStatus.ratio * 100f));
            } else {
                card.tvCmpBudgetPill.setText("Lebih " + Scoring.formatRupiah(row.budgetStatus.diff));
                card.tvCmpBudgetPill.setBackgroundResource(R.drawable.bg_pill_error);
                card.tvCmpBudgetPill.setTextColor(ContextCompat.getColor(requireContext(), R.color.e3_error));
                card.pbCmpBudget.setVisibility(View.VISIBLE);
                card.pbCmpBudget.setProgressTintList(ContextCompat.getColorStateList(requireContext(), R.color.e3_error));
                card.pbCmpBudget.setProgress(100);
            }

            card.tvCmpRegion.setText(row.candidate.admin1 != null && !row.candidate.admin1.trim().isEmpty()
                    ? row.candidate.admin1 : row.candidate.source);
            card.tvCmpTotal.setText(UiUtils.formatCostOrEmpty(row.totalCost));
            card.tvCmpPerPerson.setText(row.perPersonCost != null
                    ? ("≈ " + Scoring.formatRupiah(row.perPersonCost) + "/orang")
                    : "");

            String distStr = row.candidate.distanceM != null
                    ? (Scoring.formatDistance(row.candidate.distanceM) + " · " + Scoring.formatDuration(row.candidate.durationS))
                    : "Belum ada rute";
            card.tvCmpMetricDist.setText(distStr);
            card.tvCmpMetricFit.setText(row.activityFitPct != null ? (row.activityFitPct + "%") : "—");
            card.tvCmpMetricCrowd.setText(Scoring.crowdLabel(row.candidate.expectedCrowd));

            String stopsLabel = row.placeCount > 0 ? (" · " + row.placeCount + " tempat") : "";
            card.tvCmpWeather.setText("Cuaca: " + row.weatherSummary + stopsLabel);

            card.btnCmpDetail.setOnClickListener(v -> act.openCandidateDetail(groupId, row.candidate.id));
            card.btnCmpPick.setText(row.isWinner ? "Ubah tanggal" : "Pilih tujuan");
            card.btnCmpPick.setOnClickListener(v -> showDatePickerAndDecide(row.candidate));

            binding.llCompareCards.addView(card.getRoot());
        }
    }

    private void renderMapChips() {
        if (binding == null) return;
        binding.cgMapCandidates.removeAllViews();
        if (latestRows.isEmpty()) return;
        if (selectedMapCandidateId == -1L) {
            selectedMapCandidateId = latestRows.get(0).candidate.id;
        }
        CompareViewModel.CandidateScoreRow activeRow = null;
        for (CompareViewModel.CandidateScoreRow row : latestRows) {
            Chip chip = new Chip(requireContext(), null, com.google.android.material.R.attr.chipStyle);
            chip.setTag(row.candidate.id);
            chip.setText(row.candidate.name);
            chip.setCheckable(true);
            boolean checked = row.candidate.id == selectedMapCandidateId;
            chip.setChecked(checked);
            if (checked) activeRow = row;
            chip.setOnClickListener(v -> selectPreviewRow(row));
            binding.cgMapCandidates.addView(chip);
        }
        if (activeRow != null && binding.llCompareMapMode.getVisibility() == View.VISIBLE) {
            updatePreviewCard(activeRow);
        }
    }

    @NonNull
    private List<MapHelper.MapPin> buildComparePins() {
        List<MapHelper.MapPin> pins = new ArrayList<>();
        if (latestHome != null) {
            pins.add(new MapHelper.MapPin("home", "Asal: " + latestHome.name, latestHome.lat, latestHome.lng, MapHelper.PinKind.HOME));
        }
        for (CompareViewModel.CandidateScoreRow row : latestRows) {
            if (row.candidate.lat != null && row.candidate.lng != null) {
                pins.add(new MapHelper.MapPin(
                        "cand-" + row.candidate.id,
                        row.candidate.name,
                        row.candidate.lat,
                        row.candidate.lng,
                        row.isWinner ? MapHelper.PinKind.WINNER : MapHelper.PinKind.DESTINATION
                ));
            }
        }
        return pins;
    }

    private void ensureCompareMap() {
        if (mapView == null) {
            mapView = MapHelper.createTextureMapView(requireContext());
            binding.flCompareMapHost.removeAllViews();
            binding.flCompareMapHost.addView(mapView);
            mapView.onCreate(null);
            mapView.onStart();
            mapView.onResume();
            mapView.getMapAsync(map -> {
                mapLibreMap = map;
                MapHelper.renderMap(map, buildComparePins(), latestRoute, this::onPinTapped);
            });
            if (!latestRows.isEmpty()) {
                selectPreviewRow(latestRows.get(0));
            }
        } else {
            refreshCompareMap();
        }
    }

    private void refreshCompareMap() {
        if (mapLibreMap != null) {
            MapHelper.updateMapData(mapLibreMap, buildComparePins(), latestRoute);
        }
    }

    private void onPinTapped(@NonNull MapHelper.MapPin pin) {
        if (!pin.id.startsWith("cand-")) return;
        try {
            long id = Long.parseLong(pin.id.substring(5));
            for (CompareViewModel.CandidateScoreRow row : latestRows) {
                if (row.candidate.id == id) {
                    selectPreviewRow(row);
                    return;
                }
            }
        } catch (NumberFormatException ignored) {
        }
    }

    private void selectPreviewRow(@NonNull CompareViewModel.CandidateScoreRow row) {
        selectedMapCandidateId = row.candidate.id;
        // Update chip checked state in-place instead of tearing down and re-inflating the ChipGroup.
        for (int i = 0; i < binding.cgMapCandidates.getChildCount(); i++) {
            View child = binding.cgMapCandidates.getChildAt(i);
            if (child instanceof Chip) {
                Object tag = child.getTag();
                ((Chip) child).setChecked(tag instanceof Long && (Long) tag == selectedMapCandidateId);
            }
        }
        updatePreviewCard(row);
        viewModel.loadRouteFor(latestHome, row.candidate);
    }

    private void updatePreviewCard(@NonNull CompareViewModel.CandidateScoreRow row) {
        MainActivity act = (MainActivity) requireActivity();
        binding.cardMapPreview.setVisibility(View.VISIBLE);
        binding.tvPreviewName.setText(row.candidate.name);
        String dist = row.candidate.distanceM != null
                ? (Scoring.formatDistance(row.candidate.distanceM) + " · " + Scoring.formatDuration(row.candidate.durationS))
                : "Rute tersedia";
        binding.tvPreviewMeta.setText(dist + " · " + UiUtils.formatCostOrEmpty(row.totalCost));
        binding.btnPreviewDetail.setOnClickListener(v -> act.openCandidateDetail(groupId, row.candidate.id));
        binding.btnPreviewChoose.setText(row.isWinner ? "Ubah tanggal" : "Pilih tujuan");
        binding.btnPreviewChoose.setOnClickListener(v -> showDatePickerAndDecide(row.candidate));
    }

    private void showDatePickerAndDecide(@NonNull CandidateEntity candidate) {
        MainActivity act = (MainActivity) requireActivity();
        MaterialDatePicker<Long> picker = MaterialDatePicker.Builder.datePicker()
                .setTitleText("Tanggal berangkat ke " + candidate.name)
                .setSelection(MaterialDatePicker.todayInUtcMilliseconds())
                .build();
        picker.addOnPositiveButtonClickListener(selection -> {
            SimpleDateFormat iso = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
            iso.setTimeZone(TimeZone.getTimeZone("UTC"));
            String dateStr = iso.format(new Date(selection));
            viewModel.saveDecision(candidate.id, dateStr, () -> act.openItinerary(groupId));
        });
        picker.show(getParentFragmentManager(), "trip_date_picker");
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
