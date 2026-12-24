package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AiRepository
import com.example.data.FollowRelation
import com.example.data.LiveCameraFrame
import com.example.data.LiveMessage
import com.example.data.LiveRoom
import com.example.data.LiveStatus
import com.example.data.PostComment
import com.example.data.PublicProfile
import com.example.data.Publication
import com.example.data.Sector
import com.example.data.SocialRepository
import com.example.data.UiState
import com.example.firebase.toFriendlyFrenchFirestoreMessage
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val SOCIAL_VM_TAG = "SocialVM"
private const val STOP_TIMEOUT_MS = 5000L

@OptIn(ExperimentalCoroutinesApi::class)
class SocialViewModel(
    private val socialRepository: SocialRepository,
    private val aiRepository: AiRepository,
    val currentUserId: String,
    private val fallbackDisplayName: String
) : ViewModel() {

    val publicProfilesState: StateFlow<UiState<List<PublicProfile>>> =
        socialRepository.observePublicProfiles()
            .map<List<PublicProfile>, UiState<List<PublicProfile>>> { UiState.Success(it) }
            .catch { error -> emit(handleStreamError(error, "Observe public profiles")) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val followingState: StateFlow<UiState<List<FollowRelation>>> =
        socialRepository.observeFollowing(currentUserId)
            .map<List<FollowRelation>, UiState<List<FollowRelation>>> { UiState.Success(it) }
            .catch { error -> emit(handleStreamError(error, "Observe following")) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val followersState: StateFlow<UiState<List<FollowRelation>>> =
        socialRepository.observeFollowers(currentUserId)
            .map<List<FollowRelation>, UiState<List<FollowRelation>>> { UiState.Success(it) }
            .catch { error -> emit(handleStreamError(error, "Observe followers")) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val publicationsState: StateFlow<UiState<List<Publication>>> =
        socialRepository.observePublications(currentUserId)
            .map<List<Publication>, UiState<List<Publication>>> { UiState.Success(it) }
            .catch { error -> emit(handleStreamError(error, "Observe publications")) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val likedPostIds: StateFlow<Set<String>> =
        socialRepository.observeLikedPostIds(currentUserId)
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                emit(emptySet())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptySet())

    val liveRoomsState: StateFlow<UiState<List<LiveRoom>>> =
        socialRepository.observeLiveRooms(currentUserId)
            .map<List<LiveRoom>, UiState<List<LiveRoom>>> { UiState.Success(it) }
            .catch { error -> emit(handleStreamError(error, "Observe live rooms")) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    private val _activeCommentPostId = MutableStateFlow<String?>(null)
    val activePostComments: StateFlow<UiState<List<PostComment>>> =
        _activeCommentPostId.flatMapLatest { postId ->
            if (postId.isNullOrBlank()) {
                flowOf(UiState.Success(emptyList()))
            } else {
                socialRepository.observeComments(postId, currentUserId)
                    .map<List<PostComment>, UiState<List<PostComment>>> { UiState.Success(it) }
                    .catch { error -> emit(handleStreamError(error, "Observe comments")) }
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Success(emptyList()))

    private val _activeLiveRoomId = MutableStateFlow<String?>(null)
    val activeLiveRoomId: StateFlow<String?> = _activeLiveRoomId.asStateFlow()

    val activeLiveMessages: StateFlow<UiState<List<LiveMessage>>> =
        _activeLiveRoomId.flatMapLatest { roomId ->
            if (roomId.isNullOrBlank()) {
                flowOf(UiState.Success(emptyList()))
            } else {
                socialRepository.observeLiveMessages(roomId, currentUserId)
                    .map<List<LiveMessage>, UiState<List<LiveMessage>>> { UiState.Success(it) }
                    .catch { error -> emit(handleStreamError(error, "Observe live messages")) }
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Success(emptyList()))

    val activeLiveFrame: StateFlow<LiveCameraFrame?> =
        _activeLiveRoomId.flatMapLatest { roomId ->
            if (roomId.isNullOrBlank()) {
                flowOf(null)
            } else {
                socialRepository.observeLiveCameraFrame(roomId, currentUserId)
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        emit(null)
                    }
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    private val _aiDraftLoading = MutableStateFlow(false)
    val aiDraftLoading: StateFlow<Boolean> = _aiDraftLoading.asStateFlow()

    private val _liveSummary = MutableStateFlow<String?>(null)
    val liveSummary: StateFlow<String?> = _liveSummary.asStateFlow()

    private val _liveSummaryLoading = MutableStateFlow(false)
    val liveSummaryLoading: StateFlow<Boolean> = _liveSummaryLoading.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val events: SharedFlow<String> = _events.asSharedFlow()

    init {
        viewModelScope.launch {
            socialRepository.ensureOrSyncPublicProfile(
                displayName = fallbackDisplayName,
                headline = "",
                country = "",
                sector = Sector.TECH,
                bio = ""
            )
        }
    }

    fun syncPublicProfile(
        displayName: String,
        headline: String,
        country: String,
        sector: Sector,
        bio: String,
        photoData: String = "",
        avatarKey: String = ""
    ) {
        viewModelScope.launch {
            socialRepository.ensureOrSyncPublicProfile(
                displayName = displayName,
                headline = headline,
                country = country,
                sector = sector,
                bio = bio,
                photoData = photoData,
                avatarKey = avatarKey
            )
        }
    }

    fun toggleFollow(targetUserId: String, currentlyFollowing: Boolean) {
        viewModelScope.launch {
            val result = socialRepository.toggleFollow(targetUserId, currentlyFollowing)
            result.fold(
                onSuccess = { nowFollowing ->
                    _events.tryEmit(if (nowFollowing) "Abonnement ajouté." else "Désabonnement effectué.")
                },
                onFailure = { error -> _events.tryEmit(error.toFriendlyFrenchFirestoreMessage()) }
            )
        }
    }

    fun createPublication(
        authorName: String,
        authorHeadline: String,
        content: String,
        category: Sector,
        tagsRaw: String,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            val tags = tagsRaw.split(",", " ")
                .map { it.trim().removePrefix("#") }
                .filter { it.isNotEmpty() }
            val result = socialRepository.createPublication(
                authorName = authorName.ifBlank { fallbackDisplayName },
                authorHeadline = authorHeadline,
                content = content,
                category = category,
                tags = tags
            )
            result.fold(
                onSuccess = {
                    _events.tryEmit("Publication partagée avec la communauté.")
                    onSuccess()
                },
                onFailure = { error -> _events.tryEmit(error.toFriendlyFrenchFirestoreMessage()) }
            )
        }
    }

    fun deletePublication(postId: String) {
        viewModelScope.launch {
            val result = socialRepository.deletePublication(postId)
            result.fold(
                onSuccess = { _events.tryEmit("Publication supprimée.") },
                onFailure = { error -> _events.tryEmit(error.toFriendlyFrenchFirestoreMessage()) }
            )
        }
    }

    fun toggleLike(postId: String) {
        val liked = likedPostIds.value.contains(postId)
        viewModelScope.launch {
            socialRepository.toggleLike(postId, liked).onFailure { error ->
                _events.tryEmit(error.toFriendlyFrenchFirestoreMessage())
            }
        }
    }

    fun openComments(postId: String?) {
        _activeCommentPostId.value = postId
    }

    fun addComment(postId: String, authorName: String, text: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            val result = socialRepository.addComment(
                postId = postId,
                authorName = authorName.ifBlank { fallbackDisplayName },
                text = text
            )
            result.fold(
                onSuccess = { onSuccess() },
                onFailure = { error -> _events.tryEmit(error.toFriendlyFrenchFirestoreMessage()) }
            )
        }
    }

    fun generateAiPostDraft(topic: String, sector: Sector, onResult: (String) -> Unit) {
        if (topic.trim().length < 3) {
            _events.tryEmit("Indiquez un sujet court avant de générer.")
            return
        }
        viewModelScope.launch {
            _aiDraftLoading.value = true
            try {
                val draft = aiRepository.generatePostDraft(topic.trim(), sector)
                if (draft.isNotBlank()) {
                    onResult(draft)
                } else {
                    _events.tryEmit("L'IA n'a généré aucun texte.")
                }
            } catch (e: TimeoutCancellationException) {
                _events.tryEmit("Génération trop longue. Réessayez.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _events.tryEmit(e.localizedMessage ?: "Erreur lors de la rédaction IA.")
            } finally {
                _aiDraftLoading.value = false
            }
        }
    }

    fun createLiveRoom(
        hostName: String,
        title: String,
        topic: String,
        category: Sector,
        startImmediately: Boolean,
        cameraEnabled: Boolean = false,
        onCreated: (String) -> Unit
    ) {
        viewModelScope.launch {
            val result = socialRepository.createLiveRoom(
                hostName = hostName.ifBlank { fallbackDisplayName },
                title = title,
                topic = topic,
                category = category,
                startImmediately = startImmediately,
                cameraEnabled = cameraEnabled,
                cameraFacing = "FRONT"
            )
            result.fold(
                onSuccess = { roomId ->
                    _events.tryEmit(if (startImmediately) "Live démarré !" else "Live programmé.")
                    onCreated(roomId)
                },
                onFailure = { error -> _events.tryEmit(error.toFriendlyFrenchFirestoreMessage()) }
            )
        }
    }

    fun enterLiveRoom(roomId: String, isHost: Boolean) {
        _liveSummary.value = null
        _activeLiveRoomId.value = roomId
        if (!isHost) {
            viewModelScope.launch {
                socialRepository.adjustLiveViewers(roomId, +1L)
            }
        }
    }

    fun leaveLiveRoom(isHost: Boolean) {
        val roomId = _activeLiveRoomId.value
        _activeLiveRoomId.value = null
        _liveSummary.value = null
        if (roomId != null) {
            viewModelScope.launch {
                if (isHost) {
                    socialRepository.clearLiveCameraFrame(roomId)
                } else {
                    socialRepository.adjustLiveViewers(roomId, -1L)
                }
            }
        }
    }

    fun updateLiveStatus(roomId: String, status: LiveStatus) {
        viewModelScope.launch {
            socialRepository.updateLiveStatus(roomId, status).fold(
                onSuccess = {
                    if (status == LiveStatus.ENDED) {
                        socialRepository.clearLiveCameraFrame(roomId)
                    }
                    _events.tryEmit(
                        when (status) {
                            LiveStatus.LIVE -> "Le Live est maintenant en direct."
                            LiveStatus.ENDED -> "Le Live est terminé."
                            LiveStatus.SCHEDULED -> "Le Live est programmé."
                        }
                    )
                },
                onFailure = { error -> _events.tryEmit(error.toFriendlyFrenchFirestoreMessage()) }
            )
        }
    }

    fun updateLiveCameraState(roomId: String, cameraEnabled: Boolean, cameraFacing: String) {
        viewModelScope.launch {
            socialRepository.updateLiveCameraState(roomId, cameraEnabled, cameraFacing)
            if (!cameraEnabled) {
                socialRepository.clearLiveCameraFrame(roomId)
            }
        }
    }

    fun publishLiveCameraFrame(roomId: String, frameData: String, cameraFacing: String, active: Boolean) {
        viewModelScope.launch {
            socialRepository.publishLiveCameraFrame(roomId, frameData, cameraFacing, active)
        }
    }

    fun clearLiveCameraFrame(roomId: String) {
        viewModelScope.launch {
            socialRepository.clearLiveCameraFrame(roomId)
        }
    }

    fun sendLiveChatMessage(roomId: String, senderName: String, text: String, kind: String = "CHAT") {
        viewModelScope.launch {
            socialRepository.sendLiveMessage(
                roomId = roomId,
                senderName = senderName.ifBlank { fallbackDisplayName },
                text = text,
                kind = kind
            ).onFailure { error ->
                _events.tryEmit(error.toFriendlyFrenchFirestoreMessage())
            }
        }
    }

    fun summarizeActiveLive(title: String) {
        val messages = (activeLiveMessages.value as? UiState.Success)?.data.orEmpty()
        if (messages.none { it.kind == "CHAT" }) {
            _events.tryEmit("Pas encore assez de messages pour résumer.")
            return
        }
        viewModelScope.launch {
            _liveSummaryLoading.value = true
            try {
                _liveSummary.value = aiRepository.summarizeLiveMessages(title, messages)
            } catch (e: TimeoutCancellationException) {
                _events.tryEmit("Délai dépassé pour le résumé IA.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _events.tryEmit(e.localizedMessage ?: "Impossible de résumer le Live.")
            } finally {
                _liveSummaryLoading.value = false
            }
        }
    }

    fun clearLiveSummary() {
        _liveSummary.value = null
    }

    fun submitReport(targetType: String, targetId: String, reason: String) {
        viewModelScope.launch {
            socialRepository.submitReport(targetType, targetId, reason).fold(
                onSuccess = { _events.tryEmit("Signalement envoyé. Merci de protéger la communauté.") },
                onFailure = { error -> _events.tryEmit(error.toFriendlyFrenchFirestoreMessage()) }
            )
        }
    }

    private fun handleStreamError(error: Throwable, context: String): UiState.Error {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        Log.w(SOCIAL_VM_TAG, "$context failed", firestoreError ?: error)
        return UiState.Error((firestoreError ?: error).toFriendlyFrenchFirestoreMessage())
    }
}
