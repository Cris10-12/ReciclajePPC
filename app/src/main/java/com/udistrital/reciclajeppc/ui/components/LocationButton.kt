package com.udistrital.reciclajeppc.ui.components

import android.Manifest.permission.ACCESS_COARSE_LOCATION
import android.Manifest.permission.ACCESS_FINE_LOCATION
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import com.udistrital.reciclajeppc.core.constants.AppTexts
import com.udistrital.reciclajeppc.domain.model.Coordinates
import kotlinx.coroutines.*
import kotlin.coroutines.resume

@Composable
fun LocationButton(onLocated: (Coordinates) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val latestCallback by rememberUpdatedState(onLocated)
    var busy by remember { mutableStateOf(false) }
    var hint by remember { mutableStateOf("") }
    fun locate() {
        if (busy) return
        busy = true
        hint = ""
        scope.launch {
            try {
                val position = withTimeoutOrNull(20_000) { currentCoordinates(context) }
                if (position == null) hint = AppTexts.GPS_FAILED else latestCallback(position)
            } finally { busy = false }
        }
    }
    val permissions = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        if (it.values.any { granted -> granted }) locate() else hint = AppTexts.GPS_DENIED
    }
    TextButton(enabled = !busy, onClick = {
        if (context.checkSelfPermission(ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            context.checkSelfPermission(ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) locate()
        else permissions.launch(arrayOf(ACCESS_FINE_LOCATION, ACCESS_COARSE_LOCATION))
    }) { Text(if (busy) AppTexts.LOCATING else AppTexts.USE_GPS) }
    if (hint.isNotEmpty()) Text(hint)
}

@android.annotation.SuppressLint("MissingPermission")
private suspend fun currentCoordinates(context: Context): Coordinates? = suspendCancellableCoroutine { cont ->
    val manager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    val listener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            if (cont.isActive) {
                manager.removeUpdates(this)
                cont.resume(Coordinates(location.latitude, location.longitude))
            }
        }
        override fun onProviderEnabled(provider: String) {}
        override fun onProviderDisabled(provider: String) {}
        @Deprecated("Legacy callback") override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
    }
    var registered = false
    for (provider in listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)) {
        if (manager.isProviderEnabled(provider)) {
            try {
                manager.requestLocationUpdates(provider, 0L, 0f, listener, Looper.getMainLooper())
                registered = true
            } catch (_: SecurityException) { /* Approximate location only. */ }
        }
    }
    cont.invokeOnCancellation { manager.removeUpdates(listener) }
    if (!registered) cont.resume(null)
}
