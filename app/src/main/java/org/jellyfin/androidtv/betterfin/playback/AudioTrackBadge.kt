package org.jellyfin.androidtv.betterfin.playback

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.DrawableCompat
import org.jellyfin.androidtv.R
import kotlin.math.max

object AudioTrackBadge {
	fun create(context: Context, label: String): Drawable {
		val density = context.resources.displayMetrics.density
		val size = (32 * density).toInt().coerceAtLeast(32)
		val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
		val canvas = Canvas(bitmap)

		val speaker = ContextCompat.getDrawable(context, R.drawable.ic_audio_speaker_waves)?.mutate()
		if (speaker != null) {
			DrawableCompat.setTint(speaker, Color.WHITE)
			speaker.setBounds(0, 0, (size * 0.78f).toInt(), size)
			speaker.draw(canvas)
		}

		val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
			color = Color.parseColor("#CC0B3A6E")
			style = Paint.Style.FILL
		}
		val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
			color = Color.WHITE
			textAlign = Paint.Align.CENTER
			typeface = Typeface.DEFAULT_BOLD
			textSize = max(9f * density, size * 0.28f)
		}

		val badgeWidth = max(size * 0.42f, textPaint.measureText(label) + 6f * density)
		val badgeHeight = size * 0.38f
		val left = size - badgeWidth
		val top = size - badgeHeight
		canvas.drawRoundRect(RectF(left, top, size.toFloat(), size.toFloat()), 4f * density, 4f * density, badgePaint)

		val textY = top + badgeHeight / 2f - (textPaint.descent() + textPaint.ascent()) / 2f
		canvas.drawText(label, left + badgeWidth / 2f, textY, textPaint)

		return BitmapDrawable(context.resources, bitmap)
	}
}
