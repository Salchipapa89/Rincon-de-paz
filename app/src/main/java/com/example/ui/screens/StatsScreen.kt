package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.CompanionCatalog
import com.example.data.CompanionId
import com.example.data.MoodEntry
import com.example.data.MoodType
import com.example.data.UiState
import com.example.ui.components.CompanionAvatar
import com.example.ui.components.CozyErrorCard
import com.example.ui.components.CozyLoadingBlock
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.moodColor
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private enum class TrendMetric(val label: String) {
    WELLBEING("Bienestar"),
    INTENSITY("Intensidad")
}

private data class DayBucket(
    val dayIndex: Int, // 0=L .. 6=D
    val shortLabel: String,
    val fullDateLabel: String,
    val entries: List<MoodEntry>,
    val avgWellbeing: Float?,
    val avgIntensity: Float?,
    val dominantMood: MoodType?
)

private val dayShortLabels = listOf("L", "M", "X", "J", "V", "S", "D")

private fun MoodType.wellbeingScore(): Float = when (this) {
    MoodType.TRISTE -> 1.0f
    MoodType.ANSIOSO -> 2.0f
    MoodType.CANSADO -> 2.5f
    MoodType.TRANQUILO -> 3.5f
    MoodType.FELIZ -> 4.5f
    MoodType.RADIANTE -> 5.0f
}

private fun entryDate(entry: MoodEntry): Date? =
    (entry.createdAt ?: entry.updatedAt)?.toDate()

private fun weekStartMillis(weekOffset: Int): Long {
    val cal = Calendar.getInstance()
    cal.firstDayOfWeek = Calendar.MONDAY
    cal.set(Calendar.HOUR_OF_DAY, 0)
    cal.set(Calendar.MINUTE, 0)
    cal.set(Calendar.SECOND, 0)
    cal.set(Calendar.MILLISECOND, 0)
    val dayOfWeek = cal.get(Calendar.DAY_OF_WEEK)
    val daysSinceMonday = if (dayOfWeek == Calendar.SUNDAY) 6 else dayOfWeek - Calendar.MONDAY
    cal.add(Calendar.DAY_OF_YEAR, -daysSinceMonday + weekOffset * 7)
    return cal.timeInMillis
}

