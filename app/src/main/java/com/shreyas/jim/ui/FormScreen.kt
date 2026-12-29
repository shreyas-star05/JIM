@file:OptIn(ExperimentalLayoutApi::class)

package com.shreyas.jim.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.talktofit.exerciseplayer.Exercise
import app.talktofit.exerciseplayer.ExercisePlayer
import app.talktofit.exerciseplayer.ExerciseTheme
import com.shreyas.jim.core.AppData
import com.shreyas.jim.data.Forms
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** "See form", shown only for exercises that have a demo. */
@Composable
fun SeeForm(exerciseId: String, tag: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val ctx = LocalContext.current
    if (!remember(exerciseId) { Forms.has(ctx, exerciseId) }) return
    Row(
        modifier.clip(RoundedCornerShape(10.dp)).background(Jim.volt.copy(alpha = 0.12f)).clickable(onClick = onClick).testTag(tag)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.ViewInAr, null, tint = Jim.volt, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(5.dp))
        Text("See form", style = MaterialTheme.typography.labelMedium, color = Jim.volt, maxLines = 1, softWrap = false)
    }
}

@Composable
fun FormScreen(id: String, data: AppData, nav: Nav) {
    FormContent(id, data.exercise(id)?.name ?: "Form", keepOn = data.settings.keepScreenOn, onBack = nav.back)
}

/** Over the exercise picker, which is a dialog itself. */
@Composable
fun FormDialog(id: String, name: String, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = Jim.bg) {
            Box(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) { FormContent(id, name, keepOn = false, onBack = onDismiss) }
        }
    }
}

@Composable
private fun FormContent(id: String, name: String, keepOn: Boolean, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val view = LocalView.current
    DisposableEffect(keepOn) {
        view.keepScreenOn = keepOn
        onDispose { view.keepScreenOn = false }
    }
    // null while it loads
    val found by produceState<Result<Exercise?>?>(null, id) { value = withContext(Dispatchers.IO) { runCatching { Forms.demo(ctx, id) } } }
    var failed by remember(id) { mutableStateOf(false) }
    var playing by rememberSaveable { mutableStateOf(true) }
    var speed by rememberSaveable { mutableIntStateOf(0) }
    var muscle by remember(id) { mutableIntStateOf(0) }
    var mistake by remember(id) { mutableStateOf<Exercise.Mistake?>(null) }
    var wrong by remember(id) { mutableStateOf(true) }
    val demo = found?.getOrNull()

    Column(Modifier.fillMaxSize().testTag("form")) {
        Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 16.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("form-back")) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = Jim.text) }
            Column(Modifier.weight(1f)) {
                Text(name, style = MaterialTheme.typography.titleLarge, color = Jim.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (demo != null && !sameName(name, demo.name)) Text("Shown: ${demo.name}", style = MaterialTheme.typography.bodySmall, color = Jim.dim, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Box(Modifier.fillMaxWidth().weight(1f).background(Jim.bg), contentAlignment = Alignment.Center) {
            when {
                failed || found?.isFailure == true || (found != null && demo == null) ->
                    EmptyState(Icons.Rounded.ViewInAr, "The 3D demo can’t play here", "This phone couldn’t draw it. Your workout isn’t affected.", "Back", onBack)
                demo == null -> CircularProgressIndicator(color = Jim.volt)
                else -> {
                    ExercisePlayer(
                        demo, Forms.library(ctx), Modifier.fillMaxSize().testTag("form-player"),
                        playing = playing, speed = SPEEDS[speed].second, mistake = mistake, wrong = wrong, muscle = muscle,
                        theme = ExerciseTheme.DARK, accent = Jim.volt, onMuscle = { muscle = it }, onError = { failed = true },
                    )
                    val m = mistake
                    if (m != null) Row(
                        Modifier.align(Alignment.TopCenter).padding(top = 10.dp).clip(RoundedCornerShape(50)).background(if (wrong) Jim.heart else Jim.volt).padding(horizontal = 14.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(if (wrong) Icons.Rounded.Close else Icons.Rounded.Check, null, tint = Jim.onVolt, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (wrong) m.label else "Right form", style = MaterialTheme.typography.labelLarge, color = Jim.onVolt)
                    }
                    Text("Drag to turn, pinch to zoom", style = MaterialTheme.typography.labelSmall, color = Jim.dim, modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 8.dp))
                }
            }
        }
        if (demo != null && !failed) Column(
            Modifier.fillMaxWidth().background(Jim.surface).padding(horizontal = 16.dp, vertical = 12.dp).weight(0.72f, fill = false).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(44.dp).clip(CircleShape).background(Jim.volt).clickable { playing = !playing }.testTag("form-play"), contentAlignment = Alignment.Center,
                ) { Icon(if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, if (playing) "Pause" else "Play", tint = Jim.onVolt) }
                Spacer(Modifier.width(12.dp))
                Box(Modifier.weight(1f)) { Segments(SPEEDS.map { it.first }, speed, { speed = it }, "form-speed") }
            }
            if (demo.muscles.isNotEmpty()) Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Jim.volt, selectedLabelColor = Jim.onVolt)
                FilterChip(selected = muscle == 0, onClick = { muscle = 0 }, label = { Text("All muscles") }, colors = colors)
                demo.muscles.forEachIndexed { i, m ->
                    FilterChip(selected = muscle == i + 1, onClick = { muscle = if (muscle == i + 1) 0 else i + 1 }, label = { Text(m.name) }, colors = colors, modifier = Modifier.testTag("form-muscle-$i"))
                }
            }
            if (demo.mistakes.isNotEmpty()) Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Common mistakes", style = MaterialTheme.typography.titleSmall, color = Jim.text)
                demo.mistakes.forEachIndexed { i, m ->
                    val on = mistake == m
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(if (on) Jim.cardHigh else Jim.card).clickable {
                            if (on) mistake = null else { mistake = m; wrong = true; muscle = 0 }
                        }.testTag("form-mistake-$i").padding(horizontal = 14.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(m.label, style = MaterialTheme.typography.bodyMedium, color = if (on) Jim.text else Jim.dim, modifier = Modifier.weight(1f))
                        Text(if (on) "Close" else "Show", style = MaterialTheme.typography.labelMedium, color = if (on) Jim.dim else Jim.volt)
                    }
                }
                if (mistake != null) Segments(listOf("Wrong", "Right"), if (wrong) 0 else 1, { wrong = it == 0 }, "form-wrong")
            }
            Text("3D by TalktoFit 3D Exercises and gym3d, MIT licence. A guide, not medical advice.", style = MaterialTheme.typography.labelSmall, color = Jim.faint)
        }
    }
}

private val SPEEDS = listOf("Normal" to 1f, "Half" to 0.5f, "Slow" to 0.25f)

/** "Push-up" and "Push Up" are the same exercise; "Dumbbell Romanian Deadlift" and "Dumbbell Stiff Leg Deadlift" aren't. */
private fun sameName(a: String, b: String): Boolean {
    fun words(s: String) = s.lowercase().split(Regex("[^a-z0-9]+")).map { it.removeSuffix("s") }.filter { it.isNotEmpty() && it !in setOf("barbell", "dumbbell", "machine", "cable", "lever") }.toSet()
    val x = words(a); val y = words(b)
    return x == y || x.joinToString("") == y.joinToString("")
}
