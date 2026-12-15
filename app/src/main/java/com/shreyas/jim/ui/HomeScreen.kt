@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.shreyas.jim.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MonitorWeight
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Watch
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.shreyas.jim.Controller
import com.shreyas.jim.core.AppData
import com.shreyas.jim.core.BodyKind
import com.shreyas.jim.core.Fmt
import com.shreyas.jim.core.Routine
import com.shreyas.jim.core.Session
import com.shreyas.jim.core.Stats
import com.shreyas.jim.core.Strength
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId

@Composable
fun HomeScreen(data: AppData, health: Controller.HealthState, c: Controller, nav: Nav) {
    val now = rememberNow(30_000)
    val zone = ZoneId.systemDefault()
    val today = Stats.date(now, zone)
    val todayRoutine = data.routine(data.schedule[today.dayOfWeek.value])
    var chooser by remember { mutableStateOf(false) }

    LazyColumn(
        Modifier.fillMaxSize().testTag("home"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            ScreenTitle(
                title = Dates.greeting(now) + if (data.settings.name.isNotBlank()) ", ${data.settings.name.trim()}" else "",
                subtitle = Dates.day(now),
            ) {
                IconButton(onClick = { nav.go(Screen.Settings) }, modifier = Modifier.testTag("settings")) {
                    Icon(Icons.Rounded.Settings, contentDescription = "Settings", tint = Jim.dim)
                }
            }
        }

        val active = data.active
        if (active != null) {
            item {
                JimCard(onClick = { nav.go(Screen.Workout) }, color = Jim.cardHigh) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconBadge(Icons.Rounded.FitnessCenter, Jim.volt)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Workout in progress", style = MaterialTheme.typography.labelMedium, color = Jim.volt)
                            Text(active.name, style = MaterialTheme.typography.titleLarge, color = Jim.text)
                            Text("${Session.doneSets(active)} of ${Session.totalSets(active)} sets · ${Fmt.minutes(now - active.startedAt)}", color = Jim.dim, style = MaterialTheme.typography.bodySmall)
                        }
                        PrimaryButton("Resume", { nav.go(Screen.Workout) })
                    }
                }
            }
        } else {
            item { TodayCard(data, todayRoutine, onStart = { nav.startWorkout(todayRoutine?.id) }, onOther = { chooser = true }) }
        }

        item { WeekCard(data, today, zone) }

        item {
            WatchSummary(data, health, now, onOpen = { nav.tab(Screen.Watch) }, onConnect = nav.connectWatch)
        }

        data.workouts.firstOrNull()?.let { last ->
            item {
                SectionHeader("Last workout", "All", onAction = { nav.tab(Screen.History) })
                WorkoutCard(data, last) { nav.go(Screen.WorkoutDetail(last.id)) }
            }
        }
        item { Spacer(Modifier.height(12.dp)) }
    }

    if (chooser) {
        RoutineChooser(
            routines = data.routines,
            onPick = { id -> chooser = false; nav.startWorkout(id) },
            onDismiss = { chooser = false },
        )
    }
}

