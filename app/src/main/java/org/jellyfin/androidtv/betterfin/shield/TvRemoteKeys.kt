package org.jellyfin.androidtv.betterfin.shield

import android.view.KeyEvent

/**
 * Maps Shield remote and game-controller buttons onto the TV keys the app already handles.
 */
object TvRemoteKeys {
	fun translate(keyCode: Int): Int = when (keyCode) {
		KeyEvent.KEYCODE_BUTTON_A -> KeyEvent.KEYCODE_DPAD_CENTER
		KeyEvent.KEYCODE_BUTTON_B -> KeyEvent.KEYCODE_BACK
		KeyEvent.KEYCODE_BUTTON_START -> KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
		KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_BUTTON_R2 -> KeyEvent.KEYCODE_MEDIA_FAST_FORWARD
		KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_BUTTON_L2 -> KeyEvent.KEYCODE_MEDIA_REWIND
		else -> keyCode
	}

	fun translated(event: KeyEvent): KeyEvent {
		val mapped = translate(event.keyCode)
		if (mapped == event.keyCode) return event
		return KeyEvent(
			event.downTime,
			event.eventTime,
			event.action,
			mapped,
			event.repeatCount,
			event.metaState,
			event.deviceId,
			event.scanCode,
			event.flags,
			event.source,
		)
	}
}
