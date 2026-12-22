package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Spa
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.BondMath
import com.example.data.CompanionBond
import com.example.data.CompanionCatalog
import com.example.data.CompanionId
import com.example.data.MoodEntry
import com.example.data.MoodType
import com.example.data.ProjectStatus
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.data.WellnessProject
import com.example.ui.components.BondProgressBar
import com.example.ui.components.CompanionAvatar
import com.example.ui.components.SupportResourcesDialog
import com.example.ui.components.companionAccentColor
import com.example.ui.components.companionContainerColor

@Composable
fun HomeScreen(
    displayName: String,
    selectedCompanionId: CompanionId,
    bondsState: UiState<Map<CompanionId, CompanionBond>>,
    profileState: UiState<UserProfile?>,
    moodEntriesState: UiState<List<MoodEntry>>,
    projectsState: UiState<List<WellnessProject>>,
    dailyQuote: String,
    isGeneratingQuote: Boolean,
    onRefreshQuote: () -> Unit,
    onQuickMoodCheckIn: (MoodType) -> Unit,
    onSelectCompanion: (CompanionId) -> Unit,
    onNavigateToCompanions: () -> Unit,
    onNavigateToChat: () -> Unit,
    onNavigateToJournal: () -> Unit,
    onNavigateToStats: () -> Unit,
    onNavigateToRelax: () -> Unit,
    onNavigateToGoals: () -> Unit,
    onSignOut: () -> Unit
) {
    var showSupportDialog by remember { mutableStateOf(false) }

    val activeSpec = CompanionCatalog.get(selectedCompanionId)
    val bondsMap = (bondsState as? UiState.Success)?.data.orEmpty()
    val profile = (profileState as? UiState.Success)?.data
    val greetingName = profile?.displayName?.takeIf { it.isNotBlank() } ?: displayName
    val entries = (moodEntriesState as? UiState.Success)?.data.orEmpty()
    val projects = (projectsState as? UiState.Success)?.data.orEmpty()
    val activeProjects = projects.filter { ProjectStatus.fromRaw(it.status) == ProjectStatus.ACTIVO }
    val todayMood = entries.firstOrNull()?.mood?.let { MoodType.fromRaw(it) }

    val hasUnclaimedGift = CompanionCatalog.all.any { spec ->
        val bond = bondsMap[spec.companionId]
        val level = BondMath.levelForXp((bond?.xp ?: 0L).toInt())
        spec.gifts.any { level >= it.requiredLevel && bond?.claimedGifts?.contains(it.id) != true }
    }

    if (showSupportDialog) {
        SupportResourcesDialog(onDismiss = { showSupportDialog = false })
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            // Minimal greeting header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .clip(MaterialTheme.shapes.medium)
                            .clickable(onClick = onNavigateToCompanions)
                            .padding(vertical = 4.dp)
                    ) {
                        CompanionAvatar(
                            companionId = selectedCompanionId,
                            size = 44.dp,
                            borderWidth = 2.dp,
                            borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                        )
                        Column {
                            Text(
                                text = "Hola, $greetingName",
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${activeSpec.name} · ${activeSpec.themeName}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Row {
                        IconButton(
                            onClick = { showSupportDialog = true },
                            modifier = Modifier.testTag("home_support_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FavoriteBorder,
                                contentDescription = "Recursos de apoyo real",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = onSignOut,
                            modifier = Modifier.testTag("home_sign_out_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Logout,
                                contentDescription = "Cerrar sesión",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Sleek full-bleed hero banner with soft gradient scrim
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp)
                        .clip(MaterialTheme.shapes.extraLarge)
                        .clickable(onClick = onNavigateToChat)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_clubroom_banner),
                        contentDescription = "Ventana soleada de Rincón Alba",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        Color.Black.copy(alpha = 0.56f)
                                    )
                                )
                            )
                    )
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 16.dp),
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Rincón Alba",
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White
                            )
                            Text(
                                text = activeSpec.greeting,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.9f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Button(
                            onClick = onNavigateToChat,
                            modifier = Modifier.testTag("home_open_chat_button"),
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.surface,
                                contentColor = MaterialTheme.colorScheme.primary
                            ),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
                        ) {
                            Text("Charlar")
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            // Open-canvas companion switcher & slender bond bars (no nested borders)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Compañeras",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        TextButton(
                            onClick = onNavigateToCompanions,
                            modifier = Modifier.testTag("home_open_companions_button")
                        ) {
                            if (hasUnclaimedGift) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Regalo disponible")
                            } else {
                                Text("Vínculo y regalos")
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CompanionCatalog.all.forEach { spec ->
                            val bond = bondsMap[spec.companionId]
                            val xp = (bond?.xp ?: 0L).toInt()
                            val level = BondMath.levelForXp(xp)
                            val isSelected = spec.companionId == selectedCompanionId
                            val accent = companionAccentColor(spec.companionId)
                            val container = companionContainerColor(spec.companionId)

                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(MaterialTheme.shapes.large)
                                    .clickable { onSelectCompanion(spec.companionId) }
                                    .padding(vertical = 8.dp, horizontal = 6.dp)
                                    .testTag("home_companion_${spec.companionId.id}")
                            ) {
                                CompanionAvatar(
                                    companionId = spec.companionId,
                                    size = if (isSelected) 58.dp else 52.dp,
                                    borderWidth = if (isSelected) 2.5.dp else 0.dp,
                                    borderColor = if (isSelected) accent else Color.Transparent
                                )
                                Text(
                                    text = spec.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (isSelected) MaterialTheme.colorScheme.onBackground
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "Niv. $level",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isSelected) accent
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                BondProgressBar(
                                    xp = xp,
                                    accentColor = if (isSelected) accent else accent.copy(alpha = 0.55f),
                                    trackColor = container.copy(alpha = 0.5f),
                                    height = 4.dp,
                                    modifier = Modifier.padding(horizontal = 8.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Quiet editorial daily quote block (left accent rule instead of heavy box)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .width(3.dp)
                            .height(52.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.7f))
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Nota de ${activeSpec.name}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        AnimatedContent(
                            targetState = dailyQuote,
                            label = "daily_quote_animation"
                        ) { quote ->
                            Text(
                                text = "“$quote”",
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontStyle = FontStyle.Italic
                                ),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                    IconButton(
                        onClick = onRefreshQuote,
                        enabled = !isGeneratingQuote,
                        modifier = Modifier.testTag("refresh_daily_note_button")
                    ) {
                        if (isGeneratingQuote) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Generar nueva nota de ${activeSpec.name}",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            // Minimal quick mood check-in pills
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "¿Cómo te sientes hoy?",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        if (todayMood != null) {
                            Text(
                                text = "${todayMood.emoji} ${todayMood.labelEs}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(MoodType.entries) { mood ->
                            val isLatest = todayMood == mood
                            Surface(
                                onClick = { onQuickMoodCheckIn(mood) },
                                shape = CircleShape,
                                color = if (isLatest) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier.testTag("quick_mood_${mood.name.lowercase()}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(text = mood.emoji, style = MaterialTheme.typography.bodyMedium)
                                    Text(
                                        text = mood.labelEs,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (isLatest) MaterialTheme.colorScheme.onPrimaryContainer
                                        else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Calm monochrome shortcut row
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MinimalShortcutTile(
                        icon = Icons.Outlined.ChatBubbleOutline,
                        title = "Chat",
                        onClick = onNavigateToChat,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("shortcut_chat_card")
                    )
                    MinimalShortcutTile(
                        icon = Icons.Outlined.Spa,
                        title = "Calma",
                        onClick = onNavigateToRelax,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("shortcut_relax_card")
                    )
                    MinimalShortcutTile(
                        icon = Icons.Outlined.Book,
                        title = "Diario",
                        onClick = onNavigateToJournal,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("shortcut_journal_card")
                    )
                    MinimalShortcutTile(
                        icon = Icons.Outlined.BarChart,
                        title = "Gráficos",
                        onClick = onNavigateToStats,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("shortcut_stats_card")
                    )
                }
            }

            // Quiet active projects summary
            item {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 0.dp,
                    modifier = Modifier.fillMaxWidth()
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
                                text = "Tus metas",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            TextButton(
                                onClick = onNavigateToGoals,
                                modifier = Modifier.testTag("home_view_goals_button")
                            ) {
                                Text("Ver todas")
                            }
                        }

                        if (activeProjects.isEmpty()) {
                            Text(
                                text = "Sin metas activas aún. Añade un paso pequeño cuando te sientas listo.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            activeProjects.take(2).forEach { project ->
                                val progressFraction = (project.progress / 100f).coerceIn(0f, 1f)
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = project.title,
                                            style = MaterialTheme.typography.bodyMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "${project.progress}%",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    LinearProgressIndicator(
                                        progress = { progressFraction },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(5.dp)
                                            .clip(CircleShape),
                                        color = MaterialTheme.colorScheme.primary,
                                        trackColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                        strokeCap = StrokeCap.Round
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(6.dp)) }
        }
    }
}

@Composable
private fun MinimalShortcutTile(
    icon: ImageVector,
    title: String,
    badge: String? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 16.dp, horizontal = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = if (badge != null) "$title · $badge" else title,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
    }
}
