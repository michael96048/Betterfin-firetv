package org.jellyfin.androidtv.betterfin.ui

import android.os.Bundle
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.Fragment
import androidx.fragment.compose.content
import coil3.compose.AsyncImagePainter
import coil3.compose.rememberAsyncImagePainter
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.auth.model.PrivateUser
import org.jellyfin.androidtv.auth.repository.AuthenticationRepository
import org.jellyfin.androidtv.auth.repository.ServerRepository
import org.jellyfin.androidtv.auth.repository.ServerUserRepository
import org.jellyfin.androidtv.betterfin.profile.ProfilePictureStore
import org.jellyfin.androidtv.betterfin.profile.ProfilePinHasher
import org.jellyfin.androidtv.betterfin.profile.WhoWatchingStore
import org.jellyfin.androidtv.ui.base.JellyfinTheme
import org.jellyfin.androidtv.ui.base.Text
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
				onChangePicture = { user ->
					(activity as? WhoWatchingHost)?.onWhoWatchingChangePicture(user)
				},
			)
		}
	}
}

interface WhoWatchingHost {
	fun onWhoWatchingProfileChosen(user: PrivateUser)
	fun onWhoWatchingAddProfile()
	fun onWhoWatchingChangePicture(user: PrivateUser) {}
}

@Composable
fun WhoWatchingScreen(
	onProfileChosen: (PrivateUser) -> Unit,
	onAddProfile: () -> Unit,
	onChangePicture: (PrivateUser) -> Unit = {},
) {
	val serverRepository = koinInject<ServerRepository>()
	val serverUserRepository = koinInject<ServerUserRepository>()
	val authenticationRepository = koinInject<AuthenticationRepository>()
	val store = koinInject<WhoWatchingStore>()
	val autoSignInStore = koinInject<org.jellyfin.androidtv.betterfin.profile.AutoSignInStore>()
	var autoSignInChecked by remember { mutableStateOf(false) }
	val pictures = koinInject<ProfilePictureStore>()
	val context = LocalContext.current
	val storedServers by serverRepository.storedServers.collectAsState()
	var profiles by remember {
		mutableStateOf(storedServers.flatMap { serverUserRepository.getStoredServerUsers(it) })
	}
	val duplicateNames = profiles.groupingBy { it.name.lowercase() }.eachCount()
	var pendingPinUser by remember { mutableStateOf<PrivateUser?>(null) }
	var pin by remember { mutableStateOf("") }
	var confirmRemove by remember { mutableStateOf<PrivateUser?>(null) }
	val lastId = store.lastUserId()
	val startIndex = profiles.indexOfFirst { it.id.toString() == lastId }.coerceAtLeast(0)
	val listState = rememberLazyListState()
	val focusRequester = remember { FocusRequester() }
	val firstUserFocusRequester = remember { FocusRequester() }
	val cancelFocusRequester = remember { FocusRequester() }

	LaunchedEffect(startIndex, confirmRemove) {
		if (confirmRemove != null) {
			cancelFocusRequester.requestFocus()
		} else {
			listState.scrollToItem(startIndex)
			focusRequester.requestFocus()
		}
	}

	BackHandler(enabled = confirmRemove != null) {
		confirmRemove = null
	}

	Box(
		modifier = Modifier
			.fillMaxSize()
			.background(Brush.verticalGradient(listOf(Color(0xFF061525), Color(0xFF0B3A5B), Color(0xFF061525)))),
	) {
		Image(
			painter = painterResource(R.drawable.app_icon_foreground),
			contentDescription = null,
			modifier = Modifier
				.align(Alignment.TopCenter)
				.padding(top = 28.dp)
				.size(72.dp),
		)
		Column(
			modifier = Modifier
				.fillMaxSize()
				.padding(top = 112.dp),
			horizontalAlignment = Alignment.CenterHorizontally,
			verticalArrangement = Arrangement.spacedBy(28.dp),
		) {
			Text(stringResource(R.string.lbl_who_watching_title), fontSize = 36.sp, color = Color.White)
			AutoSignInCheckbox(
				checked = autoSignInChecked,
				onCheckedChange = { autoSignInChecked = it },
				downFocus = when {
					profiles.isEmpty() -> null
					startIndex == 0 -> focusRequester
					else -> firstUserFocusRequester
				},
			)
			LazyRow(
				state = listState,
				horizontalArrangement = Arrangement.spacedBy(28.dp),
				contentPadding = PaddingValues(horizontal = 48.dp),
			) {
				itemsIndexed(profiles, key = { _, user -> user.id }) { index, user ->
					val server = storedServers.firstOrNull { it.id == user.serverId }
					val serverName = server?.name
					val label = if ((duplicateNames[user.name.lowercase()] ?: 0) > 1 && !serverName.isNullOrBlank()) {
						"${user.name} · $serverName"
					} else user.name
					UserTile(
						label = label,
						assetPath = pictures.choice(user.id.toString()),
						imageUrl = server?.let { authenticationRepository.getUserImageUrl(it, user) },
						modifier = when {
							index == startIndex -> Modifier.focusRequester(focusRequester)
							index == 0 -> Modifier.focusRequester(firstUserFocusRequester)
							else -> Modifier
						},
						onClick = {
							if (store.hasPin(user.id.toString())) {
								pendingPinUser = user
								pin = ""
							} else {
								store.setLastUserId(user.id.toString())
								if (autoSignInChecked) autoSignInStore.enable(user.serverId.toString(), user.id.toString())
								onProfileChosen(user)
							}
						},
						onMenu = { confirmRemove = user },
						onChangePicture = { onChangePicture(user) },
					)
				}
				item {
					UserTile(
						label = stringResource(R.string.lbl_add_user),
						assetPath = null,
						addTile = true,
						onClick = onAddProfile,
					)
				}
			}
			pendingPinUser?.let { user ->
				Text(stringResource(R.string.lbl_enter_profile_pin, user.name), color = Color.White)
				PinTextInput(pin = pin, onPinChange = { pin = it }, modifier = Modifier.width(280.dp))
				UserTile(
					label = stringResource(R.string.lbl_unlock),
					assetPath = null,
					addTile = true,
					onClick = {
						if (ProfilePinHasher.matches(user.id.toString(), pin, store.pinHash(user.id.toString()))) {
							pendingPinUser = null
							store.setLastUserId(user.id.toString())
							if (autoSignInChecked) autoSignInStore.enable(user.serverId.toString(), user.id.toString())
							onProfileChosen(user)
						} else {
							Toast.makeText(context, R.string.msg_incorrect_pin, Toast.LENGTH_SHORT).show()
						}
					},
				)
			}
			confirmRemove?.let { user ->
				Text(stringResource(R.string.lbl_remove_user_confirm), color = Color.White)
				Row(horizontalArrangement = Arrangement.spacedBy(28.dp)) {
					UserTile(
						label = stringResource(R.string.lbl_cancel),
						assetPath = null,
						addTile = true,
						modifier = Modifier.focusRequester(cancelFocusRequester),
						onClick = { confirmRemove = null },
					)
					UserTile(
						label = stringResource(R.string.lbl_remove),
						assetPath = null,
						addTile = true,
						onClick = {
							authenticationRepository.logout(user)
							serverUserRepository.deleteStoredUser(user)
							profiles = storedServers.flatMap { serverUserRepository.getStoredServerUsers(it) }
							confirmRemove = null
						},
					)
				}
			}
		}
	}
}

