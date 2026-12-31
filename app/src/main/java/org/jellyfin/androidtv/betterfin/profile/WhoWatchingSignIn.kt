package org.jellyfin.androidtv.betterfin.profile

import android.view.KeyEvent
import org.jellyfin.androidtv.betterfin.ui.RemoteSelectKeys

object WhoWatchingSignIn {
	fun acceptsSelect(keyCode: Int, action: Int): Boolean =
		action == KeyEvent.ACTION_UP && RemoteSelectKeys.isSelectKey(keyCode)

	fun acceptsFocusChange(): Boolean = false

	fun acceptsTimer(): Boolean = false

	fun shouldPresentPicker(
		enabled: Boolean,
		storedUserCount: Int,
		completed: Boolean,
	): Boolean = enabled && storedUserCount >= 1 && !completed

	fun blocksSavedSessionResume(pickerVisible: Boolean, explicitSelect: Boolean): Boolean =
		pickerVisible && !explicitSelect
}
