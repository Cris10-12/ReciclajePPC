package com.udistrital.reciclajeppc.ui.screens.messages

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.udistrital.reciclajeppc.AppContainer
import com.udistrital.reciclajeppc.core.session.SessionManager
import com.udistrital.reciclajeppc.domain.model.ConnectionStatus
import com.udistrital.reciclajeppc.domain.model.Conversation
import com.udistrital.reciclajeppc.domain.model.RecycleRequest
import com.udistrital.reciclajeppc.domain.model.RequestStatus
import com.udistrital.reciclajeppc.domain.model.User
import com.udistrital.reciclajeppc.domain.repository.MessageRepository
import com.udistrital.reciclajeppc.domain.repository.RequestRepository
import com.udistrital.reciclajeppc.domain.repository.UserRepository
import com.udistrital.reciclajeppc.domain.repository.SocialRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ChatUiState(
    val isLoading: Boolean = true,
    val conversation: Conversation? = null,
    val request: RecycleRequest? = null,
    val contact: User? = null,
    val currentUserId: String? = null,
    val canWrite: Boolean = false,
    val sending: Boolean = false, val sendError: String? = null,
    val draft: String = ""
) {
    val canSend: Boolean get() = canWrite && !sending && draft.isNotBlank()
}

@OptIn(ExperimentalCoroutinesApi::class)
class ChatViewModel(
    private val conversationId: String,
    private val messageRepository: MessageRepository,
    private val sessionManager: SessionManager,
    requestRepository: RequestRepository,
    userRepository: UserRepository,
    socialRepository: SocialRepository
) : ViewModel() {

    private data class Composer(val text: String = "", val busy: Boolean = false, val error: String? = null)
    private val draft = MutableStateFlow(Composer())

    fun markRead() {
        val me = sessionManager.currentUser.value ?: return
        viewModelScope.launch { messageRepository.markAsRead(conversationId, me.id) }
    }

    private val chatAccess = sessionManager.currentUser.flatMapLatest { me ->
        if (me == null) flowOf(null to emptySet<String>())
        else socialRepository.observeConnections(me.id).map { links ->
            me.id to links.filter { it.status == ConnectionStatus.ACCEPTED }.map { it.id }.toSet()
        }
    }

    val uiState: StateFlow<ChatUiState> = combine(
        messageRepository.observeConversation(conversationId),
        requestRepository.observeRequests(),
        userRepository.observeUsers(),
        chatAccess,
        draft
    ) { conversation, requests, users, (myId, acceptedLinks), text ->
        val request = conversation?.let { c -> requests.firstOrNull { it.id == c.requestId } }
        val contact = if (conversation != null && myId != null) {
            conversation.otherUserId(myId)?.let { id -> users.firstOrNull { it.id == id } }
        } else null
        ChatUiState(
            isLoading = false,
            conversation = conversation,
            request = request,
            contact = contact,
            currentUserId = myId,
            canWrite = myId != null && conversation?.involves(myId) == true && when {
                conversation.connectionId != null -> conversation.connectionId in acceptedLinks
                else -> request != null && request.status != RequestStatus.CANCELLED
            },
            draft = text.text, sending = text.busy, sendError = text.error
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ChatUiState()
    )

    fun onDraftChange(value: String) {
        draft.value = draft.value.copy(text = value.take(2000), error = null)
    }

    fun send() {
        val me = sessionManager.currentUser.value ?: return
        val original = draft.value.text
        val text = original.trim()
        if (draft.value.busy || text.isEmpty() || !uiState.value.canWrite) return
        draft.value = draft.value.copy(busy = true, error = null)
        viewModelScope.launch {
            messageRepository.sendMessage(conversationId, me.id, text)
                .onSuccess { draft.value = Composer(if (draft.value.text == original) "" else draft.value.text) }
                .onFailure { draft.value = draft.value.copy(busy = false, error = com.udistrital.reciclajeppc.core.constants.AppTexts.SEND_FAILED) }
        }
    }

    companion object {
        fun factory(container: AppContainer, conversationId: String): ViewModelProvider.Factory =
            viewModelFactory {
                initializer {
                    ChatViewModel(
                        conversationId,
                        container.messageRepository,
                        container.sessionManager,
                        container.requestRepository,
                        container.userRepository,
                        container.socialRepository
                    )
                }
            }
    }
}