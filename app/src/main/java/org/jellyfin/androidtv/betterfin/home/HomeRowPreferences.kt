package org.jellyfin.androidtv.betterfin.home

data class HomeRowPreference(
	val id: String,
	val visible: Boolean = true,
)

object HomeRowCatalog {
	const val CONTINUE_WATCHING = "continue_watching"
	const val NEXT_UP = "next_up"
	const val PINNED_PLAYLISTS = "pinned_playlists"
	const val RECOMMENDED = "recommended"
	const val LIBRARIES = "libraries"
	const val LATEST = "latest"
	const val LIVE_TV = "live_tv"

	val defaultOrder = listOf(
		PINNED_PLAYLISTS,
		RECOMMENDED,
		CONTINUE_WATCHING,
		NEXT_UP,
		LIBRARIES,
		LATEST,
		LIVE_TV,
	)

	fun normalize(saved: List<HomeRowPreference>): List<HomeRowPreference> {
		val byId = saved.associateBy { it.id }
		val ordered = saved.map { it.id }.filter { it in defaultOrder }.distinct().toMutableList()
		for (id in defaultOrder) {
			if (id !in ordered) ordered += id
		}
		return ordered.map { id -> HomeRowPreference(id, byId[id]?.visible ?: true) }
	}

	fun move(rows: List<HomeRowPreference>, id: String, delta: Int): List<HomeRowPreference> {
		val mutable = rows.toMutableList()
		val index = mutable.indexOfFirst { it.id == id }
		if (index < 0) return rows
		val target = (index + delta).coerceIn(0, mutable.lastIndex)
		if (target == index) return rows
		val item = mutable.removeAt(index)
		mutable.add(target, item)
		return mutable
	}

	fun encode(rows: List<HomeRowPreference>): String =
		rows.joinToString(";") { "${it.id}=${if (it.visible) 1 else 0}" }

	fun decode(raw: String?): List<HomeRowPreference> {
		if (raw.isNullOrBlank()) return normalize(emptyList())
		val parsed = raw.split(';').mapNotNull { token ->
			val parts = token.split('=', limit = 2)
			if (parts.size != 2) return@mapNotNull null
			HomeRowPreference(parts[0], parts[1] != "0")
		}
		return normalize(parsed)
	}
}
