package com.bandingjalan.app.ui;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.bandingjalan.app.AppContainer;
import com.bandingjalan.app.MainActivity;
import com.bandingjalan.app.R;
import com.bandingjalan.app.data.PresetDestination;
import com.bandingjalan.app.data.Presets;
import com.bandingjalan.app.data.db.HomeOriginEntity;
import com.bandingjalan.app.data.db.TripGroupEntity;
import com.bandingjalan.app.data.repository.PlaceSearchItem;
import com.bandingjalan.app.databinding.FragmentExploreBinding;
import com.bandingjalan.app.databinding.ItemPlaceSearchBinding;
import com.bandingjalan.app.domain.Scoring;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;

import java.util.Collections;
import java.util.List;

public class ExploreFragment extends Fragment {

    private FragmentExploreBinding binding;
    private ExploreViewModel viewModel;
    private List<TripGroupEntity> currentGroups = Collections.emptyList();
    private HomeOriginEntity currentHome;
    @Nullable private String selectedTagFilter = null;

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState
    ) {
        binding = FragmentExploreBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        MainActivity act = (MainActivity) requireActivity();
        AppContainer c = act.getContainer();
        viewModel = new ViewModelProvider(
                this,
                new SimpleViewModelFactory<>(() -> new ExploreViewModel(
                        c.candidateRepository, c.tripGroupRepository, c.homeRepository, c.executors
                ))
        ).get(ExploreViewModel.class);

        setupCategoryChips();
        renderPresets();

        binding.btnExploreSearch.setOnClickListener(v -> triggerSearch());
        binding.etExploreSearch.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                triggerSearch();
                return true;
            }
            return false;
        });

        binding.btnExploreMapPick.setOnClickListener(v -> {
            double lat = currentHome != null ? currentHome.lat : -6.9175;
            double lng = currentHome != null ? currentHome.lng : 107.6191;
            MapHelper.showMapPickerDialog(requireContext(), "Pilih destinasi di peta", lat, lng, (pickedLat, pickedLng) ->
                    viewModel.reverseGeocodeAndSelect(pickedLat, pickedLng, this::pickGroupAndAddPlace));
        });

        viewModel.observeGroups().observe(getViewLifecycleOwner(), groups ->
                currentGroups = groups != null ? groups : Collections.emptyList());

        viewModel.observeHomeOrigin().observe(getViewLifecycleOwner(), home -> currentHome = home);

        viewModel.isSearching().observe(getViewLifecycleOwner(), loading ->
                binding.pbExplore.setVisibility(Boolean.TRUE.equals(loading) ? View.VISIBLE : View.GONE));

        viewModel.getSearchResults().observe(getViewLifecycleOwner(), this::renderSearchResults);

        viewModel.getFeedback().observe(getViewLifecycleOwner(), msg -> {
            if (msg != null) {
                Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show();
                viewModel.clearFeedback();
            }
        });
    }

    private void triggerSearch() {
        UiUtils.hideKeyboard(binding.etExploreSearch);
        String q = binding.etExploreSearch.getText() != null ? binding.etExploreSearch.getText().toString() : "";
        viewModel.search(q);
    }

    private void setupCategoryChips() {
        binding.cgExploreTags.removeAllViews();
        Chip allChip = createFilterChip("Semua", true);
        allChip.setOnClickListener(v -> {
            selectedTagFilter = null;
            renderPresets();
        });
        binding.cgExploreTags.addView(allChip);

        for (String tag : Scoring.ACTIVITY_TAGS) {
            Chip chip = createFilterChip(tag, false);
            chip.setOnClickListener(v -> {
                selectedTagFilter = tag;
                renderPresets();
            });
            binding.cgExploreTags.addView(chip);
        }
    }

    private Chip createFilterChip(@NonNull String label, boolean checked) {
        Chip chip = new Chip(requireContext(), null, com.google.android.material.R.attr.chipStyle);
        chip.setText(label);
        chip.setCheckable(true);
        chip.setChecked(checked);
        return chip;
    }

    private void renderSearchResults(@NonNull List<PlaceSearchItem> results) {
        binding.llSearchResultsSection.setVisibility(results.isEmpty() ? View.GONE : View.VISIBLE);
        binding.llSearchResults.removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(requireContext());
        for (PlaceSearchItem item : results) {
            ItemPlaceSearchBinding row = ItemPlaceSearchBinding.inflate(inflater, binding.llSearchResults, false);
            row.tvPlaceName.setText(item.name);
            row.tvPlaceType.setText(item.typeLabel);
            String sub = item.subtitle();
            row.tvPlaceSub.setText(!sub.isEmpty() ? sub : (item.address != null ? item.address : "OpenStreetMap"));
            row.btnPlaceAdd.setOnClickListener(v -> pickGroupAndAddPlace(item));
            binding.llSearchResults.addView(row.getRoot());
        }
    }

    private void renderPresets() {
        binding.llPresetsList.removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(requireContext());
        for (PresetDestination preset : Presets.STARTER_PRESETS) {
            if (selectedTagFilter != null && !preset.tags.contains(selectedTagFilter)) continue;
            ItemPlaceSearchBinding row = ItemPlaceSearchBinding.inflate(inflater, binding.llPresetsList, false);
            row.tvPlaceName.setText(preset.name);
            row.tvPlaceType.setText("Preset");
            row.tvPlaceSub.setText(preset.admin1 + " · " + String.join(" · ", preset.tags));
            row.btnPlaceAdd.setOnClickListener(v -> pickGroupAndAddPreset(preset));
            binding.llPresetsList.addView(row.getRoot());
        }
    }

    private void pickGroupAndAddPlace(@NonNull PlaceSearchItem item) {
        showTripPickerSheet(item.name, groupId ->
                viewModel.addSearchItemToGroup(groupId, item, null));
    }

    private void pickGroupAndAddPreset(@NonNull PresetDestination preset) {
        showTripPickerSheet(preset.name, groupId ->
                viewModel.addPresetToGroup(groupId, preset, null));
    }

    private void showTripPickerSheet(@NonNull String destinationName, @NonNull java.util.function.LongConsumer onGroupPicked) {
        MainActivity act = (MainActivity) requireActivity();
        BottomSheetDialog sheet = new BottomSheetDialog(requireContext());
        LinearLayout box = new LinearLayout(requireContext());
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = Math.round(20 * getResources().getDisplayMetrics().density);
        box.setPadding(pad, pad, pad, pad);

        TextView title = new TextView(requireContext());
        title.setText("Tambahkan \"" + destinationName + "\" ke trip:");
        title.setTextAppearance(R.style.TextAppearance_BandingJalan_Title);
        box.addView(title);

        if (currentGroups.isEmpty()) {
            TextView empty = new TextView(requireContext());
            empty.setText("Kamu belum punya trip aktif. Buat trip baru terlebih dulu.");
            empty.setTextAppearance(R.style.TextAppearance_BandingJalan_Muted);
            empty.setPadding(0, pad / 2, 0, pad);
            box.addView(empty);

            MaterialButton createBtn = new MaterialButton(requireContext());
            createBtn.setText("Buat trip baru");
            createBtn.setOnClickListener(v -> {
                sheet.dismiss();
                act.openSetup(null);
            });
            box.addView(createBtn);
        } else {
            for (TripGroupEntity g : currentGroups) {
                MaterialButton btn = new MaterialButton(requireContext(), null, com.google.android.material.R.attr.materialButtonOutlinedStyle);
                btn.setText(g.name + " (" + g.peopleCount + " orang · " + Scoring.formatRupiah(g.totalBudget) + ")");
                btn.setAllCaps(false);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                lp.topMargin = pad / 2;
                btn.setOnClickListener(v -> {
                    sheet.dismiss();
                    onGroupPicked.accept(g.id);
                });
                box.addView(btn, lp);
            }
        }

        sheet.setContentView(box);
        sheet.show();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
