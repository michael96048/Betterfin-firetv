package org.jellyfin.androidtv.betterfin.search

import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

object SearchSyncClock {
	/**
	 * Jellyfin serializes [LocalDateTime] with the device offset. The value must
	 * therefore be the local wall time for [epochMs], not a UTC wall time.
	 */
	fun minDateLastSaved(epochMs: Long, zone: ZoneId = ZoneId.systemDefault()): LocalDateTime =
		LocalDateTime.ofInstant(Instant.ofEpochMilli(epochMs), zone)
}
