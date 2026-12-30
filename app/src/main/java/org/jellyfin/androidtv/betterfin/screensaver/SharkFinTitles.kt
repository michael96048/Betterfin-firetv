package org.jellyfin.androidtv.betterfin.screensaver

import kotlin.random.Random

object SharkFinTitles {
	const val DISPLAY_COUNT = SharkFinLook.DISPLAY_COUNT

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
		"Glass Harbor",
		"Winter Channel",
		"Amber Shoal",
		"Distant Pier",
	)

	fun choose(cachedNames: List<String>): List<String> {
		val unique = cachedNames
			.map { it.trim() }
			.filter { it.isNotEmpty() }
			.distinct()
		if (unique.isEmpty()) return fallback
		if (unique.size >= DISPLAY_COUNT) return unique
		val padded = unique.toMutableList()
		for (title in fallback) {
			if (padded.size >= DISPLAY_COUNT) break
			if (title !in padded) padded += title
		}
		return padded
	}
}

class SharkFinTitlePool(
	titles: List<String>,
	private val random: Random = Random.Default,
) {
	private val source = titles.ifEmpty { SharkFinTitles.fallback }.distinct()
	private val deck = ArrayDeque<String>()

	fun next(visible: Set<String>): String? {
		repeat(2) {
			if (deck.isEmpty()) reshuffle()
			val index = deck.indexOfFirst { it !in visible }
			if (index >= 0) return deck.removeAt(index)
			deck.clear()
		}
		return source.firstOrNull { it !in visible }
	}

	private fun reshuffle() {
		deck.clear()
		deck.addAll(source.shuffled(random))
	}
}
