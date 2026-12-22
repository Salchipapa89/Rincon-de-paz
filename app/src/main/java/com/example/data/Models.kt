package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class MoodType(
    val labelEs: String,
    val shortSupportMessage: String,
    val emoji: String
) {
    RADIANTE(
        labelEs = "Radiante",
        shortSupportMessage = "¡Qué alegría tan bonita! Guarda este rayito de luz para cuando lo necesites.",
        emoji = "☀️"
    ),
    FELIZ(
        labelEs = "Feliz",
        shortSupportMessage = "¡Qué lindo verte sonreír! Disfruta muchísimo este momento tranquilo.",
        emoji = "🌸"
    ),
    TRANQUILO(
        labelEs = "Tranquilo",
        shortSupportMessage = "Qué paz tan cálida… como mirar nubecitas por la ventana en la tarde.",
        emoji = "🍃"
    ),
    CANSADO(
        labelEs = "Cansado",
        shortSupportMessage = "Descansar también es avanzar. Date permiso de ir suavecito hoy.",
        emoji = "🌙"
    ),
    ANSIOSO(
        labelEs = "Ansioso",
        shortSupportMessage = "Respira conmigo un segundo. No tienes que resolver todo ahora mismo.",
        emoji = "☁️"
    ),
    TRISTE(
        labelEs = "Triste",
        shortSupportMessage = "Aquí estoy contigo. Está bien no estar bien todo el tiempo; un abrazo suave.",
        emoji = "🌧️"
    );

    companion object {
        fun fromRaw(raw: String?): MoodType =
            entries.firstOrNull { it.name == raw } ?: TRANQUILO
    }
}

enum class ProjectCategory(val labelEs: String) {
    ESTUDIO("Estudio"),
    CREATIVO("Creativo"),
    BIENESTAR("Bienestar"),
    TRABAJO("Trabajo"),
    PERSONAL("Personal");

    companion object {
        fun fromRaw(raw: String?): ProjectCategory =
            entries.firstOrNull { it.name == raw } ?: PERSONAL
    }
}

enum class ProjectStatus(val labelEs: String) {
    ACTIVO("Activo"),
    PAUSADO("Pausado"),
    COMPLETADO("Completado");

    companion object {
        fun fromRaw(raw: String?): ProjectStatus =
            entries.firstOrNull { it.name == raw } ?: ACTIVO
    }
}

enum class ReminderType(val labelEs: String, val defaultMessage: String) {
    MOTIVACION("Motivación", "¡Hola! Solo pasaba a recordarte que eres más capaz de lo que crees."),
    AGUA("Agüita", "¡Ey! Toma un sorbito de agua, tu cuerpo y tu mente te lo van a agradecer."),
    PAUSA("Pausa", "Estira los hombros y respira hondo tres veces. Te lo mereces."),
    DIARIO("Diario", "¿Cómo estuvo tu corazón hoy? Escríbelo en tu diario cuando tengas un minutito."),
    PROYECTO("Proyecto", "Un pasito chiquito en tu proyecto hoy ya es una victoria enorme."),
    PERSONALIZADO("Otro", "¡Ánimo! Aquí te acompañamos desde Rincón Alba.");

    companion object {
        fun fromRaw(raw: String?): ReminderType =
            entries.firstOrNull { it.name == raw } ?: MOTIVACION
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Solecito",
    val dailyMessagesEnabled: Boolean = true,
    val motivationFrequencyHours: Long = 4L,
    val selectedCompanionId: String? = CompanionId.HANA.id,
    val lastWidgetMood: String? = null,
    val lastDailyMessage: String? = null,
    val giftInventory: Map<String, Long> = emptyMap(),
    val chatGiftProgress: Long = 0L,
    val lastCheckInGiftDate: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun giftCount(giftId: String): Int = (giftInventory[giftId] ?: 0L).toInt().coerceAtLeast(0)
    val totalGiftsOwned: Int get() = giftInventory.values.sumOf { it.toInt().coerceAtLeast(0) }
}

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val sender: String = "companion", // "user" | "companion" | legacy "sayori"
    val companionId: String? = CompanionId.HANA.id,
    val text: String = "",
    val moodTag: String? = null,
    val reaction: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CompanionBond(
    @DocumentId val id: String = "",
    val userId: String = "",
    val companionId: String = CompanionId.HANA.id,
    val xp: Long = 0L,
    val level: Long = 1L,
    val interactions: Long = 0L,
    val claimedGifts: List<String> = emptyList(),
    val unlockedLetter: String? = null,
    val favoriteMemories: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MoodEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val mood: String = MoodType.TRANQUILO.name,
    val intensity: Long = 3L,
    val note: String = "",
    val gratitude: String? = null,
    val tags: List<String> = emptyList(),
    val companionNote: String? = null,
    val companionId: String? = null,
    val sayoriNote: String? = null, // legacy compatibility
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val displayCompanionNote: String?
        get() = companionNote?.takeIf { it.isNotBlank() } ?: sayoriNote?.takeIf { it.isNotBlank() }
}

@Keep
@IgnoreExtraProperties
data class WorryNote(
    @DocumentId val id: String = "",
    val userId: String = "",
    val text: String = "",
    val status: String = "SOLTADA", // "SOLTADA" | "TRANSFORMADA"
    val reframeNote: String? = null,
    val companionId: String? = CompanionId.HANA.id,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WellnessProject(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val description: String? = null,
    val category: String = ProjectCategory.PERSONAL.name,
    val progress: Long = 0L,
    val completedSteps: Long = 0L,
    val totalSteps: Long = 1L,
    val status: String = ProjectStatus.ACTIVO.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ReminderItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val message: String = "",
    val reminderType: String = ReminderType.MOTIVACION.name,
    val hour: Long = 9L,
    val minute: Long = 0L,
    val enabled: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