@Composable
private fun TodayCard(data: AppData, routine: Routine?, onStart: () -> Unit, onOther: () -> Unit) {
    JimCard(color = Jim.card) {
        if (routine == null) {
            Text("TODAY", style = MaterialTheme.typography.labelMedium, color = Jim.dim)
            Text("Rest day", style = MaterialTheme.typography.headlineMedium, color = Jim.text)
            Text("Nothing planned. Recover well, or train anyway.", style = MaterialTheme.typography.bodyMedium, color = Jim.dim)
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PrimaryButton("Start a workout", onOther, icon = Icons.Rounded.PlayArrow, tag = "start-other")
            }
        } else {
            val muscles = routine.exercises.mapNotNull { data.exercise(it.exerciseId)?.primary }.distinct()
            val sets = routine.exercises.sumOf { it.sets }
            val minutes = routine.exercises.sumOf { it.sets * (45 + it.restSec) } / 60
            Text("TODAY", style = MaterialTheme.typography.labelMedium, color = Jim.volt)
            Text(routine.name, style = MaterialTheme.typography.headlineMedium, color = Jim.text)
            Text("${routine.exercises.size} exercises · $sets sets · about $minutes min", style = MaterialTheme.typography.bodyMedium, color = Jim.dim)
            Spacer(Modifier.height(10.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                muscles.forEach { Pill(it.label, Jim.volt) }
            }
            Spacer(Modifier.height(10.dp))
            routine.exercises.take(4).forEach { p ->
                val e = data.exercise(p.exerciseId)
                val last = Strength.lastSession(data.workouts, p.exerciseId)
                val sug = e?.let { Strength.suggest(it, p.repMin, p.repMax, last) }
                Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(e?.name ?: p.exerciseId, style = MaterialTheme.typography.bodyMedium, color = Jim.text, modifier = Modifier.weight(1f))
                    Text(
                        sug?.weightKg?.let { "${p.sets} × ${Fmt.kg(it)} kg" } ?: "${p.sets} × ${p.repMin}-${p.repMax}",
                        style = MaterialTheme.typography.bodySmall, color = Jim.dim,
                    )
                }
            }
            if (routine.exercises.size > 4) Text("+${routine.exercises.size - 4} more", style = MaterialTheme.typography.bodySmall, color = Jim.faint)
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                PrimaryButton("Start ${routine.name}", onStart, icon = Icons.Rounded.PlayArrow, tag = "start-today", modifier = Modifier.weight(1f))
                GhostButton("Other", onOther, tag = "start-other")
            }
        }
    }
}

@Composable
private fun WeekCard(data: AppData, today: LocalDate, zone: ZoneId) {
    val monday = today.with(DayOfWeek.MONDAY)
    val trained = Stats.trainedDays(data.workouts, zone)
    val count = (0..6).count { monday.plusDays(it.toLong()) in trained }
    val goal = data.settings.weeklyGoal
    val streak = Stats.streakWeeks(data.workouts, goal, today, zone)
    JimCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("This week", style = MaterialTheme.typography.titleMedium, color = Jim.text)
                Text("$count of $goal workouts", style = MaterialTheme.typography.bodySmall, color = if (count >= goal) Jim.volt else Jim.dim)
            }
            if (streak > 0) Pill("$streak-week streak", Jim.fire)
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            listOf("M", "T", "W", "T", "F", "S", "S").forEachIndexed { i, label ->
                val d = monday.plusDays(i.toLong())
                val done = d in trained
                val planned = data.schedule.containsKey(i + 1)
                val isToday = d == today
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        Modifier.size(36.dp).clip(CircleShape)
                            .background(if (done) Jim.volt else Jim.bg.copy(alpha = 0.6f))
                            .border(2.dp, if (isToday) Jim.text else if (planned && !done) Jim.line else androidx.compose.ui.graphics.Color.Transparent, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (done) Icon(Icons.Rounded.FitnessCenter, null, tint = Jim.onVolt, modifier = Modifier.size(16.dp))
                        else Text(d.dayOfMonth.toString(), style = MaterialTheme.typography.labelSmall, color = if (planned) Jim.dim else Jim.faint)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(label, style = MaterialTheme.typography.labelSmall, color = if (isToday) Jim.text else Jim.faint)
                }
            }
        }
    }
}

