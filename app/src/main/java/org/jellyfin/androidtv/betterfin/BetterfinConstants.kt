package org.jellyfin.androidtv.betterfin

import org.jellyfin.androidtv.BuildConfig

object BetterfinConstants {
	const val DISPLAY_PREFERENCES_CLIENT = "Betterfin"
	const val SHOW_PLAYLISTS_PREFS_ID = "betterfinshowplaylists"
	const val PINNED_PLAYLISTS_PREFS_ID = "betterfinpinnedshowplaylists"
	const val PINNED_PLAYLISTS_PREF_KEY = "playlistIds"
	const val HIDDEN_NEXT_UP_PREFS_ID = "betterfinnextuphidden"
	const val HIDDEN_NEXT_UP_PREF_KEY = "seriesIds"
	const val MAX_EPISODES_PER_SHOW = 500
	const val MAX_QUEUE_EPISODES = 2000
	const val RECENTLY_PLAYED_COOLDOWN_DAYS = 30
	const val LEAST_RECENTLY_PLAYED_FALLBACK = 10
	const val VERSION_NAME = "0.9.19"
	val PLATFORM: String = BuildConfig.BETTERFIN_PLATFORM
	const val BETTERFIN_API_BASE_URL = "https://betterfin.pages.dev"
	const val PRIVACY_URL = "https://betterfin.pages.dev/privacy"
	const val TERMS_URL = "https://betterfin.pages.dev/terms"
	const val DEVICE_HASH_SALT = "betterfin-firetv-v1"
	const val TRIAL_DAYS = 14
}
