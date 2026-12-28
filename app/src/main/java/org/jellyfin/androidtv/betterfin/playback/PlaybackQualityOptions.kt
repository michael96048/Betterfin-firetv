package org.jellyfin.androidtv.betterfin.playback

data class PlaybackQualityChoice(
	val id: String,
	val label: String,
	val maxBitrate: String,
	val enableAutoQuality: Boolean,
)

object PlaybackQualityOptions {
	const val AUTO = "auto"
	const val ORIGINAL = "original"
	const val P1080 = "1080p"
	const val P720 = "720p"
	const val P480 = "480p"

	val choices = listOf(
		PlaybackQualityChoice(AUTO, "Auto", "100", enableAutoQuality = true),
		PlaybackQualityChoice(ORIGINAL, "Original", "200", enableAutoQuality = false),
		PlaybackQualityChoice(P1080, "1080p", "10", enableAutoQuality = false),
		PlaybackQualityChoice(P720, "720p", "4", enableAutoQuality = false),
		PlaybackQualityChoice(P480, "480p", "2", enableAutoQuality = false),
	)

	fun matchCurrent(maxBitrate: String, autoQualityEnabled: Boolean): String {
		if (autoQualityEnabled && (maxBitrate == "100" || maxBitrate == AUTO)) return AUTO
		return choices.firstOrNull { it.id != AUTO && it.maxBitrate == maxBitrate }?.id
			?: if (maxBitrate.toDoubleOrNull()?.let { it >= ORIGINAL_BITRATE_MBPS } == true) ORIGINAL else AUTO
	}

	private const val ORIGINAL_BITRATE_MBPS = 100.0
}
