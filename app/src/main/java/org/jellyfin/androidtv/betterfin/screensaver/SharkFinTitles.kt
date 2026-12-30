package org.jellyfin.androidtv.betterfin.screensaver

object SharkFinTitles {
	const val DISPLAY_COUNT = 12

	val fallback: List<String> = listOf(
		"Harbor Lights",
		"Northbound",
		"The Quiet Reef",
		"Evening Tide",
		"Signal Fire",
		"Blue Meridian",
		"Last Ferry",
		"Open Water",
		"Cedar Lane",
		"Midnight Atlas",
		"Copper Sky",
		"Second Wind",
	)

	fun choose(cachedNames: List<String>): List<String> {
		val unique = cachedNames
			.map { it.trim() }
			.filter { it.isNotEmpty() }
			.distinct()
		if (unique.isEmpty()) return fallback
		if (unique.size >= DISPLAY_COUNT) return unique.shuffled().take(DISPLAY_COUNT)
		val padded = unique.toMutableList()
		for (title in fallback) {
			if (padded.size >= DISPLAY_COUNT) break
			if (title !in padded) padded += title
		}
		return padded
	}
}
