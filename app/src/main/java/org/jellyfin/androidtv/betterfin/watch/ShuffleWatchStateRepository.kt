package org.jellyfin.androidtv.betterfin.watch

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jellyfin.androidtv.betterfin.shuffle.ShowShuffleStopState
import org.jellyfin.androidtv.betterfin.shuffle.ShowShuffleWatchStore
import org.jellyfin.androidtv.betterfin.shuffle.ShuffleWatchSnapshot
import org.jellyfin.androidtv.data.model.DataRefreshService
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.api.client.extensions.itemsApi
import org.jellyfin.sdk.api.client.extensions.playStateApi
import org.jellyfin.sdk.api.client.extensions.userLibraryApi
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.UpdateUserItemDataDto
import org.jellyfin.sdk.model.api.UserItemDataDto
import timber.log.Timber
import java.time.Instant
import java.util.UUID

class ShuffleWatchStateRepository(
	private val api: ApiClient,
	private val dataRefreshService: DataRefreshService,
	private val showShuffleWatchStore: ShowShuffleWatchStore,
) {
	suspend fun rememberShuffleUserData(item: BaseItemDto) {
		val episodeId = item.id.toString()
		if (showShuffleWatchStore.shuffleStopped(episodeId)) return
		val fresh = loadItem(item.id)?.userData ?: return
		if (showShuffleWatchStore.shuffleStopped(episodeId)) return
		showShuffleWatchStore.saveWatchSnapshot(episodeId, fresh)
	}

	suspend fun clearShuffleStop(item: BaseItemDto, finished: Boolean): Boolean {
		showShuffleWatchStore.markShuffleStopped(item.id.toString())
		val before = showShuffleWatchStore.watchSnapshot(item.id.toString())
			?: loadItem(item.id)?.userData?.toShuffleSnapshot()
		val cleared = if (finished) markFinished(item.id) else restoreUnfinished(item.id, before)
		clearParentResume(item.seasonId)
		clearParentResume(item.seriesId)
		if (cleared) dataRefreshService.lastTvPlayback = Instant.now()
		return cleared
	}

	private suspend fun markFinished(itemId: UUID): Boolean {
		runCatching {
			withContext(Dispatchers.IO) { api.playStateApi.markPlayedItem(itemId = itemId) }
		}
		return updateUserData(
			itemId,
			UpdateUserItemDataDto(
				playbackPositionTicks = 0,
				played = true,
			),
		)
	}

	private suspend fun restoreUnfinished(itemId: UUID, before: ShuffleWatchSnapshot?): Boolean {
		val snapshot = before ?: loadItem(itemId)?.userData?.toShuffleSnapshot() ?: return false
		val preserved = ShowShuffleStopState.afterStop(snapshot, finished = false)
		return updateUserData(
			itemId,
			UpdateUserItemDataDto(
				playbackPositionTicks = preserved.playbackPositionTicks,
				played = preserved.played,
				playCount = preserved.playCount,
				lastPlayedDate = preserved.lastPlayedDate,
			),
		)
	}

	private suspend fun clearParentResume(itemId: UUID?) {
		if (itemId == null) return
		val userData = loadItem(itemId)?.userData ?: return
		if (userData.playbackPositionTicks <= 0L) return
		updateUserData(
			itemId,
			UpdateUserItemDataDto(
				playbackPositionTicks = 0,
				played = userData.played,
				playCount = userData.playCount,
				lastPlayedDate = userData.lastPlayedDate,
			),
		)
	}

	private suspend fun updateUserData(itemId: UUID, data: UpdateUserItemDataDto): Boolean = try {
		withContext(Dispatchers.IO) {
			api.itemsApi.updateItemUserData(itemId = itemId, data = data)
		}
		true
	} catch (error: Exception) {
		Timber.w(error, "Unable to restore shuffle watch state")
		false
	}

	private suspend fun loadItem(itemId: UUID): BaseItemDto? = try {
		withContext(Dispatchers.IO) { api.userLibraryApi.getItem(itemId).content }
	} catch (error: Exception) {
		Timber.w(error, "Unable to read watch state")
		null
	}

	private fun UserItemDataDto.toShuffleSnapshot() = ShuffleWatchSnapshot(
		played = played,
		playCount = playCount,
		lastPlayedDate = lastPlayedDate,
		playbackPositionTicks = playbackPositionTicks,
	)
}
