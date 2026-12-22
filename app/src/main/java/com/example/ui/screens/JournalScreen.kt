package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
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
import com.example.ui.components.SectionHeader
import com.example.ui.components.moodColor
import com.google.firebase.Timestamp
import java.text.SimpleDateFormat
import java.util.Locale
import kotlin.math.roundToInt

private val journalTagOptions = listOf(
    "descanso", "trabajo", "estudio", "familia", "amigos", "creatividad", "salud", "gratitud"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JournalScreen(
    selectedCompanionId: CompanionId,
    moodEntriesState: UiState<List<MoodEntry>>,
    reflectingEntryId: String?,
    onSaveEntry: (MoodType, Int, String, String, List<String>, Boolean) -> Unit,
    onAskReflection: (MoodEntry) -> Unit,
    onDeleteEntry: (String) -> Unit,
    onOpenStats: () -> Unit
) {
    val activeSpec = CompanionCatalog.get(selectedCompanionId)
    var showNewEntrySheet by remember { mutableStateOf(false) }
    var selectedMoodFilter by remember { mutableStateOf<MoodType?>(null) }

    val dateFormatter = remember { SimpleDateFormat("d MMM · HH:mm", Locale("es", "MX")) }

    if (showNewEntrySheet) {
        NewMoodEntrySheet(
            companionName = activeSpec.name,
            onDismiss = { showNewEntrySheet = false },
            onSave = { mood, intensity, note, gratitude, tags, askCompanion ->
                showNewEntrySheet = false
                onSaveEntry(mood, intensity, note, gratitude, tags, askCompanion)
            }
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        SectionHeader(
                            title = "Diario de emociones",
                            subtitle = "Ponle nombre a lo que sientes; ${activeSpec.name} puede dejarte una notita.",
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = onOpenStats,
                            modifier = Modifier.testTag("journal_stats_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.BarChart,
                                contentDescription = "Ver estadísticas semanales",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                when (moodEntriesState) {
                    is UiState.Loading -> {
                        item { CozyLoadingBlock("Abriendo tu diario...") }
                    }
                    is UiState.Error -> {
                        item { CozyErrorCard(message = moodEntriesState.message) }
                    }
                    is UiState.Success -> {
                        val allEntries = moodEntriesState.data
                        if (allEntries.isNotEmpty()) {
                            item {
                                MoodSummaryCard(
                                    entries = allEntries,
                                    selectedFilter = selectedMoodFilter,
                                    onSelectFilter = { mood ->
                                        selectedMoodFilter = if (selectedMoodFilter == mood) null else mood
                                    },
                                    onOpenStats = onOpenStats
                                )
                            }
                        }

                        val filtered = if (selectedMoodFilter == null) allEntries
                        else allEntries.filter { MoodType.fromRaw(it.mood) == selectedMoodFilter }

                        if (filtered.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    emoji = "📓",
                                    title = if (allEntries.isEmpty()) "Tu cuaderno te espera"
                                    else "Sin notas de ese ánimo",
                                    subtitle = if (allEntries.isEmpty()) "Toca “Nueva entrada” para guardar cómo te sientes hoy y recibir apoyo cálido."
                                    else "Toca el filtro de nuevo para ver todas tus entradas."
                                )
                            }
                        } else {
                            items(filtered, key = { it.id.ifEmpty { it.hashCode().toString() } }) { entry ->
                                val ts = entry.createdAt ?: entry.updatedAt ?: Timestamp.now()
                                MoodEntryCard(
                                    entry = entry,
                                    activeCompanionName = activeSpec.name,
                                    formattedDate = dateFormatter.format(ts.toDate()),
                                    isReflecting = reflectingEntryId == entry.id,
                                    onAskReflection = { onAskReflection(entry) },
                                    onDelete = { onDeleteEntry(entry.id) }
                                )
                            }
                        }
                    }
                }
            }
        }

        ExtendedFloatingActionButton(
            onClick = { showNewEntrySheet = true },
            icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
            text = { Text("Nueva entrada") },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 18.dp, bottom = 18.dp)
                .testTag("journal_new_entry_fab")
        )
    }
}

