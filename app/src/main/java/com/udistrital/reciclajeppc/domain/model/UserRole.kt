package com.udistrital.reciclajeppc.domain.model

import com.udistrital.reciclajeppc.R
import com.udistrital.reciclajeppc.core.constants.AppTexts

enum class UserRole(private val labelId: Int) {
    GENERATOR(R.string.msg_role_generator),
    RECYCLER(R.string.msg_role_recycler);

    val label: String get() = AppTexts.context.getString(labelId)
}