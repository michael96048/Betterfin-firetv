package org.jellyfin.androidtv.betterfin.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.jellyfin.androidtv.ui.base.Text

@Composable
fun PinTextInput(
	pin: String,
	onPinChange: (String) -> Unit,
	modifier: Modifier = Modifier,
) {
	Box(
		modifier = modifier
			.fillMaxWidth()
			.background(Color(0xFF102033))
			.border(2.dp, Color(0xFF3C96DC))
			.padding(horizontal = 16.dp, vertical = 12.dp),
	) {
		if (pin.isEmpty()) {
			Text("••••", color = Color(0x88FFFFFF))
		}
		BasicTextField(
			value = pin,
			onValueChange = { value -> onPinChange(value.filter(Char::isDigit).take(4)) },
			singleLine = true,
			visualTransformation = PasswordVisualTransformation(),
			keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
			textStyle = TextStyle(color = Color.White, fontSize = 22.sp, letterSpacing = 6.sp),
			modifier = Modifier.fillMaxWidth(),
		)
	}
}
