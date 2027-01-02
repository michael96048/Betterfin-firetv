package org.jellyfin.androidtv.betterfin.trial

object LifetimePrice {
	const val DEFAULT = "$2.99"

	fun display(price: String?): String {
		val value = price?.trim().orEmpty()
		return value.ifEmpty { DEFAULT }
	}
}
