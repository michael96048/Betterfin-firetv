package org.jellyfin.androidtv.betterfin

import org.jellyfin.androidtv.BuildConfig
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object AppBuildInfo {
	private val displayFormat = DateTimeFormatter.ofPattern("MMM d, yyyy h:mm a z", Locale.US)

	fun versionLabel(
		versionName: String = BuildConfig.VERSION_NAME,
		versionCode: Int = BuildConfig.VERSION_CODE,
		buildTimeUtc: String = BuildConfig.BUILD_TIME_UTC,
		zoneId: ZoneId = ZoneId.systemDefault(),
	): String {
		val version = "v$versionName ($versionCode)"
		val built = formatBuildTime(buildTimeUtc, zoneId) ?: return version
		return "$version - Built $built"
	}

	fun formatBuildTime(buildTimeUtc: String, zoneId: ZoneId = ZoneId.systemDefault()): String? {
		val instant = runCatching { Instant.parse(buildTimeUtc) }.getOrNull() ?: return null
		return displayFormat.withZone(zoneId).format(instant)
	}
}
