package org.jellyfin.androidtv.ui.settings.screen.about

import android.content.ClipData
import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import org.jellyfin.androidtv.R
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.pluralStringResource
import org.jellyfin.androidtv.betterfin.AppBuildInfo
import org.jellyfin.androidtv.betterfin.trial.LifetimeStore
import org.jellyfin.androidtv.betterfin.trial.TrialAccess
import org.jellyfin.androidtv.betterfin.trial.TrialRepository
import org.koin.compose.koinInject
import org.jellyfin.androidtv.ui.base.Icon
import org.jellyfin.androidtv.ui.base.JellyfinTheme
import org.jellyfin.androidtv.ui.base.Text
import org.jellyfin.androidtv.ui.base.list.ListButton
import org.jellyfin.androidtv.ui.base.list.ListSection
import org.jellyfin.androidtv.ui.navigation.LocalRouter
import org.jellyfin.androidtv.ui.navigation.focus.focusKey
import org.jellyfin.androidtv.ui.settings.Routes
import org.jellyfin.androidtv.ui.settings.composable.SettingsColumn
import org.jellyfin.androidtv.ui.settings.util.copyAction

@Composable
fun SettingsAboutScreen(launchedFromLogin: Boolean = false) {
	val router = LocalRouter.current
	val trialRepository = koinInject<TrialRepository>()
	val lifetimeStore = koinInject<LifetimeStore>()
	val lifetimePrice by lifetimeStore.price.collectAsState()
	val lifetimeStatus by lifetimeStore.status.collectAsState()
	val storeAvailable by lifetimeStore.storeAvailable.collectAsState()
	var trialAccess by remember { mutableStateOf<TrialAccess?>(null) }
	LaunchedEffect(Unit) { trialAccess = trialRepository.refreshStatus() }
	val unlocked = trialRepository.isLocallyUnlocked() || trialAccess == TrialAccess.Unlocked
	val trialCaption = when (val access = trialAccess) {
		TrialAccess.Unlocked -> stringResource(R.string.lbl_betterfin_unlocked)
		is TrialAccess.Active -> pluralStringResource(R.plurals.lbl_free_trial_remaining, access.daysRemaining, access.daysRemaining)
		TrialAccess.Expired -> stringResource(R.string.lbl_trial_expired)
		null -> ""
	}

	SettingsColumn {
		if (launchedFromLogin) item {
			ListSection(
				overlineContent = { Text(stringResource(R.string.pref_login).uppercase()) },
				headingContent = { Text(stringResource(R.string.pref_about_title)) },
			)
		} else item {
			ListSection(
				overlineContent = { Text(stringResource(R.string.settings).uppercase()) },
				headingContent = { Text(stringResource(R.string.pref_about_title)) },
			)
		}

		item {
			val heading = "Betterfin app version"
			val caption = AppBuildInfo.versionLabel()
			ListButton(
				leadingContent = {
					Image(
						painter = painterResource(R.drawable.app_icon_foreground),
						contentDescription = null,
						modifier = Modifier.size(32.dp),
					)
				},
				headingContent = { Text(heading) },
				captionContent = { Text(caption) },
				onClick = copyAction(ClipData.newPlainText(heading, caption)),
				modifier = Modifier.focusKey("version")
			)
		}

		item {
			ListButton(
				headingContent = { Text(stringResource(R.string.pref_whats_new_title)) },
				captionContent = { Text(AppBuildInfo.versionLabel()) },
				onClick = { router.push(Routes.WHATS_NEW) },
				modifier = Modifier.focusKey(Routes.WHATS_NEW)
			)
		}

		item {
			Text(
				text = stringResource(R.string.betterfin_about_disclaimer),
				color = JellyfinTheme.colorScheme.onBackground,
			)
		}

		if (lifetimeStore.purchaseUiEnabled) {
			item {
				ListButton(
					headingContent = { Text(trialCaption) },
					captionContent = { Text(lifetimeStatus.orEmpty()) },
					onClick = {},
					modifier = Modifier.focusKey("trial_status"),
				)
			}
			if (!unlocked) {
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
								if (storeAvailable) ""
								else stringResource(R.string.msg_purchases_unavailable),
							)
						},
						onClick = { lifetimeStore.purchase() },
						modifier = Modifier.focusKey("about_buy"),
					)
				}
				item {
					ListButton(
						headingContent = { Text(stringResource(R.string.lbl_restore_purchase)) },
						captionContent = { Text(stringResource(R.string.msg_restore_amazon_account)) },
						onClick = { lifetimeStore.restore() },
						modifier = Modifier.focusKey("about_restore"),
					)
				}
			}
		}

		item {
			val heading = stringResource(R.string.pref_device_model)
			val caption = "${Build.MANUFACTURER} ${Build.MODEL}"
			ListButton(
				leadingContent = { Icon(painterResource(R.drawable.ic_tv), contentDescription = null) },
				headingContent = { Text(heading) },
				captionContent = { Text(caption) },
				onClick = copyAction(ClipData.newPlainText(heading, caption)),
				modifier = Modifier.focusKey("device_model")
			)
		}

		item {
			ListButton(
				leadingContent = { Icon(painterResource(R.drawable.ic_guide), contentDescription = null) },
				headingContent = { Text(stringResource(R.string.licenses_link)) },
				captionContent = { Text(stringResource(R.string.licenses_link_description)) },
				onClick = { router.push(Routes.LICENSES) },
				modifier = Modifier.focusKey(Routes.LICENSES)
			)
		}

		if (!launchedFromLogin) item {
			ListButton(
				leadingContent = { Icon(painterResource(R.drawable.ic_flask), contentDescription = null) },
				headingContent = { Text(stringResource(R.string.pref_developer_link)) },
				onClick = { router.push(Routes.DEVELOPER) },
				modifier = Modifier.focusKey(Routes.DEVELOPER)
			)
		}
	}
}
