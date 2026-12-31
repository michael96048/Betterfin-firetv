package org.jellyfin.androidtv.ui.playback

import org.jellyfin.androidtv.ui.InteractionTrackerViewModel
import org.koin.java.KoinJavaComponent.inject

class PlaybackOverlayFragmentHelper(
	val fragment: CustomPlaybackOverlayFragment
) {
	private val interactionTrackerViewModel: InteractionTrackerViewModel by inject(InteractionTrackerViewModel::class.java)
	private var screensaverLock: (() -> Unit)? = null

	fun setScreensaverLock(enabled: Boolean) {
		if (enabled && screensaverLock == null) {
			screensaverLock = interactionTrackerViewModel.addLifecycleLock(fragment.lifecycle)
		} else if (!enabled) {
			screensaverLock?.invoke()
			screensaverLock = null
		}
	}
}
