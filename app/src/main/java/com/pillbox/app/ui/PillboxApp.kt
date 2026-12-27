package com.pillbox.app.ui

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.pillbox.app.data.preferences.AppPreferences
import com.pillbox.app.domain.model.TextSizeSetting
import com.pillbox.app.domain.model.ThemeMode
import com.pillbox.app.ui.components.MainTab
import com.pillbox.app.ui.components.PillboxBottomBar
import com.pillbox.app.ui.screens.BackupScreen
import com.pillbox.app.ui.screens.FamilyProfilesScreen
import com.pillbox.app.ui.screens.HistoryScreen
import com.pillbox.app.ui.screens.InventoryScreen
import com.pillbox.app.ui.screens.MedicationEditorScreen
import com.pillbox.app.ui.screens.MedicineDetailScreen
import com.pillbox.app.ui.screens.MedicinesScreen
import com.pillbox.app.ui.screens.PrivacyScreen
import com.pillbox.app.ui.screens.ProfileLockScreen
import com.pillbox.app.ui.screens.ReminderHealthScreen
import com.pillbox.app.ui.screens.ReminderScreen
import com.pillbox.app.ui.screens.ReportPreviewScreen
import com.pillbox.app.ui.screens.ScheduleEditorScreen
import com.pillbox.app.ui.screens.SettingsScreen
import com.pillbox.app.ui.screens.SetupScreen
import com.pillbox.app.ui.screens.TodayScreen
import com.pillbox.app.ui.screens.WelcomeScreen
import com.pillbox.app.ui.theme.PillboxDesign
import com.pillbox.app.ui.theme.PillboxTheme
import com.pillbox.app.ui.viewmodel.AppViewModel
import com.pillbox.app.util.AppMessageDuration

/**
 * Single-activity navigation host for Pillbox.
 *
 * Top-level destinations (Today, Medicines, History, More/Settings) share the bottom navigation bar
 * exactly like the mock-up; pushed screens (Add/Edit, Medicine detail, Schedule, Inventory, Family,
 * Reminder, Report, Backup, Privacy, Reminder health) are full-screen without it. The optional
 * profile lock and the global snackbar/undo host live above the navigation graph.
 */
@Composable
fun PillboxApp(
    openReminderKey: String?,
    onConsumeOpenReminder: () -> Unit
) {
    val appViewModel: AppViewModel = hiltViewModel()
    val prefsNullable by appViewModel.preferences.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val lifecycleOwner = LocalLifecycleOwner.current
    val prefs = prefsNullable

    PillboxTheme(
        themeMode = prefs?.themeMode ?: ThemeMode.LIGHT,
        textSize = prefs?.textSize ?: TextSizeSetting.DEFAULT,
        simplifiedLayout = prefs?.simplifiedLayout == true
    ) {
        val colors = PillboxDesign.colors

        LaunchedEffect(Unit) {
            appViewModel.messages.collect { message ->
                val result = snackbarHostState.showSnackbar(
                    message = message.text,
                    actionLabel = message.actionLabel,
                    withDismissAction = false,
                    duration = if (message.duration == AppMessageDuration.LONG) SnackbarDuration.Long else SnackbarDuration.Short
                )
                if (result == SnackbarResult.ActionPerformed) {
                    message.onAction?.invoke()
                }
            }
        }

        DisposableEffect(lifecycleOwner) {
            val observer = LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME) {
                    appViewModel.onAppResumed()
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
        }

        if (prefs == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(colors.bg),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = colors.primary)
            }
        } else {
            PillboxRoot(
                prefs = prefs,
                appViewModel = appViewModel,
                snackbarHostState = snackbarHostState,
                openReminderKey = openReminderKey,
                onConsumeOpenReminder = onConsumeOpenReminder
            )
        }
    }
}

