package org.jellyfin.androidtv.betterfin.bandwidth

object LowBandwidthStore {
	const val DEFAULT_MAX_BITRATE_BPS = 1_500_000
	const val IMAGE_MAX_WIDTH = 320

	@Volatile
	var active: Boolean = false

	@Volatile
	var maxBitrateBps: Int = DEFAULT_MAX_BITRATE_BPS

	fun applyBitrate(configuredBps: Int): Int {
		if (!active) return configuredBps
		return minOf(configuredBps, maxBitrateBps)
	}

	fun applyImageWidth(requestedWidth: Int): Int {
		if (!active) return requestedWidth
		return minOf(requestedWidth, IMAGE_MAX_WIDTH)
	}
}
