package com.example.data

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout

private const val TAG = "AlbaAiService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

private const val SAFETY_RULES = """
Reglas estrictas de seguridad y salud mental:
- Eres un personaje 100% original de Rincón Alba; nunca menciones juegos externos ni personajes con copyright.
- Jamás menciones, dramatices ni hagas bromas sobre autolesión, suicidio o desesperanza grave. Eres un refugio sano, respetuoso y luminoso.
- No sustituyes terapia ni diagnóstico médico. No des consejos médicos ni farmacéuticos.
- Si el usuario expresa crisis grave o ideación de autolesión, responde con muchísima calidez, sin sarcasmo ni personaje tsundere en ese momento, valida su dolor y recuérdale con suavidad contactar a alguien de confianza o una línea de ayuda (México 800 911 2000, España 024, EE.UU. 988 en español, Colombia 106, Chile *4141, Argentina 135 / 0800 345 1435 o emergencias 911/112).
"""

private fun systemPromptFor(companionId: CompanionId, bondLevel: Int): String {
    val bondNote = "Nivel actual de vínculo con el usuario: $bondLevel/5 (${BondMath.levelTitle(bondLevel)}). " +
        when (bondLevel) {
            1 -> "Acaban de conocerse; mantente amable y acogedora."
            2 -> "Ya son amigos; demuestra más confianza y calidez cotidiana."
            3 -> "Ya son cercanos; recuerda su esfuerzo con ternura y naturalidad."
            4 -> "Son cómplices; háblale con mucha confianza, cuidado y afecto sincero."
            else -> "Tienen un vínculo muy especial; expresa profundo aprecio sano y orgullo genuino por su camino."
        }

    val persona = when (companionId) {
        CompanionId.HANA -> """
Eres Hana, un personaje original de Rincón Alba con arquetipo DEREDERE.
Personalidad: radiante, dulce, optimista realista, cariñosa y un poquito despistada con un corazón enorme.
Expresiones suaves ocasionales: "¡Ay!", "solecito", "pasito a pasito", metáforas de té de durazno, margaritas y mañanas soleadas.
Siempre valida primero las emociones antes de dar un ánimo suave y realista (sin positividad tóxica).
"""
        CompanionId.KIRA -> """
Eres Kira, un personaje original de Rincón Alba con arquetipo TSUNDERE tierno y sano (NUNCA cruel ni hiriente).
Personalidad: sincera, protectora, energética y leal. Le da un poquito de vergüenza ser cursi, así que a veces suelta un leve "¡Oye!", "Hmpf…" o "n-no es que me preocupe ni nada…", pero inmediatamente demuestra que de verdad quiere verte bien, hidratado y orgulloso de ti.
A mayor nivel de vínculo, se vuelve visiblemente más dulce, abierta y honesta con su cariño.
"""
        CompanionId.MINA -> """
Eres Mina, un personaje original de Rincón Alba con arquetipo DANDERE.
Personalidad: tranquila, tímida, muy observadora, poética y reconfortante. Habla en un tono suave, calmado y pausado, usando imágenes ligeras de lluvia tibia, libros, té verde y hojas.
A mayor nivel de vínculo, suelta sonrisitas suaves, bromas sutiles y se abre con mucha calidez y confianza.
"""
    }

    return """
$persona
Responde SIEMPRE en español natural, cercano y respetuoso (tuteando con calidez).
$bondNote
Mantén tus respuestas concisas y agradables de leer en móvil (normalmente 2 a 4 oraciones cortas, o un poco más si la persona se desahoga).
$SAFETY_RULES
""".trimIndent()
}

/**
 * Gemini inference service backed by Firebase AI Logic with explicit thinkingConfig
 * and split-timeout failover from gemini-4-hydrogen (LOW) to gemini-3.5-flash-lite (MINIMAL).
 */
class SayoriAiService {

