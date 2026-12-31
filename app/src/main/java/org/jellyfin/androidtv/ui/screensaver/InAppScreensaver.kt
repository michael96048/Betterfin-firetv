package org.jellyfin.androidtv.ui.screensaver

import androidx.activity.compose.LocalActivity
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import org.jellyfin.androidtv.integration.dream.composable.DreamHost
import org.jellyfin.androidtv.ui.InteractionTrackerViewModel
import org.jellyfin.androidtv.ui.base.dialog.DialogBase
import org.jellyfin.androidtv.util.isMediaSessionKeyEvent
import org.koin.compose.koinInject

@Composable
fun InAppScreensaver() {
	val interactionTrackerViewModel = koinInject<InteractionTrackerViewModel>()
	val visible by interactionTrackerViewModel.visible.collectAsState()
	val activity = LocalActivity.current

	DialogBase(
		visible = visible,
		onDismissRequest = {
			interactionTrackerViewModel.notifyInteraction(canCancel = true, userInitiated = false)
		},
		scrimColor = Color.Black,
		enterTransition = fadeIn(tween(1_000)),
		exitTransition = fadeOut(tween(1_000)),
		suppressScreensaver = false,
		modifier = Modifier
			.fillMaxSize()
			.clickable(
				interactionSource = remember { MutableInteractionSource() },
				indication = null,
			) {
				interactionTrackerViewModel.notifyInteraction(canCancel = true, userInitiated = false)
			}
			.onPreviewKeyEvent { event ->
				if (event.nativeKeyEvent.isMediaSessionKeyEvent()) {
					activity?.dispatchKeyEvent(event.nativeKeyEvent) ?: false
				} else {
					if (event.type == KeyEventType.KeyUp) {
						interactionTrackerViewModel.notifyInteraction(canCancel = true, userInitiated = true)
					}
					true
				}
			}
	) {
		DreamHost()
	}
}
