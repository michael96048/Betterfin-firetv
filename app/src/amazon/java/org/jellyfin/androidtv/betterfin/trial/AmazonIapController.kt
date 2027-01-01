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
import timber.log.Timber

/**
 * Amazon Appstore entitlement for the one-time Betterfin lifetime unlock.
 * Purchase starts only from [purchase]. Receipts are verified by the Betterfin API.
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
	private var registered = false

	override fun start() {
		if (registered) return
		registered = true
		runCatching {
			PurchasingService.registerListener(context.applicationContext, this)
			PurchasingService.getUserData()
			PurchasingService.getProductData(setOf(SKU))
			PurchasingService.getPurchaseUpdates(true)
		}.onFailure { error ->
			Timber.w(error, "Amazon IAP is unavailable")
			_storeAvailable.value = false
		}
	}

	override fun refresh() {
		if (!registered) start()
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
		if (!_storeAvailable.value) {
			_status.value = "The Amazon Appstore purchase is not available on this device."
			return
		}
		PurchasingService.purchase(SKU)
	}

	override fun restore() {
		_status.value = "Restoring purchases"
		refresh()
	}

	override fun onUserDataResponse(response: UserDataResponse) {
		if (response.requestStatus == UserDataResponse.RequestStatus.SUCCESSFUL) {
			amazonUserId = response.userData?.userId
		}
	}

	override fun onProductDataResponse(response: ProductDataResponse) {
		val product = response.productData?.get(SKU)
		val available = response.requestStatus == ProductDataResponse.RequestStatus.SUCCESSFUL && product != null
		_storeAvailable.value = available
		productChecked.value = true
		_price.value = product?.price
		if (!available) Timber.i("Amazon SKU %s is not available", SKU)
	}

	override fun onPurchaseResponse(response: PurchaseResponse) {
		when (response.requestStatus) {
			PurchaseResponse.RequestStatus.SUCCESSFUL -> handleReceipt(response.receipt?.receiptId, response.receipt?.sku, response.receipt?.isCanceled == true)
			PurchaseResponse.RequestStatus.ALREADY_PURCHASED -> {
				_status.value = "Already purchased"
				PurchasingService.getPurchaseUpdates(true)
			}
			PurchaseResponse.RequestStatus.INVALID_SKU -> {
				_storeAvailable.value = false
				_status.value = "The Amazon Appstore purchase is not available on this device."
			}
			PurchaseResponse.RequestStatus.FAILED -> _status.value = "Purchase was not completed"
			PurchaseResponse.RequestStatus.NOT_SUPPORTED -> {
				_storeAvailable.value = false
				_status.value = "The Amazon Appstore purchase is not available on this device."
			}
			else -> _status.value = "Purchase was not completed"
		}
	}

	override fun onPurchaseUpdatesResponse(response: PurchaseUpdatesResponse) {
		if (response.requestStatus != PurchaseUpdatesResponse.RequestStatus.SUCCESSFUL) return
		amazonUserId = response.userData?.userId ?: amazonUserId
		response.receipts.orEmpty().forEach { receipt ->
			handleReceipt(receipt.receiptId, receipt.sku, receipt.isCanceled)
		}
		if (response.hasMore()) PurchasingService.getPurchaseUpdates(false)
	}

	private fun handleReceipt(receiptId: String?, sku: String?, canceled: Boolean) {
		if (receiptId.isNullOrBlank() || sku != SKU) return
		if (canceled) {
			trialRepository.clearIapUnlock()
			PurchasingService.notifyFulfillment(receiptId, FulfillmentResult.UNAVAILABLE)
			return
		}
		scope.launch {
			val verified = api.verifyAmazonReceipt(
				receiptId = receiptId,
				amazonUserId = amazonUserId.orEmpty(),
				sku = SKU,
				deviceHash = trialRepository.deviceHash(),
			)
			if (verified) {
				trialRepository.markIapUnlocked()
				PurchasingService.notifyFulfillment(receiptId, FulfillmentResult.FULFILLED)
				_status.value = "Unlocked"
			} else {
				_status.value = "Purchase could not be verified"
			}
		}
	}

	companion object {
		const val SKU = "betterfin_lifetime"
	}
}
