package org.jellyfin.androidtv.betterfin.quality

object AutoQualityEngine {
	val LADDER_BPS = listOf(20_000_000, 10_000_000, 6_000_000, 4_000_000, 2_000_000)
	const val MINIMUM_BITRATE_BPS = 2_000_000
	const val PLACEHOLDER_BITRATE_BPS = 500_000
	const val INITIAL_BUFFER_STEP_DOWN_SECONDS = 12
	const val MIDPLAY_STALL_STEP_DOWN_SECONDS = 6
	const val STALL_WINDOW_SECONDS = 60

	fun usableBitrate(bitrateBps: Int): Int =
		if (bitrateBps >= PLACEHOLDER_BITRATE_BPS) bitrateBps else 0

	fun nextAutoQualityBitrate(currentBitrate: Int): Int {
		for (step in LADDER_BPS) {
			if (currentBitrate > step) return step
		}
		return LADDER_BPS.last()
	}

	fun highestLadderAtOrBelow(measuredBitrateBps: Int): Int {
		for (step in LADDER_BPS) {
			if (step <= measuredBitrateBps) return step
		}
		return MINIMUM_BITRATE_BPS
	}

	fun targetAutoQualityBitrate(currentBitrate: Int, measuredBitrateBps: Int): Int {
		val nextBitrate = nextAutoQualityBitrate(currentBitrate)
		if (measuredBitrateBps >= PLACEHOLDER_BITRATE_BPS && measuredBitrateBps < nextBitrate) {
			return maxOf(highestLadderAtOrBelow(measuredBitrateBps), MINIMUM_BITRATE_BPS)
		}
		return nextBitrate
	}

	fun currentPlayingBitrate(streamBitrate: Int, mediaBitrate: Int, sessionCap: Int): Int {
		var playing = usableBitrate(streamBitrate)
		if (playing <= 0) playing = usableBitrate(mediaBitrate)
		val cap = usableBitrate(sessionCap).takeIf { it > 0 } ?: sessionCap.takeIf { it > 0 } ?: 0
		if (playing > 0 && cap > 0 && cap < playing) return cap
		if (playing > 0) return playing
		if (cap > 0) return cap
		return 0
	}

	fun currentPlayingBitrateOrFallback(
		streamBitrate: Int,
		mediaBitrate: Int,
		sessionCap: Int,
		allowFallback: Boolean,
	): Int {
		val playing = currentPlayingBitrate(streamBitrate, mediaBitrate, sessionCap)
		if (playing > 0) return playing
		if (allowFallback) return LADDER_BPS.first()
		return 0
	}

	fun shouldStepDownForBuffering(
		playbackStarted: Boolean,
		bufferSeconds: Int,
		stallsInWindow: Int,
		streamBitrate: Int,
		reloading: Boolean,
	): Boolean {
		if (reloading) return false
		val usableStreamBitrate = usableBitrate(streamBitrate)
		if (usableStreamBitrate in 1 until MINIMUM_BITRATE_BPS) return false
		if (!playbackStarted && bufferSeconds >= INITIAL_BUFFER_STEP_DOWN_SECONDS) return true
		if (playbackStarted && bufferSeconds >= MIDPLAY_STALL_STEP_DOWN_SECONDS) return true
		if (playbackStarted && stallsInWindow >= 2) return true
		return false
	}

	fun countRecentStalls(stallTimesSeconds: List<Long>, nowSeconds: Long, windowSeconds: Int = STALL_WINDOW_SECONDS): Int =
		stallTimesSeconds.count { nowSeconds - it <= windowSeconds }

	fun isLocalServerUrl(serverUrl: String?): Boolean {
		if (serverUrl.isNullOrBlank()) return false
		var host = serverUrl.lowercase()
			.removePrefix("https://")
			.removePrefix("http://")
		host = host.substringBefore('/').substringBefore(':')
		if (host == "localhost" || host == "127.0.0.1" || host.endsWith(".local")) return true
		if (host.startsWith("192.168.") || host.startsWith("10.")) return true
		val secondOctet = host.removePrefix("172.").substringBefore('.').toIntOrNull()
		return host.startsWith("172.") && secondOctet != null && secondOctet in 16..31
	}

	fun autoQualityAllowed(
		enabled: Boolean,
		scopeRemoteOnly: Boolean,
		serverUrl: String?,
	): Boolean {
		if (!enabled) return false
		if (scopeRemoteOnly && isLocalServerUrl(serverUrl)) return false
		return true
	}
}
