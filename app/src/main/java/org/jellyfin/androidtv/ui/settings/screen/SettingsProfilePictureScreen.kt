package org.jellyfin.androidtv.ui.settings.screen

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.betterfin.profile.ProfilePictureStore
import org.jellyfin.androidtv.betterfin.ui.rememberProfilePictureBitmap
import org.jellyfin.androidtv.betterfin.ui.rememberProfilePictureGroups
import org.jellyfin.androidtv.ui.base.Text
import org.jellyfin.androidtv.ui.base.list.ListButton
import org.jellyfin.androidtv.ui.navigation.LocalRouter
import org.jellyfin.androidtv.ui.settings.composable.SettingsColumn
import org.koin.compose.koinInject

@Composable
fun SettingsProfilePictureScreen(userId: String) {
	val store = koinInject<ProfilePictureStore>()
	val router = LocalRouter.current
	val groups = rememberProfilePictureGroups()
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
					val bitmap = rememberProfilePictureBitmap(asset)
					ListButton(
						leadingContent = {
							if (bitmap != null) {
								Image(
									bitmap = bitmap,
									contentDescription = group.title,
									contentScale = ContentScale.Crop,
									modifier = Modifier.size(48.dp).clip(CircleShape),
								)
							}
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
