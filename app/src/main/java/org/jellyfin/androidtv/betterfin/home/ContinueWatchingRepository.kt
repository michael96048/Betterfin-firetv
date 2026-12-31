package org.jellyfin.androidtv.betterfin.home

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.jellyfin.androidtv.betterfin.watch.WatchStateRepository
import org.jellyfin.androidtv.data.repository.ItemRepository
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.api.client.extensions.itemsApi
import org.jellyfin.sdk.api.client.extensions.tvShowsApi
import org.jellyfin.sdk.api.client.extensions.userLibraryApi
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.MediaType
import timber.log.Timber
import java.util.UUID

data class ContinueWatchingLoad(
	val items: List<BaseItemDto>,
	val ok: Boolean,
)

class ContinueWatchingRepository(
	private val api: ApiClient,
	private val watchState: WatchStateRepository,
	private val showShuffleWatchStore: org.jellyfin.androidtv.betterfin.shuffle.ShowShuffleWatchStore,
) {
	suspend fun loadUnified(): ContinueWatchingLoad = coroutineScope {
		val resumeDeferred = async {
			runCatching {
				withContext(Dispatchers.IO) {
					api.itemsApi.getResumeItems(
						limit = 50,
						fields = ItemRepository.browseFields,
						mediaTypes = setOf(MediaType.VIDEO),
						imageTypeLimit = 1,
						enableTotalRecordCount = false,
					).content.items
				}
			}
		}
		val nextUpDeferred = async {
			runCatching {
				val items = withContext(Dispatchers.IO) {
					api.tvShowsApi.getNextUp(
						limit = 50,
						fields = ItemRepository.browseFields,
						imageTypeLimit = 2,
						enableResumable = false,
					).content.items
				}
				watchState.filterHiddenNextUp(items)
			}
		}

		val resumeResult = resumeDeferred.await()
		val nextUpResult = nextUpDeferred.await()
		if (resumeResult.isFailure) Timber.w(resumeResult.exceptionOrNull(), "Resume load failed")
		if (nextUpResult.isFailure) Timber.w(nextUpResult.exceptionOrNull(), "Next Up load failed")

		val resume = resumeResult.getOrDefault(emptyList())
		val nextUp = fillMissingLastPlayed(nextUpResult.getOrDefault(emptyList()))
		ContinueWatchingLoad(
			items = showShuffleWatchStore.filterContinueWatching(UnifiedContinueWatching.merge(resume, nextUp)),
			ok = resumeResult.isSuccess || nextUpResult.isSuccess,
		)
	}

	private suspend fun fillMissingLastPlayed(items: List<BaseItemDto>): List<BaseItemDto> {
		val missingSeriesIds = items
			.filter { UnifiedContinueWatching.lastPlayedEpochMs(it) <= 0L }
			.mapNotNull { it.seriesId }
			.distinct()
		if (missingSeriesIds.isEmpty()) return items

		val seriesById = runCatching {
			withContext(Dispatchers.IO) {
				api.itemsApi.getItems(
					ids = missingSeriesIds,
					fields = ItemRepository.browseFields,
					enableTotalRecordCount = false,
				).content.items.associateBy { it.id }
			}
		}.getOrDefault(emptyMap())

		return items.map { item ->
			if (UnifiedContinueWatching.lastPlayedEpochMs(item) > 0L) return@map item
			val series = item.seriesId?.let { seriesById[it] } ?: return@map item
			val seriesPlayed = series.userData?.lastPlayedDate ?: return@map item
			item.copy(
				userData = item.userData?.copy(lastPlayedDate = seriesPlayed)
					?: series.userData,
			)
		}
	}

	suspend fun removeWithoutMarkingWatched(item: BaseItemDto): Boolean {
		val cleared = watchState.removeFromContinueWatching(item)
		if (item.type == BaseItemKind.EPISODE && (item.userData?.playbackPositionTicks ?: 0L) <= 0L) {
			item.seriesId?.let { watchState.hideNextUpSeries(it) }
		}
		return cleared
	}
}
