package com.udistrital.reciclajeppc.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import com.udistrital.reciclajeppc.data.firebase.PhotoContent

@Composable
fun SharedPhoto(model: String, contentDescription: String?, contentScale: ContentScale, modifier: Modifier = Modifier) {
    val context = LocalContext.current.applicationContext
    key(model) {
        val image by produceState<ImageBitmap?>(null, model) {
            value = PhotoContent.display(context, model)?.asImageBitmap()
        }
        val bitmap = image
        if (bitmap == null) Box(modifier) else Image(bitmap, contentDescription, modifier, contentScale = contentScale)
    }
}
