package com.udistrital.reciclajeppc

import android.app.Application
import com.udistrital.reciclajeppc.core.session.SessionManager
import com.udistrital.reciclajeppc.data.firebase.FirebaseAuthRepository
import com.udistrital.reciclajeppc.data.firebase.FirebaseMessageRepository
import com.udistrital.reciclajeppc.data.firebase.FirebasePhotoRepository
import com.udistrital.reciclajeppc.data.firebase.FirebaseRequestRepository
import com.udistrital.reciclajeppc.data.firebase.FirebaseSocialRepository
import com.udistrital.reciclajeppc.data.firebase.FirebaseUserRepository
import com.udistrital.reciclajeppc.domain.repository.AuthRepository
import com.udistrital.reciclajeppc.domain.repository.MessageRepository
import com.udistrital.reciclajeppc.domain.repository.PhotoRepository
import com.udistrital.reciclajeppc.domain.repository.RequestRepository
import com.udistrital.reciclajeppc.domain.repository.SocialRepository
import com.udistrital.reciclajeppc.domain.repository.UserRepository

class AppContainer(private val context: android.content.Context) {
    val userRepository: UserRepository by lazy { FirebaseUserRepository(context) }
    val authRepository: AuthRepository by lazy { FirebaseAuthRepository() }
    val requestRepository: RequestRepository by lazy { FirebaseRequestRepository() }
    val messageRepository: MessageRepository by lazy { FirebaseMessageRepository(requestRepository) }
    val socialRepository: SocialRepository by lazy { FirebaseSocialRepository() }
    val photoRepository: PhotoRepository by lazy { FirebasePhotoRepository(context) }
    val sessionManager: SessionManager by lazy { SessionManager(authRepository, userRepository) }
}

class RecicladoApp : Application() {
    val container = AppContainer(this)

    override fun onCreate() {
        super.onCreate()
        com.udistrital.reciclajeppc.core.constants.AppTexts.context =
            com.udistrital.reciclajeppc.core.util.AppLanguage.context(this)
    }
}