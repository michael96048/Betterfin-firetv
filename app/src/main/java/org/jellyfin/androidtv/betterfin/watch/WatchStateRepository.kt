package org.jellyfin.androidtv.betterfin.watch

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jellyfin.androidtv.betterfin.BetterfinConstants
import org.jellyfin.androidtv.betterfin.prefs.BetterfinDisplayPreferences
import org.jellyfin.androidtv.data.model.DataRefreshService
import org.jellyfin.androidtv.data.repository.ItemRepository
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.api.client.exception.ApiClientException
import org.jellyfin.sdk.api.client.extensions.itemsApi
import org.jellyfin.sdk.api.client.extensions.playStateApi
import org.jellyfin.sdk.api.client.extensions.tvShowsApi
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.UpdateUserItemDataDto
import timber.log.Timber
import java.time.Instant
import java.util.UUID

class WatchStateRepository(
	private val api: ApiClient,
	private val displayPreferences: BetterfinDisplayPreferences,
	private val dataRefreshService: DataRefreshService,
) {
	suspend fun hiddenNextUpSeriesIds(): List<String> =
		displayPreferences.readIds(
			BetterfinConstants.HIDDEN_NEXT_UP_PREFS_ID,
			BetterfinConstants.HIDDEN_NEXT_UP_PREF_KEY,
		)

	suspend fun hideNextUpSeries(seriesId: UUID) {
		val ids = hiddenNextUpSeriesIds().toMutableList()
		if (ids.none { it.equals(seriesId.toString(), ignoreCase = true) }) ids += seriesId.toString()
		displayPreferences.writeIds(
			BetterfinConstants.HIDDEN_NEXT_UP_PREFS_ID,
			BetterfinConstants.HIDDEN_NEXT_UP_PREF_KEY,
			ids,
		)
	}

	suspend fun unhideNextUpSeries(seriesId: UUID) {
		val remaining = hiddenNextUpSeriesIds().filterNot { it.equals(seriesId.toString(), ignoreCase = true) }
		displayPreferences.writeIds(
			BetterfinConstants.HIDDEN_NEXT_UP_PREFS_ID,
			BetterfinConstants.HIDDEN_NEXT_UP_PREF_KEY,
			remaining,
		)
	}

	suspend fun filterHiddenNextUp(items: List<BaseItemDto>): List<BaseItemDto> {
		val hidden = hiddenNextUpSeriesIds().map { it.lowercase() }.toSet()
		if (hidden.isEmpty()) return items
		return items.filter { item ->
			val seriesId = item.seriesId?.toString()?.lowercase()
			seriesId == null || seriesId !in hidden
		}
	}

	suspend fun removeFromContinueWatching(itemId: UUID): Boolean {
		val ok = clearResumePosition(itemId, played = false)
		if (ok) markContinueWatchingChanged()
		return ok
	}

	suspend fun removeFromContinueWatching(item: BaseItemDto): Boolean {
		if (item.type == BaseItemKind.SERIES) {
			val resumeEpisodes = loadSeriesEpisodes(item.id).filter { episode ->
				(episode.userData?.playbackPositionTicks ?: 0L) > 0L
			}
			var ok = resumeEpisodes.isNotEmpty()
			for (episode in resumeEpisodes) {
				ok = clearResumePosition(episode.id, played = false) && ok
			}
			if (ok) markContinueWatchingChanged()
			return ok
		}
		return removeFromContinueWatching(item.id)
	}

	private fun markContinueWatchingChanged() {
		val now = Instant.now()
		dataRefreshService.lastPlayback = now
		dataRefreshService.lastMoviePlayback = now
		dataRefreshService.lastTvPlayback = now
	}

	suspend fun removeFromNextUp(item: BaseItemDto): Boolean {
		val cleared = clearResumePosition(item.id, played = item.userData?.played == true)
		item.seriesId?.let { hideNextUpSeries(it) }
		dataRefreshService.lastTvPlayback = Instant.now()
		return cleared
	}

	suspend fun resetSeriesForRewatch(seriesId: UUID): Boolean = try {
		withContext(Dispatchers.IO) {
			api.playStateApi.markUnplayedItem(itemId = seriesId)
		}
		val episodes = loadSeriesEpisodes(seriesId)
		for (episode in episodes) {
			val played = episode.userData?.played == true
			val position = episode.userData?.playbackPositionTicks ?: 0L
			if (played || position > 0L) {
				withContext(Dispatchers.IO) { api.playStateApi.markUnplayedItem(itemId = episode.id) }
				clearResumePosition(episode.id, played = false)
			}
		}
		unhideNextUpSeries(seriesId)
		dataRefreshService.lastTvPlayback = Instant.now()
		true
	} catch (error: ApiClientException) {
		Timber.e(error, "Unable to reset series for rewatch")
		false
	}

	suspend fun detectJump(episode: BaseItemDto): EpisodeJump? {
		if (episode.type != BaseItemKind.EPISODE) return null
		if (WatchStateEngine.isSpecialEpisode(episode.parentIndexNumber)) return null
		val seriesId = episode.seriesId ?: return null
		val ordered = WatchStateEngine.orderedRegularEpisodes(loadSeriesEpisodes(seriesId).map { it.toWatchEpisode() })
		return WatchStateEngine.detectEpisodeJump(ordered, episode.id.toString())
	}

	suspend fun applyJump(episode: BaseItemDto, jump: EpisodeJump) {
		val seriesId = episode.seriesId ?: return
		val ordered = WatchStateEngine.orderedRegularEpisodes(loadSeriesEpisodes(seriesId).map { it.toWatchEpisode() })
		if (jump.direction == "forward") {
			for (id in WatchStateEngine.episodesNeedingPlayedMark(ordered, jump.selectedIndex)) {
				runCatching {
					withContext(Dispatchers.IO) { api.playStateApi.markPlayedItem(itemId = UUID.fromString(id)) }
				}
			}
		} else if (jump.direction == "backward") {
			for (id in WatchStateEngine.episodeIdsFromInclusive(ordered, jump.selectedIndex)) {
				runCatching {
					withContext(Dispatchers.IO) { api.playStateApi.markUnplayedItem(itemId = UUID.fromString(id)) }
					clearResumePosition(UUID.fromString(id), played = false)
				}
			}
		}
		unhideNextUpSeries(seriesId)
		dataRefreshService.lastTvPlayback = Instant.now()
	}

	suspend fun loadSeriesEpisodes(seriesId: UUID): List<BaseItemDto> = try {
		withContext(Dispatchers.IO) {
			api.tvShowsApi.getEpisodes(
				seriesId = seriesId,
				isMissing = false,
				fields = ItemRepository.itemFields,
			).content.items
		}
	} catch (error: ApiClientException) {
		Timber.w(error, "Unable to load series episodes")
		emptyList()
	}

	suspend fun clearShuffleStop(itemId: UUID, played: Boolean): Boolean {
		if (played) {
			runCatching {
				withContext(Dispatchers.IO) { api.playStateApi.markPlayedItem(itemId = itemId) }
			}
		}
		return clearResumePosition(itemId, played)
	}

	private suspend fun clearResumePosition(itemId: UUID, played: Boolean): Boolean = try {
		withContext(Dispatchers.IO) {
			api.itemsApi.updateItemUserData(
				itemId = itemId,
				data = UpdateUserItemDataDto(
					playbackPositionTicks = 0,
					played = played,
				),
			)
		}
		true
	} catch (error: Exception) {
		Timber.w(error, "Unable to clear resume position")
		false
	}

	private fun BaseItemDto.toWatchEpisode() = WatchEpisode(
		id = id.toString(),
		seasonNumber = parentIndexNumber,
		episodeNumber = indexNumber,
		played = userData?.played == true,
		playbackPositionTicks = userData?.playbackPositionTicks ?: 0L,
	)
}
