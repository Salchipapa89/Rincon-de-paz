package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.BondMath
import com.example.data.CompanionBond
import com.example.data.CompanionCatalog
import com.example.data.CompanionId
import com.example.data.CompanionSpec
import com.example.data.GiftReward
import com.example.data.VirtualGift
import com.example.ui.components.BondProgressBar
import com.example.ui.components.CompanionAvatar
import com.example.ui.components.SectionHeader
import com.example.ui.components.companionAccentColor
import com.example.ui.components.companionContainerColor

@Composable
fun CompanionsScreen(
    selectedCompanionId: CompanionId,
    bonds: Map<CompanionId, CompanionBond>,
    giftInventory: Map<String, Long>,
    chatGiftProgress: Int,
    isClaimingGiftId: String?,
    onBack: () -> Unit,
    onSelectCompanion: (CompanionId) -> Unit,
    onSendVirtualGift: (CompanionId, VirtualGift) -> Unit,
    onClaimGift: (CompanionId, GiftReward) -> Unit,
    onOpenChat: () -> Unit
) {
    BackHandler(onBack = onBack)

    var previewGift by remember { mutableStateOf<Pair<CompanionSpec, GiftReward>?>(null) }
    val activeSpec = CompanionCatalog.get(selectedCompanionId)
    val activeBond = bonds[selectedCompanionId]
    val activeXp = (activeBond?.xp ?: 0L).toInt()
    val activeLevel = BondMath.levelForXp(activeXp)
    val activeMemories = activeBond?.favoriteMemories.orEmpty()

    if (previewGift != null) {
        val (spec, gift) = previewGift!!
        val bond = bonds[spec.companionId]
        val contentText = if (gift.isAiLetter && !bond?.unlockedLetter.isNullOrBlank()) {
            bond?.unlockedLetter.orEmpty()
        } else {
            gift.message
        }
        AlertDialog(
            onDismissRequest = { previewGift = null },
            icon = {
                Text(text = gift.emoji, style = MaterialTheme.typography.displayLarge)
            },
            title = {
                Text(
                    text = "${gift.title} · ${spec.name}",
                    style = MaterialTheme.typography.headlineSmall,
                    textAlign = TextAlign.Center
                )
            },
            text = {
                Text(
                    text = contentText,
                    style = MaterialTheme.typography.bodyLarge.copy(fontStyle = FontStyle.Italic),
                    textAlign = TextAlign.Center
                )
            },
            confirmButton = {
                TextButton(onClick = { previewGift = null }) {
                    Text("¡Qué lindo!")
                }
            }
        )
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
        ) {
            Surface(
                color = MaterialTheme.colorScheme.background,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("companions_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Volver"
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Compañeras",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = activeSpec.themeName,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    FilledTonalButton(
                        onClick = onOpenChat,
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Text("Charlar")
                    }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                item {
                    SectionHeader(
                        title = "Elige tu compañera",
                        subtitle = "Cambia el tema visual y sigue tu vínculo con cada una."
                    )
                }

                // 3 Character Selector & Bond Bar Cards
                items(CompanionCatalog.all, key = { it.companionId.id }) { spec ->
                    val bond = bonds[spec.companionId]
                    val xp = (bond?.xp ?: 0L).toInt()
                    val level = BondMath.levelForXp(xp)
                    val isSelected = spec.companionId == selectedCompanionId
                    val accent = companionAccentColor(spec.companionId)
                    val container = companionContainerColor(spec.companionId)

                    CharacterBondCard(
                        spec = spec,
                        xp = xp,
                        level = level,
                        interactions = (bond?.interactions ?: 0L).toInt(),
                        claimedCount = bond?.claimedGifts?.size ?: 0,
                        isSelected = isSelected,
                        accent = accent,
                        container = container,
                        onSelect = { onSelectCompanion(spec.companionId) }
                    )
                }

                // Minimal open-canvas virtual gifts row with progressive inventory
                item {
                    val totalOwned = remember(giftInventory) {
                        CompanionCatalog.virtualGifts.sumOf {
                            (giftInventory[it.id] ?: 0L).toInt().coerceAtLeast(0)
                        }
                    }
                    val clampedChatProgress = chatGiftProgress.coerceIn(0, 3)

                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(top = 6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Un detalle para ${activeSpec.name}",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = if (totalOwned > 0) "$totalOwned disponibles" else "Sin detalles aún",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (totalOwned > 0) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }

                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(CompanionCatalog.virtualGifts, key = { it.id }) { gift ->
                                val count = (giftInventory[gift.id] ?: 0L).toInt().coerceAtLeast(0)
                                val owned = count > 0

                                Surface(
                                    onClick = { onSendVirtualGift(selectedCompanionId, gift) },
                                    shape = MaterialTheme.shapes.large,
                                    color = if (owned) {
                                        MaterialTheme.colorScheme.surface
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerLow
                                    },
                                    modifier = Modifier.testTag("virtual_gift_${gift.id}")
                                ) {
                                    Box(modifier = Modifier.widthIn(min = 104.dp)) {
                                        Surface(
                                            shape = CircleShape,
                                            color = if (owned) {
                                                MaterialTheme.colorScheme.primaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.surfaceContainerHigh
                                            },
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(top = 8.dp, end = 8.dp)
                                        ) {
                                            Text(
                                                text = if (owned) "×$count" else "0",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (owned) {
                                                    MaterialTheme.colorScheme.onPrimaryContainer
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                },
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                        Column(
                                            modifier = Modifier
                                                .align(Alignment.Center)
                                                .padding(
                                                    start = 14.dp,
                                                    end = 14.dp,
                                                    top = 20.dp,
                                                    bottom = 12.dp
                                                ),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Text(
                                                text = gift.emoji,
                                                style = MaterialTheme.typography.headlineSmall,
                                                modifier = Modifier.alpha(if (owned) 1f else 0.45f)
                                            )
                                            Text(
                                                text = gift.label,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = if (owned) {
                                                    MaterialTheme.colorScheme.onSurface
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                },
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "+${gift.xpBonus} XP",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (owned) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Minimalist how-to-earn guide & chat gift progress
                        Surface(
                            shape = MaterialTheme.shapes.large,
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Cómo conseguirlos",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Nota linda · $clampedChatProgress/3 mensajes",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { clampedChatProgress / 3f },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(CircleShape),
                                    color = MaterialTheme.colorScheme.primary,
                                    trackColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                                    strokeCap = StrokeCap.Round
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    CompanionCatalog.virtualGifts.forEach { gift ->
                                        val count = (giftInventory[gift.id] ?: 0L).toInt().coerceAtLeast(0)
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Text(
                                                text = gift.emoji,
                                                style = MaterialTheme.typography.bodyLarge
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = gift.label,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                Text(
                                                    text = gift.earnHint,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Text(
                                                text = "×$count",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = if (count > 0) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Unlockable Milestone Gifts (Regalos) for Active Companion
                item {
                    SectionHeader(
                        title = "Regalos de ${activeSpec.name}",
                        subtitle = "Al subir su barra de vínculo desbloqueas recuerdos y una carta hecha con IA."
                    )
                }

                items(activeSpec.gifts, key = { "${activeSpec.companionId.id}_${it.id}" }) { gift ->
                    val unlocked = activeLevel >= gift.requiredLevel
                    val claimed = activeBond?.claimedGifts?.contains(gift.id) == true
                    val isClaiming = isClaimingGiftId == "${activeSpec.companionId.id}_${gift.id}"

                    GiftRewardRow(
                        gift = gift,
                        unlocked = unlocked,
                        claimed = claimed,
                        isClaiming = isClaiming,
                        onClaim = { onClaimGift(activeSpec.companionId, gift) },
                        onOpen = { previewGift = activeSpec to gift }
                    )
                }

                // Favorite Memories saved from Chat
                item {
                    AnimatedVisibility(visible = activeMemories.isNotEmpty()) {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.large,
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surface
                            )
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Favorite,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "Recuerdos guardados con ${activeSpec.name}",
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                }
                                activeMemories.forEach { quote ->
                                    Surface(
                                        shape = MaterialTheme.shapes.small,
                                        color = MaterialTheme.colorScheme.surfaceContainerLowest
                                    ) {
                                        Text(
                                            text = "“$quote”",
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                fontStyle = FontStyle.Italic
                                            ),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(12.dp)
                                        )
                                    }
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

@Composable
private fun CharacterBondCard(
    spec: CompanionSpec,
    xp: Int,
    level: Int,
    interactions: Int,
    claimedCount: Int,
    isSelected: Boolean,
    accent: androidx.compose.ui.graphics.Color,
    container: androidx.compose.ui.graphics.Color,
    onSelect: () -> Unit
) {
    val nextXp = BondMath.nextLevelXp(xp)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onSelect)
            .testTag("companion_card_${spec.companionId.id}"),
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = if (isSelected) BorderStroke(1.5.dp, accent.copy(alpha = 0.65f)) else null
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                CompanionAvatar(
                    companionId = spec.companionId,
                    size = 72.dp,
                    borderWidth = 3.dp,
                    borderColor = container
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = spec.name,
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Surface(
                            shape = CircleShape,
                            color = container
                        ) {
                            Text(
                                text = spec.archetype,
                                style = MaterialTheme.typography.labelSmall,
                                color = accent,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(accent)
                        )
                        Icon(
                            imageVector = Icons.Rounded.Palette,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = spec.themeName,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = spec.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Individual Bond Progress Bar
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Vínculo · Nivel $level (${BondMath.levelTitle(level)})",
                        style = MaterialTheme.typography.labelLarge,
                        color = accent
                    )
                    Text(
                        text = if (nextXp != null) "$xp / $nextXp XP" else "$xp XP · Máx",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                BondProgressBar(
                    xp = xp,
                    accentColor = accent,
                    trackColor = container.copy(alpha = 0.65f),
                    height = 10.dp
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "$interactions gestos · $claimedCount/${spec.gifts.size} regalos",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (isSelected) {
                    Surface(
                        shape = CircleShape,
                        color = container
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Activa",
                                style = MaterialTheme.typography.labelMedium,
                                color = accent
                            )
                        }
                    }
                } else {
                    Button(
                        onClick = onSelect,
                        colors = ButtonDefaults.buttonColors(containerColor = accent),
                        shape = MaterialTheme.shapes.medium,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("select_companion_${spec.companionId.id}")
                    ) {
                        Text("Elegir tema")
                    }
                }
            }
        }
    }
}

@Composable
private fun GiftRewardRow(
    gift: GiftReward,
    unlocked: Boolean,
    claimed: Boolean,
    isClaiming: Boolean,
    onClaim: () -> Unit,
    onOpen: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = when {
                claimed -> MaterialTheme.colorScheme.surface
                unlocked -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                else -> MaterialTheme.colorScheme.surfaceContainerLow
            }
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                modifier = Modifier.size(48.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (unlocked) {
                        Text(text = gift.emoji, style = MaterialTheme.typography.titleLarge)
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = "Bloqueado",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = gift.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = gift.subtitle + if (gift.isAiLetter) " · Con IA" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            when {
                claimed -> {
                    OutlinedButton(onClick = onOpen) {
                        Text("Abrir")
                    }
                }
                unlocked -> {
                    Button(
                        onClick = onClaim,
                        enabled = !isClaiming,
                        modifier = Modifier.testTag("claim_gift_${gift.id}")
                    ) {
                        if (isClaiming) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        } else {
                            Icon(
                                imageVector = if (gift.isAiLetter) Icons.Rounded.AutoAwesome else Icons.Rounded.CardGiftcard,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Reclamar")
                        }
                    }
                }
                else -> {
                    Text(
                        text = "Niv. ${gift.requiredLevel}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(end = 6.dp)
                    )
                }
            }
        }
    }
}
