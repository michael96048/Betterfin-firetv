package org.jellyfin.androidtv.betterfin.quality

import android.content.Context
import androidx.core.content.edit
import org.jellyfin.androidtv.auth.repository.SessionRepository

class QualityUpgradeWatchRepository(
	context: Context,
	private val sessionRepository: SessionRepository,
) {
	private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

	fun isWatching(itemId: String): Boolean = load().contains(itemId.lowercase())

	fun watch(itemId: String) {
		val next = load().toMutableSet()
		next += itemId.lowercase()
		save(next)
	}

	fun remove(itemId: String) {
		val next = load().toMutableSet()
		next -= itemId.lowercase()
		save(next)
	}

	fun watchedIds(): Set<String> = load()

	private fun key(): String? {
		val session = sessionRepository.currentSession.value ?: return null
		return "${session.serverId}:${session.userId}"
	}

	private fun load(): Set<String> {
		val key = key() ?: return emptySet()
		return prefs.getStringSet(key, emptySet()).orEmpty()
	}

	private fun save(ids: Set<String>) {
		val key = key() ?: return
		prefs.edit { putStringSet(key, ids) }
	}

	companion object {
		const val PREFS_NAME = "betterfin_quality_upgrade_watch"
	}
}

object QualityUpgradePinning {
	fun <T> prependUpgraded(
		recommendations: List<T>,
		upgraded: List<T>,
		idOf: (T) -> String,
	): List<T> {
		val seen = mutableSetOf<String>()
		val pinned = mutableListOf<T>()
		for (item in upgraded + recommendations) {
			val id = idOf(item).lowercase()
			if (seen.add(id)) pinned += item
		}
		return pinned
	}
}
