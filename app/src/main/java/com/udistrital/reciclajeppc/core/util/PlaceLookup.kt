package com.udistrital.reciclajeppc.core.util

import android.content.Context
import android.location.Address
import android.location.Geocoder
import android.os.Build
import com.udistrital.reciclajeppc.domain.model.Coordinates
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.coroutines.resume

data class PlaceInfo(val address: String, val neighborhood: String)

@Suppress("DEPRECATION")
suspend fun reverseGeocode(context: Context, coords: Coordinates): PlaceInfo? {
    if (!Geocoder.isPresent()) return null
    val geocoder = Geocoder(context, Locale.forLanguageTag("es-CO"))
    val found: Address? = try {
        if (Build.VERSION.SDK_INT >= 33) {
            suspendCancellableCoroutine<Address?> { cont ->
                geocoder.getFromLocation(coords.latitude, coords.longitude, 1,
                    object : Geocoder.GeocodeListener {
                        override fun onGeocode(addresses: MutableList<Address>) {
                            if (cont.isActive) cont.resume(addresses.firstOrNull())
                        }
                        override fun onError(errorMessage: String?) {
                            if (cont.isActive) cont.resume(null)
                        }
                    })
            }
        } else withContext(Dispatchers.IO) {
            geocoder.getFromLocation(coords.latitude, coords.longitude, 1)?.firstOrNull()
        }
    } catch (_: Exception) { null }

    val a = found ?: return null
    val line = if (a.maxAddressLineIndex >= 0) a.getAddressLine(0).orEmpty().trim() else ""
    val barrio = a.subLocality.orEmpty().trim()
    if (line.isBlank() && barrio.isBlank()) return null
    return PlaceInfo(address = line, neighborhood = barrio)
}