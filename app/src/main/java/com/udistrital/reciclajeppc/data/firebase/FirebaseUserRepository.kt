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
    private val context: android.content.Context,
    private val db: FirebaseFirestore = Firebase.firestore
) : UserRepository {

    private val users = db.collection(Col.USERS)

    private val publicProfiles = db.collection(Col.PUBLIC_USERS)

    override fun observeUsers(): Flow<List<User>> = publicProfiles.observeList { it.toUser() }

    override fun observeUser(id: String): Flow<User?> =
        publicProfiles.document(id).observeDoc { it.toUser() }

    override suspend fun updateProfile(
        userId: String,
        name: String,
        phone: String,
        neighborhood: String,
        bio: String,
        avatarUri: String?
    ): Result<User> = firestoreCall {
        val ref = users.document(userId)
        val existing = ref.get().await().toUser() ?: throw SocialError.NotFound
        val photo = if (existing.avatarUri == avatarUri) avatarUri else avatarUri?.let { PhotoContent.share(context, it) }
        val publicChanges = mapOf("name" to name, "neighborhood" to neighborhood, "bio" to bio, "avatarUri" to photo)
        db.runBatch { batch ->
            batch.update(ref, publicChanges + ("phone" to phone))
            batch.set(publicProfiles.document(userId), publicChanges, com.google.firebase.firestore.SetOptions.merge())
        }.await()
        ref.get().await().toUser() ?: throw SocialError.NotFound
    }
}