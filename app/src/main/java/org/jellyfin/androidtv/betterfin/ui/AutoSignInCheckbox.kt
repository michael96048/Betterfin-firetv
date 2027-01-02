package org.jellyfin.androidtv.betterfin.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.ui.base.Text
import org.jellyfin.androidtv.ui.base.form.Checkbox

@Composable
fun AutoSignInCheckbox(
	checked: Boolean,
	onCheckedChange: (Boolean) -> Unit,
	modifier: Modifier = Modifier,
	downFocus: androidx.compose.ui.focus.FocusRequester? = null,
) {
	var focused by remember { mutableStateOf(false) }
	Row(
		modifier = modifier
			.border(
				width = if (focused) 3.dp else 1.dp,
				color = if (focused) Color.White else Color(0x66FFFFFF),
				shape = RoundedCornerShape(8.dp),
			)
			.onFocusChanged { focused = it.isFocused }
			.focusable()
			.then(
				if (downFocus == null) Modifier
				else Modifier.focusProperties { down = downFocus },
			)
			.clickable { onCheckedChange(!checked) }
			.onPreviewKeyEvent { event ->
				val select = event.key == Key.DirectionCenter || event.key == Key.Enter || event.key == Key.NumPadEnter
				if (select && event.type == KeyEventType.KeyUp) {
					onCheckedChange(!checked)
					true
				} else {
					false
				}
			}
			.padding(horizontal = 16.dp, vertical = 10.dp),
		horizontalArrangement = Arrangement.spacedBy(12.dp),
		verticalAlignment = Alignment.CenterVertically,
	) {
		Checkbox(checked = checked)
		Text(
			text = stringResource(R.string.lbl_sign_in_automatically),
			color = Color.White,
			fontSize = 18.sp,
		)
	}
}
