package com.udistrital.reciclajeppc.ui.components

import android.app.Activity
import android.content.ContextWrapper
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Language
import androidx.compose.ui.res.stringResource
import com.udistrital.reciclajeppc.R
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import com.udistrital.reciclajeppc.core.constants.AppTexts
import com.udistrital.reciclajeppc.core.util.AppLanguage

@Composable
fun LanguagePicker(inProfile: Boolean = false) {
    val context = LocalContext.current
    val next = if (AppLanguage.selected(context) == "en") "es" else "en"
    val changeLanguage: () -> Unit = {
        AppLanguage.set(context, next)
        AppTexts.context = AppLanguage.context(context.applicationContext)
        generateSequence(context) { (it as? ContextWrapper)?.baseContext }
            .filterIsInstance<Activity>().firstOrNull()?.recreate()
    }
    if (inProfile) {
        SecondaryButton(stringResource(R.string.change_language), changeLanguage, icon = Icons.Filled.Language)
    } else {
        TextButton(onClick = changeLanguage) { Text(if (next == "en") "English" else "Español") }
    }
}
