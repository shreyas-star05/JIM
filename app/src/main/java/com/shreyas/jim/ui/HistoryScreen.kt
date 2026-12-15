@file:OptIn(ExperimentalMaterial3Api::class)

package com.shreyas.jim.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Watch
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.shreyas.jim.Controller
import com.shreyas.jim.core.AppData
import com.shreyas.jim.core.Fmt
import com.shreyas.jim.core.HeartRate
import com.shreyas.jim.core.Session
import com.shreyas.jim.core.SetKind
import com.shreyas.jim.core.Strength
import com.shreyas.jim.core.Tracking
import com.shreyas.jim.core.WatchWorkout
import com.shreyas.jim.core.Workout
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth

private sealed interface HistoryItem {
    val start: Long
    data class Logged(val w: Workout) : HistoryItem { override val start get() = w.startedAt }
    data class Watched(val w: WatchWorkout) : HistoryItem { override val start get() = w.start }
}

@Composable
fun HistoryScreen(data: AppData, nav: Nav) {
    val linked = data.workouts.mapNotNull { it.watchSessionId }.toSet()
    val items = remember(data.workouts, data.watch) {
        (data.workouts.map<Workout, HistoryItem> { HistoryItem.Logged(it) } +
            data.watch?.workouts.orEmpty().filter { it.id !in linked }.map<WatchWorkout, HistoryItem> { HistoryItem.Watched(it) })
            .sortedByDescending { it.start }
    }
    val byMonth = items.groupBy { YearMonth.from(Dates.date(it.start)) }
    LazyColumn(
        Modifier.fillMaxSize().testTag("history"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item { ScreenTitle("History", "${data.workouts.size} workouts logged") }
        if (items.isEmpty()) {
            item { EmptyState(Icons.Rounded.History, "No workouts yet", "Finish your first workout and it shows up here, with your watch's heart rate.") }
        }
        byMonth.forEach { (month, list) ->
            item(key = "m-$month") { SectionHeader(Dates.month(month.atDay(1))) }
            items(list, key = { if (it is HistoryItem.Logged) "j-" + it.w.id else "w-" + (it as HistoryItem.Watched).w.id }) { h ->
                when (h) {
                    is HistoryItem.Logged -> WorkoutCard(data, h.w) { nav.go(Screen.WorkoutDetail(h.w.id)) }
                    is HistoryItem.Watched -> WatchWorkoutRow(h.w)
                }
            }
        }
        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
fun WatchWorkoutRow(w: WatchWorkout) {
    JimCard(color = Jim.surface) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(Icons.Rounded.Watch, Jim.steps, 34.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(w.title, style = MaterialTheme.typography.titleMedium, color = Jim.text)
                Text(
                    "${Dates.relative(w.start)} · ${Dates.time(w.start)} · ${Fmt.minutes(w.end - w.start)}" +
                        (w.distanceKm?.let { " · ${Fmt.one(it)} km" } ?: ""),
                    style = MaterialTheme.typography.bodySmall, color = Jim.dim,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                w.kcal?.let { Text("${it.toInt()} kcal", style = MaterialTheme.typography.labelMedium, color = Jim.fire) }
                w.avgHr?.let { Text("$it bpm", style = MaterialTheme.typography.labelMedium, color = Jim.heart) }
            }
        }
    }
}

@Composable
fun WorkoutDetailScreen(id: String, justFinished: Boolean, data: AppData, health: Controller.HealthState, c: Controller, nav: Nav) {
    val w = data.workouts.firstOrNull { it.id == id }
    if (w == null) {
        LaunchedEffect(id) { nav.back() }
        return
    }
    val scope = rememberCoroutineScope()
    var menu by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    val end = w.endedAt ?: w.startedAt
    val history = remember(data.workouts.size, id) { data.workouts.filter { it.startedAt < w.startedAt } }
    val prs = remember(w, history) { Strength.prsInWorkout(history, w) { data.exercise(it) } }
    val maxHr = HeartRate.maxHr(data.settings.birthYear, Dates.date(w.startedAt).year)

    LaunchedEffect(id) {
        if (w.hr == null && System.currentTimeMillis() - end < 48 * 3_600_000L) c.refreshWorkoutFromWatch(id)
    }

    Column(Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text(w.name) },
            navigationIcon = { IconButton(onClick = nav.back) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") } },
            actions = {
                Box {
                    IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreVert, "More") }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(text = { Text("Refresh watch data") }, onClick = { menu = false; scope.launch { c.refreshWorkoutFromWatch(id, quiet = false) } })
                        DropdownMenuItem(text = { Text("Save as routine") }, onClick = { menu = false; saving = true })
                        DropdownMenuItem(text = { Text("Delete workout", color = Jim.heart) }, onClick = { menu = false; deleting = true })
                    }
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = Jim.bg),
            windowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),
        )
        LazyColumn(
            Modifier.fillMaxSize().testTag("workout-detail"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                if (justFinished) {
                    Text("Workout done", style = MaterialTheme.typography.headlineMedium, color = Jim.volt)
                    if (prs.isNotEmpty()) Text("${prs.size} new personal record" + if (prs.size > 1) "s" else "", style = MaterialTheme.typography.titleMedium, color = Jim.gold)
                    Spacer(Modifier.height(8.dp))
                }
                Text("${Dates.day(w.startedAt)} · ${Dates.time(w.startedAt)} to ${Dates.time(end)}", style = MaterialTheme.typography.bodyMedium, color = Jim.dim)
            }
            item {
                JimCard {
                    Row(Modifier.fillMaxWidth()) {
                        Stat(Fmt.minutes(end - w.startedAt), "time", modifier = Modifier.weight(1f))
                        Stat(Fmt.volume(Session.volumeKg(w)), "volume", modifier = Modifier.weight(1f))
                        Stat(Session.doneSets(w).toString(), "sets", modifier = Modifier.weight(1f))
                        Stat(prs.size.toString(), "PRs", color = if (prs.isNotEmpty()) Jim.gold else Jim.text, modifier = Modifier.weight(1f))
                    }
                }
            }
            item { HeartCard(w, maxHr, health, onRefresh = { scope.launch { c.refreshWorkoutFromWatch(id, quiet = false) } }, onConnect = nav.connectWatch) }
            w.exercises.forEach { x ->
                item(key = x.id) {
                    val e = data.exercise(x.exerciseId)
                    JimCard(onClick = { nav.go(Screen.ExerciseDetail(x.exerciseId)) }) {
                        Text(e?.name ?: x.exerciseId, style = MaterialTheme.typography.titleMedium, color = Jim.text)
                        Spacer(Modifier.height(6.dp))
                        var n = 0
                        x.sets.forEach { s ->
                            if (s.kind != SetKind.WARMUP) n++
                            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(if (s.kind == SetKind.NORMAL) "$n" else s.kind.short, style = MaterialTheme.typography.labelLarge, color = Jim.dim, modifier = Modifier.width(26.dp))
                                Text(setText(s, e?.tracking ?: Tracking.WEIGHT_REPS), style = MaterialTheme.typography.bodyMedium, color = Jim.text, modifier = Modifier.weight(1f))
                                prs[s.id]?.let {
                                    Icon(Icons.Rounded.EmojiEvents, null, tint = Jim.gold, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                }
                                s.hrAvg?.let {
                                    Icon(Icons.Rounded.Favorite, null, tint = Jim.heart, modifier = Modifier.size(12.dp))
                                    Spacer(Modifier.width(3.dp))
                                    Text("$it" + (s.hrMax?.let { m -> "/$m" } ?: ""), style = MaterialTheme.typography.labelMedium, color = Jim.heart)
                                }
                            }
                        }
                    }
                }
            }
            if (w.note.isNotBlank()) {
                item { JimCard { Text("Notes", style = MaterialTheme.typography.labelLarge, color = Jim.dim); Text(w.note, color = Jim.text) } }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }

    if (deleting) {
        AlertDialog(
            onDismissRequest = { deleting = false },
            containerColor = Jim.surface,
            title = { Text("Delete this workout?") },
            text = { Text("It's removed from your history and stats.") },
            confirmButton = { TextButton(onClick = { deleting = false; nav.back(); c.deleteWorkout(id) }) { Text("Delete", color = Jim.heart) } },
            dismissButton = { TextButton(onClick = { deleting = false }) { Text("Cancel") } },
        )
    }
    if (saving) {
        var name by remember { mutableStateOf(w.name) }
        AlertDialog(
            onDismissRequest = { saving = false },
            containerColor = Jim.surface,
            title = { Text("Save as routine") },
            text = { OutlinedTextField(value = name, onValueChange = { name = it }, singleLine = true, label = { Text("Routine name") }) },
            confirmButton = { TextButton(onClick = { saving = false; c.saveWorkoutAsRoutine(id, name.ifBlank { w.name }) }) { Text("Save") } },
            dismissButton = { TextButton(onClick = { saving = false }) { Text("Cancel") } },
        )
    }
}

