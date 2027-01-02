package org.jellyfin.androidtv.betterfin.search

import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.jellyfin.androidtv.auth.repository.SessionRepository
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.api.sockets.subscribe
import org.jellyfin.sdk.model.api.LibraryChangedMessage
import timber.log.Timber

class SearchIndexCoordinator(
	private val sessionRepository: SessionRepository,
	private val api: ApiClient,
	private val index: SearchIndexRepository,
) : DefaultLifecycleObserver {
	private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
	private var libraryJob: Job? = null
	private var lastSessionKey: String? = null
	private var noticeId = 0L
	private val _librarySetup = MutableStateFlow<SearchIndexSetupNotice?>(null)
	val librarySetup: StateFlow<SearchIndexSetupNotice?> = _librarySetup.asStateFlow()

	fun start() {
		ProcessLifecycleOwner.get().lifecycle.addObserver(this)
		scope.launch {
			sessionRepository.currentSession.collectLatest { session ->
				libraryJob?.cancel()
				if (session == null) {
					// Startup and Who's watching briefly clear the session. Keep the saved index.
					SearchIndexSession.shouldClearSavedIndex(
						transientNullSession = true,
						explicitSignOut = false,
						userOrServerChanged = false,
					)
					return@collectLatest
				}
				val key = SearchIndexSession.sessionKey(session.serverId.toString(), session.userId.toString())
				val switched = SearchIndexSession.switchedUser(lastSessionKey, key)
				if (switched) clearKey(lastSessionKey)
				lastSessionKey = key
				runCatching { syncIndex(session.serverId.toString(), session.userId.toString(), forceFull = false) }
					.onFailure { error ->
						if (error is CancellationException && !isActive) throw error
						if (error !is CancellationException) Timber.w(error, "Search index sync failed")
					}
				libraryJob = scope.launch {
					api.webSocket.subscribe<LibraryChangedMessage>().collect { message ->
						val data = message.data ?: return@collect
						runCatching {
							index.applyLibraryChange(
								session.serverId.toString(),
								session.userId.toString(),
								addedOrUpdated = data.itemsAdded.orEmpty() + data.itemsUpdated.orEmpty(),
								removed = data.itemsRemoved.orEmpty(),
							)
						}.onFailure { error ->
							if (error is CancellationException) throw error
							Timber.w(error, "Search index library update failed")
						}
					}
				}
			}
		}
	}

	fun clearSignedOutUser(serverId: String, userId: String) {
		index.clearUser(serverId, userId)
		if (lastSessionKey == SearchIndexSession.sessionKey(serverId, userId)) lastSessionKey = null
	}

	suspend fun rebuildCurrent() {
		val session = sessionRepository.currentSession.value ?: return
		index.clearAndRebuild(session.serverId.toString(), session.userId.toString()) { kind ->
			if (!kind.showsBanner) return@clearAndRebuild
			noticeId += 1
			_librarySetup.value = SearchIndexSetupNotice(noticeId, kind)
		}
	}

	private fun clearKey(key: String?) {
		val parts = key?.split('|') ?: return
		if (parts.size != 2) return
		index.clearUser(parts[0], parts[1])
	}

	private suspend fun syncIndex(serverId: String, userId: String, forceFull: Boolean) {
		index.sync(serverId, userId, forceFull) { kind ->
			if (!kind.showsBanner) return@sync
			noticeId += 1
			_librarySetup.value = SearchIndexSetupNotice(noticeId, kind)
		}
	}

	override fun onResume(owner: LifecycleOwner) {
		val session = sessionRepository.currentSession.value ?: return
		scope.launch {
			runCatching {
				syncIndex(session.serverId.toString(), session.userId.toString(), forceFull = false)
			}.onFailure { error ->
				if (error is CancellationException && !isActive) throw error
				if (error !is CancellationException) Timber.w(error, "Search index resume sync failed")
			}
		}
	}
}
