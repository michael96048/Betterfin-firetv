package org.jellyfin.androidtv.betterfin.shuffle

import android.content.Context
import androidx.core.content.edit
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.UserItemDataDto
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

object ShowShuffleWatchFilter {
	fun shouldHide(
		episodeId: String?,
		seriesId: String?,
		resumeTicks: Long,
		shuffledEpisodes: Set<String>,
		shuffledSeries: Set<String>,
		snapshotTicks: Long? = null,
	): Boolean {
		val episodeKey = episodeId?.lowercase().orEmpty()
		if (episodeKey.isNotEmpty() && episodeKey in shuffledEpisodes) {
			return snapshotTicks == null || resumeTicks == snapshotTicks
		}
		val seriesKey = seriesId?.lowercase().orEmpty()
		if (seriesKey.isEmpty() || seriesKey !in shuffledSeries) return false
		return resumeTicks <= 0L
	}

	fun finished(positionTicks: Long, runtimeTicks: Long): Boolean {
		if (runtimeTicks <= 0L) return false
		return positionTicks.toDouble() / runtimeTicks.toDouble() >= 0.9
	}
}

data class ShuffleResumePoint(
	val episodeId: String,
	val positionTicks: Long,
)

data class ShuffleWatchSnapshot(
	val played: Boolean,
	val playCount: Int,
	val lastPlayedDate: LocalDateTime?,
	val playbackPositionTicks: Long,
)

object ShowShuffleStopState {
	fun afterStop(before: ShuffleWatchSnapshot, finished: Boolean): ShuffleWatchSnapshot =
		if (finished) before.copy(played = true) else before
}

class ShowShuffleWatchStore(context: Context) {
	private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
	private val stoppedEpisodes = mutableSetOf<String>()

	fun saveWatchSnapshot(episodeId: String, userData: UserItemDataDto?) {
		if (episodeId.isBlank() || userData == null) return
		prefs.edit {
			putBoolean(playedKey(episodeId), userData.played)
			putInt(playCountKey(episodeId), userData.playCount)
			putLong(positionKey(episodeId), userData.playbackPositionTicks)
			val playedAt = userData.lastPlayedDate
			if (playedAt != null) putString(lastPlayedKey(episodeId), playedAt.format(DateTimeFormatter.ISO_LOCAL_DATE_TIME))
			else remove(lastPlayedKey(episodeId))
		}
	}

	fun markShuffleStopped(episodeId: String) {
		if (episodeId.isBlank()) return
		stoppedEpisodes += episodeId.lowercase()
	}

	fun clearShuffleStopped(episodeId: String) {
		stoppedEpisodes -= episodeId.lowercase()
	}

	fun shuffleStopped(episodeId: String): Boolean = episodeId.lowercase() in stoppedEpisodes

	fun watchSnapshot(episodeId: String): ShuffleWatchSnapshot? {
		if (episodeId.isBlank() || !prefs.contains(playedKey(episodeId))) return null
		val lastPlayed = prefs.getString(lastPlayedKey(episodeId), null)?.let { raw ->
			runCatching { LocalDateTime.parse(raw, DateTimeFormatter.ISO_LOCAL_DATE_TIME) }.getOrNull()
		}
		return ShuffleWatchSnapshot(
			played = prefs.getBoolean(playedKey(episodeId), false),
			playCount = prefs.getInt(playCountKey(episodeId), 0),
			lastPlayedDate = lastPlayed,
			playbackPositionTicks = prefs.getLong(positionKey(episodeId), 0L),
		)
	}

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
				snapshotTicks = watchSnapshot(item.id.toString())?.playbackPositionTicks,
			)
		}
	}

	fun saveLocalResume(episodeId: String, positionTicks: Long) {
		if (episodeId.isBlank()) return
		val existing = prefs.getLong(resumeKey(episodeId), 0L)
		// An earlier landing, such as a start at 0, must not replace a later resume point.
		if (shouldKeepExistingResume(existing, positionTicks)) return
		prefs.edit {
			if (positionTicks > MIN_RESUME_TICKS) putLong(resumeKey(episodeId), positionTicks)
			else if (existing <= MIN_RESUME_TICKS) remove(resumeKey(episodeId))
		}
	}

	fun rememberActiveShuffle(playlistId: String, episodeId: String) {
		if (playlistId.isBlank() || episodeId.isBlank()) return
		prefs.edit {
			putString(KEY_ACTIVE_PLAYLIST, playlistId)
			putString(KEY_ACTIVE_EPISODE, episodeId)
		}
	}

	fun activeShufflePlaylist(): String? = prefs.getString(KEY_ACTIVE_PLAYLIST, null)?.takeIf { it.isNotBlank() }

	fun activeShuffleEpisode(): String? = prefs.getString(KEY_ACTIVE_EPISODE, null)?.takeIf { it.isNotBlank() }

	fun clearActiveShuffle() {
		prefs.edit {
			remove(KEY_ACTIVE_PLAYLIST)
			remove(KEY_ACTIVE_EPISODE)
		}
	}

	fun saveShuffleResume(playlistId: String, episodeId: String, positionTicks: Long) {
		if (playlistId.isBlank() || episodeId.isBlank()) return
		// A stop that reports 0 must not erase a point already saved from progress.
		if (positionTicks <= MIN_RESUME_TICKS) return
		val key = shuffleResumeKey(playlistId)
		val existingTicks = prefs.getLong("${key}_ticks", 0L)
		val existingEpisode = prefs.getString("${key}_episode", null)
		if (existingEpisode == episodeId && shouldKeepExistingResume(existingTicks, positionTicks)) return
		prefs.edit {
			putString("${key}_episode", episodeId)
			putLong("${key}_ticks", positionTicks)
		}
		saveLocalResume(episodeId, positionTicks)
	}

	fun shuffleResume(playlistId: String): ShuffleResumePoint? {
		if (playlistId.isBlank()) return null
		val key = shuffleResumeKey(playlistId)
		val episodeId = prefs.getString("${key}_episode", null) ?: return null
		val ticks = prefs.getLong("${key}_ticks", 0L)
		if (ticks <= MIN_RESUME_TICKS) return null
		return ShuffleResumePoint(episodeId, ticks)
	}

	fun clearShuffleResume(playlistId: String) {
		if (playlistId.isBlank()) return
		val key = shuffleResumeKey(playlistId)
		val episodeId = prefs.getString("${key}_episode", null)
		prefs.edit {
			remove("${key}_episode")
			remove("${key}_ticks")
		}
		if (!episodeId.isNullOrBlank()) clearLocalResume(episodeId)
	}

	private fun shuffleResumeKey(playlistId: String) = "shuffle_${playlistId.lowercase()}"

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

	private fun playedKey(episodeId: String) = "played_${episodeId.lowercase()}"

	private fun playCountKey(episodeId: String) = "play_count_${episodeId.lowercase()}"

	private fun lastPlayedKey(episodeId: String) = "last_played_${episodeId.lowercase()}"

	private fun positionKey(episodeId: String) = "position_${episodeId.lowercase()}"

	companion object {
		fun shouldKeepExistingResume(existingTicks: Long, incomingTicks: Long): Boolean =
			existingTicks > 0L && incomingTicks in 1 until existingTicks

		const val PREFS_NAME = "betterfin_show_shuffle_watch"
		private const val KEY_EPISODES = "episodes"
		private const val KEY_SERIES = "series"
		private const val KEY_ACTIVE_PLAYLIST = "active_shuffle_playlist"
		private const val KEY_ACTIVE_EPISODE = "active_shuffle_episode"
		private const val MIN_RESUME_TICKS = 50_000_000L
	}
}
