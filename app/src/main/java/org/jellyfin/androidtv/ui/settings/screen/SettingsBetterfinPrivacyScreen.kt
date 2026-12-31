package org.jellyfin.androidtv.ui.settings.screen

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.betterfin.BetterfinConstants
import org.jellyfin.androidtv.ui.base.Text
import org.jellyfin.androidtv.ui.base.list.ListButton
import org.jellyfin.androidtv.ui.base.list.ListSection
import org.jellyfin.androidtv.ui.navigation.focus.focusKey
import org.jellyfin.androidtv.ui.settings.composable.SettingsColumn

@Composable
fun SettingsBetterfinPrivacyScreen() {
	SettingsColumn {
		item {
			ListSection(
				overlineContent = { Text(stringResource(R.string.lbl_betterfin).uppercase()) },
				headingContent = { Text(stringResource(R.string.lbl_about_privacy)) },
				captionContent = { Text(stringResource(R.string.msg_scan_qr)) },
			)
		}
		item {
			LegalLink(
				title = stringResource(R.string.lbl_privacy_policy),
				url = BetterfinConstants.PRIVACY_URL,
			)
		}
		item {
			LegalLink(
				title = stringResource(R.string.lbl_terms_of_use),
				url = BetterfinConstants.TERMS_URL,
			)
		}
	}
}

@Composable
private fun LegalLink(title: String, url: String) {
	val bitmap = remember(url) { qrBitmap(url) }
	ListButton(
		headingContent = { Text(title) },
		captionContent = { Text(url) },
		trailingContent = {
			Image(
				bitmap = bitmap.asImageBitmap(),
				contentDescription = title,
				modifier = Modifier.size(160.dp),
			)
		},
		onClick = {},
		modifier = Modifier.focusKey(url),
	)
}

private fun qrBitmap(url: String, size: Int = 512): Bitmap {
	val matrix = QRCodeWriter().encode(url, BarcodeFormat.QR_CODE, size, size)
	val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
	for (x in 0 until size) {
		for (y in 0 until size) {
			bitmap.setPixel(x, y, if (matrix[x, y]) 0xFF000000.toInt() else 0xFFFFFFFF.toInt())
		}
	}
	return bitmap
}
