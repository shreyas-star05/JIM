package com.shreyas.jim.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.shreyas.jim.core.Fmt
import com.shreyas.jim.core.HeartRate
import com.shreyas.jim.core.HrSummary
import com.shreyas.jim.core.SleepNight
import java.time.LocalDate
import java.time.YearMonth

/** Line chart with an optional dashed goal line. Values are drawn left to right. */
@Composable
fun LineChart(
    values: List<Float>,
    modifier: Modifier = Modifier,
    color: Color = Jim.volt,
    goal: Float? = null,
    dots: Boolean = true,
    fill: Boolean = true,
) {
    Canvas(modifier) {
        if (values.isEmpty()) return@Canvas
        val all = values + listOfNotNull(goal)
        var lo = all.min()
        var hi = all.max()
        if (hi - lo < 1e-3f) {
            lo -= 1f; hi += 1f
        }
        val pad = (hi - lo) * 0.12f
        lo -= pad; hi += pad
        val w = size.width
        val h = size.height
        fun x(i: Int) = if (values.size == 1) w / 2 else i * w / (values.size - 1)
        fun y(v: Float) = h - (v - lo) / (hi - lo) * h

        if (goal != null) {
            drawLine(
                Jim.dim.copy(alpha = 0.6f), Offset(0f, y(goal)), Offset(w, y(goal)), strokeWidth = 2f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f)),
            )
        }
        val line = Path()
        values.forEachIndexed { i, v -> if (i == 0) line.moveTo(x(i), y(v)) else line.lineTo(x(i), y(v)) }
        if (fill && values.size > 1) {
            val area = Path().apply {
                addPath(line)
                lineTo(x(values.size - 1), h)
                lineTo(x(0), h)
                close()
            }
            drawPath(area, Brush.verticalGradient(listOf(color.copy(alpha = 0.28f), Color.Transparent)))
        }
        drawPath(line, color, style = Stroke(width = 5f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        if (dots) {
            values.forEachIndexed { i, v ->
                if (values.size <= 30 || i == values.size - 1) drawCircle(color, radius = if (i == values.size - 1) 9f else 5f, center = Offset(x(i), y(v)))
            }
        }
    }
}

/** Bars with labels underneath. [goal] draws a dashed line; the [highlight] bar is drawn in full colour. */
@Composable
fun BarChart(
    values: List<Float>,
    labels: List<String>,
    modifier: Modifier = Modifier,
    color: Color = Jim.volt,
    highlight: Int? = null,
    goal: Float? = null,
    chartHeight: androidx.compose.ui.unit.Dp = 120.dp,
) {
    Column(modifier) {
        Canvas(Modifier.fillMaxWidth().height(chartHeight)) {
            if (values.isEmpty()) return@Canvas
            val top = maxOf(values.max(), goal ?: 0f, 1f) * 1.1f
            val n = values.size
            val slot = size.width / n
            val bw = slot * 0.62f
            values.forEachIndexed { i, v ->
                val bh = (v / top) * size.height
                val c = if (highlight == null || highlight == i) color else color.copy(alpha = 0.45f)
                drawRoundRect(
                    c,
                    topLeft = Offset(i * slot + (slot - bw) / 2, size.height - bh),
                    size = Size(bw, bh.coerceAtLeast(if (v > 0) 4f else 0f)),
                    cornerRadius = CornerRadius(8f, 8f),
                )
            }
            if (goal != null) {
                val gy = size.height - goal / top * size.height
                drawLine(Jim.dim, Offset(0f, gy), Offset(size.width, gy), strokeWidth = 2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f)))
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
            labels.forEach {
                Text(it, style = MaterialTheme.typography.labelSmall, color = Jim.faint, textAlign = TextAlign.Center, modifier = Modifier.weight(1f), maxLines = 1)
            }
        }
    }
}

