package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.CompanionCatalog
import com.example.data.CompanionId
import com.example.data.UiState
import com.example.data.WorryNote
import com.example.ui.components.CompanionAvatar
import com.example.ui.components.SectionHeader
import com.example.ui.components.SupportResourcesDialog
import kotlinx.coroutines.delay

private enum class BreathingPattern(
    val label: String,
    val inhaleSec: Int,
    val holdSec: Int,
    val exhaleSec: Int,
    val pauseSec: Int
) {
    CALM_478("4-7-8 Calma", 4, 7, 8, 0),
    BOX_4444("4-4-4-4 Caja", 4, 4, 4, 4),
    GENTLE_55("5-5 Suave", 5, 0, 5, 0)
}

private data class GroundingStep(val count: Int, val sense: String, val hint: String)

private val groundingSteps = listOf(
    GroundingStep(5, "cosas que puedes ver", "Fíjate en colores suaves, luz o formas cercanas."),
    GroundingStep(4, "cosas que puedes tocar", "La tela de tu ropa, la silla o el calor de tus manos."),
    GroundingStep(3, "sonidos que escuchas", "El viento, una voz lejana o tu propia respiración."),
    GroundingStep(2, "aromas que percibes", "Café, jabón, papel o simplemente aire fresco."),
    GroundingStep(1, "cosa bonita que valoras", "Algo pequeño de hoy o de ti.")
)

private data class BodyScanStep(val area: String, val cue: String)

private val bodyScanSteps = listOf(
    BodyScanStep("Mandíbula", "Separa suavemente los dientes y deja descansar la lengua."),
    BodyScanStep("Hombros", "Déjalos caer lejos de las orejas al exhalar despacio."),
    BodyScanStep("Manos", "Abre las palmas y afloja la tensión en los dedos."),
    BodyScanStep("Frente", "Suaviza el entrecejo y descansa la mirada un segundo.")
)

