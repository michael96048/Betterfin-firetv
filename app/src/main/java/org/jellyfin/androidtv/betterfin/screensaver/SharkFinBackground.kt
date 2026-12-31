package org.jellyfin.androidtv.betterfin.screensaver

import kotlin.math.exp
import kotlin.math.max
import kotlin.math.sin

/**
 * Pre-renders the preview sky, ocean, horizon glow, and stars.
 * Wave crests are drawn separately so they can move without rebuilding this layer.
 */
object SharkFinBackground {
	fun render(width: Int, height: Int, time: Float, pixels: IntArray) {
		val bw = (width / 2).coerceAtLeast(2)
		val bh = (height / 2).coerceAtLeast(2)
		val half = IntArray(bw * bh)
		paintHalf(bw, bh, width.toFloat(), height.toFloat(), time, half)
		upscale(half, bw, bh, pixels, width, height)
	}

	private fun paintHalf(
		bw: Int,
		bh: Int,
		screenWidth: Float,
		screenHeight: Float,
		time: Float,
		out: IntArray,
	) {
		val horizon = SharkFinLook.horizonY(screenHeight)
		val phase = SharkFinLook.TAU * time / SharkFinLook.DRIFT_PERIOD
		val lightX = 1050f * SharkFinLook.scaleX(screenWidth) + 100f * sin(phase) * SharkFinLook.scaleX(screenWidth)
		for (py in 0 until bh) {
			val y = (py + 0.5f) * screenHeight / bh
			for (px in 0 until bw) {
				val x = (px + 0.5f) * screenWidth / bw
				out[py * bw + px] = shade(x, y, screenWidth, screenHeight, horizon, lightX, phase)
			}
		}
	}

	private fun shade(
		x: Float,
		y: Float,
		screenWidth: Float,
		screenHeight: Float,
		horizon: Float,
		lightX: Float,
		phase: Float,
	): Int {
		val sky = (y / horizon).coerceIn(0f, 1f)
		val depth = ((y - horizon) / (screenHeight - horizon)).coerceIn(0f, 1f)
		var r: Float
		var g: Float
		var b: Float
		if (y >= horizon) {
			val glow = exp(-depth * 3.4f)
			r = 2f + 3f * glow
			g = 13f + 32f * glow
			b = 37f + 57f * glow
		} else {
			r = 2f + 3f * sky
			g = 6f + 13f * sky
			b = 18f + 31f * sky
		}

		val glow = exp(-(((x - lightX) / (650f * screenWidth / 1920f)).let { it * it } + ((y - horizon) / (150f * screenHeight / 1080f)).let { it * it }))
		r += glow * 5f
		g += glow * 28f
		b += glow * 57f
		val glow2 = exp(-(((x - lightX) / (230f * screenWidth / 1920f)).let { it * it } + ((y - horizon) / (65f * screenHeight / 1080f)).let { it * it }))
		r += glow2 * 5f
		g += glow2 * 26f
		b += glow2 * 43f

		val rayOffsets = floatArrayOf(-370f, -130f, 150f, 360f)
		val rayWidths = floatArrayOf(75f, 110f, 65f, 120f)
		val rayStrength = floatArrayOf(0.7f, 1f, 0.75f, 0.55f)
		for (j in 0 until 4) {
			val offset = rayOffsets[j]
			val center = lightX + offset * 0.65f * screenWidth / 1920f +
				(y - horizon) * (offset / 1500f) +
				25f * sin(phase + j) * screenWidth / 1920f
			val rayWidth = rayWidths[j] * screenWidth / 1920f + max(y - horizon, 0f) * 0.16f
			val ray = exp(-(((x - center) / rayWidth).let { it * it }))
			val fade = exp(-max(y - horizon, 0f) / (520f * screenHeight / 1080f)) * ((y - horizon) / (35f * screenHeight / 1080f)).coerceIn(0f, 1f)
			val amount = ray * fade * rayStrength[j]
			r += amount * 2f
			g += amount * 9f
			b += amount * 17f
		}

		if (y >= horizon) {
			val z = 1f / (depth + 0.105f)
			val wx = (x - screenWidth / 2f) * z / (1900f * screenWidth / 1920f)
			val wave = sin(wx * 5.2f + z * 3.7f + 2f * phase + 0.7f * sin(z * 1.3f - phase)) *
				sin(wx * 2.1f - z * 5.1f - 3f * phase + 1.2f)
			val ripple = sin(wx * 11f + z * 8f + 3f * phase + 1.6f * sin(wx * 3.2f - z * 2.1f + phase))
			val tex = 0.65f * wave + 0.35f * ripple
			val mask = ((y - horizon) / (25f * screenHeight / 1080f)).coerceIn(0f, 1f)
			val amp = (5f + 8f * exp(-depth * 2f)) * mask
			r += tex * amp * 0.15f
			g += tex * amp * 0.55f
			b += tex * amp

			val shimmer = exp(-(((x - lightX) / ((180f + depth * 500f) * screenWidth / 1920f)).let { it * it })) * exp(-depth * 2.6f)
			val fleckBase = max(0f, sin(z * 13f + 1.7f * sin(wx * 8f + phase) - 3f * phase))
			var fleck = fleckBase
			repeat(5) { fleck *= fleckBase }
			r += shimmer * fleck * mask * 5f
			g += shimmer * fleck * mask * 22f
			b += shimmer * fleck * mask * 35f
		}

		val horizonLine = exp(-(((y - horizon) / (2f * screenHeight / 1080f)).let { it * it }))
		val halo = exp(-(((y - horizon) / (12f * screenHeight / 1080f)).let { it * it }))
		val lateral = 0.35f + 0.65f * exp(-(((x - lightX) / (1000f * screenWidth / 1920f)).let { it * it }))
		val horizonAmount = (horizonLine * 0.72f + halo * 0.22f) * lateral
		r += horizonAmount * 10f
		g += horizonAmount * 105f
		b += horizonAmount * 190f

		val vx = (x - screenWidth / 2f) / (1100f * screenWidth / 1920f)
		val vy = (y - screenHeight / 2f) / (850f * screenHeight / 1080f)
		val vignette = 1f - 0.30f * (vx * vx + vy * vy).coerceIn(0f, 1f)
		r *= vignette
		g *= vignette
		b *= vignette
		return argb(r, g, b)
	}

