package com.udistrital.reciclajeppc.data.firebase

import com.google.firebase.auth.auth
import com.google.firebase.Firebase
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.firestore
import com.udistrital.reciclajeppc.core.util.isValidRecommendation
import com.udistrital.reciclajeppc.domain.model.Connection
import com.udistrital.reciclajeppc.domain.model.ConnectionStatus
import com.udistrital.reciclajeppc.domain.model.Favorite
import com.udistrital.reciclajeppc.domain.model.Recommendation
import com.udistrital.reciclajeppc.domain.repository.SocialError
import com.udistrital.reciclajeppc.domain.repository.SocialRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class FirebaseSocialRepository(
    private val db: FirebaseFirestore = Firebase.firestore
) : SocialRepository {

    private val connections = db.collection(Col.CONNECTIONS)
    private val favorites = db.collection(Col.FAVORITES)
    private val recommendations = db.collection(Col.RECOMMENDATIONS)


    override fun observeConnections(userId: String): Flow<List<Connection>> =
        connections.whereArrayContains("userIds", userId).let { query ->
            if (userId == com.google.firebase.Firebase.auth.currentUser?.uid) query
            else query.whereEqualTo("status", ConnectionStatus.ACCEPTED.name)
        }.observeList { it.toConnection() }

    override suspend fun sendRequest(requesterId: String, receiverId: String): Result<Unit> {
        if (requesterId == receiverId) return Result.failure(SocialError.SelfAction)
        val ref = connections.document(pairId(requesterId, receiverId))
        return firestoreCall {
            db.runTransaction { tx ->
                val existing = tx.get(ref).toConnection()
                // Si fue rechazada se reutiliza el mismo registro
                if (existing != null && existing.status != ConnectionStatus.REJECTED) {
                    throw SocialError.AlreadyExists
                }
                tx.set(
                    ref,
                    Connection(
                        id = ref.id,
                        requesterId = requesterId,
                        receiverId = receiverId,
                        status = ConnectionStatus.PENDING,
                        createdAt = System.currentTimeMillis()
                    ).toFirestore()
                )
            }.await()
            Unit
        }
    }

    override suspend fun respond(connectionId: String, accept: Boolean): Result<Unit> = firestoreCall {
        val ref = connections.document(connectionId)
        db.runTransaction { tx ->
            val target = tx.get(ref).toConnection()
            if (target == null || target.status != ConnectionStatus.PENDING) {
                throw SocialError.NotFound
            }
            val newStatus = if (accept) ConnectionStatus.ACCEPTED else ConnectionStatus.REJECTED
            tx.update(ref, mapOf("status" to newStatus.name, "respondedAt" to System.currentTimeMillis()))
        }.await()
        Unit
    }

    override suspend fun removeConnection(connectionId: String): Result<Unit> = firestoreCall {
        val ref = connections.document(connectionId)
        db.runTransaction { tx ->
            if (!tx.get(ref).exists()) throw SocialError.NotFound
            tx.delete(ref)
        }.await()
        Unit
    }


    override fun observeFavorites(userId: String): Flow<List<Favorite>> =
        favorites.whereEqualTo("userId", userId).observeList { it.toFavorite() }

    override suspend fun toggleFavorite(userId: String, targetId: String): Result<Unit> {
        if (userId == targetId) return Result.failure(SocialError.SelfAction)
        val ref = favorites.document("${userId}_$targetId")
        return firestoreCall {
            db.runTransaction { tx ->
                if (tx.get(ref).exists()) {
                    tx.delete(ref)
                } else {
                    tx.set(ref, Favorite(ref.id, userId, targetId, System.currentTimeMillis()).toFirestore())
                }
                Unit
            }.await()
            Unit
        }
    }

    override fun observeRecommendationsReceived(userId: String): Flow<List<Recommendation>> =
        recommendations.whereEqualTo("recipientId", userId)
            .observeList { it.toRecommendation() }
            .map { list -> list.sortedByDescending { it.createdAt } }

    override suspend fun recommend(
        authorId: String,
        recipientId: String,
        comment: String
    ): Result<Unit> {
        if (authorId == recipientId) return Result.failure(SocialError.SelfAction)
        return firestoreCall {
            val connection = connections.document(pairId(authorId, recipientId)).get().await().toConnection()
            if (connection?.status != ConnectionStatus.ACCEPTED) throw SocialError.NotConnected

            val text = comment.trim()
            if (!isValidRecommendation(text)) throw SocialError.InvalidComment

            val ref = recommendations.document("${authorId}_$recipientId")
            db.runTransaction { tx ->
                if (tx.get(ref).exists()) throw SocialError.AlreadyExists
                tx.set(
                    ref,
                    Recommendation(ref.id, authorId, recipientId, text, System.currentTimeMillis()).toFirestore()
                )
            }.await()
            Unit
        }
    }

    override suspend fun updateRecommendation(
        recommendationId: String,
        comment: String
    ): Result<Unit> = firestoreCall {
        val ref = recommendations.document(recommendationId)
        if (!ref.get().await().exists()) throw SocialError.NotFound
        val text = comment.trim()
        if (!isValidRecommendation(text)) throw SocialError.InvalidComment
        ref.update("comment", text).await()
        Unit
    }

    override suspend fun removeRecommendation(recommendationId: String): Result<Unit> = firestoreCall {
        val ref = recommendations.document(recommendationId)
        if (!ref.get().await().exists()) throw SocialError.NotFound
        ref.delete().await()
        Unit
    }
}