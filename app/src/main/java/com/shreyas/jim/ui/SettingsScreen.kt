@file:OptIn(ExperimentalMaterial3Api::class)

package com.shreyas.jim.ui

import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.shreyas.jim.BuildConfig
import com.shreyas.jim.Controller
import com.shreyas.jim.core.AppData
import com.shreyas.jim.core.Fmt
import com.shreyas.jim.health.Health
import java.time.LocalDate

@Composable
fun SettingsScreen(data: AppData, health: Controller.HealthState, c: Controller, nav: Nav) {
    val s = data.settings
    val ctx = LocalContext.current
    var erasing by remember { mutableStateOf(false) }
    val exportJson = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri -> uri?.let { c.exportBackup(it) } }
    val importJson = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let { c.importBackup(it) } }
    val exportCsv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri -> uri?.let { c.exportCsv(it) } }
    val stamp = LocalDate.now().toString()

    Column(Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text("Settings") },
            navigationIcon = { IconButton(onClick = nav.back) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") } },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = Jim.bg),
            windowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),
        )
        LazyColumn(
            Modifier.fillMaxSize().testTag("settings-screen"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item { SectionHeader("You") }
            item {
                JimCard {
                    TextSetting("Your name", s.name, KeyboardType.Text) { v -> c.updateSettings { it.copy(name = v.take(24)) } }
                    Spacer(Modifier.height(8.dp))
                    TextSetting("Birth year (for heart-rate zones)", s.birthYear?.toString() ?: "", KeyboardType.Number) { v ->
                        c.updateSettings { it.copy(birthYear = v.toIntOrNull()?.takeIf { y -> y in 1930..LocalDate.now().year - 10 }) }
                    }
                    Spacer(Modifier.height(8.dp))
                    TextSetting("Goal weight (kg)", s.goalWeightKg?.let { Fmt.kg(it) } ?: "", KeyboardType.Decimal) { v ->
                        c.updateSettings { it.copy(goalWeightKg = Fmt.parseDouble(v)?.takeIf { g -> g in 30.0..250.0 }) }
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Workouts a week", style = MaterialTheme.typography.bodyLarge, color = Jim.text, modifier = Modifier.weight(1f))
                        Stepper(null, s.weeklyGoal.toString(), { c.updateSettings { it.copy(weeklyGoal = (it.weeklyGoal - 1).coerceAtLeast(1)) } }, { c.updateSettings { it.copy(weeklyGoal = (it.weeklyGoal + 1).coerceAtMost(7)) } })
                    }
                }
            }

            item { SectionHeader("Workouts") }
            item {
                JimCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Default rest", style = MaterialTheme.typography.bodyLarge, color = Jim.text, modifier = Modifier.weight(1f))
                        Stepper(null, Fmt.restClock(s.defaultRestSec), { c.updateSettings { it.copy(defaultRestSec = (it.defaultRestSec - 15).coerceAtLeast(15)) } }, { c.updateSettings { it.copy(defaultRestSec = (it.defaultRestSec + 15).coerceAtMost(600)) } })
                    }
                    Spacer(Modifier.height(12.dp))
                    Text("Barbell weight", style = MaterialTheme.typography.bodyLarge, color = Jim.text)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(20.0, 15.0, 10.0).forEach { kg ->
                            FilterChip(
                                selected = s.barKg == kg, onClick = { c.updateSettings { it.copy(barKg = kg) } }, label = { Text("${Fmt.kg(kg)} kg") },
                                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Jim.volt, selectedLabelColor = Jim.onVolt),
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    SwitchSetting("Keep screen on during workouts", s.keepScreenOn) { v -> c.updateSettings { it.copy(keepScreenOn = v) } }
                }
            }

            item { SectionHeader("Galaxy Watch 6 · Health Connect") }
            item {
                JimCard {
                    val status = when {
                        health.status == Health.Status.UNAVAILABLE -> "Health Connect not available on this phone"
                        health.status == Health.Status.NEEDS_UPDATE -> "Health Connect needs an update"
                        health.connected -> "Connected · ${health.granted.size} of ${Health.ALL.size} permissions"
                        else -> "Not connected"
                    }
                    Text(status, style = MaterialTheme.typography.titleMedium, color = if (health.connected) Jim.volt else Jim.body)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        PrimaryButton(if (health.connected) "Permissions" else "Connect", nav.connectWatch, tag = "settings-connect")
                        GhostButton("Open Health Connect", {
                            val i = c.health.manageIntent()
                            if (i != null) {
                                try {
                                    ctx.startActivity(i)
                                } catch (e: ActivityNotFoundException) {
                                    c.say("Couldn't open Health Connect")
                                }
                            }
                        })
                    }
                    Spacer(Modifier.height(8.dp))
                    SwitchSetting("Heart rate and calories for workouts", s.healthHr) { v -> c.updateSettings { it.copy(healthHr = v) } }
                    SwitchSetting("Weight and body fat", s.healthBody) { v -> c.updateSettings { it.copy(healthBody = v) } }
                    SwitchSetting("Steps, sleep, overnight heart rate, SpO2", s.healthDaily) { v -> c.updateSettings { it.copy(healthDaily = v) } }
                    HorizontalDivider(color = Jim.line, modifier = Modifier.padding(vertical = 6.dp))
                    SwitchSetting("Save JIM workouts to Health Connect", s.healthWriteWorkouts) { v -> c.updateSettings { it.copy(healthWriteWorkouts = v) } }
                    Text("Leave off if you also start a workout on the watch, or Samsung Health shows it twice.", style = MaterialTheme.typography.labelSmall, color = Jim.faint)
                    SwitchSetting("Save weigh-ins to Health Connect", s.healthWriteWeight) { v -> c.updateSettings { it.copy(healthWriteWeight = v) } }
                }
            }

            item { SectionHeader("Your data") }
            item {
                JimCard {
                    Text("Everything stays on this phone. Back up now and then, especially before changing phones.", style = MaterialTheme.typography.bodySmall, color = Jim.dim)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        GhostButton("Back up", { exportJson.launch("jim-backup-$stamp.json") }, modifier = Modifier.weight(1f), tag = "backup")
                        GhostButton("Restore", { importJson.launch(arrayOf("application/json", "application/octet-stream", "*/*")) }, modifier = Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(10.dp))
                    GhostButton("Export sets as CSV", { exportCsv.launch("jim-sets-$stamp.csv") }, modifier = Modifier.fillMaxWidth())
                    if (BuildConfig.DEBUG) {
                        Spacer(Modifier.height(10.dp))
                        GhostButton("Load sample data", { c.loadDemo() }, modifier = Modifier.fillMaxWidth(), tag = "load-demo")
                    }
                    Spacer(Modifier.height(10.dp))
                    TextButton(onClick = { erasing = true }) { Text("Erase all data", color = Jim.heart) }
                }
            }

            item {
                Column(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("JIM ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.labelLarge, color = Jim.dim)
                    TextButton(onClick = { nav.go(Screen.Privacy) }) { Text("How JIM uses your health data", color = Jim.volt) }
                }
            }
        }
    }

    if (erasing) {
        AlertDialog(
            onDismissRequest = { erasing = false },
            containerColor = Jim.surface,
            title = { Text("Erase everything?") },
            text = { Text("All workouts, routines and weigh-ins are deleted from this phone. Make a backup first if you might want them back.") },
            confirmButton = { TextButton(onClick = { erasing = false; c.eraseAll() }) { Text("Erase", color = Jim.heart) } },
            dismissButton = { TextButton(onClick = { erasing = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun SwitchSetting(label: String, value: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = Jim.text, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(8.dp))
        Switch(
            checked = value, onCheckedChange = onChange,
            colors = SwitchDefaults.colors(checkedThumbColor = Jim.onVolt, checkedTrackColor = Jim.volt),
        )
    }
}

/** Text box that saves as you type, without fighting the cursor. */
@Composable
private fun TextSetting(label: String, value: String, keyboard: KeyboardType, onSave: (String) -> Unit) {
    var text by remember { mutableStateOf(value) }
    OutlinedTextField(
        value = text,
        onValueChange = { text = it; onSave(it.trim()) },
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = keyboard),
        modifier = Modifier.fillMaxWidth(),
        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Jim.volt, unfocusedBorderColor = Jim.line, focusedLabelColor = Jim.volt),
    )
}

@Composable
fun PrivacyScreen(nav: Nav) {
    Column(Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text("Your health data") },
            navigationIcon = { IconButton(onClick = nav.back) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") } },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = Jim.bg),
            windowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),
        )
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                JimCard {
                    Text("What JIM reads", style = MaterialTheme.typography.titleMedium, color = Jim.text)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "From Health Connect, where Samsung Health shares your Galaxy Watch data: heart rate, workouts with their calories and distance, " +
                            "steps, sleep, blood oxygen, VO2 max, weight, body fat, BMR and height.",
                        color = Jim.dim,
                    )
                }
            }
            item {
                JimCard {
                    Text("Why", style = MaterialTheme.typography.titleMedium, color = Jim.text)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "To show heart rate on each set, calories for each workout, and your recovery and body trends next to your training. " +
                            "JIM only writes to Health Connect if you turn that on in Settings (workouts and weigh-ins).",
                        color = Jim.dim,
                    )
                }
            }
            item {
                JimCard {
                    Text("Where it goes", style = MaterialTheme.typography.titleMedium, color = Jim.text)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Nowhere. JIM has no account and no server. Everything is stored in the app on this phone, and leaves only when you export a backup yourself. " +
                            "You can take back any permission in Health Connect at any time.",
                        color = Jim.dim,
                    )
                }
            }
        }
    }
}
