package org.jellyfin.androidtv.betterfin

/**
 * Picks the Logo image for a library item.
 * Episodes and seasons use the parent series logo when they have no logo of their own.
 * The BlurHash is retained only as item metadata and is never used for display.
 */
object LogoRequest {
	data class Source(
		val itemId: String,
		val tag: String,
		val blurHash: String?,
	)

	fun resolve(
		itemId: String,
		logoTag: String?,
		logoBlurHash: String?,
		parentLogoItemId: String?,
		parentLogoTag: String?,
		parentLogoBlurHash: String?,
	): Source? {
		if (!logoTag.isNullOrBlank()) {
			return Source(itemId = itemId, tag = logoTag, blurHash = logoBlurHash)
		}
		if (!parentLogoItemId.isNullOrBlank() && !parentLogoTag.isNullOrBlank()) {
			return Source(itemId = parentLogoItemId, tag = parentLogoTag, blurHash = parentLogoBlurHash)
		}
		return null
	}

	fun displayBlurHash(source: Source?): String? = null
}
