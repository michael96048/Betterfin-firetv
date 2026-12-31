package org.jellyfin.androidtv.ui.search.composable

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.focus.focusProperties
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import org.jellyfin.androidtv.betterfin.search.SearchKeyboardModel
import org.jellyfin.androidtv.ui.base.JellyfinTheme
import org.jellyfin.androidtv.ui.base.Text
import org.jellyfin.androidtv.ui.search.SearchPoster

private val KeyGap = 3.dp
private val KeySize = 26.dp
private val PosterGap = 10.dp
private val PosterMinWidth = 104.dp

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
		val leftWidth = maxWidth * 0.25f
		val hasResultsTarget = suggestions.isNotEmpty() || movies.isNotEmpty() || series.isNotEmpty()
		Row(
			modifier = Modifier
				.fillMaxSize()
				.padding(horizontal = 28.dp, vertical = 10.dp),
			horizontalArrangement = Arrangement.spacedBy(20.dp),
		) {
			Column(
				modifier = Modifier
					.width(leftWidth)
					.fillMaxHeight()
					.focusGroup(),
			) {
				Text(
					text = query.ifBlank { "Search" },
					color = JellyfinTheme.colorScheme.onBackground,
					fontSize = 22.sp,
					fontWeight = FontWeight.SemiBold,
					maxLines = 1,
					overflow = TextOverflow.Ellipsis,
				)
				if (query.trim().length < 2) {
					Text(
						text = "Type at least two characters",
						color = Color(0xFFB7C6D6),
					fontSize = 16.sp,
					modifier = Modifier.padding(top = 4.dp, bottom = 8.dp),
					)
				} else {
					Spacer(Modifier.height(8.dp))
				}
				SearchKeyboard(
					focusRequester = keyboardFocusRequester,
					resultsFocusRequester = resultsFocusRequester,
					canMoveToResults = hasResultsTarget,
					previewFocus = previewFocus,
					onCharacter = onCharacter,
					onBackspace = onBackspace,
					onClear = onClear,
				)
			}
			SearchResultsPane(
				query = query,
				suggestions = suggestions,
				movies = movies,
				series = series,
				resultsFocusRequester = resultsFocusRequester,
				keyboardFocusRequester = keyboardFocusRequester,
				previewFocus = previewFocus,
				onSuggestion = onSuggestion,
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
	focusRequester: FocusRequester,
	resultsFocusRequester: FocusRequester,
	canMoveToResults: Boolean,
	previewFocus: String?,
	onCharacter: (Char) -> Unit,
	onBackspace: () -> Unit,
	onClear: () -> Unit,
) {
	val rows = SearchKeyboardModel.keys.chunked(SearchKeyboardModel.COLUMNS)
	Column(verticalArrangement = Arrangement.spacedBy(KeyGap)) {
		rows.forEachIndexed { rowIndex, row ->
			Row(horizontalArrangement = Arrangement.spacedBy(KeyGap)) {
				row.forEachIndexed { columnIndex, label ->
					val first = rowIndex == 0 && columnIndex == 0
					val rightEdge = columnIndex == row.lastIndex
					KeyboardKey(
						label = label,
						focusedPreview = previewFocus == "key:$label",
						modifier = Modifier
							.size(KeySize)
							.then(if (first) Modifier.focusRequester(focusRequester) else Modifier)
							.then(resultsExit(rightEdge && canMoveToResults, resultsFocusRequester)),
						onClick = { onCharacter(label.first()) },
					)
				}
			}
		}
		Row(
			modifier = Modifier.fillMaxWidth(),
			horizontalArrangement = Arrangement.spacedBy(KeyGap),
		) {
			KeyboardKey(
				label = "Space",
				focusedPreview = previewFocus == "key:space",
				modifier = Modifier
					.weight(1.4f)
					.height(KeySize),
				onClick = { onCharacter(' ') },
			)
			KeyboardKey(
				label = "Delete",
				focusedPreview = previewFocus == "key:delete",
				modifier = Modifier
					.weight(1.2f)
					.height(KeySize),
				onClick = onBackspace,
			)
			KeyboardKey(
				label = "Clear",
				focusedPreview = previewFocus == "key:clear",
				modifier = Modifier
					.weight(1f)
					.height(KeySize)
					.then(resultsExit(canMoveToResults, resultsFocusRequester)),
				onClick = onClear,
			)
		}
	}
}

private fun resultsExit(enabled: Boolean, resultsFocusRequester: FocusRequester): Modifier {
	if (!enabled) return Modifier
	return Modifier.focusProperties { right = resultsFocusRequester }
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
			.clip(RoundedCornerShape(4.dp))
			.background(background)
			.border(
				width = if (highlighted) 3.dp else 1.dp,
				color = if (highlighted) Color(0xFF7ED0FF) else Color(0xFF31465C),
				shape = RoundedCornerShape(4.dp),
			)
			.onFocusChanged { focused = it.isFocused }
			.clickable(onClick = onClick)
			.focusable(),
	) {
		Text(
			text = label,
			color = content,
			fontSize = 20.sp,
			fontWeight = FontWeight.SemiBold,
			maxLines = 1,
		)
	}
}

