package org.jellyfin.androidtv.util.sdk

import android.content.Intent
import androidx.core.net.toUri
import org.jellyfin.sdk.model.api.BaseItemDto

object TrailerUtils {
	private const val YOUTUBE_HOST = "youtube.com"
	private const val YOUTUBE_ID_PARAMETER = "v"
	private const val YOUTUBE_URL = "https://youtube.com/watch?v="
	private const val YOUTUBE_ID_LENGTH = 11

	@JvmStatic
	fun firstRemoteTrailerUrl(item: BaseItemDto): String? =
		item.remoteTrailers.orEmpty()
			.mapNotNull { it.url?.trim()?.takeIf(String::isNotEmpty) }
			.firstOrNull()

	@JvmStatic
	fun getExternalTrailerIntent(src: String): Intent {
		val uri = src.toUri()

		// Recreate YouTube urls so ACTION_VIEW opens a standard watch link
		if (uri.host?.endsWith(YOUTUBE_HOST) == true) {
			val id = uri.getQueryParameter(YOUTUBE_ID_PARAMETER).orEmpty()
			if (id.length == YOUTUBE_ID_LENGTH) return Intent(Intent.ACTION_VIEW, "$YOUTUBE_URL$id".toUri())
		}

		return Intent(Intent.ACTION_VIEW, uri)
	}

	@JvmStatic
	fun hasLocalTrailers(item: BaseItemDto): Boolean =
		(item.localTrailerCount ?: 0) > 0

	@JvmStatic
	fun hasRemoteTrailers(item: BaseItemDto): Boolean =
		firstRemoteTrailerUrl(item) != null

	@JvmStatic
	fun hasPlayableTrailers(item: BaseItemDto): Boolean =
		hasLocalTrailers(item) || hasRemoteTrailers(item)
}