@Composable
private fun MoodSummaryCard(
    entries: List<MoodEntry>,
    selectedFilter: MoodType?,
    onSelectFilter: (MoodType) -> Unit,
    onOpenStats: () -> Unit
) {
    val total = entries.size.coerceAtLeast(1)
    val counts = MoodType.entries.associateWith { mood ->
        entries.count { MoodType.fromRaw(it.mood) == mood }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Resumen · ${entries.size} registros",
                    style = MaterialTheme.typography.titleMedium
                )
                TextButton(
                    onClick = onOpenStats,
                    modifier = Modifier.testTag("journal_summary_stats_link")
                ) {
                    Text("Gráficos")
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
            ) {
                MoodType.entries.forEach { mood ->
                    val count = counts[mood] ?: 0
                    if (count > 0) {
                        Box(
                            modifier = Modifier
                                .weight(count.toFloat() / total.toFloat())
                                .fillMaxSize()
                                .background(moodColor(mood))
                        )
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                MoodType.entries.forEach { mood ->
                    val count = counts[mood] ?: 0
                    val isSelected = selectedFilter == mood
                    val color = moodColor(mood)
                    Surface(
                        onClick = { onSelectFilter(mood) },
                        shape = MaterialTheme.shapes.medium,
                        color = if (isSelected) color.copy(alpha = 0.2f)
                        else MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(text = mood.emoji, style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "$count",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MoodEntryCard(
    entry: MoodEntry,
    activeCompanionName: String,
    formattedDate: String,
    isReflecting: Boolean,
    onAskReflection: () -> Unit,
    onDelete: () -> Unit
) {
    val mood = MoodType.fromRaw(entry.mood)
    val accent = moodColor(mood)
    val entryCompanionId = CompanionId.fromRaw(entry.companionId)
    val entrySpec = CompanionCatalog.get(entryCompanionId)
    val marginNote = entry.displayCompanionNote

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        color = accent.copy(alpha = 0.18f),
                        shape = CircleShape,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(text = mood.emoji, style = MaterialTheme.typography.titleLarge)
                        }
                    }
                    Column {
                        Text(
                            text = "${mood.labelEs} · ${entry.intensity}/5",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = formattedDate,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Eliminar entrada",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (entry.note.isNotBlank()) {
                Text(
                    text = entry.note,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            if (!entry.gratitude.isNullOrBlank()) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f)
                ) {
                    Text(
                        text = "✨ Agradecido por: ${entry.gratitude}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            if (entry.tags.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    entry.tags.forEach { tag ->
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            Text(
                                text = "#$tag",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            if (!marginNote.isNullOrBlank()) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.16f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        CompanionAvatar(
                            companionId = entryCompanionId,
                            size = 30.dp,
                            borderWidth = 1.dp
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Notita de ${entrySpec.name}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = marginNote,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontStyle = FontStyle.Italic
                                ),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            } else {
                OutlinedButton(
                    onClick = onAskReflection,
                    enabled = !isReflecting,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.testTag("ask_companion_reflection_button")
                ) {
                    if (isReflecting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("$activeCompanionName está leyendo...")
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Pedir notita de $activeCompanionName")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun NewMoodEntrySheet(
    companionName: String,
    onDismiss: () -> Unit,
    onSave: (MoodType, Int, String, String, List<String>, Boolean) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedMood by remember { mutableStateOf(MoodType.TRANQUILO) }
    var intensity by remember { mutableFloatStateOf(3f) }
    var note by remember { mutableStateOf("") }
    var gratitude by remember { mutableStateOf("") }
    val selectedTags = remember { mutableStateListOf<String>() }
    var askCompanion by remember { mutableStateOf(true) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "¿Cómo te sientes hoy?",
                style = MaterialTheme.typography.headlineSmall
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MoodType.entries.forEach { mood ->
                    val selected = selectedMood == mood
                    FilterChip(
                        selected = selected,
                        onClick = { selectedMood = mood },
                        label = { Text("${mood.emoji} ${mood.labelEs}") }
                    )
                }
            }

            Column {
                Text(
                    text = "Intensidad: ${intensity.roundToInt()}/5",
                    style = MaterialTheme.typography.labelLarge
                )
                Slider(
                    value = intensity,
                    onValueChange = { intensity = it },
                    valueRange = 1f..5f,
                    steps = 3
                )
            }

            OutlinedTextField(
                value = note,
                onValueChange = { note = it.take(1500) },
                label = { Text("Cuéntame un poquito sobre tu día") },
                placeholder = { Text("Escribe libremente lo que traes en la mente...") },
                minLines = 3,
                maxLines = 6,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("journal_note_input"),
                shape = MaterialTheme.shapes.medium
            )

            OutlinedTextField(
                value = gratitude,
                onValueChange = { gratitude = it.take(300) },
                label = { Text("Algo chiquito que agradecer (opcional)") },
                placeholder = { Text("Una canción, un abrazo, un café...") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Etiquetas (opcional)", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    journalTagOptions.forEach { tag ->
                        val active = tag in selectedTags
                        FilterChip(
                            selected = active,
                            onClick = {
                                if (active) selectedTags.remove(tag)
                                else if (selectedTags.size < 8) selectedTags.add(tag)
                            },
                            label = { Text("#$tag") }
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Notita de cariño de $companionName",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = "Recibe una respuesta breve de IA al guardar",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = askCompanion,
                    onCheckedChange = { askCompanion = it }
                )
            }

            Button(
                onClick = {
                    onSave(
                        selectedMood,
                        intensity.roundToInt(),
                        note,
                        gratitude,
                        selectedTags.toList(),
                        askCompanion
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("journal_save_button"),
                shape = MaterialTheme.shapes.medium
            ) {
                Text("Guardar en mi diario")
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
