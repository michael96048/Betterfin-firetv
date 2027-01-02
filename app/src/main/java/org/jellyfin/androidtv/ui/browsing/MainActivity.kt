package org.jellyfin.androidtv.ui.browsing

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import android.view.View
import android.view.Window
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.flowWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import org.jellyfin.androidtv.auth.repository.SessionRepository
import org.jellyfin.androidtv.auth.repository.UserRepository
import org.jellyfin.androidtv.integration.LeanbackChannelWorker
import org.jellyfin.androidtv.preference.UserPreferences
import org.jellyfin.androidtv.ui.InteractionTrackerViewModel
import org.jellyfin.androidtv.ui.background.AppBackground
import org.jellyfin.androidtv.ui.base.JellyfinTheme
import org.jellyfin.androidtv.ui.base.ProvideLocalInteractionTracker
import org.jellyfin.androidtv.ui.composable.compat.AppNavigationHost
import org.jellyfin.androidtv.ui.navigation.NavigationRepository
import org.jellyfin.androidtv.ui.screensaver.InAppScreensaver
import org.jellyfin.androidtv.ui.settings.compat.MainActivitySettings
import org.jellyfin.androidtv.ui.settings.compat.rememberPreference
import org.jellyfin.androidtv.ui.startup.StartupActivity
import org.jellyfin.androidtv.ui.v2.ExperimentalUiContent
import org.jellyfin.androidtv.util.applyTheme
import org.jellyfin.androidtv.util.isMediaSessionKeyEvent
import org.koin.android.ext.android.inject
import timber.log.Timber

class MainActivity : FragmentActivity() {
	private val navigationRepository by inject<NavigationRepository>()
	private val sessionRepository by inject<SessionRepository>()
	private val userRepository by inject<UserRepository>()
	private val interactionTrackerViewModel by inject<InteractionTrackerViewModel>()
	private val workManager by inject<WorkManager>()
	private val userPreferences by inject<UserPreferences>()
	private val playbackControllerContainer by inject<org.jellyfin.androidtv.ui.playback.PlaybackControllerContainer>()
	private val playbackManager by inject<org.jellyfin.playback.core.PlaybackManager>()
	private var mediaSession: MediaSession? = null
	private val hdmiReceiver = object : BroadcastReceiver() {
		override fun onReceive(context: Context, intent: Intent) {
			val hdmiUnplugged = intent.action == AudioManager.ACTION_HDMI_AUDIO_PLUG &&
				intent.getIntExtra(AudioManager.EXTRA_AUDIO_PLUG_STATE, 1) == 0
			if (intent.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY || hdmiUnplugged) {
				pauseActivePlayback()
			}
		}
	}

	override fun onCreate(savedInstanceState: Bundle?) {
		applyTheme()

		super.onCreate(savedInstanceState)

		if (!validateAuthentication()) return

		org.jellyfin.androidtv.betterfin.playback.PlaybackWakeState.videoPlaying
			.flowWithLifecycle(lifecycle, Lifecycle.State.RESUMED)
			.onEach { videoPlaying ->
				if (videoPlaying) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
				else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
				updateMediaSession(videoPlaying)
			}.launchIn(lifecycleScope)

		val hdmiFilter = IntentFilter().apply {
			addAction(AudioManager.ACTION_AUDIO_BECOMING_NOISY)
			addAction(AudioManager.ACTION_HDMI_AUDIO_PLUG)
		}
		if (Build.VERSION.SDK_INT >= 33) {
			registerReceiver(hdmiReceiver, hdmiFilter, Context.RECEIVER_NOT_EXPORTED)
		} else {
			registerReceiver(hdmiReceiver, hdmiFilter)
		}
		installMediaSession()

		if (savedInstanceState == null && navigationRepository.canGoBack) navigationRepository.reset(clearHistory = true)

		navigationRepository.currentAction
			.flowWithLifecycle(lifecycle, Lifecycle.State.STARTED)
			.onEach {
				interactionTrackerViewModel.notifyInteraction(canCancel = false, userInitiated = false)
			}.launchIn(lifecycleScope)

		setContent {
			JellyfinTheme {
				ProvideLocalInteractionTracker(
					interactionTracker = { interactionTrackerViewModel.notifyInteraction(false, userInitiated = true) }
				) {
					val experimentalUiEnabled by rememberPreference(userPreferences, UserPreferences.experimentalUiEnabled)
					Box(Modifier.fillMaxSize()) {
						if (experimentalUiEnabled) ExperimentalUiContent()
						else LegacyUiContent(navigationRepository)
						org.jellyfin.androidtv.betterfin.search.LibrarySetupBanner(Modifier.align(Alignment.TopCenter))
					}
				}
			}
		}

		installIdleKeyInterceptor()
	}