/** Heart rate over the workout: zone bands behind, set windows shaded, the curve on top. */
@Composable
fun HrChart(hr: HrSummary, start: Long, end: Long, maxHr: Int?, sets: List<Pair<Long, Long>>, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val pts = hr.series
        if (pts.isEmpty()) return@Canvas
        val lo = (minOf(hr.min, maxHr?.let { (it * 0.5).toInt() } ?: hr.min) - 8).toFloat()
        val hi = (maxOf(hr.max, maxHr?.let { (it * 0.95).toInt() } ?: hr.max) + 6).toFloat()
        val span = (end - start).coerceAtLeast(1).toFloat()
        fun x(t: Long) = ((t - start) / span).coerceIn(0f, 1f) * size.width
        fun y(b: Float) = size.height - (b - lo) / (hi - lo) * size.height

        if (maxHr != null) {
            for (z in 0 until 5) {
                val a = maxHr * (0.5f + z * 0.1f)
                val b = maxHr * (0.6f + z * 0.1f)
                val top = y(b).coerceIn(0f, size.height)
                val bottom = y(a).coerceIn(0f, size.height)
                if (bottom > top) drawRect(Jim.zones[z].copy(alpha = 0.07f), Offset(0f, top), Size(size.width, bottom - top))
            }
        }
        for ((a, b) in sets) {
            drawRect(Jim.volt.copy(alpha = 0.10f), Offset(x(a), 0f), Size((x(b) - x(a)).coerceAtLeast(3f), size.height))
        }
        val path = Path()
        pts.forEachIndexed { i, p -> if (i == 0) path.moveTo(x(p.t), y(p.bpm.toFloat())) else path.lineTo(x(p.t), y(p.bpm.toFloat())) }
        drawPath(path, Jim.heart, style = Stroke(width = 4f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

/** Minutes in each heart-rate zone. */
@Composable
fun ZoneBars(zoneSec: List<Int>) {
    val total = zoneSec.sum().coerceAtLeast(1)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        for (z in 4 downTo 0) {
            val sec = zoneSec.getOrElse(z) { 0 }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Z${z + 1}", style = MaterialTheme.typography.labelMedium, color = Jim.zones[z], modifier = Modifier.width(28.dp))
                Text(HeartRate.zoneNames[z], style = MaterialTheme.typography.labelSmall, color = Jim.dim, modifier = Modifier.width(64.dp))
                Box(Modifier.weight(1f).height(10.dp).clip(RoundedCornerShape(5.dp)).background(Jim.cardHigh)) {
                    Box(Modifier.fillMaxHeight().fillMaxWidth(sec.toFloat() / total).clip(RoundedCornerShape(5.dp)).background(Jim.zones[z]))
                }
                Text("${sec / 60} min", style = MaterialTheme.typography.labelSmall, color = Jim.dim, textAlign = TextAlign.End, modifier = Modifier.width(52.dp))
            }
        }
    }
}

/** Last night's sleep split into stages. */
@Composable
fun SleepStages(n: SleepNight) {
    val parts = listOf(
        Triple("Deep", n.deepMin, Color(0xFF5B4BDB)),
        Triple("Light", n.lightMin, Jim.sleep),
        Triple("REM", n.remMin, Color(0xFF4DA3FF)),
        Triple("Awake", n.awakeMin, Color(0xFFFFB547)),
    ).filter { it.second > 0 }
    if (parts.isEmpty()) return
    val total = parts.sumOf { it.second }.coerceAtLeast(1)
    Column {
        Row(Modifier.fillMaxWidth().height(12.dp).clip(RoundedCornerShape(6.dp))) {
            parts.forEach { (_, m, c) -> Box(Modifier.weight(m.toFloat() / total).fillMaxHeight().background(c)) }
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            parts.forEach { (name, m, c) ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(8.dp).clip(CircleShape).background(c))
                    Spacer(Modifier.width(4.dp))
                    Text("$name ${Fmt.hoursMinutes(m)}", style = MaterialTheme.typography.labelSmall, color = Jim.dim)
                }
            }
        }
    }
}

/** A month grid with trained days lit up. */
@Composable
fun MonthHeat(month: YearMonth, trained: Set<LocalDate>, today: LocalDate) {
    val first = month.atDay(1)
    val lead = first.dayOfWeek.value - 1
    val days = month.lengthOfMonth()
    val cells = lead + days
    val rows = (cells + 6) / 7
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth()) {
            listOf("M", "T", "W", "T", "F", "S", "S").forEach {
                Text(it, style = MaterialTheme.typography.labelSmall, color = Jim.faint, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
            }
        }
        for (r in 0 until rows) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (c in 0 until 7) {
                    val idx = r * 7 + c - lead
                    if (idx < 0 || idx >= days) {
                        Spacer(Modifier.weight(1f).aspectRatio(1f))
                    } else {
                        val d = month.atDay(idx + 1)
                        val on = d in trained
                        val isToday = d == today
                        Box(
                            Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(8.dp))
                                .background(if (on) Jim.volt else if (isToday) Jim.cardHigh else Jim.bg.copy(alpha = 0.5f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                "${idx + 1}", style = MaterialTheme.typography.labelSmall,
                                color = if (on) Jim.onVolt else if (d.isAfter(today)) Jim.faint else Jim.dim,
                            )
                        }
                    }
                }
            }
        }
    }
}
