package com.arise.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.arise.app.notifications.DynamicIconManager
import com.arise.app.notifications.NotificationHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import com.arise.app.ui.ApexViewModel
import com.arise.app.ui.components.Arise3DExerciseCatalog
import com.arise.app.ui.screens.*
import com.arise.app.ui.theme.ApexColors
import com.arise.app.ui.theme.AriseTheme

private enum class ApexTab(val label: String, val icon: ImageVector) {
    TODAY("Today", Icons.Default.WbSunny),
    CHARACTER("Character", Icons.Default.Shield),
    TOOLS("Tools", Icons.Default.GridView),
    COACH("Coach", Icons.Default.Psychology),
    PROFILE("Profile", Icons.Default.Person)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            AriseTheme {
                ApexRootApp()
            }
        }
    }

    override fun onStop() {
        super.onStop()
        val appCtx = applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            runCatching { DynamicIconManager.syncIconForCurrentMood(appCtx) }
        }
    }
}

@Composable
fun ApexRootApp(vm: ApexViewModel = viewModel()) {
    val context = LocalContext.current
    var selectedTab by remember { mutableStateOf(ApexTab.TODAY) }
    var activeToolKey by remember { mutableStateOf("hub") }
    val levelUpBanner by vm.levelUpBanner.collectAsState()
    val streakLitBanner by vm.streakLitBanner.collectAsState()
    val statusToast by vm.statusToast.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    // Request Android 13+ POST_NOTIFICATIONS runtime permission cleanly on first launch
    val notifPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) NotificationHelper.scheduleDailyRoutineWorkers(context)
    }

    LaunchedEffect(Unit) {
        Arise3DExerciseCatalog.prewarm(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    LaunchedEffect(statusToast) {
        statusToast?.let {
            snackbarHostState.showSnackbar(it)
            vm.clearToast()
        }
    }

    Scaffold(
        containerColor = ApexColors.Obsidian,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            Column {
                HorizontalDivider(thickness = 1.dp, color = ApexColors.CardBorder)
                NavigationBar(containerColor = ApexColors.SurfaceDark, tonalElevation = 0.dp) {
                    ApexTab.entries.forEach { tab ->
                        NavigationBarItem(
                            selected = selectedTab == tab,
                            onClick = {
                                if (tab == ApexTab.TOOLS && selectedTab == ApexTab.TOOLS) activeToolKey = "hub"
                                selectedTab = tab
                            },
                            icon = { Icon(tab.icon, tab.label) },
                            label = { Text(tab.label, fontSize = 11.sp) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = ApexColors.Amber,
                                selectedTextColor = ApexColors.Amber,
                                unselectedIconColor = ApexColors.TextMuted,
                                unselectedTextColor = ApexColors.TextMuted,
                                indicatorColor = ApexColors.AmberMuted
                            )
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(Modifier.padding(innerPadding)) {
            when (selectedTab) {
                ApexTab.TODAY -> TodayScreen(vm) { tool ->
                    activeToolKey = tool
                    selectedTab = ApexTab.TOOLS
                }
                ApexTab.CHARACTER -> CharacterScreen(vm)
                ApexTab.TOOLS -> ToolsHubScreen(vm, initialSubTool = activeToolKey)
                ApexTab.COACH -> CoachScreen(vm)
                ApexTab.PROFILE -> ProfileScreen(vm)
            }
        }
    }

    streakLitBanner?.let { banner ->
        StreakLitCelebrationDialog(banner) { vm.dismissStreakLit() }
    }

    levelUpBanner?.let { banner ->
        LevelUpCelebrationDialog(banner) { vm.dismissLevelUp() }
    }
}
