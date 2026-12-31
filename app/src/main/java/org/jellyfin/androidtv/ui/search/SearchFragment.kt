package org.jellyfin.androidtv.ui.search

import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.fragment.app.Fragment
import androidx.fragment.compose.content
import org.jellyfin.androidtv.betterfin.search.SearchKeyboardModel
import org.jellyfin.androidtv.data.service.BackgroundService
import org.jellyfin.androidtv.ui.ScreensaverLock
import org.jellyfin.androidtv.ui.itemhandling.BaseItemDtoBaseRowItem
import org.jellyfin.androidtv.ui.itemhandling.ItemLauncher
import org.jellyfin.androidtv.ui.presentation.MutableObjectAdapter
import org.jellyfin.androidtv.ui.search.composable.SearchScreen
import org.jellyfin.androidtv.ui.shared.toolbar.MainToolbar
import org.jellyfin.androidtv.ui.shared.toolbar.MainToolbarActiveButton
import org.jellyfin.androidtv.util.apiclient.getUrl
import org.jellyfin.androidtv.util.apiclient.itemImages
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.ImageType
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject

class SearchFragment : Fragment() {
	companion object {
		const val EXTRA_QUERY = "query"
	}

	override fun onCreateView(
		inflater: LayoutInflater,
		container: ViewGroup?,
		savedInstanceState: Bundle?,
	) = content {
		val viewModel = koinViewModel<SearchViewModel>()
		val api = koinInject<ApiClient>()
		val itemLauncher = koinInject<ItemLauncher>()
		val backgroundService = koinInject<BackgroundService>()
		val keyboard = rememberSaveable(saver = SearchKeyboardSaver) {
			SearchKeyboardModel(arguments?.getString(EXTRA_QUERY).orEmpty())
		}
		var query by rememberSaveable { mutableStateOf(keyboard.query) }
		var suggestions by remember { mutableStateOf(emptyList<String>()) }
		var resultsFocused by remember { mutableStateOf(false) }
		val keyboardFocusRequester = remember { FocusRequester() }
		val resultsFocusRequester = remember { FocusRequester() }
		val results by viewModel.searchResultsFlow.collectAsState()

		fun publishQuery(immediate: Boolean) {
			query = keyboard.query
			suggestions = viewModel.suggestions(query)
			if (immediate) viewModel.searchImmediately(query) else viewModel.searchDebounced(query)
		}

		LaunchedEffect(Unit) {
			suggestions = viewModel.suggestions(query)
			if (query.isNotBlank()) viewModel.searchImmediately(query)
		}

		BackHandler(resultsFocused) {
			resultsFocused = false
			keyboardFocusRequester.requestFocus()
		}

		ScreensaverLock(enabled = true)

		Column(Modifier.fillMaxSize()) {
			MainToolbar(MainToolbarActiveButton.Search)
			SearchScreen(
				query = query,
				suggestions = suggestions,
				movies = results.posters(api, BaseItemKind.MOVIE),
				series = results.posters(api, BaseItemKind.SERIES),
				onCharacter = { character ->
					keyboard.typeCharacter(character)
					publishQuery(immediate = false)
				},
				onBackspace = {
					keyboard.backspace()
					publishQuery(immediate = false)
				},
				onClear = {
					keyboard.clear()
					publishQuery(immediate = false)
				},
				onSuggestion = { title ->
					keyboard.selectSuggestion(title)
					publishQuery(immediate = true)
				},
				onPosterClick = { poster ->
					val item = results.items().firstOrNull { it.id.toString() == poster.id } ?: return@SearchScreen
					itemLauncher.launch(BaseItemDtoBaseRowItem(item), MutableObjectAdapter(), requireContext())
				},
				onPosterFocused = { poster ->
					val item = poster?.let { focused -> results.items().firstOrNull { it.id.toString() == focused.id } }
					if (item != null) backgroundService.setBackground(item) else backgroundService.clearBackgrounds()
				},
				keyboardFocusRequester = keyboardFocusRequester,
				resultsFocusRequester = resultsFocusRequester,
				onResultsFocusChanged = { resultsFocused = it },
				modifier = Modifier.weight(1f),
			)
		}
	}
}

private fun Collection<SearchResultGroup>.items(): List<BaseItemDto> = flatMap { it.items }

private fun Collection<SearchResultGroup>.posters(api: ApiClient, kind: BaseItemKind): List<SearchPoster> =
	flatMap { group -> group.items }
		.filter { it.type == kind }
		.map { item ->
			SearchPoster(
				id = item.id.toString(),
				title = item.name.orEmpty(),
				imageUrl = item.itemImages[ImageType.PRIMARY]?.getUrl(api, maxHeight = 420),
			)
		}

private val SearchKeyboardSaver = androidx.compose.runtime.saveable.Saver<SearchKeyboardModel, String>(
	save = { it.query },
	restore = { SearchKeyboardModel(it) },
)
