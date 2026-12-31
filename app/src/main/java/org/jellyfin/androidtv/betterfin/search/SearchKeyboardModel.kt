package org.jellyfin.androidtv.betterfin.search

/**
 * In-app search keyboard state. The Fire TV search screen edits this model
 * instead of opening the system keyboard.
 */
class SearchKeyboardModel(
	initialQuery: String = "",
) {
	var query: String = initialQuery.take(MAX_QUERY_LENGTH)
		private set

	fun type(text: String) {
		if (text.isEmpty()) return
		val next = query + text
		query = next.take(MAX_QUERY_LENGTH)
	}

	fun typeCharacter(character: Char) {
		if (character.isISOControl()) return
		type(character.toString())
	}

	fun backspace() {
		if (query.isEmpty()) return
		query = query.dropLast(1)
	}

	fun clear() {
		query = ""
	}

	fun selectSuggestion(title: String) {
		query = title.trim().take(MAX_QUERY_LENGTH)
	}

	companion object {
		const val MAX_QUERY_LENGTH = 80
		const val COLUMNS = 6

		val keys: List<String> = buildList {
			addAll(('a'..'z').map { it.toString() })
			addAll(('0'..'9').map { it.toString() })
		}
	}
}
