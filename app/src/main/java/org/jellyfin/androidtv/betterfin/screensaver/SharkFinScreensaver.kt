package org.jellyfin.androidtv.betterfin.screensaver

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.jellyfin.androidtv.R

private val OceanTop = Color(0xFF020814)
private val OceanMid = Color(0xFF000B22)
private val OceanDeep = Color(0xFF001433)
private val Horizon = Color(0xFF1E6FA8)
private val TitleColor = Color(0xFFD7E6F5)
private val TargetColor = Color(0xFFFFFFFF)

@Composable
fun SharkFinScreensaver(titles: List<String>) {
	val measurer = rememberTextMeasurer()
	val titleStyle = remember { TextStyle(color = TitleColor, fontSize = 28.sp) }
	val simulation = remember { SharkFinSimulation() }
	val frame = remember { mutableLongStateOf(0L) }
	val finPainter = painterResource(R.drawable.betterfin_screensaver_fin)
	val density = LocalDensity.current
	val finWidth = 280.dp
	val finHeight = 86.dp
	val finWidthPx = with(density) { finWidth.toPx() }
	val finHeightPx = with(density) { finHeight.toPx() }

	LaunchedEffect(titles) {
		simulation.setTitles(titles)
	}
	LaunchedEffect(simulation) {
		var last = 0L
		while (true) {
			withFrameNanos { now ->
				val dt = if (last == 0L) 0.016f else ((now - last) / 1_000_000_000f).coerceIn(0.008f, 0.05f)
				last = now
				simulation.step(dt)
				frame.longValue = now
			}
		}
	}

	Box(
		modifier = Modifier
			.fillMaxSize()
			.onSizeChanged { size ->
				simulation.resize(size.width.toFloat(), size.height.toFloat(), finWidthPx, finHeightPx) { text ->
					val layout = measurer.measure(text, titleStyle)
					layout.size.width.toFloat() to layout.size.height.toFloat()
				}
			},
	) {
		Canvas(Modifier.fillMaxSize()) {
			frame.longValue
			drawRect(
				brush = Brush.verticalGradient(
					0f to OceanTop,
					0.55f to OceanMid,
					1f to OceanDeep,
				),
			)
			drawRect(
				brush = Brush.verticalGradient(
					0f to Color.Transparent,
					0.45f to Horizon.copy(alpha = 0.10f),
					1f to Color.Transparent,
				),
			)
			simulation.wake.forEachIndexed { index, point ->
				val alpha = (index + 1f) / simulation.wake.size * 0.28f
				drawCircle(
					color = Horizon.copy(alpha = alpha),
					radius = 10f + index,
					center = Offset(point.x, point.y + 18f),
				)
			}
			simulation.titles.forEach { slot ->
				val targeted = slot.id == simulation.targetId
				val color = if (targeted) TargetColor.copy(alpha = 0.7f + 0.3f * simulation.targetPulse) else TitleColor
				drawText(
					textMeasurer = measurer,
					text = slot.text,
					topLeft = Offset(slot.x, slot.y),
					style = titleStyle.copy(color = color),
				)
				if (targeted && simulation.showNextWatch) {
					drawText(
						textMeasurer = measurer,
						text = "NEXT WATCH?",
						topLeft = Offset(slot.x, slot.y - 28f),
						style = TextStyle(color = TargetColor, fontSize = 14.sp),
					)
				}
			}
			simulation.letters.forEach { letter ->
				drawText(
					textMeasurer = measurer,
					text = letter.text,
					topLeft = Offset(letter.x, letter.y),
					style = titleStyle.copy(color = TitleColor.copy(alpha = letter.alpha.coerceIn(0f, 1f))),
				)
			}
			if (simulation.ripple > 0f) {
				repeat(3) { ring ->
					val radius = 18f + simulation.ripple * (40f + ring * 28f)
					drawOval(
						color = Horizon.copy(alpha = (1f - simulation.ripple) * 0.7f),
						topLeft = Offset(simulation.splashX - radius, simulation.splashY - radius * 0.35f),
						size = Size(radius * 2f, radius * 0.7f),
						style = Stroke(width = 3f),
					)
				}
			}
			simulation.drops.forEach { drop ->
				drawCircle(
					color = Color.White.copy(alpha = drop.alpha.coerceIn(0f, 1f)),
					radius = 3.5f,
					center = Offset(drop.x, drop.y),
				)
			}
		}

		Image(
			painter = finPainter,
			contentDescription = null,
			modifier = Modifier
				.size(finWidth, finHeight)
				.graphicsLayer {
					frame.longValue
					val finW = finWidth.toPx()
					val finH = finHeight.toPx()
					translationX = simulation.finX - finW / 2f
					translationY = simulation.finY - finH / 2f
					scaleX = if (simulation.facingRight) 1f else -1f
					rotationZ = simulation.finTilt
				}
				.drawWithContent {
					frame.longValue
					val visibleBottom = size.height * (1f - simulation.dipFraction)
					clipRect(bottom = visibleBottom.coerceIn(0f, size.height)) {
						this@drawWithContent.drawContent()
					}
				},
		)
	}
}
