package org.jellyfin.androidtv.betterfin.home

import android.content.Context
import androidx.core.content.edit

class HomeSnapshotStore(context: Context) {
	private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

	fun readContinueWatching(serverId: String, userId: String): String? =
		prefs.getString(key("cw", serverId, userId), null)

	fun writeContinueWatching(serverId: String, userId: String, json: String) {
		prefs.edit { putString(key("cw", serverId, userId), json) }
	}

	fun readRecommended(serverId: String, userId: String): String? =
		prefs.getString(key("rec", serverId, userId), null)

	fun writeRecommended(serverId: String, userId: String, json: String) {
		prefs.edit { putString(key("rec", serverId, userId), json) }
	}

	private fun key(kind: String, serverId: String, userId: String) =
		"${kind}_${serverId.lowercase()}_${userId.lowercase()}"

	companion object {
		const val PREFS_NAME = "betterfin_home_snapshots"
	}
}
