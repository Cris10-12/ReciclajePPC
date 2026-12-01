package com.udistrital.reciclajeppc.data.firebase

import com.google.firebase.Firebase
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.firestore
import com.udistrital.reciclajeppc.domain.model.RecycleRequest
import com.udistrital.reciclajeppc.domain.model.RequestStatus
import com.udistrital.reciclajeppc.domain.repository.RequestRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.tasks.await

class FirebaseRequestRepository(
    private val db: FirebaseFirestore = Firebase.firestore
) : RequestRepository {

    private val col = db.collection(Col.REQUESTS)

    override fun observeRequests(): Flow<List<RecycleRequest>> =
        col.orderBy("createdAt", Query.Direction.DESCENDING).observeList { it.toRequest() }

    override fun observeRequest(id: String): Flow<RecycleRequest?> =
        col.document(id).observeDoc { it.toRequest() }

    override suspend fun createRequest(request: RecycleRequest) {
        col.document(request.id).set(request.toFirestore()).await()
    }

    override suspend fun acceptRequest(id: String, recyclerId: String) =
        transition(id, setOf(RequestStatus.AVAILABLE), RequestStatus.ACCEPTED, mapOf("recyclerId" to recyclerId))

    override suspend fun completeRequest(id: String) =
        transition(id, setOf(RequestStatus.ACCEPTED), RequestStatus.COMPLETED)

    override suspend fun cancelRequest(id: String) =
        transition(id, setOf(RequestStatus.AVAILABLE, RequestStatus.ACCEPTED), RequestStatus.CANCELLED)


    private suspend fun transition(
        id: String,
        from: Set<RequestStatus>,
        to: RequestStatus,
        extra: Map<String, Any?> = emptyMap()
    ) {
        val ref = col.document(id)
        db.runTransaction { tx ->
            val current = tx.get(ref).getString("status")
            if (from.any { it.name == current }) {
                tx.update(ref, mapOf<String, Any?>("status" to to.name) + extra)
            }
            Unit
        }.await()
    }
}