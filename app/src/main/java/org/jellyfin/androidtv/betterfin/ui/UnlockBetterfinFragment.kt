package org.jellyfin.androidtv.betterfin.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.fragment.app.Fragment
import androidx.fragment.compose.content
import kotlinx.coroutines.delay
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.betterfin.trial.LifetimeStore
import org.jellyfin.androidtv.betterfin.trial.TrialAccess
import org.jellyfin.androidtv.betterfin.trial.TrialRepository
import org.jellyfin.androidtv.ui.base.JellyfinTheme
import org.jellyfin.androidtv.ui.base.Text
import org.jellyfin.androidtv.ui.base.button.Button
import org.koin.compose.koinInject

class UnlockBetterfinFragment : Fragment() {
	override fun onCreateView(
		inflater: LayoutInflater,
		container: ViewGroup?,
		savedInstanceState: Bundle?,
	) = content {
		JellyfinTheme {
			UnlockBetterfinScreen(
				onUnlocked = { (activity as? UnlockBetterfinHost)?.onBetterfinUnlocked() },
			)
		}
	}
}

interface UnlockBetterfinHost {
	fun onBetterfinUnlocked()
}

@Composable
fun UnlockBetterfinScreen(onUnlocked: () -> Unit) {
	val trialRepository = koinInject<TrialRepository>()
	val iap = koinInject<LifetimeStore>()
	val price by iap.price.collectAsState()
	val status by iap.status.collectAsState()
	val storeAvailable by iap.storeAvailable.collectAsState()
	var trialAccess by remember { mutableStateOf<TrialAccess?>(null) }
	var unlocked by remember { mutableStateOf(trialRepository.isLocallyUnlocked()) }

	LaunchedEffect(Unit) {
		trialAccess = trialRepository.refreshStatus()
		unlocked = trialRepository.isLocallyUnlocked() || trialAccess == TrialAccess.Unlocked
	}
	LaunchedEffect(status) {
		if (trialRepository.isLocallyUnlocked()) {
			unlocked = true
			delay(2_000)
			onUnlocked()
		}
	}

	if (!iap.purchaseUiEnabled) {
		onUnlocked()
		return
	}

	val trialLine = when (val access = trialAccess) {
		is TrialAccess.Active -> pluralStringResource(
			R.plurals.lbl_free_trial_remaining,
			access.daysRemaining,
			access.daysRemaining,
		)
		TrialAccess.Expired -> stringResource(R.string.lbl_trial_expired)
		else -> ""
	}
	val buyLabel = stringResource(R.string.lbl_buy_lifetime, org.jellyfin.androidtv.betterfin.trial.LifetimePrice.display(price))

	Column(
		modifier = Modifier
			.fillMaxSize()
			.padding(48.dp),
		verticalArrangement = Arrangement.spacedBy(16.dp),
		horizontalAlignment = Alignment.CenterHorizontally,
	) {
		Text(stringResource(R.string.lbl_unlock_betterfin))
		if (trialLine.isNotBlank()) Text(trialLine)
		if (!status.isNullOrBlank()) Text(status.orEmpty())
		if (!unlocked) {
			Button(
				enabled = storeAvailable,
				onClick = { iap.purchase() },
			) {
				Text(buyLabel)
			}
			Button(onClick = { iap.restore() }) {
				Text(stringResource(R.string.lbl_restore_purchase))
			}
			Text(stringResource(R.string.msg_restore_amazon_account))
			if (!storeAvailable) Text(stringResource(R.string.msg_purchases_unavailable))
		}
	}
}
