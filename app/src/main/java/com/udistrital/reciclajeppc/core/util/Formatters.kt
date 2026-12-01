package com.udistrital.reciclajeppc.core.util

import com.udistrital.reciclajeppc.core.constants.AppTexts
import com.udistrital.reciclajeppc.domain.model.User
import java.util.Locale

/** 25.0 = "25 kg" o tambien 8.5 = "8,5 kg"*/
fun formatWeight(kg: Double): String =
    if (kg % 1.0 == 0.0) {
        "${kg.toInt()} kg"
    } else {
        "${String.format(AppTexts.context.resources.configuration.locales[0], "%.1f", kg)} kg"
    }

/**"Cristian Felipe" = "CF"  (para avatares)*/
fun getInitials(name: String): String =
    name.trim()
        .split(" ")
        .filter { it.isNotBlank() }
        .take(2)
        .joinToString("") { it.first().uppercase() }

/**1 = "1 solicitud" o tambien 3 = "3 solicitudes" */
fun pluralize(count: Int, singular: String, plural: String): String =
    "$count ${if (count == 1) singular else plural}"

/**90 segundos = "Hace 1 minuto" o 3 días = "Hace 3 días"*/
fun formatRelativeTime(millis: Long, now: Long = System.currentTimeMillis()): String {
    val minutes = ((now - millis).coerceAtLeast(0)) / 60_000
    val hours = minutes / 60
    val days = hours / 24
    val english = AppTexts.context.resources.configuration.locales[0].language == "en"
    fun ago(n: Long, es: String, esPlural: String, en: String): String =
        if (english) "$n $en${if (n == 1L) "" else "s"} ago"
        else "Hace " + pluralize(n.toInt(), es, esPlural)
    return when {
        minutes < 1 -> if (english) "Now" else "Ahora"
        minutes < 60 -> ago(minutes, "minuto", "minutos", "minute")
        hours < 24 -> ago(hours, "hora", "horas", "hour")
        days < 30 -> ago(days, "día", "días", "day")
        days < 365 -> ago(days / 30, "mes", "meses", "month")
        else -> ago(days / 365, "año", "años", "year")
    }

}

/**"Reciclador y Generador, Chapinero" (sin barrio si no lo tiene)*/
fun describeUser(user: User): String {
    val roles = user.roles.joinToString(" ${AppTexts.JOIN_AND} ") { it.label }
    return if (user.neighborhood.isBlank()) roles else "$roles · ${user.neighborhood}"
}