package org.jellyfin.androidtv.betterfin.screensaver

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Layout, color, and timing values taken from the approved screensaver preview.
 * Positions are authored at 1920x1080 and scale with the screen.
 */
object SharkFinLook {
	const val REF_WIDTH = 1920f
	const val REF_HEIGHT = 1080f
	const val HORIZON = 145f
	const val DRIFT_PERIOD = 24f
	const val TAU = (PI * 2.0).toFloat()
	const val DISPLAY_COUNT = 12
	const val FIN_ASPECT = 414f / 784f
	const val FIN_ANCHOR = 0.985f
	const val TITLE_COLOR = 0xFFA0CAEF.toInt()
	const val TITLE_BRIGHT = 0xFFEBF8FF.toInt()
	const val CAPTION_COLOR = 0xFF73CFFF.toInt()
	const val GLOW_COLOR = 0xFF0091FF.toInt()
	const val SHADOW_COLOR = 0xFF000512.toInt()
	const val REFLECTION_COLOR = 0xFF4B9BDC.toInt()
	const val WAKE_COLOR = 0xFF41AFFA.toInt()
	const val RING_COLOR = 0xFF23A5FF.toInt()

	val anchors: List<Pair<Float, Float>> = listOf(
		300f to 225f,
		730f to 207f,
		1160f to 226f,
		1620f to 212f,
		1280f to 365f,
		650f to 460f,
		1640f to 475f,
		185f to 565f,
		1280f to 730f,
		365f to 815f,
		850f to 985f,
		1635f to 970f,
	)

