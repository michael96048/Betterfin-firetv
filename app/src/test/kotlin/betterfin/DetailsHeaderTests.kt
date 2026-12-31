package org.jellyfin.androidtv.betterfin

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotContain
import java.io.File

class DetailsHeaderTests : FunSpec({
	test("a missing or failed details image stays hidden") {
		DetailsHeaderImage.visibleAfterLoad(null, loaded = true) shouldBe false
		DetailsHeaderImage.visibleAfterLoad("", loaded = true) shouldBe false
		DetailsHeaderImage.visibleAfterLoad("https://example.invalid/logo.png", loaded = false) shouldBe false
		DetailsHeaderImage.visibleAfterLoad("https://example.invalid/logo.png", loaded = true) shouldBe true
		DetailsHeaderImage.showTitle("https://example.invalid/logo.png", loaded = false) shouldBe true
		DetailsHeaderImage.showTitle("https://example.invalid/logo.png", loaded = true) shouldBe false
	}

	test("a logo tag with a logo blurhash draws no placeholder") {
		val source = LogoRequest.resolve(
			itemId = "series-1",
			logoTag = "logo-tag",
			logoBlurHash = "LEHV6nWB2yk8pyo0adR*.7kCMdnj",
			parentLogoItemId = null,
			parentLogoTag = null,
			parentLogoBlurHash = null,
		)
		source?.itemId shouldBe "series-1"
		source?.tag shouldBe "logo-tag"
		source?.blurHash shouldBe "LEHV6nWB2yk8pyo0adR*.7kCMdnj"
		LogoRequest.displayBlurHash(source) shouldBe null

		val load = DetailsHeaderImage.logoLoad(
			url = "https://example.invalid/Items/series-1/Images/Logo?tag=logo-tag",
			blurHash = source?.blurHash,
		)
		load.blurHash shouldBe null
		load.placeholder shouldBe null
		load.drawPlaceholder shouldBe false
	}

	test("an episode logo request uses the parent series logo") {
		val source = LogoRequest.resolve(
			itemId = "episode-1",
			logoTag = null,
			logoBlurHash = null,
			parentLogoItemId = "series-1",
			parentLogoTag = "series-logo",
			parentLogoBlurHash = "LEHV6nWB2yk8pyo0adR*.7kCMdnj",
		)
		source?.itemId shouldBe "series-1"
		source?.tag shouldBe "series-logo"
		LogoRequest.displayBlurHash(source) shouldBe null
		DetailsHeaderImage.logoLoad("https://example.invalid/logo.png", source?.blurHash).drawPlaceholder shouldBe false
	}

	test("details artwork has no colored placeholder block") {
		val layout = listOf(
			File("src/main/res/layout/view_row_details.xml"),
			File("app/src/main/res/layout/view_row_details.xml"),
		).first { it.isFile }.readText()
		layout.shouldContain("android:id=\"@+id/headerLogo\"")
		layout.shouldContain("android:scaleType=\"fitStart\"")
		layout.shouldContain("android:id=\"@+id/guide_safe_top\"")
		layout.shouldContain("layout_constraintTop_toTopOf=\"@id/guide_safe_top\"")
		layout.shouldContain("layout_constraintTop_toBottomOf=\"@id/details_header_bottom\"")
		layout.shouldContain("android:id=\"@+id/mainImage\"")
		layout.shouldContain("android:visibility=\"gone\"")
		layout.shouldNotContain("shape_card")
		layout.shouldNotContain("android:background")
		layout.shouldContain("layout_constraintGuide_percent=\"0.05\"")
		layout.shouldContain("layout_constraintGuide_percent=\"0.95\"")
		layout.shouldContain("android:ellipsize=\"end\"")
		layout.shouldContain("android:maxLines=\"6\"")

		val presenter = listOf(
			File("src/main/java/org/jellyfin/androidtv/ui/presentation/MyDetailsOverviewRowPresenter.kt"),
			File("app/src/main/java/org/jellyfin/androidtv/ui/presentation/MyDetailsOverviewRowPresenter.kt"),
		).first { it.isFile }.readText()
		presenter.shouldContain("DetailsHeaderImage.logoLoad")
		presenter.shouldContain("headerLogo.load(logoLoad.url, logoLoad.blurHash, null")
		presenter.shouldNotContain("logoBlurHash,")
	}
})