@Composable
private fun SearchResultsPane(
	query: String,
	suggestions: List<String>,
	movies: List<SearchPoster>,
	series: List<SearchPoster>,
	resultsFocusRequester: FocusRequester,
	keyboardFocusRequester: FocusRequester,
	previewFocus: String?,
	onSuggestion: (String) -> Unit,
	onPosterClick: (SearchPoster) -> Unit,
	onPosterFocused: (SearchPoster?) -> Unit,
	onResultsFocusChanged: (Boolean) -> Unit,
	modifier: Modifier = Modifier,
) {
	val firstPosterId = movies.firstOrNull()?.id ?: series.firstOrNull()?.id
	val focusSuggestions = suggestions.isNotEmpty()
	Column(
		modifier = modifier
			.fillMaxHeight()
			.focusGroup()
			.onFocusChanged { onResultsFocusChanged(it.hasFocus) },
	) {
		if (suggestions.isEmpty() && movies.isEmpty() && series.isEmpty()) {
			if (query.trim().length >= 2) {
				Text(
					text = "No movies or series found",
					color = Color(0xFFB7C6D6),
					fontSize = 18.sp,
				)
			}
		} else {
			BoxWithConstraints(Modifier.fillMaxSize()) {
				val columns = ((maxWidth + PosterGap) / (PosterMinWidth + PosterGap)).toInt().coerceAtLeast(3)
				LazyVerticalGrid(
					columns = GridCells.Fixed(columns),
					horizontalArrangement = Arrangement.spacedBy(PosterGap),
					verticalArrangement = Arrangement.spacedBy(PosterGap),
					contentPadding = PaddingValues(end = 8.dp, bottom = 12.dp),
				) {
					if (suggestions.isNotEmpty()) {
						item(span = { GridItemSpan(maxLineSpan) }) {
							SuggestionStrip(
								suggestions = suggestions,
								resultsFocusRequester = resultsFocusRequester,
								keyboardFocusRequester = keyboardFocusRequester,
								previewFocus = previewFocus,
								onSuggestion = onSuggestion,
							)
						}
					}
					if (movies.isNotEmpty()) {
						item(span = { GridItemSpan(maxLineSpan) }) {
							SectionLabel("Movies")
						}
						itemsIndexed(movies, key = { _, poster -> poster.id }) { index, poster ->
							PosterTile(
								poster = poster,
								focusedPreview = previewFocus == "poster:${poster.id}",
								modifier = posterFocusModifier(
									attachResultsFocus = !focusSuggestions && poster.id == firstPosterId,
									leftEdge = index % columns == 0,
									resultsFocusRequester = resultsFocusRequester,
									keyboardFocusRequester = keyboardFocusRequester,
								),
								onClick = { onPosterClick(poster) },
								onFocused = { focused -> if (focused) onPosterFocused(poster) },
							)
						}
					}
					if (series.isNotEmpty()) {
						item(span = { GridItemSpan(maxLineSpan) }) {
							SectionLabel("Series")
						}
						itemsIndexed(series, key = { _, poster -> poster.id }) { index, poster ->
							PosterTile(
								poster = poster,
								focusedPreview = previewFocus == "poster:${poster.id}",
								modifier = posterFocusModifier(
									attachResultsFocus = !focusSuggestions && movies.isEmpty() && poster.id == firstPosterId,
									leftEdge = index % columns == 0,
									resultsFocusRequester = resultsFocusRequester,
									keyboardFocusRequester = keyboardFocusRequester,
								),
								onClick = { onPosterClick(poster) },
								onFocused = { focused -> if (focused) onPosterFocused(poster) },
							)
						}
					}
				}
			}
		}
	}
}

