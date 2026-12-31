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
	}

	test("details artwork has no colored placeholder block") {
		val layout = listOf(
			File("src/main/res/layout/view_row_details.xml"),
			File("app/src/main/res/layout/view_row_details.xml"),
		).first { it.isFile }.readText()
		layout.shouldContain("android:id=\"@+id/mainImage\"")
		layout.shouldContain("android:scaleType=\"fitCenter\"")
		layout.shouldContain("android:visibility=\"gone\"")
		layout.shouldNotContain("shape_card")
		layout.shouldNotContain("android:background")
		layout.shouldContain("layout_constraintGuide_percent=\"0.05\"")
		layout.shouldContain("layout_constraintGuide_percent=\"0.95\"")
		layout.shouldContain("android:ellipsize=\"end\"")
		layout.shouldContain("android:maxLines=\"6\"")
	}
})
