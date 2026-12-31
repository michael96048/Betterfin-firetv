package org.jellyfin.androidtv.ui.playback.overlay.action

import android.content.Context
import android.view.Gravity
import android.view.View
import android.widget.PopupMenu
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.betterfin.playback.AudioTrackBadge
import org.jellyfin.androidtv.betterfin.playback.AudioTrackLabels
import org.jellyfin.androidtv.ui.playback.PlaybackController
import org.jellyfin.androidtv.ui.playback.overlay.CustomPlaybackTransportControlGlue
import org.jellyfin.androidtv.ui.playback.overlay.VideoPlayerAdapter

class SelectAudioAction(
	context: Context,
	customPlaybackTransportControlGlue: CustomPlaybackTransportControlGlue,
) : CustomAction(context, customPlaybackTransportControlGlue) {
	private var popup: PopupMenu? = null
	private val actionContext = context

	init {
		initializeWithIcon(R.drawable.ic_audio_speaker_waves)
	}

	fun updateBadge(playbackController: PlaybackController) {
		val tracks = playbackController.currentStreamInfo?.selectableAudioStreams.orEmpty()
		if (tracks.isEmpty()) {
			initializeWithIcon(R.drawable.ic_audio_speaker_waves)
			return
		}
		val currentIndex = playbackController.audioStreamIndex
		val currentTrackIndex = tracks.indexOfFirst { it.index == currentIndex }.takeIf { it >= 0 } ?: 0
		val currentTrack = tracks[currentTrackIndex]
		val label = AudioTrackLabels.badgeLabel(currentTrack.language, currentTrackIndex + 1)
		initializeWithDrawable(AudioTrackBadge.create(actionContext, label))
	}

	override fun handleClickAction(
		playbackController: PlaybackController,
		videoPlayerAdapter: VideoPlayerAdapter,
		context: Context,
		view: View,
	) {
		videoPlayerAdapter.leanbackOverlayFragment.setFading(false)
		val audioTracks = playbackController.currentStreamInfo?.selectableAudioStreams ?: return
		val currentAudioIndex = playbackController.audioStreamIndex

		dismissPopup()
		popup = PopupMenu(context, view, Gravity.END).apply {
			with(menu) {
				for (track in audioTracks) {
					add(0, track.index, track.index, track.displayTitle).apply {
						isChecked = currentAudioIndex == track.index
					}
				}
				setGroupCheckable(0, true, false)
			}

			setOnDismissListener {
				videoPlayerAdapter.leanbackOverlayFragment.setFading(true)
				popup = null
			}
			setOnMenuItemClickListener { item ->
				playbackController.switchAudioStream(item.itemId)
				updateBadge(playbackController)
				true
			}
		}
		popup?.show()
	}

	fun dismissPopup() {
		popup?.dismiss()
	}
}
