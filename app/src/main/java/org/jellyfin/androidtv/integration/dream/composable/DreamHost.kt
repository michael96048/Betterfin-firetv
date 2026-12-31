package org.jellyfin.androidtv.integration.dream.composable

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.jellyfin.androidtv.auth.repository.SessionRepository
import org.jellyfin.androidtv.betterfin.screensaver.SharkFinScreensaver
import org.jellyfin.androidtv.betterfin.screensaver.SharkFinTitles
import org.jellyfin.androidtv.betterfin.search.SearchIndexRepository
import org.koin.compose.koinInject

@Composable
fun DreamHost() {
	val sessions = koinInject<SessionRepository>()
	val index = koinInject<SearchIndexRepository>()
	val session by sessions.currentSession.collectAsStateWithLifecycle()
	var titles by remember { mutableStateOf(SharkFinTitles.fallback) }

	LaunchedEffect(session?.serverId, session?.userId) {
		val current = session
		val cached = if (current == null) {
			emptyList()
		} else {
			index.screensaverTitles(current.serverId.toString(), current.userId.toString())
		}
		titles = SharkFinTitles.choose(cached)
	}

	SharkFinScreensaver(titles)
}
