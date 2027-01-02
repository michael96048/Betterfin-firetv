package org.jellyfin.androidtv.betterfin.shuffle

/**
 * In-memory flag for the current Show-Shuffle playback session.
 * While active, Jellyfin watch-state reporting is suppressed and episodes start at 0:00.
 */
object ShowShuffleSession {
	@Volatile
	var active: Boolean = false
		private set

	@Volatile
	var playlistId: String? = null
		private set

	@Volatile
	var resumeEpisodeId: String? = null
		private set

	@Volatile
	var resumeMs: Long = 0L
		private set

	@JvmStatic
	@JvmOverloads
	fun begin(playlistId: String? = null, resumeEpisodeId: String? = null, resumePositionMs: Long = 0L) {
		active = true
		this.playlistId = playlistId
		this.resumeEpisodeId = resumeEpisodeId
		this.resumeMs = resumePositionMs.coerceAtLeast(0L)
	}

	@JvmStatic
	fun end() {
		active = false
		playlistId = null
		resumeEpisodeId = null
		resumeMs = 0L
	}

	@JvmStatic
	fun isActive(): Boolean = active

	@JvmStatic
	fun resumePositionMs(): Long = resumeMs
}
