package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.GiftItem
import com.example.data.GiftTarget
import com.example.data.GiftTransaction
import com.example.data.MonetizationRepository
import com.example.data.PayoutMethod
import com.example.data.PayoutRequestRecord
import com.example.data.UiState
import com.example.data.WalletAccount
import com.example.firebase.toFriendlyFrenchFirestoreMessage
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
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

private const val MONETIZATION_VM_TAG = "MonetizationVM"
private const val WALLET_STOP_TIMEOUT_MS = 5000L

class MonetizationViewModel(
    private val repository: MonetizationRepository,
    val currentUserId: String
) : ViewModel() {

    val walletState: StateFlow<UiState<WalletAccount?>> =
        repository.observeWallet(currentUserId)
            .map<WalletAccount?, UiState<WalletAccount?>> { UiState.Success(it) }
            .catch { error -> emit(handleStreamError(error, "Observe wallet")) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(WALLET_STOP_TIMEOUT_MS), UiState.Loading)

    val receivedGiftsState: StateFlow<UiState<List<GiftTransaction>>> =
        repository.observeReceivedGifts(currentUserId)
            .map<List<GiftTransaction>, UiState<List<GiftTransaction>>> { UiState.Success(it) }
            .catch { error -> emit(handleStreamError(error, "Observe received gifts")) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(WALLET_STOP_TIMEOUT_MS), UiState.Loading)

    val sentGiftsState: StateFlow<UiState<List<GiftTransaction>>> =
        repository.observeSentGifts(currentUserId)
            .map<List<GiftTransaction>, UiState<List<GiftTransaction>>> { UiState.Success(it) }
            .catch { error -> emit(handleStreamError(error, "Observe sent gifts")) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(WALLET_STOP_TIMEOUT_MS), UiState.Loading)

    val payoutRequestsState: StateFlow<UiState<List<PayoutRequestRecord>>> =
        repository.observePayoutRequests(currentUserId)
            .map<List<PayoutRequestRecord>, UiState<List<PayoutRequestRecord>>> { UiState.Success(it) }
            .catch { error -> emit(handleStreamError(error, "Observe payout requests")) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(WALLET_STOP_TIMEOUT_MS), UiState.Loading)

    private val _isSendingGift = MutableStateFlow(false)
    val isSendingGift: StateFlow<Boolean> = _isSendingGift.asStateFlow()

    private val _isSavingSettings = MutableStateFlow(false)
    val isSavingSettings: StateFlow<Boolean> = _isSavingSettings.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val events: SharedFlow<String> = _events.asSharedFlow()

    init {
        viewModelScope.launch {
            repository.ensureWalletInitialized()
        }
    }

    fun sendGift(
        senderName: String,
        target: GiftTarget,
        gift: GiftItem,
        note: String,
        onSuccess: () -> Unit
    ) {
        if (_isSendingGift.value) return
        viewModelScope.launch {
            _isSendingGift.value = true
            try {
                val result = repository.sendGift(senderName, target, gift, note)
                result.fold(
                    onSuccess = {
                        _events.tryEmit("${gift.emoji} ${gift.labelFr} envoyé à ${target.recipientName} !")
                        onSuccess()
                    },
                    onFailure = { error ->
                        val msg = if (error is IllegalStateException || error is IllegalArgumentException) {
                            error.message ?: "Impossible d'envoyer le cadeau."
                        } else {
                            error.toFriendlyFrenchFirestoreMessage()
                        }
                        _events.tryEmit(msg)
                    }
                )
            } finally {
                _isSendingGift.value = false
            }
        }
    }

    fun saveMonetizationSettings(enabled: Boolean, supportGoal: String) {
        viewModelScope.launch {
            _isSavingSettings.value = true
            try {
                repository.updateMonetizationSettings(enabled, supportGoal).fold(
                    onSuccess = { _events.tryEmit("Paramètres de monétisation enregistrés.") },
                    onFailure = { error -> _events.tryEmit(error.toFriendlyFrenchFirestoreMessage()) }
                )
            } finally {
                _isSavingSettings.value = false
            }
        }
    }

    fun submitPayoutRequest(
        amountCoins: Long,
        method: PayoutMethod,
        contactHandle: String,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _isSavingSettings.value = true
            try {
                repository.submitPayoutRequest(amountCoins, method, contactHandle).fold(
                    onSuccess = {
                        _events.tryEmit("Demande de retrait enregistrée pour vérification.")
                        onSuccess()
                    },
                    onFailure = { error ->
                        val msg = if (error is IllegalArgumentException) {
                            error.message ?: "Demande invalide."
                        } else {
                            error.toFriendlyFrenchFirestoreMessage()
                        }
                        _events.tryEmit(msg)
                    }
                )
            } finally {
                _isSavingSettings.value = false
            }
        }
    }

    fun notifyMessage(message: String) {
        _events.tryEmit(message)
    }

    private fun handleStreamError(error: Throwable, context: String): UiState.Error {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        Log.w(MONETIZATION_VM_TAG, "$context failed", firestoreError ?: error)
        return UiState.Error((firestoreError ?: error).toFriendlyFrenchFirestoreMessage())
    }
}
