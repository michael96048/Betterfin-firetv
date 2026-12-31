package org.jellyfin.androidtv.ui.settings.screen

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.betterfin.profile.ProfilePictureCatalog
import org.jellyfin.androidtv.betterfin.profile.ProfilePictureStore
import org.jellyfin.androidtv.ui.base.Text
import org.jellyfin.androidtv.ui.base.list.ListButton
import org.jellyfin.androidtv.ui.navigation.LocalRouter
import org.jellyfin.androidtv.ui.settings.composable.SettingsColumn
import org.koin.compose.koinInject

@Composable
fun SettingsProfilePictureScreen(userId: String) {
	val context = LocalContext.current
	val store = koinInject<ProfilePictureStore>()
	val router = LocalRouter.current
	val groups = remember {
		ProfilePictureCatalog.groups { folder ->
			context.assets.list(folder).orEmpty().map { "$folder/$it" }
		}
	}
	SettingsColumn {
		item {
			ListButton(
				headingContent = { Text(stringResource(R.string.lbl_remove_picture)) },
				captionContent = { Text(stringResource(R.string.lbl_use_initials)) },
				onClick = {
					store.setChoice(userId, null)
					router.back()
				},
			)
		}
		groups.forEach { group ->
			item { Text(group.title) }
			group.assets.forEach { asset ->
				item {
					val bitmap = remember(asset) {
						context.assets.open(asset).use { android.graphics.BitmapFactory.decodeStream(it) }.asImageBitmap()
					}
					ListButton(
						leadingContent = {
							Image(
								bitmap = bitmap,
								contentDescription = group.title,
								contentScale = ContentScale.Crop,
								modifier = Modifier.size(48.dp).clip(CircleShape),
							)
						},
						headingContent = { Text(group.title) },
						onClick = {
							store.setChoice(userId, asset)
							router.back()
						},
					)
				}
			}
		}
	}
}
