package org.jellyfin.androidtv.betterfin.playback

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Screen-on state for video playback only. The in-app screensaver does not use this.
 */
object PlaybackWakeState {
	private val _videoPlaying = MutableStateFlow(false)
	val videoPlaying = _videoPlaying.asStateFlow()

	@JvmStatic
	fun setVideoPlaying(playing: Boolean) {
		_videoPlaying.value = playing
	}
}
