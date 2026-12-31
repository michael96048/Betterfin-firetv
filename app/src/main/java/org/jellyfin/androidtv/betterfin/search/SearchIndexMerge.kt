package org.jellyfin.androidtv.betterfin.search

import org.jellyfin.sdk.model.api.BaseItemDto

object SearchIndexMerge {
	fun applyChanges(
		current: List<SearchIndexEntry>,
		upserts: List<SearchIndexEntry>,
		removedIds: Collection<String>,
	): List<SearchIndexEntry> {
		val removed = removedIds.map { it.lowercase() }.toSet()
		val byId = linkedMapOf<String, SearchIndexEntry>()
		for (entry in current) {
			if (entry.id.lowercase() !in removed) byId[entry.id.lowercase()] = entry
		}
		for (entry in upserts) {
			val key = entry.id.lowercase()
			if (key !in removed) byId[key] = entry
		}
		return byId.values.toList()
	}

	fun dropMissing(current: List<SearchIndexEntry>, liveIds: Set<String>): List<SearchIndexEntry> {
		val live = liveIds.map { it.lowercase() }.toSet()
		return current.filter { it.id.lowercase() in live }
	}

	fun localMatches(entries: List<SearchIndexEntry>, query: String, limit: Int = 40): List<SearchIndexEntry> {
		return entries
			.mapNotNull { entry ->
				val score = maxOf(
					SearchResultFilter.score(query, entry.name, entry.originalTitle),
					SearchResultFilter.score(query, entry.sortName, null),
				)
				if (score >= 40) entry to score else null
			}
			.sortedByDescending { it.second }
			.take(limit)
			.map { it.first }
	}

	fun mergeResults(
		local: List<BaseItemDto>,
		server: List<BaseItemDto>,
		query: String,
		limit: Int = 40,
	): List<BaseItemDto> {
		val byId = linkedMapOf<String, BaseItemDto>()
		for (item in local) byId[item.id.toString().lowercase()] = item
		for (item in server) byId[item.id.toString().lowercase()] = item
		return byId.values
			.sortedByDescending { item ->
				maxOf(
					SearchResultFilter.score(query, item.name, item.originalTitle),
					SearchResultFilter.score(query, item.sortName, null),
				)
			}
			.take(limit)
	}
}
