package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

private const val PROFILE_DOC_ID = "preferences"

class SayoriRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireSignedInUser(expectedUserId: String): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("Debes iniciar sesión con Google para guardar tus datos.")
        check(uid == expectedUserId) { "La sesión cambió; operación cancelada por seguridad." }
        return uid
    }

    private fun logStreamError(error: Throwable, operation: OperationType, path: String, expectedUserId: String) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val root = firestoreError ?: (error as? Exception)
        if (root != null && auth.currentUser?.uid == expectedUserId) {
            handleFirestoreError(root, operation, path)
        }
    }

    // ---- Profile & Preferences ----
    fun observeProfile(userId: String): Flow<UserProfile?> {
        val path = "users/$userId/profile/$PROFILE_DOC_ID"
        return db.collection("users").document(userId)
            .collection("profile").document(PROFILE_DOC_ID)
            .snapshots()
            .map { snapshot ->
                if (!snapshot.exists()) null
                else snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catch { error ->
                logStreamError(error, OperationType.GET, path, userId)
                throw error
            }
    }

    suspend fun ensureProfile(userId: String, defaultName: String): Result<Unit> {
        val path = "users/$userId/profile/$PROFILE_DOC_ID"
        return try {
            val uid = requireSignedInUser(userId)
            val docRef = db.collection("users").document(uid)
                .collection("profile").document(PROFILE_DOC_ID)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val safeName = defaultName.trim().ifEmpty { "Solecito" }.take(60)
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "dailyMessagesEnabled" to true,
                    "motivationFrequencyHours" to 4L,
                    "selectedCompanionId" to CompanionId.HANA.id,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProfilePreferences(
        userId: String,
        displayName: String? = null,
        dailyMessagesEnabled: Boolean? = null,
        motivationFrequencyHours: Long? = null,
        selectedCompanionId: String? = null,
        lastWidgetMood: String? = null,
        lastDailyMessage: String? = null
    ): Result<Unit> {
        val path = "users/$userId/profile/$PROFILE_DOC_ID"
        return try {
            val uid = requireSignedInUser(userId)
            val docRef = db.collection("users").document(uid)
                .collection("profile").document(PROFILE_DOC_ID)
            val safeCompanion = selectedCompanionId?.let { CompanionId.fromRaw(it).id }
            val existing = docRef.get().await()
            if (!existing.exists()) {
                val createMap = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "displayName" to (displayName?.trim()?.ifEmpty { "Solecito" }?.take(60) ?: "Solecito"),
                    "dailyMessagesEnabled" to (dailyMessagesEnabled ?: true),
                    "motivationFrequencyHours" to (motivationFrequencyHours ?: 4L).coerceIn(1L, 24L),
                    "selectedCompanionId" to (safeCompanion ?: CompanionId.HANA.id),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                lastWidgetMood?.take(30)?.let { createMap["lastWidgetMood"] = it }
                lastDailyMessage?.take(400)?.let { createMap["lastDailyMessage"] = it }
                docRef.set(createMap).await()
            } else {
                val updates = mutableMapOf<String, Any>(
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                displayName?.trim()?.take(60)?.takeIf { it.isNotEmpty() }?.let { updates["displayName"] = it }
                dailyMessagesEnabled?.let { updates["dailyMessagesEnabled"] = it }
                motivationFrequencyHours?.let { updates["motivationFrequencyHours"] = it.coerceIn(1L, 24L) }
                safeCompanion?.let { updates["selectedCompanionId"] = it }
                lastWidgetMood?.take(30)?.let { updates["lastWidgetMood"] = it }
                lastDailyMessage?.take(400)?.let { updates["lastDailyMessage"] = it }
                docRef.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // ---- Companion Bonds & Gifts ----
    fun observeBonds(userId: String): Flow<Map<CompanionId, CompanionBond>> {
        val path = "users/$userId/companionBonds"
        return db.collection("users").document(userId)
            .collection("companionBonds")
            .snapshots()
            .map { snapshot ->
                val list = snapshot.toObjects(
                    CompanionBond::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                val map = mutableMapOf<CompanionId, CompanionBond>()
                list.forEach { bond ->
                    val cid = CompanionId.fromRaw(bond.companionId.ifBlank { bond.id })
                    map[cid] = bond
                }
                map.toMap()
            }
            .catch { error ->
                logStreamError(error, OperationType.LIST, path, userId)
                throw error
            }
    }

    suspend fun addBondXp(
        userId: String,
        companionId: CompanionId,
        xpDelta: Int
    ): Result<Pair<Int, Int>> {
        // Returns (newLevel, previousLevel)
        val path = "users/$userId/companionBonds/${companionId.id}"
        return try {
            val uid = requireSignedInUser(userId)
            val docRef = db.collection("users").document(uid)
                .collection("companionBonds").document(companionId.id)
            val safeDelta = xpDelta.coerceIn(1, 200)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val newXp = safeDelta.coerceIn(0, 100000)
                val newLevel = BondMath.levelForXp(newXp)
                val payload = mapOf(
                    "userId" to uid,
                    "companionId" to companionId.id,
                    "xp" to newXp.toLong(),
                    "level" to newLevel.toLong(),
                    "interactions" to 1L,
                    "claimedGifts" to emptyList<String>(),
                    "favoriteMemories" to emptyList<String>(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
                Result.success(newLevel to 1)
            } else {
                val prevXp = ((snap.get("xp") as? Number)?.toInt() ?: 0).coerceAtLeast(0)
                val prevLevel = BondMath.levelForXp(prevXp)
                val prevInteractions = ((snap.get("interactions") as? Number)?.toLong() ?: 0L).coerceAtLeast(0L)
                val newXp = (prevXp + safeDelta).coerceIn(0, 100000)
                val newLevel = BondMath.levelForXp(newXp)
                docRef.update(
                    mapOf(
                        "xp" to newXp.toLong(),
                        "level" to newLevel.toLong(),
                        "interactions" to (prevInteractions + 1L).coerceAtMost(100000L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(newLevel to prevLevel)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun claimGift(
        userId: String,
        companionId: CompanionId,
        giftId: String,
        unlockedLetter: String? = null
    ): Result<Unit> {
        val path = "users/$userId/companionBonds/${companionId.id}"
        return try {
            val uid = requireSignedInUser(userId)
            val docRef = db.collection("users").document(uid)
                .collection("companionBonds").document(companionId.id)
            val snap = docRef.get().await()
            val safeLetter = unlockedLetter?.trim()?.take(1200)?.ifEmpty { null }
            if (!snap.exists()) return Result.failure(IllegalStateException("Aún no tienes progreso con esta compañera."))
            val currentGifts = (snap.get("claimedGifts") as? List<*>)
                ?.filterIsInstance<String>()
                ?.toMutableList() ?: mutableListOf()
            if (giftId !in currentGifts && currentGifts.size < 10) {
                currentGifts.add(giftId)
            }
            val updates = mutableMapOf<String, Any>(
                "claimedGifts" to currentGifts,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (safeLetter != null) {
                updates["unlockedLetter"] = safeLetter
            }
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private fun readGiftInventory(snap: DocumentSnapshot): MutableMap<String, Long> {
        val raw = snap.get("giftInventory") as? Map<*, *>
        val result = mutableMapOf<String, Long>()
        listOf("tea", "flower", "cookie", "bookmark").forEach { key ->
            val count = ((raw?.get(key) as? Number)?.toLong() ?: 0L).coerceIn(0L, 99L)
            result[key] = count
        }
        return result
    }

    suspend fun grantInventoryGifts(
        userId: String,
        giftDeltas: Map<String, Int>,
        lastCheckInGiftDate: String? = null
    ): Result<Boolean> {
        // Returns true if gifts were granted (false if blocked by daily check-in guard)
        val path = "users/$userId/profile/$PROFILE_DOC_ID"
        return try {
            val uid = requireSignedInUser(userId)
            val profileRef = db.collection("users").document(uid)
                .collection("profile").document(PROFILE_DOC_ID)
            val allowedKeys = setOf("tea", "flower", "cookie", "bookmark")
            val granted = db.runTransaction { tx ->
                val snap = tx.get(profileRef)
                if (!snap.exists()) return@runTransaction false
                if (lastCheckInGiftDate != null && snap.getString("lastCheckInGiftDate") == lastCheckInGiftDate) {
                    return@runTransaction false
                }
                val inv = readGiftInventory(snap)
                giftDeltas.forEach { (k, delta) ->
                    if (k in allowedKeys && delta > 0) {
                        inv[k] = ((inv[k] ?: 0L) + delta.toLong()).coerceIn(0L, 99L)
                    }
                }
                val updates = mutableMapOf<String, Any>(
                    "giftInventory" to inv,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (lastCheckInGiftDate != null) {
                    updates["lastCheckInGiftDate"] = lastCheckInGiftDate.take(16)
                }
                tx.update(profileRef, updates)
                true
            }.await()
            Result.success(granted)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun recordChatMessageForGift(userId: String): Result<Boolean> {
        // Returns true if a 'bookmark' gift was earned on this 3rd chat message
        val path = "users/$userId/profile/$PROFILE_DOC_ID"
        return try {
            val uid = requireSignedInUser(userId)
            val profileRef = db.collection("users").document(uid)
                .collection("profile").document(PROFILE_DOC_ID)
            val earned = db.runTransaction { tx ->
                val snap = tx.get(profileRef)
                if (!snap.exists()) return@runTransaction false
                val current = ((snap.get("chatGiftProgress") as? Number)?.toLong() ?: 0L).coerceIn(0L, 3L)
                val next = current + 1L
                val inv = readGiftInventory(snap)
                val earnedBookmark = if (next >= 3L) {
                    inv["bookmark"] = ((inv["bookmark"] ?: 0L) + 1L).coerceIn(0L, 99L)
                    true
                } else {
                    false
                }
                tx.update(
                    profileRef,
                    mapOf(
                        "chatGiftProgress" to if (earnedBookmark) 0L else next,
                        "giftInventory" to inv,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                earnedBookmark
            }.await()
            Result.success(earned)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun consumeGiftAndAddBondXp(
        userId: String,
        companionId: CompanionId,
        giftId: String,
        xpDelta: Int
    ): Result<Pair<Int, Int>> {
        // Atomically consumes 1 gift from profile inventory and awards XP to the companion bond.
        val path = "users/$userId/companionBonds/${companionId.id}"
        return try {
            val uid = requireSignedInUser(userId)
            require(giftId in setOf("tea", "flower", "cookie", "bookmark")) { "Regalo inválido." }
            val profileRef = db.collection("users").document(uid)
                .collection("profile").document(PROFILE_DOC_ID)
            val bondRef = db.collection("users").document(uid)
                .collection("companionBonds").document(companionId.id)
            val safeDelta = xpDelta.coerceIn(1, 200)

            val levelPair = db.runTransaction { tx ->
                val profileSnap = tx.get(profileRef)
                if (!profileSnap.exists()) throw IllegalStateException("OUT_OF_STOCK")
                val inv = readGiftInventory(profileSnap)
                val available = inv[giftId] ?: 0L
                if (available <= 0L) throw IllegalStateException("OUT_OF_STOCK")
                inv[giftId] = (available - 1L).coerceAtLeast(0L)

                val bondSnap = tx.get(bondRef)
                val resultLevels = if (!bondSnap.exists()) {
                    val newXp = safeDelta.coerceIn(0, 100000)
                    val newLevel = BondMath.levelForXp(newXp)
                    tx.set(
                        bondRef,
                        mapOf(
                            "userId" to uid,
                            "companionId" to companionId.id,
                            "xp" to newXp.toLong(),
                            "level" to newLevel.toLong(),
                            "interactions" to 1L,
                            "claimedGifts" to emptyList<String>(),
                            "favoriteMemories" to emptyList<String>(),
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    newLevel to 1
                } else {
                    val prevXp = ((bondSnap.get("xp") as? Number)?.toInt() ?: 0).coerceAtLeast(0)
                    val prevLevel = BondMath.levelForXp(prevXp)
                    val prevInteractions = ((bondSnap.get("interactions") as? Number)?.toLong() ?: 0L).coerceAtLeast(0L)
                    val newXp = (prevXp + safeDelta).coerceIn(0, 100000)
                    val newLevel = BondMath.levelForXp(newXp)
                    tx.update(
                        bondRef,
                        mapOf(
                            "xp" to newXp.toLong(),
                            "level" to newLevel.toLong(),
                            "interactions" to (prevInteractions + 1L).coerceAtMost(100000L),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    newLevel to prevLevel
                }

                tx.update(
                    profileRef,
                    mapOf(
                        "giftInventory" to inv,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                resultLevels
            }.await()

            Result.success(levelPair)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (e.message != "OUT_OF_STOCK") {
                handleFirestoreError(e, OperationType.WRITE, path)
            }
            Result.failure(e)
        }
    }

    suspend fun saveFavoriteMemory(
        userId: String,
        companionId: CompanionId,
        memoryText: String
    ): Result<Unit> {
        val path = "users/$userId/companionBonds/${companionId.id}"
        return try {
            val uid = requireSignedInUser(userId)
            val clean = memoryText.trim().take(240)
            require(clean.isNotEmpty())
            val docRef = db.collection("users").document(uid)
                .collection("companionBonds").document(companionId.id)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "companionId" to companionId.id,
                    "xp" to 6L,
                    "level" to 1L,
                    "interactions" to 1L,
                    "claimedGifts" to emptyList<String>(),
                    "favoriteMemories" to listOf(clean),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                val current = (snap.get("favoriteMemories") as? List<*>)
                    ?.filterIsInstance<String>()
                    ?.toMutableList() ?: mutableListOf()
                if (clean !in current) {
                    current.add(0, clean)
                }
                val trimmed = current.take(12)
                docRef.update(
                    mapOf(
                        "favoriteMemories" to trimmed,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // ---- Chat Messages ----
    fun observeChatMessages(userId: String): Flow<List<ChatMessage>> {
        val path = "users/$userId/chatMessages"
        return db.collection("users").document(userId)
            .collection("chatMessages")
            .orderBy("createdAt", Query.Direction.ASCENDING)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catch { error ->
                logStreamError(error, OperationType.LIST, path, userId)
                throw error
            }
    }

    suspend fun addChatMessage(
        userId: String,
        sender: String,
        companionId: CompanionId,
        text: String,
        moodTag: String? = null
    ): Result<Unit> {
        val path = "users/$userId/chatMessages"
        return try {
            val uid = requireSignedInUser(userId)
            val safeSender = if (sender == "user") "user" else "companion"
            val safeText = text.trim().take(4000)
            require(safeText.isNotEmpty()) { "El mensaje no puede estar vacío." }
            val docRef = db.collection("users").document(uid)
                .collection("chatMessages").document()
            val payload = mapOf(
                "userId" to uid,
                "sender" to safeSender,
                "companionId" to companionId.id,
                "text" to safeText,
                "moodTag" to moodTag?.trim()?.take(40)?.ifEmpty { null },
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun reactToMessage(
        userId: String,
        messageId: String,
        reaction: String
    ): Result<Unit> {
        val path = "users/$userId/chatMessages/$messageId"
        return try {
            val uid = requireSignedInUser(userId)
            require(messageId.isNotBlank())
            val safeReaction = reaction.trim().take(16)
            db.collection("users").document(uid)
                .collection("chatMessages").document(messageId)
                .update(mapOf("reaction" to safeReaction))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun clearChatHistoryForCompanion(userId: String, companionId: CompanionId): Result<Unit> {
        val path = "users/$userId/chatMessages"
        return try {
            val uid = requireSignedInUser(userId)
            val col = db.collection("users").document(uid).collection("chatMessages")
            val snap = col.get().await()
            val targetDocs = snap.documents.filter { doc ->
                val rawCid = doc.getString("companionId")
                val effective = CompanionId.fromRaw(rawCid)
                effective == companionId
            }
            if (targetDocs.isNotEmpty()) {
                targetDocs.chunked(400).forEach { chunk ->
                    val batch = db.batch()
                    chunk.forEach { batch.delete(it.reference) }
                    batch.commit().await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // ---- Worry Jar Notes ----
    fun observeWorryNotes(userId: String): Flow<List<WorryNote>> {
        val path = "users/$userId/worryNotes"
        return db.collection("users").document(userId)
            .collection("worryNotes")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(WorryNote::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catch { error ->
                logStreamError(error, OperationType.LIST, path, userId)
                throw error
            }
    }

    suspend fun addWorryNote(
        userId: String,
        text: String,
        status: String,
        companionId: CompanionId,
        reframeNote: String? = null
    ): Result<String> {
        val path = "users/$userId/worryNotes"
        return try {
            val uid = requireSignedInUser(userId)
            val safeText = text.trim().take(600)
            require(safeText.isNotEmpty()) { "Escribe algo antes de guardarlo en el frasco." }
            val safeStatus = if (status == "TRANSFORMADA") "TRANSFORMADA" else "SOLTADA"
            val docRef = db.collection("users").document(uid).collection("worryNotes").document()
            val payload = mapOf(
                "userId" to uid,
                "text" to safeText,
                "status" to safeStatus,
                "reframeNote" to reframeNote?.trim()?.take(1000)?.ifEmpty { null },
                "companionId" to companionId.id,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteWorryNote(userId: String, worryId: String): Result<Unit> {
        val path = "users/$userId/worryNotes/$worryId"
        return try {
            val uid = requireSignedInUser(userId)
            db.collection("users").document(uid)
                .collection("worryNotes").document(worryId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // ---- Mood Journal Entries ----
    fun observeMoodEntries(userId: String): Flow<List<MoodEntry>> {
        val path = "users/$userId/moodEntries"
        return db.collection("users").document(userId)
            .collection("moodEntries")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(MoodEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catch { error ->
                logStreamError(error, OperationType.LIST, path, userId)
                throw error
            }
    }

    suspend fun addMoodEntry(
        userId: String,
        mood: MoodType,
        intensity: Int,
        note: String,
        gratitude: String?,
        tags: List<String>,
        companionId: CompanionId = CompanionId.HANA,
        companionNote: String? = null
    ): Result<String> {
        val path = "users/$userId/moodEntries"
        return try {
            val uid = requireSignedInUser(userId)
            val docRef = db.collection("users").document(uid).collection("moodEntries").document()
            val cleanTags = tags.map { it.trim().take(24) }.filter { it.isNotEmpty() }.take(8)
            val payload = mapOf(
                "userId" to uid,
                "mood" to mood.name,
                "intensity" to intensity.coerceIn(1, 5).toLong(),
                "note" to note.trim().take(2000),
                "gratitude" to gratitude?.trim()?.take(500)?.ifEmpty { null },
                "tags" to cleanTags,
                "companionId" to companionId.id,
                "companionNote" to companionNote?.trim()?.take(1000)?.ifEmpty { null },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateMoodCompanionNote(
        userId: String,
        entryId: String,
        companionId: CompanionId,
        companionNote: String
    ): Result<Unit> {
        val path = "users/$userId/moodEntries/$entryId"
        return try {
            val uid = requireSignedInUser(userId)
            require(entryId.isNotBlank()) { "Entry ID requerido." }
            val safeNote = companionNote.trim().take(1000)
            db.collection("users").document(uid)
                .collection("moodEntries").document(entryId)
                .update(
                    mapOf(
                        "companionNote" to safeNote,
                        "companionId" to companionId.id,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteMoodEntry(userId: String, entryId: String): Result<Unit> {
        val path = "users/$userId/moodEntries/$entryId"
        return try {
            val uid = requireSignedInUser(userId)
            require(entryId.isNotBlank()) { "Entry ID requerido." }
            db.collection("users").document(uid)
                .collection("moodEntries").document(entryId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // ---- Projects ----
    fun observeProjects(userId: String): Flow<List<WellnessProject>> {
        val path = "users/$userId/projects"
        return db.collection("users").document(userId)
            .collection("projects")
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(WellnessProject::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catch { error ->
                logStreamError(error, OperationType.LIST, path, userId)
                throw error
            }
    }

    suspend fun addProject(
        userId: String,
        title: String,
        description: String?,
        category: ProjectCategory,
        totalSteps: Int
    ): Result<Unit> {
        val path = "users/$userId/projects"
        return try {
            val uid = requireSignedInUser(userId)
            val safeTitle = title.trim().take(120)
            require(safeTitle.isNotEmpty()) { "El título del proyecto es obligatorio." }
            val safeTotal = totalSteps.coerceIn(1, 999).toLong()
            val docRef = db.collection("users").document(uid).collection("projects").document()
            val payload = mapOf(
                "userId" to uid,
                "title" to safeTitle,
                "description" to description?.trim()?.take(600)?.ifEmpty { null },
                "category" to category.name,
                "progress" to 0L,
                "completedSteps" to 0L,
                "totalSteps" to safeTotal,
                "status" to ProjectStatus.ACTIVO.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProjectSteps(
        userId: String,
        projectId: String,
        completedSteps: Int,
        totalSteps: Int
    ): Result<ProjectStatus> {
        val path = "users/$userId/projects/$projectId"
        return try {
            val uid = requireSignedInUser(userId)
            require(projectId.isNotBlank()) { "Project ID requerido." }
            val safeTotal = totalSteps.coerceIn(1, 999)
            val safeCompleted = completedSteps.coerceIn(0, safeTotal)
            val progress = ((safeCompleted.toFloat() / safeTotal.toFloat()) * 100f).toInt().coerceIn(0, 100)
            val status = if (safeCompleted >= safeTotal) ProjectStatus.COMPLETADO else ProjectStatus.ACTIVO
            db.collection("users").document(uid)
                .collection("projects").document(projectId)
                .update(
                    mapOf(
                        "completedSteps" to safeCompleted.toLong(),
                        "totalSteps" to safeTotal.toLong(),
                        "progress" to progress.toLong(),
                        "status" to status.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(status)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleProjectPaused(
        userId: String,
        projectId: String,
        currentStatus: ProjectStatus
    ): Result<Unit> {
        val path = "users/$userId/projects/$projectId"
        return try {
            val uid = requireSignedInUser(userId)
            val next = if (currentStatus == ProjectStatus.PAUSADO) ProjectStatus.ACTIVO else ProjectStatus.PAUSADO
            db.collection("users").document(uid)
                .collection("projects").document(projectId)
                .update(
                    mapOf(
                        "status" to next.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteProject(userId: String, projectId: String): Result<Unit> {
        val path = "users/$userId/projects/$projectId"
        return try {
            val uid = requireSignedInUser(userId)
            db.collection("users").document(uid)
                .collection("projects").document(projectId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // ---- Reminders ----
    fun observeReminders(userId: String): Flow<List<ReminderItem>> {
        val path = "users/$userId/reminders"
        return db.collection("users").document(userId)
            .collection("reminders")
            .orderBy("hour", Query.Direction.ASCENDING)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(ReminderItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catch { error ->
                logStreamError(error, OperationType.LIST, path, userId)
                throw error
            }
    }

    suspend fun addReminder(
        userId: String,
        title: String,
        message: String,
        reminderType: ReminderType,
        hour: Int,
        minute: Int
    ): Result<String> {
        val path = "users/$userId/reminders"
        return try {
            val uid = requireSignedInUser(userId)
            val safeTitle = title.trim().take(120)
            val safeMessage = message.trim().ifEmpty { reminderType.defaultMessage }.take(300)
            require(safeTitle.isNotEmpty()) { "El título del recordatorio es obligatorio." }
            val docRef = db.collection("users").document(uid).collection("reminders").document()
            val payload = mapOf(
                "userId" to uid,
                "title" to safeTitle,
                "message" to safeMessage,
                "reminderType" to reminderType.name,
                "hour" to hour.coerceIn(0, 23).toLong(),
                "minute" to minute.coerceIn(0, 59).toLong(),
                "enabled" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleReminder(userId: String, reminderId: String, enabled: Boolean): Result<Unit> {
        val path = "users/$userId/reminders/$reminderId"
        return try {
            val uid = requireSignedInUser(userId)
            db.collection("users").document(uid)
                .collection("reminders").document(reminderId)
                .update(
                    mapOf(
                        "enabled" to enabled,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteReminder(userId: String, reminderId: String): Result<Unit> {
        val path = "users/$userId/reminders/$reminderId"
        return try {
            val uid = requireSignedInUser(userId)
            db.collection("users").document(uid)
                .collection("reminders").document(reminderId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
