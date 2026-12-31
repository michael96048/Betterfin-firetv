package org.jellyfin.androidtv.betterfin

import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.platform.ComposeView
import org.jellyfin.androidtv.ui.base.JellyfinTheme
import org.jellyfin.androidtv.ui.navigation.LocalRouter
import org.jellyfin.androidtv.ui.navigation.Router
import org.jellyfin.androidtv.ui.navigation.focus.FocusPersistManager
import org.jellyfin.androidtv.ui.navigation.focus.LocalFocusPersistManager
import org.jellyfin.androidtv.ui.settings.screen.SettingsMainScreen
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SettingsMainScreenTest {
	@Test
	fun settingsMainScreenRendersWithoutCrashing() {
		val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
		val router = Router(routes = emptyMap(), backStack = mutableStateListOf())
		val compose = ComposeView(activity).apply {
			setContent {
				JellyfinTheme {
					CompositionLocalProvider(
						LocalRouter provides router,
						LocalFocusPersistManager provides FocusPersistManager(),
					) {
						SettingsMainScreen()
					}
				}
			}
		}
		activity.setContentView(compose)
		compose.measure(
			View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.EXACTLY),
			View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
		)
		compose.layout(0, 0, compose.measuredWidth, compose.measuredHeight)
	}
}
