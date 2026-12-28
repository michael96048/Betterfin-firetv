package org.jellyfin.androidtv.ui.settings.screen

import android.app.Activity
import android.content.Intent
import android.os.Build
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import kotlinx.coroutines.launch
import org.jellyfin.androidtv.BuildConfig
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.betterfin.api.BetterfinApiClient
import org.jellyfin.androidtv.ui.base.Text
import org.jellyfin.androidtv.ui.base.form.Checkbox
import org.jellyfin.androidtv.ui.search.composable.SearchTextInput
import org.jellyfin.androidtv.ui.base.list.ListButton
import org.jellyfin.androidtv.ui.base.list.ListSection
import org.jellyfin.androidtv.ui.navigation.focus.focusKey
import org.jellyfin.androidtv.ui.settings.composable.SettingsColumn
import org.jellyfin.androidtv.util.speech.rememberSpeechRecognizerAvailability
import org.json.JSONObject
import org.koin.compose.koinInject

@Composable
fun SettingsFeedbackScreen(errorCode: String? = null) {
	val context = LocalContext.current
	val api = koinInject<BetterfinApiClient>()
	val scope = rememberCoroutineScope()
	val speechAvailable = rememberSpeechRecognizerAvailability()
	var type by remember { mutableStateOf("bug") }
	var message by remember { mutableStateOf("") }
	var attachDiagnostics by remember { mutableStateOf(false) }
	var sending by remember { mutableStateOf(false) }

	val voiceLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
		if (result.resultCode == Activity.RESULT_OK) {
			val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
			if (!spoken.isNullOrBlank()) message = spoken
		}
	}

	SettingsColumn {
		item {
			ListSection(
				overlineContent = { Text(stringResource(R.string.settings).uppercase()) },
				headingContent = { Text(stringResource(R.string.lbl_report_problem)) },
				captionContent = { Text(stringResource(R.string.msg_feedback_privacy_notice)) },
			)
		}
		item {
			ListButton(
				headingContent = { Text(stringResource(R.string.lbl_feedback_bug)) },
				trailingContent = { Checkbox(checked = type == "bug") },
				onClick = { type = "bug" },
				modifier = Modifier.focusKey("feedback_bug"),
			)
		}
		item {
			ListButton(
				headingContent = { Text(stringResource(R.string.lbl_feedback_feature)) },
				trailingContent = { Checkbox(checked = type == "feature") },
				onClick = { type = "feature" },
				modifier = Modifier.focusKey("feedback_feature"),
			)
		}
		item {
			SearchTextInput(query = message, onQueryChange = { message = it }, onQuerySubmit = {})
		}
		if (speechAvailable) {
			item {
				ListButton(
					headingContent = { Text(stringResource(R.string.lbl_voice_input)) },
					onClick = {
						val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
							putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
						}
						if (context.packageManager.resolveActivity(intent, 0) != null) {
							voiceLauncher.launch(intent)
						}
					},
					modifier = Modifier.focusKey("feedback_voice"),
				)
			}
		}
		item {
			ListButton(
				headingContent = { Text(stringResource(R.string.lbl_attach_diagnostics)) },
				captionContent = { Text(stringResource(R.string.msg_attach_diagnostics)) },
				trailingContent = { Checkbox(checked = attachDiagnostics) },
				onClick = { attachDiagnostics = !attachDiagnostics },
				modifier = Modifier.focusKey("feedback_diagnostics"),
			)
		}
		item {
			ListButton(
				headingContent = { Text(stringResource(R.string.lbl_send_feedback)) },
				onClick = {
					if (message.isBlank() || sending) return@ListButton
					sending = true
					scope.launch {
						val payload = JSONObject()
							.put("type", type)
							.put("platform", "firetv")
							.put("message", message.trim())
							.put("appVersion", "v${BuildConfig.VERSION_NAME}")
						if (attachDiagnostics) {
							payload.put("osVersion", Build.VERSION.RELEASE)
							payload.put("deviceModel", Build.MODEL)
							payload.put("errorCode", errorCode ?: JSONObject.NULL)
						}
						val ok = api.submitFeedback(payload)
						sending = false
						Toast.makeText(
							context,
							if (ok) R.string.msg_feedback_sent else R.string.msg_feedback_failed,
							Toast.LENGTH_LONG,
						).show()
					}
				},
				modifier = Modifier.focusKey("feedback_send"),
			)
		}
	}
}
