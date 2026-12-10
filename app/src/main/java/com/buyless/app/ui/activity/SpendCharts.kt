package com.buyless.app.ui.activity

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.buyless.app.ui.categories.LocalCategoryCatalog
import com.buyless.app.ui.components.CategoryBadge
import com.buyless.app.ui.theme.BColors
import com.buyless.app.util.Money

/**
 * The spending card on Activity: a bar per day of the month, or a bar per month for the last six,
 * switched with a two-way toggle. Each bar is split into its categories, stacked in their own
 * colours. The chips under the title are both the legend and a filter: pick one category to see
 * only its bars. Tap a bar to read its total and breakdown on the lines above the chart.
 */
@Composable
fun SpendTrendCard(charts: SpendCharts, modifier: Modifier = Modifier) {
    var byMonth by rememberSaveable { mutableStateOf(false) }
    // null = All (stacked). Dropped if that category no longer has spending in the window.
    var focusKey by rememberSaveable { mutableStateOf<String?>(null) }
    val focus = charts.stackKeys.indexOf(focusKey).takeIf { it >= 0 }
    // A category that drops out of the chart clears the filter, so it never silently comes back later.
    LaunchedEffect(charts.stackKeys) { if (focusKey != null && focusKey !in charts.stackKeys) focusKey = null }
    val bars = if (byMonth) charts.months else charts.days
    // Tapped bar, reset when the view or the data changes so it never points at the wrong bar.
    var picked by remember(bars) { mutableStateOf<Int?>(null) }
    val catalog = LocalCategoryCatalog.current
    // Resolved during composition so colours follow night mode. Text never uses these (see legend).
    val styles = charts.stackKeys.map { catalog.style(it) }
    val colors = styles.map { it.fg }

    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(BColors.Surface)
            .border(1.dp, BColors.Border, RoundedCornerShape(18.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Spending", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            ViewToggle(byMonth, onChange = { byMonth = it })
        }
        if (charts.stackKeys.isNotEmpty()) {
            CategoryFilter(
                labels = styles.map { it.label },
                colors = colors,
                focus = focus,
                onPick = { i -> focusKey = i?.let { charts.stackKeys[it] }; picked = null },
            )
        }
        // Tooltip lines: the tapped bar's figure (and breakdown on All), otherwise a reference figure.
        val bar = picked?.let { bars.getOrNull(it) }
        val headline = when {
            bar != null && focus != null -> "${bar.dateLabel}: ${styles[focus].label} ${Money.format(bar.segments.getOrElse(focus) { 0L })}"
            bar != null -> bar.detail
            focus != null -> "${styles[focus].label}: ${Money.format(bars.sumOf { it.segments.getOrElse(focus) { 0L } })} ${if (byMonth) "over six months" else "this month"}"
            else -> if (byMonth) charts.monthAverageText else charts.dayAverageText
        }
        Text(
            headline,
            style = MaterialTheme.typography.bodyMedium,
            color = if (bar != null) BColors.Ink else BColors.Muted,
            fontWeight = if (bar != null) FontWeight.SemiBold else FontWeight.Normal,
        )
        if (bar != null && focus == null && bar.sen > 0) {
            Breakdown(bar, styles.map { it.label }, colors)
        }
        BarChart(
            bars = bars,
            colors = colors,
            focus = focus,
            picked = picked,
            onPick = { picked = if (picked == it) null else it },
            // Days: label every 7th day so 31 labels never collide. Months: label all six.
            labelEvery = if (byMonth) 1 else 7,
            modifier = Modifier.fillMaxWidth().height(150.dp),
        )
    }
}

/**
 * All + one chip per category, each with its colour dot. Doubles as the chart's legend, so a
 * colour is always named next to it and identity never rests on colour alone.
 */
@Composable
private fun CategoryFilter(labels: List<String>, colors: List<Color>, focus: Int?, onPick: (Int?) -> Unit) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        FilterChip("All", dots = colors, chosen = focus == null, onClick = { onPick(null) })
        labels.forEachIndexed { i, label ->
            FilterChip(label, dots = listOf(colors[i]), chosen = focus == i, onClick = { onPick(if (focus == i) null else i) })
        }
    }
}

@Composable
private fun FilterChip(label: String, dots: List<Color>, chosen: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (chosen) BColors.Lavender else Color.Transparent)
            .border(1.dp, if (chosen) BColors.Violet else BColors.Border, RoundedCornerShape(12.dp))
            .selectable(selected = chosen, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // All shows a tiny strip of every colour; a category shows its own dot.
        Row(horizontalArrangement = Arrangement.spacedBy((-3).dp)) {
            dots.take(6).forEach { Box(Modifier.size(9.dp).clip(CircleShape).background(it).border(1.dp, BColors.Surface, CircleShape)) }
        }
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelLarge, color = if (chosen) BColors.Ink else BColors.Muted, maxLines = 1)
    }
}

