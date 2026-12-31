package org.jellyfin.androidtv.betterfin.profile

import android.content.Context
import androidx.core.content.edit

class WhoWatchingStore(context: Context) {
	private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

	fun isEnabled(): Boolean = prefs.getBoolean(KEY_ENABLED, true)

	fun setEnabled(enabled: Boolean) {
		prefs.edit { putBoolean(KEY_ENABLED, enabled) }
	}

	fun pinHash(userId: String): String? = prefs.getString(pinKey(userId), null)

	fun setPin(userId: String, pin: String?) {
		prefs.edit {
			if (pin.isNullOrBlank()) remove(pinKey(userId))
			else putString(pinKey(userId), ProfilePinHasher.hash(userId, pin))
		}
	}

	fun hasPin(userId: String): Boolean = !pinHash(userId).isNullOrBlank()

	fun lastUserId(): String? = prefs.getString(KEY_LAST_USER, null)

	fun setLastUserId(userId: String) {
		prefs.edit { putString(KEY_LAST_USER, userId) }
	}

	companion object {
		const val PREFS_NAME = "betterfin_who_watching"
		private const val KEY_ENABLED = "enabled"
		private const val KEY_LAST_USER = "last_user"
		private fun pinKey(userId: String) = "pin_$userId"
	}
}
