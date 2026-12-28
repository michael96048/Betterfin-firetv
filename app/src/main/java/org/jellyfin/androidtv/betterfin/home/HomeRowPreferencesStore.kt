package org.jellyfin.androidtv.betterfin.home

import android.content.Context
import androidx.core.content.edit

class HomeRowPreferencesStore(context: Context) {
	private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

	fun load(userId: String): List<HomeRowPreference> =
		HomeRowCatalog.decode(prefs.getString(userId.lowercase(), null))

	fun save(userId: String, rows: List<HomeRowPreference>) {
		prefs.edit { putString(userId.lowercase(), HomeRowCatalog.encode(rows)) }
	}

	companion object {
		const val PREFS_NAME = "betterfin_home_rows"
	}
}
