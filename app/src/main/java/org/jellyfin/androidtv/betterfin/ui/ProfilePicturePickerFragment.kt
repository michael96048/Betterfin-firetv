package org.jellyfin.androidtv.betterfin.ui

import android.os.Bundle
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.Fragment
import androidx.fragment.compose.content
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.betterfin.profile.ProfilePictureCatalog
import org.jellyfin.androidtv.betterfin.profile.ProfilePictureStore
import org.jellyfin.androidtv.ui.base.JellyfinTheme
import org.jellyfin.androidtv.ui.base.Text
import org.koin.compose.koinInject

class ProfilePicturePickerFragment : Fragment() {
	override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?) = content {
		val userId = requireArguments().getString(ARG_USER_ID).orEmpty()
		JellyfinTheme {
			val context = LocalContext.current
			val store = koinInject<ProfilePictureStore>()
			val groups = remember {
				ProfilePictureCatalog.groups { folder ->
					context.assets.list(folder).orEmpty().map { "$folder/$it" }
				}
			}
			val removeFocus = remember { FocusRequester() }
			LaunchedEffect(Unit) { removeFocus.requestFocus() }
			Column(
				Modifier
					.fillMaxSize()
					.background(Color(0xFF061525))
					.padding(32.dp),
				verticalArrangement = Arrangement.spacedBy(18.dp),
			) {
				Text(context.getString(R.string.lbl_change_picture), color = Color.White, fontSize = 28.sp)
				RemovePictureTile(
					modifier = Modifier.focusRequester(removeFocus),
					onClick = {
						store.setChoice(userId, null)
						parentFragmentManager.popBackStack()
					},
				)
				groups.forEach { group ->
					Text(group.title, color = Color.White)
					LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(4.dp)) {
						items(group.assets) { asset ->
							PickerAvatarTile(
								asset = asset,
								contentDescription = group.title,
								onClick = {
									store.setChoice(userId, asset)
									parentFragmentManager.popBackStack()
								},
							)
						}
					}
				}
			}
		}
	}

	companion object {
		const val ARG_USER_ID = "user_id"
	}
}

@Composable
private fun RemovePictureTile(
	modifier: Modifier = Modifier,
	onClick: () -> Unit,
) {
	val context = LocalContext.current
	var focused by remember { mutableStateOf(false) }
	Column(
		horizontalAlignment = Alignment.CenterHorizontally,
		modifier = modifier
			.onFocusChanged { focused = it.isFocused }
			.onPreviewKeyEvent { event ->
				if (event.nativeKeyEvent.action != KeyEvent.ACTION_UP) return@onPreviewKeyEvent false
				if (RemoteSelectKeys.isSelectKey(event.nativeKeyEvent.keyCode)) {
					onClick()
					true
				} else false
			}
			.focusable()
			.padding(4.dp),
	) {
		Box(
			contentAlignment = Alignment.Center,
			modifier = Modifier
				.size(88.dp)
				.clip(CircleShape)
				.background(Color(0xFF16324A))
				.border(if (focused) 4.dp else 2.dp, Color(0xFF7EC8FF), CircleShape),
		) {
			Text("A", color = Color.White, fontSize = 28.sp)
		}
		Text(context.getString(R.string.lbl_remove_picture), color = Color.White)
		Text(context.getString(R.string.lbl_use_initials), color = Color(0xFF9ED0F5), fontSize = 14.sp)
	}
}

@Composable
private fun PickerAvatarTile(
	asset: String,
	contentDescription: String,
	onClick: () -> Unit,
) {
	val context = LocalContext.current
	var focused by remember { mutableStateOf(false) }
	val bitmap = remember(asset) {
		context.assets.open(asset).use { android.graphics.BitmapFactory.decodeStream(it) }.asImageBitmap()
	}
	Image(
		bitmap = bitmap,
		contentDescription = contentDescription,
		contentScale = ContentScale.Crop,
		modifier = Modifier
			.size(88.dp)
			.clip(CircleShape)
			.border(if (focused) 4.dp else 2.dp, Color(0xFF7EC8FF), CircleShape)
			.onFocusChanged { focused = it.isFocused }
			.onPreviewKeyEvent { event ->
				if (event.nativeKeyEvent.action != KeyEvent.ACTION_UP) return@onPreviewKeyEvent false
				if (RemoteSelectKeys.isSelectKey(event.nativeKeyEvent.keyCode)) {
					onClick()
					true
				} else false
			}
			.focusable(),
	)
}
