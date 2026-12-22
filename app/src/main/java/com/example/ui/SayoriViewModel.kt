package com.example.ui

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.BondMath
import com.example.data.ChatMessage
import com.example.data.CompanionBond
import com.example.data.CompanionCatalog
import com.example.data.CompanionId
import com.example.data.GiftReward
import com.example.data.MoodEntry
import com.example.data.MoodType
import com.example.data.ProjectCategory
import com.example.data.ProjectStatus
import com.example.data.ReminderItem
import com.example.data.ReminderType
import com.example.data.SayoriAiService
import com.example.data.SayoriRepository
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.data.VirtualGift
import com.example.data.WellnessProject
import com.example.data.WorryNote
import com.example.notifications.SayoriNotificationHelper
import com.example.widget.SayoriWidgetStore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val TAG = "AlbaVM"
private const val STOP_TIMEOUT_MILLIS = 5_000L

sealed interface AiTaskState {
    data object Idle : AiTaskState
    data object Loading : AiTaskState
    data class Streaming(val text: String) : AiTaskState
    data class Error(val message: String) : AiTaskState
}

class SayoriViewModel(
    private val repository: SayoriRepository,
    private val aiService: SayoriAiService,
    private val currentUserId: String,
    private val initialDisplayName: String,
    private val appContext: Context
) : ViewModel() {

    private fun <T> Flow<T>.asUiState(): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                Log.w(TAG, "Stream error", root)
                emit(UiState.Error(root.message ?: "No pudimos cargar tus datos."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val profileState: StateFlow<UiState<UserProfile?>> =
        repository.observeProfile(currentUserId).asUiState()

    val chatState: StateFlow<UiState<List<ChatMessage>>> =
        repository.observeChatMessages(currentUserId).asUiState()

    val bondsState: StateFlow<UiState<Map<CompanionId, CompanionBond>>> =
        repository.observeBonds(currentUserId).asUiState()

    val moodEntriesState: StateFlow<UiState<List<MoodEntry>>> =
        repository.observeMoodEntries(currentUserId).asUiState()

    val worryNotesState: StateFlow<UiState<List<WorryNote>>> =
        repository.observeWorryNotes(currentUserId).asUiState()

    val projectsState: StateFlow<UiState<List<WellnessProject>>> =
        repository.observeProjects(currentUserId).asUiState()

    val remindersState: StateFlow<UiState<List<ReminderItem>>> =
        repository.observeReminders(currentUserId).asUiState()

    private val _selectedCompanionId = MutableStateFlow(CompanionId.HANA)
    val selectedCompanionId: StateFlow<CompanionId> = _selectedCompanionId.asStateFlow()

    private val _chatAiState = MutableStateFlow<AiTaskState>(AiTaskState.Idle)
    val chatAiState: StateFlow<AiTaskState> = _chatAiState.asStateFlow()

    private val _dailyQuote = MutableStateFlow(SayoriWidgetStore.getMessage(appContext))
    val dailyQuote: StateFlow<String> = _dailyQuote.asStateFlow()

    private val _isGeneratingQuote = MutableStateFlow(false)
    val isGeneratingQuote: StateFlow<Boolean> = _isGeneratingQuote.asStateFlow()

    private val _currentAffirmation = MutableStateFlow(
        CompanionCatalog.hana.affirmations.first()
    )
    val currentAffirmation: StateFlow<String> = _currentAffirmation.asStateFlow()

    private val _isGeneratingAffirmation = MutableStateFlow(false)
    val isGeneratingAffirmation: StateFlow<Boolean> = _isGeneratingAffirmation.asStateFlow()

    private val _isReframingWorry = MutableStateFlow(false)
    val isReframingWorry: StateFlow<Boolean> = _isReframingWorry.asStateFlow()

    private val _isClaimingGiftId = MutableStateFlow<String?>(null)
    val isClaimingGiftId: StateFlow<String?> = _isClaimingGiftId.asStateFlow()

    private val _lastBondGainText = MutableStateFlow<String?>(null)
    val lastBondGainText: StateFlow<String?> = _lastBondGainText.asStateFlow()

    private val _reflectingEntryId = MutableStateFlow<String?>(null)
    val reflectingEntryId: StateFlow<String?> = _reflectingEntryId.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureProfile(currentUserId, initialDisplayName)
        }
        viewModelScope.launch {
            profileState.collect { state ->
                val savedRaw = (state as? UiState.Success)?.data?.selectedCompanionId
                if (!savedRaw.isNullOrBlank()) {
                    _selectedCompanionId.value = CompanionId.fromRaw(savedRaw)
                }
            }
        }
    }

    private fun currentBondLevel(companionId: CompanionId = _selectedCompanionId.value): Int {
        val map = (bondsState.value as? UiState.Success)?.data.orEmpty()
        val xp = (map[companionId]?.xp ?: 0L).toInt()
        return BondMath.levelForXp(xp)
    }

    private fun awardBondXp(companionId: CompanionId, xpDelta: Int, labelPrefix: String? = null) {
        viewModelScope.launch {
            val res = repository.addBondXp(currentUserId, companionId, xpDelta)
            res.onSuccess { (newLevel, prevLevel) ->
                val spec = CompanionCatalog.get(companionId)
                _lastBondGainText.value = "+$xpDelta vínculo con ${spec.name}"
                if (newLevel > prevLevel) {
                    _snackbarMessage.value = "✨ ¡Subiste al Nivel $newLevel con ${spec.name}! Revisa sus regalos."
                } else if (labelPrefix != null) {
                    _snackbarMessage.value = "$labelPrefix (+$xpDelta vínculo)"
                }
                delay(2800L)
                if (_lastBondGainText.value == "+$xpDelta vínculo con ${spec.name}") {
                    _lastBondGainText.value = null
                }
            }
        }
    }

    fun consumeSnackbar() {
        _snackbarMessage.value = null
    }

    fun postMessage(text: String) {
        _snackbarMessage.value = text
    }

    // ---- Companion Selection & Bond Hub ----
    fun selectCompanion(companionId: CompanionId) {
        if (_selectedCompanionId.value == companionId) return
        _selectedCompanionId.value = companionId
        val spec = CompanionCatalog.get(companionId)
        _dailyQuote.value = spec.dailyQuotes.random()
        _currentAffirmation.value = spec.affirmations.random()
        _chatAiState.value = AiTaskState.Idle
        SayoriWidgetStore.saveDailyMessage(appContext, _dailyQuote.value)
        viewModelScope.launch {
            repository.updateProfilePreferences(
                userId = currentUserId,
                selectedCompanionId = companionId.id,
                lastDailyMessage = _dailyQuote.value
            )
            _snackbarMessage.value = "Tema ${spec.themeName} activado · ${spec.name} (${spec.archetype})"
        }
    }

    private fun todayDateKey(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    private fun grantGifts(giftDeltas: Map<String, Int>, successHint: String, dateGuard: String? = null) {
        viewModelScope.launch {
            val res = repository.grantInventoryGifts(currentUserId, giftDeltas, dateGuard)
            if (res.getOrNull() == true) {
                _snackbarMessage.value = successHint
            }
        }
    }

    fun sendVirtualGift(companionId: CompanionId, gift: VirtualGift) {
        val spec = CompanionCatalog.get(companionId)
        val profile = (profileState.value as? UiState.Success)?.data
        val available = profile?.giftCount(gift.id) ?: 0
        if (available <= 0) {
            _snackbarMessage.value = "Aún no tienes ${gift.emoji} ${gift.label}. ${gift.earnHint}."
            return
        }
        viewModelScope.launch {
            val res = repository.consumeGiftAndAddBondXp(
                userId = currentUserId,
                companionId = companionId,
                giftId = gift.id,
                xpDelta = gift.xpBonus
            )
            res.onSuccess { (newLevel, prevLevel) ->
                val reaction = when (companionId) {
                    CompanionId.HANA -> "¡Ay, ${gift.label}! Qué detallazo tan lindo."
                    CompanionId.KIRA -> "Hmpf… gracias por ${gift.label.lowercase()}, lo voy a guardar."
                    CompanionId.MINA -> "Qué gesto tan dulce… me encanta ${gift.label.lowercase()}."
                }
                _lastBondGainText.value = "+${gift.xpBonus} vínculo con ${spec.name}"
                _snackbarMessage.value = if (newLevel > prevLevel) {
                    "✨ ¡Subiste al Nivel $newLevel con ${spec.name}! Revisa sus regalos."
                } else {
                    "${gift.emoji} $reaction (+${gift.xpBonus} vínculo)"
                }
                delay(2800L)
                if (_lastBondGainText.value == "+${gift.xpBonus} vínculo con ${spec.name}") {
                    _lastBondGainText.value = null
                }
            }.onFailure { err ->
                _snackbarMessage.value = if (err.message == "OUT_OF_STOCK") {
                    "Aún no tienes ${gift.emoji} ${gift.label}. ${gift.earnHint}."
                } else {
                    "No pudimos entregar el detalle ahora. Intenta otra vez."
                }
            }
        }
    }

    fun claimGift(companionId: CompanionId, gift: GiftReward) {
        val key = "${companionId.id}_${gift.id}"
        if (_isClaimingGiftId.value != null) return
        val spec = CompanionCatalog.get(companionId)
        val displayName = (profileState.value as? UiState.Success)?.data?.displayName ?: initialDisplayName
        val bondLevel = currentBondLevel(companionId)

        viewModelScope.launch {
            _isClaimingGiftId.value = key
            try {
                val aiLetter = if (gift.isAiLetter) {
                    aiService.generateBondGiftLetter(companionId, bondLevel, displayName)
                } else {
                    null
                }
                val res = repository.claimGift(
                    userId = currentUserId,
                    companionId = companionId,
                    giftId = gift.id,
                    unlockedLetter = aiLetter
                )
                res.onSuccess {
                    _snackbarMessage.value = "🎁 ¡Reclamaste “${gift.title}” de ${spec.name}! Tócalo para abrirlo."
                }.onFailure {
                    _snackbarMessage.value = "No pudimos reclamar el regalo ahora."
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Gift letter timed out", e)
                _snackbarMessage.value = "La carta tardó mucho. Intenta reclamarla de nuevo."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Claim gift failed", e)
                _snackbarMessage.value = e.localizedMessage ?: "No se pudo crear la carta especial."
            } finally {
                _isClaimingGiftId.value = null
            }
        }
    }

    // ---- Interactive Chat ----
    fun sendChatMessage(rawText: String, moodTag: String? = null, bonusXp: Int = 12) {
        val cleanText = rawText.trim()
        if (cleanText.isEmpty() || _chatAiState.value is AiTaskState.Loading || _chatAiState.value is AiTaskState.Streaming) {
            return
        }
        val companionId = _selectedCompanionId.value
        val spec = CompanionCatalog.get(companionId)
        val bondLevel = currentBondLevel(companionId)
        val history = ((chatState.value as? UiState.Success)?.data.orEmpty())
            .filter { CompanionId.fromRaw(it.companionId) == companionId }

        viewModelScope.launch {
            _chatAiState.value = AiTaskState.Loading
            val saveUserResult = repository.addChatMessage(currentUserId, "user", companionId, cleanText, moodTag)
            if (saveUserResult.isFailure) {
                _chatAiState.value = AiTaskState.Error("No se pudo guardar tu mensaje. Intenta otra vez.")
                return@launch
            }
            try {
                val reply = aiService.streamChatReply(
                    companionId = companionId,
                    bondLevel = bondLevel,
                    historyMessages = history,
                    userMessage = cleanText,
                    onChunk = { partial ->
                        _chatAiState.value = AiTaskState.Streaming(partial)
                    }
                )
                if (reply.isNotBlank()) {
                    repository.addChatMessage(currentUserId, "companion", companionId, reply, null)
                    _chatAiState.value = AiTaskState.Idle
                    awardBondXp(companionId, bonusXp)
                    val earnedGift = repository.recordChatMessageForGift(currentUserId).getOrNull() == true
                    if (earnedGift) {
                        _snackbarMessage.value = "🎁 ¡Ganaste +1 🔖 Nota linda por conversar!"
                    }
                } else {
                    _chatAiState.value = AiTaskState.Error("No recibí respuesta en este momento. Intenta de nuevo.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Chat timed out", e)
                _chatAiState.value = AiTaskState.Error("${spec.name} tardó demasiado en responder. Intenta de nuevo.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Chat generation failed", e)
                _chatAiState.value = AiTaskState.Error(
                    e.localizedMessage ?: "No pudimos conectar con ${spec.name} ahora."
                )
            }
        }
    }

    fun reactToChatMessage(message: ChatMessage, reaction: String) {
        if (message.id.isBlank()) return
        val wasEmpty = message.reaction.isNullOrBlank()
        val cid = CompanionId.fromRaw(message.companionId)
        viewModelScope.launch {
            val res = repository.reactToMessage(currentUserId, message.id, reaction)
            if (res.isSuccess && wasEmpty && message.sender != "user") {
                awardBondXp(cid, 6)
            }
        }
    }

    fun saveMessageAsMemory(message: ChatMessage) {
        val cid = CompanionId.fromRaw(message.companionId)
        val spec = CompanionCatalog.get(cid)
        viewModelScope.launch {
            val res = repository.saveFavoriteMemory(currentUserId, cid, message.text)
            if (res.isSuccess) {
                awardBondXp(cid, 5, "Recuerdo guardado con ${spec.name}")
            }
        }
    }

    fun clearChatAiError() {
        if (_chatAiState.value is AiTaskState.Error) {
            _chatAiState.value = AiTaskState.Idle
        }
    }

    fun clearChatHistory() {
        val companionId = _selectedCompanionId.value
        val spec = CompanionCatalog.get(companionId)
        viewModelScope.launch {
            val result = repository.clearChatHistoryForCompanion(currentUserId, companionId)
            _snackbarMessage.value = if (result.isSuccess) {
                "Conversación con ${spec.name} reiniciada con calma."
            } else {
                "No se pudo limpiar la conversación."
            }
        }
    }

    // ---- Daily Motivation & Quick Mood ----
    fun refreshDailyMotivation(displayName: String) {
        if (_isGeneratingQuote.value) return
        val companionId = _selectedCompanionId.value
        val bondLevel = currentBondLevel(companionId)
        val recentMood = (moodEntriesState.value as? UiState.Success)
            ?.data?.firstOrNull()?.mood?.let { MoodType.fromRaw(it) }

        viewModelScope.launch {
            _isGeneratingQuote.value = true
            try {
                val generated = aiService.generateDailyMotivation(
                    companionId = companionId,
                    bondLevel = bondLevel,
                    displayName = displayName,
                    moodHint = recentMood
                )
                if (generated.isNotBlank()) {
                    val clean = generated.trim().removeSurrounding("\"")
                    _dailyQuote.value = clean
                    SayoriWidgetStore.saveDailyMessage(appContext, clean)
                    repository.updateProfilePreferences(
                        userId = currentUserId,
                        lastDailyMessage = clean
                    )
                } else {
                    _snackbarMessage.value = "No se pudo crear una nueva nota ahora."
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Daily quote timed out", e)
                _snackbarMessage.value = "La nota tardó mucho. Intenta de nuevo."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Daily quote error", e)
                _snackbarMessage.value = e.localizedMessage ?: "Error al generar la nota diaria."
            } finally {
                _isGeneratingQuote.value = false
            }
        }
    }

    fun quickCheckInMood(mood: MoodType) {
        val companionId = _selectedCompanionId.value
        val widgetMoodKey = when (mood) {
            MoodType.RADIANTE, MoodType.FELIZ -> "HAPPY"
            MoodType.TRANQUILO -> "CALM"
            MoodType.CANSADO, MoodType.ANSIOSO, MoodType.TRISTE -> "SUPPORT"
        }
        SayoriWidgetStore.saveMood(appContext, widgetMoodKey, mood.shortSupportMessage)
        _dailyQuote.value = mood.shortSupportMessage
        viewModelScope.launch {
            repository.updateProfilePreferences(
                userId = currentUserId,
                lastWidgetMood = mood.name,
                lastDailyMessage = mood.shortSupportMessage
            )
            repository.addMoodEntry(
                userId = currentUserId,
                mood = mood,
                intensity = 3,
                note = "Check-in rápido desde Inicio.",
                gratitude = null,
                tags = listOf("rápido"),
                companionId = companionId
            )
            awardBondXp(companionId, 8, "${mood.emoji} Guardado: ${mood.labelEs}")
            val earnedTea = repository.grantInventoryGifts(
                userId = currentUserId,
                giftDeltas = mapOf("tea" to 1),
                lastCheckInGiftDate = todayDateKey()
            ).getOrNull() == true
            if (earnedTea) {
                _snackbarMessage.value = "${mood.emoji} Guardado · ¡Ganaste +1 🍵 Té tibio!"
            }
        }
    }

    // ---- Emotion Journal ----
    fun saveMoodEntry(
        mood: MoodType,
        intensity: Int,
        note: String,
        gratitude: String,
        tags: List<String>,
        askCompanionReflection: Boolean
    ) {
        val companionId = _selectedCompanionId.value
        viewModelScope.launch {
            val result = repository.addMoodEntry(
                userId = currentUserId,
                mood = mood,
                intensity = intensity,
                note = note,
                gratitude = gratitude.ifBlank { null },
                tags = tags,
                companionId = companionId
            )
            result.onSuccess { entryId ->
                SayoriWidgetStore.saveDailyMessage(appContext, mood.shortSupportMessage)
                awardBondXp(companionId, if (askCompanionReflection) 20 else 15, "Entrada guardada · +1 🌸 Florecita")
                grantGifts(mapOf("flower" to 1), "Entrada guardada · ¡Ganaste +1 🌸 Florecita!")
                if (askCompanionReflection) {
                    val tempEntry = MoodEntry(
                        id = entryId,
                        userId = currentUserId,
                        mood = mood.name,
                        intensity = intensity.toLong(),
                        note = note,
                        gratitude = gratitude.ifBlank { null },
                        companionId = companionId.id
                    )
                    requestCompanionReflectionForEntry(tempEntry)
                }
            }.onFailure {
                _snackbarMessage.value = "No pudimos guardar tu entrada. Revisa tu conexión."
            }
        }
    }

    fun requestCompanionReflectionForEntry(entry: MoodEntry) {
        if (entry.id.isBlank() || _reflectingEntryId.value != null) return
        val companionId = _selectedCompanionId.value
        val spec = CompanionCatalog.get(companionId)
        val bondLevel = currentBondLevel(companionId)
        viewModelScope.launch {
            _reflectingEntryId.value = entry.id
            try {
                val reflection = aiService.generateJournalReflection(companionId, bondLevel, entry)
                if (reflection.isNotBlank()) {
                    repository.updateMoodCompanionNote(currentUserId, entry.id, companionId, reflection)
                } else {
                    _snackbarMessage.value = "${spec.name} no pudo responder esta vez."
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Reflection timed out", e)
                _snackbarMessage.value = "La notita tardó demasiado. Intenta luego."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Reflection error", e)
                _snackbarMessage.value = e.localizedMessage ?: "No pudimos generar la respuesta."
            } finally {
                _reflectingEntryId.value = null
            }
        }
    }

    fun deleteMoodEntry(entryId: String) {
        viewModelScope.launch {
            val result = repository.deleteMoodEntry(currentUserId, entryId)
            if (result.isFailure) {
                _snackbarMessage.value = "No se pudo eliminar la entrada."
            }
        }
    }

    // ---- Wellness: Worry Jar, Affirmations & Bond Milestones ----
    fun submitWorryToJar(rawText: String, askReframe: Boolean) {
        val text = rawText.trim()
        if (text.isEmpty() || _isReframingWorry.value) return
        val companionId = _selectedCompanionId.value
        val bondLevel = currentBondLevel(companionId)
        val spec = CompanionCatalog.get(companionId)

        viewModelScope.launch {
            if (!askReframe) {
                val res = repository.addWorryNote(
                    userId = currentUserId,
                    text = text,
                    status = "SOLTADA",
                    companionId = companionId
                )
                if (res.isSuccess) {
                    awardBondXp(companionId, 10, "🍃 Preocupación soltada · +1 🌸 Florecita")
                    grantGifts(mapOf("flower" to 1), "🍃 Preocupación soltada · ¡Ganaste +1 🌸 Florecita!")
                }
                return@launch
            }
            _isReframingWorry.value = true
            try {
                val reframe = aiService.generateWorryReframe(companionId, bondLevel, text)
                val res = repository.addWorryNote(
                    userId = currentUserId,
                    text = text,
                    status = "TRANSFORMADA",
                    companionId = companionId,
                    reframeNote = reframe.ifBlank { null }
                )
                if (res.isSuccess) {
                    awardBondXp(companionId, 14, "✨ ${spec.name} guardó una perspectiva · +1 🌸")
                    grantGifts(mapOf("flower" to 1), "✨ ¡Ganaste +1 🌸 Florecita por cuidar tu calma!")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Worry reframe timed out", e)
                _snackbarMessage.value = "Tardó demasiado. Intenta de nuevo."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Worry reframe error", e)
                _snackbarMessage.value = e.localizedMessage ?: "No pudimos transformar la nota ahora."
            } finally {
                _isReframingWorry.value = false
            }
        }
    }

    fun deleteWorryNote(worryId: String) {
        viewModelScope.launch {
            repository.deleteWorryNote(currentUserId, worryId)
        }
    }

    fun grantWellnessBonus(reason: String, xp: Int = 10) {
        awardBondXp(_selectedCompanionId.value, xp, "$reason · +1 🍵 Té tibio")
        grantGifts(mapOf("tea" to 1), "$reason · ¡Ganaste +1 🍵 Té tibio!")
    }

    fun generateFreshAffirmation() {
        if (_isGeneratingAffirmation.value) return
        val companionId = _selectedCompanionId.value
        val bondLevel = currentBondLevel(companionId)
        viewModelScope.launch {
            _isGeneratingAffirmation.value = true
            try {
                val text = aiService.generateAffirmation(companionId, bondLevel)
                if (text.isNotBlank()) {
                    _currentAffirmation.value = text.trim().removeSurrounding("\"")
                } else {
                    _snackbarMessage.value = "No se pudo crear una afirmación nueva."
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Affirmation timed out", e)
                _snackbarMessage.value = "Tardó demasiado. Intenta otra vez."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Affirmation error", e)
                _snackbarMessage.value = e.localizedMessage ?: "Error al generar afirmación."
            } finally {
                _isGeneratingAffirmation.value = false
            }
        }
    }

    fun pickLocalAffirmation(next: String) {
        _currentAffirmation.value = next
    }

    // ---- Projects ----
    fun addProject(title: String, description: String, category: ProjectCategory, totalSteps: Int) {
        viewModelScope.launch {
            val res = repository.addProject(
                userId = currentUserId,
                title = title,
                description = description.ifBlank { null },
                category = category,
                totalSteps = totalSteps
            )
            _snackbarMessage.value = if (res.isSuccess) {
                "¡Proyecto creado! Vamos pasito a pasito."
            } else {
                "No se pudo guardar el proyecto."
            }
        }
    }

    fun stepProject(project: WellnessProject, delta: Int) {
        val nextSteps = (project.completedSteps.toInt() + delta).coerceIn(0, project.totalSteps.toInt().coerceAtLeast(1))
        if (nextSteps == project.completedSteps.toInt()) return
        val cid = _selectedCompanionId.value
        val spec = CompanionCatalog.get(cid)
        viewModelScope.launch {
            val res = repository.updateProjectSteps(
                userId = currentUserId,
                projectId = project.id,
                completedSteps = nextSteps,
                totalSteps = project.totalSteps.toInt().coerceAtLeast(1)
            )
            res.onSuccess { status ->
                if (status == ProjectStatus.COMPLETADO && delta > 0) {
                    awardBondXp(cid, 22, "🎉 ¡Meta lograda! +1 🍪 y +1 🔖")
                    grantGifts(
                        mapOf("cookie" to 1, "bookmark" to 1),
                        "🎉 ¡Meta lograda! Ganaste +1 🍪 Galletita y +1 🔖 Nota linda"
                    )
                } else if (delta > 0) {
                    awardBondXp(cid, 10, "🍪 Paso avanzado (+10 vínculo)")
                    grantGifts(mapOf("cookie" to 1), "🍪 ¡Ganaste +1 Galletita por avanzar!")
                }
            }.onFailure {
                _snackbarMessage.value = "No se pudo actualizar el progreso."
            }
        }
    }

    fun toggleProjectPaused(project: WellnessProject) {
        val currentStatus = ProjectStatus.fromRaw(project.status)
        if (currentStatus == ProjectStatus.COMPLETADO) return
        viewModelScope.launch {
            repository.toggleProjectPaused(currentUserId, project.id, currentStatus)
        }
    }

    fun deleteProject(projectId: String) {
        viewModelScope.launch {
            repository.deleteProject(currentUserId, projectId)
        }
    }

    // ---- Reminders & Daily Notifications ----
    fun updateDailyMotivationSettings(enabled: Boolean, frequencyHours: Long) {
        val safeHours = frequencyHours.coerceIn(1L, 24L)
        val spec = CompanionCatalog.get(_selectedCompanionId.value)
        viewModelScope.launch {
            val res = repository.updateProfilePreferences(
                userId = currentUserId,
                dailyMessagesEnabled = enabled,
                motivationFrequencyHours = safeHours
            )
            if (res.isSuccess) {
                if (enabled) {
                    SayoriNotificationHelper.scheduleDailyMotivation(appContext, safeHours.toInt(), spec.name)
                    _snackbarMessage.value = "${spec.name} te mandará ánimo cada $safeHours h."
                } else {
                    SayoriNotificationHelper.cancelDailyMotivation(appContext)
                    _snackbarMessage.value = "Mensajes automáticos pausados."
                }
            }
        }
    }

    fun addReminder(title: String, message: String, type: ReminderType, hour: Int, minute: Int) {
        viewModelScope.launch {
            val res = repository.addReminder(
                userId = currentUserId,
                title = title,
                message = message,
                reminderType = type,
                hour = hour,
                minute = minute
            )
            res.onSuccess { id ->
                SayoriNotificationHelper.scheduleReminder(
                    context = appContext,
                    reminderId = id,
                    title = title.trim().ifEmpty { type.labelEs },
                    message = message.trim().ifEmpty { type.defaultMessage },
                    hour = hour,
                    minute = minute
                )
                _snackbarMessage.value = "Recordatorio programado para %02d:%02d.".format(hour, minute)
            }.onFailure {
                _snackbarMessage.value = "No se pudo crear el recordatorio."
            }
        }
    }

    fun toggleReminder(item: ReminderItem, enabled: Boolean) {
        viewModelScope.launch {
            val res = repository.toggleReminder(currentUserId, item.id, enabled)
            if (res.isSuccess) {
                if (enabled) {
                    SayoriNotificationHelper.scheduleReminder(
                        context = appContext,
                        reminderId = item.id,
                        title = item.title,
                        message = item.message,
                        hour = item.hour.toInt(),
                        minute = item.minute.toInt()
                    )
                } else {
                    SayoriNotificationHelper.cancelReminder(appContext, item.id)
                }
            }
        }
    }

    fun deleteReminder(reminderId: String) {
        viewModelScope.launch {
            SayoriNotificationHelper.cancelReminder(appContext, reminderId)
            repository.deleteReminder(currentUserId, reminderId)
        }
    }
}
