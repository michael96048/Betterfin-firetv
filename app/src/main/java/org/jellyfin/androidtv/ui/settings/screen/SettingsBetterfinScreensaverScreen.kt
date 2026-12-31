package org.jellyfin.androidtv.ui.settings.screen

import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.betterfin.screensaver.ScreensaverDelay
import org.jellyfin.androidtv.preference.UserPreferences
import org.jellyfin.androidtv.ui.InteractionTrackerViewModel
import org.jellyfin.androidtv.ui.base.Text
import org.jellyfin.androidtv.ui.base.form.RadioButton
import org.jellyfin.androidtv.ui.base.list.ListButton
import org.jellyfin.androidtv.ui.base.list.ListSection
import org.jellyfin.androidtv.ui.navigation.LocalRouter
import org.jellyfin.androidtv.ui.navigation.focus.focusKey
import org.jellyfin.androidtv.ui.settings.composable.SettingsColumn
import org.jellyfin.androidtv.util.getQuantityString
import org.koin.compose.koinInject
import kotlin.time.Duration.Companion.minutes

@Composable
fun SettingsBetterfinScreensaverScreen() {
	val router = LocalRouter.current
	val context = LocalContext.current
	val userPreferences = koinInject<UserPreferences>()
	val interactionTracker = koinInject<InteractionTrackerViewModel>()
	val selected = ScreensaverDelay.choiceMs(
		enabled = userPreferences[UserPreferences.screensaverInAppEnabled],
		storedTimeoutMs = userPreferences[UserPreferences.screensaverInAppTimeout],
	)
	val choices = buildList {
		add(ScreensaverDelay.OFF_MS to stringResource(R.string.pref_screensaver_off))
		ScreensaverDelay.CHOICES_MINUTES.forEach { minutes ->
			add(minutes.minutes.inWholeMilliseconds to context.getQuantityString(R.plurals.minutes, minutes))
		}
	}

	SettingsColumn {
		item {
			ListSection(
				overlineContent = { Text(stringResource(R.string.lbl_betterfin).uppercase()) },
				headingContent = { Text(stringResource(R.string.pref_screensaver)) },
				captionContent = { Text(stringResource(R.string.pref_screensaver_delay_summary)) },
			)
		}
		items(choices) { (choiceMs, heading) ->
			ListButton(
				headingContent = { Text(heading) },
				trailingContent = { RadioButton(checked = selected == choiceMs) },
				onClick = {
					userPreferences[UserPreferences.screensaverInAppEnabled] = choiceMs != ScreensaverDelay.OFF_MS
					userPreferences[UserPreferences.screensaverInAppTimeout] = ScreensaverDelay.timeoutAfterChoice(
						choiceMs = choiceMs,
						previousTimeoutMs = userPreferences[UserPreferences.screensaverInAppTimeout],
					)
					interactionTracker.applyScreensaverPreference()
					router.back()
				},
				modifier = Modifier.focusKey("screensaver_delay_$choiceMs", initialFocus = selected == choiceMs),
			)
		}
	}
}
