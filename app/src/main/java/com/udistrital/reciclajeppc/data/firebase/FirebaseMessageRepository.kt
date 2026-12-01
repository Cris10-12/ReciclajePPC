package com.udistrital.reciclajeppc.data.firebase

import com.google.firebase.Firebase
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.firestore
import com.udistrital.reciclajeppc.core.util.newId
import com.udistrital.reciclajeppc.domain.model.Conversation
import com.udistrital.reciclajeppc.domain.model.RequestStatus
import com.udistrital.reciclajeppc.domain.repository.MessageError
import com.udistrital.reciclajeppc.domain.repository.MessageRepository
import com.udistrital.reciclajeppc.domain.repository.RequestRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.tasks.await

class FirebaseMessageRepository(
    private val requestRepository: RequestRepository,
    db: FirebaseFirestore = Firebase.firestore
) : MessageRepository {

    private val col = db.collection(Col.CONVERSATIONS)

    override fun observeConversations(userId: String): Flow<List<Conversation>> =
        col.whereArrayContains("participantIds", userId).observeList { it.toConversation() }

    override fun observeConversation(id: String): Flow<Conversation?> =
        col.document(id).observeDoc { it.toConversation() }

    override suspend fun getOrCreateConversation(requestId: String, userId: String): Result<String> {
        val request = requestRepository.observeRequest(requestId).first()
            ?: return Result.failure(MessageError.NotFound)
        val recyclerId = request.recyclerId

        val isParticipant = userId == request.generatorId ||
                (recyclerId != null && userId == recyclerId)
        if (!isParticipant) return Result.failure(MessageError.NotParticipant)

        val ref = col.document("c-$requestId")
        val exists = try {
            ref.get().await().exists()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        if (exists) return Result.success(ref.id)

        val canStart = request.status == RequestStatus.ACCEPTED ||
                request.status == RequestStatus.COMPLETED
        if (recyclerId == null || !canStart) return Result.failure(MessageError.NotAllowed)

        val now = System.currentTimeMillis()
        return firestoreCall {
            ref.set(
                mapOf(
                    "requestId" to requestId,
                    "participantIds" to listOf(request.generatorId, recyclerId),
                    "lastRead" to mapOf(request.generatorId to now, recyclerId to now),
                    "messages" to emptyList<Map<String, Any>>()
                )
            ).await()
            ref.id
        }
    }

    override suspend fun sendMessage(
        conversationId: String,
        senderId: String,
        text: String
    ): Result<Unit> {
        val ref = col.document(conversationId)
        val conversation = try {
            ref.get().await().toConversation()
        } catch (e: Exception) {
            null
        } ?: return Result.failure(MessageError.NotFound)
        if (!conversation.involves(senderId)) return Result.failure(MessageError.NotParticipant)

        val request = requestRepository.observeRequest(conversation.requestId).first()
        if (request == null || request.status == RequestStatus.CANCELLED) {
            return Result.failure(MessageError.NotAllowed)
        }

        val body = text.trim()
        if (body.isEmpty()) return Result.failure(MessageError.EmptyMessage)

        val now = System.currentTimeMillis()
        val message = mapOf(
            "id" to newId("m"), "senderId" to senderId, "text" to body, "sentAt" to now
        )
        return firestoreCall {
            ref.update(
                mapOf(
                    "messages" to FieldValue.arrayUnion(message),
                    "lastRead.$senderId" to now
                )
            ).await()
            Unit
        }
    }

    override suspend fun markAsRead(conversationId: String, userId: String) {
        firestoreCall {
            val ref = col.document(conversationId)
            val conversation = ref.get().await().toConversation()
            if (conversation != null && conversation.unreadFor(userId) > 0) {
                ref.update("lastRead.$userId", System.currentTimeMillis()).await()
            }
            Unit
        }
    }
}