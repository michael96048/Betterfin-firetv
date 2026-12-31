package org.jellyfin.androidtv.betterfin.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.fragment.app.Fragment
import androidx.fragment.compose.content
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
			Column(Modifier.fillMaxSize().padding(32.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
				Text("Change picture")
				groups.forEach { group ->
					Text(group.title)
					LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(4.dp)) {
						items(group.assets) { asset ->
							val bitmap = remember(asset) {
								context.assets.open(asset).use { android.graphics.BitmapFactory.decodeStream(it) }.asImageBitmap()
							}
							Image(
								bitmap = bitmap,
								contentDescription = group.title,
								contentScale = ContentScale.Crop,
								modifier = Modifier
									.size(88.dp)
									.clip(CircleShape)
									.border(2.dp, Color(0xFF7EC8FF), CircleShape)
									.clickable {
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
