package org.jellyfin.androidtv.betterfin.shuffle

/**
 * In-memory flag for the current Show-Shuffle playback session.
 * While active, Jellyfin watch-state reporting is suppressed and episodes start at 0:00.
 */
object ShowShuffleSession {
	@Volatile
	var active: Boolean = false
		private set

	@JvmStatic
	fun begin() {
		active = true
	}

	@JvmStatic
	fun end() {
		active = false
	}

	@JvmStatic
	fun isActive(): Boolean = active
}
