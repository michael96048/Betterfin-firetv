package org.jellyfin.androidtv.betterfin.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.fragment.app.Fragment
import androidx.fragment.compose.content
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.auth.model.PrivateUser
import org.jellyfin.androidtv.auth.repository.AuthenticationRepository
import org.jellyfin.androidtv.auth.repository.ServerRepository
import org.jellyfin.androidtv.auth.repository.ServerUserRepository
import org.jellyfin.androidtv.betterfin.profile.ProfilePinHasher
import org.jellyfin.androidtv.betterfin.profile.WhoWatchingStore
import org.jellyfin.androidtv.ui.base.JellyfinTheme
import org.jellyfin.androidtv.ui.base.Text
import org.jellyfin.androidtv.ui.base.button.Button
import org.jellyfin.androidtv.ui.search.composable.SearchTextInput
import org.koin.compose.koinInject

class WhoWatchingFragment : Fragment() {
	override fun onCreateView(
		inflater: LayoutInflater,
		container: ViewGroup?,
		savedInstanceState: Bundle?,
	) = content {
		JellyfinTheme {
			WhoWatchingScreen(
				onProfileChosen = { user ->
					(activity as? WhoWatchingHost)?.onWhoWatchingProfileChosen(user)
				},
				onAddProfile = {
					(activity as? WhoWatchingHost)?.onWhoWatchingAddProfile()
				},
			)
		}
	}
}

interface WhoWatchingHost {
	fun onWhoWatchingProfileChosen(user: PrivateUser)
	fun onWhoWatchingAddProfile()
}

@Composable
fun WhoWatchingScreen(
	onProfileChosen: (PrivateUser) -> Unit,
	onAddProfile: () -> Unit,
) {
	val serverRepository = koinInject<ServerRepository>()
	val serverUserRepository = koinInject<ServerUserRepository>()
	val authenticationRepository = koinInject<AuthenticationRepository>()
	val store = koinInject<WhoWatchingStore>()
	val context = LocalContext.current
	val profiles = remember {
		serverRepository.storedServers.value.flatMap { serverUserRepository.getStoredServerUsers(it) }
	}
	var pendingPinUser by remember { mutableStateOf<PrivateUser?>(null) }
	var pin by remember { mutableStateOf("") }
	var manage by remember { mutableStateOf(false) }

	Column(
		modifier = Modifier
			.fillMaxSize()
			.padding(48.dp),
		verticalArrangement = Arrangement.spacedBy(24.dp),
		horizontalAlignment = Alignment.CenterHorizontally,
	) {
		Text(stringResource(R.string.lbl_who_watching))
		LazyRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
			items(profiles, key = { it.id }) { user ->
				Button(onClick = {
					if (manage) {
						authenticationRepository.logout(user)
					} else if (store.hasPin(user.id.toString())) {
						pendingPinUser = user
						pin = ""
					} else {
						onProfileChosen(user)
					}
				}) {
					Text(if (manage) stringResource(R.string.lbl_remove_from_who_watching, user.name) else user.name)
				}
			}
			item {
				Button(onClick = onAddProfile) {
					Text(stringResource(R.string.lbl_add_profile))
				}
			}
		}
		Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
			Button(onClick = { manage = !manage }) {
				Text(stringResource(if (manage) R.string.lbl_done else R.string.lbl_manage_profiles))
			}
		}
		pendingPinUser?.let { user ->
			Text(stringResource(R.string.lbl_enter_profile_pin, user.name))
			SearchTextInput(query = pin, onQueryChange = { if (it.length <= 4) pin = it.filter(Char::isDigit) }, onQuerySubmit = {})
			Button(onClick = {
				if (ProfilePinHasher.matches(user.id.toString(), pin, store.pinHash(user.id.toString()))) {
					pendingPinUser = null
					onProfileChosen(user)
				} else {
					Toast.makeText(context, R.string.msg_incorrect_pin, Toast.LENGTH_SHORT).show()
				}
			}) {
				Text(stringResource(R.string.lbl_unlock))
			}
		}
	}
}
