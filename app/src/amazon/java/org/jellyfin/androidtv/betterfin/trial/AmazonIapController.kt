package org.jellyfin.androidtv.betterfin.trial

import android.content.Context
import com.amazon.device.iap.PurchasingListener
import com.amazon.device.iap.PurchasingService
import com.amazon.device.iap.model.FulfillmentResult
import com.amazon.device.iap.model.ProductDataResponse
import com.amazon.device.iap.model.PurchaseResponse
import com.amazon.device.iap.model.PurchaseUpdatesResponse
import com.amazon.device.iap.model.UserDataResponse
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.jellyfin.androidtv.betterfin.api.BetterfinApiClient
import org.jellyfin.androidtv.betterfin.api.ReceiptCheck
import timber.log.Timber

/**
 * Amazon Appstore entitlement for the one-time Betterfin lifetime unlock.
 * The price comes from getProductData. Receipts are checked by the Betterfin API when that check is available.
 */
class AmazonIapController(
	private val context: Context,
	private val api: BetterfinApiClient,
	private val trialRepository: TrialRepository,
) : PurchasingListener, LifetimeStore {
	private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
	private val _price = MutableStateFlow<String?>(null)
	override val price = _price.asStateFlow()
	private val _storeAvailable = MutableStateFlow(false)
	override val storeAvailable = _storeAvailable.asStateFlow()
	private val productChecked = MutableStateFlow(false)
	private val _status = MutableStateFlow<String?>(null)
	override val status = _status.asStateFlow()
	override val purchaseUiEnabled = true
	override val trialGateEnabled = true

	private var amazonUserId: String? = null
	private var marketplace: String? = null
	private var registered = false
	private var restorePending = false
	private var sawEntitlement = false
	private var fakeCatalog = false

	override fun start() {
		if (registered) return
		registered = true
		if (applyDebugHooks()) return
		runCatching {
			PurchasingService.registerListener(context.applicationContext, this)
			PurchasingService.getUserData()
			PurchasingService.getProductData(setOf(SKU))
			PurchasingService.getPurchaseUpdates(true)
		}.onFailure { error ->
			Timber.w(error, "Amazon IAP is unavailable")
			_storeAvailable.value = false
			productChecked.value = true
		}
	}

	override fun refresh() {
		if (applyDebugHooks()) return
		if (!registered) start()
		if (fakeCatalog) return
		runCatching {
			PurchasingService.getUserData()
			PurchasingService.getProductData(setOf(SKU))
			PurchasingService.getPurchaseUpdates(true)
		}.onFailure { error ->
			Timber.w(error, "Amazon IAP refresh failed")
			_storeAvailable.value = false
		}
	}

	override suspend fun awaitStoreAvailability(): Boolean {
		refresh()
		withTimeoutOrNull(4_000) { productChecked.first { it } }
		return _storeAvailable.value
	}

	override fun purchase() {
		if (fakeCatalog) {
			grantDebugPurchase()
			return
		}
		if (!_storeAvailable.value) {
			_status.value = CATALOG_UNAVAILABLE
			return
		}
		PurchasingService.purchase(SKU)
	}

	override fun restore() {
		if (fakeCatalog) {
			_status.value = if (trialRepository.isIapUnlocked()) RESTORE_OK else RESTORE_NONE
			return
		}
		if (!_storeAvailable.value && productChecked.value) {
			_status.value = CATALOG_UNAVAILABLE
			return
		}
		restorePending = true
		sawEntitlement = false
		_status.value = "Restoring purchases"
		refresh()
	}

	override fun onUserDataResponse(response: UserDataResponse) {
		if (response.requestStatus == UserDataResponse.RequestStatus.SUCCESSFUL) {
			amazonUserId = response.userData?.userId
			marketplace = response.userData?.marketplace
			Timber.i("Amazon user data marketplace %s", marketplace ?: "unknown")
		}
	}

	override fun onProductDataResponse(response: ProductDataResponse) {
		val product = response.productData?.get(SKU)
		val available = response.requestStatus == ProductDataResponse.RequestStatus.SUCCESSFUL && product != null
		_storeAvailable.value = available
		productChecked.value = true
		_price.value = product?.price
		if (!available) {
			Timber.i("Amazon SKU %s is not available", SKU)
			if (restorePending) {
				restorePending = false
				_status.value = CATALOG_UNAVAILABLE
			}
		}
	}

	override fun onPurchaseResponse(response: PurchaseResponse) {
		when (response.requestStatus) {
			PurchaseResponse.RequestStatus.SUCCESSFUL -> handleReceipt(
				response.receipt?.receiptId,
				response.receipt?.sku,
				response.receipt?.isCanceled == true,
				fromRestore = false,
			)
			PurchaseResponse.RequestStatus.ALREADY_PURCHASED -> {
				restorePending = true
				PurchasingService.getPurchaseUpdates(true)
			}
			PurchaseResponse.RequestStatus.INVALID_SKU,
			PurchaseResponse.RequestStatus.NOT_SUPPORTED,
			-> {
				_storeAvailable.value = false
				_status.value = CATALOG_UNAVAILABLE
			}
			PurchaseResponse.RequestStatus.FAILED -> _status.value = "Purchase was not completed"
			else -> _status.value = "Purchase was not completed"
		}
	}

	override fun onPurchaseUpdatesResponse(response: PurchaseUpdatesResponse) {
		if (response.requestStatus != PurchaseUpdatesResponse.RequestStatus.SUCCESSFUL) {
			if (restorePending) {
				restorePending = false
				_status.value = CATALOG_UNAVAILABLE
			}
			return
		}
		amazonUserId = response.userData?.userId ?: amazonUserId
		marketplace = response.userData?.marketplace ?: marketplace
		response.receipts.orEmpty().forEach { receipt ->
			handleReceipt(receipt.receiptId, receipt.sku, receipt.isCanceled, fromRestore = restorePending)
		}
		if (response.hasMore()) {
			PurchasingService.getPurchaseUpdates(false)
			return
		}
		if (restorePending) {
			restorePending = false
			_status.value = if (sawEntitlement || trialRepository.isIapUnlocked()) RESTORE_OK else RESTORE_NONE
		} else if (!sawEntitlement && trialRepository.isIapUnlocked()) {
			trialRepository.clearIapUnlock()
		}
	}

	private fun handleReceipt(receiptId: String?, sku: String?, canceled: Boolean, fromRestore: Boolean) {
		if (receiptId.isNullOrBlank() || sku != SKU) return
		if (canceled) {
			trialRepository.clearIapUnlock()
			PurchasingService.notifyFulfillment(receiptId, FulfillmentResult.UNAVAILABLE)
			_status.value = RESTORE_NONE
			return
		}
		sawEntitlement = true
		scope.launch {
			val check = api.verifyAmazonReceipt(
				receiptId = receiptId,
				amazonUserId = amazonUserId.orEmpty(),
				sku = SKU,
				deviceHash = trialRepository.deviceHash(),
			)
			if (check == ReceiptCheck.Rejected) {
				_status.value = "Purchase could not be verified"
				return@launch
			}
			// Verified, or the server check is unavailable: keep the Amazon entitlement.
			trialRepository.markIapUnlocked()
			PurchasingService.notifyFulfillment(receiptId, FulfillmentResult.FULFILLED)
			_status.value = if (fromRestore) RESTORE_OK else UNLOCKED
		}
	}

	private fun applyDebugHooks(): Boolean {
		if (!org.jellyfin.androidtv.BuildConfig.DEBUG) return false
		val prefs = context.getSharedPreferences(DEBUG_PREFS, Context.MODE_PRIVATE)
		fakeCatalog = prefs.getBoolean(KEY_FAKE_CATALOG, false)
		if (!fakeCatalog) return false
		_storeAvailable.value = true
		productChecked.value = true
		_price.value = prefs.getString(KEY_FAKE_PRICE, "$2.99")
		return true
	}

	private fun grantDebugPurchase() {
		trialRepository.markIapUnlocked()
		_status.value = UNLOCKED
	}

	companion object {
		const val SKU = "betterfin_lifetime"
		const val CATALOG_UNAVAILABLE = "Purchases are not available right now. Try again later."
		const val RESTORE_OK = "Purchase restored - Betterfin is unlocked"
		const val RESTORE_NONE = "No purchase found on this Amazon account"
		const val UNLOCKED = "Betterfin is unlocked"
		const val DEBUG_PREFS = "betterfin_debug_iap"
		const val KEY_FAKE_CATALOG = "fake_catalog"
		const val KEY_FAKE_PRICE = "fake_price"
	}
}
