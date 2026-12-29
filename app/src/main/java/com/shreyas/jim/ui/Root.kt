@file:OptIn(ExperimentalMaterial3Api::class)

package com.shreyas.jim.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Watch
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.health.connect.client.PermissionController
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shreyas.jim.Controller
import com.shreyas.jim.core.Fmt
import com.shreyas.jim.core.Session
import com.shreyas.jim.core.Workout
import com.shreyas.jim.health.Health
import kotlinx.coroutines.flow.StateFlow

sealed interface Screen {
    data object Home : Screen
    data object Plan : Screen
    data object History : Screen
    data object Progress : Screen
    data object Watch : Screen
    data object Settings : Screen
    data object Workout : Screen
    data object Privacy : Screen
    data class EditRoutine(val id: String) : Screen
    data class WorkoutDetail(val id: String, val justFinished: Boolean = false) : Screen
    data class ExerciseDetail(val id: String) : Screen
    data class Form(val id: String) : Screen
}

/** Navigation and the few actions that need the activity (permission prompts). */
class Nav(
    val go: (Screen) -> Unit,
    val back: () -> Unit,
    val replace: (Screen) -> Unit,
    val tab: (Screen) -> Unit,
    val startWorkout: (String?) -> Unit,
    val connectWatch: () -> Unit,
)

private data class Tab(val screen: Screen, val label: String, val icon: ImageVector, val tag: String)

private val tabs = listOf(
    Tab(Screen.Home, "Home", Icons.Rounded.Home, "tab-home"),
    Tab(Screen.Plan, "Plan", Icons.Rounded.CalendarMonth, "tab-plan"),
    Tab(Screen.History, "History", Icons.Rounded.History, "tab-history"),
    Tab(Screen.Progress, "Progress", Icons.Rounded.Insights, "tab-progress"),
    Tab(Screen.Watch, "Watch", Icons.Rounded.Watch, "tab-watch"),
)

@Composable
fun Root(c: Controller, openWorkout: StateFlow<Int>, showPrivacy: StateFlow<Boolean>) {
    val data by c.store.data.collectAsStateWithLifecycle()
    val health by c.healthState.collectAsStateWithLifecycle()
    val syncing by c.syncing.collectAsStateWithLifecycle()
    var stack by remember { mutableStateOf(listOf<Screen>(Screen.Home)) }
    val current = stack.last()
    val ctx = LocalContext.current
    val snack = remember { SnackbarHostState() }

    LaunchedEffect(Unit) { c.messages.collect { snack.showSnackbar(it) } }

    val hcLauncher = rememberLauncherForActivityResult(PermissionController.createRequestPermissionResultContract(Health.PROVIDER)) {
        c.onPermissionsResult()
    }
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    val nav = remember {
        Nav(
            go = { s -> stack = stack + s },
            back = { if (stack.size > 1) stack = stack.dropLast(1) },
            replace = { s -> stack = stack.dropLast(1) + s },
            tab = { s -> stack = listOf(s) },
            startWorkout = { routineId ->
                if (Build.VERSION.SDK_INT >= 33 &&
                    ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                ) {
                    notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
                c.startWorkout(routineId)
                stack = stack + Screen.Workout
            },
            connectWatch = {
                if (c.health.status() == Health.Status.AVAILABLE) hcLauncher.launch(Health.ALL)
                else c.say("Health Connect isn't available. Install or update it from the Play Store.")
            },
        )
    }

    val ow by openWorkout.collectAsStateWithLifecycle()
    LaunchedEffect(ow) {
        if (ow > 0 && c.store.value.active != null && stack.last() != Screen.Workout) stack = stack + Screen.Workout
    }
    val privacy by showPrivacy.collectAsStateWithLifecycle()
    LaunchedEffect(privacy) {
        if (privacy && stack.last() != Screen.Privacy) stack = stack + Screen.Privacy
    }

    BackHandler(enabled = stack.size > 1 || current != Screen.Home) {
        if (stack.size > 1) stack = stack.dropLast(1) else stack = listOf(Screen.Home)
    }

    val isTab = tabs.any { it.screen == current }
    Scaffold(
        containerColor = Jim.bg,
        snackbarHost = { SnackbarHost(snack) },
        bottomBar = {
            if (isTab) {
                Column {
                    data.active?.let { w -> ActiveBar(w) { nav.go(Screen.Workout) } }
                    NavigationBar(containerColor = Jim.surface, tonalElevation = 0.dp) {
                        for (t in tabs) {
                            NavigationBarItem(
                                selected = current == t.screen,
                                onClick = { nav.tab(t.screen) },
                                icon = { Icon(t.icon, contentDescription = t.label) },
                                label = { Text(t.label) },
                                modifier = Modifier.testTag(t.tag),
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = Jim.onVolt,
                                    selectedTextColor = Jim.volt,
                                    indicatorColor = Jim.volt,
                                    unselectedIconColor = Jim.dim,
                                    unselectedTextColor = Jim.dim,
                                ),
                            )
                        }
                    }
                }
            }
        },
    ) { pad ->
        Box(Modifier.fillMaxSize().padding(pad)) {
            when (val s = current) {
                Screen.Home -> HomeScreen(data, health, c, nav)
                Screen.Plan -> PlanScreen(data, c, nav)
                Screen.History -> HistoryScreen(data, nav)
                Screen.Progress -> ProgressScreen(data, nav)
                Screen.Watch -> WatchScreen(data, health, syncing, c, nav)
                Screen.Settings -> SettingsScreen(data, health, c, nav)
                Screen.Workout -> WorkoutScreen(data, c, nav)
                Screen.Privacy -> PrivacyScreen(nav)
                is Screen.EditRoutine -> RoutineEditor(s.id, data, c, nav)
                is Screen.WorkoutDetail -> WorkoutDetailScreen(s.id, s.justFinished, data, health, c, nav)
                is Screen.ExerciseDetail -> ExerciseDetailScreen(s.id, data, nav)
                is Screen.Form -> FormScreen(s.id, data, nav)
            }
        }
    }
}

/** "Workout in progress" strip above the tabs. */
@Composable
private fun ActiveBar(w: Workout, onClick: () -> Unit) {
    val now = rememberNow()
    val rest = w.rest
    Row(
        Modifier.fillMaxWidth().background(Jim.volt).clickable(onClick = onClick).testTag("active-bar").padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.FitnessCenter, null, tint = Jim.onVolt, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Text(
            if (rest != null) "Rest ${Fmt.clock(rest.endsAt - now)} · ${w.name}" else "${w.name} · ${Session.doneSets(w)} sets",
            color = Jim.onVolt, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f),
        )
        Text(Fmt.clock(now - w.startedAt), color = Jim.onVolt, style = MaterialTheme.typography.labelLarge)
    }
}
