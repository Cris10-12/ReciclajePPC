package com.udistrital.reciclajeppc.domain.model

import com.udistrital.reciclajeppc.R
import com.udistrital.reciclajeppc.core.constants.AppTexts

enum class MaterialType(private val labelId: Int) {
    PLASTIC(R.string.msg_mat_plastic),
    GLASS(R.string.msg_mat_glass),
    PAPER(R.string.msg_mat_paper),
    CARDBOARD(R.string.msg_mat_board),
    METAL(R.string.msg_mat_metal),
    ELECTRONIC(R.string.msg_mat_electro),
    MIXED(R.string.msg_mat_mix),
    OTHER(R.string.msg_other);

    val label: String get() = AppTexts.context.getString(labelId)
}