package com.udistrital.reciclajeppc.data.firebase

import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.firestore
import com.udistrital.reciclajeppc.domain.model.DocumentType
import com.udistrital.reciclajeppc.domain.model.User
import com.udistrital.reciclajeppc.domain.repository.AuthRepository
import com.udistrital.reciclajeppc.domain.repository.DuplicateDocumentException
import kotlinx.coroutines.tasks.await

class FirebaseAuthRepository(
    private val auth: FirebaseAuth = Firebase.auth,
    private val db: FirebaseFirestore = Firebase.firestore
) : AuthRepository {

    override suspend fun login(email: String, password: String): Result<User> = firestoreCall {
        val uid = auth.signInWithEmailAndPassword(email.trim(), password).await().user!!.uid
        db.collection(Col.USERS).document(uid).get().await().toUser()
            ?: throw IllegalStateException("El perfil del usuario no existe")
    }

    override suspend fun register(
        name: String,
        email: String,
        documentType: DocumentType,
        documentNumber: String,
        phone: String,
        neighborhood: String,
        password: String
    ): Result<User> = firestoreCall {
        val firebaseUser = auth.createUserWithEmailAndPassword(email.trim(), password).await().user!!
        val user = User(
            id = firebaseUser.uid,
            name = name.trim(),
            email = email.trim(),
            documentType = documentType,
            documentNumber = documentNumber,
            phone = phone,
            neighborhood = neighborhood
        )
        val documentRef = db.collection(Col.DOCUMENTS).document("${documentType.name}_$documentNumber")
        val userRef = db.collection(Col.USERS).document(user.id)
        try {
            db.runTransaction { tx ->
                if (tx.get(documentRef).exists()) throw DuplicateDocumentException()
                tx.set(documentRef, mapOf("uid" to user.id))
                tx.set(userRef, user.toFirestore())
            }.await()
        } catch (e: Exception) {

            runCatching { firebaseUser.delete().await() }
            throw e
        }
        user
    }

    override suspend fun logout() {
        auth.signOut()
    }
}