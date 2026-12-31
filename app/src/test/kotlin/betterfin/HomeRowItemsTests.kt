package org.jellyfin.androidtv.betterfin

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotContain
import org.jellyfin.androidtv.betterfin.home.HomeRowItems
import java.io.File

class HomeRowItemsTests : FunSpec({
	test("removing a continue watching card leaves the neighbor index on the next card") {
		HomeRowItems.neighborIndex(removedIndex = 1, sizeAfterRemoval = 3) shouldBe 1
		HomeRowItems.neighborIndex(removedIndex = 2, sizeAfterRemoval = 2) shouldBe 1
		HomeRowItems.neighborIndex(removedIndex = 0, sizeAfterRemoval = 0) shouldBe -1
	}

	test("home menu passes the mutable row adapter instead of an array adapter") {
		val source = listOf(
			File("src/main/java/org/jellyfin/androidtv/ui/home/HomeRowsFragment.kt"),
			File("app/src/main/java/org/jellyfin/androidtv/ui/home/HomeRowsFragment.kt"),
		).first { it.isFile }.readText()
		source.shouldContain("currentRow?.adapter as? MutableObjectAdapter<*>")
		source.shouldNotContain("ArrayObjectAdapter")
		source.shouldContain("continueWatchingRow?.reload()")
	}

	test("continue watching and next up removal refresh the home rows") {
		fun read(path: String) = listOf(File(path), File("app/$path")).first { it.isFile }.readText()
		read("src/main/java/org/jellyfin/androidtv/betterfin/ui/HomeCardOptions.kt")
			.shouldContain("HomeRowItems.remove(adapter, rowItem)")
		read("src/main/java/org/jellyfin/androidtv/betterfin/ui/HomeCardOptions.kt")
			.shouldContain("CustomMessage.RefreshHomeRows")
		read("src/main/java/org/jellyfin/androidtv/util/KeyProcessor.java")
			.shouldContain("CustomMessage.RefreshHomeRows")
	}
})
