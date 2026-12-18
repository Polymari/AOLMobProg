package com.bandingjalan.app.ui;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.Context;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationManager;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.bandingjalan.app.AppContainer;
import com.bandingjalan.app.BuildConfig;
import com.bandingjalan.app.MainActivity;
import com.bandingjalan.app.data.auth.AuthSession;
import com.bandingjalan.app.data.db.HomeOriginEntity;
import com.bandingjalan.app.data.repository.PlaceSearchItem;
import com.bandingjalan.app.databinding.FragmentProfileBinding;
import com.bandingjalan.app.databinding.ItemPlaceSearchBinding;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.List;
import java.util.Locale;

public class ProfileFragment extends Fragment {

    private FragmentProfileBinding binding;
    private ProfileViewModel viewModel;
    private HomeOriginEntity currentOrigin;
    private boolean vehiclePrefilled = false;

    private final ActivityResultLauncher<String[]> locationPermLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), result -> {
                boolean granted = Boolean.TRUE.equals(result.get(Manifest.permission.ACCESS_FINE_LOCATION))
                        || Boolean.TRUE.equals(result.get(Manifest.permission.ACCESS_COARSE_LOCATION));
                if (granted) {
                    fetchGpsOrigin();
                } else {
                    Toast.makeText(requireContext(), "Izin lokasi ditolak. Kamu bisa cari manual atau pilih di Peta.", Toast.LENGTH_LONG).show();
                }
            });

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState
    ) {
        binding = FragmentProfileBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        MainActivity act = (MainActivity) requireActivity();
        AppContainer c = act.getContainer();
        viewModel = new ViewModelProvider(
                this,
                new SimpleViewModelFactory<>(() -> new ProfileViewModel(
                        c.homeRepository, c.candidateRepository, c.syncRunner, c.executors
                ))
        ).get(ProfileViewModel.class);

        AuthSession session = c.authRepository.getCurrentSession();
        binding.tvAccountEmail.setText(session != null ? session.email : "Mode lokal");
        binding.tvAppVersion.setText("BandingJalan v" + BuildConfig.VERSION_NAME + " (Java Edition)");

        binding.btnSyncNow.setOnClickListener(v -> viewModel.syncNow(c.currentUserId()));
        binding.btnSignOut.setOnClickListener(v -> new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Keluar dari akun?")
                .setMessage("Data lokal tetap aman di perangkat. Kamu bisa masuk lagi kapan saja.")
                .setNegativeButton("Batal", null)
                .setPositiveButton("Keluar", (d, w) -> act.getAuthViewModel().signOut())
                .show());

        binding.btnOriginSearch.setOnClickListener(v -> triggerOriginSearch());
        binding.etOriginSearch.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                triggerOriginSearch();
                return true;
            }
            return false;
        });

        binding.btnOriginGps.setOnClickListener(v -> requestOrFetchGps());
        binding.btnOriginMap.setOnClickListener(v -> {
            double lat = currentOrigin != null ? currentOrigin.lat : -6.2088;
            double lng = currentOrigin != null ? currentOrigin.lng : 106.8456;
            MapHelper.showMapPickerDialog(requireContext(), "Pilih kota asal di peta", lat, lng,
                    (pickedLat, pickedLng) -> viewModel.saveOriginFromCoords(pickedLat, pickedLng));
        });

        binding.btnSaveVehicle.setOnClickListener(v -> {
            UiUtils.hideKeyboard(binding.etFuelPrice);
            String kmpl = binding.etKmpl.getText() != null ? binding.etKmpl.getText().toString() : "";
            String price = binding.etFuelPrice.getText() != null ? binding.etFuelPrice.getText().toString() : "";
            viewModel.saveVehicle(kmpl, price);
        });

        viewModel.observeOrigin().observe(getViewLifecycleOwner(), origin -> {
            currentOrigin = origin;
            if (origin != null) {
                String label = origin.name + (origin.admin1 != null ? " · " + origin.admin1 : "");
                binding.tvCurrentOrigin.setText(label);
            } else {
                binding.tvCurrentOrigin.setText("Belum diatur");
            }
        });

        viewModel.observeVehicle().observe(getViewLifecycleOwner(), vehicle -> {
            if (vehicle != null && !vehiclePrefilled) {
                vehiclePrefilled = true;
                binding.etKmpl.setText(String.format(Locale.US, "%.1f", vehicle.consumptionKmpl));
                binding.etFuelPrice.setText(Long.toString(vehicle.fuelPricePerLiter));
            }
        });

        viewModel.getOriginResults().observe(getViewLifecycleOwner(), this::renderOriginResults);

        viewModel.isSyncing().observe(getViewLifecycleOwner(), syncing -> {
            boolean s = Boolean.TRUE.equals(syncing);
            binding.btnSyncNow.setEnabled(!s);
            binding.btnSyncNow.setText(s ? "Menyinkronkan..." : "Sinkronkan");
        });

        viewModel.getMessage().observe(getViewLifecycleOwner(), msg -> {
            if (msg != null) {
                Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show();
                viewModel.clearMessage();
            }
        });
    }

    private void triggerOriginSearch() {
        UiUtils.hideKeyboard(binding.etOriginSearch);
        String q = binding.etOriginSearch.getText() != null ? binding.etOriginSearch.getText().toString() : "";
        viewModel.searchOrigin(q);
    }

    private void renderOriginResults(@NonNull List<PlaceSearchItem> results) {
        binding.llOriginResults.removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(requireContext());
        for (PlaceSearchItem item : results) {
            ItemPlaceSearchBinding row = ItemPlaceSearchBinding.inflate(inflater, binding.llOriginResults, false);
            row.tvPlaceName.setText(item.name);
            row.tvPlaceType.setText(item.typeLabel);
            String sub = item.subtitle();
            row.tvPlaceSub.setText(!sub.isEmpty() ? sub : (item.address != null ? item.address : ""));
            row.btnPlaceAdd.setText("Pilih");
            row.btnPlaceAdd.setOnClickListener(v -> {
                UiUtils.hideKeyboard(binding.etOriginSearch);
                binding.etOriginSearch.setText("");
                viewModel.saveOrigin(item);
            });
            binding.llOriginResults.addView(row.getRoot());
        }
    }

    private void requestOrFetchGps() {
        boolean fine = ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
        boolean coarse = ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.ACCESS_COARSE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
        if (fine || coarse) {
            fetchGpsOrigin();
        } else {
            locationPermLauncher.launch(new String[]{
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
            });
        }
    }

    @SuppressLint("MissingPermission")
    private void fetchGpsOrigin() {
        LocationManager lm = (LocationManager) requireContext().getSystemService(Context.LOCATION_SERVICE);
        if (lm == null) {
            Toast.makeText(requireContext(), "Layanan lokasi tidak tersedia.", Toast.LENGTH_SHORT).show();
            return;
        }
        Location best = null;
        for (String provider : lm.getProviders(true)) {
            try {
                Location loc = lm.getLastKnownLocation(provider);
                if (loc != null && (best == null || loc.getAccuracy() < best.getAccuracy())) {
                    best = loc;
                }
            } catch (SecurityException ignored) {
            }
        }
        if (best != null) {
            viewModel.saveOriginFromCoords(best.getLatitude(), best.getLongitude());
        } else {
            Toast.makeText(requireContext(), "Lokasi GPS belum terkunci — coba pilih di Peta.", Toast.LENGTH_LONG).show();
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
