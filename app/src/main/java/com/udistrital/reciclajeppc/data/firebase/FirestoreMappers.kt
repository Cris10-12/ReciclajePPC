package com.udistrital.reciclajeppc.data.firebase

import com.google.firebase.firestore.DocumentSnapshot
import com.udistrital.reciclajeppc.domain.model.*

fun User.toFirestore(): Map<String, Any?> = mapOf(
    "name" to name, "email" to email,
    "documentType" to documentType.name, "documentNumber" to documentNumber,
    "phone" to phone, "neighborhood" to neighborhood, "bio" to bio,
    "avatarUri" to avatarUri, "roles" to roles.map { it.name }
)

fun User.publicFields(): Map<String, Any?> = mapOf(
    "name" to name, "neighborhood" to neighborhood, "bio" to bio, "avatarUri" to avatarUri,
    "roles" to roles.map { it.name }
)

fun DocumentSnapshot.toUser(): User? {
    if (!exists()) return null
    val roles = (get("roles") as? List<*>)
        ?.mapNotNull { (it as? String).toEnumOrNull<UserRole>() }
        ?: UserRole.entries
    return User(
        id = id,
        name = getString("name") ?: "",
        email = getString("email") ?: "",
        documentType = getString("documentType").toEnumOrNull<DocumentType>() ?: DocumentType.OTHER,
        documentNumber = getString("documentNumber") ?: "",
        phone = getString("phone") ?: "",
        neighborhood = getString("neighborhood") ?: "",
        bio = getString("bio") ?: "",
        avatarUri = getString("avatarUri"),
        roles = roles
    )
}

fun RecycleRequest.toFirestore(): Map<String, Any?> = mapOf(
    "generatorId" to generatorId, "material" to material.name, "weightKg" to weightKg,
    "address" to address, "neighborhood" to neighborhood, "availability" to availability,
    "notes" to notes, "status" to status.name, "recyclerId" to recyclerId,
    "extraMaterials" to extraMaterials.map { it.name },
    "createdAt" to createdAt, "cancellationReason" to cancellationReason,
    "latitude" to coordinates?.latitude, "longitude" to coordinates?.longitude,
    "flexible" to flexible, "pickupDate" to pickupDate, "fromTime" to fromTime, "untilTime" to untilTime,
    "quantities" to quantities.map { mapOf("type" to it.type.name, "mode" to it.mode.name,
        "minimum" to it.minimum, "maximum" to it.maximum) }
)

fun DocumentSnapshot.toRequest(): RecycleRequest? {
    if (!exists()) return null
    val lat = getDouble("latitude")
    val lon = getDouble("longitude")
    return RecycleRequest(
        coordinates = if (lat != null && lon != null) runCatching { Coordinates(lat, lon) }.getOrNull() else null,
        quantities = (get("quantities") as? List<*>).orEmpty().mapNotNull { row ->
            val q = row as? Map<*, *> ?: return@mapNotNull null
            val type = (q["type"] as? String).toEnumOrNull<MaterialType>() ?: return@mapNotNull null
            val mode = (q["mode"] as? String).toEnumOrNull<QuantityMode>() ?: return@mapNotNull null
            val min = (q["minimum"] as? Number)?.toDouble() ?: return@mapNotNull null
            val max = (q["maximum"] as? Number)?.toDouble() ?: min
            runCatching { MaterialQuantity(type, mode, min, max) }.getOrNull()
        },
        createdAt = getLong("createdAt") ?: 0L, cancellationReason = getString("cancellationReason").orEmpty(),
        flexible = getBoolean("flexible") == true, pickupDate = getString("pickupDate").orEmpty(),
        fromTime = getString("fromTime").orEmpty(), untilTime = getString("untilTime").orEmpty(),
        id = id,
        generatorId = getString("generatorId") ?: return null,
        material = getString("material").toEnumOrNull<MaterialType>() ?: return null,
        weightKg = getDouble("weightKg") ?: 0.0,
        address = getString("address") ?: "",
        neighborhood = getString("neighborhood") ?: "",
        availability = getString("availability") ?: "",
        notes = getString("notes") ?: "",
        status = getString("status").toEnumOrNull<RequestStatus>() ?: return null,
        recyclerId = getString("recyclerId"),
        extraMaterials = (get("extraMaterials") as? List<*>)
            ?.mapNotNull { (it as? String).toEnumOrNull<MaterialType>() } ?: emptyList()
    )
}

