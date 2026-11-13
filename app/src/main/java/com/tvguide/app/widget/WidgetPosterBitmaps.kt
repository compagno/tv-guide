package com.tvguide.app.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.Typeface
import androidx.core.graphics.createBitmap
import coil3.SingletonImageLoader
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.toBitmap
import com.tvguide.app.domain.widget.WidgetItem
import kotlinx.coroutines.CancellationException

/**
 * Poster pictures for the widget. A widget can only show ready-made bitmaps, so they are made here, small
 * ([WIDTH_PX] x [HEIGHT_PX]; the memory a widget may use is limited). Only pictures the app already saved on the
 * device are used (the widget never uses the network); anything else gets an initials picture like the posters in the app.
 */
object WidgetPosterBitmaps {
    private const val WIDTH_PX = 108
    private const val HEIGHT_PX = 162
    private const val INITIALS_TEXT_SIZE_PX = 44f
    private const val HUE_COUNT = 360
    private const val LIGHT_SATURATION = 0.55f
    private const val LIGHT_VALUE = 0.75f
    private const val DARK_SATURATION = 0.7f
    private const val DARK_VALUE = 0.3f

    /** The poster of [item] from the device cache, or an initials picture when it is not saved. */
    suspend fun forItem(context: Context, item: WidgetItem): Bitmap =
        savedPoster(context, item.posterUrl) ?: initialsPicture(item.titleName, item.titleId)

    private suspend fun savedPoster(context: Context, url: String?): Bitmap? {
        if (url == null) return null
        val request = ImageRequest.Builder(context)
            .data(url)
            .size(WIDTH_PX, HEIGHT_PX)
            .diskCachePolicy(CachePolicy.ENABLED) // the app's own poster downloads live in the default disk cache
            .networkCachePolicy(CachePolicy.DISABLED) // cache only: no network from the widget
            .allowHardware(false) // RemoteViews cannot carry hardware bitmaps
            .build()
        return try {
            SingletonImageLoader.get(context).execute(request).image?.toBitmap(WIDTH_PX, HEIGHT_PX)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (problem: Exception) {
            null // a broken picture must not break the widget
        }
    }

    /** Two letters on a gradient; the colour comes from the id so a title always looks the same. */
    private fun initialsPicture(name: String, id: String): Bitmap {
        val bitmap = createBitmap(WIDTH_PX, HEIGHT_PX)
        val canvas = Canvas(bitmap)
        val hue = (id.hashCode().toLong() and 0x7fffffffL).rem(HUE_COUNT).toFloat()
        val light = Color.HSVToColor(floatArrayOf(hue, LIGHT_SATURATION, LIGHT_VALUE))
        val dark = Color.HSVToColor(floatArrayOf(hue, DARK_SATURATION, DARK_VALUE))
        val background = Paint().apply {
            shader = LinearGradient(0f, 0f, WIDTH_PX.toFloat(), HEIGHT_PX.toFloat(), light, dark, Shader.TileMode.CLAMP)
        }
        canvas.drawRect(0f, 0f, WIDTH_PX.toFloat(), HEIGHT_PX.toFloat(), background)
        val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = INITIALS_TEXT_SIZE_PX
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
        }
        val baseline = HEIGHT_PX / 2f - (text.descent() + text.ascent()) / 2f
        canvas.drawText(name.take(2).uppercase(), WIDTH_PX / 2f, baseline, text)
        return bitmap
    }
}
