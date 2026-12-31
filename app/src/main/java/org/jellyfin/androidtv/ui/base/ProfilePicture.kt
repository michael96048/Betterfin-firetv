package org.jellyfin.androidtv.ui.base

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImagePainter
import coil3.compose.rememberAsyncImagePainter

@Composable
fun ProfilePicture(
	url: String?,
	modifier: Modifier = Modifier,
	contentDescription: String? = null,
	iconPadding: PaddingValues = PaddingValues.Zero,
	displayName: String? = null,
	localAsset: String? = null,
) {
	Box(
		modifier = modifier
	) {
		val userImagePainter = rememberAsyncImagePainter(url)
		val userImageState by userImagePainter.state.collectAsState()
		val userImageVisible = userImageState is AsyncImagePainter.State.Success

		val context = LocalContext.current
		val localBitmap = remember(localAsset) {
			localAsset?.let { path ->
				runCatching {
					context.assets.open(path).use { android.graphics.BitmapFactory.decodeStream(it) }.asImageBitmap()
				}.getOrNull()
			}
		}
		if (!userImageVisible && localBitmap != null) {
			Image(
				bitmap = localBitmap,
				contentDescription = contentDescription,
				contentScale = ContentScale.Crop,
				modifier = Modifier.aspectRatio(1f),
			)
		} else if (!userImageVisible) {
			Text(
				text = org.jellyfin.androidtv.betterfin.profile.UserInitials.from(displayName),
				modifier = Modifier.align(Alignment.Center),
			)
		} else {
			Image(
				painter = userImagePainter,
				contentDescription = contentDescription,
				contentScale = ContentScale.Crop,
				modifier = Modifier
					.aspectRatio(1f)
			)
		}
	}
}
