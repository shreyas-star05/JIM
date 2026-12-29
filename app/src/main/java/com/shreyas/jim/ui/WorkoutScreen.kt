@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.shreyas.jim.ui

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shreyas.jim.Controller
import com.shreyas.jim.core.AppData
import com.shreyas.jim.core.Equipment
import com.shreyas.jim.core.Fmt
import com.shreyas.jim.core.Plates
import com.shreyas.jim.core.RestTimer
import com.shreyas.jim.core.Session
import com.shreyas.jim.core.SetKind
import com.shreyas.jim.core.Strength
import com.shreyas.jim.core.Tracking
import com.shreyas.jim.core.WorkExercise
import com.shreyas.jim.core.WorkSet
import com.shreyas.jim.core.Workout
import kotlinx.coroutines.delay
import kotlin.math.abs

@Composable
fun WorkoutScreen(data: AppData, c: Controller, nav: Nav) {
    val w = data.active
    if (w == null) {
        Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.Center) {
            EmptyState(Icons.Rounded.FitnessCenter, "No workout running", "Start one from Home or Plan.", "Back") { nav.back() }
        }
        return
    }
    val now = rememberNow(500)
    val view = LocalView.current
    val keepOn = data.settings.keepScreenOn
    DisposableEffect(keepOn) {
        view.keepScreenOn = keepOn
        onDispose { view.keepScreenOn = false }
    }
    var picking by remember { mutableStateOf(false) }
    var finishing by remember { mutableStateOf(false) }
    var discarding by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf(false) }
    var platesKg by remember { mutableStateOf<Double?>(null) }
    var restFor by remember { mutableStateOf<Int?>(null) }
    val prs = remember(w, data.workouts) { Strength.prsInWorkout(data.workouts, w) { data.exercise(it) } }

    Column(Modifier.fillMaxSize().testTag("workout")) {
        Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 12.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = nav.back) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = Jim.text) }
            Column(Modifier.weight(1f).clickable { renaming = true }) {
                Text(w.name, style = MaterialTheme.typography.titleLarge, color = Jim.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${Fmt.clock(now - w.startedAt)} · ${Session.doneSets(w)} of ${Session.totalSets(w)} sets", style = MaterialTheme.typography.bodySmall, color = Jim.volt)
            }
            PrimaryButton("Finish", { finishing = true }, tag = "finish")
        }
        LazyColumn(
            Modifier.weight(1f).imePadding().testTag("workout-list"),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (w.exercises.isEmpty()) {
                item { EmptyState(Icons.Rounded.FitnessCenter, "Empty workout", "Add your first exercise to start logging.") }
            }
            itemsIndexed(w.exercises, key = { _, x -> x.id }) { exIdx, x ->
                ExerciseBlock(
                    data = data, w = w, exIdx = exIdx, x = x, prs = prs, c = c,
                    onPlates = { platesKg = it },
                    onRest = { restFor = exIdx },
                    onHistory = { nav.go(Screen.ExerciseDetail(x.exerciseId)) },
                    onForm = { nav.go(Screen.Form(x.exerciseId)) },
                )
            }
            item {
                GhostButton("Add exercise", { picking = true }, icon = Icons.Rounded.Add, tag = "workout-add-exercise", modifier = Modifier.fillMaxWidth())
            }
            item {
                OutlinedTextField(
                    value = w.note, onValueChange = { c.workoutNote(it) },
                    label = { Text("Notes (how it felt, niggles…)") },
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Jim.volt, unfocusedBorderColor = Jim.line, focusedLabelColor = Jim.volt),
                )
            }
            item {
                TextButton(onClick = { discarding = true }, modifier = Modifier.fillMaxWidth()) { Text("Discard workout", color = Jim.heart) }
            }
            item { Spacer(Modifier.height(8.dp)) }
        }
        w.rest?.let { RestBar(it, now, c) }
    }

    if (picking) {
        ExercisePicker(data, c, onPick = { id -> picking = false; c.addExercise(id) }, onDismiss = { picking = false })
    }
    platesKg?.let { kg ->
        val load = Plates.load(kg, data.settings.barKg)
        AlertDialog(
            onDismissRequest = { platesKg = null },
            containerColor = Jim.surface,
            title = { Text("Plates for ${Fmt.kg(kg)} kg") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("${Fmt.kg(data.settings.barKg)} kg bar. On each side:", color = Jim.dim)
                    if (load.perSide.isEmpty()) Text("Just the bar.", color = Jim.text)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        load.perSide.forEach { Pill(Fmt.kg(it) + " kg", Jim.volt, filled = true) }
                    }
                    if (abs(load.leftoverKg) > 0.01) Text("Closest you can load is ${Fmt.kg(load.totalKg)} kg.", color = Jim.body)
                }
            },
            confirmButton = { TextButton(onClick = { platesKg = null }) { Text("OK") } },
        )
    }
    restFor?.let { exIdx ->
        val x = w.exercises.getOrNull(exIdx)
        if (x == null) {
            restFor = null
        } else {
            AlertDialog(
                onDismissRequest = { restFor = null },
                containerColor = Jim.surface,
                title = { Text("Rest between sets") },
                text = {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                        Stepper(null, Fmt.restClock(x.restSec), { c.setExerciseRest(exIdx, x.restSec - 15) }, { c.setExerciseRest(exIdx, x.restSec + 15) })
                    }
                },
                confirmButton = { TextButton(onClick = { restFor = null }) { Text("Done") } },
            )
        }
    }
    if (renaming) {
        var name by remember { mutableStateOf(w.name) }
        AlertDialog(
            onDismissRequest = { renaming = false },
            containerColor = Jim.surface,
            title = { Text("Workout name") },
            text = { OutlinedTextField(value = name, onValueChange = { name = it }, singleLine = true) },
            confirmButton = { TextButton(onClick = { c.renameWorkout(name); renaming = false }) { Text("Save") } },
            dismissButton = { TextButton(onClick = { renaming = false }) { Text("Cancel") } },
        )
    }
    if (finishing) {
        val done = Session.doneSets(w)
        AlertDialog(
            onDismissRequest = { finishing = false },
            containerColor = Jim.surface,
            title = { Text(if (done > 0) "Finish workout?" else "Nothing logged yet") },
            text = {
                Text(
                    if (done > 0) "$done sets done in ${Fmt.minutes(now - w.startedAt)}. Sets you didn't tick are dropped. JIM will then fetch your watch's heart rate."
                    else "No set is ticked, so finishing now discards this workout.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    finishing = false
                    val id = c.finishWorkout()
                    if (id != null) nav.replace(Screen.WorkoutDetail(id, justFinished = true)) else nav.back()
                }, modifier = Modifier.testTag("confirm-finish")) { Text(if (done > 0) "Finish" else "Discard", color = Jim.volt) }
            },
            dismissButton = { TextButton(onClick = { finishing = false }) { Text("Keep going") } },
        )
    }
    if (discarding) {
        AlertDialog(
            onDismissRequest = { discarding = false },
            containerColor = Jim.surface,
            title = { Text("Discard this workout?") },
            text = { Text("Nothing from it will be saved.") },
            confirmButton = { TextButton(onClick = { discarding = false; c.discardWorkout(); nav.back() }) { Text("Discard", color = Jim.heart) } },
            dismissButton = { TextButton(onClick = { discarding = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun ExerciseBlock(
    data: AppData,
    w: Workout,
    exIdx: Int,
    x: WorkExercise,
    prs: Map<String, List<Strength.PrType>>,
    c: Controller,
    onPlates: (Double) -> Unit,
    onRest: () -> Unit,
    onHistory: () -> Unit,
    onForm: () -> Unit,
) {
    val e = data.exercise(x.exerciseId)
    val tracking = e?.tracking ?: Tracking.WEIGHT_REPS
    val last = remember(data.workouts, x.exerciseId) { Strength.lastSession(data.workouts, x.exerciseId, w.startedAt) }
    val sug = remember(last, x.repMin, x.repMax) { e?.let { Strength.suggest(it, x.repMin ?: 8, x.repMax ?: 12, last) } }
    var menu by remember { mutableStateOf(false) }
    val barbell = e != null && e.equipment in setOf(Equipment.BARBELL, Equipment.SMITH, Equipment.EZ_BAR)
    val unit = when (tracking) {
        Tracking.TIME -> "s"
        Tracking.CARDIO -> " min"
        else -> ""
    }

    JimCard(padding = 12.dp, modifier = Modifier.testTag("exercise-$exIdx")) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(start = 4.dp)) {
                Text(e?.name ?: x.exerciseId, style = MaterialTheme.typography.titleMedium, color = Jim.text)
                val target = if (x.repMin != null && x.repMax != null) "${x.sets.size} × ${x.repMin}-${x.repMax}$unit" else "${x.sets.size} sets"
                Text(
                    target + if (x.restSec > 0) " · rest ${Fmt.restClock(x.restSec)}" else "",
                    style = MaterialTheme.typography.bodySmall, color = Jim.dim,
                    modifier = Modifier.clickable(onClick = onRest),
                )
            }
            SeeForm(x.exerciseId, "form-$exIdx", onClick = onForm)
            Box {
                IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreVert, "Exercise options", tint = Jim.dim) }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    if (barbell) {
                        val kg = x.sets.firstOrNull { !it.done }?.weightKg ?: x.sets.lastOrNull()?.weightKg ?: data.settings.barKg
                        DropdownMenuItem(text = { Text("Plate calculator") }, onClick = { menu = false; onPlates(kg) })
                    }
                    DropdownMenuItem(text = { Text("Rest time") }, onClick = { menu = false; onRest() })
                    DropdownMenuItem(text = { Text("Past sessions") }, onClick = { menu = false; onHistory() })
                    if (exIdx > 0) DropdownMenuItem(text = { Text("Move up") }, onClick = { menu = false; c.moveExercise(exIdx, exIdx - 1) })
                    if (exIdx < w.exercises.size - 1) DropdownMenuItem(text = { Text("Move down") }, onClick = { menu = false; c.moveExercise(exIdx, exIdx + 1) })
                    DropdownMenuItem(text = { Text("Remove exercise", color = Jim.heart) }, onClick = { menu = false; c.removeExercise(exIdx) })
                }
            }
        }
        if (sug != null) {
            Row(Modifier.padding(start = 4.dp, top = 6.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Bolt, null, tint = Jim.volt, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(sug.text, style = MaterialTheme.typography.bodySmall, color = Jim.volt)
            }
        }
        Spacer(Modifier.height(8.dp))
        val (c1, c2) = when (tracking) {
            Tracking.WEIGHT_REPS -> "KG" to "REPS"
            Tracking.REPS -> "+KG" to "REPS"
            Tracking.TIME -> "SEC" to ""
            Tracking.CARDIO -> "MIN" to "KM"
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("SET", style = MaterialTheme.typography.labelSmall, color = Jim.faint, modifier = Modifier.width(36.dp))
            Text("LAST TIME", style = MaterialTheme.typography.labelSmall, color = Jim.faint, modifier = Modifier.weight(1f))
            Text(c1, style = MaterialTheme.typography.labelSmall, color = Jim.faint, modifier = Modifier.width(72.dp))
            Spacer(Modifier.width(6.dp))
            Text(c2, style = MaterialTheme.typography.labelSmall, color = Jim.faint, modifier = Modifier.width(56.dp))
            Spacer(Modifier.width(48.dp))
        }
        var number = 0
        x.sets.forEachIndexed { setIdx, s ->
            if (s.kind != SetKind.WARMUP) number++
            SetRow(exIdx, setIdx, number, s, tracking, last.getOrNull(setIdx), prs[s.id], c)
        }
        TextButton(onClick = { c.addSet(exIdx) }, modifier = Modifier.testTag("add-set-$exIdx")) {
            Icon(Icons.Rounded.Add, null, tint = Jim.volt, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(4.dp))
            Text("Add set", color = Jim.volt)
        }
    }
}

