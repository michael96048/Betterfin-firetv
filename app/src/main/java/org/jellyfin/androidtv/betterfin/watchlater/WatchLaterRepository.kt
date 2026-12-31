package org.jellyfin.androidtv.betterfin.watchlater

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jellyfin.androidtv.data.repository.ItemRepository
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.api.client.extensions.itemsApi
import org.jellyfin.sdk.api.client.extensions.playlistsApi
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.CreatePlaylistDto
import org.jellyfin.sdk.model.serializer.toUUID
import timber.log.Timber
import java.util.UUID

object WatchLaterRemoval {
	fun entryIds(items: List<BaseItemDto>, itemId: UUID): List<String>? {
		val matches = items.filter { it.id == itemId }
		if (matches.isEmpty()) return null
		val entryIds = matches.mapNotNull { it.playlistItemId?.takeIf(String::isNotBlank) }
		return entryIds.takeIf { it.size == matches.size }
	}
}

object WatchLaterNames {
	const val SERVER_PLAYLIST = "|My List|"

	fun displayName(name: String?): String? =
		if (name?.startsWith(SERVER_PLAYLIST) == true) "Watch Later" else name
}

class WatchLaterRepository(
	private val api: ApiClient,
) {
	suspend fun playlistId(): UUID? = findPlaylist() ?: createPlaylist()

	suspend fun items(): List<BaseItemDto> {
		val id = findPlaylist() ?: return emptyList()
		return playlistItems(id)
	}

	suspend fun contains(itemId: UUID): Boolean = items().any { it.id == itemId }

	suspend fun setSaved(itemId: UUID, saved: Boolean): Boolean {
		val playlistId = playlistId() ?: return false
		return try {
			if (saved) {
				withContext(Dispatchers.IO) {
					api.playlistsApi.addItemToPlaylist(playlistId = playlistId, ids = listOf(itemId))
				}
				true
			} else {
				val entryIds = WatchLaterRemoval.entryIds(playlistItems(playlistId), itemId) ?: return false
				withContext(Dispatchers.IO) {
					api.playlistsApi.removeItemFromPlaylist(playlistId = playlistId.toString(), entryIds = entryIds)
				}
				true
			}
		} catch (error: Exception) {
			Timber.w(error, "Unable to update Watch Later")
			false
		}
	}

	private suspend fun playlistItems(playlistId: UUID): List<BaseItemDto> = try {
		withContext(Dispatchers.IO) {
			api.playlistsApi.getPlaylistItems(
				playlistId = playlistId,
				fields = ItemRepository.itemFields,
			).content.items
		}
	} catch (error: Exception) {
		Timber.w(error, "Unable to load Watch Later")
		emptyList()
	}

	private suspend fun findPlaylist(): UUID? = try {
		withContext(Dispatchers.IO) {
			api.itemsApi.getItems(
				includeItemTypes = setOf(BaseItemKind.PLAYLIST),
				recursive = true,
				searchTerm = WatchLaterNames.SERVER_PLAYLIST,
			).content.items.firstOrNull { it.name?.startsWith(WatchLaterNames.SERVER_PLAYLIST) == true }?.id
		}
	} catch (error: Exception) {
		Timber.w(error, "Unable to find Watch Later playlist")
		null
	}

	private suspend fun createPlaylist(): UUID? = try {
		withContext(Dispatchers.IO) {
			api.playlistsApi.createPlaylist(
				data = CreatePlaylistDto(
					name = WatchLaterNames.SERVER_PLAYLIST,
					ids = emptyList(),
					users = emptyList(),
					isPublic = false,
				),
			).content.id.toUUID()
		}
	} catch (error: Exception) {
		Timber.w(error, "Unable to create Watch Later playlist")
		null
	}
}
