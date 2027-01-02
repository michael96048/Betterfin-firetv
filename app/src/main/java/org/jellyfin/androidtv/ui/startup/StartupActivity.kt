package org.jellyfin.androidtv.ui.startup

import android.Manifest
import android.app.SearchManager
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.isVisible
import androidx.fragment.app.FragmentActivity
import androidx.fragment.app.add
import androidx.fragment.app.commit
import androidx.fragment.app.replace
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.lifecycle.flowWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.work.WorkManager
import androidx.work.await
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.auth.repository.SessionRepository
import org.jellyfin.androidtv.auth.repository.SessionRepositoryState
import org.jellyfin.androidtv.auth.repository.UserRepository
import org.jellyfin.androidtv.data.eventhandling.SocketHandler
import org.jellyfin.androidtv.databinding.ActivityStartupBinding
import org.jellyfin.androidtv.integration.LeanbackChannelWorker
import org.jellyfin.androidtv.ui.background.AppBackground
import org.jellyfin.androidtv.ui.browsing.MainActivity
import org.jellyfin.androidtv.ui.itemhandling.ItemLauncherHelper
import org.jellyfin.androidtv.ui.navigation.Destinations
import org.jellyfin.androidtv.ui.navigation.NavigationRepository
import org.jellyfin.androidtv.ui.playback.MediaManager
import org.jellyfin.androidtv.ui.startup.fragment.SelectServerFragment
import org.jellyfin.androidtv.ui.startup.fragment.SplashFragment
import org.jellyfin.androidtv.ui.startup.fragment.StartupToolbarFragment
import org.jellyfin.androidtv.util.applyTheme
import org.jellyfin.androidtv.util.createBundle
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.api.client.extensions.userLibraryApi
import org.jellyfin.sdk.model.serializer.toUUIDOrNull
import org.koin.android.ext.android.inject
import org.koin.androidx.viewmodel.ext.android.viewModel
import timber.log.Timber
import java.util.UUID

class StartupActivity : FragmentActivity(), org.jellyfin.androidtv.betterfin.ui.WhoWatchingHost, org.jellyfin.androidtv.betterfin.ui.UnlockBetterfinHost {
	companion object {
		const val EXTRA_ITEM_ID = "ItemId"
		const val EXTRA_ITEM_IS_USER_VIEW = "ItemIsUserView"
		const val EXTRA_HIDE_SPLASH = "HideSplash"
	}

	private val startupViewModel: StartupViewModel by viewModel()
	private val api: ApiClient by inject()
	private val mediaManager: MediaManager by inject()
	private val sessionRepository: SessionRepository by inject()
	private val userRepository: UserRepository by inject()
	private val navigationRepository: NavigationRepository by inject()
	private val workManager: WorkManager by inject()
	private val socketListener: SocketHandler by inject()
	private val trialRepository: org.jellyfin.androidtv.betterfin.trial.TrialRepository by inject()
	private val lifetimeStore: org.jellyfin.androidtv.betterfin.trial.LifetimeStore by inject()
	private val whoWatchingStore: org.jellyfin.androidtv.betterfin.profile.WhoWatchingStore by inject()
	private val autoSignInStore: org.jellyfin.androidtv.betterfin.profile.AutoSignInStore by inject()
	private val serverUserRepository: org.jellyfin.androidtv.auth.repository.ServerUserRepository by inject()
	private val serverRepository: org.jellyfin.androidtv.auth.repository.ServerRepository by inject()
	private val authenticationRepository: org.jellyfin.androidtv.auth.repository.AuthenticationRepository by inject()
	private var whoWatchingCompleted = false
	private var trialGateCompleted = false

	private lateinit var binding: ActivityStartupBinding

	private val networkPermissionsRequester = registerForActivityResult(
		ActivityResultContracts.RequestMultiplePermissions()
	) { grants ->
		val anyRejected = grants.any { !it.value }

		if (anyRejected) {
			// Permission denied, exit the app.
			Toast.makeText(this, R.string.no_network_permissions, Toast.LENGTH_LONG).show()
			finish()
		} else {
			onPermissionsGranted()
		}
	}

	override fun onCreate(savedInstanceState: Bundle?) {
		applyTheme()

		super.onCreate(savedInstanceState)

		binding = ActivityStartupBinding.inflate(layoutInflater)
		binding.background.setContent { AppBackground() }
		binding.screensaver.isVisible = false
		setContentView(binding.root)
		installRemoteKeyTranslation()
		org.jellyfin.androidtv.betterfin.trial.DebugPurchaseHooks.apply(
			this,
			intent,
			trialRepository,
			lifetimeStore,
		)

		if (!intent.getBooleanExtra(EXTRA_HIDE_SPLASH, false)) showSplash()

		// Ensure basic permissions
		networkPermissionsRequester.launch(arrayOf(Manifest.permission.INTERNET, Manifest.permission.ACCESS_NETWORK_STATE))
	}

