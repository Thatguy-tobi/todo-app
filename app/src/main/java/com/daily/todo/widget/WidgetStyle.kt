package com.daily.todo.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.glance.color.ColorProvider
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

/** Widget colours. Each has a light and a dark value, so widgets follow the phone's theme. */
internal object W {
    val text = ColorProvider(day = Color(0xFF1B1B1F), night = Color(0xFFF2F2F4))
    val sub = ColorProvider(day = Color(0xFF6E7078), night = Color(0xFF9A9CA3))
    val track = ColorProvider(day = Color(0xFFE4E4E8), night = Color(0xFF2E3035))
    val fabIcon = ColorProvider(day = Color.White, night = Color(0xFF0E0F11))
    val accent = fixed(Color(0xFFFF7A59))
    val green = fixed(Color(0xFF3DBE7A))

    fun fixed(color: Color) = ColorProvider(day = color, night = color)
}

internal fun dayName(day: LocalDate): String = day.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault())

/** A progress ring as a bitmap (Glance has no determinate circular indicator). */
internal fun ringBitmap(fraction: Float, color: Color): Bitmap {
    val size = 120
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 14f
        strokeCap = Paint.Cap.ROUND
    }
    val rect = RectF(10f, 10f, size - 10f, size - 10f)
    paint.color = 0x55888888 // neutral track that works on light and dark
    canvas.drawArc(rect, 0f, 360f, false, paint)
    if (fraction > 0f) {
        paint.color = color.toArgb()
        canvas.drawArc(rect, -90f, 360f * fraction.coerceIn(0f, 1f), false, paint)
    }
    return bitmap
}