@Composable
private fun WatchSummary(data: AppData, health: Controller.HealthState, now: Long, onOpen: () -> Unit, onConnect: () -> Unit) {
    val w = data.watch
    if (!health.connected && w == null) {
        JimCard(color = Jim.cardHigh) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconBadge(Icons.Rounded.Watch, Jim.steps)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Connect your Galaxy Watch 6", style = MaterialTheme.typography.titleMedium, color = Jim.text)
                    Text("Heart rate on every set, calories, sleep, steps and weight, through Samsung Health and Health Connect.", style = MaterialTheme.typography.bodySmall, color = Jim.dim)
                }
            }
            Spacer(Modifier.height(12.dp))
            PrimaryButton("Connect watch data", onConnect, tag = "connect-home", modifier = Modifier.fillMaxWidth())
        }
        return
    }
    val zone = ZoneId.systemDefault()
    val todayDay = Stats.date(now, zone).toEpochDay()
    val steps = w?.steps?.lastOrNull { it.day == todayDay }?.value
    val night = w?.sleep?.lastOrNull()
    val low = w?.nightLowHr?.lastOrNull()?.value
    val weight = Stats.latest(data.body, BodyKind.WEIGHT)
    SectionHeader("From your watch", "More", onAction = onOpen)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Tile(Icons.Rounded.DirectionsWalk, Jim.steps, "Steps today", steps?.let { Fmt.thousands(it.toLong()) } ?: "–", modifier = Modifier.weight(1f), onClick = onOpen)
            Tile(Icons.Rounded.Bedtime, Jim.sleep, "Sleep last night", night?.let { Fmt.hoursMinutes(it.totalMin) } ?: "–", modifier = Modifier.weight(1f), onClick = onOpen)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Tile(Icons.Rounded.Favorite, Jim.heart, "Overnight low", low?.let { it.toInt().toString() } ?: "–", unit = if (low != null) "bpm" else "", modifier = Modifier.weight(1f), onClick = onOpen)
            Tile(
                Icons.Rounded.MonitorWeight, Jim.body, "Weight", weight?.let { Fmt.kg(it.value) } ?: "–", unit = if (weight != null) "kg" else "",
                sub = Stats.change(data.body, BodyKind.WEIGHT, 7, now)?.let { Fmt.signed(it) + " kg in 7 days" },
                modifier = Modifier.weight(1f), onClick = onOpen,
            )
        }
    }
}

@Composable
fun WorkoutCard(data: AppData, w: com.shreyas.jim.core.Workout, onClick: () -> Unit) {
    val prs = remember(w.id, data.workouts.size) { Strength.prsInWorkout(data.workouts.filter { it.startedAt < w.startedAt }, w) { data.exercise(it) }.size }
    JimCard(onClick = onClick, modifier = Modifier.testTag("workout-card")) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(w.name, style = MaterialTheme.typography.titleMedium, color = Jim.text)
                Text("${Dates.relative(w.startedAt)} · ${Dates.time(w.startedAt)}", style = MaterialTheme.typography.bodySmall, color = Jim.dim)
            }
            if (prs > 0) {
                Icon(Icons.Rounded.EmojiEvents, null, tint = Jim.gold, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("$prs PR" + if (prs > 1) "s" else "", style = MaterialTheme.typography.labelMedium, color = Jim.gold)
            }
        }
        Spacer(Modifier.height(10.dp))
        HorizontalDivider(color = Jim.line)
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth()) {
            Stat(Fmt.minutes((w.endedAt ?: w.startedAt) - w.startedAt), "time", modifier = Modifier.weight(1f))
            Stat(Fmt.volume(Session.volumeKg(w)), "volume", modifier = Modifier.weight(1f))
            Stat(Session.doneSets(w).toString(), "sets", modifier = Modifier.weight(1f))
            Stat(w.hr?.avg?.toString() ?: "–", "avg bpm", color = if (w.hr != null) Jim.heart else Jim.faint, modifier = Modifier.weight(1f))
            if (w.kcal != null) Stat(w.kcal!!.toInt().toString(), "kcal", color = Jim.fire, modifier = Modifier.weight(1f))
        }
    }
}

@Composable
fun RoutineChooser(routines: List<Routine>, onPick: (String?) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Jim.surface,
        title = { Text("Start a workout") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                routines.forEach { r ->
                    Row(
                        Modifier.fillMaxWidth().clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp)).background(Jim.card)
                            .clickable { onPick(r.id) }.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(r.name, style = MaterialTheme.typography.titleMedium, color = Jim.text, modifier = Modifier.weight(1f))
                        Text("${r.exercises.size} exercises", style = MaterialTheme.typography.bodySmall, color = Jim.dim)
                    }
                }
                Row(
                    Modifier.fillMaxWidth().clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp)).background(Jim.cardHigh)
                        .clickable { onPick(null) }.padding(14.dp).testTag("start-empty"),
                ) {
                    Text("Empty workout", style = MaterialTheme.typography.titleMedium, color = Jim.volt, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
