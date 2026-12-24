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
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class SocialRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Utilisateur non authentifié.")

    // --- PUBLIC PROFILES (PII-free discovery directory) ---

    fun observePublicProfiles(): Flow<List<PublicProfile>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("public_profiles")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .limit(60)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        PublicProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    logStreamErrorIfActive(error, uid, OperationType.LIST, "public_profiles")
                    throw error
                }
        )
    }

    suspend fun ensureOrSyncPublicProfile(
        displayName: String,
        headline: String,
        country: String,
        sector: Sector,
        bio: String,
        photoData: String = "",
        avatarKey: String = ""
    ): Result<Unit> {
        var docPath = "public_profiles/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val cleanName = displayName.trim().ifBlank { "Créateur" }.take(80)
            val cleanHeadline = headline.trim().take(120)
            val cleanCountry = country.trim().take(60)
            val cleanBio = bio.trim().take(400)
            val cleanPhoto = photoData.trim().take(30000)
            val cleanAvatar = avatarKey.trim().take(32)

            val docRef = db.collection("public_profiles").document(uid)
            docPath = docRef.path
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val payload = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "displayName" to cleanName,
                    "sector" to sector.apiValue,
                    "followersCount" to 0L,
                    "followingCount" to 0L,
                    "postsCount" to 0L,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (cleanHeadline.isNotEmpty()) payload["headline"] = cleanHeadline
                if (cleanCountry.isNotEmpty()) payload["country"] = cleanCountry
                if (cleanBio.isNotEmpty()) payload["bio"] = cleanBio
                if (cleanPhoto.isNotEmpty()) payload["photoData"] = cleanPhoto
                if (cleanAvatar.isNotEmpty()) payload["avatarKey"] = cleanAvatar
                docRef.set(payload).await()
            } else {
                docRef.update(
                    mapOf(
                        "displayName" to cleanName,
                        "headline" to cleanHeadline,
                        "country" to cleanCountry,
                        "sector" to sector.apiValue,
                        "bio" to cleanBio,
                        "photoData" to cleanPhoto,
                        "avatarKey" to cleanAvatar,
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

    // --- FOLLOWS (Abonnés / Abonnements) ---

    fun observeFollowing(userId: String): Flow<List<FollowRelation>> = flow {
        emitAll(
            db.collection("follows")
                .whereEqualTo("followerId", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        FollowRelation::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    logStreamErrorIfActive(error, userId, OperationType.LIST, "follows")
                    throw error
                }
        )
    }

    fun observeFollowers(userId: String): Flow<List<FollowRelation>> = flow {
        emitAll(
            db.collection("follows")
                .whereEqualTo("targetId", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        FollowRelation::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    logStreamErrorIfActive(error, userId, OperationType.LIST, "follows")
                    throw error
                }
        )
    }

    suspend fun toggleFollow(targetUserId: String, currentlyFollowing: Boolean): Result<Boolean> {
        var path = "follows"
        return try {
            val uid = requireUserId()
            require(targetUserId.isNotBlank() && targetUserId != uid) {
                "Impossible de s'abonner à son propre profil."
            }
            val followId = "${uid}_${targetUserId}"
            path = "follows/$followId"
            val followRef = db.collection("follows").document(followId)
            val targetRef = db.collection("public_profiles").document(targetUserId)
            val meRef = db.collection("public_profiles").document(uid)

            if (currentlyFollowing) {
                followRef.delete().await()
                val targetSnap = targetRef.get().await()
                val currentFollowers = targetSnap.getLong("followersCount") ?: 0L
                if (targetSnap.exists() && currentFollowers > 0L) {
                    targetRef.update(mapOf("followersCount" to currentFollowers - 1L)).await()
                }
                val meSnap = meRef.get().await()
                val currentFollowing = meSnap.getLong("followingCount") ?: 0L
                if (meSnap.exists() && currentFollowing > 0L) {
                    meRef.update(
                        mapOf(
                            "followingCount" to currentFollowing - 1L,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
                Result.success(false)
            } else {
                followRef.set(
                    mapOf(
                        "followerId" to uid,
                        "targetId" to targetUserId,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                val targetSnap = targetRef.get().await()
                if (targetSnap.exists()) {
                    val currentFollowers = targetSnap.getLong("followersCount") ?: 0L
                    targetRef.update(mapOf("followersCount" to currentFollowers + 1L)).await()
                }
                val meSnap = meRef.get().await()
                if (meSnap.exists()) {
                    val currentFollowing = meSnap.getLong("followingCount") ?: 0L
                    meRef.update(
                        mapOf(
                            "followingCount" to currentFollowing + 1L,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
                Result.success(true)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- PUBLICATIONS (Community Feed) ---

    fun observePublications(userId: String): Flow<List<Publication>> = flow {
        emitAll(
            db.collection("posts")
                .whereEqualTo("visibility", "PUBLIC")
                .limit(60)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Publication::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, userId, OperationType.LIST, "posts")
                    throw error
                }
        )
    }

    fun observeLikedPostIds(userId: String): Flow<Set<String>> = flow {
        emitAll(
            db.collection("users").document(userId).collection("likedPosts")
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.map { it.id }.toSet()
                }
                .catch { error ->
                    logStreamErrorIfActive(error, userId, OperationType.LIST, "users/$userId/likedPosts")
                    throw error
                }
        )
    }

    suspend fun createPublication(
        authorName: String,
        authorHeadline: String,
        content: String,
        category: Sector,
        tags: List<String>
    ): Result<Unit> {
        var docPath = "posts"
        return try {
            val uid = requireUserId()
            val cleanName = authorName.trim().ifBlank { "Créateur" }.take(80)
            val cleanHeadline = authorHeadline.trim().take(120)
            val cleanContent = content.trim().take(1500)
            require(cleanContent.length >= 2) { "La publication est trop courte." }
            val cleanTags = tags.map { it.trim().removePrefix("#").take(24) }
                .filter { it.isNotEmpty() }
                .distinct()
                .take(6)

            val docRef = db.collection("posts").document()
            docPath = docRef.path
            val payload = mutableMapOf<String, Any>(
                "authorId" to uid,
                "authorName" to cleanName,
                "content" to cleanContent,
                "category" to category.apiValue,
                "likesCount" to 0L,
                "commentsCount" to 0L,
                "visibility" to "PUBLIC",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (cleanHeadline.isNotEmpty()) payload["authorHeadline"] = cleanHeadline
            if (cleanTags.isNotEmpty()) payload["tags"] = cleanTags
            docRef.set(payload).await()

            val meRef = db.collection("public_profiles").document(uid)
            val meSnap = meRef.get().await()
            if (meSnap.exists()) {
                val count = meSnap.getLong("postsCount") ?: 0L
                meRef.update(
                    mapOf(
                        "postsCount" to count + 1L,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deletePublication(postId: String): Result<Unit> {
        var docPath = "posts/$postId"
        return try {
            val uid = requireUserId()
            require(postId.isNotBlank())
            db.collection("posts").document(postId).delete().await()
            val meRef = db.collection("public_profiles").document(uid)
            val meSnap = meRef.get().await()
            val count = meSnap.getLong("postsCount") ?: 0L
            if (meSnap.exists() && count > 0L) {
                meRef.update(
                    mapOf(
                        "postsCount" to count - 1L,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleLike(postId: String, currentlyLiked: Boolean): Result<Unit> {
        var docPath = "posts/$postId"
        return try {
            val uid = requireUserId()
            val postRef = db.collection("posts").document(postId)
            val markerRef = db.collection("users").document(uid).collection("likedPosts").document(postId)
            val snap = postRef.get().await()
            val currentLikes = snap.getLong("likesCount") ?: 0L

            if (currentlyLiked) {
                markerRef.delete().await()
                if (snap.exists() && currentLikes > 0L) {
                    postRef.update(mapOf("likesCount" to currentLikes - 1L)).await()
                }
            } else {
                markerRef.set(
                    mapOf(
                        "userId" to uid,
                        "postId" to postId,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                if (snap.exists()) {
                    postRef.update(mapOf("likesCount" to currentLikes + 1L)).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    fun observeComments(postId: String, userId: String): Flow<List<PostComment>> = flow {
        emitAll(
            db.collection("posts").document(postId).collection("comments")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        PostComment::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    logStreamErrorIfActive(error, userId, OperationType.LIST, "posts/$postId/comments")
                    throw error
                }
        )
    }

    suspend fun addComment(postId: String, authorName: String, text: String): Result<Unit> {
        var docPath = "posts/$postId/comments"
        return try {
            val uid = requireUserId()
            val cleanText = text.trim().take(600)
            require(cleanText.isNotEmpty()) { "Le commentaire est vide." }
            val cleanName = authorName.trim().ifBlank { "Créateur" }.take(80)

            val postRef = db.collection("posts").document(postId)
            val commentRef = postRef.collection("comments").document()
            docPath = commentRef.path
            commentRef.set(
                mapOf(
                    "postId" to postId,
                    "authorId" to uid,
                    "authorName" to cleanName,
                    "text" to cleanText,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            val postSnap = postRef.get().await()
            if (postSnap.exists()) {
                val count = postSnap.getLong("commentsCount") ?: 0L
                postRef.update(mapOf("commentsCount" to count + 1L)).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    // --- LIVE SESSIONS (Salons Live en direct) ---

    fun observeLiveRooms(userId: String): Flow<List<LiveRoom>> = flow {
        emitAll(
            db.collection("live_rooms")
                .whereEqualTo("visibility", "PUBLIC")
                .limit(40)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        LiveRoom::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, userId, OperationType.LIST, "live_rooms")
                    throw error
                }
        )
    }

    suspend fun createLiveRoom(
        hostName: String,
        title: String,
        topic: String,
        category: Sector,
        startImmediately: Boolean,
        cameraEnabled: Boolean = false,
        cameraFacing: String = "FRONT"
    ): Result<String> {
        var docPath = "live_rooms"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(100)
            val cleanTopic = topic.trim().take(300)
            require(cleanTitle.length >= 3) { "Le titre du live doit contenir au moins 3 caractères." }
            require(cleanTopic.length >= 2) { "Ajoutez un sujet ou thème pour ce live." }
            val cleanHost = hostName.trim().ifBlank { "Hôte" }.take(80)
            val cleanFacing = if (cameraFacing == "BACK") "BACK" else "FRONT"

            val docRef = db.collection("live_rooms").document()
            docPath = docRef.path
            val status = if (startImmediately) LiveStatus.LIVE.apiValue else LiveStatus.SCHEDULED.apiValue
            docRef.set(
                mapOf(
                    "hostId" to uid,
                    "hostName" to cleanHost,
                    "title" to cleanTitle,
                    "topic" to cleanTopic,
                    "category" to category.apiValue,
                    "status" to status,
                    "visibility" to "PUBLIC",
                    "viewersCount" to 1L,
                    "reactionsCount" to 0L,
                    "cameraEnabled" to cameraEnabled,
                    "cameraFacing" to cleanFacing,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateLiveStatus(roomId: String, status: LiveStatus): Result<Unit> {
        val docPath = "live_rooms/$roomId"
        return try {
            requireUserId()
            val updates = mutableMapOf<String, Any>(
                "status" to status.apiValue,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (status == LiveStatus.ENDED) {
                updates["cameraEnabled"] = false
            }
            db.collection("live_rooms").document(roomId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateLiveCameraState(
        roomId: String,
        cameraEnabled: Boolean,
        cameraFacing: String
    ): Result<Unit> {
        val docPath = "live_rooms/$roomId"
        return try {
            requireUserId()
            val cleanFacing = if (cameraFacing == "BACK") "BACK" else "FRONT"
            db.collection("live_rooms").document(roomId).update(
                mapOf(
                    "cameraEnabled" to cameraEnabled,
                    "cameraFacing" to cleanFacing,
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

    fun observeLiveCameraFrame(roomId: String, userId: String): Flow<LiveCameraFrame?> = flow {
        emitAll(
            db.collection("live_rooms").document(roomId).collection("stream").document("frame")
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(
                        LiveCameraFrame::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    logStreamErrorIfActive(error, userId, OperationType.GET, "live_rooms/$roomId/stream/frame")
                    emit(null)
                }
        )
    }

    suspend fun publishLiveCameraFrame(
        roomId: String,
        frameData: String,
        cameraFacing: String,
        active: Boolean
    ): Result<Unit> {
        val docPath = "live_rooms/$roomId/stream/frame"
        return try {
            val uid = requireUserId()
            val cleanFacing = if (cameraFacing == "BACK") "BACK" else "FRONT"
            val cleanData = if (active) frameData.take(28000) else ""
            db.collection("live_rooms").document(roomId).collection("stream").document("frame")
                .set(
                    mapOf(
                        "roomId" to roomId,
                        "hostId" to uid,
                        "frameData" to cleanData,
                        "cameraFacing" to cleanFacing,
                        "active" to active,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun clearLiveCameraFrame(roomId: String): Result<Unit> {
        val docPath = "live_rooms/$roomId/stream/frame"
        return try {
            val uid = requireUserId()
            db.collection("live_rooms").document(roomId).collection("stream").document("frame")
                .set(
                    mapOf(
                        "roomId" to roomId,
                        "hostId" to uid,
                        "frameData" to "",
                        "cameraFacing" to "FRONT",
                        "active" to false,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun adjustLiveViewers(roomId: String, delta: Long): Result<Unit> {
        val docPath = "live_rooms/$roomId"
        return try {
            requireUserId()
            val ref = db.collection("live_rooms").document(roomId)
            val snap = ref.get().await()
            if (snap.exists()) {
                val current = snap.getLong("viewersCount") ?: 0L
                val next = (current + delta).coerceAtLeast(0L)
                if (next == current + 1L || next == current - 1L) {
                    ref.update(mapOf("viewersCount" to next)).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    fun observeLiveMessages(roomId: String, userId: String): Flow<List<LiveMessage>> = flow {
        emitAll(
            db.collection("live_rooms").document(roomId).collection("messages")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        LiveMessage::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    logStreamErrorIfActive(error, userId, OperationType.LIST, "live_rooms/$roomId/messages")
                    throw error
                }
        )
    }

    suspend fun sendLiveMessage(
        roomId: String,
        senderName: String,
        text: String,
        kind: String = "CHAT"
    ): Result<Unit> {
        var docPath = "live_rooms/$roomId/messages"
        return try {
            val uid = requireUserId()
            val cleanText = text.trim().take(400)
            require(cleanText.isNotEmpty())
            val cleanSender = senderName.trim().ifBlank { "Participant" }.take(80)
            val cleanKind = if (kind in listOf("CHAT", "REACTION", "SYSTEM", "GIFT")) kind else "CHAT"

            val roomRef = db.collection("live_rooms").document(roomId)
            val msgRef = roomRef.collection("messages").document()
            docPath = msgRef.path
            msgRef.set(
                mapOf(
                    "roomId" to roomId,
                    "senderId" to uid,
                    "senderName" to cleanSender,
                    "text" to cleanText,
                    "kind" to cleanKind,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            if (cleanKind == "REACTION") {
                val roomSnap = roomRef.get().await()
                if (roomSnap.exists()) {
                    val current = roomSnap.getLong("reactionsCount") ?: 0L
                    roomRef.update(mapOf("reactionsCount" to current + 1L)).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    // --- GOOGLE PLAY UGC SAFETY REPORTS ---

    suspend fun submitReport(targetType: String, targetId: String, reason: String): Result<Unit> {
        var docPath = "reports"
        return try {
            val uid = requireUserId()
            val cleanReason = reason.trim().take(300)
            require(cleanReason.length >= 3) { "Indiquez brièvement la raison du signalement." }
            val ref = db.collection("reports").document()
            docPath = ref.path
            ref.set(
                mapOf(
                    "reporterId" to uid,
                    "targetType" to targetType,
                    "targetId" to targetId,
                    "reason" to cleanReason,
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
