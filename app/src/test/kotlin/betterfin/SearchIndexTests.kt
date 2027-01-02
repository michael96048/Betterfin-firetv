package org.jellyfin.androidtv.betterfin

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import org.jellyfin.androidtv.betterfin.search.SearchIndexSetup
import org.jellyfin.androidtv.betterfin.search.SearchIndexSyncKind
import org.jellyfin.androidtv.betterfin.search.SearchDebounce
import org.jellyfin.androidtv.betterfin.search.SearchIndexEntry
import org.jellyfin.androidtv.betterfin.search.SearchIndexMerge
import org.jellyfin.androidtv.betterfin.search.SearchMatcher
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import java.util.UUID

class SearchIndexTests : FunSpec({
	fun entry(id: String, name: String, type: String = "Movie") = SearchIndexEntry(
		id = id,
		name = name,
		originalTitle = name,
		sortName = name,
		year = 2020,
		type = type,
		primaryImageTag = "tag",
	)

	test("a null session at startup does not clear the saved search index") {
		org.jellyfin.androidtv.betterfin.search.SearchIndexSession.shouldClearSavedIndex(
			transientNullSession = true,
			explicitSignOut = false,
			userOrServerChanged = false,
		) shouldBe false
		org.jellyfin.androidtv.betterfin.search.SearchIndexSession.shouldClearSavedIndex(
			transientNullSession = false,
			explicitSignOut = true,
			userOrServerChanged = false,
		) shouldBe true
		org.jellyfin.androidtv.betterfin.search.SearchIndexSession.switchedUser("server|user-a", "server|user-b") shouldBe true
		org.jellyfin.androidtv.betterfin.search.SearchIndexSession.switchedUser(null, "server|user-a") shouldBe false
	}

	test("library setup banner is only for a first build, rebuild, or large refresh") {
		SearchIndexSetup.kind(false, hasMeta = false, lastSyncEpochMs = 0L, entryCount = 0, lastRemovalCheckEpochMs = 0L, nowMs = 1_000L) shouldBe SearchIndexSyncKind.FIRST_BUILD
		SearchIndexSetup.kind(true, hasMeta = true, lastSyncEpochMs = 50L, entryCount = 12, lastRemovalCheckEpochMs = 50L, nowMs = 1_000L) shouldBe SearchIndexSyncKind.REBUILD
		SearchIndexSetup.kind(false, hasMeta = true, lastSyncEpochMs = 50L, entryCount = 12, lastRemovalCheckEpochMs = 50L, nowMs = 50L + SearchIndexSetup.REMOVAL_CHECK_INTERVAL_MS) shouldBe SearchIndexSyncKind.LARGE_REFRESH
		SearchIndexSetup.kind(false, hasMeta = true, lastSyncEpochMs = 50L, entryCount = 12, lastRemovalCheckEpochMs = 50L, nowMs = 1_000L) shouldBe SearchIndexSyncKind.NONE
	}

	test("search waits for two characters and a short pause") {
		SearchDebounce.shouldSearch("a") shouldBe false
		SearchDebounce.shouldSearch(" b ") shouldBe false
		SearchDebounce.shouldSearch("bo") shouldBe true
		SearchDebounce.PAUSE_MS shouldBe 300L
	}

	test("local index matching stays forgiving and movies or series only") {
		val entries = listOf(
			entry("11111111-1111-1111-1111-111111111111", "Bob's Burgers", "Series"),
			entry("22222222-2222-2222-2222-222222222222", "Star Trek"),
		)
		SearchIndexMerge.localMatches(entries, "bobs burgers").single().name shouldBe "Bob's Burgers"
		SearchMatcher.searchTitleMatches("startrek", "Star Trek") shouldBe true
		SearchIndexMerge.localMatches(entries, "playlist") shouldBe emptyList()
	}

	test("incremental sync merge applies updates and removals") {
		val current = listOf(
			entry("11111111-1111-1111-1111-111111111111", "Old Title"),
			entry("22222222-2222-2222-2222-222222222222", "Keep Me"),
		)
		val updated = SearchIndexMerge.applyChanges(
			current = current,
			upserts = listOf(entry("11111111-1111-1111-1111-111111111111", "New Title")),
			removedIds = listOf("22222222-2222-2222-2222-222222222222"),
		)
		updated.map { it.name } shouldBe listOf("New Title")

		val reconciled = SearchIndexMerge.dropMissing(
			current = updated,
			liveIds = setOf("11111111-1111-1111-1111-111111111111"),
		)
		reconciled.single().name shouldBe "New Title"
	}

	test("incremental sync timestamp stays on the real instant in a non-UTC zone") {
		val zone = java.time.ZoneId.of("-06:00")
		val instant = java.time.Instant.parse("2026-12-30T07:52:38.756Z")
		val local = org.jellyfin.androidtv.betterfin.search.SearchSyncClock.minDateLastSaved(instant.toEpochMilli(), zone)
		local.atZone(zone).toInstant() shouldBe instant
		val utcWallTime = java.time.LocalDateTime.ofInstant(instant, java.time.ZoneOffset.UTC)
		(utcWallTime.atZone(zone).toInstant() == instant) shouldBe false
	}

	test("local and server results merge without duplicate ids") {
		val localId = UUID.fromString("11111111-1111-1111-1111-111111111111")
		val serverId = UUID.fromString("22222222-2222-2222-2222-222222222222")
		val local = listOf(BaseItemDto(id = localId, name = "Local Movie", type = BaseItemKind.MOVIE))
		val server = listOf(
			BaseItemDto(id = localId, name = "Local Movie", type = BaseItemKind.MOVIE),
			BaseItemDto(id = serverId, name = "Fresh Movie", type = BaseItemKind.MOVIE),
		)
		val merged = SearchIndexMerge.mergeResults(local, server, "movie")
		merged.map { it.id }.toSet() shouldBe setOf(localId, serverId)
	}
})
