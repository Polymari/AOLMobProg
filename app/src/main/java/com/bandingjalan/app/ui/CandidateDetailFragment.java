package com.bandingjalan.app.ui;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.LinearLayout;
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
import com.bandingjalan.app.data.db.CandidateEntity;
import com.bandingjalan.app.data.db.HomeOriginEntity;
import com.bandingjalan.app.data.db.PlaceEntity;
import com.bandingjalan.app.data.db.TripGroupEntity;
import com.bandingjalan.app.data.db.WeatherSnapshotEntity;
import com.bandingjalan.app.data.repository.LatLngPoint;
import com.bandingjalan.app.data.repository.LiveWeatherBundle;
import com.bandingjalan.app.data.repository.NearbyLandmark;
import com.bandingjalan.app.data.repository.PlaceSearchItem;
import com.bandingjalan.app.databinding.FragmentCandidateDetailBinding;
import com.bandingjalan.app.databinding.ItemBudgetRowBinding;
import com.bandingjalan.app.databinding.ItemDailyWeatherBinding;
import com.bandingjalan.app.databinding.ItemHourlyWeatherBinding;
import com.bandingjalan.app.databinding.ItemLandmarkCardBinding;
import com.bandingjalan.app.databinding.ItemPlaceRowBinding;
import com.bandingjalan.app.databinding.ItemPlaceSearchBinding;
import com.bandingjalan.app.domain.Scoring;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;

import org.maplibre.android.maps.MapLibreMap;
import org.maplibre.android.maps.MapView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;

public class CandidateDetailFragment extends Fragment {

    private static final String ARG_GROUP_ID = "group_id";
    private static final String ARG_CAND_ID = "candidate_id";

    @NonNull
    public static CandidateDetailFragment newInstance(long groupId, long candidateId) {
        CandidateDetailFragment f = new CandidateDetailFragment();
        Bundle args = new Bundle();
        args.putLong(ARG_GROUP_ID, groupId);
        args.putLong(ARG_CAND_ID, candidateId);
        f.setArguments(args);
        return f;
    }

    private FragmentCandidateDetailBinding binding;
    private CandidateDetailViewModel viewModel;

    private TripGroupEntity latestGroup;
    private CandidateEntity latestCandidate;
    private HomeOriginEntity latestHome;
    private List<BudgetItemEntity> latestBudgets = Collections.emptyList();
    private List<PlaceEntity> latestPlaces = Collections.emptyList();
    private List<LatLngPoint> latestRoute = Collections.emptyList();

