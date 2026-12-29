package org.jellyfin.androidtv.betterfin.home

import org.jellyfin.sdk.model.api.BaseItemDto

data class HydratedHomeRows(
	val continueWatchingTitle: String,
	val recommendedTitle: String,
	val continueWatching: List<BaseItemDto>,
	val recommended: List<BaseItemDto>,
)

object HomeSnapshotHydration {
	const val CONTINUE_WATCHING_TITLE = "Continue Watching"
	const val RECOMMENDED_TITLE = "Recommended For You"

	fun apply(
		continueJson: String?,
		recommendedJson: String?,
		pendingHiddenIds: Set<String> = emptySet(),
	): HydratedHomeRows {
		val continueItems = HomeRowSnapshot.decode(continueJson).filter {
			it.id.toString().lowercase() !in pendingHiddenIds
		}
		val recommendedItems = HomeRowSnapshot.decode(recommendedJson).filter { item ->
			item.userData?.played != true
		}
		return HydratedHomeRows(
			continueWatchingTitle = CONTINUE_WATCHING_TITLE,
			recommendedTitle = RECOMMENDED_TITLE,
			continueWatching = continueItems,
			recommended = recommendedItems,
		)
	}

	fun safeApply(
		continueJson: String?,
		recommendedJson: String?,
		pendingHiddenIds: Set<String> = emptySet(),
	): HydratedHomeRows = runCatching {
		apply(continueJson, recommendedJson, pendingHiddenIds)
	}.getOrDefault(
		HydratedHomeRows(
			continueWatchingTitle = CONTINUE_WATCHING_TITLE,
			recommendedTitle = RECOMMENDED_TITLE,
			continueWatching = emptyList(),
			recommended = emptyList(),
		),
	)
}
