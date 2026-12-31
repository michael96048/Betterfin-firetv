package org.jellyfin.androidtv.betterfin

/**
 * Details artwork is shown only after a successful image load.
 * A missing or failed logo never falls back to a colored placeholder block.
 */
object DetailsHeaderImage {
	fun visibleAfterLoad(imageUrl: String?, loaded: Boolean): Boolean =
		!imageUrl.isNullOrBlank() && loaded
}
