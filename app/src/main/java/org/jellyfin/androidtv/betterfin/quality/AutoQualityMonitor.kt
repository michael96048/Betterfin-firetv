package org.jellyfin.androidtv.betterfin.quality

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.auth.repository.ServerRepository
import org.jellyfin.androidtv.preference.UserPreferences
import org.jellyfin.androidtv.preference.constant.AutoQualityScope
import org.jellyfin.androidtv.ui.playback.PlaybackController
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import timber.log.Timber

class AutoQualityMonitor : KoinComponent {
	private val userPreferences by inject<UserPreferences>()
	private val serverRepository by inject<ServerRepository>()
	private val handler = Handler(Looper.getMainLooper())

	private var bufferingStartedAt = 0L
	private var playbackStarted = false
	private var reloading = false
	private val stallTimes = mutableListOf<Long>()
	private var controller: PlaybackController? = null
	private var context: Context? = null
	private var currentBitrateBps: Int = 0
	private var mediaBitrateBps: Int = 0
	private var measuredBitrateBps: Int = 0

	private val tick = object : Runnable {
		override fun run() {
			evaluate()
			if (bufferingStartedAt > 0L) handler.postDelayed(this, 1_000L)
		}
	}

	fun attach(context: Context, controller: PlaybackController) {
		this.context = context
		this.controller = controller
	}

	fun onPlaybackStarted() {
		playbackStarted = true
		reloading = false
		bufferingStartedAt = 0L
		handler.removeCallbacks(tick)
	}

	fun onBitrateKnown(bitrateBps: Int) {
		if (bitrateBps > 0) currentBitrateBps = bitrateBps
	}

	fun onMediaBitrateKnown(bitrateBps: Int) {
		if (bitrateBps > 0) mediaBitrateBps = bitrateBps
	}

	fun onMeasuredBandwidth(bitrateBps: Int) {
		if (bitrateBps > 0) measuredBitrateBps = bitrateBps
	}

	fun onBuffering() {
		if (bufferingStartedAt == 0L) {
			bufferingStartedAt = System.currentTimeMillis()
			if (playbackStarted) stallTimes += System.currentTimeMillis() / 1000
			handler.post(tick)
		}
	}

	fun onReady() {
		bufferingStartedAt = 0L
		handler.removeCallbacks(tick)
		if (!playbackStarted) playbackStarted = true
	}

	fun onPlaybackEnded() {
		handler.removeCallbacks(tick)
		bufferingStartedAt = 0L
		playbackStarted = false
		reloading = false
		stallTimes.clear()
		currentBitrateBps = 0
		mediaBitrateBps = 0
		measuredBitrateBps = 0
		SessionBitrateStore.reset()
	}

	private fun evaluate() {
		val ctx = context ?: return
		val playback = controller ?: return
		if (bufferingStartedAt == 0L) return

		val enabled = userPreferences[UserPreferences.autoQualityEnabled]
		val remoteOnly = userPreferences[UserPreferences.autoQualityScope] == AutoQualityScope.REMOTE_ONLY
		val serverUrl = serverRepository.currentServer.value?.address
		if (!AutoQualityEngine.autoQualityAllowed(enabled, remoteOnly, serverUrl)) return

		val bufferSeconds = ((System.currentTimeMillis() - bufferingStartedAt) / 1000L).toInt()
		val nowSeconds = System.currentTimeMillis() / 1000
		val stalls = AutoQualityEngine.countRecentStalls(stallTimes, nowSeconds)
		val configured = ((userPreferences[UserPreferences.maxBitrate].toFloatOrNull() ?: 100f) * 1_000_000).toInt()
		val playing = AutoQualityEngine.currentPlayingBitrateOrFallback(
			streamBitrate = currentBitrateBps,
			mediaBitrate = mediaBitrateBps,
			sessionCap = SessionBitrateStore.sessionMaxBitrateBps ?: configured,
			allowFallback = true,
		)

		if (!AutoQualityEngine.shouldStepDownForBuffering(playbackStarted, bufferSeconds, stalls, playing, reloading)) {
			return
		}

		val next = SessionBitrateStore.stepDown(playing, measuredBitrateBps)
		if (next >= playing && playing > 0 && playing <= AutoQualityEngine.MINIMUM_BITRATE_BPS) return

		reloading = true
		bufferingStartedAt = 0L
		handler.removeCallbacks(tick)
		Timber.i("Auto quality stepping down to $next bps")
		Toast.makeText(ctx, ctx.getString(R.string.msg_auto_quality_step_down, next / 1_000_000f), Toast.LENGTH_SHORT).show()
		playback.refreshStream()
	}
}
