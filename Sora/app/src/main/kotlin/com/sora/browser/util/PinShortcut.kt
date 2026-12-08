// File: PinShortcut.kt
// Owner: MAINUL (CODEX-M41NUL)
// GitHub: M41NUL
// Description: Adds a home-screen shortcut that opens a web page in Sora

package com.sora.browser.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.net.Uri
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.sora.browser.MainActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object PinShortcut {
    /** Returns false when the launcher can't pin shortcuts. Uses the site's favicon, or a letter tile as fallback. */
    suspend fun request(context: Context, title: String, url: String, color: Int): Boolean {
        if (!ShortcutManagerCompat.isRequestPinShortcutSupported(context)) return false
        val host = UrlUtils.host(url).removePrefix("www.")
        val label = title.ifBlank { host }.take(24)
        val intent = Intent(context, MainActivity::class.java)
            .setAction(Intent.ACTION_VIEW)
            .setData(Uri.parse(url))
        val icon = withContext(Dispatchers.IO) { favicon(context, host) }?.let { faviconIcon(it) } ?: letterIcon(host, color)
        val info = ShortcutInfoCompat.Builder(context, "site-${url.hashCode()}")
            .setShortLabel(label)
            .setLongLabel(label)
            .setIcon(IconCompat.createWithAdaptiveBitmap(icon))
            .setIntent(intent)
            .build()
        return ShortcutManagerCompat.requestPinShortcut(context, info, null)
    }

    private suspend fun favicon(context: Context, host: String): Bitmap? {
        val request = ImageRequest.Builder(context)
            .data("https://www.google.com/s2/favicons?domain=$host&sz=128")
            .allowHardware(false)
            .build()
        val result = context.imageLoader.execute(request) as? SuccessResult ?: return null
        return (result.drawable as? BitmapDrawable)?.bitmap?.takeIf { it.width >= 32 }
    }

    /** White adaptive tile with the favicon centred inside the launcher's safe zone. */
    private fun faviconIcon(favicon: Bitmap): Bitmap {
        val size = 216
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(0xFFFFFFFF.toInt())
        val target = (size * 0.56f).toInt()
        val offset = (size - target) / 2
        val scaled = Bitmap.createScaledBitmap(favicon, target, target, true)
        canvas.drawBitmap(scaled, offset.toFloat(), offset.toFloat(), Paint(Paint.FILTER_BITMAP_FLAG))
        return bitmap
    }

    private fun letterIcon(host: String, color: Int): Bitmap {
        val size = 216
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(color)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = 0xFFFFFFFF.toInt()
            textSize = size * 0.42f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val letter = host.firstOrNull { it.isLetterOrDigit() }?.uppercaseChar()?.toString() ?: "S"
        val y = size / 2f - (paint.descent() + paint.ascent()) / 2f
        canvas.drawText(letter, size / 2f, y, paint)
        return bitmap
    }
}
