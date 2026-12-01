package com.udistrital.reciclajeppc.domain.repository

import com.udistrital.reciclajeppc.domain.model.RecycleRequest
import com.udistrital.reciclajeppc.domain.model.RequestStatus
import kotlinx.coroutines.flow.Flow

interface RequestRepository {
    fun observeRequests(): Flow<List<RecycleRequest>>
    fun observeRequest(id: String): Flow<RecycleRequest?>
    suspend fun createRequest(request: RecycleRequest)
    suspend fun editRequest(request: RecycleRequest)
    suspend fun changeStatus(id: String, actor: String, target: RequestStatus, reason: String = "")
}
