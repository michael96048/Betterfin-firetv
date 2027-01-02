package org.jellyfin.androidtv.betterfin.showshuffle

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jellyfin.androidtv.betterfin.BetterfinConstants
import org.jellyfin.androidtv.betterfin.prefs.BetterfinDisplayPreferences
import org.jellyfin.androidtv.betterfin.shuffle.ShowShuffleHistoryStore
import org.jellyfin.androidtv.data.repository.ItemRepository
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.api.client.exception.ApiClientException
import org.jellyfin.sdk.api.client.extensions.itemsApi
import org.jellyfin.sdk.api.client.extensions.playlistsApi
import org.jellyfin.sdk.api.client.extensions.tvShowsApi
import org.jellyfin.sdk.api.client.extensions.userLibraryApi
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.CreatePlaylistDto
import org.jellyfin.sdk.model.api.PlayAccess
import org.jellyfin.sdk.model.api.PlaylistCreationResult
import org.jellyfin.sdk.model.serializer.toUUID
import timber.log.Timber
import java.time.Instant
import java.util.UUID

class ShowPlaylistRepository(
	private val api: ApiClient,
	private val displayPreferences: BetterfinDisplayPreferences,
	private val shuffleHistoryStore: ShowShuffleHistoryStore,
) {
	suspend fun getSeriesIds(playlistId: UUID): List<String> {
		val serverIds = displayPreferences.readShowPlaylistIds(playlistId.toString())
		val nativeIds = readNativePlaylistSeriesIds(playlistId)
		return ShowShuffleEngine.mergeSeriesIds(serverIds, nativeIds)
	}

	suspend fun addItem(playlistId: UUID, itemId: UUID): Boolean = try {
		withContext(Dispatchers.IO) {
			api.playlistsApi.addItemToPlaylist(playlistId = playlistId, ids = listOf(itemId))
		}
		true
	} catch (error: Exception) {
		Timber.e(error, "Unable to add item to playlist")
		false
	}

	suspend fun addSeries(playlistId: UUID, seriesId: UUID): Boolean {
		val ids = getSeriesIds(playlistId).toMutableList()
		if (ids.none { it.equals(seriesId.toString(), ignoreCase = true) }) {
			ids += seriesId.toString()
		}
		return displayPreferences.writeShowPlaylistIds(playlistId.toString(), ids)
	}

	suspend fun removeSeries(playlistId: UUID, seriesId: UUID): Boolean {
		val remaining = getSeriesIds(playlistId).filterNot { it.equals(seriesId.toString(), ignoreCase = true) }
		return displayPreferences.writeShowPlaylistIds(playlistId.toString(), remaining)
	}

	suspend fun removeFromPlaylist(playlistId: UUID, item: BaseItemDto): Boolean {
		return try {
			val nativeItems = readNativePlaylistItems(playlistId)
			val entryIds = PlaylistItemRemoval.entryIdsForRemoval(
				entries = nativeItems.map { native ->
					PlaylistEntryRef(
						id = native.id.toString(),
						playlistItemId = native.playlistItemId,
						type = native.type?.serialName ?: native.type?.name,
						seriesId = native.seriesId?.toString(),
					)
				},
				targetId = item.id.toString(),
				targetType = item.type?.serialName ?: item.type?.name,
				targetSeriesId = item.seriesId?.toString(),
				targetPlaylistItemId = item.playlistItemId,
			)

			if (entryIds.isNotEmpty()) {
				withContext(Dispatchers.IO) {
					api.playlistsApi.removeItemFromPlaylist(
						playlistId = playlistId.toString(),
						entryIds = entryIds,
					)
				}
			}

			if (item.type == BaseItemKind.SERIES) {
				if (!removeSeries(playlistId, item.id)) return false
			}

			entryIds.isNotEmpty() || item.type == BaseItemKind.SERIES
		} catch (error: Exception) {
			Timber.e(error, "Unable to remove playlist item")
			false
		}
	}

	suspend fun loadSeriesItems(playlistId: UUID): List<BaseItemDto> {
		val items = mutableListOf<BaseItemDto>()
		for (seriesId in getSeriesIds(playlistId)) {
			val item = runCatching {
				withContext(Dispatchers.IO) { api.userLibraryApi.getItem(UUID.fromString(seriesId)).content }
			}.getOrNull()
			if (item != null) items += item
		}
		return items
	}

	suspend fun listPlaylists(): List<BaseItemDto> = try {
		withContext(Dispatchers.IO) {
			api.itemsApi.getItems(
				includeItemTypes = setOf(BaseItemKind.PLAYLIST),
				recursive = true,
				fields = ItemRepository.itemFields,
			).content.items
		}
	} catch (error: ApiClientException) {
		Timber.e(error, "Unable to list playlists")
		emptyList()
	}

	suspend fun createPlaylist(name: String): UUID? = try {
		val result: PlaylistCreationResult = withContext(Dispatchers.IO) {
			api.playlistsApi.createPlaylist(
				data = CreatePlaylistDto(
					name = name,
					ids = emptyList(),
					users = emptyList(),
					isPublic = false,
				),
			).content
		}
		result.id.toUUID()
	} catch (error: Exception) {
		Timber.e(error, "Unable to create playlist")
		null
	}

	suspend fun getEpisode(episodeId: String): BaseItemDto? {
		val uuid = runCatching { UUID.fromString(episodeId) }.getOrNull() ?: return null
		return runCatching {
			withContext(Dispatchers.IO) { api.userLibraryApi.getItem(uuid).content }
		}.getOrNull()
	}

	suspend fun buildShuffleQueue(playlistId: UUID, now: Instant = Instant.now()): List<BaseItemDto> {
		val seriesIds = getSeriesIds(playlistId)
		if (seriesIds.isEmpty()) return emptyList()

		val grouped = linkedMapOf<String, List<BaseItemDto>>()
		val episodeIndex = mutableMapOf<String, BaseItemDto>()
		for (seriesId in seriesIds) {
			val episodes = fetchEpisodes(seriesId)
			grouped[seriesId] = episodes
			episodes.forEach { episode -> episodeIndex[episode.id.toString().lowercase()] = episode }
		}

		val shuffleInput = grouped.mapValues { (_, episodes) ->
			episodes.map { it.toShuffleEpisode() }
		}
		val queue = ShowShuffleEngine.buildFairShowQueue(shuffleInput, now.epochSecond)
		return queue.mapNotNull { episodeIndex[it.id.lowercase()] }
	}

	suspend fun pinnedPlaylistIds(): List<String> =
		displayPreferences.readIds(
			BetterfinConstants.PINNED_PLAYLISTS_PREFS_ID,
			BetterfinConstants.PINNED_PLAYLISTS_PREF_KEY,
		)

	suspend fun isPinned(playlistId: UUID): Boolean =
		pinnedPlaylistIds().any { it.equals(playlistId.toString(), ignoreCase = true) }

	suspend fun pinPlaylist(playlistId: UUID): Boolean {
		val ids = pinnedPlaylistIds().toMutableList()
		if (ids.none { it.equals(playlistId.toString(), ignoreCase = true) }) ids += playlistId.toString()
		return displayPreferences.writeIds(
			BetterfinConstants.PINNED_PLAYLISTS_PREFS_ID,
			BetterfinConstants.PINNED_PLAYLISTS_PREF_KEY,
			ids,
		)
	}

	suspend fun unpinPlaylist(playlistId: UUID): Boolean {
		val remaining = pinnedPlaylistIds().filterNot { it.equals(playlistId.toString(), ignoreCase = true) }
		return displayPreferences.writeIds(
			BetterfinConstants.PINNED_PLAYLISTS_PREFS_ID,
			BetterfinConstants.PINNED_PLAYLISTS_PREF_KEY,
			remaining,
		)
	}

	suspend fun loadPinnedPlaylists(): List<BaseItemDto> {
		val items = mutableListOf<BaseItemDto>()
		for (playlistId in pinnedPlaylistIds()) {
			val uuid = runCatching { UUID.fromString(playlistId) }.getOrNull() ?: continue
			if (getSeriesIds(uuid).isEmpty()) continue
			val item = runCatching {
				withContext(Dispatchers.IO) { api.userLibraryApi.getItem(uuid).content }
			}.getOrNull()
			if (item != null) items += item
		}
		return items
	}

	private suspend fun readNativePlaylistItems(playlistId: UUID): List<BaseItemDto> {
		val items = mutableListOf<BaseItemDto>()
		var startIndex = 0
		val pageSize = 200
		repeat(50) {
			val page = try {
				withContext(Dispatchers.IO) {
					api.playlistsApi.getPlaylistItems(
						playlistId = playlistId,
						fields = ItemRepository.itemFields,
						startIndex = startIndex,
						limit = pageSize,
					).content
				}
			} catch (error: ApiClientException) {
				Timber.w(error, "Unable to read native playlist items")
				return items
			}

			items += page.items
			if (page.items.size < pageSize) return items
			startIndex += pageSize
		}
		return items
	}

	private suspend fun readNativePlaylistSeriesIds(playlistId: UUID): List<String> {
		val ids = mutableListOf<String>()
		for (item in readNativePlaylistItems(playlistId)) {
			ShowShuffleEngine.seriesIdFromPlaylistItem(
				type = item.type?.serialName ?: item.type?.name,
				id = item.id.toString(),
				seriesId = item.seriesId?.toString(),
			)?.let(ids::add)
		}
		return ShowShuffleEngine.uniqueIds(ids)
	}

	private suspend fun fetchEpisodes(seriesId: String): List<BaseItemDto> = try {
		withContext(Dispatchers.IO) {
			api.tvShowsApi.getEpisodes(
				seriesId = UUID.fromString(seriesId),
				isMissing = false,
				limit = BetterfinConstants.MAX_EPISODES_PER_SHOW,
				fields = ItemRepository.itemFields,
			).content.items.filter { it.playAccess != PlayAccess.NONE }
		}
	} catch (error: Exception) {
		Timber.w(error, "Unable to load episodes for series")
		emptyList()
	}

	private fun BaseItemDto.toShuffleEpisode() = ShuffleEpisode(
		id = id.toString(),
		seriesId = seriesId?.toString().orEmpty(),
		seasonNumber = parentIndexNumber,
		lastPlayedEpochSeconds = maxOf(
			shuffleHistoryStore.lastShuffledEpochSeconds(id.toString()),
			if (userData?.played == true) userData?.lastPlayedDate?.toEpochSecond(java.time.ZoneOffset.UTC) ?: 0L else 0L,
		),
	)
}
