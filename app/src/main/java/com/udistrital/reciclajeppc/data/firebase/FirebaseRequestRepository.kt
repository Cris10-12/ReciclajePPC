package com.udistrital.reciclajeppc.data.firebase

import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.firestore
import com.udistrital.reciclajeppc.domain.model.*
import com.udistrital.reciclajeppc.domain.repository.RequestRepository
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.tasks.await

class FirebaseRequestRepository(private val db: FirebaseFirestore = Firebase.firestore) : RequestRepository {
    private val col = db.collection(Col.REQUESTS)

    override fun observeRequests(): Flow<List<RecycleRequest>> {
        val uid = Firebase.auth.currentUser?.uid ?: return flowOf(emptyList())
        fun query(field: String, value: String) =
            col.whereEqualTo(field, value).observeList { it.toRequest() }
        return combine(query("status", "AVAILABLE"), query("generatorId", uid), query("recyclerId", uid)) {
            available, mine, assigned ->
            (assigned + mine + available).distinctBy { it.id }.sortedByDescending { it.createdAt }
        }
    }

    override fun observeRequest(id: String) = col.document(id).observeDoc { it.toRequest() }

    override suspend fun createRequest(request: RecycleRequest) {
        col.document(request.id).set(request.toFirestore()).await()
    }

    override suspend fun editRequest(request: RecycleRequest) {
        val ref = col.document(request.id)
        db.runTransaction { tx ->
            val current = tx.get(ref).toRequest()
            check(current != null && current.generatorId == Firebase.auth.currentUser?.uid &&
                current.status == RequestStatus.AVAILABLE)
            tx.update(ref, request.toFirestore() - setOf("createdAt", "status", "generatorId", "recyclerId", "cancellationReason"))
        }.await()
    }

    override suspend fun changeStatus(id: String, actor: String, target: RequestStatus, reason: String) {
        val ref = col.document(id)
        db.runTransaction { tx ->
            val current = checkNotNull(tx.get(ref).toRequest())
            val updated = current.transition(actor, target, reason)
            val changes = mutableMapOf<String, Any>("status" to target.name)
            if (target == RequestStatus.ACCEPTED) changes["recyclerId"] = actor
            if (target == RequestStatus.CANCELLED) changes["cancellationReason"] = updated.cancellationReason
            tx.update(ref, changes)
        }.await()
    }
}
