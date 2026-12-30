package org.jellyfin.androidtv.betterfin.screensaver

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.res.ResourcesCompat
import org.jellyfin.androidtv.R
import kotlin.math.sin

@Composable
fun SharkFinScreensaver(titles: List<String>) {
	val context = LocalContext.current
	val simulation = remember {
		val routes = context.assets.open(SharkFinRoutes.ASSET_PATH).bufferedReader().use { reader ->
			SharkFinRoutes.parse(reader.readText())
		}
		SharkFinSimulation(routes = routes)
	}
	val frame = remember { mutableLongStateOf(0L) }
	val scene = remember {
		SharkFinScene(
			regular = ResourcesCompat.getFont(context, R.font.inter_regular) ?: Typeface.SANS_SERIF,
			medium = ResourcesCompat.getFont(context, R.font.inter_medium) ?: Typeface.SANS_SERIF,
		)
	}
	val finSource = remember {
		BitmapFactory.decodeResource(context.resources, R.drawable.betterfin_screensaver_fin)
	}

	LaunchedEffect(titles) {
		simulation.setTitles(titles)
	}
	LaunchedEffect(simulation) {
		var last = 0L
		while (true) {
			withFrameNanos { now ->
				val dt = if (last == 0L) 0.016f else ((now - last) / 1_000_000_000f).coerceIn(0.008f, 0.05f)
				last = now
				simulation.step(dt)
				frame.longValue = now
			}
		}
	}

	Canvas(
		modifier = Modifier
			.fillMaxSize()
			.onSizeChanged { size ->
				scene.resize(size.width, size.height, finSource)
				simulation.resize(size.width.toFloat(), size.height.toFloat()) { text, fontSize ->
					scene.measure(text, fontSize)
				}
			},
	) {
		frame.longValue
		scene.draw(drawContext.canvas.nativeCanvas, simulation)
	}
}

