package org.jellyfin.androidtv.betterfin.profile

import android.view.KeyEvent
import org.jellyfin.androidtv.betterfin.ui.RemoteSelectKeys

enum class StartupDestination {
	WHO_WATCHING,
	HOME,
	SERVER_SETUP,
}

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

	fun coldLaunchDestination(
		enabled: Boolean,
		storedUserCount: Int,
		hasSession: Boolean,
		completed: Boolean,
	): StartupDestination = when {
		shouldPresentPicker(enabled, storedUserCount, completed) -> StartupDestination.WHO_WATCHING
		hasSession -> StartupDestination.HOME
		storedUserCount >= 1 -> StartupDestination.WHO_WATCHING
		else -> StartupDestination.SERVER_SETUP
	}

	fun blocksSavedSessionResume(pickerVisible: Boolean, explicitSelect: Boolean): Boolean =
		pickerVisible && !explicitSelect
}