	private fun installIdleKeyInterceptor() {
		val previous = window.callback
		window.callback = object : Window.Callback by previous {
			override fun dispatchKeyEvent(event: KeyEvent): Boolean {
				val keyEvent = if (org.jellyfin.androidtv.BuildConfig.SHIELD_TUNING) {
					org.jellyfin.androidtv.betterfin.shield.TvRemoteKeys.translated(event)
				} else {
					event
				}
				if (interactionTrackerViewModel.visible.value && !keyEvent.isMediaSessionKeyEvent()) {
					if (keyEvent.action == KeyEvent.ACTION_UP) {
						interactionTrackerViewModel.notifyInteraction(canCancel = true, userInitiated = true)
					}
					return true
				}

				if (keyEvent.action == KeyEvent.ACTION_DOWN || keyEvent.action == KeyEvent.ACTION_UP) {
					interactionTrackerViewModel.notifyInteraction(canCancel = false, userInitiated = true)
				}

				return previous.dispatchKeyEvent(keyEvent)
			}
		}
	}

	override fun onResume() {
		super.onResume()

		if (!validateAuthentication()) return

		applyTheme()

		interactionTrackerViewModel.activityPaused = false
	}

	private fun validateAuthentication(): Boolean {
		if (sessionRepository.currentSession.value == null || userRepository.currentUser.value == null) {
			Timber.w("Activity ${this::class.qualifiedName} started without a session, bouncing to StartupActivity")
			startActivity(Intent(this, StartupActivity::class.java))
			finish()
			return false
		}

		return true
	}

	override fun onPause() {
		super.onPause()

		interactionTrackerViewModel.activityPaused = true
	}

	override fun onStop() {
		super.onStop()

		workManager.enqueue(OneTimeWorkRequestBuilder<LeanbackChannelWorker>().build())

		lifecycleScope.launch(Dispatchers.IO) {
			Timber.i("MainActivity stopped")
			sessionRepository.restoreSession(destroyOnly = true)
		}
	}

	// Forward key events to fragments

	private fun Fragment.onKeyEvent(keyCode: Int, event: KeyEvent?): Boolean {
		var result = childFragmentManager.fragments.any { it.onKeyEvent(keyCode, event) }
		if (!result && this is View.OnKeyListener) result = onKey(currentFocus, keyCode, event)
		return result
	}

	private fun installMediaSession() {
		mediaSession = MediaSession(this, "Betterfin").apply {
			setCallback(object : MediaSession.Callback() {
				override fun onPlay() {
					resumeActivePlayback()
				}

				override fun onPause() {
					pauseActivePlayback()
				}
			})
			isActive = true
		}
	}

	private fun updateMediaSession(playing: Boolean) {
		val state = if (playing) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED
		mediaSession?.setPlaybackState(
			PlaybackState.Builder()
				.setActions(PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE or PlaybackState.ACTION_PLAY_PAUSE)
				.setState(state, PlaybackState.PLAYBACK_POSITION_UNKNOWN, 1f)
				.build(),
		)
	}

	private fun pauseActivePlayback() {
		playbackControllerContainer.playbackController?.pause()
		playbackManager.state.pause()
		org.jellyfin.androidtv.betterfin.playback.PlaybackWakeState.setVideoPlaying(false)
	}

	private fun resumeActivePlayback() {
		val controller = playbackControllerContainer.playbackController
		if (controller != null && controller.hasFragment()) {
			controller.play(controller.currentPosition)
		} else {
			playbackManager.state.unpause()
		}
	}

	override fun onDestroy() {
		runCatching { unregisterReceiver(hdmiReceiver) }
		mediaSession?.release()
		mediaSession = null
		super.onDestroy()
	}

	private fun onKeyEvent(keyCode: Int, event: KeyEvent?): Boolean = supportFragmentManager.fragments
		.any { it.onKeyEvent(keyCode, event) }

	override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean =
		onKeyEvent(keyCode, event) || super.onKeyDown(keyCode, event)

	override fun onKeyUp(keyCode: Int, event: KeyEvent?): Boolean =
		onKeyEvent(keyCode, event) || super.onKeyUp(keyCode, event)

	override fun onKeyLongPress(keyCode: Int, event: KeyEvent?): Boolean =
		onKeyEvent(keyCode, event) || super.onKeyUp(keyCode, event)
}

@Composable
private fun LegacyUiContent(
	navigationRepository: NavigationRepository,
) {
	AppBackground()
	AppNavigationHost(
		navigationRepository = navigationRepository,
	)
	if (org.jellyfin.androidtv.BuildConfig.IN_APP_SCREENSAVER) InAppScreensaver()
	MainActivitySettings()
}
