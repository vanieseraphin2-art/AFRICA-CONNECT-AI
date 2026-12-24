package com.example.data

import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class MonetizationRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Utilisateur non authentifié.")

    fun observeWallet(userId: String): Flow<WalletAccount?> = flow {
        val path = "wallets/$userId"
        emitAll(
            db.collection("wallets").document(userId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            WalletAccount::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else {
                        null
                    }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, userId, OperationType.GET, path)
                    throw error
                }
        )
    }

    suspend fun ensureWalletInitialized(): Result<Unit> {
        var docPath = "wallets/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val ref = db.collection("wallets").document(uid)
            docPath = ref.path
            val snap = ref.get().await()
            if (!snap.exists()) {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "coinsBalance" to WELCOME_BONUS_COINS,
                        "spentCoins" to 0L,
                        "monetizationEnabled" to true,
                        "supportGoal" to "",
                        "tier" to "FREE",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    fun observeReceivedGifts(userId: String): Flow<List<GiftTransaction>> = flow {
        emitAll(
            db.collection("gifts")
                .whereEqualTo("recipientId", userId)
                .limit(60)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        GiftTransaction::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, userId, OperationType.LIST, "gifts")
                    throw error
                }
        )
    }

    fun observeSentGifts(userId: String): Flow<List<GiftTransaction>> = flow {
        emitAll(
            db.collection("gifts")
                .whereEqualTo("senderId", userId)
                .limit(60)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        GiftTransaction::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, userId, OperationType.LIST, "gifts")
                    throw error
                }
        )
    }

    fun observePayoutRequests(userId: String): Flow<List<PayoutRequestRecord>> = flow {
        emitAll(
            db.collection("payout_requests")
                .whereEqualTo("userId", userId)
                .limit(20)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        PayoutRequestRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, userId, OperationType.LIST, "payout_requests")
                    throw error
                }
        )
    }

    suspend fun sendGift(
        senderName: String,
        target: GiftTarget,
        gift: GiftItem,
        note: String
    ): Result<Unit> {
        var docPath = "gifts"
        return try {
            val uid = requireUserId()
            require(target.recipientId.isNotBlank() && target.recipientId != uid) {
                "Impossible de vous envoyer un cadeau à vous-même."
            }
            val cleanSender = senderName.trim().ifBlank { "Créateur" }.take(80)
            val cleanRecipient = target.recipientName.trim().ifBlank { "Créateur" }.take(80)
            val cleanNote = note.trim().take(160)
            val cleanContextType = if (target.contextType in listOf("LIVE", "POST", "PROFILE")) {
                target.contextType
            } else {
                "PROFILE"
            }

            val walletRef = db.collection("wallets").document(uid)
            val giftRef = db.collection("gifts").document()
            docPath = giftRef.path

            // Atomic transaction: verify balance, debit sender wallet, write immutable gift receipt,
            // and announce the gift inside the live room chat when sent during a Live.
            db.runTransaction { transaction ->
                val walletSnap = transaction.get(walletRef)
                check(walletSnap.exists()) { "Portefeuille introuvable. Réessayez dans un instant." }
                val currentBalance = walletSnap.getLong("coinsBalance") ?: 0L
                val currentSpent = walletSnap.getLong("spentCoins") ?: 0L
                check(currentBalance >= gift.costCoins) {
                    "Solde insuffisant (${currentBalance} jetons disponibles)."
                }

                transaction.update(
                    walletRef,
                    mapOf(
                        "coinsBalance" to currentBalance - gift.costCoins,
                        "spentCoins" to currentSpent + gift.costCoins,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                val giftPayload = mutableMapOf<String, Any>(
                    "senderId" to uid,
                    "senderName" to cleanSender,
                    "recipientId" to target.recipientId,
                    "recipientName" to cleanRecipient,
                    "giftType" to gift.apiValue,
                    "giftLabel" to gift.labelFr,
                    "giftEmoji" to gift.emoji,
                    "amount" to gift.costCoins,
                    "contextType" to cleanContextType,
                    "createdAt" to FieldValue.serverTimestamp()
                )
                if (target.contextId.isNotBlank()) {
                    giftPayload["contextId"] = target.contextId.take(128)
                }
                if (cleanNote.isNotEmpty()) {
                    giftPayload["note"] = cleanNote
                }
                transaction.set(giftRef, giftPayload)

                if (cleanContextType == "LIVE" && target.contextId.isNotBlank()) {
                    val liveMsgRef = db.collection("live_rooms")
                        .document(target.contextId)
                        .collection("messages")
                        .document()
                    val msgText = buildString {
                        append("a offert ${gift.emoji} ${gift.labelFr} (${gift.costCoins} jetons) à $cleanRecipient")
                        if (cleanNote.isNotEmpty()) append(" : « $cleanNote »")
                    }.take(400)
                    transaction.set(
                        liveMsgRef,
                        mapOf(
                            "roomId" to target.contextId,
                            "senderId" to uid,
                            "senderName" to cleanSender,
                            "text" to msgText,
                            "kind" to "GIFT",
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }.await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateMonetizationSettings(
        enabled: Boolean,
        supportGoal: String
    ): Result<Unit> {
        var docPath = "wallets/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val ref = db.collection("wallets").document(uid)
            docPath = ref.path
            ref.update(
                mapOf(
                    "monetizationEnabled" to enabled,
                    "supportGoal" to supportGoal.trim().take(160),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun submitPayoutRequest(
        amountCoins: Long,
        method: PayoutMethod,
        contactHandle: String
    ): Result<Unit> {
        var docPath = "payout_requests"
        return try {
            val uid = requireUserId()
            require(amountCoins >= MIN_PAYOUT_COINS) {
                "Le retrait minimum est de $MIN_PAYOUT_COINS jetons reçus."
            }
            val cleanHandle = contactHandle.trim().take(120)
            require(cleanHandle.length >= 4) {
                "Indiquez des coordonnées de versement valides."
            }
            val ref = db.collection("payout_requests").document()
            docPath = ref.path
            ref.set(
                mapOf(
                    "userId" to uid,
                    "amountCoins" to amountCoins,
                    "payoutMethod" to method.apiValue,
                    "contactHandle" to cleanHandle,
                    "status" to "PENDING_REVIEW",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    private fun logStreamErrorIfActive(
        error: Throwable,
        expectedUid: String,
        operationType: OperationType,
        path: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        if (auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(firestoreError ?: error, operationType, path)
        }
    }
}
