package org.jellyfin.androidtv.betterfin.search

import android.content.Context
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

class SearchIndexStore(context: Context) {
	private val directory = File(context.filesDir, DIRECTORY).apply { mkdirs() }
	private val json = Json {
		ignoreUnknownKeys = true
		encodeDefaults = true
	}

	fun read(serverId: String, userId: String): SearchIndexSnapshot? {
		val file = fileFor(serverId, userId)
		if (!file.exists()) return null
		return runCatching { json.decodeFromString<SearchIndexSnapshot>(file.readText()) }.getOrNull()
	}

	fun write(snapshot: SearchIndexSnapshot) {
		val file = fileFor(snapshot.serverId, snapshot.userId)
		val temp = File(directory, "${file.name}.tmp")
		temp.writeText(json.encodeToString(snapshot))
		if (!temp.renameTo(file)) {
			file.writeText(temp.readText())
			temp.delete()
		}
	}

	fun clear(serverId: String, userId: String) {
		fileFor(serverId, userId).delete()
	}

	fun clearAll() {
		directory.listFiles()?.forEach { it.delete() }
	}

	private fun fileFor(serverId: String, userId: String): File =
		File(directory, "${serverId.lowercase()}_${userId.lowercase()}.json")

	companion object {
		const val DIRECTORY = "betterfin_search_index"
	}
}
