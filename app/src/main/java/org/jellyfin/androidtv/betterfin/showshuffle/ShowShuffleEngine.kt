package org.jellyfin.androidtv.betterfin.showshuffle

import org.jellyfin.androidtv.betterfin.BetterfinConstants
import kotlin.random.Random

data class ShuffleEpisode(
	val id: String,
	val seriesId: String,
	val seasonNumber: Int?,
	val lastPlayedEpochSeconds: Long,
)

/**
 * Fair per-show shuffle: every series has equal odds of being chosen next,
 * regardless of episode count. Specials (season 0) are skipped. Episodes played
 * in the last 30 days are avoided, with a least-recently-played fallback so a
 * fully watched show stays in rotation.
 */
object ShowShuffleEngine {
	fun uniqueIds(ids: Iterable<String?>): List<String> {
		val unique = mutableListOf<String>()
		val seen = mutableSetOf<String>()
		for (id in ids) {
			val value = id?.trim().orEmpty()
			if (value.isEmpty()) continue
			val key = value.lowercase()
			if (!seen.add(key)) continue
			unique += value
		}
		return unique
	}

	fun parseIdList(raw: String?): List<String> {
		if (raw.isNullOrBlank()) return emptyList()
		val trimmed = raw.trim()
		if (trimmed.startsWith("[")) {
			val inner = trimmed.removePrefix("[").removeSuffix("]")
			if (inner.isBlank()) return emptyList()
			return uniqueIds(
				inner.split(',').map { token ->
					token.trim().trim('"').trim('\'')
				}
			)
		}
		return uniqueIds(trimmed.split(',', ';', ' '))
	}

	fun encodeIdList(ids: Iterable<String?>): String =
		uniqueIds(ids).joinToString(separator = ",", prefix = "[", postfix = "]") { "\"$it\"" }

	fun seriesIdFromPlaylistItem(type: String?, id: String?, seriesId: String?): String? {
		val kind = type?.lowercase().orEmpty()
		return when (kind) {
			"series" -> id?.takeIf { it.isNotBlank() }
			"episode" -> seriesId?.takeIf { it.isNotBlank() }
			else -> null
		}
	}

	fun mergeSeriesIds(primary: Iterable<String?>, extra: Iterable<String?>): List<String> =
		uniqueIds(primary + extra)

	fun isSpecialEpisode(seasonNumber: Int?): Boolean = seasonNumber == 0

	fun wasPlayedWithinDays(lastPlayedEpochSeconds: Long, days: Int, nowEpochSeconds: Long): Boolean {
		if (lastPlayedEpochSeconds <= 0L) return false
		return (nowEpochSeconds - lastPlayedEpochSeconds) < days * 86_400L
	}

	fun eligibleEpisodesForShow(
		episodes: List<ShuffleEpisode>,
		nowEpochSeconds: Long,
		cooldownDays: Int = BetterfinConstants.RECENTLY_PLAYED_COOLDOWN_DAYS,
	): List<ShuffleEpisode> {
		val regular = episodes.filter { !isSpecialEpisode(it.seasonNumber) && it.id.isNotBlank() }
		if (regular.isEmpty()) return emptyList()

		val cooled = regular.filterNot { wasPlayedWithinDays(it.lastPlayedEpochSeconds, cooldownDays, nowEpochSeconds) }
		if (cooled.isNotEmpty()) return cooled

		return regular
			.sortedBy { it.lastPlayedEpochSeconds }
			.take(BetterfinConstants.LEAST_RECENTLY_PLAYED_FALLBACK)
	}

	fun buildFairShowQueue(
		seriesEpisodes: Map<String, List<ShuffleEpisode>>,
		nowEpochSeconds: Long,
		random: Random = Random.Default,
		maxQueueEpisodes: Int = BetterfinConstants.MAX_QUEUE_EPISODES,
	): List<ShuffleEpisode> {
		val seriesIds = mutableListOf<String>()
		val pools = mutableMapOf<String, List<ShuffleEpisode>>()
		val decks = mutableMapOf<String, ArrayDeque<ShuffleEpisode>>()

		for ((seriesId, episodes) in seriesEpisodes) {
			val eligible = eligibleEpisodesForShow(episodes, nowEpochSeconds)
			if (eligible.isEmpty()) continue
			seriesIds += seriesId
			pools[seriesId] = eligible
			decks[seriesId] = ArrayDeque(eligible.shuffled(random))
		}

		if (seriesIds.isEmpty()) return emptyList()

		val queue = mutableListOf<ShuffleEpisode>()
		var lastSeries: String? = null
		var emptyPasses = 0

		while (queue.size < maxQueueEpisodes) {
			val available = seriesIds.filter { pools[it].orEmpty().isNotEmpty() }
			if (available.isEmpty()) break

			val candidates = if (lastSeries != null && available.size > 1) {
				available.filterNot { it.equals(lastSeries, ignoreCase = true) }.ifEmpty { available }
			} else {
				available
			}

			val pick = candidates[random.nextInt(candidates.size)]
			var deck = decks[pick]
			if (deck.isNullOrEmpty()) {
				deck = ArrayDeque(pools[pick].orEmpty().shuffled(random))
				decks[pick] = deck
			}

			val episode = deck.removeFirstOrNull()
			if (episode != null) {
				queue += episode
				lastSeries = pick
				emptyPasses = 0
			} else {
				emptyPasses++
				if (emptyPasses >= available.size) break
			}
		}

		return queue
	}

	fun spreadSeriesEpisodes(episodes: List<ShuffleEpisode>): List<ShuffleEpisode> {
		if (episodes.size < 3) return episodes
		val remaining = episodes.toMutableList()
		val result = mutableListOf<ShuffleEpisode>()
		while (remaining.isNotEmpty()) {
			var pickIndex = 0
			if (result.isNotEmpty()) {
				val lastSeries = result.last().seriesId
				if (lastSeries.isNotBlank() && remaining[0].seriesId.equals(lastSeries, ignoreCase = true)) {
					val alternate = remaining.indexOfFirst { !it.seriesId.equals(lastSeries, ignoreCase = true) }
					if (alternate >= 0) pickIndex = alternate
				}
			}
			result += remaining.removeAt(pickIndex)
		}
		return result
	}
}
