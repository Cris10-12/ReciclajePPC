package com.udistrital.reciclajeppc.data.firebase

import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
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
        loadProfile(uid)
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
        val address = email.trim()
        val firebaseUser = try {
            requireNotNull(auth.createUserWithEmailAndPassword(address, password).await().user)
        } catch (collision: FirebaseAuthUserCollisionException) {
            // A previous signup can stop between creating the identity and writing its profile.
            val existing = requireNotNull(auth.signInWithEmailAndPassword(address, password).await().user)
            if (db.collection(Col.USERS).document(existing.uid).get(Source.SERVER).await().exists()) {
                auth.signOut()
                throw collision
            }
            existing
        }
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
                val reserved = try {
                    tx.get(documentRef)
                } catch (denied: FirebaseFirestoreException) {
                    if (denied.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) throw DuplicateDocumentException()
                    throw denied
                }
                if (tx.get(userRef).exists()) error("Profile already registered")
                if (reserved.exists()) {
                    if (reserved.getString("uid") != user.id) throw DuplicateDocumentException()
                } else tx.set(documentRef, mapOf("uid" to user.id))
                tx.set(userRef, user.toFirestore())
                tx.set(db.collection(Col.PUBLIC_USERS).document(user.id), user.publicFields())
            }.await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Retrying with the same credentials can finish the profile after a lost connection.
            auth.signOut()
            throw e
        }
        user
    }

    private suspend fun loadProfile(uid: String): User {
        val user = db.collection(Col.USERS).document(uid).get().await().toUser()
            ?: error("Missing account profile")
        val publicRef = db.collection(Col.PUBLIC_USERS).document(uid)
        if (!publicRef.get().await().exists()) publicRef.set(user.publicFields()).await()
        return user
    }

    override suspend fun resetPassword(email: String): Result<Unit> = firestoreCall {
        auth.sendPasswordResetEmail(email.trim()).await()
        Unit
    }

    override suspend fun restore(): Result<User?> = firestoreCall {
        auth.currentUser?.uid?.let { loadProfile(it) }
    }

    override suspend fun logout() {
        auth.signOut()
    }
}