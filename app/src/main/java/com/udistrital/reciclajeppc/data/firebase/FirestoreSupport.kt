package com.udistrital.reciclajeppc.data.firebase

import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.Query
import com.udistrital.reciclajeppc.domain.repository.DuplicateDocumentException
import com.udistrital.reciclajeppc.domain.repository.MessageError
import com.udistrital.reciclajeppc.domain.repository.SocialError
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

val readFailures = kotlinx.coroutines.flow.MutableSharedFlow<Unit>(extraBufferCapacity = 1)

object Col {
    const val PUBLIC_USERS = "publicProfiles"
    const val USERS = "users"
    const val DOCUMENTS = "documents"
    const val REQUESTS = "requests"
    const val CONVERSATIONS = "conversations"
    const val CONNECTIONS = "connections"
    const val FAVORITES = "favorites"
    const val RECOMMENDATIONS = "recommendations"
    const val PHOTOS = "photos"
}


fun pairId(a: String, b: String): String = listOf(a, b).sorted().joinToString("_")

inline fun <reified T : Enum<T>> String?.toEnumOrNull(): T? =
    enumValues<T>().firstOrNull { it.name == this }

fun <T : Any> Query.observeList(map: (DocumentSnapshot) -> T?): Flow<List<T>> = callbackFlow {
    val registration = addSnapshotListener { snapshot, error ->
        if (error != null) { readFailures.tryEmit(Unit); trySend(emptyList()) }
        else trySend(snapshot?.documents?.mapNotNull(map) ?: emptyList())
    }
    awaitClose { registration.remove() }
}

fun <T : Any> DocumentReference.observeDoc(map: (DocumentSnapshot) -> T?): Flow<T?> = callbackFlow {
    val registration = addSnapshotListener { snapshot, error ->
        if (error != null) readFailures.tryEmit(Unit)
        trySend(if (error != null || snapshot == null) null else map(snapshot))
    }
    awaitClose { registration.remove() }
}


fun Throwable.rootDomainError(): Throwable {
    var t: Throwable? = this
    while (t != null) {
        if (t is SocialError || t is MessageError || t is DuplicateDocumentException) return t
        t = t.cause
    }
    return this
}

suspend fun <T> firestoreCall(block: suspend () -> T): Result<T> =
    try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e.rootDomainError())
    }