private fun buildWeekBuckets(
    entries: List<MoodEntry>,
    weekStartMs: Long,
    dayDateFmt: SimpleDateFormat
): List<DayBucket> {
    val dayMs = 24L * 60L * 60L * 1000L
    return (0..6).map { offset ->
        val start = weekStartMs + offset * dayMs
        val end = start + dayMs
        val dayEntries = entries.filter { entry ->
            val t = entryDate(entry)?.time ?: return@filter false
            t in start until end
        }
        val avgWellbeing = if (dayEntries.isNotEmpty()) {
            dayEntries.map { MoodType.fromRaw(it.mood).wellbeingScore() }.average().toFloat()
        } else null
        val avgIntensity = if (dayEntries.isNotEmpty()) {
            dayEntries.map { it.intensity.coerceIn(1L, 5L).toFloat() }.average().toFloat()
        } else null
        val dominant = dayEntries
            .groupingBy { MoodType.fromRaw(it.mood) }
            .eachCount()
            .maxByOrNull { it.value }
            ?.key

        DayBucket(
            dayIndex = offset,
            shortLabel = dayShortLabels[offset],
            fullDateLabel = dayDateFmt.format(Date(start)),
            entries = dayEntries,
            avgWellbeing = avgWellbeing,
            avgIntensity = avgIntensity,
            dominantMood = dominant
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StatsScreen(
    selectedCompanionId: CompanionId,
    moodEntriesState: UiState<List<MoodEntry>>,
    onBack: () -> Unit,
    onOpenJournal: () -> Unit
) {
    BackHandler(onBack = onBack)

    val activeSpec = CompanionCatalog.get(selectedCompanionId)
    var weekOffset by remember { mutableIntStateOf(0) } // 0 = esta semana, -1 = pasada...
    var selectedMetric by remember { mutableStateOf(TrendMetric.WELLBEING) }
    var selectedDayIndex by remember { mutableStateOf<Int?>(null) }

    val localeEs = remember { Locale("es", "MX") }
    val rangeFmt = remember(localeEs) { SimpleDateFormat("d MMM", localeEs) }
    val dayDateFmt = remember(localeEs) { SimpleDateFormat("EEEE d MMM", localeEs) }

    val weekStartMs = remember(weekOffset) { weekStartMillis(weekOffset) }
    val weekEndMs = remember(weekStartMs) { weekStartMs + 6L * 24L * 60L * 60L * 1000L }
    val weekRangeLabel = remember(weekOffset, weekStartMs, weekEndMs) {
        if (weekOffset == 0) "Esta semana"
        else if (weekOffset == -1) "Semana pasada"
        else "${rangeFmt.format(Date(weekStartMs))} – ${rangeFmt.format(Date(weekEndMs))}"
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
        ) {
            // Minimal header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("stats_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Volver"
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Estadísticas",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Evolución semanal de tu bienestar",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                CompanionAvatar(
                    companionId = selectedCompanionId,
                    size = 34.dp,
                    borderWidth = 1.5.dp,
                    borderColor = MaterialTheme.colorScheme.primaryContainer
                )
                Spacer(modifier = Modifier.width(12.dp))
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

            when (moodEntriesState) {
                is UiState.Loading -> CozyLoadingBlock("Calculando tus gráficos...")
                is UiState.Error -> {
                    Box(modifier = Modifier.padding(20.dp)) {
                        CozyErrorCard(message = moodEntriesState.message)
                    }
                }
                is UiState.Success -> {
                    val allEntries = moodEntriesState.data
                    val buckets = remember(allEntries, weekStartMs) {
                        buildWeekBuckets(allEntries, weekStartMs, dayDateFmt)
                    }
                    val weekEntries = remember(buckets) { buckets.flatMap { it.entries } }

                    // Previous week delta for a subtle wellness comparison
                    val prevBuckets = remember(allEntries, weekStartMs) {
                        buildWeekBuckets(allEntries, weekStartMs - 7L * 24L * 60L * 60L * 1000L, dayDateFmt)
                    }
                    val prevEntries = remember(prevBuckets) { prevBuckets.flatMap { it.entries } }

                    val avgWellbeing = weekEntries
                        .takeIf { it.isNotEmpty() }
                        ?.map { MoodType.fromRaw(it.mood).wellbeingScore() }
                        ?.average()?.toFloat()
                    val avgIntensity = weekEntries
                        .takeIf { it.isNotEmpty() }
                        ?.map { it.intensity.coerceIn(1L, 5L).toFloat() }
                        ?.average()?.toFloat()
                    val prevAvgWellbeing = prevEntries
                        .takeIf { it.isNotEmpty() }
                        ?.map { MoodType.fromRaw(it.mood).wellbeingScore() }
                        ?.average()?.toFloat()
                    val dominantMood = weekEntries
                        .groupingBy { MoodType.fromRaw(it.mood) }
                        .eachCount()
                        .maxByOrNull { it.value }
                        ?.key

                    val moodCounts = MoodType.entries
                        .map { mood -> mood to weekEntries.count { MoodType.fromRaw(it.mood) == mood } }
                        .filter { it.second > 0 }
                        .sortedByDescending { it.second }

                    val topTags = weekEntries
                        .flatMap { it.tags }
                        .groupingBy { it }
                        .eachCount()
                        .entries
                        .sortedByDescending { it.value }
                        .take(6)

                    val gratitudeEntries = weekEntries.filter { !it.gratitude.isNullOrBlank() }

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(20.dp)
                    ) {
                        // Week navigator pill
                        item {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 6.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    IconButton(
                                        onClick = {
                                            weekOffset -= 1
                                            selectedDayIndex = null
                                        },
                                        modifier = Modifier.testTag("stats_prev_week_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                            contentDescription = "Semana anterior"
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            text = weekRangeLabel,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "${rangeFmt.format(Date(weekStartMs))} – ${rangeFmt.format(Date(weekEndMs))}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            if (weekOffset < 0) {
                                                weekOffset += 1
                                                selectedDayIndex = null
                                            }
                                        },
                                        enabled = weekOffset < 0,
                                        modifier = Modifier.testTag("stats_next_week_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                            contentDescription = "Semana siguiente"
                                        )
                                    }
                                }
                            }
                        }

                        if (weekEntries.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    emoji = "📊",
                                    title = "Sin registros esta semana",
                                    subtitle = "Cuando guardes entradas en tu diario verás tu evolución, distribución y tendencias aquí."
                                )
                            }
                            if (weekOffset == 0) {
                                item {
                                    Box(
                                        modifier = Modifier.fillMaxWidth(),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Button(
                                            onClick = onOpenJournal,
                                            shape = CircleShape,
                                            modifier = Modifier.testTag("stats_go_journal_button")
                                        ) {
                                            Text("Ir al diario")
                                        }
                                    }
                                }
                            }
                        } else {
                            // 3 Minimal KPI tiles
                            item {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    StatKpiTile(
                                        label = "Entradas",
                                        value = "${weekEntries.size}",
                                        modifier = Modifier.weight(1f)
                                    )
                                    StatKpiTile(
                                        label = "Bienestar",
                                        value = avgWellbeing?.let { "%.1f".format(localeEs, it) } ?: "—",
                                        suffix = "/5",
                                        modifier = Modifier.weight(1f)
                                    )
                                    StatKpiTile(
                                        label = "Ánimo top",
                                        value = dominantMood?.emoji ?: "—",
                                        sublabel = dominantMood?.labelEs,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }

                            // Weekly trend line/area chart card
                            item {
                                Surface(
                                    shape = MaterialTheme.shapes.extraLarge,
                                    color = MaterialTheme.colorScheme.surface,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(18.dp),
                                        verticalArrangement = Arrangement.spacedBy(14.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column {
                                                Text(
                                                    text = "Evolución diaria",
                                                    style = MaterialTheme.typography.titleMedium,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                val deltaText = if (
                                                    selectedMetric == TrendMetric.WELLBEING &&
                                                    avgWellbeing != null &&
                                                    prevAvgWellbeing != null
                                                ) {
                                                    val diff = avgWellbeing - prevAvgWellbeing
                                                    val sign = if (diff >= 0f) "+" else ""
                                                    "$sign${"%.1f".format(localeEs, diff)} vs. semana anterior"
                                                } else {
                                                    "Toca un día para ver detalle"
                                                }
                                                Text(
                                                    text = deltaText,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                TrendMetric.entries.forEach { metric ->
                                                    val active = selectedMetric == metric
                                                    Surface(
                                                        onClick = { selectedMetric = metric },
                                                        shape = CircleShape,
                                                        color = if (active) MaterialTheme.colorScheme.primaryContainer
                                                        else MaterialTheme.colorScheme.surfaceContainerLow,
                                                        modifier = Modifier.testTag("stats_metric_${metric.name.lowercase()}")
                                                    ) {
                                                        Text(
                                                            text = metric.label,
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = if (active) MaterialTheme.colorScheme.onPrimaryContainer
                                                            else MaterialTheme.colorScheme.onSurfaceVariant,
                                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }

                                        WeeklyAreaLineChart(
                                            buckets = buckets,
                                            metric = selectedMetric,
                                            selectedDayIndex = selectedDayIndex,
                                            accentColor = MaterialTheme.colorScheme.primary,
                                            gridColor = MaterialTheme.colorScheme.outlineVariant,
                                            onSelectDay = { idx ->
                                                selectedDayIndex = if (selectedDayIndex == idx) null else idx
                                            }
                                        )

                                        // Interactive day detail strip
                                        AnimatedContent(
                                            targetState = selectedDayIndex?.let { buckets[it] },
                                            label = "day_detail_strip"
                                        ) { day ->
                                            if (day != null) {
                                                Surface(
                                                    shape = MaterialTheme.shapes.medium,
                                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Row(
                                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                                    ) {
                                                        Text(
                                                            text = day.dominantMood?.emoji ?: "·",
                                                            style = MaterialTheme.typography.titleLarge
                                                        )
                                                        Column(modifier = Modifier.weight(1f)) {
                                                            Text(
                                                                text = day.fullDateLabel.replaceFirstChar { it.uppercase() },
                                                                style = MaterialTheme.typography.labelLarge,
                                                                color = MaterialTheme.colorScheme.onSurface
                                                            )
                                                            Text(
                                                                text = if (day.entries.isEmpty()) {
                                                                    "Sin entradas este día"
                                                                } else {
                                                                    val score = if (selectedMetric == TrendMetric.WELLBEING) {
                                                                        day.avgWellbeing
                                                                    } else day.avgIntensity
                                                                    val scoreText = score?.let { "%.1f/5".format(localeEs, it) } ?: "—"
                                                                    "${day.entries.size} ${if (day.entries.size == 1) "nota" else "notas"} · ${day.dominantMood?.labelEs.orEmpty()} · $scoreText"
                                                                },
                                                                style = MaterialTheme.typography.bodySmall,
                                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            // Weekly Frequency Bar Chart
                            item {
                                Surface(
                                    shape = MaterialTheme.shapes.extraLarge,
                                    color = MaterialTheme.colorScheme.surface,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(18.dp),
                                        verticalArrangement = Arrangement.spacedBy(14.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = "Constancia semanal",
                                                style = MaterialTheme.typography.titleMedium,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            val activeDays = buckets.count { it.entries.isNotEmpty() }
                                            Text(
                                                text = "$activeDays de 7 días",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        WeeklyBarChart(
                                            buckets = buckets,
                                            selectedDayIndex = selectedDayIndex,
                                            barColor = MaterialTheme.colorScheme.primary,
                                            trackColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                            onSelectDay = { idx ->
                                                selectedDayIndex = if (selectedDayIndex == idx) null else idx
                                            }
                                        )
                                    }
                                }
                            }

                            // Mood distribution donut chart
                            item {
                                Surface(
                                    shape = MaterialTheme.shapes.extraLarge,
                                    color = MaterialTheme.colorScheme.surface,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(18.dp),
                                        verticalArrangement = Arrangement.spacedBy(14.dp)
                                    ) {
                                        Text(
                                            text = "Distribución emocional",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(20.dp)
                                        ) {
                                            MoodDonutChart(
                                                distribution = moodCounts,
                                                total = weekEntries.size,
                                                modifier = Modifier.size(124.dp)
                                            )
                                            Column(
                                                modifier = Modifier.weight(1f),
                                                verticalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                moodCounts.forEach { (mood, count) ->
                                                    val pct = ((count.toFloat() / weekEntries.size.toFloat()) * 100f).roundToInt()
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.SpaceBetween
                                                    ) {
                                                        Row(
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                        ) {
                                                            Box(
                                                                modifier = Modifier
                                                                    .size(10.dp)
                                                                    .clip(CircleShape)
                                                                    .background(moodColor(mood))
                                                            )
                                                            Text(
                                                                text = "${mood.emoji} ${mood.labelEs}",
                                                                style = MaterialTheme.typography.bodySmall,
                                                                color = MaterialTheme.colorScheme.onSurface
                                                            )
                                                        }
                                                        Text(
                                                            text = "$pct%",
                                                            style = MaterialTheme.typography.labelMedium,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            // Top tags & gratitude summary
                            if (topTags.isNotEmpty()) {
                                item {
                                    Surface(
                                        shape = MaterialTheme.shapes.extraLarge,
                                        color = MaterialTheme.colorScheme.surface,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(18.dp),
                                            verticalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Text(
                                                text = "Temas frecuentes",
                                                style = MaterialTheme.typography.titleMedium,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                topTags.forEach { (tag, count) ->
                                                    Surface(
                                                        shape = CircleShape,
                                                        color = MaterialTheme.colorScheme.surfaceContainerLow
                                                    ) {
                                                        Text(
                                                            text = "#$tag · $count",
                                                            style = MaterialTheme.typography.labelMedium,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            if (gratitudeEntries.isNotEmpty()) {
                                item {
                                    val latestGratitude = gratitudeEntries.first().gratitude.orEmpty()
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 4.dp),
                                        verticalAlignment = Alignment.Top,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.AutoAwesome,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text(
                                                text = "${gratitudeEntries.size} momentos de gratitud · ${activeSpec.name} los guarda contigo",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            Text(
                                                text = "“$latestGratitude”",
                                                style = MaterialTheme.typography.bodyMedium.copy(
                                                    fontStyle = FontStyle.Italic
                                                ),
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        item { Spacer(modifier = Modifier.height(16.dp)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatKpiTile(
    label: String,
    value: String,
    suffix: String? = null,
    sublabel: String? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (!suffix.isNullOrBlank()) {
                    Text(
                        text = suffix,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 3.dp, start = 1.dp)
                    )
                }
            }
            if (!sublabel.isNullOrBlank()) {
                Text(
                    text = sublabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun WeeklyAreaLineChart(
    buckets: List<DayBucket>,
    metric: TrendMetric,
    selectedDayIndex: Int?,
    accentColor: Color,
    gridColor: Color,
    onSelectDay: (Int) -> Unit
) {
    val surfaceBg = MaterialTheme.colorScheme.surface
    val values = buckets.map { bucket ->
        when (metric) {
            TrendMetric.WELLBEING -> bucket.avgWellbeing
            TrendMetric.INTENSITY -> bucket.avgIntensity
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(168.dp)
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                val w = size.width
                val h = size.height
                val stepX = if (buckets.size > 1) w / (buckets.size - 1) else w
                val dash = PathEffect.dashPathEffect(floatArrayOf(8f, 10f))

                // Soft horizontal grid lines (1, 3, 5)
                listOf(1f, 3f, 5f).forEach { level ->
                    val y = h - ((level - 1f) / 4f) * h
                    drawLine(
                        color = gridColor.copy(alpha = 0.65f),
                        start = Offset(0f, y),
                        end = Offset(w, y),
                        strokeWidth = 1.5f,
                        pathEffect = dash
                    )
                }

                // Collect valid points
                val points = values.mapIndexedNotNull { idx, value ->
                    if (value == null) null
                    else {
                        val x = idx * stepX
                        val norm = ((value - 1f) / 4f).coerceIn(0f, 1f)
                        val y = h - norm * h
                        Triple(idx, x, y)
                    }
                }

                if (points.size >= 2) {
                    val linePath = Path().apply {
                        moveTo(points.first().second, points.first().third)
                        for (i in 0 until points.lastIndex) {
                            val p0 = points[i]
                            val p1 = points[i + 1]
                            val midX = (p0.second + p1.second) / 2f
                            cubicTo(midX, p0.third, midX, p1.third, p1.second, p1.third)
                        }
                    }
                    val fillPath = Path().apply {
                        addPath(linePath)
                        lineTo(points.last().second, h)
                        lineTo(points.first().second, h)
                        close()
                    }
                    drawPath(
                        path = fillPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                accentColor.copy(alpha = 0.22f),
                                accentColor.copy(alpha = 0.0f)
                            )
                        )
                    )
                    drawPath(
                        path = linePath,
                        color = accentColor,
                        style = Stroke(width = 5f, cap = StrokeCap.Round)
                    )
                }

                // Highlight selected day guide line
                if (selectedDayIndex != null) {
                    val selX = selectedDayIndex * stepX
                    drawLine(
                        color = accentColor.copy(alpha = 0.3f),
                        start = Offset(selX, 0f),
                        end = Offset(selX, h),
                        strokeWidth = 2f
                    )
                }

                // Draw data points
                points.forEach { (idx, x, y) ->
                    val isSelected = selectedDayIndex == idx
                    drawCircle(
                        color = surfaceBg,
                        radius = if (isSelected) 13f else 9f,
                        center = Offset(x, y)
                    )
                    drawCircle(
                        color = accentColor,
                        radius = if (isSelected) 9f else 6f,
                        center = Offset(x, y)
                    )
                }
            }
        }

        // Interactive day labels row (min 48dp touch height)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            buckets.forEach { bucket ->
                val isSelected = selectedDayIndex == bucket.dayIndex
                val hasData = bucket.entries.isNotEmpty()
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(CircleShape)
                        .clickable { onSelectDay(bucket.dayIndex) }
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = bucket.shortLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = when {
                                isSelected -> accentColor
                                hasData -> MaterialTheme.colorScheme.onSurface
                                else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                            },
                            textAlign = TextAlign.Center
                        )
                        if (isSelected) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Box(
                                modifier = Modifier
                                    .size(4.dp)
                                    .clip(CircleShape)
                                    .background(accentColor)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WeeklyBarChart(
    buckets: List<DayBucket>,
    selectedDayIndex: Int?,
    barColor: Color,
    trackColor: Color,
    onSelectDay: (Int) -> Unit
) {
    val maxCount = (buckets.maxOfOrNull { it.entries.size } ?: 1).coerceAtLeast(1)

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(104.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            buckets.forEach { bucket ->
                val fraction = bucket.entries.size.toFloat() / maxCount.toFloat()
                val isSelected = selectedDayIndex == bucket.dayIndex
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                        .clip(MaterialTheme.shapes.small)
                        .clickable { onSelectDay(bucket.dayIndex) },
                    contentAlignment = Alignment.BottomCenter
                ) {
                    Canvas(
                        modifier = Modifier
                            .width(18.dp)
                            .fillMaxSize()
                            .padding(vertical = 4.dp)
                    ) {
                        val radius = CornerRadius(size.width / 2f, size.width / 2f)
                        drawRoundRect(
                            color = trackColor,
                            size = size,
                            cornerRadius = radius
                        )
                        if (fraction > 0f) {
                            val barH = (size.height * fraction).coerceAtLeast(size.width)
                            drawRoundRect(
                                color = if (isSelected) barColor else barColor.copy(alpha = 0.72f),
                                topLeft = Offset(0f, size.height - barH),
                                size = Size(size.width, barH),
                                cornerRadius = radius
                            )
                        }
                    }
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            buckets.forEach { bucket ->
                val isSelected = selectedDayIndex == bucket.dayIndex
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = bucket.shortLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isSelected) barColor else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = if (bucket.entries.isNotEmpty()) "${bucket.entries.size}" else "·",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isSelected) barColor else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                    )
                }
            }
        }
    }
}

@Composable
private fun MoodDonutChart(
    distribution: List<Pair<MoodType, Int>>,
    total: Int,
    modifier: Modifier = Modifier
) {
    val safeTotal = total.coerceAtLeast(1).toFloat()
    val colors = distribution.map { moodColor(it.first) }

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize().padding(8.dp)) {
            val strokeWidth = 18.dp.toPx()
            var startAngle = -90f
            val gap = if (distribution.size > 1) 4f else 0f
            distribution.forEachIndexed { idx, (_, count) ->
                val sweep = (count.toFloat() / safeTotal) * 360f
                drawArc(
                    color = colors[idx],
                    startAngle = startAngle + gap / 2f,
                    sweepAngle = (sweep - gap).coerceAtLeast(1f),
                    useCenter = false,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
                startAngle += sweep
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "$total",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = if (total == 1) "nota" else "notas",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