	// Star field from the preview renderer seed.
	val stars: FloatArray = floatArrayOf(
		1810.6677f, 72.9386f, 1.4786f, 0.5079f,
		1166.1232f, 55.8138f, 1.3217f, 1.0966f,
		1673.5397f, 77.0806f, 1.4120f, 2.9980f,
		826.5529f, 108.1962f, 1.4857f, 2.3231f,
		1860.3511f, 125.9864f, 0.7599f, 3.8255f,
		1353.3403f, 127.7361f, 1.1991f, 0.8382f,
		955.9058f, 70.6897f, 1.0502f, 6.0230f,
		671.8798f, 36.4189f, 1.0699f, 4.0286f,
		1803.0855f, 81.9160f, 0.8411f, 5.8419f,
		944.1125f, 93.8267f, 1.0284f, 1.3633f,
		1329.6999f, 105.8701f, 0.7717f, 2.8897f,
		694.6849f, 29.6827f, 0.7992f, 6.0476f,
		1697.7083f, 56.5511f, 1.2655f, 0.2637f,
		1756.9098f, 76.2207f, 1.3382f, 1.7338f,
		722.1577f, 52.2016f, 1.4752f, 2.6984f,
		959.4101f, 129.4093f, 1.4129f, 2.4819f,
		590.1272f, 110.4951f, 0.6967f, 2.4642f,
		1682.7529f, 124.5406f, 0.8101f, 0.4946f,
		1512.4368f, 86.9658f, 0.8138f, 3.1786f,
		137.1230f, 96.9111f, 1.0741f, 4.4274f,
		169.2852f, 89.8915f, 0.9333f, 3.1372f,
		644.1264f, 88.5290f, 1.1114f, 3.8774f,
		121.6889f, 36.5930f, 0.6647f, 2.4083f,
		923.5363f, 22.2674f, 1.2008f, 3.0622f,
		960.6330f, 83.8782f, 1.4414f, 3.6999f,
		179.4865f, 26.6016f, 1.2245f, 2.0271f,
		1450.1515f, 72.8511f, 0.9417f, 4.6461f,
		351.3231f, 44.1712f, 0.8627f, 2.6095f,
		1741.6586f, 111.1925f, 1.3394f, 3.9656f,
		15.7705f, 44.3389f, 1.0516f, 5.6452f,
		698.4546f, 77.9211f, 1.3637f, 2.1451f,
		1436.3037f, 83.5685f, 1.0728f, 3.9571f,
		930.9215f, 22.3475f, 1.4072f, 6.0930f,
		1599.6742f, 52.9316f, 1.1705f, 4.8428f,
		119.5150f, 108.2596f, 0.6764f, 5.9051f,
		463.6061f, 130.3190f, 0.8089f, 3.3639f,
		1596.4285f, 133.4179f, 1.2351f, 5.2447f,
		752.2294f, 103.3410f, 0.9462f, 5.8424f,
		1485.1258f, 56.1847f, 1.3058f, 0.4179f,
		1776.1466f, 96.0270f, 0.8945f, 4.0649f,
		1505.8100f, 87.7960f, 1.3979f, 2.6098f,
		614.4205f, 55.1111f, 0.8536f, 3.0101f,
		1454.2097f, 119.0698f, 1.1695f, 4.9370f,
		1862.5364f, 91.7827f, 0.6762f, 3.9307f,
		38.0595f, 94.0638f, 1.4986f, 3.0699f,
		1791.3955f, 10.4870f, 1.4686f, 1.0580f,
		1611.8838f, 45.8829f, 0.9539f, 0.8329f,
		71.8702f, 103.5286f, 1.2715f, 0.7760f,
		1195.3337f, 40.7107f, 1.4070f, 0.8431f,
		1128.4184f, 121.0034f, 1.0846f, 4.2151f,
		1555.9233f, 97.7836f, 1.3424f, 1.4065f,
		1747.6451f, 71.9771f, 1.4240f, 4.3898f,
		1409.4326f, 128.7739f, 0.6952f, 5.4692f,
		561.3373f, 112.3025f, 0.8015f, 2.9444f,
		267.3116f, 110.2787f, 0.8634f, 2.9735f,
		1527.2606f, 55.1627f, 1.3969f, 3.2078f,
		1811.1140f, 105.9752f, 1.4943f, 4.4775f,
		600.3973f, 75.3248f, 1.4464f, 5.8092f,
		481.1715f, 40.5111f, 0.8274f, 3.9301f,
		373.3507f, 97.5687f, 0.8878f, 5.2642f,
		472.9142f, 125.6659f, 0.8983f, 0.2189f,
		310.7456f, 111.6516f, 0.7533f, 1.5756f,
		1911.1092f, 60.9520f, 1.1785f, 3.4228f,
		899.8850f, 121.9702f, 0.6328f, 2.3933f,
		866.5496f, 94.9642f, 1.2556f, 0.0205f,
		187.9109f, 38.3204f, 0.9006f, 4.8238f,
		1425.4419f, 125.7698f, 0.9616f, 2.6340f,
		271.8853f, 121.6634f, 1.4086f, 6.0058f,
		1408.7220f, 120.0254f, 1.1102f, 5.2738f,
		626.1534f, 104.1704f, 1.2828f, 3.8845f,
		1611.5723f, 93.8749f, 0.8242f, 0.3240f,
		625.6071f, 32.8044f, 1.4146f, 3.3498f,
		1401.0736f, 125.4857f, 1.3116f, 5.4434f,
		1076.4463f, 104.3818f, 1.4603f, 2.7624f,
		1345.9810f, 129.0253f, 0.8172f, 0.4528f,
		923.0539f, 121.0864f, 1.0701f, 1.2960f,
		1891.2275f, 67.8611f, 0.9936f, 0.4604f,
		826.2901f, 132.3148f, 0.9903f, 4.8862f,
		1782.1904f, 8.3049f, 1.2229f, 0.8958f,
		976.6149f, 116.3783f, 0.9222f, 4.5225f,
		548.9081f, 83.8034f, 1.2590f, 3.3945f,
		622.8627f, 101.9458f, 0.7242f, 2.0736f,
		1510.0585f, 71.6305f, 0.6846f, 4.2605f,
		1757.5184f, 29.7946f, 1.4268f, 0.0279f,
		1832.4231f, 85.3710f, 0.8323f, 1.0336f,
		839.1746f, 62.8706f, 1.0556f, 3.2497f,
		166.6136f, 39.5409f, 0.7306f, 5.1512f,
		289.7244f, 92.6652f, 0.6796f, 4.1034f,
		834.7371f, 71.8719f, 1.2734f, 1.9482f,
		1335.8178f, 124.0697f, 1.2629f, 3.7662f,
		1325.2334f, 121.3456f, 0.6226f, 6.2482f,
		897.4347f, 121.5424f, 0.6520f, 1.7822f,
		1070.9793f, 80.2466f, 1.4458f, 1.9839f,
		457.8141f, 88.5649f, 0.7464f, 5.7350f,
		446.9511f, 8.4387f, 1.1639f, 1.4259f,
	)

