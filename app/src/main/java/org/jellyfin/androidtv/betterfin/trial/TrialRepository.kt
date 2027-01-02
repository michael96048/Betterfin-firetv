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

	fun firstLaunchEpochMs(): Long = prefs.getLong(KEY_FIRST_LAUNCH, 0L)

	fun rememberTrialStart(startedAtMs: Long) {
		if (startedAtMs <= 0L) return
		val existing = firstLaunchEpochMs()
		val earliest = if (existing > 0L) minOf(existing, startedAtMs) else startedAtMs
		prefs.edit { putLong(KEY_FIRST_LAUNCH, earliest) }
	}

	fun markTrialExpired() {
		prefs.edit { putBoolean(KEY_TRIAL_EXPIRED, true) }
	}

	fun trialKnownExpired(): Boolean = prefs.getBoolean(KEY_TRIAL_EXPIRED, false)

	fun localDaysRemaining(nowMs: Long = System.currentTimeMillis()): Int {
		val started = firstLaunchEpochMs()
		if (started <= 0L) return 0
		val elapsedDays = ((nowMs - started) / DAY_MS).toInt()
		return (BetterfinConstants.TRIAL_DAYS - elapsedDays).coerceAtLeast(0)
	}

	fun localTrialActive(nowMs: Long = System.currentTimeMillis()): Boolean =
		firstLaunchEpochMs() > 0L && localDaysRemaining(nowMs) > 0 && !trialKnownExpired()

	suspend fun refreshStatus(): TrialAccess {
		if (!enforceTrial || isLocallyUnlocked()) return TrialAccess.Unlocked
		val remote = api.trialStatus(deviceHash(), "v${BetterfinConstants.VERSION_NAME}")
		if (remote != null) {
			val remoteDays = remote.daysRemaining
			when {
				remote.startedAtMs != null -> rememberTrialStart(remote.startedAtMs)
				remoteDays != null -> rememberTrialStart(
					System.currentTimeMillis() - (BetterfinConstants.TRIAL_DAYS - remoteDays).coerceAtLeast(0) * DAY_MS,
				)
				firstLaunchEpochMs() <= 0L -> rememberTrialStart(System.currentTimeMillis())
			}
			if (remote.unlocked || remote.status == "unlocked") {
				markUnlocked()
				return TrialAccess.Unlocked
			}
			if (remote.status == "trial_expired" || trialKnownExpired()) {
				markTrialExpired()
				return TrialAccess.Expired
			}
			val days = minOf(remote.daysRemaining ?: localDaysRemaining(), localDaysRemaining())
			if (days <= 0) {
				markTrialExpired()
				return TrialAccess.Expired
			}
			return TrialAccess.Active(days)
		}
		// A backend outage must not start or reopen a trial.
		if (trialKnownExpired() || !localTrialActive()) {
			if (firstLaunchEpochMs() > 0L && localDaysRemaining() <= 0) markTrialExpired()
			return TrialAccess.Expired
		}
		return TrialAccess.Active(localDaysRemaining())
	}

	fun applyDebugTrialDaysAgo(daysAgo: Int, nowMs: Long = System.currentTimeMillis()) {
		if (!org.jellyfin.androidtv.BuildConfig.DEBUG) return
		val started = nowMs - daysAgo.coerceAtLeast(0) * DAY_MS
		prefs.edit {
			putLong(KEY_FIRST_LAUNCH, started)
			putBoolean(KEY_TRIAL_EXPIRED, daysAgo >= BetterfinConstants.TRIAL_DAYS)
		}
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
		private const val KEY_TRIAL_EXPIRED = "trial_expired"
		private const val DAY_MS = 86_400_000L
	}
}

sealed class TrialAccess {
	data object Unlocked : TrialAccess()
	data class Active(val daysRemaining: Int) : TrialAccess()
	data object Expired : TrialAccess()
}
