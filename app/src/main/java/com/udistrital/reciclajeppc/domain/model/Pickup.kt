package com.udistrital.reciclajeppc.domain.model

import kotlin.math.*

data class Coordinates(val latitude: Double, val longitude: Double) {
    init {
        require(latitude in -90.0..90.0 && longitude in -180.0..180.0)
    }

    fun distanceKm(other: Coordinates): Double {
        val lat = Math.toRadians(other.latitude - latitude)
        val lon = Math.toRadians(other.longitude - longitude)
        val a = sin(lat / 2).pow(2) + cos(Math.toRadians(latitude)) *
            cos(Math.toRadians(other.latitude)) * sin(lon / 2).pow(2)
        return 12_742 * asin(sqrt(a.coerceIn(0.0, 1.0)))
    }
}

enum class QuantityMode { EXACT, APPROXIMATE, RANGE }

data class MaterialQuantity(
    val type: MaterialType,
    val mode: QuantityMode,
    val minimum: Double,
    val maximum: Double = minimum
) {
    init {
        require(minimum in 0.1..1000.0 && maximum in minimum..1000.0)
        require(if (mode == QuantityMode.RANGE) maximum > minimum else maximum == minimum)
    }

    val estimatedKg: Double get() = (minimum + maximum) / 2
}

fun RecycleRequest.transition(actor: String, target: RequestStatus, reason: String = ""): RecycleRequest {
    val owner = actor == generatorId
    val assigned = actor == recyclerId
    val allowed = actor.isNotBlank() && when (target) {
        RequestStatus.ACCEPTED -> status == RequestStatus.AVAILABLE && !owner && recyclerId == null
        RequestStatus.ON_THE_WAY -> status == RequestStatus.ACCEPTED && assigned
        RequestStatus.COMPLETED -> status == RequestStatus.ON_THE_WAY && assigned
        RequestStatus.CANCELLED -> (owner || assigned) && status.isOpen && reason.trim().length in 1..500
        RequestStatus.AVAILABLE -> false
    }
    check(allowed) { "Request changed or action unavailable" }
    return copy(status = target, recyclerId = if (target == RequestStatus.ACCEPTED) actor else recyclerId,
        cancellationReason = if (target == RequestStatus.CANCELLED) reason.trim() else cancellationReason)
}
