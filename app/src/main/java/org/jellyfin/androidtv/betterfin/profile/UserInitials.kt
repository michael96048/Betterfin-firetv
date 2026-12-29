package org.jellyfin.androidtv.betterfin.profile

object UserInitials {
	fun from(name: String?): String {
		val trimmed = name?.trim().orEmpty()
		if (trimmed.isEmpty()) return "?"

		val words = trimmed.split(Regex("\\s+")).filter { it.isNotEmpty() }
		if (words.size >= 2) {
			return "${words[0].first().uppercaseChar()}${words[1].first().uppercaseChar()}"
		}

		val word = words.first()
		val uppercaseLetters = word.filter { it.isUpperCase() }
		if (uppercaseLetters.length >= 2 && word.any { it.isLowerCase() }) {
			return "${uppercaseLetters[0]}${uppercaseLetters[1]}"
		}

		return word.take(2).uppercase()
	}
}