	override fun onResume() {
		super.onResume()

		applyTheme()
	}

	private fun installRemoteKeyTranslation() {
		if (!org.jellyfin.androidtv.BuildConfig.SHIELD_TUNING) return
		val previous = window.callback
		window.callback = object : android.view.Window.Callback by previous {
			override fun dispatchKeyEvent(event: android.view.KeyEvent): Boolean {
				return previous.dispatchKeyEvent(org.jellyfin.androidtv.betterfin.shield.TvRemoteKeys.translated(event))
			}
		}
	}

	private fun onPermissionsGranted() = sessionRepository.state
		.flowWithLifecycle(lifecycle, Lifecycle.State.RESUMED)
		.filter { it == SessionRepositoryState.READY }
		.map { sessionRepository.currentSession.value }
		.distinctUntilChanged()
		.onEach { session ->
			if (session != null) {
				Timber.i("Found a session in the session repository, waiting for the currentUser in the application class.")

				showSplash()

				val currentUser = userRepository.currentUser.first { it != null }
				Timber.i("CurrentUser changed to ${currentUser?.id} while waiting for startup.")

				lifecycleScope.launch {
					when (trialRepository.refreshStatus()) {
						org.jellyfin.androidtv.betterfin.trial.TrialAccess.Expired -> {
							lifetimeStore.awaitStoreAvailability()
							val showUnlockGate = lifetimeStore.trialGateEnabled &&
								!trialGateCompleted &&
								!trialRepository.isLocallyUnlocked()
							if (showUnlockGate) {
								showUnlockGate()
								return@launch
							}
						}
						else -> trialGateCompleted = true
					}
					routeAfterServersLoaded(hasSession = true)
				}
			} else {
				// Clear audio queue in case left over from last run
				mediaManager.clearAudioQueue()
				lifecycleScope.launch { routeAfterServersLoaded(hasSession = false) }
			}
		}.launchIn(lifecycleScope)