    @Nullable private MapView mapView;
    @Nullable private MapLibreMap mapLibreMap;
    @Nullable private String lastTagsCsv = null;
    private int lastCrowdSentinel = Integer.MIN_VALUE;
    @Nullable private String lastMapSig = null;

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState
    ) {
        binding = FragmentCandidateDetailBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        MainActivity act = (MainActivity) requireActivity();
        AppContainer c = act.getContainer();
        long groupId = requireArguments().getLong(ARG_GROUP_ID);
        long candidateId = requireArguments().getLong(ARG_CAND_ID);

        viewModel = new ViewModelProvider(
                this,
                new SimpleViewModelFactory<>(() -> new CandidateDetailViewModel(
                        groupId, candidateId, c.candidateRepository, c.tripGroupRepository, c.executors
                ))
        ).get(CandidateDetailViewModel.class);

        binding.btnBack.setOnClickListener(v -> act.goBack());
        binding.btnRefreshEnrich.setOnClickListener(v -> viewModel.refreshEnrichment());
        binding.btnAddBudget.setOnClickListener(v -> showBudgetDialog(null));
        binding.btnAddFuel.setOnClickListener(v -> viewModel.insertFuelEstimate());

        binding.btnPlaceSearch.setOnClickListener(v -> triggerPlaceSearch());
        binding.etPlaceSearch.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                triggerPlaceSearch();
                return true;
            }
            return false;
        });

        binding.btnPlaceMapPick.setOnClickListener(v -> {
            double lat = latestCandidate != null && latestCandidate.lat != null ? latestCandidate.lat : -6.9175;
            double lng = latestCandidate != null && latestCandidate.lng != null ? latestCandidate.lng : 107.6191;
            MapHelper.showMapPickerDialog(requireContext(), "Pilih lokasi tempat di peta", lat, lng,
                    (pickedLat, pickedLng) -> viewModel.addPlaceFromMap(pickedLat, pickedLng, "", 0L));
        });

        binding.btnPlaceManual.setOnClickListener(v -> showManualPlaceDialog());

        binding.btnAttachCoords.setOnClickListener(v -> {
            double lat = latestCandidate != null && latestCandidate.lat != null ? latestCandidate.lat
                    : (latestHome != null ? latestHome.lat : -6.9175);
            double lng = latestCandidate != null && latestCandidate.lng != null ? latestCandidate.lng
                    : (latestHome != null ? latestHome.lng : 107.6191);
            MapHelper.showMapPickerDialog(requireContext(), "Tautkan koordinat destinasi", lat, lng,
                    (pickedLat, pickedLng) -> viewModel.attachCoordsFromMap(pickedLat, pickedLng));
        });

        binding.btnNavigateGmaps.setOnClickListener(v -> {
            if (latestCandidate != null && latestCandidate.lat != null && latestCandidate.lng != null) {
                MapHelper.openGoogleMapsNavigation(requireContext(), latestCandidate.lat, latestCandidate.lng, latestCandidate.name);
            } else {
                Toast.makeText(requireContext(), "Tautkan lokasi di peta terlebih dulu.", Toast.LENGTH_SHORT).show();
            }
        });

        binding.btnExpandMap.setOnClickListener(v -> {
            if (latestCandidate != null) {
                MapHelper.showFullScreenMapDialog(
                        requireContext(),
                        "Peta " + latestCandidate.name,
                        buildMapPins(),
                        latestRoute
                );
            }
        });

        viewModel.observeGroup().observe(getViewLifecycleOwner(), g -> {
            latestGroup = g;
            renderBudgetTotals();
        });
        viewModel.observeHomeOrigin().observe(getViewLifecycleOwner(), h -> {
            latestHome = h;
            viewModel.loadExtrasIfNeeded(latestCandidate, latestHome);
            refreshEmbeddedMap();
        });
        viewModel.observeCandidate().observe(getViewLifecycleOwner(), cand -> {
            latestCandidate = cand;
            if (cand != null) {
                renderCandidateHeader(cand);
                viewModel.loadExtrasIfNeeded(cand, latestHome);
                refreshEmbeddedMap();
            }
        });
        viewModel.getMedia().observe(getViewLifecycleOwner(), m -> {
            if (m != null) {
                if (m.photoUrl != null) {
                    ImageHelper.loadRemoteImage(binding.ivHeroPhoto, m.photoUrl);
                }
                if (m.description != null && !m.description.trim().isEmpty()) {
                    binding.tvHeroDesc.setText(m.description);
                    binding.tvHeroDesc.setVisibility(View.VISIBLE);
                }
            }
        });
        viewModel.getRoutePoints().observe(getViewLifecycleOwner(), pts -> {
            latestRoute = pts != null ? pts : Collections.emptyList();
            refreshEmbeddedMap();
        });
        viewModel.getLiveWeather().observe(getViewLifecycleOwner(), this::renderLiveWeather);
        viewModel.observeWeather().observe(getViewLifecycleOwner(), this::renderDailyWeather);
        viewModel.getNearbyLandmarks().observe(getViewLifecycleOwner(), this::renderNearbyLandmarks);
        viewModel.observeBudgetItems().observe(getViewLifecycleOwner(), items -> {
            latestBudgets = items != null ? items : Collections.emptyList();
            renderBudgetList();
            renderBudgetTotals();
        });
        viewModel.observePlaces().observe(getViewLifecycleOwner(), places -> {
            latestPlaces = places != null ? places : Collections.emptyList();
            renderPlacesList();
            renderBudgetTotals();
            refreshEmbeddedMap();
        });
        viewModel.getPlaceSearchResults().observe(getViewLifecycleOwner(), this::renderPlaceSearchResults);
        viewModel.getMessage().observe(getViewLifecycleOwner(), msg -> {
            if (msg != null) {
                Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show();
                viewModel.clearMessage();
            }
        });
    }

    private void renderCandidateHeader(@NonNull CandidateEntity cand) {
        binding.tvToolbarTitle.setText(cand.name);
        binding.tvHeroName.setText(cand.name);
        binding.tvHeroRegion.setText(cand.admin1 != null && !cand.admin1.trim().isEmpty() ? cand.admin1 : cand.source);
        binding.tvRouteSummary.setText("Jarak dari rumah: " + Scoring.formatDistance(cand.distanceM)
                + " · " + Scoring.formatDuration(cand.durationS) + " (tanpa macet)");

        boolean hasCoords = cand.lat != null && cand.lng != null;
        binding.btnNavigateGmaps.setEnabled(hasCoords);
        binding.btnAttachCoords.setText(hasCoords ? "Ubah titik" : "Tautkan peta");

        // Tags (only re-inflate when tag CSV actually changed)
        if (!cand.activityTags.equals(lastTagsCsv)) {
            lastTagsCsv = cand.activityTags;
            Set<String> activeTags = Scoring.parseTags(cand.activityTags);
            binding.cgCandTags.removeAllViews();
            for (String tag : Scoring.ACTIVITY_TAGS) {
                Chip chip = new Chip(requireContext(), null, com.google.android.material.R.attr.chipStyle);
                chip.setText(tag);
                chip.setCheckable(true);
                chip.setChecked(activeTags.contains(tag));
                chip.setOnClickListener(v -> viewModel.toggleTag(activeTags, tag));
                binding.cgCandTags.addView(chip);
            }
        }

        // 5-Step Crowd Meter (only re-inflate when crowd level actually changed)
        int crowdVal = cand.expectedCrowd != null ? cand.expectedCrowd : -1;
        if (crowdVal != lastCrowdSentinel) {
            lastCrowdSentinel = crowdVal;
            binding.tvCrowdLabel.setText("Perkiraan keramaian: " + Scoring.crowdLabel(cand.expectedCrowd));
            binding.llCrowdButtons.removeAllViews();
            int margin = Math.round(4 * getResources().getDisplayMetrics().density);
            for (int level = 1; level <= 5; level++) {
                final int lvl = level;
                boolean selected = cand.expectedCrowd != null && cand.expectedCrowd == lvl;
                MaterialButton btn = new MaterialButton(
                        requireContext(),
                        null,
                        selected ? com.google.android.material.R.attr.materialButtonStyle
                                : com.google.android.material.R.attr.materialButtonOutlinedStyle
                );
                btn.setText(Integer.toString(lvl));
                btn.setMinWidth(0);
                btn.setPadding(0, 0, 0, 0);
                if (selected) {
                    btn.setBackgroundTintList(ContextCompat.getColorStateList(requireContext(), R.color.e3_terracotta));
                    btn.setTextColor(ContextCompat.getColor(requireContext(), R.color.e3_white_ink));
                }
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                lp.setMargins(margin, 0, margin, 0);
                btn.setOnClickListener(v -> viewModel.setCrowd(selected ? null : lvl));
                binding.llCrowdButtons.addView(btn, lp);
            }
        }
    }

    @NonNull
    private List<MapHelper.MapPin> buildMapPins() {
        List<MapHelper.MapPin> pins = new ArrayList<>();
        if (latestHome != null) {
            pins.add(new MapHelper.MapPin("home", "Asal: " + latestHome.name, latestHome.lat, latestHome.lng, MapHelper.PinKind.HOME));
        }
        if (latestCandidate != null && latestCandidate.lat != null && latestCandidate.lng != null) {
            pins.add(new MapHelper.MapPin("dest", latestCandidate.name, latestCandidate.lat, latestCandidate.lng, MapHelper.PinKind.DESTINATION));
        }
        for (PlaceEntity p : latestPlaces) {
            if (p.lat != null && p.lng != null) {
                pins.add(new MapHelper.MapPin("p-" + p.id, p.name, p.lat, p.lng, MapHelper.PinKind.PLACE));
            }
        }
        return pins;
    }

    private void refreshEmbeddedMap() {
        if (binding == null) return;
        List<MapHelper.MapPin> pins = buildMapPins();
        if (latestCandidate == null || latestCandidate.lat == null || latestCandidate.lng == null) {
            binding.cardDetailMap.setVisibility(View.GONE);
            return;
        }
        binding.cardDetailMap.setVisibility(View.VISIBLE);
        String sig = pins.size() + "|" + latestRoute.size() + "|"
                + latestCandidate.lat + "," + latestCandidate.lng + "|"
                + (latestHome != null ? latestHome.lat + "," + latestHome.lng : "");
        if (mapView == null) {
            lastMapSig = sig;
            mapView = MapHelper.createTextureMapView(requireContext());
            binding.flDetailMapHost.removeAllViews();
            binding.flDetailMapHost.addView(mapView);
            mapView.onCreate(null);
            mapView.onStart();
            mapView.onResume();
            mapView.getMapAsync(map -> {
                mapLibreMap = map;
                MapHelper.renderMap(map, buildMapPins(), latestRoute, null);
            });
        } else if (mapLibreMap != null && !sig.equals(lastMapSig)) {
            lastMapSig = sig;
            MapHelper.updateMapData(mapLibreMap, pins, latestRoute);
        }
    }

    private void renderLiveWeather(@Nullable LiveWeatherBundle bundle) {
        if (bundle == null || bundle.current == null) {
            binding.llLiveWeatherHeader.setVisibility(View.GONE);
            binding.hsvHourly.setVisibility(View.GONE);
            return;
        }
        LiveWeatherBundle.LiveCurrentWeather cur = bundle.current;
        binding.llLiveWeatherHeader.setVisibility(View.VISIBLE);
        binding.tvWeatherEmpty.setVisibility(View.GONE);
        binding.ivLiveWeather.setImageResource(DateWeatherUi.weatherIconRes(cur.weatherCode, cur.isDay));
        binding.ivLiveWeather.setColorFilter(
                ContextCompat.getColor(requireContext(), DateWeatherUi.weatherTintRes(cur.weatherCode, cur.isDay))
        );
        binding.tvLiveTempCond.setText(Math.round(cur.tempC) + "°C · " + Scoring.weatherCodeLabel(cur.weatherCode));

        StringBuilder stats = new StringBuilder();
        if (cur.feelsLikeC != null) stats.append("Terasa ").append(Math.round(cur.feelsLikeC)).append("°C");
        if (cur.humidityPct != null) {
            if (stats.length() > 0) stats.append(" · ");
            stats.append("Lembap ").append(cur.humidityPct).append("%");
        }
        if (cur.windKmh != null) {
            if (stats.length() > 0) stats.append(" · ");
            stats.append("Angin ").append(Math.round(cur.windKmh)).append(" km/j");
        }
        binding.tvLiveStats.setText(stats.toString());

        if (!bundle.hourlyNext24h.isEmpty()) {
            binding.hsvHourly.setVisibility(View.VISIBLE);
            binding.llHourlyStrip.removeAllViews();
            LayoutInflater inflater = LayoutInflater.from(requireContext());
            for (LiveWeatherBundle.HourlyWeatherPoint pt : bundle.hourlyNext24h) {
                ItemHourlyWeatherBinding h = ItemHourlyWeatherBinding.inflate(inflater, binding.llHourlyStrip, false);
                h.tvHourTime.setText(Scoring.formatHourLabel(pt.isoTime));
                h.ivHourIcon.setImageResource(DateWeatherUi.weatherIconRes(pt.weatherCode, true));
                h.ivHourIcon.setColorFilter(ContextCompat.getColor(requireContext(), DateWeatherUi.weatherTintRes(pt.weatherCode, true)));
                h.tvHourTemp.setText(pt.tempC != null ? (Math.round(pt.tempC) + "°") : "—");
                h.tvHourRain.setText(pt.precipProb != null ? (pt.precipProb + "%") : "");
                binding.llHourlyStrip.addView(h.getRoot());
            }
        } else {
            binding.hsvHourly.setVisibility(View.GONE);
        }
    }

    private void renderDailyWeather(@Nullable List<WeatherSnapshotEntity> days) {
        binding.llDailyWeather.removeAllViews();
        if (days == null || days.isEmpty()) {
            if (binding.llLiveWeatherHeader.getVisibility() != View.VISIBLE) {
                binding.tvWeatherEmpty.setVisibility(View.VISIBLE);
            }
            return;
        }
        binding.tvWeatherEmpty.setVisibility(View.GONE);
        LayoutInflater inflater = LayoutInflater.from(requireContext());
        int startIdx = Math.max(0, days.size() - 7);
        for (int i = startIdx; i < days.size(); i++) {
            WeatherSnapshotEntity w = days.get(i);
            ItemDailyWeatherBinding row = ItemDailyWeatherBinding.inflate(inflater, binding.llDailyWeather, false);
            row.tvDayDate.setText(DateWeatherUi.shortWeatherDate(w.date));
            row.ivDayIcon.setImageResource(DateWeatherUi.weatherIconRes(w.weatherCode, true));
            row.ivDayIcon.setColorFilter(ContextCompat.getColor(requireContext(), DateWeatherUi.weatherTintRes(w.weatherCode, true)));
            row.tvDayCond.setText(Scoring.weatherCodeLabel(w.weatherCode));
            row.tvDayRain.setText(w.precipProb != null ? ("Hujan " + w.precipProb + "%") : "");
            String temps = (w.tempMin != null && w.tempMax != null)
                    ? (Math.round(w.tempMin) + "° / " + Math.round(w.tempMax) + "°")
                    : "—";
            row.tvDayTemps.setText(temps);
            binding.llDailyWeather.addView(row.getRoot());
        }
    }

    private void renderNearbyLandmarks(@Nullable List<NearbyLandmark> landmarks) {
        if (landmarks == null || landmarks.isEmpty()) {
            binding.llNearbySection.setVisibility(View.GONE);
            return;
        }
        binding.llNearbySection.setVisibility(View.VISIBLE);
        binding.llNearbyStrip.removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(requireContext());
        for (NearbyLandmark lm : landmarks) {
            ItemLandmarkCardBinding card = ItemLandmarkCardBinding.inflate(inflater, binding.llNearbyStrip, false);
            card.tvLandmarkTitle.setText(lm.title);
            card.tvLandmarkDesc.setText(lm.description != null ? lm.description : "Objek wisata sekitar");
            ImageHelper.loadRemoteImage(card.ivLandmarkPhoto, lm.thumbnailUrl);
            card.btnLandmarkAdd.setOnClickListener(v -> viewModel.addPlaceFromLandmark(lm));
            binding.llNearbyStrip.addView(card.getRoot());
        }
    }

    private void renderBudgetTotals() {
        long bSum = 0L;
        for (BudgetItemEntity b : latestBudgets) bSum += b.estCost * (long) b.qty;
        long pSum = 0L;
        for (PlaceEntity p : latestPlaces) pSum += p.estCost;
        long total = Scoring.candidateTotal(bSum, pSum);
        binding.tvBudgetTotal.setText(UiUtils.formatCostOrEmpty(total));

        if (latestGroup != null) {
            Long pp = Scoring.perPersonCost(total, latestGroup.peopleCount);
            String split = pp != null
                    ? "≈ " + Scoring.formatRupiah(pp) + "/orang (" + latestGroup.peopleCount + " orang) · Budget grup " + Scoring.formatRupiah(latestGroup.totalBudget)
                    : "Budget grup: " + Scoring.formatRupiah(latestGroup.totalBudget);
            binding.tvBudgetSplit.setText(split);
        }
    }

    private void renderBudgetList() {
        binding.tvBudgetEmpty.setVisibility(latestBudgets.isEmpty() ? View.VISIBLE : View.GONE);
        binding.llBudgetList.removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(requireContext());
        for (BudgetItemEntity item : latestBudgets) {
            ItemBudgetRowBinding row = ItemBudgetRowBinding.inflate(inflater, binding.llBudgetList, false);
            row.tvBudgetLabel.setText(item.label);
            row.tvBudgetSub.setText(item.qty + " × " + Scoring.formatRupiah(item.estCost));
            row.tvBudgetLineTotal.setText(Scoring.formatRupiah(item.estCost * (long) item.qty));
            row.btnBudgetEdit.setOnClickListener(v -> showBudgetDialog(item));
            row.btnBudgetDelete.setOnClickListener(v -> viewModel.deleteBudgetItem(item.id));
            binding.llBudgetList.addView(row.getRoot());
        }
    }

    private void renderPlacesList() {
        binding.tvPlacesEmpty.setVisibility(latestPlaces.isEmpty() ? View.VISIBLE : View.GONE);
        binding.llPlacesList.removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(requireContext());
        for (PlaceEntity p : latestPlaces) {
            ItemPlaceRowBinding row = ItemPlaceRowBinding.inflate(inflater, binding.llPlacesList, false);
            row.tvPlaceRowName.setText(p.name);
            StringBuilder meta = new StringBuilder();
            if (!p.category.trim().isEmpty()) meta.append(p.category).append(" · ");
            meta.append(Scoring.formatRupiah(p.estCost));
            row.tvPlaceRowMeta.setText(meta.toString());
            if (p.lat != null && p.lng != null) {
                row.btnPlaceRowNav.setVisibility(View.VISIBLE);
                row.btnPlaceRowNav.setOnClickListener(v -> MapHelper.openGoogleMapsPlace(requireContext(), p.lat, p.lng, p.name));
            }
            row.btnPlaceRowDelete.setOnClickListener(v -> viewModel.deletePlace(p.id));
            binding.llPlacesList.addView(row.getRoot());
        }
    }

    private void triggerPlaceSearch() {
        UiUtils.hideKeyboard(binding.etPlaceSearch);
        String q = binding.etPlaceSearch.getText() != null ? binding.etPlaceSearch.getText().toString() : "";
        Double lat = latestCandidate != null ? latestCandidate.lat : null;
        Double lng = latestCandidate != null ? latestCandidate.lng : null;
        viewModel.searchPlacesNearCandidate(q, lat, lng);
    }

    private void renderPlaceSearchResults(@NonNull List<PlaceSearchItem> results) {
        binding.llPlaceSearchResults.removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(requireContext());
        for (PlaceSearchItem item : results) {
            ItemPlaceSearchBinding row = ItemPlaceSearchBinding.inflate(inflater, binding.llPlaceSearchResults, false);
            row.tvPlaceName.setText(item.name);
            row.tvPlaceType.setText(item.typeLabel);
            String sub = item.subtitle();
            row.tvPlaceSub.setText(!sub.isEmpty() ? sub : (item.address != null ? item.address : ""));
            row.btnPlaceAdd.setOnClickListener(v -> {
                viewModel.addPlaceFromSearch(item, "", 0L);
                binding.etPlaceSearch.setText("");
            });
            binding.llPlaceSearchResults.addView(row.getRoot());
        }
    }

    private void showBudgetDialog(@Nullable BudgetItemEntity editItem) {
        LinearLayout form = new LinearLayout(requireContext());
        form.setOrientation(LinearLayout.VERTICAL);
        int pad = Math.round(20 * getResources().getDisplayMetrics().density);
        form.setPadding(pad, pad / 2, pad, 0);

        TextInputEditText etLabel = new TextInputEditText(requireContext());
        etLabel.setHint("Label (mis. Penginapan, Tol, Makan)");
        if (editItem != null) etLabel.setText(editItem.label);
        form.addView(etLabel);

        TextInputEditText etCost = new TextInputEditText(requireContext());
        etCost.setHint("Harga satuan (Rp)");
        etCost.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        if (editItem != null) etCost.setText(Long.toString(editItem.estCost));
        form.addView(etCost);

        TextInputEditText etQty = new TextInputEditText(requireContext());
        etQty.setHint("Jumlah (qty)");
        etQty.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        etQty.setText(editItem != null ? Integer.toString(editItem.qty) : "1");
        form.addView(etQty);

        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(editItem == null ? "Tambah item biaya" : "Ubah item biaya")
                .setView(form)
                .setNegativeButton("Batal", null)
                .setPositiveButton("Simpan", (d, w) -> viewModel.addOrUpdateBudgetItem(
                        editItem != null ? editItem.id : null,
                        etLabel.getText() != null ? etLabel.getText().toString() : "",
                        etCost.getText() != null ? etCost.getText().toString() : "",
                        etQty.getText() != null ? etQty.getText().toString() : "1"
                ))
                .show();
    }

    private void showManualPlaceDialog() {
        LinearLayout form = new LinearLayout(requireContext());
        form.setOrientation(LinearLayout.VERTICAL);
        int pad = Math.round(20 * getResources().getDisplayMetrics().density);
        form.setPadding(pad, pad / 2, pad, 0);

        TextInputEditText etName = new TextInputEditText(requireContext());
        etName.setHint("Nama tempat");
        form.addView(etName);

        TextInputEditText etCat = new TextInputEditText(requireContext());
        etCat.setHint("Kategori (mis. kuliner, alam, belanja)");
        form.addView(etCat);

        TextInputEditText etCost = new TextInputEditText(requireContext());
        etCost.setHint("Estimasi tiket/biaya (Rp, opsional)");
        etCost.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        form.addView(etCost);

        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Tambah tempat manual")
                .setView(form)
                .setNegativeButton("Batal", null)
                .setPositiveButton("Tambah", (d, w) -> viewModel.addPlaceManual(
                        etName.getText() != null ? etName.getText().toString() : "",
                        etCat.getText() != null ? etCat.getText().toString() : "",
                        etCost.getText() != null ? etCost.getText().toString() : "0"
                ))
                .show();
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
        lastTagsCsv = null;
        lastCrowdSentinel = Integer.MIN_VALUE;
        lastMapSig = null;
        super.onDestroyView();
        binding = null;
    }
}
