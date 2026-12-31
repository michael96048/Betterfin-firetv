package org.jellyfin.androidtv.ui.search.composable

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.utf16CodePoint
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import org.jellyfin.androidtv.betterfin.search.SearchKeyboardModel
import org.jellyfin.androidtv.ui.base.JellyfinTheme
import org.jellyfin.androidtv.ui.base.Text
import org.jellyfin.androidtv.ui.search.SearchPoster

@Composable
fun SearchScreen(
	query: String,
	suggestions: List<String>,
	movies: List<SearchPoster>,
	series: List<SearchPoster>,
	onCharacter: (Char) -> Unit,
	onBackspace: () -> Unit,
	onClear: () -> Unit,
	onSuggestion: (String) -> Unit,
	onPosterClick: (SearchPoster) -> Unit,
	onPosterFocused: (SearchPoster?) -> Unit,
	modifier: Modifier = Modifier,
	keyboardFocusRequester: FocusRequester = remember { FocusRequester() },
	resultsFocusRequester: FocusRequester = remember { FocusRequester() },
	onResultsFocusChanged: (Boolean) -> Unit = {},
	previewFocus: String? = null,
) {
	val keyboardController = LocalSoftwareKeyboardController.current
	val focusManager = LocalFocusManager.current
	LaunchedEffect(previewFocus) {
		keyboardController?.hide()
		if (previewFocus == null || previewFocus.startsWith("key:")) {
			keyboardFocusRequester.requestFocus()
		} else {
			focusManager.clearFocus()
		}
	}

	BoxWithConstraints(
		modifier = modifier
			.fillMaxSize()
			.background(JellyfinTheme.colorScheme.background)
			.onPreviewKeyEvent { event ->
				if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
				when (event.key) {
					Key.Backspace, Key.Delete -> {
						onBackspace()
						true
					}
					Key.Spacebar -> {
						onCharacter(' ')
						true
					}
					else -> {
						val codePoint = event.utf16CodePoint
						if (codePoint == 0) return@onPreviewKeyEvent false
						val character = codePoint.toChar()
						if (!character.isLetterOrDigit() && character != ' ') return@onPreviewKeyEvent false
						onCharacter(character)
						true
					}
				}
			},
	) {
		val compact = maxHeight < 500.dp
		val keySize = ((maxHeight - 36.dp) / 9).coerceIn(26.dp, 40.dp)
		val posterWidth = ((maxHeight - 156.dp) / 3.5f).coerceIn(72.dp, 120.dp)
		val leftWidth = keySize * SearchKeyboardModel.COLUMNS + 28.dp
		Row(
			modifier = Modifier
				.fillMaxSize()
				.padding(horizontal = if (compact) 28.dp else 40.dp, vertical = if (compact) 8.dp else 12.dp),
			horizontalArrangement = Arrangement.spacedBy(if (compact) 18.dp else 28.dp),
		) {
			Column(
				modifier = Modifier
					.width(leftWidth)
					.fillMaxHeight(),
			) {
				SearchKeyboard(
					keySize = keySize,
					focusRequester = keyboardFocusRequester,
					previewFocus = previewFocus,
					onCharacter = onCharacter,
					onBackspace = onBackspace,
					onClear = onClear,
				)
				Spacer(Modifier.height(if (compact) 8.dp else 12.dp))
				SuggestionList(
					suggestions = suggestions,
					previewFocus = previewFocus,
					onSuggestion = onSuggestion,
					modifier = Modifier.weight(1f),
				)
			}
			SearchResultsPane(
				query = query,
				movies = movies,
				series = series,
				compact = compact,
				posterWidth = posterWidth,
				resultsFocusRequester = resultsFocusRequester,
				previewFocus = previewFocus,
				onPosterClick = onPosterClick,
				onPosterFocused = onPosterFocused,
				onResultsFocusChanged = onResultsFocusChanged,
				modifier = Modifier.weight(1f),
			)
		}
	}
}

