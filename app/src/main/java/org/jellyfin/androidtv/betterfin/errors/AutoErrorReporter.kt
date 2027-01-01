package org.jellyfin.androidtv.betterfin.errors

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.jellyfin.androidtv.betterfin.BetterfinConstants
import org.jellyfin.androidtv.betterfin.api.BetterfinApiClient
import org.jellyfin.androidtv.preference.UserPreferences
import org.json.JSONObject

class AutoErrorReporter(
	private val api: BetterfinApiClient,
	private val userPreferences: UserPreferences,
) {
	private val recent = LinkedHashMap<String, Long>()
	private val scope = CoroutineScope(Dispatchers.IO)

	fun report(throwable: Throwable) {
		if (!userPreferences[UserPreferences.autoSendErrorReports]) return
		val summary = ErrorReportSanitizer.summary(throwable)
		val key = summary.take(120)
		val now = System.currentTimeMillis()
		synchronized(recent) {
			recent.entries.removeIf { now - it.value > WINDOW_MS }
			if (recent.containsKey(key)) return
			if (recent.size >= MAX_PER_WINDOW) return
			recent[key] = now
		}
		scope.launch {
			val payload = JSONObject()
				.put("type", "bug")
				.put("platform", BetterfinConstants.PLATFORM)
				.put("appVersion", "v${BetterfinConstants.VERSION_NAME}")
				.put("message", summary)
			api.submitFeedback(payload)
		}
	}

	companion object {
		private const val WINDOW_MS = 15 * 60 * 1000L
		private const val MAX_PER_WINDOW = 5
	}
}
