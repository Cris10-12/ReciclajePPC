package com.udistrital.reciclajeppc.core.util

import android.content.Context
import android.content.res.Configuration
import java.util.Locale

object AppLanguage {
    fun selected(context: Context): String =
        context.getSharedPreferences("preferences", Context.MODE_PRIVATE).getString("language", null)
            ?: if (context.resources.configuration.locales[0].language == "en") "en" else "es"

    fun context(base: Context): Context {
        val config = Configuration(base.resources.configuration)
        config.setLocale(Locale.forLanguageTag(selected(base)))
        return base.createConfigurationContext(config)
    }

    fun set(context: Context, code: String) {
        context.getSharedPreferences("preferences", Context.MODE_PRIVATE).edit().putString("language", code).apply()
    }
}
