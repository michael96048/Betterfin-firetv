package org.jellyfin.androidtv.betterfin.genre

object GenreFilter {
	fun isAnime(genres: Collection<String>?, tags: Collection<String>?): Boolean {
		val genreHit = genres.orEmpty().any { it.equals("Anime", ignoreCase = true) }
		val tagHit = tags.orEmpty().any { it.equals("anime", ignoreCase = true) }
		return genreHit || tagHit
	}

	fun matchesSelectedGenre(
		selectedGenre: String,
		genres: Collection<String>?,
		tags: Collection<String>?,
		selectedGenres: Collection<String> = listOf(selectedGenre),
	): Boolean {
		val animeSelected = selectedGenres.any { it.equals("Anime", ignoreCase = true) }
		return when {
			selectedGenre.equals("Anime", ignoreCase = true) -> isAnime(genres, tags)
			selectedGenre.equals("Animation", ignoreCase = true) && !animeSelected ->
				genres.orEmpty().any { it.equals("Animation", ignoreCase = true) } && !isAnime(genres, tags)
			else -> genres.orEmpty().any { it.equals(selectedGenre, ignoreCase = true) }
		}
	}

	fun ensureAnimeOption(genreNames: List<String>, hasAnimeItems: Boolean): List<String> {
		if (!hasAnimeItems) return genreNames
		if (genreNames.any { it.equals("Anime", ignoreCase = true) }) return genreNames
		return (genreNames + "Anime").sortedBy { it.lowercase() }
	}
}