@Composable
private fun PillboxRoot(
    prefs: AppPreferences,
    appViewModel: AppViewModel,
    snackbarHostState: SnackbarHostState,
    openReminderKey: String?,
    onConsumeOpenReminder: () -> Unit
) {
    val colors = PillboxDesign.colors
    val navController = rememberNavController()
    val startDestination = remember { if (prefs.onboardingComplete) "today" else "welcome" }
    var wasOnboarded by remember { mutableStateOf(prefs.onboardingComplete) }
    val activeProfile by appViewModel.activeProfile.collectAsState()
    val unlockedIds by appViewModel.unlockedProfileIds.collectAsState()
    val profileReady = !prefs.onboardingComplete || activeProfile != null
    // Derived synchronously from the profile and session state so protected content is never
    // composed for even one frame before the PIN screen.
    val lockedNow = prefs.onboardingComplete && activeProfile?.let { profile ->
        profile.hasPin && profile.id !in unlockedIds
    } == true

    // When data is erased or demo is exited, onboardingComplete becomes false: return to Welcome.
    LaunchedEffect(prefs.onboardingComplete) {
        if (!prefs.onboardingComplete && wasOnboarded) {
            navController.navigate("welcome") {
                popUpTo(0) { inclusive = true }
                launchSingleTop = true
            }
        }
        wasOnboarded = prefs.onboardingComplete
    }

    // Notification taps (cold start or onNewIntent) open the dark reminder screen for that dose.
    // While a PIN-protected profile is locked, wait: the NavHost is composed after unlocking.
    LaunchedEffect(openReminderKey, prefs.onboardingComplete, lockedNow, profileReady) {
        val key = openReminderKey
        if (!key.isNullOrBlank() && prefs.onboardingComplete && !lockedNow && profileReady) {
            navController.navigate("reminder?key=${Uri.encode(key)}") { launchSingleTop = true }
            onConsumeOpenReminder()
        }
    }

    if (!profileReady) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.bg),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(color = colors.primary)
        }
        return
    }

    // A protected active profile never reveals medication content before its PIN is entered.
    if (lockedNow) {
        ProfileLockScreen(appViewModel = appViewModel)
        return
    }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val currentTab = when (currentRoute) {
        "today" -> MainTab.TODAY
        "medicines" -> MainTab.MEDICINES
        "history" -> MainTab.HISTORY
        "settings" -> MainTab.MORE
        else -> null
    }

    // The reference screens show the four-tab bar on Today only. The clearly-labelled demo
    // environment mirrors that (Medicines, History and Settings are full-screen with a back arrow
    // or system back); real data keeps the persistent primary navigation between all four tabs.
    val showFullBottomBar = currentTab != null && (!prefs.demoMode || currentTab == MainTab.TODAY)
    val reserveBottomInset = currentTab != null && !showFullBottomBar

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg)
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = colors.bg,
            // Screens apply their own status-bar padding and pushed screens apply navigation-bar
            // padding; only the shared bottom bar height should reach the NavHost as inner padding.
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = if (currentTab == null) Modifier.navigationBarsPadding() else Modifier
                )
            },
            bottomBar = {
                when {
                    showFullBottomBar && currentTab != null -> {
                        PillboxBottomBar(
                            currentTab = currentTab,
                            onSelect = { tab -> navController.navigateTopLevel(tab) }
                        )
                    }
                    reserveBottomInset -> {
                        // Keeps content and the Medicines FAB above the gesture bar while the
                        // bottom navigation itself stays hidden in the demo layout.
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .navigationBarsPadding()
                        )
                    }
                }
            }
        ) { innerPadding ->
            NavHost(
                navController = navController,
                startDestination = startDestination,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                composable("welcome") {
                    WelcomeScreen(onGetStarted = { navController.navigate("setup") })
                }
                composable("setup") {
                    SetupScreen(
                        onFinished = {
                            navController.navigate("today") {
                                popUpTo("welcome") { inclusive = true }
                                launchSingleTop = true
                            }
                        }
                    )
                }
                composable("today") {
                    TodayScreen(
                        appViewModel = appViewModel,
                        onOpenReminder = { key ->
                            navController.navigate("reminder?key=${Uri.encode(key)}")
                        },
                        onOpenFamily = { navController.navigate("family") },
                        onOpenInventory = { navController.navigate("inventory") },
                        onOpenReminderHealth = { navController.navigate("reminder_health") },
                        onOpenSettings = { navController.navigateTopLevel(MainTab.MORE) },
                        onOpenAddMedication = { navController.navigate("add_medication") }
                    )
                }
                composable("medicines") {
                    MedicinesScreen(
                        onOpenMedicine = { id -> navController.navigate("medicine/$id") },
                        onAddMedication = { navController.navigate("add_medication") },
                        onOpenFamily = { navController.navigate("family") },
                        onOpenInventory = { navController.navigate("inventory") },
                        onOpenSettings = { navController.navigateTopLevel(MainTab.MORE) }
                    )
                }
                composable("history") {
                    HistoryScreen(
                        onBack = { navController.navigateTopLevel(MainTab.TODAY) },
                        onOpenReport = { days -> navController.navigate("report/$days") }
                    )
                }
                composable("settings") {
                    SettingsScreen(
                        appViewModel = appViewModel,
                        onBack = { navController.navigateTopLevel(MainTab.TODAY) },
                        onOpenFamily = { navController.navigate("family") },
                        onOpenReminderHealth = { navController.navigate("reminder_health") },
                        onOpenPrivacy = { navController.navigate("privacy") },
                        onOpenBackup = { navController.navigate("backup") }
                    )
                }
                composable("family") {
                    FamilyProfilesScreen(onBack = { navController.popBackStack() })
                }
                composable("inventory") {
                    InventoryScreen(
                        onBack = { navController.popBackStack() },
                        onOpenMedicine = { id -> navController.navigate("medicine/$id") }
                    )
                }
                composable(
                    route = "reminder?key={key}",
                    arguments = listOf(
                        navArgument("key") {
                            type = NavType.StringType
                            defaultValue = ""
                        }
                    )
                ) {
                    ReminderScreen(
                        onDone = {
                            if (!navController.popBackStack()) {
                                navController.navigate("today") {
                                    popUpTo("today") { inclusive = true }
                                    launchSingleTop = true
                                }
                            }
                        }
                    )
                }
                composable(
                    route = "medicine/{medId}",
                    arguments = listOf(navArgument("medId") { type = NavType.LongType })
                ) {
                    MedicineDetailScreen(
                        onBack = { navController.popBackStack() },
                        onEdit = { id -> navController.navigate("add_medication?medId=$id") },
                        onEditSchedule = { id -> navController.navigate("schedule/$id") },
                        onOpenHistory = { navController.navigateTopLevel(MainTab.HISTORY) },
                        onOpenReminder = { key -> navController.navigate("reminder?key=${Uri.encode(key)}") }
                    )
                }
                composable(
                    route = "add_medication?medId={medId}",
                    arguments = listOf(
                        navArgument("medId") {
                            type = NavType.LongType
                            defaultValue = -1L
                        }
                    )
                ) {
                    MedicationEditorScreen(
                        onExit = { navController.popBackStack() },
                        onFinished = { medId, wasEdit ->
                            if (wasEdit) {
                                navController.popBackStack()
                            } else {
                                navController.popBackStack()
                                navController.navigate("medicine/$medId")
                            }
                        }
                    )
                }
                composable(
                    route = "schedule/{medId}",
                    arguments = listOf(navArgument("medId") { type = NavType.LongType })
                ) {
                    ScheduleEditorScreen(onBack = { navController.popBackStack() })
                }
                composable(
                    route = "report/{days}",
                    arguments = listOf(navArgument("days") { type = NavType.IntType })
                ) {
                    ReportPreviewScreen(onBack = { navController.popBackStack() })
                }
                composable("reminder_health") {
                    ReminderHealthScreen(onBack = { navController.popBackStack() })
                }
                composable("privacy") {
                    PrivacyScreen(
                        appViewModel = appViewModel,
                        onBack = { navController.popBackStack() },
                        onOpenBackup = { navController.navigate("backup") }
                    )
                }
                composable("backup") {
                    BackupScreen(onBack = { navController.popBackStack() })
                }
            }
        }
    }
}

private fun NavHostController.navigateTopLevel(tab: MainTab) {
    navigate(tab.route) {
        popUpTo("today") { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
