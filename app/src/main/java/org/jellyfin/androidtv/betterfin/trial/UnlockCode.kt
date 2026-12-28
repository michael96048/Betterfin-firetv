package org.jellyfin.androidtv.betterfin.trial

object UnlockCode {
	private val pattern = Regex("^BF-[A-Z0-9]{4}-[A-Z0-9]{4}$")

	fun normalize(raw: String?): String = raw.orEmpty().trim().uppercase()

	fun isWellFormed(raw: String?): Boolean = pattern.matches(normalize(raw))
}
