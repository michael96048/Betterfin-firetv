package org.jellyfin.androidtv.betterfin.shield

import android.content.Context
import android.view.Display

/**
 * Display HDR support reported by the current screen.
 * A missing capability report leaves decoder results unchanged.
 */
object DisplayCapabilities {
	fun supportsHdr10(context: Context): Boolean = supports(context, Display.HdrCapabilities.HDR_TYPE_HDR10)

	fun supportsDolbyVision(context: Context): Boolean = supports(context, Display.HdrCapabilities.HDR_TYPE_DOLBY_VISION)

	private fun supports(context: Context, type: Int): Boolean {
		val types = context.display?.hdrCapabilities?.supportedHdrTypes ?: return true
		if (types.isEmpty()) return true
		return types.contains(type)
	}
}