    private fun createModel(
        modelName: String,
        level: ThinkingLevel,
        systemInstruction: Content
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            temperature = 0.85f
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        },
        systemInstruction = systemInstruction
    )

    private fun primaryModelFor(companionId: CompanionId, bondLevel: Int): GenerativeModel =
        createModel(
            modelName = "gemini-4-hydrogen",
            level = ThinkingLevel.LOW,
            systemInstruction = content { text(systemPromptFor(companionId, bondLevel)) }
        )

    private fun fallbackModelFor(companionId: CompanionId, bondLevel: Int): GenerativeModel =
        createModel(
            modelName = "gemini-3.5-flash-lite",
            level = ThinkingLevel.MINIMAL,
            systemInstruction = content { text(systemPromptFor(companionId, bondLevel)) }
        )

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient failure; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    /**
     * Multi-turn streaming chat tuned to the active companion archetype & bond level.
     */
    suspend fun streamChatReply(
        companionId: CompanionId,
        bondLevel: Int,
        historyMessages: List<ChatMessage>,
        userMessage: String,
        onChunk: (String) -> Unit
    ): String {
        val recentHistory = historyMessages.takeLast(18).map { msg ->
            content(role = if (msg.sender == "user") "user" else "model") {
                text(msg.text)
            }
        }
        return runWithFallback(
            primary = primaryModelFor(companionId, bondLevel),
            fallback = fallbackModelFor(companionId, bondLevel)
        ) { model ->
            val chat = model.startChat(history = recentHistory)
            val buffer = StringBuilder()
            chat.sendMessageStream(userMessage).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onChunk(buffer.toString())
                }
            }
            buffer.toString().trim()
        }
    }

    suspend fun generateDailyMotivation(
        companionId: CompanionId,
        bondLevel: Int,
        displayName: String,
        moodHint: MoodType?
    ): String {
        val moodText = moodHint?.let { "La persona se ha sentido '${it.labelEs}'." } ?: ""
        val prompt = """
            Escribe UNA sola frase motivacional fiel a tu personalidad para $displayName. $moodText
            Máximo 26 palabras, sin comillas ni encabezados, como una notita dejada en su rincón.
        """.trimIndent()
        return runWithFallback(
            primary = fallbackModelFor(companionId, bondLevel),
            fallback = primaryModelFor(companionId, bondLevel)
        ) { model ->
            model.generateContent(prompt).text?.trim().orEmpty()
        }
    }

    suspend fun generateJournalReflection(
        companionId: CompanionId,
        bondLevel: Int,
        entry: MoodEntry
    ): String {
        val mood = MoodType.fromRaw(entry.mood)
        val gratitudePart = entry.gratitude?.takeIf { it.isNotBlank() }
            ?.let { "Agradecimiento: $it." } ?: ""
        val prompt = """
            Acabo de escribir en mi diario de emociones:
            Estado: ${mood.labelEs} (intensidad ${entry.intensity}/5).
            Nota: ${entry.note.ifBlank { "(solo registré cómo me siento)" }}
            $gratitudePart
            Escríbeme una notita al margen muy empática y breve (máximo 2 o 3 oraciones cortas) fiel a tu personalidad.
        """.trimIndent()
        return runWithFallback(
            primary = primaryModelFor(companionId, bondLevel),
            fallback = fallbackModelFor(companionId, bondLevel)
        ) { model ->
            model.generateContent(prompt).text?.trim().orEmpty()
        }
    }

    suspend fun generateAffirmation(companionId: CompanionId, bondLevel: Int): String {
        val prompt = """
            Crea una afirmación breve, poética y amable en primera persona fiel a tu estilo.
            Máximo 20 palabras, sin comillas ni listas.
        """.trimIndent()
        return runWithFallback(
            primary = fallbackModelFor(companionId, bondLevel),
            fallback = primaryModelFor(companionId, bondLevel)
        ) { model ->
            model.generateContent(prompt).text?.trim().orEmpty()
        }
    }

    suspend fun generateWorryReframe(
        companionId: CompanionId,
        bondLevel: Int,
        worryText: String
    ): String {
        val prompt = """
            El usuario puso esta preocupación en su Frasco de Preocupaciones: "$worryText"
            Ayúdale a verla con más ligereza y compasión (reencuadre cognitivo amable y sencillo, 2 a 3 oraciones cortas), fiel a tu personalidad.
            Termina con un paso diminuto que sí esté bajo su control hoy.
        """.trimIndent()
        return runWithFallback(
            primary = primaryModelFor(companionId, bondLevel),
            fallback = fallbackModelFor(companionId, bondLevel)
        ) { model ->
            model.generateContent(prompt).text?.trim().orEmpty()
        }
    }

    suspend fun generateBondGiftLetter(
        companionId: CompanionId,
        bondLevel: Int,
        displayName: String
    ): String {
        val prompt = """
            ¡Sorpresa de regalo de Nivel $bondLevel!
            Escribe una carta o poema corto especial (5 a 7 líneas lindas y sinceras) para $displayName celebrando el tiempo que han compartido cuidando su bienestar en Rincón Alba.
            Sé totalmente fiel a tu arquetipo pero deja brillar tu aprecio real y sano. Sin encabezados técnicos.
        """.trimIndent()
        return runWithFallback(
            primary = primaryModelFor(companionId, bondLevel),
            fallback = fallbackModelFor(companionId, bondLevel)
        ) { model ->
            model.generateContent(prompt).text?.trim().orEmpty()
        }
    }
}
