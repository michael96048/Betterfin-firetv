package org.jellyfin.androidtv.betterfin.trial

import android.content.Context
import android.content.Intent
import androidx.core.content.edit
import org.jellyfin.androidtv.BuildConfig

/**
 * Debug-only purchase and trial hooks. Release builds ignore every extra.
 */
object DebugPurchaseHooks {
	fun apply(context: Context, intent: Intent?, trialRepository: TrialRepository, store: LifetimeStore) {
		if (!BuildConfig.DEBUG || intent == null) return
		val prefs = context.getSharedPreferences("betterfin_debug_iap", Context.MODE_PRIVATE)
		if (intent.hasExtra("betterfinFakeCatalog")) {
			prefs.edit { putBoolean("fake_catalog", intent.getBooleanExtra("betterfinFakeCatalog", false)) }
		}
		if (intent.getBooleanExtra("betterfinFakePurchase", false)) {
			trialRepository.markIapUnlocked()
		}
		if (intent.getBooleanExtra("betterfinClearPurchase", false)) {
			trialRepository.clearIapUnlock()
		}
		if (intent.hasExtra("betterfinTrialDaysAgo")) {
			trialRepository.applyDebugTrialDaysAgo(intent.getIntExtra("betterfinTrialDaysAgo", 0))
		}
		store.refresh()
	}
}
