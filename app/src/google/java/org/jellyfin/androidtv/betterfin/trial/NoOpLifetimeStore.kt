package org.jellyfin.androidtv.betterfin.trial

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Placeholder store for the Android TV build.
 * Play Billing can replace this later. This build has no purchase flow and no trial lock.
 */
class NoOpLifetimeStore : LifetimeStore {
	private val _price = MutableStateFlow<String?>(null)
	override val price = _price.asStateFlow()
	private val _storeAvailable = MutableStateFlow(false)
	override val storeAvailable = _storeAvailable.asStateFlow()
	private val _status = MutableStateFlow<String?>(null)
	override val status = _status.asStateFlow()
	override val purchaseUiEnabled = false
	override val trialGateEnabled = false

	override fun start() = Unit
	override fun refresh() = Unit
	override suspend fun awaitStoreAvailability(): Boolean = false
	override fun purchase() = Unit
	override fun restore() = Unit
}
