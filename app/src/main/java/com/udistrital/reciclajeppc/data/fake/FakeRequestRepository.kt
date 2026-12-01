package com.udistrital.reciclajeppc.data.fake

import com.udistrital.reciclajeppc.domain.model.*
import com.udistrital.reciclajeppc.domain.repository.RequestRepository
import kotlinx.coroutines.flow.*

class FakeRequestRepository : RequestRepository {
    private val requests = MutableStateFlow(FakeData.requests)
    override fun observeRequests() = requests.asStateFlow()
    override fun observeRequest(id: String) = requests.map { list -> list.find { it.id == id } }

    override suspend fun createRequest(request: RecycleRequest) {
        requests.update { listOf(request) + it }
    }

    override suspend fun editRequest(request: RecycleRequest) {
        requests.update { list -> list.map {
            if (it.id != request.id) it else {
                check(it.status == RequestStatus.AVAILABLE && it.generatorId == request.generatorId)
                request
            }
        } }
    }

    override suspend fun changeStatus(id: String, actor: String, target: RequestStatus, reason: String) {
        requests.update { list -> list.map { if (it.id == id) it.transition(actor, target, reason) else it } }
    }
}
