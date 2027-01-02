package org.jellyfin.androidtv.betterfin.search

enum class SearchIndexSyncKind {
	NONE,
	FIRST_BUILD,
	REBUILD,
	LARGE_REFRESH,
	;

	val showsBanner: Boolean
		get() = this != NONE
}

data class SearchIndexSetupNotice(
	val id: Long,
	val kind: SearchIndexSyncKind,
)

object SearchIndexSetup {
	const val BANNER_MS = 4_000L
	const val REMOVAL_CHECK_INTERVAL_MS = 24 * 60 * 60 * 1000L

	fun kind(
		forceFull: Boolean,
		hasMeta: Boolean,
		lastSyncEpochMs: Long,
		entryCount: Int,
		lastRemovalCheckEpochMs: Long,
		nowMs: Long,
	): SearchIndexSyncKind {
		val needsFull = forceFull || !hasMeta || lastSyncEpochMs <= 0L || entryCount <= 0
		if (needsFull) {
			return if (!hasMeta || entryCount <= 0) SearchIndexSyncKind.FIRST_BUILD else SearchIndexSyncKind.REBUILD
		}
		val removalDue = nowMs - lastRemovalCheckEpochMs >= REMOVAL_CHECK_INTERVAL_MS
		return if (removalDue) SearchIndexSyncKind.LARGE_REFRESH else SearchIndexSyncKind.NONE
	}
}