@Composable
private fun SearchKeyboard(
	keySize: Dp,
	focusRequester: FocusRequester,
	previewFocus: String?,
	onCharacter: (Char) -> Unit,
	onBackspace: () -> Unit,
	onClear: () -> Unit,
) {
	val rows = SearchKeyboardModel.keys.chunked(SearchKeyboardModel.COLUMNS)
	Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
		rows.forEachIndexed { rowIndex, row ->
			Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
				row.forEachIndexed { columnIndex, label ->
					val first = rowIndex == 0 && columnIndex == 0
					KeyboardKey(
						label = label,
						focusedPreview = previewFocus == "key:$label",
						modifier = Modifier
							.size(keySize)
							.then(if (first) Modifier.focusRequester(focusRequester) else Modifier),
						onClick = { onCharacter(label.first()) },
					)
				}
			}
		}
		Row(
			modifier = Modifier.fillMaxWidth(),
			horizontalArrangement = Arrangement.spacedBy(6.dp),
		) {
			KeyboardKey(
				label = "Space",
				focusedPreview = previewFocus == "key:space",
				modifier = Modifier
					.weight(1.4f)
					.height(keySize),
				onClick = { onCharacter(' ') },
			)
			KeyboardKey(
				label = "Delete",
				focusedPreview = previewFocus == "key:delete",
				modifier = Modifier
					.weight(1.2f)
					.height(keySize),
				onClick = onBackspace,
			)
			KeyboardKey(
				label = "Clear",
				focusedPreview = previewFocus == "key:clear",
				modifier = Modifier
					.weight(1f)
					.height(keySize),
				onClick = onClear,
			)
		}
	}
}

@Composable
private fun KeyboardKey(
	label: String,
	focusedPreview: Boolean,
	onClick: () -> Unit,
	modifier: Modifier = Modifier,
) {
	var focused by remember { mutableStateOf(false) }
	val highlighted = focused || focusedPreview
	val background = if (highlighted) Color(0xFFE8EEF5) else Color(0xFF1C2836)
	val content = if (highlighted) Color(0xFF102033) else Color(0xFFE7EEF6)
	Box(
		contentAlignment = Alignment.Center,
		modifier = modifier
			.clip(RoundedCornerShape(6.dp))
			.background(background)
			.border(
				width = if (highlighted) 3.dp else 1.dp,
				color = if (highlighted) Color(0xFF7ED0FF) else Color(0xFF31465C),
				shape = RoundedCornerShape(6.dp),
			)
			.onFocusChanged { focused = it.isFocused }
			.clickable(onClick = onClick)
			.focusable(),
	) {
		Text(
			text = label,
			color = content,
			fontSize = if (label.length == 1) 20.sp else 15.sp,
			fontWeight = FontWeight.SemiBold,
			maxLines = 1,
		)
	}
}

@Composable
private fun SuggestionList(
	suggestions: List<String>,
	previewFocus: String?,
	onSuggestion: (String) -> Unit,
	modifier: Modifier = Modifier,
) {
	LazyColumn(
		modifier = modifier.fillMaxWidth(),
		verticalArrangement = Arrangement.spacedBy(4.dp),
	) {
		items(suggestions, key = { it }) { title ->
			SuggestionRow(
				title = title,
				focusedPreview = previewFocus == "suggestion:$title",
				onClick = { onSuggestion(title) },
			)
		}
	}
}

@Composable
private fun SuggestionRow(
	title: String,
	focusedPreview: Boolean,
	onClick: () -> Unit,
) {
	var focused by remember { mutableStateOf(false) }
	val highlighted = focused || focusedPreview
	Text(
		text = title,
		color = if (highlighted) Color(0xFF102033) else Color(0xFFE7EEF6),
		fontSize = 18.sp,
		maxLines = 1,
		overflow = TextOverflow.Ellipsis,
		modifier = Modifier
			.fillMaxWidth()
			.clip(RoundedCornerShape(6.dp))
			.background(if (highlighted) Color(0xFFE8EEF5) else Color.Transparent)
			.border(
				width = if (highlighted) 2.dp else 0.dp,
				color = if (highlighted) Color(0xFF7ED0FF) else Color.Transparent,
				shape = RoundedCornerShape(6.dp),
			)
			.onFocusChanged { focused = it.isFocused }
			.clickable(onClick = onClick)
			.focusable()
			.padding(horizontal = 10.dp, vertical = 8.dp),
	)
}

