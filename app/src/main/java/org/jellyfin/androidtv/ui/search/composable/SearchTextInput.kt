package org.jellyfin.androidtv.ui.search.composable

import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.KeyEvent
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.ui.base.Icon
import org.jellyfin.androidtv.ui.base.JellyfinTheme

@Composable
fun SearchTextInput(
	query: String,
	onQueryChange: (query: String) -> Unit,
	onQuerySubmit: () -> Unit,
	modifier: Modifier = Modifier,
) {
	NativeEditTextInput(
		value = query,
		onValueChange = onQueryChange,
		onSubmit = onQuerySubmit,
		hint = stringResource(R.string.lbl_search_movies_tv),
		inputType = InputType.TYPE_CLASS_TEXT,
		imeOptions = EditorInfo.IME_ACTION_SEARCH,
		singleLine = true,
		showSearchIcon = true,
		modifier = modifier,
	)
}

@Composable
fun FeedbackTextInput(
	value: String,
	onValueChange: (String) -> Unit,
	onSubmit: () -> Unit,
	modifier: Modifier = Modifier,
) {
	NativeEditTextInput(
		value = value,
		onValueChange = onValueChange,
		onSubmit = onSubmit,
		hint = stringResource(R.string.lbl_feedback_message_hint),
		inputType = InputType.TYPE_CLASS_TEXT or
			InputType.TYPE_TEXT_FLAG_CAP_SENTENCES or
			InputType.TYPE_TEXT_FLAG_MULTI_LINE,
		imeOptions = EditorInfo.IME_ACTION_DONE,
		singleLine = false,
		showSearchIcon = false,
		modifier = modifier,
	)
}

@Composable
private fun NativeEditTextInput(
	value: String,
	onValueChange: (String) -> Unit,
	onSubmit: () -> Unit,
	hint: String,
	inputType: Int,
	imeOptions: Int,
	singleLine: Boolean,
	showSearchIcon: Boolean,
	modifier: Modifier = Modifier,
) {
	var focused by remember { mutableStateOf(false) }
	var editTextRef by remember { mutableStateOf<EditText?>(null) }
	val focusManager = LocalFocusManager.current
	val onValueChangeState = rememberUpdatedState(onValueChange)
	val onSubmitState = rememberUpdatedState(onSubmit)
	val color = when {
		focused -> JellyfinTheme.colorScheme.inputFocused to JellyfinTheme.colorScheme.onInputFocused
		else -> JellyfinTheme.colorScheme.input to JellyfinTheme.colorScheme.onInput
	}
	val textColor = color.second.toArgb()
	val hintColor = color.second.copy(alpha = 0.6f).toArgb()

	Row(
		verticalAlignment = Alignment.CenterVertically,
		modifier = modifier
			.onFocusChanged { state ->
				if (state.isFocused) editTextRef?.requestFocus()
			}
			.focusable()
			.border(2.dp, color.first, RoundedCornerShape(percent = 30))
			.padding(12.dp)
	) {
		if (showSearchIcon) {
			Icon(ImageVector.vectorResource(R.drawable.ic_search), contentDescription = null)
			Spacer(Modifier.width(12.dp))
		}
		AndroidView(
			modifier = Modifier
				.weight(1f)
				.fillMaxWidth(),
			factory = { context ->
				EditText(context).apply {
					editTextRef = this
					this.inputType = inputType
					this.imeOptions = imeOptions
					isSingleLine = singleLine
					maxLines = if (singleLine) 1 else 4
					isFocusable = true
					isFocusableInTouchMode = true
					background = null
					textSize = 16f
					setTextColor(textColor)
					setHintTextColor(hintColor)
					this.hint = hint
					setText(value)
					setSelection(value.length.coerceAtMost(text?.length ?: 0))

					fun showKeyboard() {
						requestFocus()
						context.getSystemService(InputMethodManager::class.java)
							?.showSoftInput(this, InputMethodManager.SHOW_IMPLICIT)
					}

					fun submitAndDismiss() {
						context.getSystemService(InputMethodManager::class.java)
							?.hideSoftInputFromWindow(windowToken, 0)
						clearFocus()
						onSubmitState.value()
					}

					addTextChangedListener(object : TextWatcher {
						override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
						override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
						override fun afterTextChanged(s: Editable?) {
							onValueChangeState.value(s?.toString().orEmpty())
						}
					})
					setOnFocusChangeListener { _, hasFocus ->
						focused = hasFocus
						if (hasFocus) showKeyboard()
					}
					setOnClickListener { showKeyboard() }
					setOnEditorActionListener { _, actionId, event ->
						val enterPressed = event?.keyCode == KeyEvent.KEYCODE_ENTER &&
							event.action == KeyEvent.ACTION_DOWN
						if (
							actionId == EditorInfo.IME_ACTION_SEARCH ||
							actionId == EditorInfo.IME_ACTION_DONE ||
							enterPressed
						) {
							submitAndDismiss()
							true
						} else {
							false
						}
					}
					setOnKeyListener { _, keyCode, event ->
						if (event.action != KeyEvent.ACTION_DOWN) return@setOnKeyListener false
						when (keyCode) {
							KeyEvent.KEYCODE_DPAD_CENTER -> {
								showKeyboard()
								true
							}
							KeyEvent.KEYCODE_DPAD_DOWN -> {
								focusManager.moveFocus(FocusDirection.Down)
								true
							}
							KeyEvent.KEYCODE_DPAD_UP -> {
								focusManager.moveFocus(FocusDirection.Up)
								true
							}
							else -> false
						}
					}
				}
			},
			update = { editText ->
				editText.setTextColor(textColor)
				editText.setHintTextColor(hintColor)
				editText.hint = hint
				if (editText.text.toString() != value) {
					editText.setText(value)
					editText.setSelection(value.length.coerceAtMost(editText.text?.length ?: 0))
				}
			},
		)
	}
}
