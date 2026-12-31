package org.jellyfin.androidtv.ui.settings.screen.home

import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.auth.repository.UserRepository
import org.jellyfin.androidtv.betterfin.home.HomeRowCatalog
import org.jellyfin.androidtv.betterfin.home.HomeRowPreferencesStore
import org.jellyfin.androidtv.ui.base.Text
import org.jellyfin.androidtv.ui.base.form.Checkbox
import org.jellyfin.androidtv.ui.base.list.ListButton
import org.jellyfin.androidtv.ui.base.list.ListSection
import org.jellyfin.androidtv.ui.navigation.focus.focusKey
import org.jellyfin.androidtv.ui.settings.composable.SettingsColumn
import org.koin.compose.koinInject

@Composable
fun SettingsCustomizeHomeRowsScreen() {
	val userRepository = koinInject<UserRepository>()
	val store = koinInject<HomeRowPreferencesStore>()
	val currentUser by userRepository.currentUser.collectAsState()
	val userId = currentUser?.id?.toString().orEmpty()
	var rows by remember { mutableStateOf(store.load(userId)) }
	var selectedId by remember { mutableStateOf(rows.firstOrNull()?.id) }

	fun persist(next: List<org.jellyfin.androidtv.betterfin.home.HomeRowPreference>) {
		rows = next
		store.save(userId, next)
	}

	SettingsColumn {
		item {
			ListSection(
				overlineContent = { Text(stringResource(R.string.home_prefs).uppercase()) },
				headingContent = { Text(stringResource(R.string.lbl_customize_home_rows)) },
			)
		}
		items(rows.filter { it.id != HomeRowCatalog.NEXT_UP }, key = { it.id }) { row ->
			ListButton(
				headingContent = { Text(homeRowLabel(row.id)) },
				captionContent = { Text(stringResource(if (row.visible) R.string.lbl_shown else R.string.lbl_hidden)) },
				trailingContent = { Checkbox(checked = row.visible) },
				onClick = {
					selectedId = row.id
					persist(rows.map { if (it.id == row.id) it.copy(visible = !it.visible) else it })
				},
				modifier = Modifier.focusKey("home_row_${row.id}"),
			)
		}
		item {
			ListButton(
				headingContent = { Text(stringResource(R.string.lbl_move_up)) },
				onClick = {
					val id = selectedId ?: return@ListButton
					persist(HomeRowCatalog.move(rows, id, -1))
				},
				modifier = Modifier.focusKey("home_row_move_up"),
			)
		}
		item {
			ListButton(
				headingContent = { Text(stringResource(R.string.lbl_move_down)) },
				onClick = {
					val id = selectedId ?: return@ListButton
					persist(HomeRowCatalog.move(rows, id, 1))
				},
				modifier = Modifier.focusKey("home_row_move_down"),
			)
		}
	}
}

@Composable
private fun homeRowLabel(id: String): String = stringResource(
	when (id) {
		HomeRowCatalog.CONTINUE_WATCHING -> R.string.lbl_continue_watching
		HomeRowCatalog.NEXT_UP -> R.string.lbl_next_up
		HomeRowCatalog.PINNED_PLAYLISTS -> R.string.lbl_pinned_show_playlists
		HomeRowCatalog.RECOMMENDED -> R.string.lbl_recommended_for_you
		HomeRowCatalog.LIBRARIES -> R.string.lbl_my_media
		HomeRowCatalog.LATEST -> R.string.lbl_latest
		HomeRowCatalog.LIVE_TV -> R.string.pref_live_tv_cat
		else -> R.string.home_prefs
	}
)
