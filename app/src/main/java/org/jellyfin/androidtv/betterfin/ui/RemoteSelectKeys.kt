package org.jellyfin.androidtv.betterfin.ui

import android.view.KeyEvent

object RemoteSelectKeys {
	fun isSelectKey(keyCode: Int): Boolean =
		keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyCode == KeyEvent.KEYCODE_ENTER
}
