package com.udistrital.reciclajeppc.ui.components

import android.app.Activity
import android.content.ContextWrapper
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import com.udistrital.reciclajeppc.core.constants.AppTexts
import com.udistrital.reciclajeppc.core.util.AppLanguage

@Composable
fun LanguagePicker() {
    val context = LocalContext.current
    val next = if (AppLanguage.selected(context) == "en") "es" else "en"
    TextButton(onClick = {
        AppLanguage.set(context, next)
        AppTexts.context = AppLanguage.context(context.applicationContext)
        generateSequence(context) { (it as? ContextWrapper)?.baseContext }
            .filterIsInstance<Activity>().firstOrNull()?.recreate()
    }) { Text(if (next == "en") "English" else "Español") }
}
