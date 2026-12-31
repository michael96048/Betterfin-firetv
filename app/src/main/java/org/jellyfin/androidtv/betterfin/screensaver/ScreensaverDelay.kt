package org.jellyfin.androidtv.betterfin.screensaver

import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes

/**
 * Per-device Betterfin screensaver delay. [OFF_MS] disables the screensaver.
 * The stored timeout is kept when the user chooses Off, so turning it back on
 * restores the previous delay.
 */
object ScreensaverDelay {
	const val OFF_MS = 0L
	val DEFAULT = 5.minutes
	val CHOICES_MINUTES = listOf(1, 2, 5, 10, 15, 30)

	fun choiceMs(enabled: Boolean, storedTimeoutMs: Long): Long {
		if (!enabled) return OFF_MS
		val allowed = CHOICES_MINUTES.any { minutes -> minutes.minutes.inWholeMilliseconds == storedTimeoutMs }
		return if (allowed) storedTimeoutMs else DEFAULT.inWholeMilliseconds
	}

	fun timeout(enabled: Boolean, storedTimeoutMs: Long): Duration? {
		if (!enabled) return null
		return choiceMs(enabled = true, storedTimeoutMs = storedTimeoutMs).milliseconds
	}

	fun timeoutAfterChoice(choiceMs: Long, previousTimeoutMs: Long): Long {
		if (choiceMs == OFF_MS) return previousTimeoutMs
		return choiceMs(enabled = true, storedTimeoutMs = choiceMs)
	}

	fun minutesOf(choiceMs: Long): Int = (choiceMs / 1.minutes.inWholeMilliseconds).toInt()
}
