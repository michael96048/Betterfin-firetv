package org.jellyfin.androidtv.betterfin

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import org.jellyfin.androidtv.betterfin.trial.AmazonIapController
import java.io.File

class AmazonFlavorTests : FunSpec({
	fun read(path: String) = listOf(File(path), File("app/$path")).first { it.isFile }.readText()

	test("amazon flavor keeps the Appstore sku and receiver") {
		AmazonIapController.SKU shouldBe "betterfin_lifetime"
		read("src/amazon/AndroidManifest.xml").shouldContain("com.amazon.device.iap.ResponseReceiver")
		read("src/amazon/java/org/jellyfin/androidtv/betterfin/trial/AmazonIapController.kt")
			.shouldContain("PurchasingService.purchase(SKU)")
	}
})
