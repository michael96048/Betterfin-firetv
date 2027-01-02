package org.jellyfin.androidtv.betterfin.api

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jellyfin.androidtv.betterfin.BetterfinConstants
import org.json.JSONObject
import timber.log.Timber
import java.net.HttpURLConnection
import java.net.URL

data class TrialStatus(
	val status: String,
	val daysRemaining: Int? = null,
	val unlocked: Boolean = false,
	val startedAtMs: Long? = null,
)

enum class ReceiptCheck {
	Verified,
	Rejected,
	Unavailable,
}

data class RedeemResult(
	val ok: Boolean,
	val status: String? = null,
	val message: String? = null,
)

class BetterfinApiClient(
	private val baseUrl: String = BetterfinConstants.BETTERFIN_API_BASE_URL,
	private val platform: String = BetterfinConstants.PLATFORM,
) {
	suspend fun trialStatus(deviceHash: String, appVersion: String): TrialStatus? = withContext(Dispatchers.IO) {
		val body = JSONObject()
			.put("deviceHash", deviceHash)
			.put("platform", platform)
			.put("appVersion", appVersion)
		val response = post("/v1/trial/status", body) ?: return@withContext null
		TrialStatus(
			status = response.optString("status"),
			daysRemaining = if (response.has("daysRemaining")) response.optInt("daysRemaining") else null,
			unlocked = response.optBoolean("unlocked") || response.optString("status") == "unlocked",
			startedAtMs = trialStartMs(response),
		)
	}

	suspend fun redeem(deviceHash: String, code: String): RedeemResult = withContext(Dispatchers.IO) {
		val body = JSONObject()
			.put("deviceHash", deviceHash)
			.put("code", code)
			.put("platform", platform)
		val response = post("/v1/codes/redeem", body)
			?: return@withContext RedeemResult(ok = false, message = "Unable to reach the unlock service.")
		RedeemResult(
			ok = response.optBoolean("ok"),
			status = response.optString("status").ifBlank { null },
			message = response.optString("message").ifBlank { null },
		)
	}

	suspend fun submitFeedback(payload: JSONObject): Boolean = withContext(Dispatchers.IO) {
		post("/v1/feedback", payload) != null
	}

	suspend fun verifyAmazonReceipt(
		receiptId: String,
		amazonUserId: String,
		sku: String,
		deviceHash: String,
	): ReceiptCheck = withContext(Dispatchers.IO) {
		val body = JSONObject()
			.put("receiptId", receiptId)
			.put("amazonUserId", amazonUserId)
			.put("sku", sku)
			.put("deviceHash", deviceHash)
			.put("platform", platform)
		val response = post("/v1/amazon/verify", body) ?: return@withContext ReceiptCheck.Unavailable
		if (response.optString("status") == "unavailable" || response.optBoolean("fallback")) {
			return@withContext ReceiptCheck.Unavailable
		}
		val unlocked = response.optBoolean("ok") &&
			(response.optBoolean("unlocked") || response.optString("status") == "unlocked")
		if (unlocked) ReceiptCheck.Verified else ReceiptCheck.Rejected
	}

	private fun trialStartMs(response: JSONObject): Long? {
		val raw = sequenceOf("startedAt", "trialStartedAt", "trialStart")
			.map { response.optString(it) }
			.firstOrNull { it.isNotBlank() }
			?: return null
		raw.toLongOrNull()?.let { value ->
			return if (value < 10_000_000_000L) value * 1000L else value
		}
		return runCatching { java.time.Instant.parse(raw).toEpochMilli() }.getOrNull()
	}

	private fun post(path: String, body: JSONObject): JSONObject? {
		return try {
			val connection = (URL(baseUrl.trimEnd('/') + path).openConnection() as HttpURLConnection).apply {
				requestMethod = "POST"
				connectTimeout = 10_000
				readTimeout = 10_000
				doOutput = true
				setRequestProperty("Content-Type", "application/json")
				setRequestProperty("Accept", "application/json")
			}
			connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
			val code = connection.responseCode
			val stream = if (code in 200..299) connection.inputStream else connection.errorStream
			val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
			connection.disconnect()
			if (code !in 200..299) {
				Timber.w("Betterfin API $path failed with HTTP $code")
				return null
			}
			if (text.isBlank()) JSONObject() else JSONObject(text)
		} catch (error: Exception) {
			Timber.w(error, "Betterfin API $path failed")
			null
		}
	}
}
