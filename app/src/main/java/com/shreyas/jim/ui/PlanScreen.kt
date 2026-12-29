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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.ViewWeek
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shreyas.jim.Controller
import com.shreyas.jim.core.AppData
import com.shreyas.jim.core.Fmt
import com.shreyas.jim.core.PlannedExercise
import com.shreyas.jim.core.Routine
import com.shreyas.jim.core.Templates
import com.shreyas.jim.core.Tracking

private val dayNames = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")

@Composable
fun PlanScreen(data: AppData, c: Controller, nav: Nav) {
    var packs by remember { mutableStateOf(false) }
    LazyColumn(
        Modifier.fillMaxSize().testTag("plan"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item { ScreenTitle("Plan", "Your week and your routines") }
        item { SectionHeader("Your week") }
        item {
            JimCard(padding = 6.dp) {
                (1..7).forEach { day -> DayRow(day, data, c) }
            }
        }
        item { SectionHeader("Routines", "Add a split", onAction = { packs = true }) }
        itemsIndexed(data.routines, key = { _, r -> r.id }) { _, r ->
            val days = data.schedule.filterValues { it == r.id }.keys.sorted()
            val muscles = r.exercises.mapNotNull { data.exercise(it.exerciseId)?.primary }.distinct()
            JimCard(onClick = { nav.go(Screen.EditRoutine(r.id)) }, modifier = Modifier.testTag("routine-${r.name}")) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(r.name, style = MaterialTheme.typography.titleMedium, color = Jim.text)
                        Text(
                            "${r.exercises.size} exercises · ${r.exercises.sumOf { it.sets }} sets" +
                                if (muscles.isNotEmpty()) " · " + muscles.take(3).joinToString { it.label } else "",
                            style = MaterialTheme.typography.bodySmall, color = Jim.dim, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                    }
                    IconButton(onClick = { nav.startWorkout(r.id) }) {
                        Icon(Icons.Rounded.PlayArrow, "Start ${r.name}", tint = Jim.volt)
                    }
                }
                if (days.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        days.forEach { Pill(dayNames[it - 1].take(3), Jim.steps) }
                    }
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GhostButton("New routine", { nav.go(Screen.EditRoutine(c.newRoutine())) }, icon = Icons.Rounded.Add, tag = "new-routine", modifier = Modifier.weight(1f))
                GhostButton("Starter splits", { packs = true }, icon = Icons.Rounded.ViewWeek, modifier = Modifier.weight(1f))
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }

    if (packs) {
        AlertDialog(
            onDismissRequest = { packs = false },
            containerColor = Jim.surface,
            title = { Text("Starter splits") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Templates.packs.forEach { p ->
                        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Jim.card).padding(12.dp)) {
                            Text(p.name, style = MaterialTheme.typography.titleMedium, color = Jim.text)
                            Text(p.blurb, style = MaterialTheme.typography.bodySmall, color = Jim.dim)
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton(onClick = { c.installPack(p, setSchedule = true); packs = false }) { Text("Use as my week") }
                                TextButton(onClick = { c.installPack(p, setSchedule = false); packs = false }) { Text("Just add") }
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { packs = false }) { Text("Close") } },
        )
    }
}

@Composable
private fun DayRow(day: Int, data: AppData, c: Controller) {
    var open by remember { mutableStateOf(false) }
    val routine = data.routine(data.schedule[day])
    Box {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable { open = true }.padding(horizontal = 10.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(dayNames[day - 1], style = MaterialTheme.typography.bodyLarge, color = Jim.text, modifier = Modifier.width(110.dp))
            Spacer(Modifier.weight(1f))
            if (routine != null) Pill(routine.name, Jim.volt) else Text("Rest", style = MaterialTheme.typography.bodyMedium, color = Jim.faint)
            Icon(Icons.Rounded.KeyboardArrowDown, null, tint = Jim.faint)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(text = { Text("Rest day") }, onClick = { c.setDay(day, null); open = false })
            data.routines.forEach { r ->
                DropdownMenuItem(text = { Text(r.name) }, onClick = { c.setDay(day, r.id); open = false })
            }
        }
    }
}

