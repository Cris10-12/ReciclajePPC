package com.udistrital.reciclajeppc.domain.model

data class RecycleRequest(
    val id: String,
    val generatorId: String,
    val material: MaterialType,
    val weightKg: Double,
    val address: String,
    val neighborhood: String,
    val availability: String,
    val notes: String,
    val status: RequestStatus,
    val recyclerId: String? = null,
    val extraMaterials: List<MaterialType> = emptyList(),
    val quantities: List<MaterialQuantity> = emptyList(),
    val coordinates: Coordinates? = null,
    val flexible: Boolean = false,
    val pickupDate: String = "",
    val fromTime: String = "",
    val untilTime: String = "",
    val cancellationReason: String = "",
    val createdAt: Long = System.currentTimeMillis()
) {
    /**Todos los materiales de la solicitud (el principal va primero)*/
    val materials: List<MaterialType>
        get() = (listOf(material) + extraMaterials).distinct()
}