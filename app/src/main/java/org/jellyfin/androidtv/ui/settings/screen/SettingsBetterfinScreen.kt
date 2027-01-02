package org.jellyfin.androidtv.ui.settings.screen

import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import kotlinx.coroutines.launch
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.auth.repository.UserRepository
import org.jellyfin.androidtv.betterfin.profile.ProfilePinHasher
import org.jellyfin.androidtv.betterfin.profile.WhoWatchingStore
import org.jellyfin.androidtv.betterfin.screensaver.ScreensaverDelay
import org.jellyfin.androidtv.betterfin.trial.TrialAccess
import org.jellyfin.androidtv.betterfin.trial.LifetimeStore
import org.jellyfin.androidtv.betterfin.trial.TrialRepository
import org.jellyfin.androidtv.ui.base.Text
import org.jellyfin.androidtv.ui.base.form.Checkbox
import org.jellyfin.androidtv.ui.base.list.ListButton
import org.jellyfin.androidtv.ui.base.list.ListSection
import org.jellyfin.androidtv.ui.navigation.LocalRouter
import org.jellyfin.androidtv.ui.navigation.focus.focusKey
import org.jellyfin.androidtv.ui.search.composable.SearchTextInput
import org.jellyfin.androidtv.ui.settings.Routes
import org.jellyfin.androidtv.preference.UserPreferences
import org.jellyfin.androidtv.ui.settings.composable.SettingsColumn
import org.koin.compose.koinInject

