package org.jellyfin.androidtv.betterfin.search

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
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
import java.util.UUID
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import kotlin.coroutines.coroutineContext

class SearchIndexRepository(
	private val api: ApiClient,
	private val store: SearchIndexStore,
) {
	private val mutex = Mutex()
	private val snapshot = AtomicReference<SearchIndexSnapshot?>(null)
	private val syncGeneration = AtomicInteger(0)

	fun currentEntries(): List<SearchIndexEntry> = snapshot.get()?.entries.orEmpty()

	suspend fun screensaverTitles(serverId: String, userId: String): List<String> = withContext(Dispatchers.IO) {
		val current = snapshot.get()
		val entries = if (current != null && current.serverId == serverId && current.userId == userId) {
			current.entries
		} else {
			store.readEntries(serverId, userId)
		}
		entries
			.filter { it.type == "Movie" || it.type == "Series" }
			.map { it.name.trim() }
			.filter { it.isNotEmpty() }
			.distinct()
	}

	fun localSearch(query: String): List<BaseItemDto> =
		SearchIndexMerge.localMatches(currentEntries(), query).mapNotNull { it.toBaseItem() }

	fun cancelSync() {
		syncGeneration.incrementAndGet()
	}

	suspend fun sync(
		serverId: String,
		userId: String,
		forceFull: Boolean,
		onKind: (SearchIndexSyncKind) -> Unit = {},
	) = mutex.withLock {
		val generation = syncGeneration.incrementAndGet()
		val meta = store.readMeta(serverId, userId)
		val existingEntries = snapshot.get()
			?.takeIf { it.serverId == serverId && it.userId == userId }
			?.entries
			?: store.readEntries(serverId, userId)
		if (existingEntries.isNotEmpty()) {
			snapshot.set(SearchIndexSnapshot(serverId, userId, meta?.lastSyncEpochMs ?: 0L, existingEntries))
		}

		val startedAt = System.currentTimeMillis()
		val kind = SearchIndexSetup.kind(
			forceFull = forceFull,
			hasMeta = meta != null,
			lastSyncEpochMs = meta?.lastSyncEpochMs ?: 0L,
			entryCount = existingEntries.size,
			lastRemovalCheckEpochMs = meta?.lastRemovalCheckEpochMs ?: 0L,
			nowMs = startedAt,
		)
		onKind(kind)
		val needsFull = kind == SearchIndexSyncKind.FIRST_BUILD || kind == SearchIndexSyncKind.REBUILD
		if (needsFull) {
			store.clear(serverId, userId)
			snapshot.set(SearchIndexSnapshot(serverId, userId, 0L, emptyList()))
			val collected = mutableListOf<SearchIndexEntry>()
			pageItems(minDateLastSaved = null, idsOnly = false) { page ->
				ensureCurrent(generation)
				collected += page
				store.upsertBatch(serverId, userId, page)
				snapshot.set(SearchIndexSnapshot(serverId, userId, 0L, collected.toList()))
			}
			ensureCurrent(generation)
			val nextMeta = SearchIndexMeta(serverId, userId, startedAt, startedAt)
			store.writeMeta(nextMeta)
			snapshot.set(SearchIndexSnapshot(serverId, userId, startedAt, collected))
			return@withLock
		}

		val currentMeta = meta ?: return@withLock
		val since = SearchSyncClock.minDateLastSaved((currentMeta.lastSyncEpochMs - OVERLAP_MS).coerceAtLeast(0L))
		val changed = mutableListOf<SearchIndexEntry>()
		pageItems(minDateLastSaved = since, idsOnly = false) { page ->
			ensureCurrent(generation)
			changed += page
		}
		var merged = SearchIndexMerge.applyChanges(existingEntries, changed, emptyList())
		var removalCheckedAt = currentMeta.lastRemovalCheckEpochMs
		if (startedAt - currentMeta.lastRemovalCheckEpochMs >= REMOVAL_CHECK_INTERVAL_MS) {
			val liveIds = mutableSetOf<String>()
			pageItems(minDateLastSaved = null, idsOnly = true) { page ->
				ensureCurrent(generation)
				page.forEach { liveIds += it.id }
			}
			merged = SearchIndexMerge.dropMissing(merged, liveIds)
			removalCheckedAt = startedAt
		}
		ensureCurrent(generation)
		store.replaceAll(serverId, userId, merged, SearchIndexMeta(serverId, userId, startedAt, removalCheckedAt))
		snapshot.set(SearchIndexSnapshot(serverId, userId, startedAt, merged))
	}

	suspend fun applyLibraryChange(
		serverId: String,
		userId: String,
		addedOrUpdated: Collection<String>,
		removed: Collection<String>,
	) {
		mutex.withLock {
			val current = snapshot.get()?.takeIf { it.serverId == serverId && it.userId == userId } ?: return@withLock
			val upserts = fetchByIds(addedOrUpdated)
			val nextEntries = SearchIndexMerge.applyChanges(current.entries, upserts, removed)
			store.deleteIds(serverId, userId, removed)
			store.upsertBatch(serverId, userId, upserts)
			snapshot.set(current.copy(entries = nextEntries))
		}
	}

	suspend fun clearAndRebuild(
		serverId: String,
		userId: String,
		onKind: (SearchIndexSyncKind) -> Unit = {},
	) {
		cancelSync()
		mutex.withLock {
			store.clear(serverId, userId)
			snapshot.set(null)
		}
		sync(serverId, userId, forceFull = true, onKind = onKind)
	}

	fun clearUser(serverId: String, userId: String) {
		if (serverId.isBlank() || userId.isBlank()) return
		cancelSync()
		store.clear(serverId, userId)
		val current = snapshot.get()
		if (current != null && current.serverId.equals(serverId, true) && current.userId.equals(userId, true)) {
			snapshot.set(null)
		}
	}

	fun clearAll() {
		cancelSync()
		snapshot.set(null)
		store.clearAll()
	}

	private suspend fun ensureCurrent(generation: Int) {
		coroutineContext.ensureActive()
		if (generation != syncGeneration.get()) throw CancellationException("Search index sync was replaced")
	}

	private suspend fun pageItems(
		minDateLastSaved: java.time.LocalDateTime?,
		idsOnly: Boolean,
		onPage: suspend (List<SearchIndexEntry>) -> Unit,
	) {
		var start = 0
		while (true) {
			coroutineContext.ensureActive()
			val page = withContext(Dispatchers.IO) {
				api.itemsApi.getItems(
					includeItemTypes = setOf(BaseItemKind.MOVIE, BaseItemKind.SERIES),
					recursive = true,
					startIndex = start,
					limit = PAGE_SIZE,
					minDateLastSaved = minDateLastSaved,
					fields = if (idsOnly) emptySet() else setOf(ItemFields.SORT_NAME),
					enableUserData = false,
					enableImages = !idsOnly,
					enableImageTypes = if (idsOnly) emptySet() else setOf(ImageType.PRIMARY),
					imageTypeLimit = if (idsOnly) 0 else 1,
					enableTotalRecordCount = false,
				).content.items
			}
			val entries = if (idsOnly) {
				page.map { SearchIndexEntry(it.id.toString(), "", type = "Movie") }
			} else {
				page.mapNotNull { it.toSearchIndexEntry() }
			}
			onPage(entries)
			if (page.size < PAGE_SIZE) break
			start += page.size
		}
	}

	private suspend fun fetchByIds(ids: Collection<String>): List<SearchIndexEntry> {
		val uuids = ids.mapNotNull { runCatching { UUID.fromString(it) }.getOrNull() }
		if (uuids.isEmpty()) return emptyList()
		return try {
			withContext(Dispatchers.IO) {
				api.itemsApi.getItems(
					ids = uuids,
					fields = setOf(ItemFields.SORT_NAME),
					enableUserData = false,
					enableImageTypes = setOf(ImageType.PRIMARY),
					imageTypeLimit = 1,
					enableTotalRecordCount = false,
				).content.items.mapNotNull { it.toSearchIndexEntry() }
			}
		} catch (cancelled: CancellationException) {
			throw cancelled
		} catch (error: Exception) {
			Timber.w(error, "Unable to refresh search index items")
			emptyList()
		}
	}

	companion object {
		private const val PAGE_SIZE = 1500
		private const val OVERLAP_MS = 60_000L
		private const val REMOVAL_CHECK_INTERVAL_MS = SearchIndexSetup.REMOVAL_CHECK_INTERVAL_MS
	}
}
