package org.jellyfin.androidtv.util.profile.codec

import android.media.MediaCodecInfo
import android.media.MediaCodecInfo.CodecProfileLevel
import android.media.MediaCodecList
import android.media.MediaFormat
import android.util.Size
import org.jellyfin.androidtv.util.AndroidVersion
import timber.log.Timber

/**
 * Queries device codec capabilities from Android's [MediaCodecList].
 */
class MediaCodecQuery(
	private val mediaCodecList: MediaCodecList,
	private val softwareCodecsEnabled: Boolean,
) {
	private val MediaCodecInfo.isSoftwareCodec: Boolean
		get() = (AndroidVersion.isAtLeastQ && isSoftwareOnly) || isVirtualDecoder(name)

	private fun decoderInfos(hardwareOnly: Boolean = false): Sequence<MediaCodecInfo> =
		mediaCodecList.codecInfos.asSequence()
			.filter { !it.isEncoder }
			.filter { hardwareOnly || softwareCodecsEnabled || !it.isSoftwareCodec }
			.filter { !hardwareOnly || !it.isSoftwareCodec }

	fun hasCodecForMime(mime: String, hardwareOnly: Boolean = false): Boolean {
		val info = decoderInfos(hardwareOnly).firstOrNull { info ->
			info.supportedTypes.any { it.equals(mime, ignoreCase = true) }
		} ?: return false

		Timber.i("found codec %s for mime %s", info.name, mime)
		return true
	}

	fun hasDecoder(mime: String, profile: Int, level: Int, hardwareOnly: Boolean = false): Boolean =
		decoderInfos(hardwareOnly).any { info -> supportsProfileLevel(info, mime, profile, level) }

	fun getDecoderLevel(mime: String, profile: Int, hardwareOnly: Boolean = false): Int {
		var maxLevel = 0

		for (info in decoderInfos(hardwareOnly)) {
			val capabilities = getCapabilitiesOrNull(info, mime) ?: continue
			for (profileLevel in capabilities.profileLevels) {
				if (profileLevel.profile == profile) {
					maxLevel = maxOf(maxLevel, profileLevel.level)
				}
			}
		}

		return maxLevel
	}

	fun getMaxResolution(mime: String, hardwareOnly: Boolean = false): Size {
		val hardwareResolutions = mutableListOf<Size>()
		val softwareResolutions = mutableListOf<Size>()

		for (info in decoderInfos(hardwareOnly)) {
			val capabilities = getCapabilitiesOrNull(info, mime)?.videoCapabilities ?: continue
			val width = capabilities.supportedWidths?.upper ?: continue
			val height = capabilities.supportedHeights?.upper ?: continue
			if (width <= 0 || height <= 0) continue

			val resolutions = if (info.isSoftwareCodec) softwareResolutions else hardwareResolutions
			resolutions.add(Size(width, height))
		}

		val resolutions = hardwareResolutions.ifEmpty { softwareResolutions }
		val maxWidth = resolutions.maxOfOrNull { it.width } ?: 0
		val maxHeight = resolutions.maxOfOrNull { it.height } ?: 0

		Timber.d("Computed max resolution for %s: %dx%d", mime, maxWidth, maxHeight)
		return Size(maxWidth, maxHeight)
	}

	fun supportsMultiInstance(mime: String): Boolean =
		decoderInfos().any { info -> hasMultipleInstances(info, mime) }

	private fun supportsProfileLevel(info: MediaCodecInfo, mime: String, profile: Int, level: Int): Boolean {
		val capabilities = getCapabilitiesOrNull(info, mime) ?: return false

		return capabilities.profileLevels.any { profileLevel ->
			profileLevel.profile == profile && meetsLevelRequirement(mime, profileLevel.level, level)
		}
	}

	private fun meetsLevelRequirement(mime: String, decoderLevel: Int, requiredLevel: Int): Boolean {
		// H.263 levels are not completely ordered:
		// Level45 support only implies Level10 support
		if (mime.equals(MediaFormat.MIMETYPE_VIDEO_H263, ignoreCase = true)) {
			if (decoderLevel != requiredLevel &&
				decoderLevel == CodecProfileLevel.H263Level45 &&
				requiredLevel > CodecProfileLevel.H263Level10
			) {
				return false
			}
		}

		return decoderLevel >= requiredLevel
	}

	private fun hasMultipleInstances(info: MediaCodecInfo, mime: String): Boolean {
		if (!info.supportedTypes.contains(mime)) return false
		val capabilities = getCapabilitiesOrNull(info, mime) ?: return false
		return capabilities.maxSupportedInstances > 1
	}

	companion object {
		fun isVirtualDecoder(name: String): Boolean {
			val normalized = name.lowercase()
			return normalized.startsWith("c2.goldfish.") ||
				normalized.startsWith("omx.google.") ||
				normalized.startsWith("c2.android.")
		}
	}

	private fun getCapabilitiesOrNull(
		info: MediaCodecInfo,
		mime: String,
	): MediaCodecInfo.CodecCapabilities? = try {
		info.getCapabilitiesForType(mime)
	} catch (_: IllegalArgumentException) {
		null
	}
}
