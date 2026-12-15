@file:OptIn(ExperimentalMaterial3Api::class)

package com.shreyas.jim.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shreyas.jim.core.Fmt
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

// ---------------- time ----------------

/** The current time, refreshed every [periodMs]. */
@Composable
fun rememberNow(periodMs: Long = 1_000L): Long {
    val now by produceState(System.currentTimeMillis(), periodMs) {
        while (true) {
            value = System.currentTimeMillis()
            delay(periodMs)
        }
    }
    return now
}

object Dates {
    private val zone: ZoneId get() = ZoneId.systemDefault()
    private val dayFmt = DateTimeFormatter.ofPattern("EEE, d MMM", Locale.ENGLISH)
    private val dayYearFmt = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)
    private val timeFmt = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH)
    private val monthFmt = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH)
    private val shortFmt = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)

    fun date(t: Long): LocalDate = Instant.ofEpochMilli(t).atZone(zone).toLocalDate()
    fun day(t: Long): String = dayFmt.format(Instant.ofEpochMilli(t).atZone(zone))
    fun dayYear(t: Long): String = dayYearFmt.format(Instant.ofEpochMilli(t).atZone(zone))
    fun time(t: Long): String = timeFmt.format(Instant.ofEpochMilli(t).atZone(zone))
    fun month(d: LocalDate): String = monthFmt.format(d)
    fun short(d: LocalDate): String = shortFmt.format(d)

    fun relative(t: Long, now: Long = System.currentTimeMillis()): String {
        val d = date(t)
        val today = date(now)
        return when (d) {
            today -> "Today"
            today.minusDays(1) -> "Yesterday"
            else -> if (today.toEpochDay() - d.toEpochDay() < 7) d.dayOfWeek.getDisplayName(java.time.format.TextStyle.FULL, Locale.ENGLISH) else day(t)
        }
    }

    fun ago(t: Long, now: Long = System.currentTimeMillis()): String {
        val min = (now - t) / 60_000
        return when {
            min < 1 -> "just now"
            min < 60 -> "$min min ago"
            min < 24 * 60 -> "${min / 60} h ago"
            else -> "${min / (24 * 60)} d ago"
        }
    }

    fun greeting(now: Long = System.currentTimeMillis()): String {
        val h = Instant.ofEpochMilli(now).atZone(zone).hour
        return when (h) {
            in 4..11 -> "Good morning"
            in 12..16 -> "Good afternoon"
            else -> "Good evening"
        }
    }
}

// ---------------- building blocks ----------------

@Composable
fun JimCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    color: Color = Jim.card,
    padding: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(20.dp)
    val m = modifier.fillMaxWidth().clip(shape).let { if (onClick != null) it.clickable(onClick = onClick) else it }
    Surface(modifier = m, shape = shape, color = color, border = BorderStroke(1.dp, Jim.line.copy(alpha = 0.6f))) {
        Column(Modifier.padding(padding), content = content)
    }
}

@Composable
fun ScreenTitle(title: String, subtitle: String? = null, trailing: @Composable RowScope.() -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.headlineLarge, color = Jim.text)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = Jim.dim)
        }
        trailing()
    }
}

@Composable
fun SectionHeader(title: String, action: String? = null, onAction: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title.uppercase(Locale.ENGLISH), style = MaterialTheme.typography.labelLarge, color = Jim.dim, letterSpacing = 1.2.sp, modifier = Modifier.weight(1f))
        if (action != null && onAction != null) {
            TextButton(onClick = onAction, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)) {
                Text(action, color = Jim.volt)
            }
        }
    }
}

@Composable
fun Pill(text: String, color: Color = Jim.volt, filled: Boolean = false, modifier: Modifier = Modifier) {
    Box(
        modifier
            .clip(RoundedCornerShape(50))
            .background(if (filled) color else color.copy(alpha = 0.14f))
            .padding(horizontal = 10.dp, vertical = 3.dp),
    ) {
        Text(text, color = if (filled) Jim.onVolt else color, style = MaterialTheme.typography.labelMedium, maxLines = 1)
    }
}

@Composable
fun IconBadge(icon: ImageVector, color: Color, size: Dp = 36.dp) {
    Box(
        Modifier.size(size).clip(CircleShape).background(color.copy(alpha = 0.16f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(size * 0.55f))
    }
}

/** A small stat: coloured icon, big value, label underneath. */
@Composable
fun Tile(
    icon: ImageVector,
    color: Color,
    label: String,
    value: String,
    unit: String = "",
    sub: String? = null,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    JimCard(modifier = modifier, onClick = onClick, padding = 14.dp) {
        IconBadge(icon, color, 32.dp)
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(value, style = MaterialTheme.typography.headlineSmall, color = Jim.text, maxLines = 1)
            if (unit.isNotEmpty()) {
                Spacer(Modifier.width(4.dp))
                Text(unit, style = MaterialTheme.typography.bodySmall, color = Jim.dim, modifier = Modifier.padding(bottom = 3.dp))
            }
        }
        Text(label, style = MaterialTheme.typography.bodySmall, color = Jim.dim, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (sub != null) Text(sub, style = MaterialTheme.typography.labelSmall, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** One labelled number in a row of stats. */
@Composable
fun Stat(value: String, label: String, color: Color = Jim.text, modifier: Modifier = Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleLarge, color = color, maxLines = 1)
        Text(label, style = MaterialTheme.typography.labelSmall, color = Jim.dim, maxLines = 1)
    }
}

@Composable
fun StatRow(vararg stats: Pair<String, String>) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
        for ((v, l) in stats) Stat(v, l, modifier = Modifier.weight(1f))
    }
}