/** The tapped bar's categories, biggest first, as dot + name + amount. Text stays in text colours. */
@Composable
private fun Breakdown(bar: ChartBar, labels: List<String>, colors: List<Color>) {
    val parts = bar.segments.withIndex().filter { it.value > 0 }.sortedByDescending { it.value }
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        parts.forEach { (i, sen) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(colors[i]))
                Spacer(Modifier.width(4.dp))
                Text("${labels[i]} ${Money.format(sen)}", style = MaterialTheme.typography.labelMedium, color = BColors.Ink, maxLines = 1)
            }
        }
    }
}

/** Days | Months. The chosen segment is filled; both are real radio buttons for TalkBack. */
@Composable
private fun ViewToggle(byMonth: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.clip(RoundedCornerShape(12.dp)).background(BColors.Lavender).padding(3.dp)) {
        listOf(false to "Days", true to "Months").forEach { (value, label) ->
            val chosen = value == byMonth
            Text(
                label,
                style = MaterialTheme.typography.titleSmall,
                color = if (chosen) BColors.Ink else BColors.Muted,
                modifier = Modifier
                    .clip(RoundedCornerShape(9.dp))
                    .background(if (chosen) BColors.Surface else Color.Transparent)
                    .selectable(selected = chosen, role = Role.RadioButton, onClick = { onChange(value) })
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            )
        }
    }
}

/**
 * Plain Canvas bar chart. On All, each bar is its categories stacked from the baseline up, in the
 * order of [colors], with a 2dp surface-coloured gap between segments so neighbours never merge.
 * With a [focus] category, bars show only that category, scaled to its own peak. Only the top
 * segment gets the 4dp rounded corners. A tapped bar stays full colour while the rest fade, and the
 * current day or month is labelled in bold, so neither relies on colour alone. Bars grow in once.
 * Bars without category data (or with an empty stack list) fall back to one violet bar.
 */
