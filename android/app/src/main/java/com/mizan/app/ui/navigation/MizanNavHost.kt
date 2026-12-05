package com.mizan.app.ui.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.mizan.app.data.local.ImportCoordinator
import com.mizan.app.data.remote.AppUpdateChecker
import com.mizan.app.data.repository.MizanRepository
import com.mizan.app.ui.components.AppUpdateDialog
import com.mizan.app.ui.components.GeminiImportPreviewSheet
import com.mizan.app.ui.screens.addmeal.AddMealViewModel
import com.mizan.app.ui.screens.dashboard.DashboardScreen
import com.mizan.app.ui.screens.dashboard.DashboardViewModel
import com.mizan.app.ui.screens.history.MicroHistoryScreen
import com.mizan.app.ui.screens.history.MicroHistoryViewModel
import com.mizan.app.ui.screens.onboarding.ProfileScreen
import com.mizan.app.ui.screens.onboarding.ProfileViewModel
import kotlinx.coroutines.launch
import java.time.LocalDate

object MizanRoutes {
    const val ONBOARDING = "onboarding"
    const val DASHBOARD = "dashboard"
    const val PROFILE = "profile"
    const val HISTORY = "history/{date}"

    fun historyRoute(date: LocalDate): String = "history/$date"
}

@Composable
fun MizanNavHost(
    repository: MizanRepository,
    importCoordinator: ImportCoordinator,
    appUpdateChecker: AppUpdateChecker,
) {
    var startDestination by remember { mutableStateOf<String?>(null) }
    val pendingBatch by importCoordinator.pendingBatch.collectAsStateWithLifecycle()
    val isImporting by importCoordinator.isImporting.collectAsStateWithLifecycle()
    val importCompletedEvent by importCoordinator.importCompletedEvent.collectAsStateWithLifecycle()
    val updateUiState by appUpdateChecker.uiState.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        val profile = runCatching { repository.getProfile() }.getOrNull()
        startDestination = if (profile?.isOnboarded == true) {
            MizanRoutes.DASHBOARD
        } else {
            MizanRoutes.ONBOARDING
        }
        // Silently check GitHub Releases once on startup for newer versions
        appUpdateChecker.checkForUpdates(silent = true)
    }

    val resolvedStart = startDestination
    if (resolvedStart == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
        }
        return
    }

    val navController = rememberNavController()

    NavHost(
        navController = navController,
        startDestination = resolvedStart,
    ) {
        composable(MizanRoutes.ONBOARDING) {
            val vm: ProfileViewModel = viewModel(factory = ProfileViewModel.Factory(repository))
            ProfileScreen(
                viewModel = vm,
                importCoordinator = importCoordinator,
                appUpdateChecker = appUpdateChecker,
                isOnboarding = true,
                onCompleted = {
                    navController.navigate(MizanRoutes.DASHBOARD) {
                        popUpTo(MizanRoutes.ONBOARDING) { inclusive = true }
                    }
                },
            )
        }

        composable(MizanRoutes.DASHBOARD) { backStackEntry ->
            val dashboardVm: DashboardViewModel = viewModel(
                viewModelStoreOwner = backStackEntry,
                factory = DashboardViewModel.Factory(repository),
            )
            val addMealVm: AddMealViewModel = viewModel(
                viewModelStoreOwner = backStackEntry,
                factory = AddMealViewModel.Factory(repository),
            )

            // Refresh dashboard reactively when returning from profile update
            val profileUpdated by backStackEntry.savedStateHandle
                .getStateFlow("profile_updated", false)
                .collectAsState()
            LaunchedEffect(profileUpdated) {
                if (profileUpdated) {
                    backStackEntry.savedStateHandle["profile_updated"] = false
                    dashboardVm.refresh()
                }
            }

            // Refresh & jump to imported date when a Gemini import batch is confirmed
            LaunchedEffect(importCompletedEvent) {
                importCompletedEvent?.let { evt ->
                    dashboardVm.selectDate(evt.logDate)
                    dashboardVm.refresh()
                    dashboardVm.showMessage(evt.messageTr)
                    importCoordinator.consumeImportCompletedEvent()
                }
            }

            DashboardScreen(
                viewModel = dashboardVm,
                addMealViewModel = addMealVm,
                importCoordinator = importCoordinator,
                onOpenProfile = { navController.navigate(MizanRoutes.PROFILE) },
                onOpenHistory = { date -> navController.navigate(MizanRoutes.historyRoute(date)) },
            )
        }

        composable(MizanRoutes.PROFILE) {
            val vm: ProfileViewModel = viewModel(factory = ProfileViewModel.Factory(repository))
            ProfileScreen(
                viewModel = vm,
                importCoordinator = importCoordinator,
                appUpdateChecker = appUpdateChecker,
                isOnboarding = false,
                onCompleted = {
                    navController.previousBackStackEntry
                        ?.savedStateHandle
                        ?.set("profile_updated", true)
                    navController.popBackStack()
                },
                onBack = { navController.popBackStack() },
            )
        }

        composable(
            route = MizanRoutes.HISTORY,
            arguments = listOf(navArgument("date") { type = NavType.StringType }),
        ) { backStackEntry ->
            val dateArg = backStackEntry.arguments?.getString("date")
            val parsedDate = runCatching { LocalDate.parse(dateArg) }.getOrElse { LocalDate.now() }
            val vm: MicroHistoryViewModel = viewModel(
                viewModelStoreOwner = backStackEntry,
                factory = MicroHistoryViewModel.Factory(repository, parsedDate),
            )
            MicroHistoryScreen(
                viewModel = vm,
                onBack = { navController.popBackStack() },
            )
        }
    }

    // Global preview-and-confirm modal for any Gemini import (watched folder, share, file, clipboard)
    pendingBatch?.let { batch ->
        GeminiImportPreviewSheet(
            batch = batch,
            isImporting = isImporting,
            onToggleMeal = importCoordinator::toggleMealSelection,
            onDismiss = importCoordinator::dismissPendingBatch,
            onConfirm = {
                scope.launch {
                    importCoordinator.confirmImport(repository)
                }
            },
        )
    }

    // Global GitHub Releases in-app OTA update dialog
    AppUpdateDialog(
        state = updateUiState,
        currentVersion = appUpdateChecker.currentVersionName,
        onStartDownload = { release ->
            scope.launch {
                appUpdateChecker.downloadAndInstall(release)
            }
        },
        onInstallNow = { apkFile ->
            appUpdateChecker.launchApkInstaller(apkFile)
        },
        onOpenPermissionSettings = appUpdateChecker::openInstallPermissionSettings,
        onDismiss = appUpdateChecker::dismissDialog,
    )
}
