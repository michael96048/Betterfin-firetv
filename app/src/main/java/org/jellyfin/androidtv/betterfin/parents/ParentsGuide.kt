package org.jellyfin.androidtv.betterfin.parents

import org.jellyfin.sdk.model.api.BaseItemDto

data class ParentsGuideContent(
	val ratingLabel: String,
	val ratingExplanation: String,
	val customRatingNote: String?,
	val genres: List<String>,
	val tags: List<String>,
	val imdbGuideUrl: String?,
)

object ParentsGuide {
	private val descriptorMeanings = mapOf(
		"D" to "suggestive dialogue",
		"L" to "coarse language",
		"S" to "sexual content",
		"V" to "violence",
		"FV" to "fantasy violence",
	)

	fun build(item: BaseItemDto): ParentsGuideContent {
		val official = item.officialRating?.trim().orEmpty()
		val custom = item.customRating?.trim().orEmpty()
		val ratingLabel = official.ifBlank { "Not Rated" }
		val customNote = custom.takeIf { it.isNotBlank() && !it.equals(official, ignoreCase = true) }
			?.let { "Custom rating: $it" }

		return ParentsGuideContent(
			ratingLabel = ratingLabel,
			ratingExplanation = explainRating(official),
			customRatingNote = customNote,
			genres = item.genres.orEmpty().map { it.trim() }.filter { it.isNotEmpty() },
			tags = item.tags.orEmpty().map { it.trim() }.filter { it.isNotEmpty() },
			imdbGuideUrl = imdbParentalGuideUrl(item.providerIds?.mapValues { it.value.orEmpty() }),
		)
	}

	fun imdbParentalGuideUrl(providerIds: Map<String, String>?): String? {
		val raw = providerIds.orEmpty().entries
			.firstOrNull { it.key.equals("Imdb", ignoreCase = true) }
			?.value
			?.trim()
			.orEmpty()
		val id = raw.takeIf { it.matches(Regex("^tt\\d+$", RegexOption.IGNORE_CASE)) } ?: return null
		return "https://www.imdb.com/title/${id.lowercase()}/parentalguide"
	}

	fun explainRating(raw: String?): String {
		val rating = raw?.trim().orEmpty()
		if (rating.isEmpty() || rating.equals("NR", true) || rating.equals("Unrated", true) || rating.equals("Not Rated", true)) {
			return "Not Rated — no content rating is set in Jellyfin metadata."
		}

		val normalized = rating.uppercase()
		val descriptors = parseDescriptors(normalized)
		val base = stripDescriptors(normalized)
		val meaning = baseMeaning(base)
			?: "This rating is $rating. Check local guidance for what that rating means in your region."
		if (descriptors.isEmpty()) return meaning
		val descriptorText = descriptors.joinToString(", ") { code ->
			"$code means ${descriptorMeanings[code]}"
		}
		return "$meaning Content descriptors: $descriptorText."
	}

	private fun parseDescriptors(rating: String): List<String> {
		val tokens = rating
			.replace('-', ' ')
			.split(Regex("\\s+"))
			.filter { it.isNotBlank() }
		return tokens.drop(1).flatMap { token ->
			when (token) {
				"FV", "D", "L", "S", "V" -> listOf(token)
				else -> emptyList()
			}
		}.ifEmpty {
			if (rating.endsWith("-FV") || rating.endsWith(" FV")) listOf("FV") else emptyList()
		}
	}

	private fun stripDescriptors(rating: String): String {
		var value = rating.replace(Regex("\\s+(D|L|S|V|FV)\\b"), "")
		if (value.endsWith("-FV")) value = value.removeSuffix("-FV")
		return value.trim()
	}

	private fun baseMeaning(rating: String): String? = when (rating) {
		"G" -> "G means General Audiences. All ages admitted."
		"PG" -> "PG means Parental Guidance Suggested. Some material may not be suitable for children."
		"PG-13" -> "PG-13 means Parents Strongly Cautioned. Some material may be inappropriate for children under 13."
		"R" -> "R means Restricted. Under 17 requires an accompanying parent or adult guardian."
		"NC-17" -> "NC-17 means Adults Only. No one 17 and under admitted."
		"TV-Y" -> "TV-Y is designed to be appropriate for all children."
		"TV-Y7" -> "TV-Y7 is designed for children age 7 and above."
		"TV-Y7-FV" -> "TV-Y7-FV is designed for children age 7 and above and contains fantasy violence."
		"TV-G" -> "TV-G is suitable for all ages."
		"TV-PG" -> "TV-PG means parental guidance is suggested. Some material may not be suitable for younger children."
		"TV-14" -> "TV-14 means parents are strongly cautioned. Some material may be unsuitable for children under 14."
		"TV-MA" -> "TV-MA is specifically designed to be viewed by adults and may be unsuitable for children under 17."
		"U" -> "U means suitable for all."
		"12A", "12" -> "12A/12 means suitable for viewers 12 and over, with younger children accompanied by an adult where required."
		"15" -> "15 means suitable only for viewers 15 and over."
		"18" -> "18 means suitable only for adults."
		"14A" -> "14A means suitable for viewers 14 and over. Under 14 must be accompanied by an adult."
		"18A" -> "18A means suitable for viewers 18 and over. Under 18 must be accompanied by an adult."
		"M" -> "M means mature. Recommended for mature audiences."
		"MA15+" -> "MA15+ means not suitable for people under 15."
		"R18+" -> "R18+ means restricted to adults 18 and over."
		else -> null
	}
}
