package com.pattywagon.dekudeals

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.io.File

/** The profile picture chosen in the account sheet (port of ProfilePicture in ContentView.swift), kept on this device. */
class ProfilePicture(private val context: Context) {
    private val file get() = File(context.filesDir, "profile.jpg")

    var image by mutableStateOf<ImageBitmap?>(null); private set

    init {
        image = file.takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.path)?.asImageBitmap() }
    }

    /** Keeps a picture from the photo picker, made square and small enough for an icon. */
    fun set(uri: Uri) {
        val picked = try {
            if (Build.VERSION.SDK_INT >= 28) {
                ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, _, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                }
            } else {
                context.contentResolver.openInputStream(uri)?.use(BitmapFactory::decodeStream)
            }
        } catch (e: Exception) { null } ?: return
        val side = minOf(picked.width, picked.height)
        val square = Bitmap.createBitmap(picked, (picked.width - side) / 2, (picked.height - side) / 2, side, side)
        val small = Bitmap.createScaledBitmap(square, 240, 240, true)
        file.outputStream().use { small.compress(Bitmap.CompressFormat.JPEG, 85, it) }
        image = small.asImageBitmap()
    }

    fun remove() {
        file.delete()
        image = null
    }
}
