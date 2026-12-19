package com.bandingjalan.app;

import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.lifecycle.ViewModelProvider;

import com.bandingjalan.app.data.auth.AuthSession;
import com.bandingjalan.app.databinding.ActivityMainBinding;
import com.bandingjalan.app.ui.AppNavigator;
import com.bandingjalan.app.ui.AuthViewModel;
import com.bandingjalan.app.ui.CandidateDetailFragment;
import com.bandingjalan.app.ui.CompareFragment;
import com.bandingjalan.app.ui.DashboardFragment;
import com.bandingjalan.app.ui.ExploreFragment;
import com.bandingjalan.app.ui.HistoryFragment;
import com.bandingjalan.app.ui.ItineraryFragment;
import com.bandingjalan.app.ui.LoginFragment;
import com.bandingjalan.app.ui.OnboardingFragment;
import com.bandingjalan.app.ui.ProfileFragment;
import com.bandingjalan.app.ui.RegisterFragment;
import com.bandingjalan.app.ui.SetupFragment;
import com.bandingjalan.app.ui.SimpleViewModelFactory;
import com.bandingjalan.app.ui.SplashFragment;

public class MainActivity extends AppCompatActivity implements AppNavigator {

    private static final String PREFS_ONBOARDING = "onboarding_prefs";
    private static final String KEY_ONBOARDING_DONE = "onboarding_done";

    private ActivityMainBinding binding;
    private AppContainer container;
    private AuthViewModel authViewModel;
    private boolean initializedRoute = false;
    private String lastSyncedUserId = null;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        // Safe status/nav bar padding on Android 15 (API 35) edge-to-edge
        ViewCompat.setOnApplyWindowInsetsListener(binding.mainRoot, (v, insets) -> {
            Insets sys = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(sys.left, sys.top, sys.right, sys.bottom);
            return insets;
        });

        container = ((BandingJalanApplication) getApplication()).getContainer();
        authViewModel = new ViewModelProvider(
                this,
                new SimpleViewModelFactory<>(() -> new AuthViewModel(
                        container.authRepository,
                        container.executors,
                        container.isDemoConfigured(),
                        container.isGoogleConfigured()
                ))
        ).get(AuthViewModel.class);

