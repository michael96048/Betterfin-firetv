package org.jellyfin.androidtv.betterfin.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.fragment.app.Fragment
import androidx.fragment.compose.content
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.betterfin.trial.LifetimeStore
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

	if (!iap.purchaseUiEnabled || trialRepository.isLocallyUnlocked()) {
		onUnlocked()
		return
	}

	Column(
		modifier = Modifier
			.fillMaxSize()
			.padding(48.dp),
		verticalArrangement = Arrangement.spacedBy(16.dp),
		horizontalAlignment = Alignment.CenterHorizontally,
	) {
		Text(stringResource(R.string.lbl_unlock_betterfin))
		Text(stringResource(R.string.lbl_betterfin_lifetime_unlock))
		Text(price ?: stringResource(R.string.msg_price_unavailable))
		if (!status.isNullOrBlank()) Text(status.orEmpty())
		Button(
			enabled = storeAvailable,
			onClick = { iap.purchase() },
		) {
			Text(stringResource(R.string.lbl_buy_lifetime))
		}
		Button(onClick = { iap.restore() }) {
			Text(stringResource(R.string.lbl_restore_purchase))
		}
	}
}
