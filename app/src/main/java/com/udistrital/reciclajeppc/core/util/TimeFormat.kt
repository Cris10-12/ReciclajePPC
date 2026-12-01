package com.udistrital.reciclajeppc.core.util

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun formatClock(millis: Long): String =
    SimpleDateFormat("h:mm a", com.udistrital.reciclajeppc.core.constants.AppTexts.context.resources.configuration.locales[0]).format(Date(millis))