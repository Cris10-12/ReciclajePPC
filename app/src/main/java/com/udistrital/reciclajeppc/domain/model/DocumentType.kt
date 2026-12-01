package com.udistrital.reciclajeppc.domain.model

import com.udistrital.reciclajeppc.R
import com.udistrital.reciclajeppc.core.constants.AppTexts

enum class DocumentType(
    private val labelId: Int,
    val shortLabel: String,
    val numericOnly: Boolean,
    val minLength: Int,
    val maxLength: Int
) {
    CC(R.string.msg_doc_cc, "CC", true, 6, 10),
    CE(R.string.msg_doc_ce, "CE", true, 6, 10),
    PASSPORT(R.string.msg_doc_pass, "PA", false, 5, 15),
    OTHER(R.string.msg_other, "Otro", false, 5, 15);

    val label: String get() = AppTexts.context.getString(labelId)
}