@Suppress("LongParameterList")
@Composable
private fun UserTile(
	label: String,
	assetPath: String?,
	modifier: Modifier = Modifier,
	imageUrl: String? = null,
	addTile: Boolean = false,
	onClick: () -> Unit,
	onMenu: (() -> Unit)? = null,
	onChangePicture: (() -> Unit)? = null,
) {
	var focused by remember { mutableStateOf(false) }
	val addUserLabel = stringResource(R.string.lbl_add_user)
	val changePictureLabel = stringResource(R.string.lbl_change_picture)
	val bitmap = rememberProfilePictureBitmap(assetPath)
	val serverPainter = rememberAsyncImagePainter(imageUrl)
	val serverImageState by serverPainter.state.collectAsState()
	val serverImageVisible = imageUrl != null && serverImageState is AsyncImagePainter.State.Success
	Column(
		horizontalAlignment = Alignment.CenterHorizontally,
		modifier = modifier
			.width(150.dp)
			.scale(if (focused) 1.12f else 1f)
			.onFocusChanged { focused = it.isFocused }
			.onPreviewKeyEvent { event ->
				val key = event.nativeKeyEvent
				if (key.action == KeyEvent.ACTION_DOWN && key.isLongPress && onChangePicture != null) {
					onChangePicture()
					return@onPreviewKeyEvent true
				}
				when {
					key.action == KeyEvent.ACTION_UP && key.keyCode == KeyEvent.KEYCODE_MENU -> {
						onMenu?.invoke()
						onMenu != null
					}
					org.jellyfin.androidtv.betterfin.profile.WhoWatchingSignIn.acceptsSelect(key.keyCode, key.action) -> {
						onClick()
						true
					}
					else -> false
				}
			}
			.focusable()
			.padding(8.dp),
	) {
		Box(
			contentAlignment = Alignment.Center,
			modifier = Modifier
				.size(112.dp)
				.clip(CircleShape)
				.background(if (addTile) Color(0xFF16324A) else Color(0xFF1C4E73))
				.border(if (focused) 4.dp else 0.dp, Color(0xFF7EC8FF), CircleShape),
		) {
			when {
				bitmap != null -> Image(bitmap = bitmap, contentDescription = label, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
				serverImageVisible -> Image(painter = serverPainter, contentDescription = label, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
				addTile -> Text(if (label == addUserLabel) "+" else label, color = Color.White, fontSize = 28.sp)
				else -> Text(
					org.jellyfin.androidtv.betterfin.profile.UserInitials.from(label),
					color = Color.White,
					fontSize = 36.sp,
				)
			}
		}
		Text(
			text = label,
			color = Color.White,
			maxLines = 1,
			overflow = TextOverflow.Ellipsis,
			textAlign = TextAlign.Center,
			modifier = Modifier.padding(top = 10.dp),
		)
		if (focused && onChangePicture != null) {
			Text(changePictureLabel, color = Color(0xFF9ED0F5), fontSize = 14.sp)
		}
	}
}
