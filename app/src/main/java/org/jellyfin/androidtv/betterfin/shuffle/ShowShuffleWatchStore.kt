package org.jellyfin.androidtv.betterfin.shuffle

import android.content.Context
import androidx.core.content.edit
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind

object ShowShuffleWatchFilter {
	fun shouldHide(
		episodeId: String?,
		seriesId: String?,
		resumeTicks: Long,
		shuffledEpisodes: Set<String>,
		shuffledSeries: Set<String>,
	): Boolean {
		val episodeKey = episodeId?.lowercase().orEmpty()
		if (episodeKey.isNotEmpty() && episodeKey in shuffledEpisodes) return true
		val seriesKey = seriesId?.lowercase().orEmpty()
		if (seriesKey.isEmpty() || seriesKey !in shuffledSeries) return false
		return resumeTicks <= 0L
	}

	fun finished(positionTicks: Long, runtimeTicks: Long): Boolean {
		if (runtimeTicks <= 0L) return false
		return positionTicks.toDouble() / runtimeTicks.toDouble() >= 0.9
	}
}

class ShowShuffleWatchStore(context: Context) {
	private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

	fun recordStarted(episodeId: String, seriesId: String?) {
		if (episodeId.isBlank()) return
		val episodes = shuffledEpisodes().toMutableSet()
		episodes += episodeId.lowercase()
		val series = shuffledSeries().toMutableSet()
		if (!seriesId.isNullOrBlank()) series += seriesId.lowercase()
		prefs.edit {
			putStringSet(KEY_EPISODES, episodes)
			putStringSet(KEY_SERIES, series)
		}
	}

	fun noteNormalPlayback(episodeId: String?, seriesId: String?) {
		val episodes = shuffledEpisodes().toMutableSet()
		val series = shuffledSeries().toMutableSet()
		var changed = false
		if (!episodeId.isNullOrBlank() && episodes.remove(episodeId.lowercase())) changed = true
		if (!seriesId.isNullOrBlank() && series.remove(seriesId.lowercase())) changed = true
		if (!changed) return
		prefs.edit {
			putStringSet(KEY_EPISODES, episodes)
			putStringSet(KEY_SERIES, series)
		}
	}

	fun filterContinueWatching(items: List<BaseItemDto>): List<BaseItemDto> {
		val episodes = shuffledEpisodes()
		val series = shuffledSeries()
		if (episodes.isEmpty() && series.isEmpty()) return items
		return items.filterNot { item ->
			ShowShuffleWatchFilter.shouldHide(
				episodeId = item.id.toString(),
				seriesId = item.seriesId?.toString() ?: if (item.type == BaseItemKind.SERIES) item.id.toString() else null,
				resumeTicks = item.userData?.playbackPositionTicks ?: 0L,
				shuffledEpisodes = episodes,
				shuffledSeries = series,
			)
		}
	}

	fun saveLocalResume(episodeId: String, positionTicks: Long) {
		if (episodeId.isBlank()) return
		prefs.edit {
			if (positionTicks > MIN_RESUME_TICKS) putLong(resumeKey(episodeId), positionTicks)
			else remove(resumeKey(episodeId))
		}
	}

	fun localResumeMs(episodeId: String): Long {
		val ticks = prefs.getLong(resumeKey(episodeId), 0L)
		return if (ticks > 0L) ticks / 10_000L else 0L
	}

	fun clearLocalResume(episodeId: String) {
		saveLocalResume(episodeId, 0L)
	}

	private fun shuffledEpisodes(): Set<String> =
		prefs.getStringSet(KEY_EPISODES, emptySet()).orEmpty().map { it.lowercase() }.toSet()

	private fun shuffledSeries(): Set<String> =
		prefs.getStringSet(KEY_SERIES, emptySet()).orEmpty().map { it.lowercase() }.toSet()

	private fun resumeKey(episodeId: String) = "resume_${episodeId.lowercase()}"

	companion object {
		const val PREFS_NAME = "betterfin_show_shuffle_watch"
		private const val KEY_EPISODES = "episodes"
		private const val KEY_SERIES = "series"
		private const val MIN_RESUME_TICKS = 50_000_000L
	}
}