	fun scaleX(width: Float): Float = width / REF_WIDTH

	fun scaleY(height: Float): Float = height / REF_HEIGHT

	fun horizonY(height: Float): Float = HORIZON * scaleY(height)

	fun finWidth(y: Float, height: Float): Float {
		val yRef = y / scaleY(height)
		val depth = ((yRef - 190f) / (1026f - 190f)).coerceIn(0f, 1f)
		val scale = 0.6f + 0.4f * depth
		return 210f * scale * scaleY(height)
	}

	fun finHeight(finWidth: Float): Float = finWidth * FIN_ASPECT

	fun finDraw(simulation: SharkFinSimulation): FinDraw {
		val floor = if (simulation.turning) SharkFinSimulation.TURN_NARROW else SharkFinRoutes.WIDTH_FLOOR
		return FinDraw(
			squash = simulation.widthScale.coerceAtLeast(floor),
			mirrored = simulation.mirroredFin(),
			spriteCount = 1,
		)
	}

	fun depth(y: Float, height: Float): Float {
		val horizon = horizonY(height)
		return ((y - horizon) / (height - horizon)).coerceIn(0f, 1f)
	}

	fun titleSize(y: Float, height: Float): Float {
		val yRef = y / scaleY(height)
		return sampleDepth(yRef, SIZE_BY_Y) * scaleY(height)
	}

	fun titleOpacity(y: Float, height: Float): Float {
		val yRef = y / scaleY(height)
		return sampleDepth(yRef, OPACITY_BY_Y)
	}

	fun highlightSize(baseSize: Float, height: Float): Float {
		return maxOf(baseSize * 1.38f, 54f * scaleY(height))
	}

	fun titleScale(highlight: Float, baseSize: Float, height: Float, maxScale: Float = 99f): Float {
		val target = minOf(highlightSize(baseSize, height) / baseSize.coerceAtLeast(1f), maxScale.coerceAtLeast(1f))
		return 1f + highlight.coerceIn(0f, 1f) * (target - 1f)
	}

	fun titleCopies(): Int = 1

	const val FIN_TITLE_GAP = 36f

	private fun sampleDepth(y: Float, samples: FloatArray): Float {
		if (y <= samples[0]) return samples[1]
		if (y >= samples[samples.size - 2]) return samples[samples.size - 1]
		var index = 0
		while (index + 2 < samples.size - 2 && samples[index + 2] < y) index += 2
		val y0 = samples[index]
		val v0 = samples[index + 1]
		val y1 = samples[index + 2]
		val v1 = samples[index + 3]
		val span = (y1 - y0).coerceAtLeast(0.001f)
		val t = ((y - y0) / span).coerceIn(0f, 1f)
		return v0 + (v1 - v0) * t
	}

	// Non-target preview titles: y, then size or opacity.
	private val SIZE_BY_Y = floatArrayOf(
		207f, 25f,
		226f, 28f,
		365f, 32f,
		475f, 37f,
		565f, 34f,
		815f, 39f,
		985f, 43f,
	)
	private val OPACITY_BY_Y = floatArrayOf(
		207f, 0.40f,
		226f, 0.46f,
		365f, 0.53f,
		475f, 0.62f,
		565f, 0.56f,
		815f, 0.64f,
		985f, 0.66f,
	)

	fun drift(time: Float, width: Float, height: Float): Pair<Float, Float> {
		val phase = TAU * time / DRIFT_PERIOD
		val dx = 22f * sin(phase) * scaleX(width)
		val dy = 10f * (1f - cos(phase)) * scaleY(height)
		return dx to dy
	}

	fun titleOffset(index: Int, time: Float, width: Float, height: Float): Pair<Float, Float> {
		val phase = TAU * time / DRIFT_PERIOD
		val titlePhase = index * 1.713f
		val (dx, dy) = drift(time, width, height)
		val x = dx + 9f * sin(phase + titlePhase) * scaleX(width)
		val y = dy + (5f * sin(3f * phase + titlePhase) + 3f * sin(2f * phase + titlePhase * 0.7f)) * scaleY(height)
		return x to y
	}

	fun smoothstep(edge0: Float, edge1: Float, value: Float): Float {
		val x = ((value - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
		return x * x * (3f - 2f * x)
	}
}

data class FinDraw(
	val squash: Float,
	val mirrored: Boolean,
	val spriteCount: Int,
)
