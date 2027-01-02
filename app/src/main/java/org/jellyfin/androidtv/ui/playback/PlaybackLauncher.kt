package org.jellyfin.androidtv.ui.playback

import android.content.Context
import org.jellyfin.androidtv.betterfin.quality.SessionBitrateStore
import org.jellyfin.androidtv.betterfin.ui.BetterfinActions
import org.jellyfin.androidtv.preference.UserPreferences
import org.jellyfin.androidtv.ui.navigation.ActivityDestinations
import org.jellyfin.androidtv.ui.navigation.Destinations
import org.jellyfin.androidtv.ui.navigation.NavigationRepository
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.MediaType
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/**
 * Utility class to launch the playback UI for an item.
 */
class PlaybackLauncher(
	private val mediaManager: MediaManager,
	private val videoQueueManager: VideoQueueManager,
	private val navigationRepository: NavigationRepository,
	private val userPreferences: UserPreferences,
) {
	private val BaseItemDto.supportsExternalPlayer
		get() = when (type) {
			BaseItemKind.MOVIE,
			BaseItemKind.EPISODE,
			BaseItemKind.VIDEO,
			BaseItemKind.SERIES,
			BaseItemKind.SEASON,
			BaseItemKind.RECORDING,
			BaseItemKind.TV_CHANNEL,
			BaseItemKind.PROGRAM,
				-> true

			else -> false
		}

	@JvmOverloads
	fun launch(
		context: Context,
		items: List<BaseItemDto>,
		position: Long? = null,
		replace: Boolean = false,
		itemsPosition: Int = 0,
		shuffle: Boolean = false,
	) {
		BetterfinActions.maybePromptEpisodeJump(context, items, position, replace, itemsPosition, shuffle) {
			launchInternal(context, items, position, replace, itemsPosition, shuffle, skipJumpPrompt = true)
		}
	}

	@JvmOverloads
	fun launchInternal(
		context: Context,
		items: List<BaseItemDto>,
		position: Long? = null,
		replace: Boolean = false,
		itemsPosition: Int = 0,
		shuffle: Boolean = false,
		skipJumpPrompt: Boolean = true,
		isShowShuffle: Boolean = false,
	) {
		if (isShowShuffle) {
			if (!org.jellyfin.androidtv.betterfin.shuffle.ShowShuffleSession.isActive()) {
				org.jellyfin.androidtv.betterfin.shuffle.ShowShuffleSession.begin()
			}
		} else {
			org.jellyfin.androidtv.betterfin.shuffle.ShowShuffleSession.end()
		}
		val position = if (isShowShuffle) {
			org.jellyfin.androidtv.betterfin.shuffle.ShowShuffleSession.resumePositionMs()
		} else {
			position
		}
		val isAudio = items.any { it.mediaType == MediaType.AUDIO }

		if (isAudio) {
			mediaManager.playNow(context, items, itemsPosition, shuffle)
			navigationRepository.navigate(Destinations.nowPlaying)
		} else {
			SessionBitrateStore.reset()
			val items = if (shuffle) items.shuffled() else items

			videoQueueManager.setCurrentVideoQueue(items.toList())
			videoQueueManager.setCurrentMediaPosition(itemsPosition)

			if (items.isEmpty()) return

			if (userPreferences[UserPreferences.useExternalPlayer] && items.all { it.supportsExternalPlayer }) {
				context.startActivity(ActivityDestinations.externalPlayer(context, position?.milliseconds ?: Duration.ZERO))
			} else if (!isShowShuffle && userPreferences[UserPreferences.playbackRewriteVideoEnabled]) {
				val destination = Destinations.videoPlayerNew(position)
				navigationRepository.navigate(destination, replace)
			} else {
				val destination = Destinations.videoPlayer(position)
				navigationRepository.navigate(destination, replace)
			}
		}
	}
}
