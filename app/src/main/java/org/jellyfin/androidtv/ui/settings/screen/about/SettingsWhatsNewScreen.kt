package org.jellyfin.androidtv.ui.settings.screen.about

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.betterfin.AppBuildInfo
import org.jellyfin.androidtv.betterfin.WhatsNewNotes
import org.jellyfin.androidtv.ui.base.Text
import org.jellyfin.androidtv.ui.base.list.ListButton
import org.jellyfin.androidtv.ui.base.list.ListSection
import org.jellyfin.androidtv.ui.navigation.focus.focusKey
import org.jellyfin.androidtv.ui.settings.composable.SettingsColumn

@Composable
fun SettingsWhatsNewScreen() {
	val versionLabel = AppBuildInfo.versionLabel()

	SettingsColumn {
		item {
			ListSection(
				overlineContent = { Text(stringResource(R.string.settings).uppercase()) },
				headingContent = { Text(stringResource(R.string.pref_whats_new_title)) },
				captionContent = { Text(versionLabel) },
			)
		}
		WhatsNewNotes.current.forEachIndexed { index, note ->
			item {
				ListButton(
					headingContent = { Text(note) },
					onClick = {},
					modifier = Modifier.focusKey("whats_new_$index"),
				)
			}
		}
	}
}
