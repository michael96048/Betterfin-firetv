package org.jellyfin.androidtv.betterfin.prefs

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jellyfin.androidtv.betterfin.BetterfinConstants
import org.jellyfin.androidtv.betterfin.showshuffle.ShowShuffleEngine
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.api.client.exception.ApiClientException
import org.jellyfin.sdk.api.client.extensions.displayPreferencesApi
import org.jellyfin.sdk.model.api.DisplayPreferencesDto
import org.jellyfin.sdk.model.api.ScrollDirection
import org.jellyfin.sdk.model.api.SortOrder
import timber.log.Timber

class BetterfinDisplayPreferences(
	private val api: ApiClient,
) {
	suspend fun readIds(prefsId: String, prefKey: String): List<String> {
		val prefs = load(prefsId) ?: return emptyList()
		return ShowShuffleEngine.parseIdList(prefs.customPrefs[prefKey])
	}

	suspend fun writeIds(prefsId: String, prefKey: String, ids: List<String>): Boolean {
		val prefs = load(prefsId) ?: emptyPreferences()
		val custom = prefs.customPrefs.toMutableMap()
		custom[prefKey] = ShowShuffleEngine.encodeIdList(ids)
		return save(prefsId, prefs.copy(customPrefs = custom))
	}

	suspend fun readShowPlaylistIds(playlistId: String): List<String> =
		readIds(BetterfinConstants.SHOW_PLAYLISTS_PREFS_ID, playlistId)

	suspend fun writeShowPlaylistIds(playlistId: String, ids: List<String>): Boolean =
		writeIds(BetterfinConstants.SHOW_PLAYLISTS_PREFS_ID, playlistId, ids)

	private suspend fun load(prefsId: String): DisplayPreferencesDto? = try {
		withContext(Dispatchers.IO) {
			api.displayPreferencesApi.getDisplayPreferences(
				displayPreferencesId = prefsId,
				client = BetterfinConstants.DISPLAY_PREFERENCES_CLIENT,
			).content
		}
	} catch (error: ApiClientException) {
		Timber.w(error, "Unable to read Betterfin display preferences $prefsId")
		null
	}

	private suspend fun save(prefsId: String, prefs: DisplayPreferencesDto): Boolean = try {
		withContext(Dispatchers.IO) {
			api.displayPreferencesApi.updateDisplayPreferences(
				displayPreferencesId = prefsId,
				client = BetterfinConstants.DISPLAY_PREFERENCES_CLIENT,
				data = prefs,
			)
		}
		true
	} catch (error: ApiClientException) {
		Timber.e(error, "Unable to save Betterfin display preferences $prefsId")
		false
	}

	private fun emptyPreferences() = DisplayPreferencesDto(
		primaryImageHeight = 0,
		primaryImageWidth = 0,
		customPrefs = emptyMap(),
		rememberIndexing = false,
		scrollDirection = ScrollDirection.HORIZONTAL,
		rememberSorting = false,
		showBackdrop = false,
		showSidebar = false,
		sortOrder = SortOrder.ASCENDING,
	)
}
