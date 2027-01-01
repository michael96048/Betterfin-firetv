package org.jellyfin.androidtv.betterfin.shield

import android.content.Context
import android.os.Build
import android.view.Display
import android.view.WindowManager

/**
 * Display HDR support reported by the current screen.
 * A missing capability report leaves decoder results unchanged.
 */
object DisplayCapabilities {
	fun supportsHdr10(context: Context): Boolean = supports(context, Display.HdrCapabilities.HDR_TYPE_HDR10)

	fun supportsDolbyVision(context: Context): Boolean = supports(context, Display.HdrCapabilities.HDR_TYPE_DOLBY_VISION)

	private fun supports(context: Context, type: Int): Boolean {
		val types = display(context)?.hdrCapabilities?.supportedHdrTypes ?: return true
		if (types.isEmpty()) return true
		return types.contains(type)
	}

	private fun display(context: Context): Display? {
		if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) return context.display
		@Suppress("DEPRECATION")
		return (context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager)?.defaultDisplay
	}
}
