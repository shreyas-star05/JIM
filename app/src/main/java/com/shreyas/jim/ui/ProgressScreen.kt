@file:OptIn(ExperimentalMaterial3Api::class)

package com.shreyas.jim.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.shreyas.jim.core.AppData
import com.shreyas.jim.core.Fmt
import com.shreyas.jim.core.Muscle
import com.shreyas.jim.core.SetKind
import com.shreyas.jim.core.Stats
import com.shreyas.jim.core.Strength
import com.shreyas.jim.core.Tracking
import java.time.YearMonth
import java.time.ZoneId

@Composable
fun ProgressScreen(data: AppData, nav: Nav) {
    var tab by remember { mutableIntStateOf(0) }
    val zone = ZoneId.systemDefault()
    val now = rememberNow(60_000)
    val today = Stats.date(now, zone)
    LazyColumn(
        Modifier.fillMaxSize().testTag("progress"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item { ScreenTitle("Progress", "Strength, muscles and consistency") }
        item { Segments(listOf("Strength", "Muscles", "Consistency"), tab, { tab = it }, "progress-seg") }
        when (tab) {
            0 -> {
                val done = Stats.exercisesDone(data.workouts)
                if (done.isEmpty()) {
                    item { EmptyState(Icons.Rounded.Insights, "Nothing to chart yet", "Your estimated 1-rep max for every exercise appears here after your first workouts.") }
                }
                items(done, key = { it.first }) { (exId, lastAt) ->
                    val e = data.exercise(exId) ?: return@items
                    val trend = remember(data.workouts.size, exId) { Stats.exerciseTrend(data.workouts, e).takeLast(20) }
                    val best = trend.maxOfOrNull { it.value }
                    val first = trend.firstOrNull()?.value
                    val unit = when (e.tracking) {
                        Tracking.WEIGHT_REPS -> "kg e1RM"
                        Tracking.REPS -> "reps"
                        Tracking.TIME -> "s"
                        Tracking.CARDIO -> "min"
                    }
                    JimCard(onClick = { nav.go(Screen.ExerciseDetail(exId)) }, modifier = Modifier.testTag("progress-$exId")) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(e.name, style = MaterialTheme.typography.titleMedium, color = Jim.text)
                                Text("Last ${Dates.relative(lastAt, now).lowercase()} · ${trend.size} sessions", style = MaterialTheme.typography.bodySmall, color = Jim.dim)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(best?.let { Fmt.one(it).removeSuffix(".0") } ?: "–", style = MaterialTheme.typography.titleLarge, color = Jim.volt)
                                Text(unit, style = MaterialTheme.typography.labelSmall, color = Jim.dim)
                            }
                        }
                        if (trend.size >= 2) {
                            Spacer(Modifier.height(8.dp))
                            LineChart(trend.map { it.value.toFloat() }, Modifier.fillMaxWidth().height(48.dp), dots = false)
                            if (first != null && best != null && first > 0) {
                                val pct = (trend.last().value - first) / first * 100
                                Text(
                                    (if (pct >= 0) "+" else "") + Fmt.one(pct) + "% since your first session",
                                    style = MaterialTheme.typography.labelSmall, color = if (pct >= 0) Jim.volt else Jim.body,
                                )
                            }
                        }
                    }
                }
            }
            1 -> {
                val weekMs = 7 * 86_400_000L
                val thisWeek = Stats.setsPerMuscle(data, now - weekMs, now + 1)
                val month = Stats.setsPerMuscle(data, now - 4 * weekMs, now + 1)
                item {
                    JimCard {
                        Text("Working sets per muscle", style = MaterialTheme.typography.titleMedium, color = Jim.text)
                        Text("Last 7 days. Helper muscles count as half a set. Most people grow well on about 10 to 20 sets a week.", style = MaterialTheme.typography.bodySmall, color = Jim.dim)
                        Spacer(Modifier.height(12.dp))
                        val muscles = Muscle.entries.filter { it != Muscle.CARDIO && it != Muscle.FULL_BODY }
                        val top = maxOf(20.0, muscles.maxOf { maxOf(thisWeek[it] ?: 0.0, (month[it] ?: 0.0) / 4) })
                        muscles.forEach { m ->
                            val v = thisWeek[m] ?: 0.0
                            val avg = (month[m] ?: 0.0) / 4
                            MuscleBar(m.label, v, avg, top)
                        }
                        Spacer(Modifier.height(8.dp))
                        Text("Bar: this week. Number in brackets: 4-week average.", style = MaterialTheme.typography.labelSmall, color = Jim.faint)
                    }
                }
            }
            else -> {
                val weeks = Stats.workoutsPerWeek(data.workouts, 12, today, zone)
                val goal = data.settings.weeklyGoal
                val streak = Stats.streakWeeks(data.workouts, goal, today, zone)
                item {
                    JimCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("Workouts per week", style = MaterialTheme.typography.titleMedium, color = Jim.text)
                                Text("Goal: $goal a week", style = MaterialTheme.typography.bodySmall, color = Jim.dim)
                            }
                            Stat("$streak", "week streak", Jim.fire)
                        }
                        Spacer(Modifier.height(12.dp))
                        BarChart(
                            weeks.map { it.second.toFloat() }, weeks.map { Dates.short(it.first).substringBefore(' ') },
                            Modifier.fillMaxWidth(), color = Jim.volt, highlight = weeks.size - 1, goal = goal.toFloat(),
                        )
                    }
                }
                item {
                    JimCard {
                        Text(Dates.month(today), style = MaterialTheme.typography.titleMedium, color = Jim.text)
                        Spacer(Modifier.height(10.dp))
                        MonthHeat(YearMonth.from(today), Stats.trainedDays(data.workouts, zone), today)
                    }
                }
                item {
                    val total = data.workouts.size
                    val volume = data.workouts.sumOf { com.shreyas.jim.core.Session.volumeKg(it) }
                    val hours = data.workouts.sumOf { (it.endedAt ?: it.startedAt) - it.startedAt } / 3_600_000.0
                    JimCard {
                        Text("All time", style = MaterialTheme.typography.titleMedium, color = Jim.text)
                        Spacer(Modifier.height(10.dp))
                        StatRow("$total" to "workouts", Fmt.volume(volume) to "lifted", Fmt.one(hours) to "hours")
                    }
                }
            }
        }
        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun MuscleBar(label: String, value: Double, avg: Double, top: Double) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = Jim.text, modifier = Modifier.width(84.dp))
        Box(Modifier.weight(1f).height(14.dp).clip(RoundedCornerShape(7.dp)).background(Jim.cardHigh)) {
            val color = when {
                value >= 10 -> Jim.volt
                value >= 5 -> Jim.steps
                value > 0 -> Jim.body
                else -> Jim.cardHigh
            }
            Box(Modifier.fillMaxHeight().fillMaxWidth((value / top).toFloat().coerceIn(0f, 1f)).clip(RoundedCornerShape(7.dp)).background(color))
        }
        Text(
            Fmt.one(value).removeSuffix(".0") + " (" + Fmt.one(avg).removeSuffix(".0") + ")",
            style = MaterialTheme.typography.labelSmall, color = Jim.dim, textAlign = TextAlign.End, modifier = Modifier.width(64.dp),
        )
    }
}

