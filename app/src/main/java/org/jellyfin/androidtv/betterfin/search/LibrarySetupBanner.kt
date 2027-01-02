package org.jellyfin.androidtv.betterfin.search

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.ui.base.JellyfinTheme
import org.jellyfin.androidtv.ui.base.Text
import org.koin.compose.koinInject

@Composable
fun LibrarySetupBanner(modifier: Modifier = Modifier) {
	val coordinator = koinInject<SearchIndexCoordinator>()
	val notice by coordinator.librarySetup.collectAsState()
	var visibleId by remember { mutableStateOf<Long?>(null) }

	LaunchedEffect(notice?.id) {
		val id = notice?.id ?: return@LaunchedEffect
		visibleId = id
		delay(SearchIndexSetup.BANNER_MS)
		if (visibleId == id) visibleId = null
	}

	AnimatedVisibility(
		visible = visibleId != null,
		modifier = modifier
			.fillMaxWidth()
			.focusProperties { canFocus = false },
		enter = slideInVertically { -it },
		exit = slideOutVertically { -it },
	) {
		Box(
			modifier = Modifier
				.fillMaxWidth()
				.background(JellyfinTheme.colorScheme.surface)
				.padding(horizontal = 48.dp, vertical = 16.dp)
				.focusProperties { canFocus = false },
			contentAlignment = Alignment.Center,
		) {
			Text(
				text = stringResource(R.string.msg_setting_up_library),
				color = JellyfinTheme.colorScheme.onBackground,
			)
		}
	}
}
