package com.example.ui

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AfroConnectRepository
import com.example.data.AiRepository
import com.example.data.AiStreamState
import com.example.data.ChatMessage
import com.example.data.ChatMode
import com.example.data.PlanGeneratorState
import com.example.data.ProjectCard
import com.example.data.ProjectStatus
import com.example.data.Sector
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.firebase.toFriendlyFrenchFirestoreMessage
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val VM_TAG = "AfroConnectVM"
private const val STOP_TIMEOUT_MS = 5000L

class AfroConnectViewModel(
    private val repository: AfroConnectRepository,
    private val aiRepository: AiRepository,
    val currentUserId: String,
    val initialDisplayName: String
) : ViewModel() {

    val profileState: StateFlow<UiState<UserProfile?>> = repository.observeProfile(currentUserId)
        .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            Log.w(VM_TAG, "Error observing profile", firestoreError ?: error)
            emit(UiState.Error((firestoreError ?: error).toFriendlyFrenchFirestoreMessage()))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiState.Loading
        )

    val projectsState: StateFlow<UiState<List<ProjectCard>>> = repository.observeProjects(currentUserId)
        .map<List<ProjectCard>, UiState<List<ProjectCard>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            Log.w(VM_TAG, "Error observing projects", firestoreError ?: error)
            emit(UiState.Error((firestoreError ?: error).toFriendlyFrenchFirestoreMessage()))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiState.Loading
        )

    val chatsState: StateFlow<UiState<List<ChatMessage>>> = repository.observeChatMessages(currentUserId)
        .map<List<ChatMessage>, UiState<List<ChatMessage>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            Log.w(VM_TAG, "Error observing chats", firestoreError ?: error)
            emit(UiState.Error((firestoreError ?: error).toFriendlyFrenchFirestoreMessage()))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiState.Loading
        )

    private val _selectedChatMode = MutableStateFlow(ChatMode.GENERAL)
    val selectedChatMode: StateFlow<ChatMode> = _selectedChatMode.asStateFlow()

    private val _aiStreamState = MutableStateFlow<AiStreamState>(AiStreamState.Idle)
    val aiStreamState: StateFlow<AiStreamState> = _aiStreamState.asStateFlow()

    private val _planGeneratorState = MutableStateFlow<PlanGeneratorState>(PlanGeneratorState.Idle)
    val planGeneratorState: StateFlow<PlanGeneratorState> = _planGeneratorState.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val events: SharedFlow<String> = _events.asSharedFlow()

    private val _exportJsonEvent = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val exportJsonEvent: SharedFlow<String> = _exportJsonEvent.asSharedFlow()

    fun selectChatMode(mode: ChatMode) {
        _selectedChatMode.value = mode
        if (_aiStreamState.value is AiStreamState.Error) {
            _aiStreamState.value = AiStreamState.Idle
        }
    }

    fun dismissAiError() {
        if (_aiStreamState.value is AiStreamState.Error) {
            _aiStreamState.value = AiStreamState.Idle
        }
    }

    fun sendChatMessage(
        text: String,
        attachedImageUri: Uri?,
        contentResolver: ContentResolver
    ) {
        val cleanText = text.trim()
        if (cleanText.isEmpty()) return
        if (_aiStreamState.value is AiStreamState.Thinking || _aiStreamState.value is AiStreamState.Streaming) {
            return
        }

        val mode = _selectedChatMode.value
        val currentHistory = (chatsState.value as? UiState.Success)?.data.orEmpty()

        viewModelScope.launch {
            _aiStreamState.value = AiStreamState.Thinking
            try {
                val decodedBitmap = if (attachedImageUri != null) {
                    decodeScaledBitmap(contentResolver, attachedImageUri)
                } else {
                    null
                }

                val userSaveResult = repository.saveChatMessage(
                    role = "USER",
                    mode = mode,
                    text = cleanText,
                    attachedImageFlag = decodedBitmap != null
                )
                if (userSaveResult.isFailure) {
                    _events.tryEmit(
                        userSaveResult.exceptionOrNull()?.toFriendlyFrenchFirestoreMessage()
                            ?: "Impossible d'enregistrer votre message."
                    )
                }

                val reply = aiRepository.streamChatReply(
                    mode = mode,
                    history = currentHistory,
                    userText = cleanText,
                    attachedImage = decodedBitmap,
                    onDelta = { accumulated ->
                        _aiStreamState.value = AiStreamState.Streaming(accumulated)
                    }
                )

                if (reply.isNotBlank()) {
                    val modelSaveResult = repository.saveChatMessage(
                        role = "MODEL",
                        mode = mode,
                        text = reply,
                        attachedImageFlag = false
                    )
                    if (modelSaveResult.isFailure) {
                        _events.tryEmit("Réponse reçue mais non archivée dans le cloud.")
                    }
                    _aiStreamState.value = AiStreamState.Idle
                } else {
                    _aiStreamState.value = AiStreamState.Error("L'assistant IA n'a renvoyé aucune réponse.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(VM_TAG, "AI chat timed out", e)
                _aiStreamState.value = AiStreamState.Error(
                    "Délai dépassé. Vérifiez votre connexion et réessayez."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(VM_TAG, "AI chat failed", e)
                _aiStreamState.value = AiStreamState.Error(
                    e.localizedMessage ?: "Erreur lors de la réponse de l'assistant IA."
                )
            }
        }
    }

    fun clearChatHistory() {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.clearChatHistory()
            _isBusy.value = false
            result.fold(
                onSuccess = {
                    _aiStreamState.value = AiStreamState.Idle
                    _events.tryEmit("Historique de conversation effacé.")
                },
                onFailure = { error ->
                    _events.tryEmit(error.toFriendlyFrenchFirestoreMessage())
                }
            )
        }
    }

    fun generateProjectPlan(ideaPrompt: String) {
        val cleanIdea = ideaPrompt.trim()
        if (cleanIdea.length < 5) {
            _planGeneratorState.value = PlanGeneratorState.Error(
                "Décrivez votre idée en quelques mots (minimum 5 caractères)."
            )
            return
        }

        viewModelScope.launch {
            _planGeneratorState.value = PlanGeneratorState.Generating
            try {
                val plan = aiRepository.generateStructuredProjectPlan(cleanIdea)
                _planGeneratorState.value = PlanGeneratorState.Ready(plan)
            } catch (e: TimeoutCancellationException) {
                Log.e(VM_TAG, "Project plan generation timed out", e)
                _planGeneratorState.value = PlanGeneratorState.Error(
                    "La génération a pris trop de temps. Veuillez réessayer."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(VM_TAG, "Project plan generation failed", e)
                _planGeneratorState.value = PlanGeneratorState.Error(
                    e.localizedMessage ?: "Impossible de structurer cette idée pour le moment."
                )
            }
        }
    }

    fun resetPlanGenerator() {
        _planGeneratorState.value = PlanGeneratorState.Idle
    }

    fun createProject(
        title: String,
        summary: String,
        category: Sector,
        status: ProjectStatus,
        targetAudience: String,
        nextSteps: List<String>,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.createProject(
                title = title,
                summary = summary,
                category = category,
                status = status,
                targetAudience = targetAudience,
                nextSteps = nextSteps
            )
            _isBusy.value = false
            result.fold(
                onSuccess = {
                    _events.tryEmit("Projet enregistré dans le cloud.")
                    onSuccess()
                },
                onFailure = { error ->
                    _events.tryEmit(error.toFriendlyFrenchFirestoreMessage())
                }
            )
        }
    }

    fun updateProject(
        projectId: String,
        title: String,
        summary: String,
        category: Sector,
        status: ProjectStatus,
        targetAudience: String,
        nextSteps: List<String>,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.updateProject(
                projectId = projectId,
                title = title,
                summary = summary,
                category = category,
                status = status,
                targetAudience = targetAudience,
                nextSteps = nextSteps
            )
            _isBusy.value = false
            result.fold(
                onSuccess = {
                    _events.tryEmit("Projet mis à jour.")
                    onSuccess()
                },
                onFailure = { error ->
                    _events.tryEmit(error.toFriendlyFrenchFirestoreMessage())
                }
            )
        }
    }

    fun updateProjectStatus(projectId: String, status: ProjectStatus) {
        viewModelScope.launch {
            val result = repository.updateProjectStatus(projectId, status)
            result.onFailure { error ->
                _events.tryEmit(error.toFriendlyFrenchFirestoreMessage())
            }
        }
    }

    fun deleteProject(projectId: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.deleteProject(projectId)
            _isBusy.value = false
            result.fold(
                onSuccess = { _events.tryEmit("Projet supprimé.") },
                onFailure = { error -> _events.tryEmit(error.toFriendlyFrenchFirestoreMessage()) }
            )
        }
    }

    fun saveProfile(
        displayName: String,
        headline: String,
        country: String,
        sector: Sector,
        bio: String,
        photoData: String = "",
        avatarKey: String = "",
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.upsertProfile(
                displayName = displayName,
                headline = headline,
                country = country,
                sector = sector,
                bio = bio,
                photoData = photoData,
                avatarKey = avatarKey
            )
            _isBusy.value = false
            result.fold(
                onSuccess = {
                    _events.tryEmit("Profil mis à jour.")
                    onSuccess()
                },
                onFailure = { error ->
                    _events.tryEmit(error.toFriendlyFrenchFirestoreMessage())
                }
            )
        }
    }

    fun requestDataExport() {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.exportUserDataJson(currentUserId)
            _isBusy.value = false
            result.fold(
                onSuccess = { json -> _exportJsonEvent.tryEmit(json) },
                onFailure = { error -> _events.tryEmit(error.toFriendlyFrenchFirestoreMessage()) }
            )
        }
    }

    suspend fun deleteAllCloudData(): Result<Unit> {
        _isBusy.value = true
        val result = repository.deleteAllUserData()
        _isBusy.value = false
        return result
    }

    fun notifyMessage(message: String) {
        _events.tryEmit(message)
    }

    private suspend fun decodeScaledBitmap(
        contentResolver: ContentResolver,
        uri: Uri
    ): Bitmap? = withContext(Dispatchers.IO) {
        try {
            val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOptions)
            }
            val maxDim = 1024
            var sampleSize = 1
            while (boundsOptions.outWidth / sampleSize > maxDim ||
                boundsOptions.outHeight / sampleSize > maxDim
            ) {
                sampleSize *= 2
            }
            val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOptions)
            }
        } catch (e: Exception) {
            Log.e(VM_TAG, "Failed to decode attached image", e)
            null
        }
    }
}