private fun posterFocusModifier(
	attachResultsFocus: Boolean,
	leftEdge: Boolean,
	resultsFocusRequester: FocusRequester,
	keyboardFocusRequester: FocusRequester,
): Modifier {
	var modifier: Modifier = Modifier
	if (attachResultsFocus) modifier = modifier.focusRequester(resultsFocusRequester)
	if (leftEdge) modifier = modifier.focusProperties { left = keyboardFocusRequester }
	return modifier
}

@Composable
private fun SectionLabel(title: String) {
	Text(
		text = title,
		color = Color(0xFFD5E4F2),
		fontSize = 18.sp,
		fontWeight = FontWeight.Medium,
		modifier = Modifier.padding(top = 4.dp, bottom = 2.dp),
	)
}

@Composable
private fun SuggestionStrip(
	suggestions: List<String>,
	resultsFocusRequester: FocusRequester,
	keyboardFocusRequester: FocusRequester,
	previewFocus: String?,
	onSuggestion: (String) -> Unit,
) {
	Column {
		SectionLabel("Suggestions")
		LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
			items(suggestions, key = { it }) { title ->
				val first = title == suggestions.first()
				SuggestionChip(
					title = title,
					focusedPreview = previewFocus == "suggestion:$title",
					modifier = Modifier
						.then(if (first) Modifier.focusRequester(resultsFocusRequester) else Modifier)
						.then(if (first) Modifier.focusProperties { left = keyboardFocusRequester } else Modifier),
					onClick = { onSuggestion(title) },
				)
			}
		}
	}
}

@Composable
private fun SuggestionChip(
	title: String,
	focusedPreview: Boolean,
	onClick: () -> Unit,
	modifier: Modifier = Modifier,
) {
	var focused by remember { mutableStateOf(false) }
	val highlighted = focused || focusedPreview
	Text(
		text = title,
		color = if (highlighted) Color(0xFF102033) else Color(0xFFE7EEF6),
		fontSize = 16.sp,
		maxLines = 1,
		overflow = TextOverflow.Ellipsis,
		modifier = modifier
			.clip(RoundedCornerShape(6.dp))
			.background(if (highlighted) Color(0xFFE8EEF5) else Color(0xFF1C2836))
			.border(
				width = if (highlighted) 2.dp else 1.dp,
				color = if (highlighted) Color(0xFF7ED0FF) else Color(0xFF31465C),
				shape = RoundedCornerShape(6.dp),
			)
			.onFocusChanged { focused = it.isFocused }
			.clickable(onClick = onClick)
			.focusable()
			.padding(horizontal = 12.dp, vertical = 8.dp),
	)
}

@Composable
private fun PosterTile(
	poster: SearchPoster,
	focusedPreview: Boolean,
	onClick: () -> Unit,
	onFocused: (Boolean) -> Unit,
	modifier: Modifier = Modifier,
) {
	var focused by remember { mutableStateOf(false) }
	val highlighted = focused || focusedPreview
	Column(
		modifier = modifier
			.fillMaxWidth()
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
				.aspectRatio(1f / 1.45f)
				.clip(RoundedCornerShape(6.dp))
				.background(Color(0xFF24384C))
				.border(
					width = if (highlighted) 3.dp else 1.dp,
					color = if (highlighted) Color(0xFF7ED0FF) else Color(0xFF31465C),
					shape = RoundedCornerShape(6.dp),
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
					fontSize = 26.sp,
					fontWeight = FontWeight.Bold,
				)
			}
		}
		Text(
			text = poster.title,
			color = if (highlighted) Color.White else Color(0xFFE7EEF6),
			fontSize = 14.sp,
			maxLines = 1,
			overflow = TextOverflow.Ellipsis,
			modifier = Modifier.padding(top = 4.dp),
		)
	}
}
