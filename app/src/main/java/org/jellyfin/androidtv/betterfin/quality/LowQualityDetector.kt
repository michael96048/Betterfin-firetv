package org.jellyfin.androidtv.betterfin.quality

import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.MediaStreamType

object LowQualityDetector {
	private val tokens = listOf(
		"HDCAM", "HD-CAM", "CAMRIP", "HDTS", "HD-TS", "TELESYNC", "TELECINE",
		"DVDSCR", "BDSCR", "WEB-SCR", "WORKPRINT", "SCREENER", "CAM", "TS", "TC", "WP", "R5",
	)

	fun isLowQualityCamMovie(item: BaseItemDto): Boolean {
		if (item.type != BaseItemKind.MOVIE) return false
		return qualitySignals(item).any(::containsLowQualityToken)
	}

	fun containsLowQualityToken(value: String?): Boolean {
		if (value.isNullOrBlank()) return false
		val withoutExtension = value.replace(Regex("""\.(ts|m2ts|mts)$""", RegexOption.IGNORE_CASE), "")
		return tokens.any { token ->
			Regex("""(^|[^A-Za-z0-9])${Regex.escape(token)}([^A-Za-z0-9]|$)""", RegexOption.IGNORE_CASE)
				.containsMatchIn(withoutExtension)
		}
	}

	private fun qualitySignals(item: BaseItemDto): List<String> {
		val signals = mutableListOf<String>()
		item.path?.let(signals::add)
		item.mediaSources.orEmpty().forEach { source ->
			source.name?.let(signals::add)
			source.path?.let(signals::add)
			source.mediaStreams.orEmpty()
				.filter { it.type == MediaStreamType.VIDEO }
				.mapNotNull { it.displayTitle }
				.forEach(signals::add)
		}
		item.mediaStreams.orEmpty()
			.filter { it.type == MediaStreamType.VIDEO }
			.mapNotNull { it.displayTitle }
			.forEach(signals::add)
		return signals
	}
}
