package org.jellyfin.androidtv.betterfin.trial

import android.annotation.SuppressLint
import android.content.Context
import android.provider.Settings
import androidx.core.content.edit
import org.jellyfin.androidtv.betterfin.BetterfinConstants
import org.jellyfin.androidtv.betterfin.api.BetterfinApiClient
import org.jellyfin.androidtv.betterfin.api.RedeemResult

class TrialRepository(
	private val context: Context,
	private val api: BetterfinApiClient,
	private val enforceTrial: Boolean = true,
) {
	private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

	@SuppressLint("HardwareIds")
	fun deviceHash(): String {
		// Only the one-way SHA-256 hash is sent; the raw ANDROID_ID never leaves the device.
		val androidId = Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID).orEmpty()
		return DeviceHash.sha256(androidId)
	}

	fun isLegacyUnlocked(): Boolean = prefs.getBoolean(KEY_UNLOCKED, false)

	fun isIapUnlocked(): Boolean = prefs.getBoolean(KEY_IAP_UNLOCKED, false)

	fun isLocallyUnlocked(): Boolean = isLegacyUnlocked() || isIapUnlocked()

	fun markUnlocked() {
		prefs.edit { putBoolean(KEY_UNLOCKED, true) }
	}

	fun markIapUnlocked() {
		prefs.edit { putBoolean(KEY_IAP_UNLOCKED, true) }
	}

	fun clearIapUnlock() {
		prefs.edit { putBoolean(KEY_IAP_UNLOCKED, false) }
	}

	fun firstLaunchEpochMs(): Long {
		val existing = prefs.getLong(KEY_FIRST_LAUNCH, 0L)
		if (existing > 0L) return existing
		val now = System.currentTimeMillis()
		prefs.edit { putLong(KEY_FIRST_LAUNCH, now) }
		return now
	}

	fun localDaysRemaining(nowMs: Long = System.currentTimeMillis()): Int {
		val elapsedDays = ((nowMs - firstLaunchEpochMs()) / 86_400_000L).toInt()
		return (BetterfinConstants.TRIAL_DAYS - elapsedDays).coerceAtLeast(0)
	}

	fun localTrialActive(nowMs: Long = System.currentTimeMillis()): Boolean =
		localDaysRemaining(nowMs) > 0

	suspend fun refreshStatus(): TrialAccess {
		if (!enforceTrial || isLocallyUnlocked()) return TrialAccess.Unlocked
		val remote = api.trialStatus(deviceHash(), "v${BetterfinConstants.VERSION_NAME}")
		if (remote != null) {
			if (remote.unlocked || remote.status == "unlocked") {
				markUnlocked()
				return TrialAccess.Unlocked
			}
			if (remote.status == "trial_expired") return TrialAccess.Expired
			val days = remote.daysRemaining ?: localDaysRemaining()
			return TrialAccess.Active(days.coerceAtLeast(0))
		}
		return if (localTrialActive()) TrialAccess.Active(localDaysRemaining()) else TrialAccess.Expired
	}

	suspend fun redeem(code: String): RedeemResult {
		val normalized = UnlockCode.normalize(code)
		if (!UnlockCode.isWellFormed(normalized)) {
			return RedeemResult(ok = false, message = "Enter a code in the form BF-XXXX-XXXX.")
		}
		val result = api.redeem(deviceHash(), normalized)
		if (result.ok && result.status == "unlocked") markUnlocked()
		return result
	}

	companion object {
		const val PREFS_NAME = "betterfin_trial"
		private const val KEY_UNLOCKED = "unlocked"
		private const val KEY_IAP_UNLOCKED = "iap_unlocked"
		private const val KEY_FIRST_LAUNCH = "first_launch_ms"
	}
}

sealed class TrialAccess {
	data object Unlocked : TrialAccess()
	data class Active(val daysRemaining: Int) : TrialAccess()
	data object Expired : TrialAccess()
}
