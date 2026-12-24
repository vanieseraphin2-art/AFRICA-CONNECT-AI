package com.example.data

import android.content.Context
import com.example.R
import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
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
import org.json.JSONArray
import org.json.JSONObject

class AfroConnectRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Utilisateur non authentifié.")

    fun observeProfile(userId: String): Flow<UserProfile?> = flow {
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            UserProfile::class.java,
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

    suspend fun upsertProfile(
        displayName: String,
        headline: String,
        country: String,
        sector: Sector,
        bio: String,
        photoData: String = "",
        avatarKey: String = ""
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val cleanName = displayName.trim().take(80)
            require(cleanName.isNotEmpty()) { "Le nom affiché est obligatoire." }
            val cleanHeadline = headline.trim().take(120)
            val cleanCountry = country.trim().take(60)
            val cleanBio = bio.trim().take(400)
            val cleanPhoto = photoData.trim().take(30000)
            val cleanAvatar = avatarKey.trim().take(32)

            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            val snapshot = docRef.get().await()

            if (!snapshot.exists()) {
                val createPayload = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "displayName" to cleanName,
                    "sector" to sector.apiValue,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (cleanHeadline.isNotEmpty()) createPayload["headline"] = cleanHeadline
                if (cleanCountry.isNotEmpty()) createPayload["country"] = cleanCountry
                if (cleanBio.isNotEmpty()) createPayload["bio"] = cleanBio
                if (cleanPhoto.isNotEmpty()) createPayload["photoData"] = cleanPhoto
                if (cleanAvatar.isNotEmpty()) createPayload["avatarKey"] = cleanAvatar
                docRef.set(createPayload).await()
            } else {
                val updatePayload = mutableMapOf<String, Any>(
                    "displayName" to cleanName,
                    "headline" to cleanHeadline,
                    "country" to cleanCountry,
                    "sector" to sector.apiValue,
                    "bio" to cleanBio,
                    "photoData" to cleanPhoto,
                    "avatarKey" to cleanAvatar,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updatePayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    fun observeProjects(userId: String): Flow<List<ProjectCard>> = flow {
        val path = "users/$userId/projects"
        emitAll(
            db.collection("users").document(userId).collection("projects")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ProjectCard::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    logStreamErrorIfActive(error, userId, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun createProject(
        title: String,
        summary: String,
        category: Sector,
        status: ProjectStatus,
        targetAudience: String,
        nextSteps: List<String>
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/projects"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(100)
            val cleanSummary = summary.trim().take(500)
            require(cleanTitle.length >= 2) { "Le titre doit contenir au moins 2 caractères." }
            require(cleanSummary.length >= 2) { "Le résumé doit contenir au moins 2 caractères." }

            val cleanAudience = targetAudience.trim().take(160)
            val cleanSteps = nextSteps.map { it.trim().take(160) }.filter { it.isNotEmpty() }.take(8)

            val docRef = db.collection("users").document(uid).collection("projects").document()
            docPath = docRef.path
            val payload = mutableMapOf<String, Any>(
                "userId" to uid,
                "title" to cleanTitle,
                "summary" to cleanSummary,
                "category" to category.apiValue,
                "status" to status.apiValue,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (cleanAudience.isNotEmpty()) payload["targetAudience"] = cleanAudience
            if (cleanSteps.isNotEmpty()) payload["nextSteps"] = cleanSteps

            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateProject(
        projectId: String,
        title: String,
        summary: String,
        category: Sector,
        status: ProjectStatus,
        targetAudience: String,
        nextSteps: List<String>
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/projects/$projectId"
        return try {
            val uid = requireUserId()
            require(projectId.isNotBlank()) { "Identifiant de projet invalide." }
            val cleanTitle = title.trim().take(100)
            val cleanSummary = summary.trim().take(500)
            require(cleanTitle.length >= 2) { "Le titre doit contenir au moins 2 caractères." }
            require(cleanSummary.length >= 2) { "Le résumé doit contenir au moins 2 caractères." }

            val cleanAudience = targetAudience.trim().take(160)
            val cleanSteps = nextSteps.map { it.trim().take(160) }.filter { it.isNotEmpty() }.take(8)

            val docRef = db.collection("users").document(uid)
                .collection("projects").document(projectId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "title" to cleanTitle,
                    "summary" to cleanSummary,
                    "category" to category.apiValue,
                    "status" to status.apiValue,
                    "targetAudience" to cleanAudience,
                    "nextSteps" to cleanSteps,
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

    suspend fun updateProjectStatus(projectId: String, status: ProjectStatus): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/projects/$projectId"
        return try {
            val uid = requireUserId()
            require(projectId.isNotBlank()) { "Identifiant de projet invalide." }
            val docRef = db.collection("users").document(uid)
                .collection("projects").document(projectId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "status" to status.apiValue,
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

    suspend fun deleteProject(projectId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/projects/$projectId"
        return try {
            val uid = requireUserId()
            require(projectId.isNotBlank()) { "Identifiant de projet invalide." }
            val docRef = db.collection("users").document(uid)
                .collection("projects").document(projectId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    fun observeChatMessages(userId: String): Flow<List<ChatMessage>> = flow {
        val path = "users/$userId/chats"
        emitAll(
            db.collection("users").document(userId).collection("chats")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ChatMessage::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    logStreamErrorIfActive(error, userId, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun saveChatMessage(
        role: String,
        mode: ChatMode,
        text: String,
        attachedImageFlag: Boolean = false
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/chats"
        return try {
            val uid = requireUserId()
            val cleanRole = if (role == "MODEL") "MODEL" else "USER"
            val cleanText = text.trim().take(6000)
            require(cleanText.isNotEmpty()) { "Le message ne peut pas être vide." }

            val docRef = db.collection("users").document(uid).collection("chats").document()
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "role" to cleanRole,
                "mode" to mode.apiValue,
                "text" to cleanText,
                "attachedImageFlag" to attachedImageFlag,
                "createdAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun clearChatHistory(): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/chats"
        return try {
            val uid = requireUserId()
            path = "users/$uid/chats"
            val snapshot = db.collection("users").document(uid).collection("chats").get().await()
            snapshot.documents.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun exportUserDataJson(userId: String): Result<String> = try {
        val uid = requireUserId()
        check(uid == userId) { "Identifiant utilisateur incohérent." }
        val profileSnap = db.collection("users").document(uid).get().await()
        val projectsSnap = db.collection("users").document(uid).collection("projects").get().await()
        val chatsSnap = db.collection("users").document(uid).collection("chats").get().await()

        val root = JSONObject().apply {
            put("app", "Afro Connect AI")
            put("exportedAt", Timestamp.now().toDate().toString())
            put("profile", JSONObject().apply {
                if (profileSnap.exists()) {
                    put("displayName", profileSnap.getString("displayName").orEmpty())
                    put("headline", profileSnap.getString("headline").orEmpty())
                    put("country", profileSnap.getString("country").orEmpty())
                    put("sector", profileSnap.getString("sector").orEmpty())
                    put("bio", profileSnap.getString("bio").orEmpty())
                }
            })
            put("projects", JSONArray().apply {
                projectsSnap.documents.forEach { doc ->
                    val steps = (doc.get("nextSteps") as? List<*>)
                        ?.mapNotNull { it as? String }
                        ?: emptyList()
                    put(JSONObject().apply {
                        put("title", doc.getString("title").orEmpty())
                        put("summary", doc.getString("summary").orEmpty())
                        put("category", doc.getString("category").orEmpty())
                        put("status", doc.getString("status").orEmpty())
                        put("targetAudience", doc.getString("targetAudience").orEmpty())
                        put("nextSteps", JSONArray(steps))
                    })
                }
            })
            put("chatMessagesCount", chatsSnap.size())
        }
        Result.success(root.toString(2))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.GET, "users/$userId")
        Result.failure(e)
    }

    suspend fun deleteAllUserData(): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            val userRef = db.collection("users").document(uid)

            val projectsSnap = userRef.collection("projects").get().await()
            projectsSnap.documents.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }

            val chatsSnap = userRef.collection("chats").get().await()
            chatsSnap.documents.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }

            val likedSnap = userRef.collection("likedPosts").get().await()
            likedSnap.documents.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }

            db.collection("wallets").document(uid).delete().await()
            db.collection("public_profiles").document(uid).delete().await()
            userRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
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
