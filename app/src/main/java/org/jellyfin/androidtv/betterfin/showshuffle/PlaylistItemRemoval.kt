package org.jellyfin.androidtv.betterfin.showshuffle

data class PlaylistEntryRef(
	val id: String,
	val playlistItemId: String?,
	val type: String?,
	val seriesId: String?,
)

/**
 * Collect Jellyfin playlist entry ids for removal. The API requires
 * `playlistItemId` values from `GET /Playlists/{playlistId}/Items`, never the
 * base media `id`.
 */
object PlaylistItemRemoval {
	fun entryIdsForRemoval(
		entries: List<PlaylistEntryRef>,
		targetId: String,
		targetType: String?,
		targetSeriesId: String? = null,
		targetPlaylistItemId: String? = null,
	): List<String> {
		val wanted = linkedSetOf<String>()
		targetPlaylistItemId?.trim()?.takeIf { it.isNotEmpty() }?.let(wanted::add)

		val kind = targetType?.lowercase().orEmpty()
		for (entry in entries) {
			val entryId = entry.playlistItemId?.trim().orEmpty()
			if (entryId.isEmpty()) continue
			if (matchesTarget(entry, targetId, kind, targetSeriesId)) {
				wanted += entryId
			}
		}
		return wanted.toList()
	}

	private fun matchesTarget(
		entry: PlaylistEntryRef,
		targetId: String,
		targetType: String,
		targetSeriesId: String?,
	): Boolean {
		if (entry.id.equals(targetId, ignoreCase = true)) return true

		if (targetType == "series") {
			val entryKind = entry.type?.lowercase().orEmpty()
			if (entryKind == "episode" && entry.seriesId.equals(targetId, ignoreCase = true)) return true
			if (entryKind == "series" && entry.id.equals(targetId, ignoreCase = true)) return true
		}

		if (targetType == "episode" && !targetSeriesId.isNullOrBlank()) {
			return entry.id.equals(targetId, ignoreCase = true)
		}

		return false
	}
}