internal class SharkFinScene(
	private val regular: Typeface,
	private val medium: Typeface,
) {
	private var width = 0
	private var height = 0
	@Volatile
	private var background: Bitmap? = null
	private var backgroundTime = -10f
	private var backgroundBusy = false
	private var finSource: Bitmap? = null
	private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
		typeface = regular
		textAlign = Paint.Align.CENTER
	}
	private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
		style = Paint.Style.STROKE
		strokeCap = Paint.Cap.ROUND
	}
	private val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
	private val sprites = HashMap<Int, TitleSprite>()
	private val finCache = HashMap<Int, FinSprite>()

	fun resize(width: Int, height: Int, fin: Bitmap) {
		if (width <= 0 || height <= 0) return
		if (this.width == width && this.height == height && background != null) return
		this.width = width
		this.height = height
		finSource = fin
		val pixels = IntArray(width * height)
		SharkFinBackground.render(width, height, 0f, pixels)
		background = Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888)
		sprites.clear()
		finCache.clear()
	}

	private fun maybeRefreshBackground(time: Float) {
		if (backgroundBusy || time - backgroundTime < 0.45f || width <= 0) return
		backgroundBusy = true
		backgroundTime = time
		val renderWidth = width
		val renderHeight = height
		Thread {
			val pixels = IntArray(renderWidth * renderHeight)
			SharkFinBackground.render(renderWidth, renderHeight, time, pixels)
			val next = Bitmap.createBitmap(pixels, renderWidth, renderHeight, Bitmap.Config.ARGB_8888)
			background = next
			backgroundBusy = false
		}.start()
	}

	fun measure(text: String, fontSize: Float): Float {
		textPaint.textSize = fontSize
		return textPaint.measureText(text)
	}

	fun draw(canvas: Canvas, simulation: SharkFinSimulation) {
		val bg = background ?: return
		canvas.drawBitmap(bg, 0f, 0f, bitmapPaint)
		maybeRefreshBackground(simulation.time)
		drawStars(canvas, simulation.time)
		drawWaves(canvas, simulation.time)
		drawTargetRings(canvas, simulation)
		drawWake(canvas, simulation)
		val items = ArrayList<Pair<Float, Any>>(simulation.titles.size + 1)
		simulation.titles.forEach { items += (it.y + it.height / 2f) to it }
		items += simulation.finY to simulation
		items.sortBy { it.first }
		items.forEach { (_, item) ->
			if (item is TitleSlot) drawTitle(canvas, item, simulation.time)
			else drawFin(canvas, simulation)
		}
	}

	private fun drawStars(canvas: Canvas, time: Float) {
		val phase = SharkFinLook.TAU * time / SharkFinLook.DRIFT_PERIOD
		val scaleX = SharkFinLook.scaleX(width.toFloat())
		val scaleY = SharkFinLook.scaleY(height.toFloat())
		val paint = linePaint
		paint.style = Paint.Style.FILL
		var index = 0
		while (index < SharkFinLook.stars.size) {
			val alpha = (70f + 45f * sin(phase * 2f + SharkFinLook.stars[index + 3])).toInt().coerceIn(0, 255)
			paint.color = (alpha shl 24) or 0x0096C3F0
			canvas.drawCircle(
				SharkFinLook.stars[index] * scaleX,
				SharkFinLook.stars[index + 1] * scaleY,
				SharkFinLook.stars[index + 2] * ((scaleX + scaleY) / 2f) * 1.7f,
				paint,
			)
			index += 4
		}
		paint.style = Paint.Style.STROKE
	}

	private fun drawWaves(canvas: Canvas, time: Float) {
		val phase = SharkFinLook.TAU * time / SharkFinLook.DRIFT_PERIOD
		val horizon = SharkFinLook.horizonY(height.toFloat())
		val scaleX = SharkFinLook.scaleX(width.toFloat())
		val scaleY = SharkFinLook.scaleY(height.toFloat())
		for (j in 0 until 25) {
			val f = (j + 1) / 25f
			val base = horizon + (8f + (Math.pow(f.toDouble(), 1.65).toFloat()) * 920f) * scaleY
			val amplitude = (2f + 12f * f) * scaleY
			val wavePhase = j * 2.399f
			for (k in 0 until 5) {
				val length = (280f + 180f * ((j + k) % 3)) * scaleX
				val start = ((k * 470f + j * 173f + 35f * sin(phase + wavePhase + k)) % (1920f + 500f) - 400f) * scaleX
				val alphaBase = ((15f + 24f * f) * (0.7f + 0.3f * sin(phase + wavePhase + k).let { it * it })).toInt()
				linePaint.strokeWidth = if (f < 0.6f) 1f * scaleY else 2f * scaleY
				var previousX = start
				val startSx = start / scaleX
				var previousY = base +
					amplitude * sin(startSx / (260f + 180f * f) + wavePhase + 2f * phase) +
					amplitude * 0.4f * sin(startSx / 143f - wavePhase - 3f * phase)
				for (n in 1..34) {
					val x = start + length * n / 34f
					val sx = x / scaleX
				val y = base +
					amplitude * sin(sx / (260f + 180f * f) + wavePhase + 2f * phase) +
					amplitude * 0.4f * sin(sx / 143f - wavePhase - 3f * phase)
					val edge = sin(Math.PI.toFloat() * n / 34f)
					val alpha = (alphaBase * edge * 1.5f).toInt().coerceIn(0, 255)
					linePaint.color = (alpha shl 24) or 0x002D91E6
					canvas.drawLine(previousX, previousY, x, y, linePaint)
					previousX = x
					previousY = y
				}
			}
		}
	}

	private fun drawTargetRings(canvas: Canvas, simulation: SharkFinSimulation) {
		val target = simulation.titles.firstOrNull { it.id == simulation.targetId } ?: return
		if (target.highlight <= 0.01f) return
		val cx = target.x + target.width / 2f
		val cy = target.y + target.height / 2f + target.fontSize * 0.60f + 12f * SharkFinLook.scaleY(height.toFloat())
		for (k in 0 until 3) {
			val u = (simulation.time / 2.4f + k / 3f) % 1f
			val rx = target.width * 0.40f + 15f * SharkFinLook.scaleX(width.toFloat()) + u * 90f * SharkFinLook.scaleX(width.toFloat())
			val ry = (9f + u * 19f) * SharkFinLook.scaleY(height.toFloat())
			val alpha = (target.highlight * 145f * Math.pow(sin(Math.PI * u).coerceAtLeast(0.0), 1.3).toFloat()).toInt()
			linePaint.strokeWidth = 3f * SharkFinLook.scaleY(height.toFloat())
			linePaint.color = (alpha.coerceIn(0, 255) shl 24) or 0x0023A5FF
			canvas.drawOval(RectF(cx - rx, cy - ry, cx + rx, cy + ry), linePaint)
		}
	}

	private fun drawWake(canvas: Canvas, simulation: SharkFinSimulation) {
		if (simulation.wake.size < 4) return
		val points = simulation.wake.toList()
		val keep = if (simulation.highlight > 0.2f) 28 else 54
		val start = (points.size - keep).coerceAtLeast(1)
		val scaleY = SharkFinLook.scaleY(height.toFloat())
		val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
			style = Paint.Style.STROKE
			strokeCap = Paint.Cap.ROUND
			strokeJoin = Paint.Join.ROUND
			maskFilter = BlurMaskFilter(10f * scaleY, BlurMaskFilter.Blur.NORMAL)
		}
		for (index in start until points.size) {
			val point = points[index]
			if (simulation.titles.any { simulation.wakeHitsTitle(point, it) }) continue
			val previous = points[index - 1]
			if (simulation.titles.any { simulation.wakeHitsTitle(previous, it) }) continue
			val age = (points.size - 1 - index) / 30f
			val fade = ((1f - age / 2.2f).coerceIn(0f, 1f))
			val alpha = (70f * fade * fade).toInt().coerceIn(0, 255)
			if (alpha < 6) continue
			glow.color = (alpha shl 24) or 0x0041AFFA
			glow.strokeWidth = (10f + age * 10f) * scaleY
			canvas.drawLine(previous.x, previous.y + 3f, point.x, point.y + 3f, glow)
		}
		glow.maskFilter = null
		for (k in 0 until 3) {
			val u = (simulation.time / 2f + k / 3f) % 1f
			val rx = simulation.finWidth * (0.36f + 0.34f * u)
			val ry = (4f + 14f * u) * scaleY
			val alpha = (70f * Math.pow((1f - u).toDouble(), 1.4).toFloat()).toInt()
			linePaint.strokeWidth = 2f * scaleY
			linePaint.color = (alpha shl 24) or 0x0041AFFA
			canvas.drawOval(
				RectF(simulation.finX - rx, simulation.finY - ry, simulation.finX + rx, simulation.finY + ry),
				linePaint,
			)
		}
	}

	private fun wakeHitsTitle(point: FinPoint, target: TitleSlot): Boolean {
		val scale = SharkFinLook.titleScale(target.highlight, target.fontSize, height.toFloat(), target.maxHighlightScale)
		val halfW = target.width * scale / 2f + 18f
		val halfH = target.height * scale / 2f + 28f
		val cx = target.x + target.width / 2f
		val cy = target.y + target.height / 2f
		return point.x in (cx - halfW)..(cx + halfW) && point.y in (cy - halfH)..(cy + halfH)
	}

	private fun drawTitle(canvas: Canvas, slot: TitleSlot, time: Float) {
		val spriteKey = slot.id * 31 + slot.text.hashCode()
		val sprite = sprites.getOrPut(spriteKey) { buildTitleSprite(slot) }
		val cx = slot.x + slot.width / 2f
		val cy = slot.y + slot.height / 2f
		val opacity = slot.opacity * slot.alpha
		val highlightScale = SharkFinLook.titleScale(slot.highlight, slot.fontSize, height.toFloat(), slot.maxHighlightScale)
		val pulse = 0.5f + 0.5f * sin(SharkFinLook.TAU * (time / 1.6f))
		canvas.save()
		canvas.scale(highlightScale, highlightScale, cx, cy)
		bitmapPaint.alpha = (opacity * 0.45f * 255f).toInt().coerceIn(0, 255)
		canvas.drawBitmap(sprite.reflection, cx - sprite.reflection.width / 2f, cy + slot.fontSize * 0.55f, bitmapPaint)
		bitmapPaint.alpha = (opacity * 0.65f * 255f).toInt().coerceIn(0, 255)
		canvas.drawBitmap(sprite.shadow, cx - sprite.shadow.width / 2f, cy - sprite.shadow.height / 2f + 2f, bitmapPaint)
		if (slot.highlight > 0.01f) {
			bitmapPaint.alpha = (slot.highlight * (0.85f + 0.15f * pulse) * slot.alpha * 255f).toInt().coerceIn(0, 255)
			canvas.drawBitmap(sprite.glow, cx - sprite.glow.width / 2f, cy - sprite.glow.height / 2f, bitmapPaint)
			canvas.drawBitmap(sprite.glow, cx - sprite.glow.width / 2f, cy - sprite.glow.height / 2f, bitmapPaint)
		}
		val titleSprite = if (slot.highlight > 0.02f) sprite.bright else sprite.normal
		val titleAlpha = if (slot.highlight > 0.02f) {
			(opacity + (1f - opacity) * slot.highlight).coerceIn(0f, 1f)
		} else {
			opacity
		}
		bitmapPaint.alpha = (titleAlpha * slot.alpha * 255f).toInt().coerceIn(0, 255)
		canvas.drawBitmap(titleSprite, cx - titleSprite.width / 2f, cy - titleSprite.height / 2f, bitmapPaint)
		canvas.restore()
		if (slot.highlight > 0.55f) {
			bitmapPaint.alpha = (slot.highlight * 0.95f * slot.alpha * 255f).toInt().coerceIn(0, 255)
			canvas.drawBitmap(
				sprite.caption,
				cx - sprite.caption.width / 2f,
				cy - slot.fontSize * highlightScale * 0.5f - 39f * SharkFinLook.scaleY(height.toFloat()) - sprite.caption.height / 2f,
				bitmapPaint,
			)
		}
		bitmapPaint.alpha = 255
		val rippleWidth = maxOf(80f * SharkFinLook.scaleX(width.toFloat()), slot.width * 0.72f)
		linePaint.strokeWidth = 1.2f * SharkFinLook.scaleY(height.toFloat())
		linePaint.color = ((65f * opacity).toInt().coerceIn(0, 255) shl 24) or 0x003C96DC
		canvas.drawArc(
			RectF(cx - rippleWidth / 2f, cy + slot.fontSize * 0.28f, cx + rippleWidth / 2f, cy + slot.fontSize * 0.48f + 8f),
			10f,
			160f,
			false,
			linePaint,
		)
	}

	private fun drawFin(canvas: Canvas, simulation: SharkFinSimulation) {
		val source = finSource ?: return
		val key = simulation.finWidth.toInt().coerceAtLeast(20)
		val sprite = finCache.getOrPut(key) { buildFinSprite(source, key) }
		val squash = simulation.widthScale.coerceAtLeast(SharkFinRoutes.WIDTH_FLOOR)
		val blend = simulation.mirrorBlend.coerceIn(0f, 1f)
		val drawWidth = sprite.fin.width * squash
		val baseY = simulation.finY + 1.0f * sin(SharkFinLook.TAU * simulation.time / 3f) * SharkFinLook.scaleY(height.toFloat())
		val cy = baseY - sprite.fin.height * (SharkFinLook.FIN_ANCHOR - 0.5f)
		if (blend < 0.98f) drawFinSprite(canvas, sprite, simulation.finX, cy, squash, mirrored = false, alpha = 1f - blend)
		if (blend > 0.02f) drawFinSprite(canvas, sprite, simulation.finX, cy, squash, mirrored = true, alpha = blend)
		drawWaterline(canvas, simulation.finX, baseY, drawWidth)
	}

	private fun drawFinSprite(
		canvas: Canvas,
		sprite: FinSprite,
		x: Float,
		cy: Float,
		squash: Float,
		mirrored: Boolean,
		alpha: Float,
	) {
		canvas.save()
		canvas.translate(x, cy)
		canvas.scale(if (mirrored) -squash else squash, 1f)
		bitmapPaint.alpha = (alpha * 255f).toInt().coerceIn(0, 255)
		canvas.drawBitmap(sprite.reflection, -sprite.reflection.width / 2f, sprite.fin.height * SharkFinLook.FIN_ANCHOR - sprite.fin.height / 2f + 2f, bitmapPaint)
		canvas.drawBitmap(sprite.halo, -sprite.halo.width / 2f, -sprite.halo.height / 2f, bitmapPaint)
		canvas.drawBitmap(sprite.fin, -sprite.fin.width / 2f, -sprite.fin.height / 2f, bitmapPaint)
		canvas.restore()
		bitmapPaint.alpha = 255
	}

	private fun drawWaterline(canvas: Canvas, x: Float, baseY: Float, finWidth: Float) {
		val rw = finWidth + 50f * SharkFinLook.scaleX(width.toFloat())
		linePaint.strokeWidth = 2f * SharkFinLook.scaleY(height.toFloat())
		var previousX = x - rw / 2f + 18f
		var previousY = baseY - 1f
		for (k in 1 until 40) {
			val u = k / 39f
			val px = x - rw / 2f + 18f + u * (rw - 36f)
			val py = baseY - 1f + 3f * sin(u * Math.PI.toFloat()) + 1.2f * sin(u * SharkFinLook.TAU * 2f)
			val edge = sin(Math.PI.toFloat() * (k - 0.5f) / 39f)
			linePaint.color = ((150f * edge).toInt().coerceIn(0, 255) shl 24) or 0x0041B4FA
			canvas.drawLine(previousX, previousY, px, py, linePaint)
			previousX = px
			previousY = py
		}
	}

	private fun buildTitleSprite(slot: TitleSlot): TitleSprite {
		val pad = (28f * SharkFinLook.scaleY(height.toFloat())).toInt().coerceAtLeast(16)
		val normal = renderText(slot.text, slot.fontSize, SharkFinLook.TITLE_COLOR, pad, Typeface.NORMAL)
		val bright = renderText(slot.text, slot.fontSize, SharkFinLook.TITLE_BRIGHT, pad, Typeface.BOLD)
		val glow = blur(normal, 16f * SharkFinLook.scaleY(height.toFloat()), SharkFinLook.GLOW_COLOR)
		val shadow = blur(normal, 7f * SharkFinLook.scaleY(height.toFloat()), SharkFinLook.SHADOW_COLOR)
		val flipped = Bitmap.createBitmap(
			normal,
			0,
			0,
			normal.width,
			normal.height,
			android.graphics.Matrix().apply { preScale(1f, -1f) },
			true,
		)
		val reflection = fadeBitmap(blur(flipped, 2f, SharkFinLook.REFLECTION_COLOR))
		val caption = renderText("NEXT WATCH?", 21f * SharkFinLook.scaleY(height.toFloat()), SharkFinLook.CAPTION_COLOR, pad, Typeface.BOLD)
		return TitleSprite(normal, bright, glow, shadow, reflection, caption)
	}

	private fun buildFinSprite(source: Bitmap, width: Int): FinSprite {
		val height = (width * SharkFinLook.FIN_ASPECT).toInt().coerceAtLeast(8)
		val fin = Bitmap.createScaledBitmap(source, width, height, true)
		val pad = (28f * width / 176f).toInt().coerceAtLeast(12)
		val halo = Bitmap.createBitmap(width + pad * 2, height + pad * 2, Bitmap.Config.ARGB_8888)
		val canvas = Canvas(halo)
		val paint = Paint(Paint.ANTI_ALIAS_FLAG)
		paint.color = 0x7A0073FF
		paint.maskFilter = BlurMaskFilter(12f * width / 176f, BlurMaskFilter.Blur.NORMAL)
		canvas.drawBitmap(fin.extractAlpha(), pad.toFloat(), pad.toFloat(), paint)
		val reflectionHeight = (height * 0.38f).toInt().coerceAtLeast(2)
		val flipped = Bitmap.createBitmap(fin, 0, 0, fin.width, fin.height, android.graphics.Matrix().apply { preScale(1f, -1f) }, true)
		val reflection = Bitmap.createScaledBitmap(flipped, width, reflectionHeight, true)
		return FinSprite(fin, halo, fadeBitmap(reflection))
	}

	private fun renderText(text: String, size: Float, color: Int, pad: Int, style: Int): Bitmap {
		textPaint.textSize = size
		textPaint.typeface = if (style == Typeface.BOLD) medium else regular
		textPaint.color = color
		val lines = text.split('\n')
		val lineHeight = size * 1.15f
		val textWidth = lines.maxOf { textPaint.measureText(it) }
		val bitmap = Bitmap.createBitmap(
			(textWidth + pad * 2).toInt().coerceAtLeast(2),
			(lineHeight * lines.size + pad * 2).toInt().coerceAtLeast(2),
			Bitmap.Config.ARGB_8888,
		)
		val canvas = Canvas(bitmap)
		lines.forEachIndexed { index, line ->
			val y = pad + lineHeight * index + size
			canvas.drawText(line, bitmap.width / 2f, y, textPaint)
		}
		return bitmap
	}

	private fun blur(source: Bitmap, radius: Float, color: Int): Bitmap {
		val output = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
		val canvas = Canvas(output)
		val paint = Paint(Paint.ANTI_ALIAS_FLAG)
		paint.color = color
		paint.maskFilter = BlurMaskFilter(radius.coerceAtLeast(1f), BlurMaskFilter.Blur.NORMAL)
		canvas.drawBitmap(source.extractAlpha(), 0f, 0f, paint)
		return output
	}

	private data class TitleSprite(
		val normal: Bitmap,
		val bright: Bitmap,
		val glow: Bitmap,
		val shadow: Bitmap,
		val reflection: Bitmap,
		val caption: Bitmap,
	)

	private data class FinSprite(
		val fin: Bitmap,
		val halo: Bitmap,
		val reflection: Bitmap,
	)
}

private fun fadeBitmap(source: Bitmap): Bitmap {
	val output = source.copy(Bitmap.Config.ARGB_8888, true)
	val canvas = Canvas(output)
	val paint = Paint()
	paint.shader = LinearGradient(
		0f,
		0f,
		0f,
		output.height.toFloat(),
		0x66FFFFFF,
		0x00FFFFFF,
		Shader.TileMode.CLAMP,
	)
	paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
	canvas.drawRect(0f, 0f, output.width.toFloat(), output.height.toFloat(), paint)
	return output
}
