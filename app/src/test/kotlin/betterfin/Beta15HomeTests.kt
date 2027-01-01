package org.jellyfin.androidtv.betterfin

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import org.jellyfin.androidtv.betterfin.bandwidth.LowBandwidthStore
import org.jellyfin.androidtv.betterfin.errors.ErrorReportSanitizer
import org.jellyfin.androidtv.betterfin.home.HomeSnapshotHydration
import org.jellyfin.androidtv.betterfin.home.UnifiedContinueWatching
import org.jellyfin.androidtv.betterfin.profile.UserInitials
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.UserItemDataDto
import java.time.LocalDateTime
import java.util.UUID

class Beta15HomeTests : FunSpec({
	fun item(
		id: String,
		type: BaseItemKind,
		seriesId: String? = null,
		playedAt: LocalDateTime? = null,
	) = BaseItemDto(
		id = UUID.fromString(id),
		type = type,
		name = id,
		seriesId = seriesId?.let(UUID::fromString),
		userData = UserItemDataDto(
			playbackPositionTicks = 0,
			playCount = 0,
			isFavorite = false,
			played = false,
			lastPlayedDate = playedAt,
			key = id,
			itemId = UUID.fromString(id),
		),
	)

	test("unified continue watching dedupes a series and sorts by last played") {
		val series = "aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa"
		val resume = item("11111111-1111-1111-1111-111111111111", BaseItemKind.EPISODE, series, LocalDateTime.of(2026, 1, 2, 0, 0))
		val nextUpSame = item("22222222-2222-2222-2222-222222222222", BaseItemKind.EPISODE, series, LocalDateTime.of(2026, 1, 3, 0, 0))
		val nextUpOther = item("33333333-3333-3333-3333-333333333333", BaseItemKind.EPISODE, "bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb", LocalDateTime.of(2026, 1, 4, 0, 0))
		val movie = item("44444444-4444-4444-4444-444444444444", BaseItemKind.MOVIE, playedAt = LocalDateTime.of(2026, 1, 1, 0, 0))

		val merged = UnifiedContinueWatching.merge(listOf(resume, movie), listOf(nextUpSame, nextUpOther))
		merged.map { it.id.toString() } shouldBe listOf(
			nextUpOther.id.toString(),
			resume.id.toString(),
			movie.id.toString(),
		)
	}

	test("snapshot hydration uses companion titles and survives malformed json") {
		val continueId = "11111111-1111-1111-1111-111111111111"
		val hydrated = HomeSnapshotHydration.safeApply(
			continueJson = """[{"id":"$continueId","type":"Movie","name":"Cached Movie","played":false}]""",
			recommendedJson = "{not-json",
		)
		hydrated.continueWatchingTitle shouldBe HomeSnapshotHydration.CONTINUE_WATCHING_TITLE
		hydrated.recommendedTitle shouldBe HomeSnapshotHydration.RECOMMENDED_TITLE
		hydrated.continueWatching.single().name shouldBe "Cached Movie"
		hydrated.recommended shouldBe emptyList()
	}

	test("user initials use two letters or a question mark") {
		UserInitials.from("Alex Rivera") shouldBe "AR"
		UserInitials.from("betterfin") shouldBe "BE"
		UserInitials.from("BetterfinTest") shouldBe "BT"
		UserInitials.from("  ") shouldBe "?"
		UserInitials.from(null) shouldBe "?"
	}

	test("error reports redact urls ips and tokens") {
		val sanitized = ErrorReportSanitizer.sanitize("failed https://media.example.invalid/Items token=abc 10.0.0.8")
		sanitized.contains("https://") shouldBe false
		sanitized.contains("10.0.0.8") shouldBe false
	}

	test("automatic error reports default on during beta") {
		org.jellyfin.androidtv.preference.UserPreferences.AUTO_SEND_ERROR_REPORTS_DEFAULT shouldBe true
	}

	test("text fields release d-pad focus at the field edge") {
		org.jellyfin.androidtv.ui.search.composable.TextInputFocus.shouldLeaveField(true, true, 0, 1) shouldBe true
		org.jellyfin.androidtv.ui.search.composable.TextInputFocus.shouldLeaveField(false, false, 0, 3) shouldBe true
		org.jellyfin.androidtv.ui.search.composable.TextInputFocus.shouldLeaveField(false, true, 2, 3) shouldBe true
		org.jellyfin.androidtv.ui.search.composable.TextInputFocus.shouldLeaveField(false, true, 1, 3) shouldBe false
		org.jellyfin.androidtv.ui.search.composable.TextInputFocus.shouldLeaveField(false, false, 1, 3) shouldBe false
	}

	test("low bandwidth mode caps bitrate only when enabled") {
		LowBandwidthStore.active = false
		LowBandwidthStore.applyBitrate(8_000_000) shouldBe 8_000_000
		LowBandwidthStore.active = true
		LowBandwidthStore.applyBitrate(8_000_000) shouldBe LowBandwidthStore.DEFAULT_MAX_BITRATE_BPS
		LowBandwidthStore.active = false
	}
})
