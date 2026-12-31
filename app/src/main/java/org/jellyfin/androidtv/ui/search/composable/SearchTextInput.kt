package org.jellyfin.androidtv.ui.search.composable

import android.view.inputmethod.InputMethodManager
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.ui.base.Icon
import org.jellyfin.androidtv.ui.base.JellyfinTheme
import org.jellyfin.androidtv.ui.base.LocalTextStyle
import org.jellyfin.androidtv.ui.base.ProvideTextStyle

object TextInputFocus {
	fun shouldLeaveField(
		singleLine: Boolean,
		movingDown: Boolean,
		cursorLine: Int,
		lineCount: Int,
	): Boolean {
		if (singleLine || lineCount <= 1) return true
		return if (movingDown) cursorLine >= lineCount - 1 else cursorLine <= 0
	}
}

@Composable
fun SearchTextInput(
	query: String,
	onQueryChange: (query: String) -> Unit,
	onQuerySubmit: () -> Unit,
	modifier: Modifier = Modifier,
) {
	ComposeTextInput(
		value = query,
		onValueChange = onQueryChange,
		onSubmit = onQuerySubmit,
		modifier = modifier,
		singleLine = true,
		imeAction = ImeAction.Next,
		showSearchIcon = true,
	)
}

@Composable
fun FeedbackTextInput(
	value: String,
	onValueChange: (String) -> Unit,
	onSubmit: () -> Unit,
	modifier: Modifier = Modifier,
) {
	ComposeTextInput(
		value = value,
		onValueChange = onValueChange,
		onSubmit = onSubmit,
		modifier = modifier.fillMaxWidth(),
		singleLine = false,
		imeAction = ImeAction.Done,
		showSearchIcon = false,
		capitalization = KeyboardCapitalization.Sentences,
	)
}

@Composable
private fun ComposeTextInput(
	value: String,
	onValueChange: (String) -> Unit,
	onSubmit: () -> Unit,
	modifier: Modifier,
	singleLine: Boolean,
	imeAction: ImeAction,
	showSearchIcon: Boolean,
	capitalization: KeyboardCapitalization = KeyboardCapitalization.None,
) {
	val interactionSource = remember { MutableInteractionSource() }
	val focused by interactionSource.collectIsFocusedAsState()
	val keyboardController = LocalSoftwareKeyboardController.current
	val focusManager = LocalFocusManager.current
	val view = LocalView.current
	var fieldValue by remember { mutableStateOf(TextFieldValue(value, TextRange(value.length))) }
	var layoutResult by remember { mutableStateOf<TextLayoutResult?>(null) }

	if (fieldValue.text != value) {
		fieldValue = fieldValue.copy(text = value, selection = TextRange(value.length))
	}

	fun leaveField(direction: FocusDirection): Boolean {
		keyboardController?.hide()
		view.context.getSystemService(InputMethodManager::class.java)
			?.hideSoftInputFromWindow(view.windowToken, 0)
		return focusManager.moveFocus(direction)
	}

	fun cursorLine(): Int {
		val layout = layoutResult ?: return 0
		val offset = fieldValue.selection.end.coerceIn(0, fieldValue.text.length)
		return layout.getLineForOffset(offset)
	}

	val color = when {
		focused -> JellyfinTheme.colorScheme.inputFocused to JellyfinTheme.colorScheme.onInputFocused
		else -> JellyfinTheme.colorScheme.input to JellyfinTheme.colorScheme.onInput
	}

	ProvideTextStyle(
		LocalTextStyle.current.copy(
			color = color.second,
			fontSize = 16.sp,
		)
	) {
		BasicTextField(
			modifier = modifier
				.onPreviewKeyEvent { event ->
					if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
					val movingDown = when (event.key) {
						Key.DirectionDown -> true
						Key.DirectionUp -> false
						Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> {
							keyboardController?.show()
							return@onPreviewKeyEvent false
						}
						else -> return@onPreviewKeyEvent false
					}
					val lineCount = layoutResult?.lineCount ?: 1
					if (!TextInputFocus.shouldLeaveField(singleLine, movingDown, cursorLine(), lineCount)) {
						return@onPreviewKeyEvent false
					}
					leaveField(if (movingDown) FocusDirection.Down else FocusDirection.Up)
				}
				.onFocusChanged { state ->
					if (state.isFocused) {
						keyboardController?.show()
						view.context.getSystemService(InputMethodManager::class.java)
							?.showSoftInput(view, InputMethodManager.SHOW_IMPLICIT)
					}
				},
			value = fieldValue,
			singleLine = singleLine,
			maxLines = if (singleLine) 1 else 4,
			interactionSource = interactionSource,
			onValueChange = { next ->
				fieldValue = next
				if (next.text != value) onValueChange(next.text)
			},
			onTextLayout = { layoutResult = it },
			keyboardActions = KeyboardActions(
				onSearch = {
					onSubmit()
					leaveField(FocusDirection.Down)
				},
				onNext = {
					onSubmit()
					leaveField(FocusDirection.Down)
				},
				onDone = {
					onSubmit()
					leaveField(FocusDirection.Down)
				},
			),
			keyboardOptions = KeyboardOptions.Default.copy(
				capitalization = capitalization,
				keyboardType = KeyboardType.Text,
				imeAction = imeAction,
				autoCorrectEnabled = true,
				showKeyboardOnFocus = true,
			),
			textStyle = LocalTextStyle.current,
			cursorBrush = SolidColor(color.first),
			decorationBox = { innerTextField ->
				Row(
					verticalAlignment = Alignment.CenterVertically,
					modifier = Modifier
						.border(2.dp, color.first, RoundedCornerShape(percent = 30))
						.padding(12.dp)
				) {
					if (showSearchIcon) {
						Icon(ImageVector.vectorResource(R.drawable.ic_search), contentDescription = null)
						Spacer(Modifier.width(12.dp))
					}
					innerTextField()
				}
			}
		)
	}
}
