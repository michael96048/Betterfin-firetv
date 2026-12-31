package org.jellyfin.androidtv.betterfin

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import org.jellyfin.androidtv.betterfin.search.SearchKeyboardModel
import java.io.File

class SearchKeyboardTests : FunSpec({
	test("typing, backspace, and clear edit the query") {
		val keyboard = SearchKeyboardModel()
		keyboard.type("m")
		keyboard.typeCharacter('a')
		keyboard.query shouldBe "ma"
		keyboard.backspace()
		keyboard.query shouldBe "m"
		keyboard.clear()
		keyboard.query shouldBe ""
		keyboard.backspace()
		keyboard.query shouldBe ""
	}

	test("selecting a suggestion fills the query with that title") {
		val keyboard = SearchKeyboardModel("ma")
		keyboard.selectSuggestion("Maple Street")
		keyboard.query shouldBe "Maple Street"
	}

	test("the on-screen keyboard is a to z then 0 to 9") {
		SearchKeyboardModel.keys.take(26) shouldBe ('a'..'z').map { it.toString() }
		SearchKeyboardModel.keys.drop(26) shouldBe ('0'..'9').map { it.toString() }
		SearchKeyboardModel.keys.size shouldBe 36
		SearchKeyboardModel.COLUMNS shouldBe 6
	}

	test("search has no voice entry point") {
		val roots = listOf(File("."), File("app"), File(".."))
		val fragment = roots.map { File(it, "src/main/java/org/jellyfin/androidtv/ui/search/SearchFragment.kt") }
			.first { it.isFile }
			.readText()
		val screen = roots.map { File(it, "src/main/java/org/jellyfin/androidtv/ui/search/composable/SearchScreen.kt") }
			.first { it.isFile }
			.readText()
		val searchable = roots.map { File(it, "src/main/res/xml/searchable.xml") }.first { it.isFile }.readText()
		val voiceInput = roots.map { File(it, "src/main/java/org/jellyfin/androidtv/ui/search/composable/SearchVoiceInput.kt") }

		fragment.contains("SearchVoiceInput") shouldBe false
		fragment.contains("SpeechRecognizer") shouldBe false
		fragment.contains("RECORD_AUDIO") shouldBe false
		screen.contains("SearchVoiceInput") shouldBe false
		screen.contains("BasicTextField") shouldBe false
		searchable.contains("voiceSearchMode") shouldBe false
		voiceInput.none { it.exists() } shouldBe true
	}

	test("search docks a compact keyboard and shows the short-query hint") {
		val roots = listOf(File("."), File("app"), File(".."))
		val screen = roots.map { File(it, "src/main/java/org/jellyfin/androidtv/ui/search/composable/SearchScreen.kt") }
			.first { it.isFile }
			.readText()

		screen.contains("maxWidth * 0.25f") shouldBe true
		screen.contains("private val KeySize = 26.dp") shouldBe true
		screen.contains("fontSize = 20.sp") shouldBe true
		screen.contains("Type at least two characters") shouldBe true
		screen.contains("LazyVerticalGrid") shouldBe true
		screen.contains("right = resultsFocusRequester") shouldBe true
		screen.contains("left = keyboardFocusRequester") shouldBe true
	}
})
