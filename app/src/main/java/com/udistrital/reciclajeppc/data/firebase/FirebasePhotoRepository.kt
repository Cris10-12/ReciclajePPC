package com.udistrital.reciclajeppc.data.firebase

import com.google.firebase.Firebase
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.firestore
import com.udistrital.reciclajeppc.core.util.newId
import com.udistrital.reciclajeppc.domain.model.Photo
import com.udistrital.reciclajeppc.domain.repository.PhotoRepository
import com.udistrital.reciclajeppc.domain.repository.SocialError
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class FirebasePhotoRepository(
    private val context: android.content.Context,
    db: FirebaseFirestore = Firebase.firestore
) : PhotoRepository {

    private val col = db.collection(Col.PHOTOS)

    override fun observePhotos(ownerId: String): Flow<List<Photo>> =
        col.whereEqualTo("ownerId", ownerId)
            .observeList { it.toPhoto() }
            .map { list -> list.sortedByDescending { it.createdAt } }

    override suspend fun addPhoto(ownerId: String, uri: String, caption: String): Result<Photo> =
        firestoreCall {
            val photo = Photo(
                id = newId("ph"),
                ownerId = ownerId,
                uri = PhotoContent.share(context, uri),
                caption = caption.trim(),
                createdAt = System.currentTimeMillis()
            )
            col.document(photo.id).set(photo.toFirestore()).await()
            photo
        }

    override suspend fun deletePhoto(photoId: String): Result<Unit> = firestoreCall {
        val ref = col.document(photoId)
        if (!ref.get().await().exists()) throw SocialError.NotFound
        ref.delete().await()
        Unit
    }
}