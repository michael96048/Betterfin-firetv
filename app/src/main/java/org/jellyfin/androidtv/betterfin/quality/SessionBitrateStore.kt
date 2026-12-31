package org.jellyfin.androidtv.betterfin.quality

/**
 * Session-only bitrate cap. Permanent [org.jellyfin.androidtv.preference.UserPreferences.maxBitrate]
 * is never written here.
 */
object SessionBitrateStore {
	@Volatile
	var sessionMaxBitrateBps: Int? = null
		private set

	fun apply(configuredBps: Int): Int {
		val session = sessionMaxBitrateBps
		val capped = if (session == null) configuredBps else minOf(configuredBps, session)
		return org.jellyfin.androidtv.betterfin.bandwidth.LowBandwidthStore.applyBitrate(capped)
	}

	fun stepDown(currentPlayingBps: Int, measuredBitrateBps: Int = 0): Int {
		val current = if (currentPlayingBps > 0) currentPlayingBps else AutoQualityEngine.LADDER_BPS.first()
		val next = AutoQualityEngine.targetAutoQualityBitrate(current, measuredBitrateBps)
		sessionMaxBitrateBps = next
		return next
	}

	fun reset() {
		sessionMaxBitrateBps = null
	}
}
