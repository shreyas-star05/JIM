@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.shreyas.jim.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.shreyas.jim.Controller
import com.shreyas.jim.core.AppData
import com.shreyas.jim.core.Equipment
import com.shreyas.jim.core.Exercise
import com.shreyas.jim.core.Library
import com.shreyas.jim.core.Muscle
import com.shreyas.jim.core.Stats
import com.shreyas.jim.core.Tracking

/** Full-screen exercise search: recent first, then everything, filterable by muscle. */
@Composable
fun ExercisePicker(data: AppData, c: Controller, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    var query by remember { mutableStateOf("") }
    var muscle by remember { mutableStateOf<Muscle?>(null) }
    var creating by remember { mutableStateOf(false) }
    val all = remember(data.customExercises) { data.allExercises() }
    val recent = remember(data.workouts) { Stats.exercisesDone(data.workouts).take(8).mapNotNull { data.exercise(it.first) } }
    val results = remember(query, muscle, all) { Library.search(all, query, muscle) }
    var form by remember { mutableStateOf<Exercise?>(null) }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = Jim.bg) {
            Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
                Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 12.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, "Close", tint = Jim.text) }
                    Text("Add exercise", style = MaterialTheme.typography.titleLarge, color = Jim.text, modifier = Modifier.weight(1f))
                    TextButton(onClick = { creating = true }) { Text("Custom", color = Jim.volt) }
                }
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search: bench, curl, cable…") },
                    leadingIcon = { Icon(Icons.Rounded.Search, null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).testTag("exercise-search"),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Jim.volt, unfocusedBorderColor = Jim.line),
                )
                Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = muscle == null, onClick = { muscle = null }, label = { Text("All") },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Jim.volt, selectedLabelColor = Jim.onVolt),
                    )
                    Muscle.entries.forEach { m ->
                        FilterChip(
                            selected = muscle == m, onClick = { muscle = if (muscle == m) null else m }, label = { Text(m.label) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Jim.volt, selectedLabelColor = Jim.onVolt),
                        )
                    }
                }
                LazyColumn(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (query.isBlank() && muscle == null && recent.isNotEmpty()) {
                        item { SectionHeader("Recent") }
                        items(recent, key = { "r-" + it.id }) { e -> ExerciseRow(e, onForm = { form = e }) { onPick(e.id) } }
                        item { SectionHeader("All exercises") }
                    }
                    items(results, key = { "a-" + it.id }) { e -> ExerciseRow(e, onForm = { form = e }) { onPick(e.id) } }
                    if (results.isEmpty()) {
                        item {
                            EmptyState(Icons.Rounded.Search, "Nothing found", "Make it a custom exercise instead.", "Create \"${query.trim()}\"") { creating = true }
                        }
                    }
                }
            }
        }
    }

    form?.let { e -> FormDialog(e.id, e.name) { form = null } }
    if (creating) {
        CustomExerciseDialog(
            initialName = query.trim(),
            onCreate = { name, m, eq, tr -> creating = false; onPick(c.addCustomExercise(name, m, eq, tr)) },
            onDismiss = { creating = false },
        )
    }
}

@Composable
private fun ExerciseRow(e: Exercise, onForm: () -> Unit, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Jim.card).clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp).testTag("pick-${e.id}"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(e.name, style = MaterialTheme.typography.bodyLarge, color = Jim.text)
            Text("${e.primary.label} · ${e.equipment.label}" + if (e.custom) " · custom" else "", style = MaterialTheme.typography.bodySmall, color = Jim.dim)
        }
        SeeForm(e.id, "pick-form-${e.id}", onClick = onForm)
        Spacer(Modifier.width(10.dp))
        Icon(Icons.Rounded.Add, null, tint = Jim.volt)
    }
}

@Composable
private fun CustomExerciseDialog(initialName: String, onCreate: (String, Muscle, Equipment, Tracking) -> Unit, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf(initialName) }
    var muscle by remember { mutableStateOf(Muscle.CHEST) }
    var equipment by remember { mutableStateOf(Equipment.MACHINE) }
    var tracking by remember { mutableStateOf(Tracking.WEIGHT_REPS) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Jim.surface,
        title = { Text("Custom exercise") },
        text = {
            LazyColumn(Modifier.height(420.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
                item { Text("Main muscle", style = MaterialTheme.typography.labelLarge, color = Jim.dim) }
                item {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Muscle.entries.forEach { m -> FilterChip(selected = muscle == m, onClick = { muscle = m }, label = { Text(m.label) }) }
                    }
                }
                item { Text("Equipment", style = MaterialTheme.typography.labelLarge, color = Jim.dim) }
                item {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Equipment.entries.forEach { q -> FilterChip(selected = equipment == q, onClick = { equipment = q }, label = { Text(q.label) }) }
                    }
                }
                item { Text("You log", style = MaterialTheme.typography.labelLarge, color = Jim.dim) }
                item {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            Tracking.WEIGHT_REPS to "Weight × reps", Tracking.REPS to "Reps only",
                            Tracking.TIME to "Time held", Tracking.CARDIO to "Cardio minutes",
                        ).forEach { (t, label) -> FilterChip(selected = tracking == t, onClick = { tracking = t }, label = { Text(label) }) }
                    }
                }
                item { Spacer(Modifier.height(4.dp)) }
            }
        },
        confirmButton = {
            TextButton(onClick = { if (name.isNotBlank()) onCreate(name, muscle, equipment, tracking) }, enabled = name.isNotBlank()) { Text("Create") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