@Composable
fun SettingsBetterfinScreen() {
	val router = LocalRouter.current
	val context = LocalContext.current
	val trialRepository = koinInject<TrialRepository>()
	val lifetimeStore = koinInject<LifetimeStore>()
	val lifetimePrice by lifetimeStore.price.collectAsState()
	val lifetimeStatus by lifetimeStore.status.collectAsState()
	val storeAvailable by lifetimeStore.storeAvailable.collectAsState()
	val whoWatchingStore = koinInject<WhoWatchingStore>()
	val userRepository = koinInject<UserRepository>()
	val currentUser by userRepository.currentUser.collectAsState()
	val scope = rememberCoroutineScope()
	var trialAccess by remember { mutableStateOf<TrialAccess?>(null) }
	val unlocked = trialRepository.isLocallyUnlocked() || trialAccess == TrialAccess.Unlocked
	val userPreferences = koinInject<UserPreferences>()
	val searchIndex = koinInject<org.jellyfin.androidtv.betterfin.search.SearchIndexRepository>()
	val sessionRepository = koinInject<org.jellyfin.androidtv.auth.repository.SessionRepository>()
	var whoWatchingEnabled by remember { mutableStateOf(whoWatchingStore.isEnabled()) }
	var lowBandwidthMode by remember { mutableStateOf(userPreferences[UserPreferences.lowBandwidthMode]) }
	var autoErrorReports by remember { mutableStateOf(userPreferences[UserPreferences.autoSendErrorReports]) }
	var pin by remember { mutableStateOf("") }

	LaunchedEffect(Unit) {
		trialAccess = trialRepository.refreshStatus()
	}

	val trialCaption = when (val access = trialAccess) {
		TrialAccess.Unlocked -> stringResource(R.string.lbl_betterfin_unlocked)
		is TrialAccess.Active -> pluralStringResource(
			R.plurals.lbl_free_trial_remaining,
			access.daysRemaining,
			access.daysRemaining,
		)
		TrialAccess.Expired -> stringResource(R.string.lbl_trial_expired)
		null -> ""
	}

	SettingsColumn {
		item {
			ListSection(
				overlineContent = { Text(stringResource(R.string.app_name).uppercase()) },
				headingContent = { Text(stringResource(R.string.lbl_betterfin)) },
				captionContent = { Text(trialCaption) },
			)
		}
		if (lifetimeStore.purchaseUiEnabled && !unlocked) {
			item {
				ListButton(
					headingContent = {
						Text(
							stringResource(
								R.string.lbl_buy_lifetime,
								org.jellyfin.androidtv.betterfin.trial.LifetimePrice.display(lifetimePrice),
							),
						)
					},
					captionContent = {
						Text(
							if (storeAvailable) lifetimeStatus.orEmpty()
							else stringResource(R.string.msg_purchases_unavailable),
						)
					},
					onClick = { lifetimeStore.purchase() },
					modifier = Modifier.focusKey("buy_lifetime"),
				)
			}
			item {
				ListButton(
					headingContent = { Text(stringResource(R.string.lbl_restore_purchase)) },
					captionContent = { Text(stringResource(R.string.msg_restore_amazon_account)) },
					onClick = { lifetimeStore.restore() },
					modifier = Modifier.focusKey("restore_purchase"),
				)
			}
		}
		item {
			ListButton(
				headingContent = { Text(stringResource(R.string.lbl_about_privacy)) },
				onClick = { router.push(Routes.BETTERFIN_PRIVACY) },
				modifier = Modifier.focusKey(Routes.BETTERFIN_PRIVACY),
			)
		}
		item {
			ListButton(
				headingContent = { Text(stringResource(R.string.lbl_change_picture)) },
				onClick = {
					val userId = currentUser?.id?.toString() ?: return@ListButton
					router.push(Routes.BETTERFIN_PICTURE, mapOf("userId" to userId))
				},
				modifier = Modifier.focusKey("change_picture"),
			)
		}
		item {
			ListButton(
				headingContent = { Text(stringResource(R.string.lbl_who_watching_on_launch)) },
				trailingContent = { Checkbox(checked = whoWatchingEnabled) },
				onClick = {
					whoWatchingEnabled = !whoWatchingEnabled
					whoWatchingStore.setEnabled(whoWatchingEnabled)
				},
				modifier = Modifier.focusKey("who_watching_toggle"),
			)
		}
		item {
			Text(stringResource(R.string.lbl_profile_pin_field))
			org.jellyfin.androidtv.betterfin.ui.PinTextInput(
				pin = pin,
				onPinChange = { pin = it },
			)
		}
		item {
			ListButton(
				headingContent = { Text(stringResource(R.string.lbl_set_profile_pin)) },
				onClick = {
					val userId = currentUser?.id?.toString() ?: return@ListButton
					if (!ProfilePinHasher.isValidPin(pin)) {
						Toast.makeText(context, R.string.msg_pin_must_be_4_digits, Toast.LENGTH_LONG).show()
						return@ListButton
					}
					whoWatchingStore.setPin(userId, pin)
					Toast.makeText(context, R.string.msg_pin_saved, Toast.LENGTH_LONG).show()
				},
				modifier = Modifier.focusKey("set_pin"),
			)
		}
		item {
			ListButton(
				headingContent = { Text(stringResource(R.string.lbl_clear_profile_pin)) },
				onClick = {
					val userId = currentUser?.id?.toString() ?: return@ListButton
					whoWatchingStore.setPin(userId, null)
					Toast.makeText(context, R.string.msg_pin_cleared, Toast.LENGTH_LONG).show()
				},
				modifier = Modifier.focusKey("clear_pin"),
			)
		}
		if (org.jellyfin.androidtv.BuildConfig.IN_APP_SCREENSAVER) item {
			val screensaverChoice = ScreensaverDelay.choiceMs(
				enabled = userPreferences[UserPreferences.screensaverInAppEnabled],
				storedTimeoutMs = userPreferences[UserPreferences.screensaverInAppTimeout],
			)
			val screensaverCaption = if (screensaverChoice == ScreensaverDelay.OFF_MS) {
				stringResource(R.string.pref_screensaver_off)
			} else {
				pluralStringResource(
					R.plurals.minutes,
					ScreensaverDelay.minutesOf(screensaverChoice),
					ScreensaverDelay.minutesOf(screensaverChoice),
				)
			}
			ListButton(
				headingContent = { Text(stringResource(R.string.pref_screensaver)) },
				captionContent = { Text(screensaverCaption) },
				onClick = { router.push(Routes.BETTERFIN_SCREENSAVER) },
				modifier = Modifier.focusKey(Routes.BETTERFIN_SCREENSAVER),
			)
		}
		item {
			ListButton(
				headingContent = { Text(stringResource(R.string.lbl_customize_home_rows)) },
				onClick = { router.push(Routes.CUSTOMIZE_HOME_ROWS) },
				modifier = Modifier.focusKey(Routes.CUSTOMIZE_HOME_ROWS),
			)
		}
		item {
			ListButton(
				headingContent = { Text(stringResource(R.string.lbl_report_problem)) },
				onClick = { router.push(Routes.FEEDBACK) },
				modifier = Modifier.focusKey(Routes.FEEDBACK),
			)
		}
		item {
			ListButton(
				headingContent = { Text(stringResource(R.string.pref_low_bandwidth_mode)) },
				captionContent = { Text(stringResource(R.string.pref_low_bandwidth_mode_summary)) },
				trailingContent = { Checkbox(checked = lowBandwidthMode) },
				onClick = {
					lowBandwidthMode = !lowBandwidthMode
					userPreferences[UserPreferences.lowBandwidthMode] = lowBandwidthMode
					org.jellyfin.androidtv.betterfin.bandwidth.LowBandwidthStore.active = lowBandwidthMode
				},
				modifier = Modifier.focusKey("low_bandwidth_toggle"),
			)
		}
		item {
			ListButton(
				headingContent = { Text(stringResource(R.string.pref_rebuild_search_cache)) },
				captionContent = { Text(stringResource(R.string.pref_rebuild_search_cache_summary)) },
				onClick = {
					val session = sessionRepository.currentSession.value ?: return@ListButton
					scope.launch {
						searchIndex.clearAndRebuild(session.serverId.toString(), session.userId.toString())
						Toast.makeText(context, R.string.msg_search_cache_rebuilt, Toast.LENGTH_LONG).show()
					}
				},
				modifier = Modifier.focusKey("rebuild_search_cache"),
			)
		}
		item {
			ListButton(
				headingContent = { Text(stringResource(R.string.pref_auto_error_reports)) },
				captionContent = { Text(stringResource(R.string.pref_auto_error_reports_summary)) },
				trailingContent = { Checkbox(checked = autoErrorReports) },
				onClick = {
					autoErrorReports = !autoErrorReports
					userPreferences[UserPreferences.autoSendErrorReports] = autoErrorReports
				},
				modifier = Modifier.focusKey("auto_error_reports_toggle"),
			)
		}
	}
}
