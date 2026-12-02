package com.udistrital.reciclajeppc.ui.screens.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.udistrital.reciclajeppc.AppContainer
import com.udistrital.reciclajeppc.core.constants.AppTexts
import com.udistrital.reciclajeppc.core.session.SessionManager
import com.udistrital.reciclajeppc.core.util.chatErrorText
import com.udistrital.reciclajeppc.domain.model.Connection
import com.udistrital.reciclajeppc.domain.model.ConnectionStatus
import com.udistrital.reciclajeppc.domain.model.Conversation
import com.udistrital.reciclajeppc.domain.model.Favorite
import com.udistrital.reciclajeppc.domain.model.Photo
import com.udistrital.reciclajeppc.domain.model.Recommendation
import com.udistrital.reciclajeppc.core.util.toSocialMessage
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import com.udistrital.reciclajeppc.domain.model.RecycleRequest
import com.udistrital.reciclajeppc.domain.model.RequestStatus
import com.udistrital.reciclajeppc.domain.model.User
import com.udistrital.reciclajeppc.domain.repository.MessageRepository
import com.udistrital.reciclajeppc.domain.repository.PhotoRepository
import com.udistrital.reciclajeppc.domain.repository.RequestRepository
import com.udistrital.reciclajeppc.domain.repository.SocialRepository
import com.udistrital.reciclajeppc.domain.repository.UserRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class ConnectionRelation { NONE, REQUEST_SENT, REQUEST_RECEIVED, CONNECTED }

data class RecommendationItem(
    val id: String,
    val authorId: String,
    val authorName: String,
    val authorAvatarUri: String?,
    val comment: String,
    val createdAt: Long,
    val isMine: Boolean
)