@Suppress("UNCHECKED_CAST")
fun DocumentSnapshot.toConversation(): Conversation? {
    if (!exists()) return null
    val ids = (get("participantIds") as? List<String>) ?: return null
    val lastRead = (get("lastRead") as? Map<String, Any?>) ?: emptyMap()
    val raw = (get("messages") as? List<Map<String, Any?>>) ?: emptyList()
    val messages = raw.mapNotNull { m ->
        val messageId = m["id"] as? String ?: return@mapNotNull null
        val sender = m["senderId"] as? String ?: return@mapNotNull null
        ChatMessage(
            id = messageId,
            senderId = sender,
            text = m["text"] as? String ?: "",
            sentAt = (m["sentAt"] as? Number)?.toLong() ?: 0L
        )
    }.sortedBy { it.sentAt }
    return Conversation(
        id = id,
        requestId = getString("requestId"),
        connectionId = getString("connectionId"),
        participants = ids.map { Participant(it, (lastRead[it] as? Number)?.toLong() ?: 0L) },
        messages = messages
    )
}


fun Connection.toFirestore(): Map<String, Any?> = mapOf(
    "requesterId" to requesterId, "receiverId" to receiverId,
    "userIds" to listOf(requesterId, receiverId),
    "status" to status.name, "createdAt" to createdAt, "respondedAt" to respondedAt
)

fun DocumentSnapshot.toConnection(): Connection? {
    if (!exists()) return null
    return Connection(
        id = id,
        requesterId = getString("requesterId") ?: return null,
        receiverId = getString("receiverId") ?: return null,
        status = getString("status").toEnumOrNull<ConnectionStatus>() ?: ConnectionStatus.PENDING,
        createdAt = getLong("createdAt") ?: 0L,
        respondedAt = getLong("respondedAt")
    )
}

fun Favorite.toFirestore(): Map<String, Any?> = mapOf(
    "userId" to userId, "favoriteUserId" to favoriteUserId, "createdAt" to createdAt
)

fun DocumentSnapshot.toFavorite(): Favorite? {
    if (!exists()) return null
    return Favorite(
        id = id,
        userId = getString("userId") ?: return null,
        favoriteUserId = getString("favoriteUserId") ?: return null,
        createdAt = getLong("createdAt") ?: 0L
    )
}

fun Recommendation.toFirestore(): Map<String, Any?> = mapOf(
    "authorId" to authorId, "recipientId" to recipientId,
    "comment" to comment, "createdAt" to createdAt
)

fun DocumentSnapshot.toRecommendation(): Recommendation? {
    if (!exists()) return null
    return Recommendation(
        id = id,
        authorId = getString("authorId") ?: return null,
        recipientId = getString("recipientId") ?: return null,
        comment = getString("comment") ?: "",
        createdAt = getLong("createdAt") ?: 0L
    )
}


fun Photo.toFirestore(): Map<String, Any?> = mapOf(
    "ownerId" to ownerId, "uri" to uri, "caption" to caption, "createdAt" to createdAt
)

fun DocumentSnapshot.toPhoto(): Photo? {
    if (!exists()) return null
    return Photo(
        id = id,
        ownerId = getString("ownerId") ?: return null,
        uri = getString("uri") ?: "",
        caption = getString("caption") ?: "",
        createdAt = getLong("createdAt") ?: 0L
    )
}