package com.bandingjalan.app.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.bandingjalan.app.AppContainer
import com.bandingjalan.app.ui.theme.BrandMotion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Root switch (FullApp spec §6.1): splash while restoring, then auth graph
 * or app graph; the switch itself is a crossfade (§7.2). Successful auth
 * changes the session state, which pops the whole auth graph at once.
 */
@Composable
fun AppRoot(container: AppContainer) {
    val viewModel: AuthViewModel = viewModel(
        factory = SimpleViewModelFactory { AuthViewModel(container.authRepository) },
    )
    val state by viewModel.state.collectAsState()
    val graph = startGraphFor(state.session, state.restored)

    // FA-3 claim rule (spec §5.2): the first sign-in adopts legacy rows
    // (user_id='') created before the account existed. Runs off the UI
    // path; a no-op for blank/already-claimed users.
    val userId = state.session?.userId.orEmpty()
    LaunchedEffect(userId) {
        if (userId.isNotBlank()) {
            withContext(Dispatchers.IO) {
                container.syncClaimer.claimLegacyRows(userId)
                // FA-3 trigger (spec §5.3): sync right after sign-in/claim.
                // Failures stay pending inside the runner (dirty flags kept).
                container.syncRunner?.syncNow(userId)
            }
        }
    }

    AnimatedContent(
        targetState = graph,
        transitionSpec = {
            (fadeIn(tween(BrandMotion.NAV_DURATION_MS)) togetherWith
                fadeOut(tween(BrandMotion.NAV_DURATION_MS)))
        },
        label = "authAppSwitch",
    ) { target ->
        when (target) {
            StartGraph.Splash -> SplashScreen()
            StartGraph.Auth -> AuthNav(viewModel)
            StartGraph.App -> BandingJalanNav(
                container = container,
                sessionEmail = state.session?.email,
                sessionUserId = state.session?.userId.orEmpty(),
                onSignOut = { viewModel.signOut() },
            )
        }
    }
}

/** Auth graph (spec §7): onboarding · login · register. */
@Composable
private fun AuthNav(viewModel: AuthViewModel) {
    val navController = rememberNavController()
    val slidePx = with(LocalDensity.current) { BrandMotion.NAV_SLIDE.roundToPx() }
    // Round 6 (research note 04): same expressive spring character on the
    // auth graph as on the main graph.
    val spatialSpec = spring<IntOffset>(
        dampingRatio = BrandMotion.SPATIAL_DAMPING,
        stiffness = BrandMotion.SPATIAL_STIFFNESS,
    )
    val effectSpec = spring<Float>(
        dampingRatio = BrandMotion.EFFECT_DAMPING,
        stiffness = BrandMotion.EFFECT_STIFFNESS,
    )
    NavHost(
        navController = navController,
        startDestination = "onboarding",
        enterTransition = {
            fadeIn(effectSpec) + slideInHorizontally(spatialSpec) { slidePx }
        },
        exitTransition = {
            fadeOut(effectSpec) + slideOutHorizontally(spatialSpec) { -slidePx }
        },
        popEnterTransition = {
            fadeIn(effectSpec) + slideInHorizontally(spatialSpec) { -slidePx }
        },
        popExitTransition = {
            fadeOut(effectSpec) + slideOutHorizontally(spatialSpec) { slidePx }
        },
    ) {
        composable("onboarding") {
            OnboardingScreen(
                onLogin = { navController.navigate("login") },
                onRegister = { navController.navigate("register") },
            )
        }
        composable("login") {
            LoginScreen(
                viewModel = viewModel,
                onOpenRegister = { navController.navigate("register") },
            )
        }
        composable("register") {
            RegisterScreen(
                viewModel = viewModel,
                onOpenLogin = { navController.navigate("login") },
            )
        }
    }
}
