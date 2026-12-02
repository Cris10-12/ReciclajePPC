package com.udistrital.reciclajeppc.data.firebase

import com.google.firebase.Firebase
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.firestore
import com.udistrital.reciclajeppc.domain.model.ConnectionStatus
import com.udistrital.reciclajeppc.domain.model.Conversation
import com.udistrital.reciclajeppc.domain.model.RequestStatus
import com.udistrital.reciclajeppc.domain.repository.MessageError
import com.udistrital.reciclajeppc.domain.repository.MessageRepository
import com.udistrital.reciclajeppc.domain.repository.RequestRepository
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.Flow
import com.udistrital.reciclajeppc.domain.model.ChatMessage
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.tasks.await

class FirebaseMessageRepository(
    private val requestRepository: RequestRepository,
    private val db: FirebaseFirestore = Firebase.firestore
) : MessageRepository {

    private val col = db.collection(Col.CONVERSATIONS)

    private fun withMessages(header: Conversation): Flow<Conversation> {
        val messages = col.document(header.id).collection("messages").observeList { doc ->
            val sender = doc.getString("senderId") ?: return@observeList null
            val text = doc.getString("text") ?: return@observeList null
            val time = doc.getTimestamp("createdAt")?.toDate()?.time ?: doc.getLong("sentAt") ?: 0L
            ChatMessage(doc.id, sender, text, time)
        }
        return messages.map { stored ->
            header.copy(messages = (header.messages + stored).sortedWith(compareBy({ it.sentAt }, { it.id })))
        }
    }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    override fun observeConversations(userId: String): Flow<List<Conversation>> =
        col.whereArrayContains("participantIds", userId).observeList { it.toConversation() }
            .flatMapLatest { headers ->
                if (headers.isEmpty()) flowOf(emptyList())
                else combine(headers.map(::withMessages)) { it.toList() }
            }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    override fun observeConversation(id: String): Flow<Conversation?> =
        col.document(id).observeDoc { it.toConversation() }.flatMapLatest { header ->
            if (header == null) flowOf(null) else withMessages(header)
        }

    override suspend fun getOrCreateConversation(requestId: String, userId: String): Result<String> {
        val request = requestRepository.observeRequest(requestId).first()
            ?: return Result.failure(MessageError.NotFound)
        val recyclerId = request.recyclerId

        val isParticipant = userId == request.generatorId ||
                (recyclerId != null && userId == recyclerId)
        if (!isParticipant) return Result.failure(MessageError.NotParticipant)

        val ref = col.document("c-$requestId")
        if (recyclerId == null) return Result.failure(MessageError.NotAllowed)
        return firestoreCall {
            db.runTransaction { tx ->
                if (tx.get(ref).exists()) return@runTransaction ref.id
                if (!request.status.isAssigned && request.status != RequestStatus.COMPLETED) throw MessageError.NotAllowed
                tx.set(ref, mapOf(
                    "requestId" to requestId,
                    "participantIds" to listOf(request.generatorId, recyclerId),
                    "lastRead" to mapOf(request.generatorId to 0L, recyclerId to 0L),
                    "messages" to emptyList<Map<String, Any>>()
                ))
                ref.id
            }.await()
        }
    }

    override suspend fun getOrCreateConnectionChat(connectionId: String, userId: String): Result<String> =
        firestoreCall {
            val linkRef = db.collection(Col.CONNECTIONS).document(connectionId)
            val chatRef = col.document("direct-$connectionId")
            db.runTransaction { tx ->
                val link = tx.get(linkRef).toConnection() ?: throw MessageError.NotAllowed
                if (!link.involves(userId)) throw MessageError.NotParticipant
                if (link.status != ConnectionStatus.ACCEPTED) throw MessageError.NotAllowed
                if (!tx.get(chatRef).exists()) {
                    val ids = listOf(link.requesterId, link.receiverId)
                    tx.set(chatRef, mapOf(
                        "connectionId" to connectionId,
                        "participantIds" to ids,
                        "lastRead" to ids.associateWith { 0L },
                        "messages" to emptyList<Map<String, Any>>()
                    ))
                }
                chatRef.id
            }.await()
        }

    override suspend fun sendMessage(
        conversationId: String,
        senderId: String,
        text: String
    ): Result<Unit> {
        val body = text.trim()
        if (body.isEmpty()) return Result.failure(MessageError.EmptyMessage)
        return firestoreCall {
            val message = col.document(conversationId).collection("messages").document()
            message.set(mapOf("senderId" to senderId, "text" to body,
                "sentAt" to System.currentTimeMillis(), "createdAt" to FieldValue.serverTimestamp())).await()
            Unit
        }
    }

    override suspend fun markAsRead(conversationId: String, userId: String) {
        firestoreCall {
            val ref = col.document(conversationId)
            val seen = observeConversation(conversationId).first() ?: return@firestoreCall
            val time = seen.messages.lastOrNull()?.sentAt ?: return@firestoreCall
            db.runTransaction { tx ->
                val previous = tx.get(ref).toConversation()?.participants?.find { it.userId == userId }?.lastReadAt ?: 0L
                if (time > previous) tx.update(ref, "lastRead.$userId", time)
            }.await()
            Unit
        }
    }
}