package org.jellyfin.androidtv.betterfin.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.fragment.app.Fragment
import androidx.fragment.compose.content
import kotlinx.coroutines.launch
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.betterfin.trial.TrialRepository
import org.jellyfin.androidtv.betterfin.trial.UnlockCode
import org.jellyfin.androidtv.ui.base.JellyfinTheme
import org.jellyfin.androidtv.ui.base.Text
import org.jellyfin.androidtv.ui.base.button.Button
import org.jellyfin.androidtv.ui.search.composable.SearchTextInput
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
	val scope = rememberCoroutineScope()
	val context = LocalContext.current
	val unlockFailed = stringResource(R.string.msg_unlock_failed)
	var code by remember { mutableStateOf("") }
	var busy by remember { mutableStateOf(false) }

	Column(
		modifier = Modifier
			.fillMaxSize()
			.padding(48.dp),
		verticalArrangement = Arrangement.spacedBy(16.dp),
		horizontalAlignment = Alignment.CenterHorizontally,
	) {
		Text(stringResource(R.string.lbl_unlock_betterfin))
		Text(stringResource(R.string.msg_unlock_code_hint))
		SearchTextInput(
			query = code,
			onQueryChange = { code = UnlockCode.normalize(it) },
			onQuerySubmit = {},
		)
		Button(
			enabled = !busy,
			onClick = {
				busy = true
				scope.launch {
					val result = trialRepository.redeem(code)
					busy = false
					if (result.ok && result.status == "unlocked") {
						Toast.makeText(context, R.string.msg_unlock_success, Toast.LENGTH_LONG).show()
						onUnlocked()
					} else {
						Toast.makeText(
							context,
							result.message ?: unlockFailed,
							Toast.LENGTH_LONG,
						).show()
					}
				}
			},
		) {
			Text(stringResource(R.string.lbl_redeem_unlock_code))
		}
		Text(stringResource(R.string.msg_amazon_purchase_coming))
	}
}