data class PublicProfileUiState(
    val isLoading: Boolean = true,
    val user: User? = null,
    val connectionCount: Int = 0,
    val recommendations: List<RecommendationItem> = emptyList(),
    val photoCount: Int = 0,
    val previewPhotos: List<Photo> = emptyList(),
    val relation: ConnectionRelation = ConnectionRelation.NONE,
    val connectionId: String? = null,
    val isFavorite: Boolean = false,
    val hasRecommendedByMe: Boolean = false,
    val canMessage: Boolean = false,
    val existingConversationId: String? = null,
    val chatRequestId: String? = null,
    val chatError: String? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class PublicProfileViewModel(
    private val userId: String,
    private val sessionManager: SessionManager,
    private val socialRepository: SocialRepository,
    private val messageRepository: MessageRepository,
    requestRepository: RequestRepository,
    userRepository: UserRepository,
    photoRepository: PhotoRepository
) : ViewModel() {

    private data class ProfileData(
        val user: User?,
        val users: List<User>,
        val connections: List<Connection>,
        val recommendations: List<Recommendation>,
        val photos: List<Photo>
    )

    private data class ChatContext(
        val requests: List<RecycleRequest>,
        val conversations: List<Conversation>
    )

    private val chatError = MutableStateFlow<String?>(null)
    private var openingChat = false

    private val profileData: Flow<ProfileData> = combine(
        userRepository.observeUser(userId),
        userRepository.observeUsers(),
        socialRepository.observeConnections(userId),
        socialRepository.observeRecommendationsReceived(userId),
        photoRepository.observePhotos(userId)
    ) { user, users, connections, recommendations, photos ->
        ProfileData(user, users, connections, recommendations, photos)
    }

    private data class MyData(
        val favorites: List<Favorite>,
        val connections: List<Connection>
    )

    private val myData: Flow<MyData> =
        sessionManager.currentUser.flatMapLatest { me ->
            if (me == null) flowOf(MyData(emptyList(), emptyList()))
            else combine(
                socialRepository.observeFavorites(me.id),
                socialRepository.observeConnections(me.id)
            ) { favorites, connections -> MyData(favorites, connections) }
        }

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val events: SharedFlow<String> = _events.asSharedFlow()

    private val chatContext: Flow<ChatContext> =
        sessionManager.currentUser.flatMapLatest { me ->
            if (me == null) {
                flowOf(ChatContext(emptyList(), emptyList()))
            } else {
                combine(
                    requestRepository.observeRequests(),
                    messageRepository.observeConversations(me.id)
                ) { requests, conversations -> ChatContext(requests, conversations) }
            }
        }

    val uiState: StateFlow<PublicProfileUiState> = combine(
        profileData,
        sessionManager.currentUser,
        myData,
        chatContext,
        chatError
    ) { data, me, mine, chat, chatErr ->
        val myId = me?.id
        val link = mine.connections.firstOrNull { it.otherUserId(myId.orEmpty()) == userId }
        val relation = when {
            link == null -> ConnectionRelation.NONE
            link.status == ConnectionStatus.ACCEPTED -> ConnectionRelation.CONNECTED
            link.status == ConnectionStatus.PENDING && link.requesterId == myId ->
                ConnectionRelation.REQUEST_SENT
            link.status == ConnectionStatus.PENDING -> ConnectionRelation.REQUEST_RECEIVED
            else -> ConnectionRelation.NONE // rechazada: se puede volver a enviar
        }

        // El perfil abre el chat directo de una conexión o el chat de una recolección compartida.
        val existingConversationId = if (myId == null) null else {
            chat.conversations
                .filter { it.requestId != null && it.otherUserId(myId) == userId }
                .maxByOrNull { it.lastMessage?.sentAt ?: 0L }
                ?.id
        }
        val sharedRequests = if (myId == null) emptyList() else {
            chat.requests.filter {
                (it.generatorId == myId && it.recyclerId == userId) ||
                        (it.generatorId == userId && it.recyclerId == myId)
            }
        }
        val chatRequestId =
            sharedRequests.firstOrNull { it.status.isAssigned }?.id
                ?: sharedRequests.firstOrNull { it.status == RequestStatus.COMPLETED }?.id

        PublicProfileUiState(
            isLoading = false,
            user = data.user,
            connectionCount = data.connections.count { it.status == ConnectionStatus.ACCEPTED },
            recommendations = data.recommendations.map { r ->
                val author = data.users.firstOrNull { it.id == r.authorId }
                RecommendationItem(
                    id = r.id,
                    authorId = r.authorId,
                    authorName = author?.name ?: AppTexts.UNKNOWN_USER,
                    authorAvatarUri = author?.avatarUri,
                    comment = r.comment,
                    createdAt = r.createdAt,
                    isMine = r.authorId == myId
                )
            },
            photoCount = data.photos.size,
            previewPhotos = data.photos.take(PREVIEW_PHOTOS),
            relation = relation,
            connectionId = link?.id,
            isFavorite = mine.favorites.any { it.favoriteUserId == userId },
            hasRecommendedByMe = data.recommendations.any { it.authorId == myId },
            canMessage = relation == ConnectionRelation.CONNECTED || existingConversationId != null || chatRequestId != null,
            existingConversationId = existingConversationId,
            chatRequestId = chatRequestId,
            chatError = chatErr
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = PublicProfileUiState()
    )

    fun toggleFavorite() {
        val me = sessionManager.currentUser.value ?: return
        viewModelScope.launch { socialRepository.toggleFavorite(me.id, userId) }
    }

    fun sendRequest() {
        val me = sessionManager.currentUser.value ?: return
        viewModelScope.launch {
            socialRepository.sendRequest(me.id, userId)
                .onSuccess { _events.emit(AppTexts.CONNECT_SENT_INFO) }
                .onFailure { _events.emit(it.toSocialMessage()) }
        }
    }

    fun acceptRequest() = respond(accept = true)

    fun rejectRequest() = respond(accept = false)

    private fun respond(accept: Boolean) {
        val id = uiState.value.connectionId ?: return
        viewModelScope.launch { socialRepository.respond(id, accept) }
    }

    /**cancela la solicitud enviada o elimina la conexión aceptada*/
    fun removeConnection() {
        val id = uiState.value.connectionId ?: return
        viewModelScope.launch { socialRepository.removeConnection(id) }
    }

    fun openChat(onOpen: (String) -> Unit) {
        val me = sessionManager.currentUser.value ?: return
        if (openingChat) return
        chatError.value = null

        val state = uiState.value
        val existing = state.existingConversationId
        val connectionId = state.connectionId.takeIf { state.relation == ConnectionRelation.CONNECTED }
        if (connectionId == null && existing != null) {
            onOpen(existing)
            return
        }
        val requestId = state.chatRequestId

        openingChat = true
        viewModelScope.launch {
            try {
                val result = when {
                    connectionId != null -> messageRepository.getOrCreateConnectionChat(connectionId, me.id)
                    requestId != null -> messageRepository.getOrCreateConversation(requestId, me.id)
                    else -> return@launch
                }
                result.onSuccess { onOpen(it) }
                    .onFailure { chatError.value = it.chatErrorText() }
            } finally {
                openingChat = false
            }
        }
    }

    companion object {
        const val PREVIEW_PHOTOS = 6

        fun factory(container: AppContainer, userId: String): ViewModelProvider.Factory =
            viewModelFactory {
                initializer {
                    PublicProfileViewModel(
                        userId,
                        container.sessionManager,
                        container.socialRepository,
                        container.messageRepository,
                        container.requestRepository,
                        container.userRepository,
                        container.photoRepository
                    )
                }
            }
    }
}