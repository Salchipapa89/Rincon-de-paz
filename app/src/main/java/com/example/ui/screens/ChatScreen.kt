package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.BondMath
import com.example.data.ChatMessage
import com.example.data.CompanionBond
import com.example.data.CompanionCatalog
import com.example.data.CompanionId
import com.example.data.UiState
import com.example.ui.AiTaskState
import com.example.ui.components.BondGainBadge
import com.example.ui.components.BondProgressBar
import com.example.ui.components.CompanionAvatar
import com.example.ui.components.CozyErrorCard
import com.example.ui.components.CozyLoadingBlock
import com.example.ui.components.SupportResourcesDialog

private val chatReactions = listOf("❤️", "😊", "✨", "🫂")

@Composable
fun ChatScreen(
    selectedCompanionId: CompanionId,
    bondsState: UiState<Map<CompanionId, CompanionBond>>,
    chatState: UiState<List<ChatMessage>>,
    aiState: AiTaskState,
    lastBondGainText: String?,
    onSendMessage: (String, Int) -> Unit,
    onReactMessage: (ChatMessage, String) -> Unit,
    onSaveMemory: (ChatMessage) -> Unit,
    onOpenCompanions: () -> Unit,
    onClearError: () -> Unit,
    onClearHistory: () -> Unit
) {
    var inputText by rememberSaveable { mutableStateOf("") }
    var showClearDialog by remember { mutableStateOf(false) }
    var showSupportDialog by remember { mutableStateOf(false) }
    var activeReactionMessageId by remember { mutableStateOf<String?>(null) }
    val listState = rememberLazyListState()

    val spec = CompanionCatalog.get(selectedCompanionId)
    val bondsMap = (bondsState as? UiState.Success)?.data.orEmpty()
    val xp = (bondsMap[selectedCompanionId]?.xp ?: 0L).toInt()
    val level = BondMath.levelForXp(xp)

    val allMessages = (chatState as? UiState.Success)?.data.orEmpty()
    val messages = remember(allMessages, selectedCompanionId) {
        allMessages.filter { CompanionId.fromRaw(it.companionId) == selectedCompanionId }
    }
    val isBusy = aiState is AiTaskState.Loading || aiState is AiTaskState.Streaming

    LaunchedEffect(messages.size, aiState, selectedCompanionId) {
        val totalItems = messages.size + if (aiState !is AiTaskState.Idle) 1 else 0
        if (totalItems > 0) {
            listState.animateScrollToItem(totalItems - 1)
        }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text("¿Reiniciar charla con ${spec.name}?") },
            text = { Text("Esto borrará solo los mensajes actuales con ${spec.name}. Tu vínculo y regalos seguirán intactos.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearDialog = false
                        onClearHistory()
                    }
                ) {
                    Text(stringResource(R.string.action_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    if (showSupportDialog) {
        SupportResourcesDialog(onDismiss = { showSupportDialog = false })
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
        ) {
            // Minimal header with thin integrated bond bar
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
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
                            .clickable(onClick = onOpenCompanions)
                            .padding(vertical = 2.dp)
                    ) {
                        CompanionAvatar(
                            companionId = selectedCompanionId,
                            size = 42.dp,
                            borderWidth = 1.5.dp,
                            borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                        )
                        Column {
                            Text(
                                text = spec.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (isBusy) "Escribiendo…" else "${spec.archetype} · Niv. $level",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    Row {
                        IconButton(
                            onClick = onOpenCompanions,
                            modifier = Modifier.testTag("chat_open_gifts_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CardGiftcard,
                                contentDescription = "Ver compañeras y regalos",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = { showSupportDialog = true },
                            modifier = Modifier.testTag("chat_support_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FavoriteBorder,
                                contentDescription = "Recursos de ayuda real",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (messages.isNotEmpty()) {
                            IconButton(
                                onClick = { showClearDialog = true },
                                modifier = Modifier.testTag("chat_clear_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteSweep,
                                    contentDescription = "Limpiar conversación",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                BondProgressBar(
                    xp = xp,
                    height = 3.dp,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerLow
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

            AnimatedVisibility(
                visible = lastBondGainText != null,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    BondGainBadge(text = lastBondGainText.orEmpty())
                }
            }

            when (chatState) {
                is UiState.Loading -> {
                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        CozyLoadingBlock("Abriendo tu chat con ${spec.name}...")
                    }
                }
                is UiState.Error -> {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(20.dp)
                    ) {
                        CozyErrorCard(message = chatState.message)
                    }
                }
                is UiState.Success -> {
                    if (messages.isEmpty() && aiState is AiTaskState.Idle) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .padding(horizontal = 28.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                CompanionAvatar(
                                    companionId = selectedCompanionId,
                                    size = 84.dp,
                                    borderWidth = 2.5.dp,
                                    borderColor = MaterialTheme.colorScheme.primaryContainer
                                )
                                Text(
                                    text = spec.chatEmptyTitle,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = spec.chatEmptySubtitle,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    spec.starterPrompts.take(3).forEach { prompt ->
                                        Surface(
                                            onClick = { if (!isBusy) onSendMessage(prompt, 12) },
                                            shape = CircleShape,
                                            color = MaterialTheme.colorScheme.surface
                                        ) {
                                            Text(
                                                text = prompt,
                                                style = MaterialTheme.typography.labelLarge,
                                                color = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(messages, key = { it.id.ifEmpty { it.hashCode().toString() } }) { msg ->
                                val isUser = msg.sender == "user"
                                val expanded = activeReactionMessageId == msg.id
                                ChatBubble(
                                    isUser = isUser,
                                    companionId = selectedCompanionId,
                                    text = msg.text,
                                    reaction = msg.reaction,
                                    showActions = !isUser && expanded,
                                    onTapBubble = {
                                        if (!isUser && msg.id.isNotBlank()) {
                                            activeReactionMessageId = if (expanded) null else msg.id
                                        }
                                    },
                                    onPickReaction = { emoji ->
                                        onReactMessage(msg, emoji)
                                        activeReactionMessageId = null
                                    },
                                    onSaveMemory = {
                                        onSaveMemory(msg)
                                        activeReactionMessageId = null
                                    }
                                )
                            }
                            when (aiState) {
                                is AiTaskState.Loading -> {
                                    item(key = "ai_loading") {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            CompanionAvatar(companionId = selectedCompanionId, size = 28.dp, borderWidth = 0.dp)
                                            Surface(
                                                shape = RoundedCornerShape(18.dp),
                                                color = MaterialTheme.colorScheme.surface
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    CircularProgressIndicator(
                                                        modifier = Modifier.size(14.dp),
                                                        strokeWidth = 2.dp
                                                    )
                                                    Text(
                                                        text = "${spec.name} está pensando…",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                                is AiTaskState.Streaming -> {
                                    item(key = "ai_streaming") {
                                        ChatBubble(
                                            isUser = false,
                                            companionId = selectedCompanionId,
                                            text = aiState.text,
                                            reaction = null,
                                            showActions = false,
                                            onTapBubble = {},
                                            onPickReaction = {},
                                            onSaveMemory = {}
                                        )
                                    }
                                }
                                is AiTaskState.Error -> {
                                    item(key = "ai_error") {
                                        CozyErrorCard(
                                            message = aiState.message,
                                            onDismiss = onClearError
                                        )
                                    }
                                }
                                AiTaskState.Idle -> Unit
                            }
                        }
                    }
                }
            }

            // Quiet quick-action pills shown once chatting (avoids stacking over empty-state prompts)
            if (messages.isNotEmpty()) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(CompanionCatalog.quickChatActions, key = { it.id }) { action ->
                        Surface(
                            onClick = { if (!isBusy) onSendMessage(action.prompt, 15) },
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.testTag("chat_action_${action.id}")
                        ) {
                            Text(
                                text = "${action.emoji} ${action.label}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                            )
                        }
                    }
                }
            }

            // Airy borderless composer bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it.take(1500) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("chat_input_field"),
                    placeholder = { Text("Escríbele a ${spec.name}…") },
                    shape = RoundedCornerShape(26.dp),
                    maxLines = 4,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                        focusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
                        unfocusedBorderColor = Color.Transparent
                    ),
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        imeAction = ImeAction.Send
                    ),
                    keyboardActions = KeyboardActions(
                        onSend = {
                            val text = inputText.trim()
                            if (text.isNotEmpty() && !isBusy) {
                                inputText = ""
                                onSendMessage(text, 12)
                            }
                        }
                    )
                )
                FilledIconButton(
                    onClick = {
                        val text = inputText.trim()
                        if (text.isNotEmpty() && !isBusy) {
                            inputText = ""
                            onSendMessage(text, 12)
                        }
                    },
                    enabled = inputText.isNotBlank() && !isBusy,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    shape = CircleShape,
                    modifier = Modifier
                        .size(50.dp)
                        .testTag("chat_send_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = stringResource(R.string.action_send)
                    )
                }
            }
        }
    }
}

@Composable
private fun ChatBubble(
    isUser: Boolean,
    companionId: CompanionId,
    text: String,
    reaction: String?,
    showActions: Boolean,
    onTapBubble: () -> Unit,
    onPickReaction: (String) -> Unit,
    onSaveMemory: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
            verticalAlignment = Alignment.Bottom
        ) {
            if (!isUser) {
                CompanionAvatar(companionId = companionId, size = 28.dp, borderWidth = 0.dp)
                Spacer(modifier = Modifier.width(8.dp))
            }
            Column(horizontalAlignment = if (isUser) Alignment.End else Alignment.Start) {
                Surface(
                    color = if (isUser) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(
                        topStart = 20.dp,
                        topEnd = 20.dp,
                        bottomStart = if (isUser) 20.dp else 6.dp,
                        bottomEnd = if (isUser) 6.dp else 20.dp
                    ),
                    modifier = Modifier
                        .widthIn(max = 300.dp)
                        .clickable(enabled = !isUser, onClick = onTapBubble)
                ) {
                    Text(
                        text = text,
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (isUser) MaterialTheme.colorScheme.onPrimary
                        else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                    )
                }
                if (!reaction.isNullOrBlank()) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.padding(top = 3.dp, start = 4.dp)
                    ) {
                        Text(
                            text = reaction,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }

        AnimatedVisibility(visible = showActions) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.padding(start = 36.dp, top = 6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 6.dp)
                ) {
                    chatReactions.forEach { emoji ->
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(CircleShape)
                                .clickable { onPickReaction(emoji) }
                                .padding(horizontal = 6.dp, vertical = 6.dp)
                        ) {
                            Text(text = emoji, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                    IconButton(onClick = onSaveMemory) {
                        Icon(
                            imageVector = Icons.Rounded.BookmarkAdd,
                            contentDescription = "Guardar recuerdo",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}
