package com.udistrital.reciclajeppc.domain.model

import com.udistrital.reciclajeppc.R
import com.udistrital.reciclajeppc.core.constants.AppTexts

enum class RequestStatus(private val labelId: Int) {
    AVAILABLE(R.string.msg_status_available),
    ACCEPTED(R.string.msg_status_accepted),
    ON_THE_WAY(R.string.msg_status_way),
    COMPLETED(R.string.msg_status_done),
    CANCELLED(R.string.msg_status_cancelled);

    val label: String get() = AppTexts.context.getString(labelId)

    val isAssigned get() = this == ACCEPTED || this == ON_THE_WAY
    val isOpen get() = this == AVAILABLE || isAssigned
}