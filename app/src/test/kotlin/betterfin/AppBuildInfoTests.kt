package org.jellyfin.androidtv.betterfin

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import java.time.ZoneId

class AppBuildInfoTests : FunSpec({
	test("version label shows local build time with the zone abbreviation") {
		AppBuildInfo.versionLabel(
			versionName = "0.1.0-beta.17",
			versionCode = 10024,
			buildTimeUtc = "2026-12-30T04:05:00Z",
			zoneId = ZoneId.of("America/Chicago"),
		) shouldBe "v0.1.0-beta.17 (10024) - Built Dec 29, 2026 10:05 PM CST"
	}

	test("version label omits the build time when the stamp is missing") {
		AppBuildInfo.versionLabel(
			versionName = "0.1.0-beta.17",
			versionCode = 10024,
			buildTimeUtc = "",
			zoneId = ZoneId.of("America/Chicago"),
		) shouldBe "v0.1.0-beta.17 (10024)"
	}
})