@Composable
private fun SearchResultsPane(
	query: String,
	movies: List<SearchPoster>,
	series: List<SearchPoster>,
	compact: Boolean,
	posterWidth: Dp,
	resultsFocusRequester: FocusRequester,
	previewFocus: String?,
	onPosterClick: (SearchPoster) -> Unit,
	onPosterFocused: (SearchPoster?) -> Unit,
	onResultsFocusChanged: (Boolean) -> Unit,
	modifier: Modifier = Modifier,
) {
	val firstResultId = movies.firstOrNull()?.id ?: series.firstOrNull()?.id
	Column(
		modifier = modifier
			.fillMaxHeight()
			.onFocusChanged { onResultsFocusChanged(it.hasFocus) },
	) {
		Text(
			text = query.ifBlank { "Search" },
			color = JellyfinTheme.colorScheme.onBackground,
			fontSize = if (compact) 28.sp else 34.sp,
			fontWeight = FontWeight.SemiBold,
			maxLines = 1,
			overflow = TextOverflow.Ellipsis,
			modifier = Modifier.padding(bottom = if (compact) 8.dp else 12.dp),
		)
		if (movies.isEmpty() && series.isEmpty()) {
			Text(
				text = if (query.trim().length < 2) "Type at least two characters" else "No movies or series found",
				color = Color(0xFFB7C6D6),
				fontSize = 18.sp,
			)
		} else {
			if (movies.isNotEmpty()) {
				ResultRow(
					title = "Movies",
					posters = movies,
					posterWidth = posterWidth,
					firstResultId = firstResultId,
					resultsFocusRequester = resultsFocusRequester,
					previewFocus = previewFocus,
					onPosterClick = onPosterClick,
					onPosterFocused = onPosterFocused,
				)
			}
			if (series.isNotEmpty()) {
				Spacer(Modifier.height(if (compact) 8.dp else 14.dp))
				ResultRow(
					title = "Series",
					posters = series,
					posterWidth = posterWidth,
					firstResultId = firstResultId,
					resultsFocusRequester = resultsFocusRequester,
					previewFocus = previewFocus,
					onPosterClick = onPosterClick,
					onPosterFocused = onPosterFocused,
				)
			}
		}
	}
}

@Composable
private fun ResultRow(
	title: String,
	posters: List<SearchPoster>,
	posterWidth: Dp,
	firstResultId: String?,
	resultsFocusRequester: FocusRequester,
	previewFocus: String?,
	onPosterClick: (SearchPoster) -> Unit,
	onPosterFocused: (SearchPoster?) -> Unit,
) {
	Text(
		text = title,
		color = Color(0xFFD5E4F2),
		fontSize = 20.sp,
		fontWeight = FontWeight.Medium,
		modifier = Modifier.padding(bottom = 8.dp),
	)
	LazyRow(
		horizontalArrangement = Arrangement.spacedBy(12.dp),
		contentPadding = PaddingValues(end = 12.dp),
	) {
		itemsIndexed(posters, key = { _, poster -> poster.id }) { _, poster ->
			PosterTile(
				poster = poster,
				width = posterWidth,
				focusedPreview = previewFocus == "poster:${poster.id}",
				modifier = if (poster.id == firstResultId) Modifier.focusRequester(resultsFocusRequester) else Modifier,
				onClick = { onPosterClick(poster) },
				onFocused = { focused -> if (focused) onPosterFocused(poster) },
			)
		}
	}
}

@Composable
private fun PosterTile(
	poster: SearchPoster,
	width: Dp,
	focusedPreview: Boolean,
	onClick: () -> Unit,
	onFocused: (Boolean) -> Unit,
	modifier: Modifier = Modifier,
) {
	var focused by remember { mutableStateOf(false) }
	val highlighted = focused || focusedPreview
	Column(
		modifier = modifier
			.width(width)
			.onFocusChanged {
				focused = it.isFocused
				onFocused(it.isFocused)
			}
			.clickable(onClick = onClick)
			.focusable(),
	) {
		Box(
			modifier = Modifier
				.fillMaxWidth()
				.height(width * 1.45f)
				.clip(RoundedCornerShape(8.dp))
				.background(Color(0xFF24384C))
				.border(
					width = if (highlighted) 3.dp else 1.dp,
					color = if (highlighted) Color(0xFF7ED0FF) else Color(0xFF31465C),
					shape = RoundedCornerShape(8.dp),
				),
			contentAlignment = Alignment.Center,
		) {
			if (poster.imageUrl != null) {
				AsyncImage(
					model = poster.imageUrl,
					contentDescription = poster.title,
					contentScale = ContentScale.Crop,
					modifier = Modifier.fillMaxSize(),
				)
			} else {
				Text(
					text = poster.title.take(1),
					color = Color(0xFFD5E4F2),
					fontSize = 28.sp,
					fontWeight = FontWeight.Bold,
				)
			}
		}
		Text(
			text = poster.title,
			color = if (highlighted) Color.White else Color(0xFFE7EEF6),
			fontSize = 15.sp,
			maxLines = 1,
			overflow = TextOverflow.Ellipsis,
			modifier = Modifier.padding(top = 6.dp),
		)
	}
}
