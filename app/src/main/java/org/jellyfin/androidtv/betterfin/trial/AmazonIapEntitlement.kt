package org.jellyfin.androidtv.betterfin.trial

/**
 * Local cache of a verified Amazon entitlement. The Appstore receipt is the source of truth.
 */
object AmazonIapEntitlement {
	fun isPurchased(trialRepository: TrialRepository): Boolean = trialRepository.isIapUnlocked()
}
