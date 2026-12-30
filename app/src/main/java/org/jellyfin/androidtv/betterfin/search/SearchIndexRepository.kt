package org.jellyfin.androidtv.betterfin.search

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.api.client.extensions.itemsApi
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.ImageType
import org.jellyfin.sdk.model.api.ItemFields
import timber.log.Timber
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.util.UUID

class SearchIndexRepository(
	private val api: ApiClient,
	private val store: SearchIndexStore,
) {
	private val mutex = Mutex()
	private var snapshot: SearchIndexSnapshot? = null

	fun currentEntries(): List<SearchIndexEntry> = snapshot?.entries.orEmpty()

	fun localSearch(query: String): List<BaseItemDto> =
		SearchIndexMerge.localMatches(currentEntries(), query).mapNotNull { it.toBaseItem() }

	suspend fun sync(serverId: String, userId: String, forceFull: Boolean) = mutex.withLock {
		val existing = snapshot?.takeIf { it.serverId == serverId && it.userId == userId }
			?: store.read(serverId, userId)
		val needsFull = forceFull || existing == null || existing.lastSyncEpochMs <= 0L
		val startedAt = System.currentTimeMillis()
		val nextEntries = if (needsFull) {
			fetchAll()
		} else {
			val since = LocalDateTime.ofInstant(
				Instant.ofEpochMilli((existing.lastSyncEpochMs - OVERLAP_MS).coerceAtLeast(0L)),
				ZoneOffset.UTC,
			)
			val changed = fetchChangedSince(since)
			val merged = SearchIndexMerge.applyChanges(existing.entries, changed, emptyList())
			val liveIds = fetchLiveIds()
			SearchIndexMerge.dropMissing(merged, liveIds)
		}
		val next = SearchIndexSnapshot(serverId, userId, startedAt, nextEntries)
		snapshot = next
		store.write(next)
	}

	suspend fun applyLibraryChange(
		serverId: String,
		userId: String,
		addedOrUpdated: Collection<String>,
		removed: Collection<String>,
	) {
		mutex.withLock {
		val current = snapshot?.takeIf { it.serverId == serverId && it.userId == userId } ?: return@withLock
		val upserts = fetchByIds(addedOrUpdated)
		val next = current.copy(
			entries = SearchIndexMerge.applyChanges(current.entries, upserts, removed),
		)
		snapshot = next
		store.write(next)
		}
	}

	suspend fun clearAndRebuild(serverId: String, userId: String) {
		mutex.withLock {
			store.clear(serverId, userId)
			snapshot = null
		}
		sync(serverId, userId, forceFull = true)
	}

	fun clearAll() {
		snapshot = null
		store.clearAll()
	}

	fun unload() {
		snapshot = null
	}

	private suspend fun fetchAll(): List<SearchIndexEntry> = pageItems(minDateLastSaved = null)

	private suspend fun fetchChangedSince(since: LocalDateTime): List<SearchIndexEntry> =
		pageItems(minDateLastSaved = since)

	private suspend fun pageItems(minDateLastSaved: LocalDateTime?): List<SearchIndexEntry> {
		val entries = mutableListOf<SearchIndexEntry>()
		var start = 0
		while (true) {
			val page = withContext(Dispatchers.IO) {
				api.itemsApi.getItems(
					includeItemTypes = setOf(BaseItemKind.MOVIE, BaseItemKind.SERIES),
					recursive = true,
					startIndex = start,
					limit = PAGE_SIZE,
					minDateLastSaved = minDateLastSaved,
					fields = setOf(ItemFields.SORT_NAME),
					enableImageTypes = setOf(ImageType.PRIMARY),
					imageTypeLimit = 1,
					enableTotalRecordCount = false,
				).content.items
			}
			page.mapNotNull { it.toSearchIndexEntry() }.forEach { entries += it }
			if (page.size < PAGE_SIZE) break
			start += page.size
		}
		return entries
	}

	private suspend fun fetchLiveIds(): Set<String> {
		val ids = mutableSetOf<String>()
		var start = 0
		while (true) {
			val page = withContext(Dispatchers.IO) {
				api.itemsApi.getItems(
					includeItemTypes = setOf(BaseItemKind.MOVIE, BaseItemKind.SERIES),
					recursive = true,
					startIndex = start,
					limit = PAGE_SIZE,
					enableImages = false,
					enableTotalRecordCount = false,
				).content.items
			}
			page.forEach { ids += it.id.toString() }
			if (page.size < PAGE_SIZE) break
			start += page.size
		}
		return ids
	}

	private suspend fun fetchByIds(ids: Collection<String>): List<SearchIndexEntry> {
		val uuids = ids.mapNotNull { runCatching { UUID.fromString(it) }.getOrNull() }
		if (uuids.isEmpty()) return emptyList()
		return runCatching {
			withContext(Dispatchers.IO) {
				api.itemsApi.getItems(
					ids = uuids,
					fields = setOf(ItemFields.SORT_NAME),
					enableImageTypes = setOf(ImageType.PRIMARY),
					imageTypeLimit = 1,
					enableTotalRecordCount = false,
				).content.items.mapNotNull { it.toSearchIndexEntry() }
			}
		}.onFailure { Timber.w(it, "Unable to refresh search index items") }.getOrDefault(emptyList())
	}

	companion object {
		private const val PAGE_SIZE = 200
		private const val OVERLAP_MS = 60_000L
	}
}
