package org.jellyfin.androidtv.betterfin.shield

import android.os.Build
import android.view.Surface
import android.view.SurfaceView
import androidx.media3.ui.PlayerView

object SurfaceFrameRate {
	fun apply(playerView: PlayerView?, frameRate: Float) {
		if (playerView == null || frameRate <= 0f || Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
		val surface = (playerView.videoSurfaceView as? SurfaceView)?.holder?.surface ?: return
		if (!surface.isValid) return
		surface.setFrameRate(frameRate, Surface.FRAME_RATE_COMPATIBILITY_FIXED_SOURCE)
	}
}
