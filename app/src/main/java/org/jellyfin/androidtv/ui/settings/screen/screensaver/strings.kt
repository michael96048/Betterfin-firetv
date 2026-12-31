package org.jellyfin.androidtv.ui.settings.screen.screensaver

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.betterfin.screensaver.ScreensaverDelay
import org.jellyfin.androidtv.util.getQuantityString
import kotlin.time.Duration.Companion.minutes

@Composable
@Stable
fun getScreensaverAgeRatingOptions() = buildList {
	add(0 to stringResource(R.string.pref_screensaver_ageratingmax_zero))
	setOf(5, 10, 13, 14, 16, 18, 21)
		.forEach { age -> add(age to stringResource(R.string.pref_screensaver_ageratingmax_entry, age)) }
	add(-1 to stringResource(R.string.pref_screensaver_ageratingmax_unlimited))
}

@Composable
@Stable
fun getScreensaverTimeoutOptions() = buildList {
	val context = LocalContext.current

	ScreensaverDelay.CHOICES_MINUTES.forEach { minutes ->
		add(minutes.minutes to context.getQuantityString(R.plurals.minutes, minutes))
	}
}