	private suspend fun openNextActivity() {
		val itemId = when {
			intent.action == Intent.ACTION_VIEW && intent.data != null -> intent.data.toString()
			else -> intent.getStringExtra(EXTRA_ITEM_ID)
		}?.toUUIDOrNull()
		val itemIsUserView = intent.getBooleanExtra(EXTRA_ITEM_IS_USER_VIEW, false)

		Timber.i("Determining next activity (action=${intent.action}, itemId=$itemId, itemIsUserView=$itemIsUserView)")

		// Update background worker
		with(ProcessLifecycleOwner.get().lifecycleScope) {
			launch {
				// Cancel all current workers
				workManager.cancelAllWork().await()

				// Recreate periodic workers
				LeanbackChannelWorker.enqueue(workManager)
			}

			// Update WebSockets
			launch { socketListener.updateSession() }
		}

		// Create destination
		val destination = when {
			// Search is requested
			intent.action == Intent.ACTION_SEARCH -> Destinations.search(
				query = intent.getStringExtra(SearchManager.QUERY)
			)
			// User view item is requested
			itemId != null && itemIsUserView -> runCatching {
				val item = withContext(Dispatchers.IO) {
					api.userLibraryApi.getItem(itemId = itemId).content
				}
				ItemLauncherHelper.getUserViewDestination(item)
			}.onFailure { throwable ->
				Timber.w(throwable, "Failed to retrieve item $itemId from server.")
			}.getOrNull()
			// Other item is requested
			itemId != null -> Destinations.itemDetails(itemId)
			// No destination requested, use default
			else -> null
		}

		navigationRepository.reset(destination, true)

		val intent = Intent(this, MainActivity::class.java)
		// Clear navigation history
		intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_TASK_ON_HOME)
		Timber.i("Opening next activity $intent")
		startActivity(intent)
		finishAfterTransition()
	}

	// Fragment switching
	private fun showSplash() {
		// Prevent progress bar flashing
		if (supportFragmentManager.findFragmentById(R.id.content_view) is SplashFragment) return

		supportFragmentManager.commit {
			replace<SplashFragment>(R.id.content_view)
		}
	}

	private fun showCredentialLogin(id: UUID) = supportFragmentManager.commit {
		replace<StartupToolbarFragment>(R.id.content_view)
		add<org.jellyfin.androidtv.ui.startup.fragment.UserLoginFragment>(
			R.id.content_view,
			null,
			createBundle {
				putString(org.jellyfin.androidtv.ui.startup.fragment.UserLoginFragment.ARG_SERVER_ID, id.toString())
				putBoolean(org.jellyfin.androidtv.ui.startup.fragment.UserLoginFragment.ARG_SKIP_QUICKCONNECT, true)
			},
		)
	}

	private suspend fun storedUserCount(): Int {
		serverRepository.loadStoredServers()
		return serverRepository.storedServers.value.sumOf { serverUserRepository.getStoredServerUsers(it).size }
	}

	private suspend fun routeAfterServersLoaded(hasSession: Boolean) {
		if (!whoWatchingCompleted && tryAutoSignIn(hasSession)) return
		val destination = org.jellyfin.androidtv.betterfin.profile.WhoWatchingSignIn.coldLaunchDestination(
			enabled = whoWatchingStore.isEnabled(),
			storedUserCount = storedUserCount(),
			hasSession = hasSession,
			completed = whoWatchingCompleted,
		)
		when (destination) {
			org.jellyfin.androidtv.betterfin.profile.StartupDestination.WHO_WATCHING -> {
				holdSavedSessionForWhoWatching()
				showWhoWatching()
			}
			org.jellyfin.androidtv.betterfin.profile.StartupDestination.HOME -> openNextActivity()
			org.jellyfin.androidtv.betterfin.profile.StartupDestination.SERVER_SETUP -> {
				val server = startupViewModel.getLastServer()
				if (server != null) showCredentialLogin(server.id)
				else showServerSelection()
			}
		}
	}

	private suspend fun tryAutoSignIn(hasSession: Boolean): Boolean {
		serverRepository.loadStoredServers()
		val session = sessionRepository.currentSession.value
		val server = session?.let { current ->
			serverRepository.storedServers.value.firstOrNull { it.id == current.serverId }
		} ?: startupViewModel.getLastServer() ?: return false
		val userId = autoSignInStore.userId(server.id.toString()) ?: return false
		val user = serverUserRepository.getStoredServerUsers(server).firstOrNull { it.id.toString().equals(userId, ignoreCase = true) }
		if (user == null) {
			autoSignInStore.clear(server.id.toString())
			return false
		}
		if (hasSession && session?.userId == user.id) {
			whoWatchingCompleted = true
			openNextActivity()
			return true
		}
		var signedIn = false
		authenticationRepository.authenticate(server, org.jellyfin.androidtv.auth.model.AutomaticAuthenticateMethod(user)).collect { state ->
			if (state is org.jellyfin.androidtv.auth.model.AuthenticatedState) signedIn = true
		}
		if (!signedIn) return false
		whoWatchingCompleted = true
		openNextActivity()
		return true
	}

	private fun holdSavedSessionForWhoWatching() {
		if (sessionRepository.currentSession.value != null) sessionRepository.destroyCurrentSession()
	}

	private fun showWhoWatching() = supportFragmentManager.commit {
		replace<org.jellyfin.androidtv.betterfin.ui.WhoWatchingFragment>(R.id.content_view)
	}

	private fun showUnlockGate() = supportFragmentManager.commit {
		replace<org.jellyfin.androidtv.betterfin.ui.UnlockBetterfinFragment>(R.id.content_view)
	}

	override fun onWhoWatchingProfileChosen(user: org.jellyfin.androidtv.auth.model.PrivateUser) {
		whoWatchingCompleted = true
		lifecycleScope.launch {
			val server = serverRepository.storedServers.value.firstOrNull { it.id == user.serverId } ?: return@launch
			authenticationRepository.authenticate(server, org.jellyfin.androidtv.auth.model.AutomaticAuthenticateMethod(user)).collect { state ->
				if (state is org.jellyfin.androidtv.auth.model.AuthenticatedState) {
					openNextActivity()
				}
			}
		}
	}

	override fun onWhoWatchingAddProfile() {
		whoWatchingCompleted = true
		showServerSelection(credentialLogin = true)
	}

	override fun onWhoWatchingChangePicture(user: org.jellyfin.androidtv.auth.model.PrivateUser) {
		supportFragmentManager.commit {
			replace<org.jellyfin.androidtv.betterfin.ui.ProfilePicturePickerFragment>(
				R.id.content_view,
				null,
				org.jellyfin.androidtv.util.createBundle {
					putString(org.jellyfin.androidtv.betterfin.ui.ProfilePicturePickerFragment.ARG_USER_ID, user.id.toString())
				},
			)
			addToBackStack(null)
		}
	}

	override fun onBetterfinUnlocked() {
		trialGateCompleted = true
		lifecycleScope.launch {
			routeAfterServersLoaded(hasSession = sessionRepository.currentSession.value != null)
		}
	}

	private fun showServerSelection(credentialLogin: Boolean = false) = supportFragmentManager.commit {
		replace<StartupToolbarFragment>(R.id.content_view)
		add<SelectServerFragment>(
			R.id.content_view,
			null,
			createBundle {
				putBoolean(SelectServerFragment.ARG_CREDENTIAL_LOGIN, credentialLogin)
			},
		)
		if (credentialLogin) addToBackStack(null)
	}

	override fun onNewIntent(intent: Intent) {
		super.onNewIntent(intent)
		setIntent(intent)
	}
}
