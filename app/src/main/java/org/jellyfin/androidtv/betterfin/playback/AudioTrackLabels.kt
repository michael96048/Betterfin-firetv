package org.jellyfin.androidtv.betterfin.playback

object AudioTrackLabels {
	private val languageCodes = mapOf(
		"eng" to "EN", "en" to "EN",
		"jpn" to "JP", "ja" to "JP", "jp" to "JP",
		"spa" to "SP", "es" to "SP", "sp" to "SP",
		"fra" to "FR", "fre" to "FR", "fr" to "FR",
		"deu" to "DE", "ger" to "DE", "de" to "DE",
		"ita" to "IT", "it" to "IT",
		"por" to "PT", "pt" to "PT",
		"rus" to "RU", "ru" to "RU",
		"kor" to "KO", "ko" to "KO",
		"zho" to "ZH", "chi" to "ZH", "zh" to "ZH",
		"nld" to "NL", "dut" to "NL", "nl" to "NL",
		"swe" to "SV", "sv" to "SV",
		"nor" to "NO", "nb" to "NO", "nn" to "NO",
		"dan" to "DA", "da" to "DA",
		"fin" to "FI", "fi" to "FI",
		"pol" to "PL", "pl" to "PL",
		"tur" to "TR", "tr" to "TR",
		"ara" to "AR", "ar" to "AR",
		"hin" to "HI", "hi" to "HI",
		"tha" to "TH", "th" to "TH",
		"vie" to "VI", "vi" to "VI",
		"ind" to "ID", "id" to "ID",
		"ces" to "CS", "cze" to "CS", "cs" to "CS",
		"hun" to "HU", "hu" to "HU",
		"ron" to "RO", "rum" to "RO", "ro" to "RO",
		"ell" to "EL", "gre" to "EL", "el" to "EL",
		"heb" to "HE", "he" to "HE", "iw" to "HE",
		"ukr" to "UK", "uk" to "UK",
	)

	fun badgeLabel(language: String?, trackNumber: Int): String {
		val mapped = languageCode(language)
		return mapped ?: trackNumber.coerceAtLeast(1).toString()
	}

	fun languageCode(language: String?): String? {
		val raw = language?.trim()?.lowercase().orEmpty()
		if (isMissingLanguage(raw)) return null
		val primary = raw.substringBefore('-').substringBefore('_')
		languageCodes[primary]?.let { return it }
		if (primary.length >= 2 && primary.all { it.isLetter() }) {
			return primary.take(2).uppercase()
		}
		return null
	}

	private fun isMissingLanguage(raw: String): Boolean =
		raw.isEmpty() || raw == "und" || raw == "unknown" || raw == "mis"
}
