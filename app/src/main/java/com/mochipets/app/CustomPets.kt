package com.mochipets.app

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.File
import java.io.FileOutputStream

/**
 * Makes a pet from a picture the user chooses. The picture is shrunk, optionally cleaned of a plain
 * background, and kept in the app's private storage. It never leaves the phone.
 * Slot 1 is free; slots 2 and 3 need Mochi Plus.
 */
object CustomPets {
    const val MAX_SIDE = 384
    const val SLOTS = 3

    private val cache = HashMap<CharacterType, Bitmap>()
    private var version = 0
    private var cacheVersion = 0

    fun slotType(slot: Int): CharacterType = CharacterType.values().first { it.customSlot == slot }

    fun isReady(p: SharedPreferences, type: CharacterType): Boolean = p.getBoolean("custom_ready_${type.id}", false)

    /** A custom pet is usable when its picture exists and, for slots 2 and 3, the user has Mochi Plus. */
    fun isUsable(p: SharedPreferences, type: CharacterType): Boolean =
        isReady(p, type) && (type.customSlot <= 1 || Entitlements.hasPlus(p))

    fun facesLeft(p: SharedPreferences, type: CharacterType): Boolean = p.getBoolean("custom_flip_${type.id}", false)

    /** The first empty slot, or null if all three are used. */
    fun firstFreeSlot(p: SharedPreferences): CharacterType? =
        (1..SLOTS).map { slotType(it) }.firstOrNull { !isReady(p, it) }

    fun readyPets(p: SharedPreferences): List<CharacterType> = (1..SLOTS).map { slotType(it) }.filter { isReady(p, it) }

    private fun file(c: Context, type: CharacterType) = File(File(c.filesDir, "custom_pets"), "${type.id}.png")

    fun load(c: Context, type: CharacterType): Bitmap? {
        if (cacheVersion != version) {
            cache.clear()
            cacheVersion = version
        }
        cache[type]?.let { return it }
        val f = file(c, type)
        if (!f.exists()) return null
        val bmp = try {
            BitmapFactory.decodeFile(f.absolutePath)
        } catch (e: Exception) {
            null
        } ?: return null
        cache[type] = bmp
        return bmp
    }

    fun delete(c: Context, p: SharedPreferences, type: CharacterType) {
        file(c, type).delete()
        version++
        p.edit().putBoolean("custom_ready_${type.id}", false).remove("custom_flip_${type.id}").apply()
        if (p.getString(Prefs.KEY_CHARACTER, null) == type.id) p.edit().putString(Prefs.KEY_CHARACTER, CharacterType.MOCHI.id).apply()
    }

    /** Creates the pet in [type]'s slot from the picture at [uri]. Returns null on success, or a message for the user. */
    fun import(c: Context, p: SharedPreferences, uri: Uri, type: CharacterType, removeBackground: Boolean, facesLeft: Boolean): String? {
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

        val opts = BitmapFactory.Options().apply { inSampleSize = IconFiles.sampleSize(w, h, MAX_SIDE * 2) }
        val decoded = try {
            cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
        } catch (e: Exception) {
            null
        } ?: return "Could not read that picture."

        val size = IconFiles.scaledSize(decoded.width, decoded.height, MAX_SIDE)
        val scaled = Bitmap.createScaledBitmap(decoded, size.first, size.second, true)
        val work = scaled.copy(Bitmap.Config.ARGB_8888, true)
        if (decoded !== scaled) decoded.recycle()
        if (scaled !== work) scaled.recycle()
        try {
            if (removeBackground) {
                val px = IntArray(work.width * work.height)
                work.getPixels(px, 0, work.width, 0, 0, work.width, work.height)
                val before = px.copyOf()
                val cleared = BackgroundRemover.removeBorderColor(px, work.width, work.height)
                // If nearly everything was "background", it was not a plain background: keep the picture as it was.
                if (cleared > 0 && cleared < px.size * 0.9) work.setPixels(px, 0, work.width, 0, 0, work.width, work.height)
                else work.setPixels(before, 0, work.width, 0, 0, work.width, work.height)
            }
            file(c, type).parentFile?.mkdirs()
            FileOutputStream(file(c, type)).use { work.compress(Bitmap.CompressFormat.PNG, 100, it) }
            version++
            p.edit().putBoolean("custom_ready_${type.id}", true).putBoolean("custom_flip_${type.id}", facesLeft).apply()
            return null
        } catch (e: Exception) {
            return "Could not save that picture."
        } finally {
            work.recycle()
        }
    }
}

/** Turns a plain background transparent: only the colour of the picture's border, and only where it touches the border. */
object BackgroundRemover {
    /** Returns how many pixels were cleared. Pixels inside the picture that happen to match are left alone. */
    fun removeBorderColor(px: IntArray, w: Int, h: Int, tolerance: Int = 48): Int {
        if (w < 3 || h < 3) return 0
        val corners = intArrayOf(px[0], px[w - 1], px[(h - 1) * w], px[h * w - 1])
        // A plain background: the four corners must look alike.
        for (c in corners) if (!near(c, corners[0], tolerance)) return 0
        val ref = corners[0]
        val seen = BooleanArray(px.size)
        val queue = IntArray(px.size)
        var head = 0
        var tail = 0
        fun push(i: Int) {
            if (!seen[i] && (alpha(px[i]) < 16 || near(px[i], ref, tolerance))) {
                seen[i] = true
                queue[tail++] = i
            }
        }
        for (x in 0 until w) { push(x); push((h - 1) * w + x) }
        for (y in 0 until h) { push(y * w); push(y * w + w - 1) }
        while (head < tail) {
            val i = queue[head++]
            val x = i % w
            val y = i / w
            if (x > 0) push(i - 1)
            if (x < w - 1) push(i + 1)
            if (y > 0) push(i - w)
            if (y < h - 1) push(i + w)
        }
        for (k in 0 until tail) px[queue[k]] = 0
        return tail
    }

    private fun alpha(c: Int) = (c ushr 24) and 0xFF

    private fun near(a: Int, b: Int, tol: Int): Boolean {
        val dr = Math.abs(((a shr 16) and 0xFF) - ((b shr 16) and 0xFF))
        val dg = Math.abs(((a shr 8) and 0xFF) - ((b shr 8) and 0xFF))
        val db = Math.abs((a and 0xFF) - (b and 0xFF))
        return dr <= tol && dg <= tol && db <= tol
    }
}
