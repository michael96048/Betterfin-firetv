package org.jellyfin.androidtv.ui.playback.overlay.action

import android.app.AlertDialog
import android.content.Context
import android.view.View
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.betterfin.playback.PlaybackQualityOptions
import org.jellyfin.androidtv.data.compat.StreamInfo
import org.jellyfin.androidtv.preference.UserPreferences
import org.jellyfin.androidtv.ui.playback.PlaybackController
import org.jellyfin.androidtv.ui.playback.VideoQualityController
import org.jellyfin.androidtv.ui.playback.VideoSpeedController
import org.jellyfin.androidtv.ui.playback.overlay.CustomPlaybackTransportControlGlue
import org.jellyfin.androidtv.ui.playback.overlay.VideoPlayerAdapter
import org.jellyfin.androidtv.ui.playback.setSubtitleIndex
import org.jellyfin.androidtv.util.sdk.compat.getVideoStream
import org.jellyfin.sdk.model.api.MediaStreamType
import org.jellyfin.sdk.model.api.PlayMethod
import org.koin.java.KoinJavaComponent

class PlaybackOptionsAction(
	context: Context,
	customPlaybackTransportControlGlue: CustomPlaybackTransportControlGlue,
) : CustomAction(context, customPlaybackTransportControlGlue) {
	private val userPreferences = KoinJavaComponent.get<UserPreferences>(UserPreferences::class.java)
	private val qualityController = VideoQualityController(userPreferences[UserPreferences.maxBitrate], userPreferences)

	init {
		initializeWithIcon(R.drawable.ic_more_vert)
	}

	override fun handleClickAction(
		playbackController: PlaybackController,
		videoPlayerAdapter: VideoPlayerAdapter,
		context: Context,
		view: View,
	) {
		videoPlayerAdapter.leanbackOverlayFragment.setFading(false)
		val items = mutableListOf(
			context.getString(R.string.lbl_quality_profile),
			context.getString(R.string.lbl_subtitle_track),
			context.getString(R.string.lbl_audio_track),
			context.getString(R.string.lbl_playback_speed),
			context.getString(R.string.lbl_playback_info),
			context.getString(R.string.lbl_zoom),
		)
		if (videoPlayerAdapter.hasChapters()) items.add(context.getString(R.string.lbl_chapters))

		AlertDialog.Builder(context)
			.setTitle(R.string.lbl_playback_options)
			.setItems(items.toTypedArray()) { _, which ->
				when (items[which]) {
					context.getString(R.string.lbl_quality_profile) -> showQualityMenu(playbackController, videoPlayerAdapter, context)
					context.getString(R.string.lbl_subtitle_track) -> showSubtitleMenu(playbackController, videoPlayerAdapter, context)
					context.getString(R.string.lbl_audio_track) -> showAudioMenu(playbackController, videoPlayerAdapter, context)
					context.getString(R.string.lbl_playback_speed) -> showSpeedMenu(playbackController, videoPlayerAdapter, context)
					context.getString(R.string.lbl_playback_info) -> showPlaybackInfo(playbackController, videoPlayerAdapter, context)
					context.getString(R.string.lbl_zoom) -> showZoomMenu(playbackController, videoPlayerAdapter, context, view)
					context.getString(R.string.lbl_chapters) -> showChapterMenu(playbackController, videoPlayerAdapter, context, view)
				}
			}
			.setOnDismissListener { videoPlayerAdapter.leanbackOverlayFragment.setFading(true) }
			.show()
	}

	private fun showQualityMenu(
		playbackController: PlaybackController,
		videoPlayerAdapter: VideoPlayerAdapter,
		context: Context,
	) {
		val labels = PlaybackQualityOptions.choices.map { qualityLabel(context, it.id) }.toMutableList()
		val autoEnabled = userPreferences[UserPreferences.autoQualityEnabled]
		labels += context.getString(R.string.lbl_auto_quality_downgrade) + ": " +
			context.getString(if (autoEnabled) R.string.lbl_on else R.string.lbl_off).trim()
		val current = PlaybackQualityOptions.matchCurrent(
			userPreferences[UserPreferences.maxBitrate],
			autoEnabled,
		)
		val checked = PlaybackQualityOptions.choices.indexOfFirst { it.id == current }.coerceAtLeast(0)

		AlertDialog.Builder(context)
			.setTitle(R.string.lbl_quality_profile)
			.setSingleChoiceItems(labels.toTypedArray(), checked) { dialog, which ->
				if (which < PlaybackQualityOptions.choices.size) {
					val choice = PlaybackQualityOptions.choices[which]
					qualityController.currentQuality = choice.maxBitrate
					userPreferences[UserPreferences.autoQualityEnabled] = choice.enableAutoQuality
					playbackController.refreshStream()
				} else {
					userPreferences[UserPreferences.autoQualityEnabled] = !autoEnabled
				}
				dialog.dismiss()
				videoPlayerAdapter.leanbackOverlayFragment.setFading(true)
			}
			.setOnDismissListener { videoPlayerAdapter.leanbackOverlayFragment.setFading(true) }
			.show()
	}

	private fun showSubtitleMenu(
		playbackController: PlaybackController,
		videoPlayerAdapter: VideoPlayerAdapter,
		context: Context,
	) {
		val streams = playbackController.currentMediaSource?.mediaStreams.orEmpty()
			.filter { it.type == MediaStreamType.SUBTITLE }
		val labels = mutableListOf(context.getString(R.string.lbl_none))
		labels += streams.map { it.displayTitle ?: context.getString(R.string.lbl_subtitle_track) }
		labels += context.getString(R.string.lbl_subtitle_offset) + ": " + context.getString(R.string.lbl_subtitle_offset_up)
		labels += context.getString(R.string.lbl_subtitle_offset) + ": " + context.getString(R.string.lbl_subtitle_offset_down)
		val current = playbackController.subtitleStreamIndex
		val checked = if (current < 0) 0 else streams.indexOfFirst { it.index == current } + 1

		AlertDialog.Builder(context)
			.setTitle(R.string.lbl_subtitle_track)
			.setSingleChoiceItems(labels.toTypedArray(), checked.coerceAtLeast(0)) { dialog, which ->
				when {
					which == 0 -> playbackController.setSubtitleIndex(-1)
					which <= streams.size -> playbackController.setSubtitleIndex(streams[which - 1].index)
					which == streams.size + 1 -> adjustSubtitleOffset(playbackController, SUBTITLE_OFFSET_STEP)
					else -> adjustSubtitleOffset(playbackController, -SUBTITLE_OFFSET_STEP)
				}
				dialog.dismiss()
				videoPlayerAdapter.leanbackOverlayFragment.setFading(true)
			}
			.setOnDismissListener { videoPlayerAdapter.leanbackOverlayFragment.setFading(true) }
			.show()
	}

	private fun adjustSubtitleOffset(playbackController: PlaybackController, delta: Float) {
		val next = (userPreferences[UserPreferences.subtitlesOffsetPosition] + delta).coerceIn(0f, MAX_SUBTITLE_OFFSET)
		userPreferences[UserPreferences.subtitlesOffsetPosition] = next
		playbackController.setSubtitleOffset(next)
	}

	private fun showAudioMenu(
		playbackController: PlaybackController,
		videoPlayerAdapter: VideoPlayerAdapter,
		context: Context,
	) {
		val tracks = playbackController.currentStreamInfo?.selectableAudioStreams.orEmpty()
		if (tracks.isEmpty()) return
		val labels = tracks.map { it.displayTitle ?: context.getString(R.string.lbl_audio_track) }.toTypedArray()
		val checked = tracks.indexOfFirst { it.index == playbackController.audioStreamIndex }.coerceAtLeast(0)
		AlertDialog.Builder(context)
			.setTitle(R.string.lbl_audio_track)
			.setSingleChoiceItems(labels, checked) { dialog, which ->
				playbackController.switchAudioStream(tracks[which].index)
				dialog.dismiss()
				videoPlayerAdapter.leanbackOverlayFragment.setFading(true)
			}
			.setOnDismissListener { videoPlayerAdapter.leanbackOverlayFragment.setFading(true) }
			.show()
	}

	private fun showSpeedMenu(
		playbackController: PlaybackController,
		videoPlayerAdapter: VideoPlayerAdapter,
		context: Context,
	) {
		val speedController = VideoSpeedController(playbackController)
		val speeds = VideoSpeedController.SpeedSteps.entries.filter { it.speed >= MIN_OVERFLOW_SPEED }
		val labels = speeds.map { String.format(java.util.Locale.US, "%.2fx", it.speed) }.toTypedArray()
		val checked = speeds.indexOf(speedController.currentSpeed).coerceAtLeast(0)
		AlertDialog.Builder(context)
			.setTitle(R.string.lbl_playback_speed)
			.setSingleChoiceItems(labels, checked) { dialog, which ->
				speedController.currentSpeed = speeds[which]
				dialog.dismiss()
				videoPlayerAdapter.leanbackOverlayFragment.setFading(true)
			}
			.setOnDismissListener { videoPlayerAdapter.leanbackOverlayFragment.setFading(true) }
			.show()
	}

	private fun showPlaybackInfo(
		playbackController: PlaybackController,
		videoPlayerAdapter: VideoPlayerAdapter,
		context: Context,
	) {
		AlertDialog.Builder(context)
			.setTitle(R.string.lbl_playback_info)
			.setMessage(buildPlaybackInfo(playbackController, context))
			.setPositiveButton(R.string.btn_got_it, null)
			.setOnDismissListener { videoPlayerAdapter.leanbackOverlayFragment.setFading(true) }
			.show()
	}

	private fun showZoomMenu(
		playbackController: PlaybackController,
		videoPlayerAdapter: VideoPlayerAdapter,
		context: Context,
		view: View,
	) {
		// Reuse the existing zoom picker from the overlay.
		ZoomAction(context, customPlaybackTransportControlGlue)
			.handleClickAction(playbackController, videoPlayerAdapter, context, view)
	}

	private fun showChapterMenu(
		playbackController: PlaybackController,
		videoPlayerAdapter: VideoPlayerAdapter,
		context: Context,
		view: View,
	) {
		ChapterAction(context, customPlaybackTransportControlGlue)
			.handleClickAction(playbackController, videoPlayerAdapter, context, view)
	}

	private fun qualityLabel(context: Context, id: String): String = context.getString(
		when (id) {
			PlaybackQualityOptions.ORIGINAL -> R.string.lbl_quality_original
			PlaybackQualityOptions.P1080 -> R.string.lbl_quality_1080p
			PlaybackQualityOptions.P720 -> R.string.lbl_quality_720p
			PlaybackQualityOptions.P480 -> R.string.lbl_quality_480p
			else -> R.string.lbl_quality_auto
		}
	)

	private fun buildPlaybackInfo(playbackController: PlaybackController, context: Context): String {
		val streamInfo: StreamInfo? = playbackController.currentStreamInfo
		val mediaSource = playbackController.currentMediaSource
		val video = mediaSource?.getVideoStream()
		val audio = mediaSource?.mediaStreams?.firstOrNull {
			it.type == MediaStreamType.AUDIO && it.index == playbackController.audioStreamIndex
		} ?: mediaSource?.mediaStreams?.firstOrNull { it.type == MediaStreamType.AUDIO }

		return buildString {
			appendLine(context.getString(R.string.playback_info_play_method, playMethodLabel(streamInfo, context)))
			mediaSource?.container?.let { appendLine(context.getString(R.string.playback_info_container, it.uppercase())) }
			appendVideoInfo(this, video, context)
			appendAudioInfo(this, audio, context)
		}.trim()
	}

	private fun playMethodLabel(streamInfo: StreamInfo?, context: Context): String = when (streamInfo?.playMethod) {
		PlayMethod.DIRECT_STREAM -> context.getString(R.string.playback_info_direct_stream)
		PlayMethod.TRANSCODE -> context.getString(R.string.playback_info_transcoding)
		else -> context.getString(R.string.playback_info_direct_play)
	}

	private fun appendVideoInfo(
		builder: StringBuilder,
		video: org.jellyfin.sdk.model.api.MediaStream?,
		context: Context,
	) {
		if (video == null) return
		builder.appendLine()
		builder.appendLine(context.getString(R.string.playback_info_video_title))
		video.codec?.let { builder.appendLine(context.getString(R.string.playback_info_codec, it.uppercase())) }
		val width = video.width ?: 0
		val height = video.height ?: 0
		if (width > 0 && height > 0) {
			builder.appendLine("${context.getString(R.string.playback_info_video_title)}: ${width}x${height}")
		}
		video.bitRate?.takeIf { it > 0 }?.let {
			builder.appendLine(context.getString(R.string.playback_info_bitrate, "${it / BITS_PER_KILOBIT} kbps"))
		}
	}

	private fun appendAudioInfo(
		builder: StringBuilder,
		audio: org.jellyfin.sdk.model.api.MediaStream?,
		context: Context,
	) {
		if (audio == null) return
		builder.appendLine()
		builder.appendLine(context.getString(R.string.playback_info_audio_title))
		audio.codec?.let { builder.appendLine(context.getString(R.string.playback_info_codec, it.uppercase())) }
		audio.channels?.let { builder.appendLine(context.getString(R.string.playback_info_channels, it)) }
		audio.language?.let { builder.appendLine(it) }
	}

	companion object {
		private const val SUBTITLE_OFFSET_STEP = 0.04f
		private const val MAX_SUBTITLE_OFFSET = 0.8f
		private const val MIN_OVERFLOW_SPEED = 0.5f
		private const val BITS_PER_KILOBIT = 1000
	}
}
