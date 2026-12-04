package com.livesklad.callerid.presentation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.livesklad.callerid.CallerIdApplication
import com.livesklad.callerid.presentation.screens.api.ApiSettingsScreen
import com.livesklad.callerid.presentation.screens.callsetup.CallSetupScreen
import com.livesklad.callerid.presentation.screens.history.HistoryScreen
import com.livesklad.callerid.presentation.screens.history.HistoryDetailsScreen
import com.livesklad.callerid.presentation.screens.main.MainScreen
import com.livesklad.callerid.presentation.screens.onboarding.OnboardingGate
import com.livesklad.callerid.presentation.screens.onboarding.OnboardingScreen
import com.livesklad.callerid.presentation.screens.preview.CardPreviewScreen
import com.livesklad.callerid.presentation.screens.settings.AboutScreen
import com.livesklad.callerid.presentation.screens.settings.CardSettingsScreen
import com.livesklad.callerid.presentation.screens.settings.PrivacyStorageScreen
import com.livesklad.callerid.presentation.screens.settings.SettingsScreen
import com.livesklad.callerid.presentation.screens.test.TestLookupScreen

private object Routes {
    const val MAIN = "main"
    const val ONBOARDING = "onboarding"
    const val SETTINGS = "settings"
    const val LIVE_SKLAD = "live_sklad"
    const val TEST_LOOKUP = "test_lookup"
    const val PERMISSIONS = "permissions"
    const val HISTORY = "history"
    const val HISTORY_DETAILS = "history_details/{entryId}"
    const val CARD_SETTINGS = "card_settings"
    const val PRIVACY_STORAGE = "privacy_storage"
    const val ABOUT = "about"
    const val PREVIEW = "preview"
}

@Composable
fun CallerIdApp() {
    val context = LocalContext.current
    val container = (context.applicationContext as CallerIdApplication).container

    val startDestination = remember {
        val setupStatus = container.callSetupChecker.getStatus()
        val shouldShow = OnboardingGate.shouldShow(
            hasCredentials = container.credentialsStore.load() != null,
            setupStatus = setupStatus,
            alreadyPrompted = container.settingsStore.wasOnboardingPrompted()
        )
        if (shouldShow) {
            container.settingsStore.markOnboardingPrompted()
            Routes.ONBOARDING
        } else {
            Routes.MAIN
        }
    }
    val navController = rememberNavController()

    val openOnboarding = {
        container.settingsStore.markOnboardingPrompted()
        navController.navigate(Routes.ONBOARDING) {
            launchSingleTop = true
        }
    }
    val finishOnboarding = {
        navController.navigate(Routes.MAIN) {
            popUpTo(navController.graph.startDestinationId) {
                inclusive = true
            }
            launchSingleTop = true
        }
    }

    NavHost(
        navController = navController,
        startDestination = startDestination
    ) {
        composable(Routes.MAIN) {
            MainScreen(
                onOpenTest = { navController.navigate(Routes.TEST_LOOKUP) },
                onOpenSetup = openOnboarding,
                onOpenHistory = { navController.navigate(Routes.HISTORY) },
                onOpenSettings = { navController.navigate(Routes.SETTINGS) }
            )
        }
        composable(Routes.ONBOARDING) {
            OnboardingScreen(
                onFinish = finishOnboarding,
                onSkip = finishOnboarding
            )
        }
        composable(Routes.SETTINGS) {
            SettingsScreen(
                onBack = { navController.popBackStack() },
                onOpenLiveSklad = { navController.navigate(Routes.LIVE_SKLAD) },
                onOpenPermissions = { navController.navigate(Routes.PERMISSIONS) },
                onOpenCard = { navController.navigate(Routes.CARD_SETTINGS) },
                onOpenPrivacyStorage = { navController.navigate(Routes.PRIVACY_STORAGE) },
                onOpenAbout = { navController.navigate(Routes.ABOUT) }
            )
        }
        composable(Routes.LIVE_SKLAD) {
            ApiSettingsScreen(
                onBack = { navController.popBackStack() }
            )
        }
        composable(Routes.TEST_LOOKUP) {
            TestLookupScreen(
                onBack = { navController.popBackStack() }
            )
        }
        composable(Routes.PERMISSIONS) {
            CallSetupScreen(
                onBack = { navController.popBackStack() }
            )
        }
        composable(Routes.HISTORY) {
            HistoryScreen(
                onBack = { navController.popBackStack() },
                onOpenEntry = { entryId ->
                    navController.navigate("history_details/$entryId")
                }
            )
        }
        composable(
            route = Routes.HISTORY_DETAILS,
            arguments = listOf(
                navArgument("entryId") { type = NavType.LongType }
            )
        ) {
            HistoryDetailsScreen(
                onBack = { navController.popBackStack() }
            )
        }
        composable(Routes.CARD_SETTINGS) {
            CardSettingsScreen(
                onBack = { navController.popBackStack() },
                onOpenPreview = { navController.navigate(Routes.PREVIEW) }
            )
        }
        composable(Routes.PRIVACY_STORAGE) {
            PrivacyStorageScreen(
                onBack = { navController.popBackStack() }
            )
        }
        composable(Routes.ABOUT) {
            AboutScreen(
                onBack = { navController.popBackStack() }
            )
        }
        composable(Routes.PREVIEW) {
            CardPreviewScreen(
                onBack = { navController.popBackStack() }
            )
        }
    }
}
