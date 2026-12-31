package org.jellyfin.androidtv.betterfin

import android.view.View
import androidx.activity.ComponentActivity
import android.widget.LinearLayout
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.ComposeView
import org.jellyfin.androidtv.ui.base.Text
import org.jellyfin.androidtv.ui.browsing.composable.inforow.InfoRowColors
import org.jellyfin.androidtv.ui.browsing.composable.inforow.InfoRowItem
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DetailsInfoRowLayoutTest {
	@Test
	fun infoRowStaysUnderSixtyDpWithStatusAndRatingBadges() {
		val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
		val density = activity.resources.displayMetrics.density
		val row = LinearLayout(activity).apply {
			orientation = LinearLayout.HORIZONTAL
		}
		val compose = ComposeView(activity).apply {
			setContent {
				Row(
					horizontalArrangement = Arrangement.spacedBy(8.dp),
					verticalAlignment = Alignment.CenterVertically,
					modifier = Modifier
						.height(IntrinsicSize.Min)
						.wrapContentHeight(),
				) {
					InfoRowItem(contentDescription = "Ended", colors = InfoRowColors.Red) {
						Text("Ended")
					}
					InfoRowItem(contentDescription = "TV-G", colors = InfoRowColors.Default) {
						Text("TV-G")
					}
				}
			}
		}
		row.addView(
			compose,
			LinearLayout.LayoutParams(
				LinearLayout.LayoutParams.WRAP_CONTENT,
				LinearLayout.LayoutParams.WRAP_CONTENT,
			),
		)
		activity.setContentView(row)

		val width = (1920 * density).toInt().coerceAtLeast(1920)
		val tall = (1080 * density).toInt().coerceAtLeast(1080)
		row.measure(
			View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.AT_MOST),
			View.MeasureSpec.makeMeasureSpec(tall, View.MeasureSpec.AT_MOST),
		)
		row.layout(0, 0, row.measuredWidth, row.measuredHeight)

		val maxHeight = (60 * density).toInt()
		assertTrue(
			"info row height ${row.measuredHeight}px should stay under 60dp ($maxHeight px)",
			row.measuredHeight in 1..maxHeight,
		)
	}
}