@Composable
private fun BarChart(bars: List<ChartBar>, colors: List<Color>, focus: Int?, picked: Int?, onPick: (Int) -> Unit, labelEvery: Int, modifier: Modifier) {
    fun valueOf(bar: ChartBar): Long = if (focus != null) bar.segments.getOrElse(focus) { 0L } else bar.sen
    val max = bars.maxOfOrNull { valueOf(it) }?.coerceAtLeast(1) ?: 1
    val grow = remember { Animatable(0f) }
    LaunchedEffect(bars, focus) {
        grow.snapTo(0f)
        grow.animateTo(1f, tween(450))
    }
    val fallback = BColors.Violet
    val gapColor = BColors.Surface
    val gridColor = BColors.Border
    val baseColor = BColors.Border
    val peak = bars.withIndex().maxByOrNull { valueOf(it.value) }?.takeIf { valueOf(it.value) > 0 }
    // Read out the shown value (the focused category's, when one is picked), not the bar's total.
    val summary = peak?.let { "Spending chart, ${bars.size} bars. Highest: ${it.value.dateLabel}, ${Money.format(valueOf(it.value))}" } ?: "Spending chart, no spending yet"

    Column(modifier.semantics { contentDescription = summary }) {
        Box(Modifier.fillMaxWidth().weight(1f)) {
            Canvas(
                Modifier
                    .fillMaxWidth()
                    .fillMaxHeight()
                    // Tap only, no drag: a sideways drag here must still be free to change tab.
                    .pointerInput(bars) {
                        detectTapGestures { pos ->
                            val slot = size.width / bars.size.toFloat()
                            val i = (pos.x / slot).toInt().coerceIn(0, bars.lastIndex)
                            onPick(i)
                        }
                    },
            ) {
                val slot = size.width / bars.size
                val gap = 2.dp.toPx().coerceAtLeast(slot * 0.25f)
                val barWidth = (slot - gap).coerceAtLeast(1f)
                val radius = minOf(4.dp.toPx(), barWidth / 2)
                val seam = 2.dp.toPx()
                val top = 18.dp.toPx() // room for the peak label above the gridline
                val chartHeight = size.height - top

                // Peak gridline, dashed and recessive.
                drawLine(gridColor, Offset(0f, top), Offset(size.width, top), strokeWidth = 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f)))

                bars.forEachIndexed { i, bar ->
                    val value = valueOf(bar)
                    if (value <= 0) return@forEachIndexed
                    val alpha = if (picked == null || picked == i) 1f else 0.35f
                    val h = (value.toFloat() / max * chartHeight * grow.value).coerceAtLeast(2.dp.toPx())
                    val left = i * slot + gap / 2
                    // Segments to draw, bottom first, as (colour, height in px).
                    val parts: List<Pair<Color, Float>> = when {
                        focus != null -> listOf(colors.getOrElse(focus) { fallback } to h)
                        bar.segments.size == colors.size && colors.isNotEmpty() ->
                            bar.segments.withIndex().filter { it.value > 0 }.map { (k, sen) -> colors[k] to sen.toFloat() / value * h }
                        else -> listOf(fallback to h)
                    }
                    var bottom = size.height
                    val seams = ArrayList<Float>(parts.size)
                    parts.forEachIndexed { k, (color, segH) ->
                        val isTop = k == parts.lastIndex
                        val segTop = bottom - segH
                        val r = if (isTop) CornerRadius(minOf(radius, segH)) else CornerRadius.Zero
                        val path = Path().apply {
                            addRoundRect(
                                RoundRect(
                                    left = left, top = segTop, right = left + barWidth, bottom = bottom,
                                    topLeftCornerRadius = r, topRightCornerRadius = r,
                                    bottomLeftCornerRadius = CornerRadius.Zero, bottomRightCornerRadius = CornerRadius.Zero,
                                ),
                            )
                        }
                        drawPath(path, color.copy(alpha = color.alpha * alpha))
                        if (!isTop) seams += segTop
                        bottom = segTop
                    }
                    // Surface-coloured seams between segments, drawn last so no segment paints over them.
                    seams.forEach { y -> drawRect(gapColor, Offset(left, y - seam / 2), Size(barWidth, seam)) }
                }
                // Baseline.
                drawRect(baseColor, Offset(0f, size.height - 1.dp.toPx()), Size(size.width, 1.dp.toPx()))
            }
            Text(
                Money.format(max),
                style = MaterialTheme.typography.labelMedium,
                color = BColors.Muted,
                modifier = Modifier.align(Alignment.TopStart),
            )
        }
        Spacer(Modifier.height(4.dp))
        // X labels drawn on a Canvas so a label can be wider than its bar slot (31 days in a phone
        // width leaves ~10dp per day). Regular labels next to the bold current one are skipped so
        // they never overlap.
        val measurer = rememberTextMeasurer()
        val labelStyle = MaterialTheme.typography.labelMedium
        val muted = BColors.Muted
        val ink = BColors.Ink
        val current = bars.indexOfFirst { it.isCurrent }
        Canvas(Modifier.fillMaxWidth().height(16.dp)) {
            val slot = size.width / bars.size
            bars.forEachIndexed { i, bar ->
                val isCurrent = i == current
                val regular = i % labelEvery == 0 && (labelEvery == 1 || current < 0 || kotlin.math.abs(i - current) >= 3)
                if (!isCurrent && !regular) return@forEachIndexed
                val layout = measurer.measure(
                    bar.label,
                    labelStyle.copy(color = if (isCurrent) ink else muted, fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal),
                )
                val x = (i * slot + slot / 2 - layout.size.width / 2f).coerceIn(0f, (size.width - layout.size.width).coerceAtLeast(0f))
                drawText(layout, topLeft = Offset(x, 0f))
            }
        }
    }
}

/**
 * "Where it went": the month's top categories as bars on a shared scale. Each bar wears its
 * category's colour, the same one the Spending chart stacks with, so the two cards read together.
 */
@Composable
fun CategoryBreakdownCard(shares: List<CategoryShare>, modifier: Modifier = Modifier) {
    val catalog = LocalCategoryCatalog.current
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(BColors.Surface)
            .border(1.dp, BColors.Border, RoundedCornerShape(18.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Where it went", style = MaterialTheme.typography.titleLarge)
        shares.forEach { share ->
            val style = catalog.style(share.key)
            Row(verticalAlignment = Alignment.CenterVertically) {
                CategoryBadge(style, size = 32.dp)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row {
                        Text(style.label, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f), maxLines = 1)
                        Text("${share.amountText} · ${share.percent}%", style = MaterialTheme.typography.titleSmall, color = BColors.Muted)
                    }
                    Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(BColors.Lavender)) {
                        Box(Modifier.fillMaxWidth(share.fraction.coerceIn(0.02f, 1f)).fillMaxHeight().clip(RoundedCornerShape(3.dp)).background(style.fg))
                    }
                }
            }
        }
    }
}
