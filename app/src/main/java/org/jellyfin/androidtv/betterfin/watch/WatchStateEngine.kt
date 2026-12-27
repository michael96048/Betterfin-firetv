package org.jellyfin.androidtv.betterfin.watch

data class WatchEpisode(
	val id: String,
	val seasonNumber: Int?,
	val episodeNumber: Int?,
	val played: Boolean,
	val playbackPositionTicks: Long,
)

data class EpisodeJump(
	val shouldPrompt: Boolean,
	val direction: String,
	val distance: Int,
	val anchorIndex: Int,
	val selectedIndex: Int,
)

object WatchStateEngine {
	fun isSpecialEpisode(seasonNumber: Int?): Boolean = seasonNumber == 0

	fun episodeSortValue(episode: WatchEpisode): Int =
		((episode.seasonNumber ?: 0) * 10_000) + (episode.episodeNumber ?: 0)

	fun orderedRegularEpisodes(episodes: List<WatchEpisode>): List<WatchEpisode> =
		episodes.filterNot { isSpecialEpisode(it.seasonNumber) }
			.sortedWith(compareBy({ it.seasonNumber ?: 0 }, { it.episodeNumber ?: 0 }))

	fun findContinueAnchorIndex(ordered: List<WatchEpisode>): Int {
		if (ordered.isEmpty()) return -1
		ordered.forEachIndexed { index, episode ->
			if (episode.playbackPositionTicks > 0L) return index
		}
		val lastPlayed = ordered.indexOfLast { it.played }
		if (lastPlayed >= 0 && lastPlayed + 1 < ordered.size) return lastPlayed + 1
		if (lastPlayed == -1) return 0
		return lastPlayed
	}

	fun detectEpisodeJump(ordered: List<WatchEpisode>, selectedEpisodeId: String): EpisodeJump {
		val selectedIndex = ordered.indexOfFirst { it.id.equals(selectedEpisodeId, ignoreCase = true) }
		val anchorIndex = findContinueAnchorIndex(ordered)
		if (selectedIndex < 0 || anchorIndex < 0 || selectedIndex == anchorIndex) {
			return EpisodeJump(false, "", 0, anchorIndex, selectedIndex)
		}
		val distance = kotlin.math.abs(selectedIndex - anchorIndex)
		if (distance < 2) {
			return EpisodeJump(false, "", distance, anchorIndex, selectedIndex)
		}
		return EpisodeJump(
			shouldPrompt = true,
			direction = if (selectedIndex > anchorIndex) "forward" else "backward",
			distance = distance,
			anchorIndex = anchorIndex,
			selectedIndex = selectedIndex,
		)
	}

	fun episodesNeedingPlayedMark(ordered: List<WatchEpisode>, selectedIndex: Int): List<String> {
		if (selectedIndex <= 0) return emptyList()
		return ordered.take(selectedIndex).filterNot { it.played }.map { it.id }
	}

	fun episodeIdsFromInclusive(ordered: List<WatchEpisode>, selectedIndex: Int): List<String> {
		if (selectedIndex < 0) return emptyList()
		return ordered.drop(selectedIndex).map { it.id }
	}
}