private fun prevText(p: WorkSet?, tracking: Tracking): String {
    if (p == null) return "–"
    return when (tracking) {
        Tracking.WEIGHT_REPS -> "${kgText(p.weightKg)} × ${p.reps ?: "–"}"
        Tracking.REPS -> (p.weightKg?.takeIf { it > 0 }?.let { "+${Fmt.kg(it)} × " } ?: "") + "${p.reps ?: "–"}"
        Tracking.TIME -> "${p.seconds ?: "–"} s"
        Tracking.CARDIO -> "${(p.seconds ?: 0) / 60} min" + (p.distanceKm?.let { " · ${Fmt.kg(it)} km" } ?: "")
    }
}

@Composable
private fun SetRow(
    exIdx: Int,
    setIdx: Int,
    number: Int,
    s: WorkSet,
    tracking: Tracking,
    prev: WorkSet?,
    prs: List<Strength.PrType>?,
    c: Controller,
) {
    var kindMenu by remember { mutableStateOf(false) }
    val edit: ((WorkSet) -> WorkSet) -> Unit = { f -> c.editSet(exIdx, setIdx, f) }
    Column {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                .background(if (s.done) Jim.volt.copy(alpha = 0.09f) else Color.Transparent)
                .padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.width(36.dp)) {
                Box(
                    Modifier.size(28.dp).clip(CircleShape).background(Jim.cardHigh).clickable { kindMenu = true }.testTag("kind-$exIdx-$setIdx"),
                    contentAlignment = Alignment.Center,
                ) {
                    val label = if (s.kind == SetKind.NORMAL) number.toString() else s.kind.short
                    val color = when (s.kind) {
                        SetKind.WARMUP -> Jim.body
                        SetKind.DROP -> Jim.sleep
                        SetKind.FAILURE -> Jim.heart
                        SetKind.NORMAL -> Jim.text
                    }
                    Text(label, color = color, style = MaterialTheme.typography.labelLarge)
                }
                DropdownMenu(expanded = kindMenu, onDismissRequest = { kindMenu = false }) {
                    SetKind.entries.forEach { k ->
                        DropdownMenuItem(text = { Text(k.label) }, onClick = { kindMenu = false; edit { it.copy(kind = k) } })
                    }
                    DropdownMenuItem(text = { Text("Delete set", color = Jim.heart) }, onClick = { kindMenu = false; c.removeSet(exIdx, setIdx) })
                }
            }
            Text(prevText(prev, tracking), style = MaterialTheme.typography.bodySmall, color = Jim.faint, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            when (tracking) {
                Tracking.WEIGHT_REPS, Tracking.REPS -> {
                    NumberBox(
                        s.weightKg, { v -> edit { it.copy(weightKg = v) } }, decimals = true, modifier = Modifier.width(72.dp),
                        placeholder = if (tracking == Tracking.REPS) "+0" else "kg", highlight = s.done, tag = "kg-$exIdx-$setIdx",
                    )
                    Spacer(Modifier.width(6.dp))
                    NumberBox(
                        s.reps?.toDouble(), { v -> edit { it.copy(reps = v?.toInt()) } }, decimals = false, modifier = Modifier.width(56.dp),
                        highlight = s.done, tag = "reps-$exIdx-$setIdx",
                    )
                }
                Tracking.TIME -> {
                    NumberBox(
                        s.seconds?.toDouble(), { v -> edit { it.copy(seconds = v?.toInt()) } }, decimals = false, modifier = Modifier.width(72.dp),
                        placeholder = "sec", highlight = s.done,
                    )
                    Spacer(Modifier.width(62.dp))
                }
                Tracking.CARDIO -> {
                    NumberBox(
                        s.seconds?.let { it / 60.0 }, { v -> edit { it.copy(seconds = v?.let { m -> (m * 60).toInt() }) } }, decimals = true,
                        modifier = Modifier.width(72.dp), placeholder = "min", highlight = s.done,
                    )
                    Spacer(Modifier.width(6.dp))
                    NumberBox(
                        s.distanceKm, { v -> edit { it.copy(distanceKm = v) } }, decimals = true, modifier = Modifier.width(56.dp),
                        placeholder = "km", highlight = s.done,
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            Box(
                Modifier.size(40.dp).clip(RoundedCornerShape(12.dp))
                    .background(if (s.done) Jim.volt else Jim.cardHigh)
                    .clickable { if (s.done) c.undoSet(exIdx, setIdx) else c.completeSet(exIdx, setIdx) }
                    .testTag("done-$exIdx-$setIdx"),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Check, if (s.done) "Undo set" else "Set done", tint = if (s.done) Jim.onVolt else Jim.dim)
            }
        }
        if (!prs.isNullOrEmpty() || s.hrAvg != null) {
            Row(Modifier.padding(start = 40.dp, top = 2.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                prs?.forEach { p ->
                    Icon(Icons.Rounded.EmojiEvents, null, tint = Jim.gold, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(3.dp))
                    Text(p.label, style = MaterialTheme.typography.labelSmall, color = Jim.gold)
                    Spacer(Modifier.width(10.dp))
                }
                s.hrAvg?.let {
                    Icon(Icons.Rounded.Favorite, null, tint = Jim.heart, modifier = Modifier.size(12.dp))
                    Spacer(Modifier.width(3.dp))
                    Text("$it bpm" + (s.hrMax?.let { m -> " · max $m" } ?: ""), style = MaterialTheme.typography.labelSmall, color = Jim.heart)
                }
            }
        }
    }
}

@Composable
private fun RestBar(rest: RestTimer, now: Long, c: Controller) {
    val total = (rest.endsAt - rest.startedAt).coerceAtLeast(1)
    val left = (rest.endsAt - now).coerceIn(0, total)
    // Backup in case the background service isn't running: clear a finished rest quietly.
    LaunchedEffect(rest.id, left == 0L) {
        if (left == 0L) {
            delay(2_000)
            c.restEnded(rest.id, rest.endsAt)
        }
    }
    Column(Modifier.fillMaxWidth().background(Jim.cardHigh).padding(horizontal = 16.dp, vertical = 12.dp).testTag("rest-bar")) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(if (left > 0) "REST" else "GO!", style = MaterialTheme.typography.labelMedium, color = Jim.volt)
                Text(Fmt.clock(left + 999), color = Jim.text, fontSize = 34.sp, fontWeight = FontWeight.Black)
                Text(rest.label, style = MaterialTheme.typography.bodySmall, color = Jim.dim, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            GhostButton("−15", { c.adjustRest(-15) })
            Spacer(Modifier.width(6.dp))
            GhostButton("+15", { c.adjustRest(15) })
            Spacer(Modifier.width(6.dp))
            PrimaryButton("Skip", { c.skipRest() }, tag = "skip-rest")
        }
        Spacer(Modifier.height(10.dp))
        LinearProgressIndicator(
            progress = { 1f - left.toFloat() / total },
            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
            color = Jim.volt,
            trackColor = Jim.card,
        )
    }
}
