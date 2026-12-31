package org.jellyfin.androidtv.ui.playback.overlay.action

import android.content.Context
import android.graphics.drawable.Drawable
import android.view.View
import androidx.annotation.DrawableRes
import androidx.core.content.ContextCompat
import androidx.leanback.widget.PlaybackControlsRow
import org.jellyfin.androidtv.ui.playback.PlaybackController
import org.jellyfin.androidtv.ui.playback.overlay.CustomPlaybackTransportControlGlue
import org.jellyfin.androidtv.ui.playback.overlay.LeanbackOverlayFragment
import org.jellyfin.androidtv.ui.playback.overlay.VideoPlayerAdapter

abstract class CustomAction(
	private val context: Context,
	protected val customPlaybackTransportControlGlue: CustomPlaybackTransportControlGlue,
) : PlaybackControlsRow.MultiAction(0) {
	fun onCustomActionClicked(view: View?) {
		// We need a custom onClicked implementation for showing the popup
		customPlaybackTransportControlGlue.onCustomActionClicked(this, view)
	}

	fun initializeWithIcon(@DrawableRes resourceId: Int) {
		initializeWithDrawable(ContextCompat.getDrawable(context, resourceId))
	}

	fun initializeWithDrawable(drawable: Drawable?) {
		icon = drawable
		setDrawables(arrayOf(icon))
	}

	open fun handleClickAction(
		playbackController: PlaybackController,
		videoPlayerAdapter: VideoPlayerAdapter,
		context: Context,
		view: View,
	) {}
}
