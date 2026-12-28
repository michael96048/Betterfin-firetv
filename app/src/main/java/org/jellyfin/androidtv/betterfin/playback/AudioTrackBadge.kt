package org.jellyfin.androidtv.betterfin.playback

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import androidx.core.content.ContextCompat
import androidx.core.graphics.createBitmap
import androidx.core.graphics.drawable.DrawableCompat
import androidx.core.graphics.drawable.toDrawable
import androidx.core.graphics.toColorInt
import org.jellyfin.androidtv.R
import kotlin.math.max

object AudioTrackBadge {
	private const val ICON_DP = 32
	private const val MIN_ICON_PX = 32
	private const val SPEAKER_WIDTH_FRACTION = 0.78f
	private const val MIN_TEXT_DP = 9f
	private const val TEXT_SIZE_FRACTION = 0.28f
	private const val MIN_BADGE_WIDTH_FRACTION = 0.42f
	private const val BADGE_HORIZONTAL_PADDING_DP = 6f
	private const val BADGE_HEIGHT_FRACTION = 0.38f
	private const val BADGE_CORNER_DP = 4f
	private const val BADGE_COLOR = "#CC0B3A6E"

	fun create(context: Context, label: String): Drawable {
		val density = context.resources.displayMetrics.density
		val size = (ICON_DP * density).toInt().coerceAtLeast(MIN_ICON_PX)
		val bitmap = createBitmap(size, size, Bitmap.Config.ARGB_8888)
		val canvas = Canvas(bitmap)

		val speaker = ContextCompat.getDrawable(context, R.drawable.ic_audio_speaker_waves)?.mutate()
		if (speaker != null) {
			DrawableCompat.setTint(speaker, Color.WHITE)
			speaker.setBounds(0, 0, (size * SPEAKER_WIDTH_FRACTION).toInt(), size)
			speaker.draw(canvas)
		}

		val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
			color = BADGE_COLOR.toColorInt()
			style = Paint.Style.FILL
		}
		val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
			color = Color.WHITE
			textAlign = Paint.Align.CENTER
			typeface = Typeface.DEFAULT_BOLD
			textSize = max(MIN_TEXT_DP * density, size * TEXT_SIZE_FRACTION)
		}

		val badgeWidth = max(size * MIN_BADGE_WIDTH_FRACTION, textPaint.measureText(label) + BADGE_HORIZONTAL_PADDING_DP * density)
		val badgeHeight = size * BADGE_HEIGHT_FRACTION
		val left = size - badgeWidth
		val top = size - badgeHeight
		canvas.drawRoundRect(
			RectF(left, top, size.toFloat(), size.toFloat()),
			BADGE_CORNER_DP * density,
			BADGE_CORNER_DP * density,
			badgePaint,
		)

		val textY = top + badgeHeight / 2f - (textPaint.descent() + textPaint.ascent()) / 2f
		canvas.drawText(label, left + badgeWidth / 2f, textY, textPaint)

		return bitmap.toDrawable(context.resources)
	}
}
