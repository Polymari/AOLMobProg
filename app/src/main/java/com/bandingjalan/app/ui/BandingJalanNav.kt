package com.bandingjalan.app.ui

import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.bandingjalan.app.AppContainer
import com.bandingjalan.app.data.sync.SyncRunResult
import com.bandingjalan.app.ui.theme.BrandMotion

/**
 * App graph (FullApp spec §7): top-level tabs dashboard/explore/history/profile
 * with persistent bottom navigation, plus detail routes setup/{groupId},
 * candidate/{candidateId}, compare/{groupId}, itinerary/{groupId}.
 */
@Composable
fun BandingJalanNav(
    container: AppContainer,
    sessionEmail: String? = null,
    sessionUserId: String = "",
    onSignOut: () -> Unit = {},
) {
    val navController = rememberNavController()
    val syncEnabled = container.syncRunner != null && sessionUserId.isNotBlank()
    val slidePx = with(LocalDensity.current) { BrandMotion.NAV_SLIDE.roundToPx() }
    val spatialSpec = spring<IntOffset>(
        dampingRatio = BrandMotion.SPATIAL_DAMPING,
        stiffness = BrandMotion.SPATIAL_STIFFNESS,
    )
    val effectSpec = spring<Float>(
        dampingRatio = BrandMotion.EFFECT_DAMPING,
        stiffness = BrandMotion.EFFECT_STIFFNESS,
    )

    val topLevelRoutes = setOf(
        MainTab.Dashboard.route,
        MainTab.Explore.route,
        MainTab.History.route,
        MainTab.Profile.route,
    )

    val navigateTab: (MainTab) -> Unit = { tab ->
        navController.navigate(tab.route) {
            popUpTo("dashboard") { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    NavHost(
        navController = navController,
        startDestination = "dashboard",
        enterTransition = {
            if (initialState.destination.route in topLevelRoutes && targetState.destination.route in topLevelRoutes) {
                fadeIn(effectSpec)
            } else {
                fadeIn(effectSpec) + slideInHorizontally(spatialSpec) { slidePx }
            }
        },
        exitTransition = {
            if (initialState.destination.route in topLevelRoutes && targetState.destination.route in topLevelRoutes) {
                fadeOut(effectSpec)
            } else {
                fadeOut(effectSpec) + slideOutHorizontally(spatialSpec) { -slidePx }
            }
        },
        popEnterTransition = {
            if (initialState.destination.route in topLevelRoutes && targetState.destination.route in topLevelRoutes) {
                fadeIn(effectSpec)
            } else {
                fadeIn(effectSpec) + slideInHorizontally(spatialSpec) { -slidePx }
            }
        },
        popExitTransition = {
            if (initialState.destination.route in topLevelRoutes && targetState.destination.route in topLevelRoutes) {
                fadeOut(effectSpec)
            } else {
                fadeOut(effectSpec) + slideOutHorizontally(spatialSpec) { slidePx }
            }
        },
    ) {
        composable("dashboard") {
            DashboardScreen(
                container = container,
                email = sessionEmail,
                syncEnabled = syncEnabled,
                onOpenGroup = { groupId -> navController.navigate("setup/$groupId") },
                onCreateGroup = { navController.navigate("setup/new") },
                onSelectTab = navigateTab,
                onOpenItinerary = { groupId -> navController.navigate("itinerary/$groupId") },
            )
        }
        composable("explore") {
            ExploreScreen(
                container = container,
                onSelectTab = navigateTab,
                onCreateGroup = { navController.navigate("setup/new") },
            )
        }
        composable("history") {
            HistoryScreen(
                container = container,
                onSelectTab = navigateTab,
                onOpenItinerary = { groupId -> navController.navigate("itinerary/$groupId") },
            )
        }
        composable("profile") {
            ProfileScreen(
                container = container,
                email = sessionEmail,
                syncEnabled = syncEnabled,
                onSyncNow = {
                    container.syncRunner?.syncNow(sessionUserId)
                        ?: SyncRunResult(false, message = "Sinkronisasi belum aktif.")
                },
                onSignOut = onSignOut,
                onSelectTab = navigateTab,
            )
        }
        composable(
            route = "setup/{groupId}",
            arguments = listOf(navArgument("groupId") { type = NavType.StringType }),
        ) { entry ->
            val segment = entry.arguments?.getString("groupId").orEmpty()
            val groupId = segment.toLongOrNull()
            SetupScreen(
                container = container,
                groupId = groupId,
                onBack = { navController.popBackStack() },
                onGroupCreated = { newId ->
                    navController.navigate("setup/$newId") {
                        popUpTo("dashboard") { inclusive = false }
                        launchSingleTop = true
                    }
                },
                onOpenCandidate = { candidateId -> navController.navigate("candidate/$candidateId") },
                onOpenCompare = { id -> navController.navigate("compare/$id") },
                onDeleted = { navController.popBackStack() },
            )
        }
        composable(
            route = "candidate/{candidateId}",
            arguments = listOf(navArgument("candidateId") { type = NavType.LongType }),
        ) { entry ->
            val candidateId = entry.arguments?.getLong("candidateId") ?: 0L
            CandidateDetailScreen(
                container = container,
                candidateId = candidateId,
                onBack = { navController.popBackStack() },
            )
        }
        composable(
            route = "compare/{groupId}",
            arguments = listOf(navArgument("groupId") { type = NavType.LongType }),
        ) { entry ->
            val groupId = entry.arguments?.getLong("groupId") ?: 0L
            CompareScreen(
                container = container,
                groupId = groupId,
                onBack = { navController.popBackStack() },
                onOpenItinerary = { navController.navigate("itinerary/$groupId") },
            )
        }
        composable(
            route = "itinerary/{groupId}",
            arguments = listOf(navArgument("groupId") { type = NavType.LongType }),
        ) { entry ->
            val groupId = entry.arguments?.getLong("groupId") ?: 0L
            ItineraryScreen(
                container = container,
                groupId = groupId,
                onBack = { navController.popBackStack() },
            )
        }
    }
}