@Composable
fun RoutineEditor(id: String, data: AppData, c: Controller, nav: Nav) {
    val routine = data.routine(id)
    if (routine == null) {
        androidx.compose.runtime.LaunchedEffect(id) { nav.back() }
        return
    }
    var picking by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var name by remember(id) { mutableStateOf(routine.name) }

    fun save(r: Routine) = c.saveRoutine(r)
    fun edit(i: Int, f: (PlannedExercise) -> PlannedExercise) =
        save(routine.copy(exercises = routine.exercises.mapIndexed { j, p -> if (j == i) f(p) else p }))

    Column(Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text("Edit routine") },
            navigationIcon = { IconButton(onClick = nav.back) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") } },
            actions = {
                IconButton(onClick = { c.duplicateRoutine(id) }) { Icon(Icons.Rounded.ContentCopy, "Duplicate", tint = Jim.dim) }
                IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Rounded.Delete, "Delete", tint = Jim.dim) }
            },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = Jim.bg),
            windowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),
        )
        LazyColumn(
            Modifier.weight(1f).testTag("routine-editor"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; if (it.isNotBlank()) save(routine.copy(name = it.trim())) },
                    label = { Text("Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Jim.volt, unfocusedBorderColor = Jim.line, focusedLabelColor = Jim.volt),
                )
            }
            if (routine.exercises.isEmpty()) {
                item { EmptyState(Icons.Rounded.Add, "No exercises yet", "Add the exercises you do on this day.") }
            }
            itemsIndexed(routine.exercises, key = { i, p -> "$i-${p.exerciseId}" }) { i, p ->
                val e = data.exercise(p.exerciseId)
                val unit = when (e?.tracking) {
                    Tracking.TIME -> "sec"
                    Tracking.CARDIO -> "min"
                    else -> "reps"
                }
                JimCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(e?.name ?: p.exerciseId, style = MaterialTheme.typography.titleMedium, color = Jim.text)
                            if (e != null) Text("${e.primary.label} · ${e.equipment.label}", style = MaterialTheme.typography.bodySmall, color = Jim.dim)
                            SeeForm(p.exerciseId, "plan-form-$i", Modifier.padding(top = 6.dp)) { nav.go(Screen.Form(p.exerciseId)) }
                        }
                        IconButton(onClick = {
                            if (i > 0) save(routine.copy(exercises = routine.exercises.toMutableList().apply { add(i - 1, removeAt(i)) }))
                        }) { Icon(Icons.Rounded.KeyboardArrowUp, "Move up", tint = Jim.dim) }
                        IconButton(onClick = {
                            if (i < routine.exercises.size - 1) save(routine.copy(exercises = routine.exercises.toMutableList().apply { add(i + 1, removeAt(i)) }))
                        }) { Icon(Icons.Rounded.KeyboardArrowDown, "Move down", tint = Jim.dim) }
                        IconButton(onClick = { save(routine.copy(exercises = routine.exercises.filterIndexed { j, _ -> j != i })) }) {
                            Icon(Icons.Rounded.Delete, "Remove", tint = Jim.dim)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Stepper("Sets", p.sets.toString(), { edit(i) { it.copy(sets = (it.sets - 1).coerceAtLeast(1)) } }, { edit(i) { it.copy(sets = (it.sets + 1).coerceAtMost(12)) } })
                        Stepper("Min $unit", p.repMin.toString(), { edit(i) { it.copy(repMin = (it.repMin - 1).coerceAtLeast(1)) } }, { edit(i) { it.copy(repMin = it.repMin + 1, repMax = maxOf(it.repMax, it.repMin + 1)) } })
                        Stepper("Max $unit", p.repMax.toString(), { edit(i) { it.copy(repMax = (it.repMax - 1).coerceAtLeast(it.repMin)) } }, { edit(i) { it.copy(repMax = it.repMax + 1) } })
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Rest between sets", style = MaterialTheme.typography.bodyMedium, color = Jim.dim, modifier = Modifier.weight(1f))
                        Stepper(null, Fmt.restClock(p.restSec), { edit(i) { it.copy(restSec = (it.restSec - 15).coerceAtLeast(0)) } }, { edit(i) { it.copy(restSec = (it.restSec + 15).coerceAtMost(600)) } })
                    }
                }
            }
            item {
                GhostButton("Add exercise", { picking = true }, icon = Icons.Rounded.Add, tag = "routine-add-exercise", modifier = Modifier.fillMaxWidth())
            }
            item { Spacer(Modifier.height(8.dp)) }
        }
        Box(Modifier.fillMaxWidth().background(Jim.bg).padding(16.dp)) {
            PrimaryButton(
                "Start ${routine.name}", { nav.startWorkout(id) }, icon = Icons.Rounded.PlayArrow, tag = "start-routine",
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    if (picking) {
        ExercisePicker(data, c, onPick = { exId ->
            picking = false
            val e = data.exercise(exId)
            val p = when (e?.tracking) {
                Tracking.TIME -> PlannedExercise(exId, 3, 30, 60, 60)
                Tracking.CARDIO -> PlannedExercise(exId, 1, 10, 20, 0)
                else -> PlannedExercise(exId, 3, 8, 12, data.settings.defaultRestSec)
            }
            save(routine.copy(exercises = routine.exercises + p))
        }, onDismiss = { picking = false })
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            containerColor = Jim.surface,
            title = { Text("Delete ${routine.name}?") },
            text = { Text("Past workouts stay in your history.") },
            confirmButton = { TextButton(onClick = { confirmDelete = false; nav.back(); c.deleteRoutine(id) }) { Text("Delete", color = Jim.heart) } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }
}
