package org.jellyfin.androidtv.betterfin

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import org.jellyfin.androidtv.betterfin.home.HomeRowCatalog
import org.jellyfin.androidtv.betterfin.home.HomeRowPreference
import org.jellyfin.androidtv.betterfin.profile.ProfilePinHasher
import org.jellyfin.androidtv.betterfin.trial.DeviceHash
import org.jellyfin.androidtv.betterfin.trial.UnlockCode

class Beta5CoreTests : FunSpec({
	test("device hash is a stable sha256 and never returns the raw id") {
		val hash = DeviceHash.sha256("test-android-id")
		hash.length shouldBe 64
		hash.contains("test-android-id") shouldBe false
		DeviceHash.sha256("test-android-id") shouldBe hash
	}

	test("unlock codes are trimmed and uppercased") {
		UnlockCode.normalize(" bf-ab12-cd34 ") shouldBe "BF-AB12-CD34"
		UnlockCode.isWellFormed("bf-ab12-cd34") shouldBe true
		UnlockCode.isWellFormed("nope") shouldBe false
	}

	test("profile pins are hashed and verified locally") {
		ProfilePinHasher.isValidPin("1234") shouldBe true
		ProfilePinHasher.isValidPin("12") shouldBe false
		val hash = ProfilePinHasher.hash("user-1", "1234")
		ProfilePinHasher.matches("user-1", "1234", hash) shouldBe true
		ProfilePinHasher.matches("user-1", "0000", hash) shouldBe false
	}

	test("home rows can be reordered and hidden") {
		val rows = HomeRowCatalog.normalize(
			listOf(
				HomeRowPreference(HomeRowCatalog.NEXT_UP, true),
				HomeRowPreference(HomeRowCatalog.CONTINUE_WATCHING, false),
			)
		)
		val before = rows.indexOfFirst { it.id == HomeRowCatalog.NEXT_UP }
		val moved = HomeRowCatalog.move(rows, HomeRowCatalog.NEXT_UP, 1)
		moved.indexOfFirst { it.id == HomeRowCatalog.NEXT_UP } shouldBe before + 1
		HomeRowCatalog.decode(HomeRowCatalog.encode(moved)).first { it.id == HomeRowCatalog.CONTINUE_WATCHING }.visible shouldBe false
	}
})
