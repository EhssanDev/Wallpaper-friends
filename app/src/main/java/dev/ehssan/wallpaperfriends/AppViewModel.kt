package dev.ehssan.wallpaperfriends

import android.app.Application
import android.net.Uri
import android.util.Base64
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.ehssan.wallpaperfriends.data.FirebaseRepo
import dev.ehssan.wallpaperfriends.model.FriendUi
import dev.ehssan.wallpaperfriends.model.PendingRequestUi
import dev.ehssan.wallpaperfriends.model.RequestStatus
import dev.ehssan.wallpaperfriends.model.TrustLevel
import dev.ehssan.wallpaperfriends.notify.NotificationHelper
import dev.ehssan.wallpaperfriends.wallpaper.ImageCompressor
import dev.ehssan.wallpaperfriends.wallpaper.WallpaperApplier
import dev.ehssan.wallpaperfriends.work.SyncScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed class UiMessage {
    data class Info(val text: String) : UiMessage()
    data class ErrorText(val text: String) : UiMessage()
}

class AppViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = FirebaseRepo.get()
    private val autoHandledIds = mutableSetOf<String>()

    private val _inviteCode = MutableStateFlow<String?>(null)
    val inviteCode: StateFlow<String?> = _inviteCode.asStateFlow()

    private val _message = MutableStateFlow<UiMessage?>(null)
    val message: StateFlow<UiMessage?> = _message.asStateFlow()

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    val friends: StateFlow<List<FriendUi>> = repo.friendsFlow()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _manualApprovals = MutableStateFlow<List<PendingRequestUi>>(emptyList())
    val manualApprovals: StateFlow<List<PendingRequestUi>> = _manualApprovals.asStateFlow()

    init {
        viewModelScope.launch {
            try {
                _inviteCode.value = repo.ensureSignedIn()
                SyncScheduler.ensureScheduled(application)
            } catch (e: Exception) {
                _message.value = UiMessage.ErrorText(e.message ?: "error")
            }
        }

        friends.flatMapLatest { repo.pendingRequestsFlow(it) }
            .onEach { pendingList -> handlePending(pendingList) }
            .launchIn(viewModelScope)
    }

    private suspend fun handlePending(pendingList: List<PendingRequestUi>) {
        val trustByFriend = friends.value.associate { it.uid to it.trust }
        val manual = mutableListOf<PendingRequestUi>()
        for (request in pendingList) {
            val trust = trustByFriend[request.fromUid] ?: TrustLevel.REQUIRES_APPROVAL
            if (trust == TrustLevel.AUTO_APPLY) {
                if (autoHandledIds.add(request.id)) {
                    autoApply(request)
                }
            } else {
                manual.add(request)
            }
        }
        _manualApprovals.value = manual
    }

    private suspend fun autoApply(request: PendingRequestUi) {
        try {
            val bytes = withContext(Dispatchers.Default) { Base64.decode(request.imageBase64, Base64.DEFAULT) }
            WallpaperApplier.apply(getApplication(), bytes)
            repo.markRequest(request.id, RequestStatus.APPLIED)
            NotificationHelper.notify(
                getApplication(),
                request.id.hashCode(),
                getApplication<Application>().getString(R.string.wallpaper_applied),
                getApplication<Application>().getString(R.string.wallpaper_applied_by, request.fromNickname)
            )
        } catch (e: Exception) {
            autoHandledIds.remove(request.id)
        }
    }

    fun addFriend(code: String, nickname: String) {
        if (code.isBlank()) return
        viewModelScope.launch {
            _busy.value = true
            val result = repo.addFriendByCode(code, nickname.trim())
            _busy.value = false
            _message.value = when (result) {
                is FirebaseRepo.AddFriendResult.Success ->
                    UiMessage.Info(getApplication<Application>().getString(R.string.friend_added))
                is FirebaseRepo.AddFriendResult.OwnCode ->
                    UiMessage.ErrorText(getApplication<Application>().getString(R.string.error_own_code))
                is FirebaseRepo.AddFriendResult.NotFound ->
                    UiMessage.ErrorText(getApplication<Application>().getString(R.string.error_code_not_found))
                is FirebaseRepo.AddFriendResult.AlreadyFriends ->
                    UiMessage.ErrorText(getApplication<Application>().getString(R.string.error_already_friends))
                is FirebaseRepo.AddFriendResult.Error ->
                    UiMessage.ErrorText(getApplication<Application>().getString(R.string.error_generic))
            }
        }
    }

    fun setTrust(friendUid: String, trust: TrustLevel) {
        viewModelScope.launch { repo.setTrust(friendUid, trust) }
    }

    fun removeFriend(friendUid: String) {
        viewModelScope.launch { repo.removeFriend(friendUid) }
    }

    fun sendWallpaper(toUid: String, imageUri: Uri) {
        viewModelScope.launch {
            _busy.value = true
            try {
                val rawBytes = withContext(Dispatchers.IO) {
                    getApplication<Application>().contentResolver.openInputStream(imageUri)?.use { it.readBytes() }
                        ?: throw IllegalStateException("can't read image")
                }
                val compressed = ImageCompressor.compress(rawBytes)
                repo.sendWallpaper(toUid, compressed)
                val name = friends.value.find { it.uid == toUid }?.displayName ?: ""
                _message.value = UiMessage.Info(
                    getApplication<Application>().getString(R.string.sent_title, name)
                )
            } catch (e: Exception) {
                _message.value = UiMessage.ErrorText(getApplication<Application>().getString(R.string.error_generic))
            }
            _busy.value = false
        }
    }

    fun respond(request: PendingRequestUi, accept: Boolean) {
        viewModelScope.launch {
            _busy.value = true
            try {
                if (accept) {
                    val bytes = withContext(Dispatchers.Default) { Base64.decode(request.imageBase64, Base64.DEFAULT) }
                    WallpaperApplier.apply(getApplication(), bytes)
                    repo.markRequest(request.id, RequestStatus.APPLIED)
                    _message.value = UiMessage.Info(getApplication<Application>().getString(R.string.wallpaper_applied))
                } else {
                    repo.markRequest(request.id, RequestStatus.REJECTED)
                    _message.value = UiMessage.Info(getApplication<Application>().getString(R.string.wallpaper_rejected))
                }
            } catch (e: Exception) {
                _message.value = UiMessage.ErrorText(getApplication<Application>().getString(R.string.error_generic))
            }
            _busy.value = false
        }
    }

    fun consumeMessage() {
        _message.value = null
    }
}
