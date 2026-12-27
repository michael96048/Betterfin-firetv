package org.jellyfin.androidtv.ui.settings.screen.playback

import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.preference.UserPreferences
import org.jellyfin.androidtv.preference.constant.AutoQualityScope
import org.jellyfin.androidtv.ui.base.Text
import org.jellyfin.androidtv.ui.base.form.RadioButton
import org.jellyfin.androidtv.ui.base.list.ListButton
import org.jellyfin.androidtv.ui.base.list.ListSection
import org.jellyfin.androidtv.ui.navigation.LocalRouter
import org.jellyfin.androidtv.ui.navigation.focus.focusKey
import org.jellyfin.androidtv.ui.settings.compat.rememberPreference
import org.jellyfin.androidtv.ui.settings.composable.SettingsColumn
import org.koin.compose.koinInject

@Composable
fun SettingsPlaybackAutoQualityScopeScreen() {
	val router = LocalRouter.current
	val userPreferences = koinInject<UserPreferences>()
	var scope by rememberPreference(userPreferences, UserPreferences.autoQualityScope)

	SettingsColumn {
		item {
			ListSection(
				overlineContent = { Text(stringResource(R.string.pref_playback_advanced).uppercase()) },
				headingContent = { Text(stringResource(R.string.pref_auto_quality_scope)) },
			)
		}

		items(AutoQualityScope.entries) { option ->
			ListButton(
				headingContent = { Text(stringResource(option.nameRes)) },
				trailingContent = { RadioButton(checked = scope == option) },
				onClick = {
					scope = option
					router.back()
				},
				modifier = Modifier.focusKey("auto_quality_scope_${option.name}", initialFocus = scope == option)
			)
		}
	}
}