	private fun upscale(src: IntArray, sw: Int, sh: Int, dst: IntArray, dw: Int, dh: Int) {
		for (y in 0 until dh) {
			val sy = ((y + 0.5f) * sh / dh - 0.5f).coerceIn(0f, (sh - 1).toFloat())
			val y0 = sy.toInt()
			val y1 = (y0 + 1).coerceAtMost(sh - 1)
			val fy = sy - y0
			for (x in 0 until dw) {
				val sx = ((x + 0.5f) * sw / dw - 0.5f).coerceIn(0f, (sw - 1).toFloat())
				val x0 = sx.toInt()
				val x1 = (x0 + 1).coerceAtMost(sw - 1)
				val fx = sx - x0
				val c00 = src[y0 * sw + x0]
				val c10 = src[y0 * sw + x1]
				val c01 = src[y1 * sw + x0]
				val c11 = src[y1 * sw + x1]
				dst[y * dw + x] = mix(mix(c00, c10, fx), mix(c01, c11, fx), fy)
			}
		}
	}

	private fun mix(a: Int, b: Int, t: Float): Int {
		val ar = (a shr 16) and 0xFF
		val ag = (a shr 8) and 0xFF
		val ab = a and 0xFF
		val br = (b shr 16) and 0xFF
		val bg = (b shr 8) and 0xFF
		val bb = b and 0xFF
		val r = (ar + (br - ar) * t).toInt()
		val g = (ag + (bg - ag) * t).toInt()
		val bl = (ab + (bb - ab) * t).toInt()
		return (0xFF shl 24) or (r shl 16) or (g shl 8) or bl
	}

	private fun argb(r: Float, g: Float, b: Float): Int {
		val ri = r.toInt().coerceIn(0, 255)
		val gi = g.toInt().coerceIn(0, 255)
		val bi = b.toInt().coerceIn(0, 255)
		return (0xFF shl 24) or (ri shl 16) or (gi shl 8) or bi
	}
}
