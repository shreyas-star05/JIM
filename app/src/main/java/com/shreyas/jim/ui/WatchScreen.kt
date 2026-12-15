@file:OptIn(ExperimentalMaterial3Api::class)

package com.shreyas.jim.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MonitorWeight
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Watch
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import com.shreyas.jim.Controller
import com.shreyas.jim.core.AppData
import com.shreyas.jim.core.BodyKind
import com.shreyas.jim.core.Fmt
import com.shreyas.jim.core.Source
import com.shreyas.jim.core.Stats
import com.shreyas.jim.health.Health
import java.time.LocalDate
import java.time.ZoneId

@Composable
fun WatchScreen(data: AppData, health: Controller.HealthState, syncing: Boolean, c: Controller, nav: Nav) {
    val now = rememberNow(60_000)
    val zone = ZoneId.systemDefault()
    val today = Stats.date(now, zone)
    val w = data.watch
    var adding by remember { mutableStateOf(false) }

    LazyColumn(
        Modifier.fillMaxSize().testTag("watch"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            ScreenTitle(
                "Watch",
                when {
                    w != null && w.fetchedAt > 0 -> "Galaxy Watch 6 · synced ${Dates.ago(w.fetchedAt, now)}"
                    else -> "Galaxy Watch 6 via Samsung Health"
                },
            ) {
                if (syncing) CircularProgressIndicator(Modifier.size(22.dp), color = Jim.volt, strokeWidth = 2.dp)
                else IconButton(onClick = { c.syncNow() }, modifier = Modifier.testTag("sync")) { Icon(Icons.Rounded.Sync, "Sync now", tint = Jim.dim) }
            }
        }

        if (!health.connected) {
            item { ConnectCard(health, nav.connectWatch) }
        }

        // ---- today ----
        item { SectionHeader("Today") }
        item {
            val steps = w?.steps?.lastOrNull { it.day == today.toEpochDay() }?.value
            val avgSteps = w?.steps?.dropLast(1)?.takeLast(7)?.map { it.value }?.takeIf { it.isNotEmpty() }?.average()
            val night = w?.sleep?.lastOrNull()
            val low = w?.nightLowHr?.lastOrNull()
            val spo2 = w?.spo2?.lastOrNull()
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Tile(
                        Icons.Rounded.DirectionsWalk, Jim.steps, "Steps", steps?.let { Fmt.thousands(it.toLong()) } ?: "–",
                        sub = avgSteps?.let { "7-day avg ${Fmt.thousands(it.toLong())}" }, modifier = Modifier.weight(1f),
                    )
                    Tile(
                        Icons.Rounded.Bedtime, Jim.sleep, "Sleep last night", night?.let { Fmt.hoursMinutes(it.totalMin) } ?: "–",
                        sub = night?.let { "${Dates.time(it.start)} to ${Dates.time(it.end)}" }, modifier = Modifier.weight(1f),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Tile(
                        Icons.Rounded.Favorite, Jim.heart, "Overnight low", low?.value?.toInt()?.toString() ?: "–", unit = if (low != null) "bpm" else "",
                        sub = lowTrend(w?.nightLowHr.orEmpty()), modifier = Modifier.weight(1f),
                    )
                    Tile(
                        Icons.Rounded.WaterDrop, Jim.oxygen, "Blood oxygen", spo2?.let { Fmt.one(it.value).removeSuffix(".0") } ?: "–", unit = if (spo2 != null) "%" else "",
                        sub = spo2?.let { if (it.day == today.toEpochDay()) "last night" else Dates.short(LocalDate.ofEpochDay(it.day)) }, modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        // ---- sleep ----
        val nights = w?.sleep.orEmpty().takeLast(7)
        if (nights.isNotEmpty()) {
            item { SectionHeader("Sleep") }
            item {
                JimCard {
                    val avg = nights.map { it.totalMin }.average()
                    Text("Avg ${Fmt.hoursMinutes(avg.toInt())} over ${nights.size} nights", style = MaterialTheme.typography.titleMedium, color = Jim.text)
                    Spacer(Modifier.height(10.dp))
                    BarChart(
                        nights.map { it.totalMin / 60f }, nights.map { LocalDate.ofEpochDay(it.day).dayOfWeek.name.take(1) },
                        Modifier.fillMaxWidth(), color = Jim.sleep, highlight = nights.size - 1, goal = 7f, chartHeight = 100.dp,
                    )
                    Spacer(Modifier.height(12.dp))
                    Text("Last night", style = MaterialTheme.typography.labelLarge, color = Jim.dim)
                    Spacer(Modifier.height(6.dp))
                    SleepStages(nights.last())
                    Spacer(Modifier.height(8.dp))
                    Text("Dashed line: 7 hours. Sleep is when muscles recover; short nights usually mean flatter sessions.", style = MaterialTheme.typography.labelSmall, color = Jim.faint)
                }
            }
        }

        // ---- steps ----
        val stepDays = w?.steps.orEmpty()
        if (stepDays.isNotEmpty()) {
            item { SectionHeader("Steps, last 14 days") }
            item {
                JimCard {
                    BarChart(
                        stepDays.map { it.value.toFloat() }, stepDays.map { LocalDate.ofEpochDay(it.day).dayOfMonth.toString() },
                        Modifier.fillMaxWidth(), color = Jim.steps, highlight = stepDays.size - 1, goal = 8000f,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text("Dashed line: 8,000 steps. Daily steps add up for fat loss outside the gym.", style = MaterialTheme.typography.labelSmall, color = Jim.faint)
                }
            }
        }

        // ---- body ----
        item { SectionHeader("Body", "Add weigh-in", onAction = { adding = true }) }
        item { BodyCard(data, today, zone, now) }

        // ---- fitness ----
        val vo2 = w?.vo2max
        val bmr = w?.bmrKcal
        if (vo2 != null || bmr != null) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (vo2 != null) Tile(Icons.Rounded.Speed, Jim.volt, "VO2 max", Fmt.one(vo2.value), sub = "from outdoor runs", modifier = Modifier.weight(1f))
                    if (bmr != null) Tile(Icons.Rounded.MonitorWeight, Jim.body, "BMR", bmr.value.toInt().toString(), unit = "kcal", sub = "burned at rest daily", modifier = Modifier.weight(1f))
                }
            }
        }

        // ---- watch workouts ----
        // Watch recordings already matched to a JIM workout show up there instead.
        val linked = data.workouts.mapNotNull { it.watchSessionId }.toSet()
        val ww = w?.workouts.orEmpty().filter { it.id !in linked }
        if (ww.isNotEmpty()) {
            item { SectionHeader("Workouts your watch recorded") }
            items(ww.take(15), key = { "ww-" + it.id }) { WatchWorkoutRow(it) }
        }

        item {
            JimCard(color = Jim.surface) {
                Row(verticalAlignment = Alignment.Top) {
                    Icon(Icons.Rounded.Info, null, tint = Jim.dim, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "Your watch syncs to Samsung Health, which shares with Health Connect, where JIM reads it. " +
                            "If something looks old, open Samsung Health on your phone, then tap sync here. " +
                            "Stress, energy score and skin temperature stay inside Samsung Health, so JIM can't show them.",
                        style = MaterialTheme.typography.bodySmall, color = Jim.dim,
                    )
                }
            }
        }
        item { Spacer(Modifier.height(12.dp)) }
    }

    if (adding) {
        WeighInDialog(onSave = { kg, fat ->
            adding = false
            if (kg != null) c.addBody(BodyKind.WEIGHT, kg)
            if (fat != null) c.addBody(BodyKind.BODY_FAT, fat)
        }, onDismiss = { adding = false })
    }
}

private fun lowTrend(list: List<com.shreyas.jim.core.DayValue>): String? {
    if (list.size < 4) return null
    val recent = list.takeLast(3).map { it.value }.average()
    val before = list.dropLast(3).takeLast(7).map { it.value }.average()
    val d = recent - before
    return when {
        d >= 3 -> "higher than usual: rest more"
        d <= -2 -> "lower than usual: well recovered"
        else -> "steady"
    }
}

@Composable
private fun ConnectCard(health: Controller.HealthState, onConnect: () -> Unit) {
    JimCard(color = Jim.cardHigh) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(Icons.Rounded.Watch, Jim.steps)
            Spacer(Modifier.width(12.dp))
            Text("Connect your Galaxy Watch 6", style = MaterialTheme.typography.titleMedium, color = Jim.text, modifier = Modifier.weight(1f))
        }
        Spacer(Modifier.height(10.dp))
        when (health.status) {
            Health.Status.UNAVAILABLE -> Text(
                "Health Connect isn't on this phone. On Android 14 and newer it's built in; on older phones, install Health Connect from the Play Store.",
                style = MaterialTheme.typography.bodyMedium, color = Jim.dim,
            )
            Health.Status.NEEDS_UPDATE -> Text("Health Connect needs an update from the Play Store first.", style = MaterialTheme.typography.bodyMedium, color = Jim.dim)
            Health.Status.AVAILABLE -> {
                Text("1. In Samsung Health: menu → Settings → Health Connect, and allow everything.", style = MaterialTheme.typography.bodyMedium, color = Jim.dim)
                Text("2. Tap Connect below and allow JIM to read your data.", style = MaterialTheme.typography.bodyMedium, color = Jim.dim)
                Spacer(Modifier.height(12.dp))
                PrimaryButton("Connect", onConnect, tag = "connect-watch", modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun BodyCard(data: AppData, today: LocalDate, zone: ZoneId, now: Long) {
    val weight = Stats.latest(data.body, BodyKind.WEIGHT)
    val fat = Stats.latest(data.body, BodyKind.BODY_FAT)
    val goal = data.settings.goalWeightKg
    val series = Stats.bodySeries(data.body, BodyKind.WEIGHT, zone, today.minusDays(60))
    val fatSeries = Stats.bodySeries(data.body, BodyKind.BODY_FAT, zone, today.minusDays(90))
    val bmi = Stats.bmi(weight?.value, data.watch?.heightM)
    JimCard {
        Row(Modifier.fillMaxWidth()) {
            Column(Modifier.weight(1f)) {
                Text("Weight", style = MaterialTheme.typography.labelMedium, color = Jim.dim)
                Text(weight?.let { Fmt.kg(it.value) + " kg" } ?: "–", style = MaterialTheme.typography.headlineMedium, color = Jim.body)
                Stats.change(data.body, BodyKind.WEIGHT, 30, now)?.let {
                    Text(Fmt.signed(it) + " kg in 30 days", style = MaterialTheme.typography.labelSmall, color = if (it <= 0) Jim.volt else Jim.body)
                }
                weight?.let {
                    Text((if (it.source == Source.WATCH) "from Health Connect · " else "logged · ") + Dates.relative(it.at, now), style = MaterialTheme.typography.labelSmall, color = Jim.faint)
                }
            }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                Text("Body fat", style = MaterialTheme.typography.labelMedium, color = Jim.dim)
                Text(fat?.let { Fmt.one(it.value) + " %" } ?: "–", style = MaterialTheme.typography.headlineMedium, color = Jim.text)
                if (bmi != null) Text("BMI ${Fmt.one(bmi)}", style = MaterialTheme.typography.labelSmall, color = Jim.dim)
                if (goal != null && weight != null) Text("${Fmt.kg(kotlin.math.abs(weight.value - goal))} kg to goal", style = MaterialTheme.typography.labelSmall, color = Jim.volt)
            }
        }
        if (series.size >= 2) {
            Spacer(Modifier.height(12.dp))
            LineChart(series.map { it.second.toFloat() }, Modifier.fillMaxWidth().height(130.dp), color = Jim.body, goal = goal?.toFloat())
            Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                Text(Dates.short(series.first().first), style = MaterialTheme.typography.labelSmall, color = Jim.faint, modifier = Modifier.weight(1f))
                if (goal != null) Text("dashed: goal ${Fmt.kg(goal)} kg", style = MaterialTheme.typography.labelSmall, color = Jim.faint)
                Spacer(Modifier.weight(1f))
                Text(Dates.short(series.last().first), style = MaterialTheme.typography.labelSmall, color = Jim.faint)
            }
        }
        if (fatSeries.size >= 2) {
            Spacer(Modifier.height(12.dp))
            Text("Body fat %", style = MaterialTheme.typography.labelMedium, color = Jim.dim)
            LineChart(fatSeries.map { it.second.toFloat() }, Modifier.fillMaxWidth().height(80.dp), color = Jim.text)
        }
        if (weight == null && fat == null) {
            Text(
                "Weigh-ins from Samsung Health and the watch's body composition show up here. You can also add them yourself.",
                style = MaterialTheme.typography.bodySmall, color = Jim.dim,
            )
        }
    }
}

@Composable
private fun WeighInDialog(onSave: (Double?, Double?) -> Unit, onDismiss: () -> Unit) {
    var kg by remember { mutableStateOf("") }
    var fat by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Jim.surface,
        title = { Text("Add weigh-in") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = kg, onValueChange = { kg = it.take(6) }, label = { Text("Weight (kg)") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.testTag("weigh-kg"),
                )
                OutlinedTextField(
                    value = fat, onValueChange = { fat = it.take(5) }, label = { Text("Body fat % (optional)") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
            }
        },
        confirmButton = {
            val k = Fmt.parseDouble(kg)?.takeIf { it in 25.0..300.0 }
            val f = Fmt.parseDouble(fat)?.takeIf { it in 2.0..70.0 }
            TextButton(onClick = { onSave(k, f) }, enabled = k != null || f != null) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Suppress("unused")
private val addIcon = Icons.Rounded.Add
