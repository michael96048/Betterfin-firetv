package org.jellyfin.androidtv.betterfin.trial

import kotlinx.coroutines.flow.StateFlow

/**
 * Store entitlement for the one-time Betterfin lifetime unlock.
 * Each product flavor supplies its own implementation.
 */
interface LifetimeStore {
	val price: StateFlow<String?>
	val storeAvailable: StateFlow<Boolean>
	val status: StateFlow<String?>
	val purchaseUiEnabled: Boolean
	val trialGateEnabled: Boolean

	fun start()
	fun refresh()
	suspend fun awaitStoreAvailability(): Boolean
	fun purchase()
	fun restore()

	companion object {
		const val SKU = "betterfin_lifetime"
	}
}
