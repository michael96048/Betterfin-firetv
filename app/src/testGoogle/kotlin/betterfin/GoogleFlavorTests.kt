package org.jellyfin.androidtv.betterfin

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotContain
import org.jellyfin.androidtv.betterfin.trial.NoOpLifetimeStore
import java.io.File

class GoogleFlavorTests : FunSpec({
	fun read(path: String) = listOf(File(path), File("app/$path")).first { it.isFile }.readText()

	test("google store is a no-op with no purchase ui or trial gate") {
		val store = NoOpLifetimeStore()
		store.purchaseUiEnabled shouldBe false
		store.trialGateEnabled shouldBe false
		store.storeAvailable.value shouldBe false
	}

	test("google sources and manifest stay free of Amazon billing") {
		val manifest = read("src/google/AndroidManifest.xml")
		manifest.shouldContain("android.software.leanback")
		manifest.shouldContain("android:required=\"true\"")
		manifest.shouldNotContain("com.amazon")
		read("src/main/AndroidManifest.xml").shouldNotContain("com.amazon")
		read("src/google/java/org/jellyfin/androidtv/betterfin/trial/NoOpLifetimeStore.kt")
			.shouldNotContain("billing")
		File("src/google").walkTopDown().filter { it.isFile && it.extension in setOf("kt", "xml", "java") }.forEach { file ->
			file.readText().shouldNotContain("com.amazon")
			file.readText().shouldNotContain("billingclient")
		}
	}

	test("google banner is the 320x180 TV banner") {
		val banner = listOf(
			File("src/google/res/drawable-xhdpi/app_banner.png"),
			File("app/src/google/res/drawable-xhdpi/app_banner.png"),
		).first { it.isFile }
		val image = javax.imageio.ImageIO.read(banner)
		image.width shouldBe TV_BANNER_WIDTH
		image.height shouldBe TV_BANNER_HEIGHT
	}
}) {
	private companion object {
		const val TV_BANNER_WIDTH = 320
		const val TV_BANNER_HEIGHT = 180
	}
}