@Composable
fun RelaxScreen(
    selectedCompanionId: CompanionId,
    currentAffirmation: String,
    isGeneratingAffirmation: Boolean,
    worryNotesState: UiState<List<WorryNote>>,
    isReframingWorry: Boolean,
    onPickLocalAffirmation: (String) -> Unit,
    onGenerateAffirmation: () -> Unit,
    onSubmitWorry: (String, Boolean) -> Unit,
    onDeleteWorry: (String) -> Unit,
    onGrantWellnessBonus: (String, Int) -> Unit
) {
    val activeSpec = CompanionCatalog.get(selectedCompanionId)
    val companionAffirmations = remember(selectedCompanionId) {
        activeSpec.affirmations + listOf(
            "Puedo ir pasito a pasito; incluso descansar forma parte de florecer.",
            "Mis emociones tienen permiso de existir y de pasar como nubecitas suaves.",
            "No necesito resolver toda la semana hoy; me basta con este momentito."
        )
    }

    var selectedPattern by remember { mutableStateOf(BreathingPattern.BOX_4444) }
    var isRunning by remember { mutableStateOf(false) }
    var phaseIndex by remember { mutableIntStateOf(0) } // 0=Inhala, 1=Sostén, 2=Exhala, 3=Descansa
    var secondsLeft by remember { mutableIntStateOf(selectedPattern.inhaleSec) }
    var cyclesDone by remember { mutableIntStateOf(0) }
    var awardedBreathingBonus by remember { mutableStateOf(false) }
    var affirmationIdx by remember { mutableIntStateOf(0) }
    var worryText by rememberSaveable { mutableStateOf("") }
    var showSupportDialog by remember { mutableStateOf(false) }

    val groundingChecked = remember { mutableStateListOf(false, false, false, false, false) }
    var awardedGroundingBonus by remember { mutableStateOf(false) }

    val bodyScanChecked = remember { mutableStateListOf(false, false, false, false) }
    var awardedBodyScanBonus by remember { mutableStateOf(false) }

    if (showSupportDialog) {
        SupportResourcesDialog(onDismiss = { showSupportDialog = false })
    }

    val activePhases = remember(selectedPattern) {
        buildList {
            if (selectedPattern.inhaleSec > 0) add(Triple("Inhala", selectedPattern.inhaleSec, 1.0f))
            if (selectedPattern.holdSec > 0) add(Triple("Sostén", selectedPattern.holdSec, 1.0f))
            if (selectedPattern.exhaleSec > 0) add(Triple("Exhala", selectedPattern.exhaleSec, 0.56f))
            if (selectedPattern.pauseSec > 0) add(Triple("Descansa", selectedPattern.pauseSec, 0.56f))
        }
    }

    val safePhaseIndex = phaseIndex.coerceIn(0, activePhases.lastIndex)
    val currentPhase = activePhases[safePhaseIndex]

    LaunchedEffect(isRunning, selectedPattern) {
        if (!isRunning) return@LaunchedEffect
        while (isRunning) {
            delay(1000L)
            if (secondsLeft > 1) {
                secondsLeft -= 1
            } else {
                val nextIdx = (phaseIndex + 1) % activePhases.size
                if (nextIdx == 0) {
                    cyclesDone += 1
                    if (!awardedBreathingBonus) {
                        awardedBreathingBonus = true
                        onGrantWellnessBonus("🌬️ Ciclo de respiración completado", 10)
                    }
                }
                phaseIndex = nextIdx
                secondsLeft = activePhases[nextIdx].second
            }
        }
    }

    val circleScale by animateFloatAsState(
        targetValue = if (isRunning) currentPhase.third else 0.72f,
        animationSpec = tween(
            durationMillis = if (isRunning) (currentPhase.second * 850).coerceAtLeast(600) else 500,
            easing = FastOutSlowInEasing
        ),
        label = "breathing_circle_scale"
    )

    val worryNotes = (worryNotesState as? UiState.Success)?.data.orEmpty()

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    SectionHeader(
                        title = "Espacio de calma",
                        subtitle = "Baja el ruido un minutito junto a ${activeSpec.name}.",
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = { showSupportDialog = true },
                        modifier = Modifier.testTag("relax_support_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FavoriteBorder,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Ayuda real")
                    }
                }
            }

            // Guided breathing card with calm sky art & animated Canvas halo
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.extraLarge,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(106.dp)
                                .clip(MaterialTheme.shapes.large)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_calm_sky),
                                contentDescription = "Cielo tranquilo en acuarela",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            Surface(
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                                shape = CircleShape,
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(10.dp)
                            ) {
                                Text(
                                    text = "Ciclos completados: $cyclesDone",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                            if (awardedBreathingBonus) {
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.92f),
                                    shape = CircleShape,
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(10.dp)
                                ) {
                                    Text(
                                        text = "+10 vínculo",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            BreathingPattern.entries.forEach { pattern ->
                                FilterChip(
                                    selected = selectedPattern == pattern,
                                    onClick = {
                                        selectedPattern = pattern
                                        isRunning = false
                                        phaseIndex = 0
                                        secondsLeft = pattern.inhaleSec
                                    },
                                    label = {
                                        Text(
                                            text = pattern.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1
                                        )
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        val outerColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.2f)
                        val midColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
                        val coreColor = MaterialTheme.colorScheme.surface
                        Box(
                            modifier = Modifier.size(210.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val maxRadius = size.minDimension / 2f
                                drawCircle(
                                    color = outerColor,
                                    radius = maxRadius * circleScale
                                )
                                drawCircle(
                                    brush = Brush.radialGradient(
                                        colors = listOf(midColor, outerColor)
                                    ),
                                    radius = maxRadius * 0.82f * circleScale
                                )
                                drawCircle(
                                    color = coreColor,
                                    radius = maxRadius * 0.52f * circleScale.coerceAtLeast(0.62f)
                                )
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = if (isRunning) currentPhase.first else "Listo",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = if (isRunning) "${secondsLeft}s" else "Toca iniciar",
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Button(
                                onClick = { isRunning = !isRunning },
                                modifier = Modifier.testTag("relax_breathing_toggle_button"),
                                shape = MaterialTheme.shapes.medium
                            ) {
                                Icon(
                                    imageVector = if (isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = null
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (isRunning) "Pausar" else "Iniciar")
                            }
                            OutlinedButton(
                                onClick = {
                                    isRunning = false
                                    phaseIndex = 0
                                    secondsLeft = selectedPattern.inhaleSec
                                    cyclesDone = 0
                                    awardedBreathingBonus = false
                                },
                                shape = MaterialTheme.shapes.medium
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Replay,
                                    contentDescription = "Reiniciar respiración"
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Reiniciar")
                            }
                        }
                    }
                }
            }

            // Frasco de preocupaciones (Worry Jar) with AI Reframing
            item {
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
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CompanionAvatar(companionId = selectedCompanionId, size = 38.dp, borderWidth = 1.5.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Frasco de preocupaciones",
                                    style = MaterialTheme.typography.titleLarge
                                )
                                Text(
                                    text = "Suelta algo que pese o pide a ${activeSpec.name} una mirada más amable.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        OutlinedTextField(
                            value = worryText,
                            onValueChange = { worryText = it.take(500) },
                            label = { Text("¿Qué te da vueltas hoy?") },
                            placeholder = { Text("Escríbelo y déjalo salir aquí...") },
                            minLines = 2,
                            maxLines = 4,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("worry_jar_input")
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    val clean = worryText.trim()
                                    if (clean.isNotEmpty()) {
                                        worryText = ""
                                        onSubmitWorry(clean, false)
                                    }
                                },
                                enabled = worryText.isNotBlank() && !isReframingWorry,
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("worry_jar_release_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Air,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Soltar", maxLines = 1)
                            }
                            Button(
                                onClick = {
                                    val clean = worryText.trim()
                                    if (clean.isNotEmpty()) {
                                        worryText = ""
                                        onSubmitWorry(clean, true)
                                    }
                                },
                                enabled = worryText.isNotBlank() && !isReframingWorry,
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier
                                    .weight(1.3f)
                                    .testTag("worry_jar_reframe_button")
                            ) {
                                if (isReframingWorry) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Pedir perspectiva", maxLines = 1)
                            }
                        }
                    }
                }
            }

            if (worryNotes.isNotEmpty()) {
                items(worryNotes.take(4), key = { it.id.ifEmpty { it.hashCode().toString() } }) { note ->
                    WorryNoteCard(note = note, onDelete = { onDeleteWorry(note.id) })
                }
            }

            // Cozy Affirmation Card Deck
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Afirmación de bolsillo · ${activeSpec.name}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                        AnimatedContent(
                            targetState = currentAffirmation,
                            label = "affirmation_animation"
                        ) { text ->
                            Text(
                                text = "“$text”",
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontStyle = FontStyle.Italic
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(
                                onClick = {
                                    affirmationIdx = (affirmationIdx + 1) % companionAffirmations.size
                                    onPickLocalAffirmation(companionAffirmations[affirmationIdx])
                                },
                                shape = MaterialTheme.shapes.medium
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Otra tarjeta")
                            }
                            Button(
                                onClick = onGenerateAffirmation,
                                enabled = !isGeneratingAffirmation,
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier.testTag("relax_ai_affirmation_button")
                            ) {
                                if (isGeneratingAffirmation) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Con IA")
                            }
                        }
                    }
                }
            }

            // Grounding 5-4-3-2-1 interactive checklist
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Anclaje 5-4-3-2-1",
                                    style = MaterialTheme.typography.titleLarge
                                )
                                Text(
                                    text = if (groundingChecked.all { it }) "¡Lo completaste! Vuelves al presente."
                                    else "Vuelve suavecito al momento presente (+10 vínculo)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (groundingChecked.all { it }) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (groundingChecked.any { it }) {
                                OutlinedButton(
                                    onClick = {
                                        for (i in groundingChecked.indices) groundingChecked[i] = false
                                        awardedGroundingBonus = false
                                    },
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                                ) {
                                    Text("Limpiar")
                                }
                            }
                        }

                        groundingSteps.forEachIndexed { index, step ->
                            val checked = groundingChecked[index]
                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                color = if (checked) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
                                else MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        groundingChecked[index] = !checked
                                        if (!awardedGroundingBonus && groundingChecked.all { it }) {
                                            awardedGroundingBonus = true
                                            onGrantWellnessBonus("🌿 Anclaje 5-4-3-2-1 completado", 10)
                                        }
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Icon(
                                        imageVector = if (checked) Icons.Rounded.CheckCircle
                                        else Icons.Rounded.RadioButtonUnchecked,
                                        contentDescription = step.sense,
                                        tint = if (checked) MaterialTheme.colorScheme.secondary
                                        else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Column {
                                        Text(
                                            text = "${step.count} · ${step.sense}",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = step.hint,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Escaneo corporal rápido (Body Scan micro-pause)
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SelfImprovement,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Column {
                                    Text(
                                        text = "Escaneo corporal rápido",
                                        style = MaterialTheme.typography.titleLarge
                                    )
                                    Text(
                                        text = if (bodyScanChecked.all { it }) "Tu cuerpo se siente un poquito más ligero."
                                        else "Micro-pausa para soltar tensión (+10 vínculo)",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (bodyScanChecked.all { it }) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (bodyScanChecked.any { it }) {
                                OutlinedButton(
                                    onClick = {
                                        for (i in bodyScanChecked.indices) bodyScanChecked[i] = false
                                        awardedBodyScanBonus = false
                                    },
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                                ) {
                                    Text("Limpiar")
                                }
                            }
                        }

                        bodyScanSteps.forEachIndexed { index, step ->
                            val checked = bodyScanChecked[index]
                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                color = if (checked) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                else MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        bodyScanChecked[index] = !checked
                                        if (!awardedBodyScanBonus && bodyScanChecked.all { it }) {
                                            awardedBodyScanBonus = true
                                            onGrantWellnessBonus("✨ Micro-pausa corporal completada", 10)
                                        }
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Icon(
                                        imageVector = if (checked) Icons.Rounded.CheckCircle
                                        else Icons.Rounded.RadioButtonUnchecked,
                                        contentDescription = step.area,
                                        tint = if (checked) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Column {
                                        Text(
                                            text = step.area,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = step.cue,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(10.dp)) }
        }
    }
}

@Composable
private fun WorryNoteCard(note: WorryNote, onDelete: () -> Unit) {
    val cid = CompanionId.fromRaw(note.companionId)
    val spec = CompanionCatalog.get(cid)
    val isTransformed = note.status == "TRANSFORMADA"

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    shape = CircleShape,
                    color = if (isTransformed) MaterialTheme.colorScheme.secondaryContainer
                    else MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Text(
                        text = if (isTransformed) "✨ Con perspectiva" else "🍃 Soltada al viento",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isTransformed) MaterialTheme.colorScheme.onSecondaryContainer
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Eliminar nota del frasco",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Text(
                text = note.text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (!note.reframeNote.isNullOrBlank()) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        CompanionAvatar(companionId = cid, size = 26.dp, borderWidth = 1.dp)
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Perspectiva de ${spec.name}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = note.reframeNote,
                                style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}
