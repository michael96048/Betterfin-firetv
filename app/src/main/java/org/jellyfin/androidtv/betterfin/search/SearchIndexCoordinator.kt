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
					index.clearAll()
					lastSessionKey = null
					return@collectLatest
				}
				val key = "${session.serverId}|${session.userId}"
				val switched = lastSessionKey != null && lastSessionKey != key
				lastSessionKey = key
				runCatching { syncIndex(session.serverId.toString(), session.userId.toString(), forceFull = switched) }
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