private fun setText(s: com.shreyas.jim.core.WorkSet, tracking: Tracking): String = when (tracking) {
    Tracking.WEIGHT_REPS -> "${kgText(s.weightKg)} kg × ${s.reps ?: "–"}"
    Tracking.REPS -> (s.weightKg?.takeIf { it > 0 }?.let { "+${Fmt.kg(it)} kg × " } ?: "") + "${s.reps ?: "–"} reps"
    Tracking.TIME -> "${s.seconds ?: "–"} s"
    Tracking.CARDIO -> "${(s.seconds ?: 0) / 60} min" + (s.distanceKm?.let { " · ${Fmt.kg(it)} km" } ?: "")
}

@Composable
private fun HeartCard(w: Workout, maxHr: Int?, health: Controller.HealthState, onRefresh: () -> Unit, onConnect: () -> Unit) {
    val hr = w.hr
    val end = w.endedAt ?: w.startedAt
    JimCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(Icons.Rounded.Favorite, Jim.heart, 34.dp)
            Spacer(Modifier.width(10.dp))
            Text("Heart rate", style = MaterialTheme.typography.titleMedium, color = Jim.text, modifier = Modifier.weight(1f))
            if (health.connected) IconButton(onClick = onRefresh) { Icon(Icons.Rounded.Sync, "Refresh", tint = Jim.dim) }
        }
        if (hr == null) {
            Spacer(Modifier.height(8.dp))
            if (!health.connected) {
                Text("Connect your Galaxy Watch data to see heart rate for every set.", color = Jim.dim, style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(10.dp))
                PrimaryButton("Connect watch data", onConnect)
            } else {
                Text(
                    "Not in yet. Samsung Health sends the watch's all-day heart rate in batches. Open Samsung Health on your phone, then tap refresh.",
                    color = Jim.dim, style = MaterialTheme.typography.bodyMedium,
                )
            }
            return@JimCard
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth()) {
            Stat(hr.avg.toString(), "avg bpm", Jim.heart, Modifier.weight(1f))
            Stat(hr.max.toString(), "max bpm", Jim.heart, Modifier.weight(1f))
            Stat(w.kcal?.toInt()?.toString() ?: "–", "kcal", Jim.fire, Modifier.weight(1f))
            Stat(hr.samples.toString(), "readings", Jim.dim, Modifier.weight(1f))
        }
        Spacer(Modifier.height(12.dp))
        val sets = w.exercises.flatMap { it.sets }.mapNotNull { s -> if (s.startedAt != null && s.doneAt != null) s.startedAt!! to s.doneAt!! else null }
        HrChart(hr, w.startedAt, end, maxHr, sets, Modifier.fillMaxWidth().height(150.dp))
        Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
            Text(Dates.time(w.startedAt), style = MaterialTheme.typography.labelSmall, color = Jim.faint, modifier = Modifier.weight(1f))
            Text("green bands = your sets", style = MaterialTheme.typography.labelSmall, color = Jim.faint)
            Spacer(Modifier.weight(1f))
            Text(Dates.time(end), style = MaterialTheme.typography.labelSmall, color = Jim.faint)
        }
        if (hr.zoneSec.isNotEmpty()) {
            Spacer(Modifier.height(14.dp))
            ZoneBars(hr.zoneSec)
        } else {
            Spacer(Modifier.height(8.dp))
            Text("Add your birth year in Settings to see heart-rate zones.", style = MaterialTheme.typography.bodySmall, color = Jim.faint)
        }
        if (HeartRate.density(hr, end - w.startedAt) < 3.0) {
            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = Jim.line)
            Spacer(Modifier.height(10.dp))
            Text(
                "Tip: for exact heart rate on every set, start a \"Weights\" workout on your watch when you begin and stop it when you finish. JIM picks it up automatically.",
                style = MaterialTheme.typography.bodySmall, color = Jim.dim,
            )
        }
        if (w.watchSessionId != null) {
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Watch, null, tint = Jim.steps, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(6.dp))
                Text("Matched with your watch's workout recording", style = MaterialTheme.typography.labelSmall, color = Jim.steps)
            }
        }
        if (w.kcal != null) {
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.LocalFireDepartment, null, tint = Jim.fire, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(6.dp))
                Text("Calories measured by your watch", style = MaterialTheme.typography.labelSmall, color = Jim.fire)
            }
        }
    }
}

@Suppress("unused")
private fun monthOf(d: LocalDate) = YearMonth.from(d)
