package org.jellyfin.androidtv.betterfin

/**
 * Details logos never use a BlurHash or any other placeholder.
 * The title stays visible until the real logo loads, and returns if the load fails.
 */
object DetailsHeaderImage {
	data class LogoLoad(
		val url: String?,
		val blurHash: String? = null,
		val placeholder: String? = null,
	) {
		val drawPlaceholder: Boolean get() = blurHash != null || placeholder != null
	}

	fun visibleAfterLoad(imageUrl: String?, loaded: Boolean): Boolean =
		!imageUrl.isNullOrBlank() && loaded

	fun showTitle(imageUrl: String?, loaded: Boolean): Boolean =
		!visibleAfterLoad(imageUrl, loaded)

	fun logoLoad(url: String?, @Suppress("UNUSED_PARAMETER") blurHash: String?): LogoLoad =
		LogoLoad(url = url, blurHash = null, placeholder = null)
}
