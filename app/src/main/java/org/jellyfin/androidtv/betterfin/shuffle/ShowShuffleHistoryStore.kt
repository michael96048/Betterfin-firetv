package org.jellyfin.androidtv.betterfin.shuffle

import android.content.Context
import androidx.core.content.edit

/**
 * Device-local recently-shuffled timestamps. Show-Shuffle never stores resume
 * positions or series progress here.
 */
class ShowShuffleHistoryStore(context: Context) {
	private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

	fun lastShuffledEpochSeconds(episodeId: String): Long =
		prefs.getLong(episodeId.lowercase(), 0L)

	fun markShuffled(episodeId: String, epochSeconds: Long = System.currentTimeMillis() / 1000L) {
		if (episodeId.isBlank()) return
		prefs.edit { putLong(episodeId.lowercase(), epochSeconds) }
	}

	companion object {
		const val PREFS_NAME = "betterfin_show_shuffle_history"
	}
}
