package org.jellyfin.androidtv.betterfin.ui

import android.content.res.AssetManager
import android.graphics.BitmapFactory
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jellyfin.androidtv.betterfin.profile.ProfilePictureCatalog

@Composable
fun rememberProfilePictureGroups(): List<ProfilePictureCatalog.Group> {
	val assets = LocalContext.current.assets
	val groups by produceState(emptyList<ProfilePictureCatalog.Group>()) {
		value = withContext(Dispatchers.IO) { ProfilePictureCatalog.load(assets) }
	}
	return groups
}

@Composable
fun rememberProfilePictureBitmap(assetPath: String?): ImageBitmap? {
	val assets = LocalContext.current.assets
	val bitmap by produceState<ImageBitmap?>(null, assetPath) {
		value = assetPath?.let { path ->
			withContext(Dispatchers.IO) { decodeProfilePicture(assets, path) }
		}
	}
	return bitmap
}

fun decodeProfilePicture(assets: AssetManager, assetPath: String): ImageBitmap? =
	runCatching {
		assets.open(assetPath).use { BitmapFactory.decodeStream(it) }?.asImageBitmap()
	}.getOrNull()
