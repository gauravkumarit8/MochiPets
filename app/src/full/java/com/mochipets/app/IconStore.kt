package com.mochipets.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.File
import java.io.FileOutputStream

/**
 * The user's own status bar icon pictures. They are copied into the app's private storage
 * (shrunk to [IconFiles.MAX_SIDE] pixels) and never leave the phone.
 */
object IconStore {
    private val cache = HashMap<IconSlot, Bitmap>()
    private var cacheRev = -1

    private fun dir(c: Context) = File(c.filesDir, "status_icons")

    private fun file(c: Context, slot: IconSlot) = File(dir(c), IconFiles.fileName(slot))

    fun has(c: Context, slot: IconSlot): Boolean = file(c, slot).exists()

    /** The saved picture for [slot], or null. [rev] changes whenever any picture changes. */
    fun load(c: Context, slot: IconSlot, rev: Int): Bitmap? {
        if (rev != cacheRev) {
            cache.clear()
            cacheRev = rev
        }
        cache[slot]?.let { return it }
        val f = file(c, slot)
        if (!f.exists()) return null
        val bmp = try {
            BitmapFactory.decodeFile(f.absolutePath)
        } catch (e: Exception) {
            null
        } ?: return null
        cache[slot] = bmp
        return bmp
    }

    fun clear(c: Context, slot: IconSlot) {
        file(c, slot).delete()
        cache.remove(slot)
    }

    /** Copies the chosen picture in. Returns null on success, or a message for the user. */
    fun import(c: Context, uri: Uri, slot: IconSlot): String? {
        val cr = c.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        try {
            cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        } catch (e: Exception) {
            return "Could not open that file."
        }
        val w = bounds.outWidth
        val h = bounds.outHeight
        if (w <= 0 || h <= 0) return "That file is not a picture Android can read. Use PNG, JPG or WebP."
        if (w.toLong() * h > IconFiles.MAX_PIXELS) return "That picture is too large. Choose a smaller one."

        val opts = BitmapFactory.Options().apply { inSampleSize = IconFiles.sampleSize(w, h, IconFiles.MAX_SIDE * 2) }
        val decoded = try {
            cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
        } catch (e: Exception) {
            null
        } ?: return "Could not read that picture."

        val size = IconFiles.scaledSize(decoded.width, decoded.height, IconFiles.MAX_SIDE)
        val scaled = if (size.first == decoded.width && size.second == decoded.height) decoded
        else Bitmap.createScaledBitmap(decoded, size.first, size.second, true)
        return try {
            dir(c).mkdirs()
            FileOutputStream(file(c, slot)).use { scaled.compress(Bitmap.CompressFormat.PNG, 100, it) }
            cache.remove(slot)
            null
        } catch (e: Exception) {
            "Could not save that picture."
        } finally {
            if (scaled !== decoded) scaled.recycle()
            decoded.recycle()
        }
    }
}