        binding.bottomNav.setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            showTabFragment(id);
            return true;
        });

        getSupportFragmentManager().registerFragmentLifecycleCallbacks(
                new FragmentManager.FragmentLifecycleCallbacks() {
                    @Override
                    public void onFragmentResumed(@NonNull FragmentManager fm, @NonNull Fragment f) {
                        if (f.getId() == R.id.fragment_container) {
                            updateBottomNavVisibility();
                        }
                    }
                },
                false
        );

        if (savedInstanceState == null) {
            getSupportFragmentManager().beginTransaction()
                    .replace(R.id.fragment_container, new SplashFragment())
                    .commit();
            authViewModel.restore();
        } else {
            initializedRoute = true;
            updateBottomNavVisibility();
        }

        authViewModel.getState().observe(this, state -> {
            if (state.restoring) return;

            AuthSession session = state.session;
            if (session != null) {
                onAuthenticated(session);
                if (!initializedRoute || isAuthScreenVisible()) {
                    initializedRoute = true;
                    openMainApp();
                }
            } else {
                lastSyncedUserId = null;
                if (!initializedRoute) {
                    initializedRoute = true;
                    SharedPreferences prefs = getSharedPreferences(PREFS_ONBOARDING, MODE_PRIVATE);
                    if (prefs.getBoolean(KEY_ONBOARDING_DONE, false)) {
                        openLogin();
                    } else {
                        openOnboarding();
                    }
                } else if (!isAuthScreenVisible()) {
                    openLogin();
                }
            }
        });
    }

    private void onAuthenticated(@NonNull AuthSession session) {
        if (session.userId.equals(lastSyncedUserId)) return;
        lastSyncedUserId = session.userId;
        container.executors.networkIo().execute(() -> {
            container.syncClaimer.claimLegacyRows(session.userId);
            if (container.syncRunner != null) {
                container.syncRunner.syncNow(session.userId);
            }
        });
    }

    private boolean isAuthScreenVisible() {
        Fragment current = getSupportFragmentManager().findFragmentById(R.id.fragment_container);
        return current instanceof SplashFragment
                || current instanceof OnboardingFragment
                || current instanceof LoginFragment
                || current instanceof RegisterFragment;
    }

    private void showTabFragment(int menuItemId) {
        Fragment target;
        if (menuItemId == R.id.nav_explore) {
            target = new ExploreFragment();
        } else if (menuItemId == R.id.nav_history) {
            target = new HistoryFragment();
        } else if (menuItemId == R.id.nav_profile) {
            target = new ProfileFragment();
        } else {
            target = new DashboardFragment();
        }
        getSupportFragmentManager().popBackStack(null, FragmentManager.POP_BACK_STACK_INCLUSIVE);
        getSupportFragmentManager().beginTransaction()
                .replace(R.id.fragment_container, target)
                .commit();
        setBottomNavVisible(true);
    }

    private void pushDetailFragment(@NonNull Fragment fragment) {
        getSupportFragmentManager().beginTransaction()
                .replace(R.id.fragment_container, fragment)
                .addToBackStack(null)
                .commit();
        setBottomNavVisible(false);
    }

    private void setBottomNavVisible(boolean visible) {
        int vis = visible ? View.VISIBLE : View.GONE;
        binding.bottomNav.setVisibility(vis);
        binding.bottomNavDivider.setVisibility(vis);
    }

    private void updateBottomNavVisibility() {
        Fragment current = getSupportFragmentManager().findFragmentById(R.id.fragment_container);
        boolean isTab = current instanceof DashboardFragment
                || current instanceof ExploreFragment
                || current instanceof HistoryFragment
                || current instanceof ProfileFragment;
        setBottomNavVisible(isTab);
    }

    public void markOnboardingSeen() {
        getSharedPreferences(PREFS_ONBOARDING, MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_ONBOARDING_DONE, true)
                .apply();
    }

    @NonNull
    public AppContainer getContainer() {
        return container;
    }

    @NonNull
    public AuthViewModel getAuthViewModel() {
        return authViewModel;
    }

    // ---------- AppNavigator ----------

    @Override
    public void openOnboarding() {
        getSupportFragmentManager().popBackStack(null, FragmentManager.POP_BACK_STACK_INCLUSIVE);
        getSupportFragmentManager().beginTransaction()
                .replace(R.id.fragment_container, new OnboardingFragment())
                .commit();
        setBottomNavVisible(false);
    }

    @Override
    public void openLogin() {
        getSupportFragmentManager().popBackStack(null, FragmentManager.POP_BACK_STACK_INCLUSIVE);
        getSupportFragmentManager().beginTransaction()
                .replace(R.id.fragment_container, new LoginFragment())
                .commit();
        setBottomNavVisible(false);
    }

    @Override
    public void openRegister() {
        getSupportFragmentManager().beginTransaction()
                .replace(R.id.fragment_container, new RegisterFragment())
                .addToBackStack("register")
                .commit();
        setBottomNavVisible(false);
    }

    @Override
    public void openMainApp() {
        binding.bottomNav.setSelectedItemId(R.id.nav_dashboard);
        showTabFragment(R.id.nav_dashboard);
    }

    @Override
    public void openTab(int menuItemId) {
        binding.bottomNav.setSelectedItemId(menuItemId);
    }

    @Override
    public void openSetup(@Nullable Long groupId) {
        pushDetailFragment(SetupFragment.newInstance(groupId));
    }

    @Override
    public void openCandidateDetail(long groupId, long candidateId) {
        pushDetailFragment(CandidateDetailFragment.newInstance(groupId, candidateId));
    }

    @Override
    public void openCompare(long groupId) {
        pushDetailFragment(CompareFragment.newInstance(groupId));
    }

    @Override
    public void openItinerary(long groupId) {
        pushDetailFragment(ItineraryFragment.newInstance(groupId));
    }

    @Override
    public void goBack() {
        getOnBackPressedDispatcher().onBackPressed();
    }
}