@Composable
fun ExerciseDetailScreen(id: String, data: AppData, nav: Nav) {
    val e = data.exercise(id)
    if (e == null) {
        androidx.compose.runtime.LaunchedEffect(id) { nav.back() }
        return
    }
    val sessions = remember(data.workouts.size, id) { Stats.sessionsWith(data.workouts, id) }
    val trend = remember(data.workouts.size, id) { Stats.exerciseTrend(data.workouts, e) }
    val bests = remember(data.workouts.size, id) { Strength.bests(data.workouts, id) }
    val planned = data.routines.flatMap { it.exercises }.firstOrNull { it.exerciseId == id }
    val sug = Strength.suggest(e, planned?.repMin ?: 8, planned?.repMax ?: 12, Strength.lastSession(data.workouts, id))

    Column(Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text(e.name) },
            navigationIcon = { IconButton(onClick = nav.back) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") } },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = Jim.bg),
            windowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),
        )
        LazyColumn(
            Modifier.fillMaxSize().testTag("exercise-detail"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item { Text("${e.primary.label}" + (if (e.secondary.isNotEmpty()) " + " + e.secondary.joinToString { it.label } else "") + " · ${e.equipment.label}", color = Jim.dim) }
            item { SeeForm(id, "detail-form") { nav.go(Screen.Form(id)) } }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    when (e.tracking) {
                        Tracking.WEIGHT_REPS -> {
                            BestTile("Heaviest", bests.heaviestKg?.let { Fmt.kg(it) + " kg" }, Modifier.weight(1f))
                            BestTile("Best est. 1RM", bests.bestE1rm?.let { Fmt.one(it).removeSuffix(".0") + " kg" }, Modifier.weight(1f))
                            BestTile("Best set", bests.bestSetVolume?.let { Fmt.volume(it) }, Modifier.weight(1f))
                        }
                        Tracking.REPS -> BestTile("Most reps", bests.mostReps?.toString(), Modifier.weight(1f))
                        Tracking.TIME -> BestTile("Longest hold", bests.longestSec?.let { "$it s" }, Modifier.weight(1f))
                        Tracking.CARDIO -> BestTile("Sessions", sessions.size.toString(), Modifier.weight(1f))
                    }
                }
            }
            if (sug != null) {
                item {
                    JimCard(color = Jim.cardHigh) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Bolt, null, tint = Jim.volt)
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text("Next time", style = MaterialTheme.typography.labelMedium, color = Jim.volt)
                                Text(sug.text, style = MaterialTheme.typography.bodyMedium, color = Jim.text)
                            }
                        }
                    }
                }
            }
            if (trend.size >= 2) {
                item {
                    JimCard {
                        Text(if (e.tracking == Tracking.WEIGHT_REPS) "Estimated 1-rep max" else "Best per session", style = MaterialTheme.typography.titleMedium, color = Jim.text)
                        Spacer(Modifier.height(10.dp))
                        LineChart(trend.map { it.value.toFloat() }, Modifier.fillMaxWidth().height(160.dp))
                        Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                            Text(Dates.day(trend.first().t), style = MaterialTheme.typography.labelSmall, color = Jim.faint, modifier = Modifier.weight(1f))
                            Text(Dates.day(trend.last().t), style = MaterialTheme.typography.labelSmall, color = Jim.faint)
                        }
                    }
                }
            }
            item { SectionHeader("Sessions") }
            items(sessions.take(30), key = { it.id }) { w ->
                JimCard(onClick = { nav.go(Screen.WorkoutDetail(w.id)) }) {
                    Text("${Dates.relative(w.startedAt)} · ${w.name}", style = MaterialTheme.typography.titleSmall, color = Jim.text)
                    Spacer(Modifier.height(4.dp))
                    val sets = w.exercises.filter { it.exerciseId == id }.flatMap { it.sets }.filter { it.done }
                    Text(
                        sets.joinToString("   ") { s ->
                            val base = when (e.tracking) {
                                Tracking.WEIGHT_REPS -> "${kgText(s.weightKg)}×${s.reps ?: "–"}"
                                Tracking.REPS -> "${s.reps ?: "–"}"
                                Tracking.TIME -> "${s.seconds ?: "–"}s"
                                Tracking.CARDIO -> "${(s.seconds ?: 0) / 60}min"
                            }
                            if (s.kind == SetKind.WARMUP) "($base)" else base
                        },
                        style = MaterialTheme.typography.bodyMedium, color = Jim.dim,
                    )
                }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun BestTile(label: String, value: String?, modifier: Modifier) {
    JimCard(modifier = modifier, padding = 12.dp) {
        Text(value ?: "–", style = MaterialTheme.typography.titleLarge, color = Jim.volt, maxLines = 1)
        Text(label, style = MaterialTheme.typography.labelSmall, color = Jim.dim)
    }
}
