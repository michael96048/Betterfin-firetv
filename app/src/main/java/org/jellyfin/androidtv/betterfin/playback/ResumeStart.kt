package org.jellyfin.androidtv.betterfin.playback

object ResumeStart {
	const val EARLY_START_MS = 10_000L
	const val SEEK_EARLY_TOLERANCE_MS = 3_000L

	@JvmStatic
	fun ticksToMs(ticks: Long): Long = ticks / 10_000L

	@JvmStatic
	fun msToTicks(positionMs: Long): Long = positionMs * 10_000L

	@JvmStatic
	fun requestStartMs(savedPositionMs: Long, directPlay: Boolean): Long {
		val saved = savedPositionMs.coerceAtLeast(0L)
		if (directPlay || saved <= 0L) return saved
		return (saved - EARLY_START_MS).coerceAtLeast(0L)
	}

	@JvmStatic
	fun timelineRelativeToRequest(
		directPlay: Boolean,
		playerDurationMs: Long,
		itemDurationMs: Long,
		requestStartMs: Long,
	): Boolean {
		if (directPlay || requestStartMs <= 0L || playerDurationMs <= 0L || itemDurationMs <= 0L) return false
		return playerDurationMs + 5_000L < itemDurationMs
	}

	@JvmStatic
	fun playerSeekTargetMs(savedPositionMs: Long, requestStartMs: Long, relativeTimeline: Boolean): Long {
		val saved = savedPositionMs.coerceAtLeast(0L)
		if (!relativeTimeline) return saved
		return (saved - requestStartMs.coerceAtLeast(0L)).coerceAtLeast(0L)
	}

	@JvmStatic
	fun shouldSeekToSaved(currentMs: Long, savedMs: Long): Boolean {
		if (savedMs <= 0L) return false
		return currentMs + 250L < savedMs || currentMs > savedMs + 1_000L
	}

	@JvmStatic
	fun isMatroska(container: String?): Boolean {
		val value = container?.lowercase().orEmpty()
		return value.contains("mkv") || value.contains("matroska") || value.contains("webm")
	}

	@JvmStatic
	fun shouldRemuxDirectPlay(
		directPlay: Boolean,
		container: String?,
		seekableKnown: Boolean,
		seekable: Boolean,
		positionMs: Long,
	): Boolean {
		if (!directPlay || positionMs <= 0L) return false
		// Seekable files, including MKV with an index, stay on direct play.
		return seekableKnown && !seekable
	}

	@JvmStatic
	fun shouldCorrectEarlySeek(landedMs: Long, targetMs: Long, alreadyCorrected: Boolean): Boolean {
		if (alreadyCorrected) return false
		return landedMs < targetMs - SEEK_EARLY_TOLERANCE_MS
	}

	@JvmStatic
	fun nextQueueStartMs(): Long {
		if (org.jellyfin.androidtv.betterfin.shuffle.ShowShuffleSession.isActive()) {
			return org.jellyfin.androidtv.betterfin.shuffle.ShowShuffleSession.resumePositionMs()
		}
		val queueManager = org.koin.java.KoinJavaComponent.get<org.jellyfin.androidtv.ui.playback.VideoQueueManager>(
			org.jellyfin.androidtv.ui.playback.VideoQueueManager::class.java,
		)
		val queue = queueManager.getCurrentVideoQueue()
		val index = queueManager.getCurrentMediaPosition()
		val item = queue.getOrNull(index) ?: return 0L
		return ticksToMs(item.userData?.playbackPositionTicks ?: 0L)
	}
}
