package com.udistrital.reciclajeppc.data.firebase

import com.google.firebase.Firebase
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.firestore
import com.udistrital.reciclajeppc.domain.model.User
import com.udistrital.reciclajeppc.domain.repository.SocialError
import com.udistrital.reciclajeppc.domain.repository.UserRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.tasks.await

class FirebaseUserRepository(
    db: FirebaseFirestore = Firebase.firestore
) : UserRepository {

    private val users = db.collection(Col.USERS)

    override fun observeUsers(): Flow<List<User>> = users.observeList { it.toUser() }

    override fun observeUser(id: String): Flow<User?> =
        users.document(id).observeDoc { it.toUser() }

    override suspend fun updateProfile(
        userId: String,
        name: String,
        phone: String,
        neighborhood: String,
        bio: String,
        avatarUri: String?
    ): Result<User> = firestoreCall {
        val ref = users.document(userId)
        ref.update(
            mapOf(
                "name" to name, "phone" to phone, "neighborhood" to neighborhood,
                "bio" to bio, "avatarUri" to avatarUri
            )
        ).await()
        ref.get().await().toUser() ?: throw SocialError.NotFound
    }
}