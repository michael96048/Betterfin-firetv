package org.jellyfin.androidtv.betterfin.profile

import android.content.Context
import androidx.core.content.edit

class AutoSignInStore(context: Context) {
	private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

	fun userId(serverId: String): String? =
		prefs.getString(userKey(serverId), null)?.takeIf { it.isNotBlank() }

	fun isEnabled(serverId: String, userId: String): Boolean =
		userId(serverId).equals(userId, ignoreCase = true)

	fun enable(serverId: String, userId: String) {
		if (serverId.isBlank() || userId.isBlank()) return
		prefs.edit { putString(userKey(serverId), userId) }
	}

	fun clear(serverId: String) {
		if (serverId.isBlank()) return
		prefs.edit { remove(userKey(serverId)) }
	}

	fun clearAll() {
		prefs.edit { clear() }
	}

	fun onUserActivated(serverId: String, userId: String) {
		val saved = userId(serverId) ?: return
		if (!saved.equals(userId, ignoreCase = true)) clear(serverId)
	}

	fun onSignedOut(serverId: String, userId: String) {
		if (isEnabled(serverId, userId)) clear(serverId)
	}

	fun setPending(enabled: Boolean) {
		prefs.edit { putBoolean(KEY_PENDING, enabled) }
	}

	fun consumePending(serverId: String, userId: String) {
		val pending = prefs.getBoolean(KEY_PENDING, false)
		prefs.edit { remove(KEY_PENDING) }
		if (pending) enable(serverId, userId)
	}

	companion object {
		const val PREFS_NAME = "betterfin_auto_sign_in"
		private const val KEY_PENDING = "pending"
		private fun userKey(serverId: String) = "user_${serverId.lowercase()}"
	}
}