/** − value + control. */
@Composable
fun Stepper(label: String?, value: String, onMinus: () -> Unit, onPlus: () -> Unit, modifier: Modifier = Modifier, tag: String? = null) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        if (label != null) Text(label, style = MaterialTheme.typography.labelSmall, color = Jim.dim)
        Row(
            Modifier.clip(RoundedCornerShape(12.dp)).background(Jim.cardHigh),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StepButton("−", onMinus, tag?.let { "$it-minus" })
            Text(value, style = NumberStyle, color = Jim.text, textAlign = TextAlign.Center, modifier = Modifier.widthIn(min = 44.dp))
            StepButton("+", onPlus, tag?.let { "$it-plus" })
        }
    }
}

@Composable
private fun StepButton(sign: String, onClick: () -> Unit, tag: String?) {
    Box(
        Modifier.size(36.dp).clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).let { if (tag != null) it.testTag(tag) else it },
        contentAlignment = Alignment.Center,
    ) {
        Text(sign, color = Jim.volt, fontSize = 20.sp, fontWeight = FontWeight.Bold)
    }
}

/** Compact number box for set rows. Keeps what you type while it's still a valid number. */
@Composable
fun NumberBox(
    value: Double?,
    onValue: (Double?) -> Unit,
    decimals: Boolean,
    modifier: Modifier = Modifier,
    placeholder: String = "–",
    enabled: Boolean = true,
    highlight: Boolean = false,
    tag: String? = null,
) {
    fun show(v: Double?): String = when {
        v == null -> ""
        decimals -> Fmt.kg(v)
        else -> v.toLong().toString()
    }
    var text by remember { mutableStateOf(show(value)) }
    LaunchedEffect(value) {
        val parsed = Fmt.parseDouble(text)
        if (parsed != value) text = show(value)
    }
    val shape = RoundedCornerShape(10.dp)
    BasicTextField(
        value = text,
        onValueChange = { t ->
            val clean = t.filter { it.isDigit() || (decimals && (it == '.' || it == ',')) }.take(6)
            text = clean
            onValue(Fmt.parseDouble(clean))
        },
        enabled = enabled,
        singleLine = true,
        textStyle = NumberStyle.copy(color = if (highlight) Jim.volt else Jim.text, textAlign = TextAlign.Center),
        cursorBrush = SolidColor(Jim.volt),
        keyboardOptions = KeyboardOptions(keyboardType = if (decimals) KeyboardType.Decimal else KeyboardType.Number, imeAction = ImeAction.Done),
        modifier = modifier
            .height(40.dp)
            .clip(shape)
            .background(Jim.bg.copy(alpha = 0.55f))
            .border(1.dp, if (highlight) Jim.volt.copy(alpha = 0.5f) else Jim.line, shape)
            .let { if (tag != null) it.testTag(tag) else it },
        decorationBox = { inner ->
            Box(Modifier.padding(horizontal = 6.dp), contentAlignment = Alignment.Center) {
                if (text.isEmpty()) Text(placeholder, style = NumberStyle, color = Jim.faint)
                inner()
            }
        },
    )
}

@Composable
fun EmptyState(icon: ImageVector, title: String, body: String, action: String? = null, onAction: (() -> Unit)? = null) {
    JimCard {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            IconBadge(icon, Jim.volt, 48.dp)
            Spacer(Modifier.height(12.dp))
            Text(title, style = MaterialTheme.typography.titleMedium, color = Jim.text, textAlign = TextAlign.Center)
            Spacer(Modifier.height(4.dp))
            Text(body, style = MaterialTheme.typography.bodyMedium, color = Jim.dim, textAlign = TextAlign.Center)
            if (action != null && onAction != null) {
                Spacer(Modifier.height(12.dp))
                PrimaryButton(action, onAction)
            }
        }
    }
}

@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null, tag: String? = null, color: Color = Jim.volt) {
    Row(
        modifier
            .height(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(color)
            .clickable(onClick = onClick)
            .let { if (tag != null) it.testTag(tag) else it }
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            Icon(icon, null, tint = Jim.onVolt, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, color = Jim.onVolt, style = MaterialTheme.typography.labelLarge, fontSize = 15.sp)
    }
}

@Composable
fun GhostButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null, tag: String? = null, color: Color = Jim.text) {
    Row(
        modifier
            .height(44.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Jim.cardHigh)
            .clickable(onClick = onClick)
            .let { if (tag != null) it.testTag(tag) else it }
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            Icon(icon, null, tint = color, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(text, color = color, style = MaterialTheme.typography.labelLarge)
    }
}

/** Simple segmented control. */
@Composable
fun Segments(options: List<String>, selected: Int, onSelect: (Int) -> Unit, tagPrefix: String = "seg") {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Jim.card).padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        options.forEachIndexed { i, label ->
            val on = i == selected
            Box(
                Modifier
                    .weight(1f)
                    .height(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (on) Jim.volt else Color.Transparent)
                    .clickable { onSelect(i) }
                    .testTag("$tagPrefix-$i"),
                contentAlignment = Alignment.Center,
            ) {
                Text(label, color = if (on) Jim.onVolt else Jim.dim, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

/** Key/value line used in settings and details. */
@Composable
fun InfoLine(label: String, value: String, valueColor: Color = Jim.text) {
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Jim.dim, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Text(value, color = valueColor, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
    }
}

fun kgText(v: Double?): String = v?.let { Fmt.kg(it) } ?: "–"
