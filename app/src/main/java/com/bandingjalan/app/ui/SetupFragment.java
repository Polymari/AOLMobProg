package com.bandingjalan.app.ui;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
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
import com.bandingjalan.app.data.db.CandidateEntity;
import com.bandingjalan.app.data.db.HomeOriginEntity;
import com.bandingjalan.app.data.db.TripGroupEntity;
import com.bandingjalan.app.data.repository.PlaceSearchItem;
import com.bandingjalan.app.databinding.FragmentSetupBinding;
import com.bandingjalan.app.databinding.ItemCandidateRowBinding;
import com.bandingjalan.app.databinding.ItemPlaceSearchBinding;
import com.bandingjalan.app.domain.Scoring;
import com.google.android.material.chip.Chip;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public class SetupFragment extends Fragment {

    private static final String ARG_GROUP_ID = "group_id";

    @NonNull
    public static SetupFragment newInstance(@Nullable Long groupId) {
        SetupFragment f = new SetupFragment();
        if (groupId != null) {
            Bundle args = new Bundle();
            args.putLong(ARG_GROUP_ID, groupId);
            f.setArguments(args);
        }
        return f;
    }

    private FragmentSetupBinding binding;
    private SetupViewModel viewModel;
    @Nullable private Long currentGroupId;
    @Nullable private TripGroupEntity loadedGroup;
    private boolean groupPrefilled = false;
    private HomeOriginEntity currentHome;
    private final Set<String> selectedTags = new LinkedHashSet<>();

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState
    ) {
        binding = FragmentSetupBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        MainActivity act = (MainActivity) requireActivity();
        AppContainer c = act.getContainer();
        viewModel = new ViewModelProvider(
                this,
                new SimpleViewModelFactory<>(() -> new SetupViewModel(
                        c.tripGroupRepository, c.candidateRepository, c.homeRepository, c.executors
                ))
        ).get(SetupViewModel.class);

        if (getArguments() != null && getArguments().containsKey(ARG_GROUP_ID)) {
            currentGroupId = getArguments().getLong(ARG_GROUP_ID);
        }

        binding.btnBack.setOnClickListener(v -> act.goBack());
        binding.tvSetupToolbarTitle.setText(currentGroupId == null ? "Buat Trip Baru" : "Atur Trip");
        binding.btnSetupCollab.setOnClickListener(v -> {
            if (loadedGroup != null) {
                CollaborationDialogs.showTripCollabDialog(this, c, loadedGroup);
            }
        });

        setupTagChips();
        setupAddModeToggle();
        renderPresets();

        binding.btnSaveGroup.setOnClickListener(v -> saveGroup());
        binding.btnGoCompare.setOnClickListener(v -> {
            if (currentGroupId != null) {
                act.openCompare(currentGroupId);
            }
        });

        binding.btnCandSearch.setOnClickListener(v -> triggerPlaceSearch());
        binding.etCandSearch.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                triggerPlaceSearch();
                return true;
            }
            return false;
        });

        binding.btnCandMapPick.setOnClickListener(v -> {
            if (currentGroupId == null) return;
            double lat = currentHome != null ? currentHome.lat : -6.9175;
            double lng = currentHome != null ? currentHome.lng : 107.6191;
            MapHelper.showMapPickerDialog(requireContext(), "Pilih destinasi di peta", lat, lng,
                    (pickedLat, pickedLng) -> viewModel.addFromMapPin(currentGroupId, pickedLat, pickedLng));
        });

        binding.btnCandAddManual.setOnClickListener(v -> {
            if (currentGroupId == null) return;
            UiUtils.hideKeyboard(binding.etCandManual);
            String name = binding.etCandManual.getText() != null ? binding.etCandManual.getText().toString() : "";
            viewModel.addManual(currentGroupId, name);
            binding.etCandManual.setText("");
        });

        viewModel.observeHomeOrigin().observe(getViewLifecycleOwner(), h -> currentHome = h);
        viewModel.isBusy().observe(getViewLifecycleOwner(), busy ->
                binding.pbSetup.setVisibility(Boolean.TRUE.equals(busy) ? View.VISIBLE : View.GONE));
        viewModel.getSearchResults().observe(getViewLifecycleOwner(), this::renderSearchResults);
        viewModel.getMessage().observe(getViewLifecycleOwner(), msg -> {
            if (msg != null) {
                Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show();
                viewModel.clearMessage();
            }
        });

        if (currentGroupId != null) {
            attachGroupObservers(currentGroupId);
        }
    }

    private void attachGroupObservers(long groupId) {
        binding.llCandidatesSection.setVisibility(View.VISIBLE);
        binding.tvSetupToolbarTitle.setText("Atur Trip");
        viewModel.observeGroup(groupId).observe(getViewLifecycleOwner(), this::prefillGroup);
        viewModel.observeCandidates(groupId).observe(getViewLifecycleOwner(), this::renderCandidates);
    }

    private void prefillGroup(@Nullable TripGroupEntity group) {
        if (group == null) return;
        loadedGroup = group;
        binding.btnSetupCollab.setVisibility(View.VISIBLE);
        if (groupPrefilled) return;
        groupPrefilled = true;
        binding.etGroupName.setText(group.name);
        binding.etPeople.setText(Integer.toString(group.peopleCount));
        binding.etBudget.setText(Long.toString(group.totalBudget));
        selectedTags.clear();
        selectedTags.addAll(Scoring.parseTags(group.activityTags));
        setupTagChips();
    }

    private void saveGroup() {
        UiUtils.hideKeyboard(binding.etGroupName);
        String name = binding.etGroupName.getText() != null ? binding.etGroupName.getText().toString() : "";
        String people = binding.etPeople.getText() != null ? binding.etPeople.getText().toString() : "";
        String budget = binding.etBudget.getText() != null ? binding.etBudget.getText().toString() : "";
        viewModel.saveGroup(currentGroupId, name, people, budget, selectedTags, savedId -> {
            if (currentGroupId == null) {
                currentGroupId = savedId;
                attachGroupObservers(savedId);
            }
        });
    }

    private void setupTagChips() {
        binding.cgGroupTags.removeAllViews();
        for (String tag : Scoring.ACTIVITY_TAGS) {
            Chip chip = new Chip(requireContext(), null, com.google.android.material.R.attr.chipStyle);
            chip.setText(tag);
            chip.setCheckable(true);
            chip.setChecked(selectedTags.contains(tag));
            chip.setOnCheckedChangeListener((btn, checked) -> {
                if (checked) selectedTags.add(tag);
                else selectedTags.remove(tag);
            });
            binding.cgGroupTags.addView(chip);
        }
    }

    private void setupAddModeToggle() {
        binding.toggleAddMode.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (!isChecked) return;
            binding.llModeSearch.setVisibility(checkedId == R.id.btn_mode_search ? View.VISIBLE : View.GONE);
            binding.llModePreset.setVisibility(checkedId == R.id.btn_mode_preset ? View.VISIBLE : View.GONE);
            binding.llModeManual.setVisibility(checkedId == R.id.btn_mode_manual ? View.VISIBLE : View.GONE);
        });
    }

    private void triggerPlaceSearch() {
        UiUtils.hideKeyboard(binding.etCandSearch);
        String q = binding.etCandSearch.getText() != null ? binding.etCandSearch.getText().toString() : "";
        viewModel.searchPlaces(q);
    }

    private void renderCandidates(@Nullable List<CandidateEntity> list) {
        MainActivity act = (MainActivity) requireActivity();
        int count = list != null ? list.size() : 0;
        binding.tvCandidateCount.setText(count + " destinasi");
        binding.btnGoCompare.setText("Bandingkan (" + count + ")");
        binding.btnGoCompare.setEnabled(count >= 2);

        binding.llCandidateList.removeAllViews();
        if (list == null) return;
        LayoutInflater inflater = LayoutInflater.from(requireContext());
        for (CandidateEntity cand : list) {
            ItemCandidateRowBinding row = ItemCandidateRowBinding.inflate(inflater, binding.llCandidateList, false);
            row.tvCandName.setText(cand.name);
            StringBuilder meta = new StringBuilder();
            if (cand.admin1 != null && !cand.admin1.trim().isEmpty()) {
                meta.append(cand.admin1).append(" · ");
            }
            meta.append(Scoring.formatDistance(cand.distanceM))
                    .append(" · ")
                    .append(Scoring.formatDuration(cand.durationS));
            row.tvCandMeta.setText(meta.toString());
            row.getRoot().setOnClickListener(v -> {
                if (currentGroupId != null) {
                    act.openCandidateDetail(currentGroupId, cand.id);
                }
            });
            binding.llCandidateList.addView(row.getRoot());
        }
    }

    private void renderSearchResults(@NonNull List<PlaceSearchItem> results) {
        binding.llCandSearchResults.removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(requireContext());
        for (PlaceSearchItem item : results) {
            ItemPlaceSearchBinding row = ItemPlaceSearchBinding.inflate(inflater, binding.llCandSearchResults, false);
            row.tvPlaceName.setText(item.name);
            row.tvPlaceType.setText(item.typeLabel);
            String sub = item.subtitle();
            row.tvPlaceSub.setText(!sub.isEmpty() ? sub : (item.address != null ? item.address : ""));
            row.btnPlaceAdd.setOnClickListener(v -> {
                if (currentGroupId != null) {
                    viewModel.addFromSearchItem(currentGroupId, item);
                    binding.etCandSearch.setText("");
                }
            });
            binding.llCandSearchResults.addView(row.getRoot());
        }
    }

    private void renderPresets() {
        binding.llModePreset.removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(requireContext());
        for (PresetDestination preset : Presets.STARTER_PRESETS) {
            ItemPlaceSearchBinding row = ItemPlaceSearchBinding.inflate(inflater, binding.llModePreset, false);
            row.tvPlaceName.setText(preset.name);
            row.tvPlaceType.setText("Preset");
            row.tvPlaceSub.setText(preset.admin1 + " · " + String.join(" · ", preset.tags));
            row.btnPlaceAdd.setOnClickListener(v -> {
                if (currentGroupId != null) {
                    viewModel.addFromPreset(currentGroupId, preset);
                }
            });
            binding.llModePreset.addView(row.getRoot());
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
