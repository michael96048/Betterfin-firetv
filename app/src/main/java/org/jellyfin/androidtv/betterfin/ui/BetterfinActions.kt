package org.jellyfin.androidtv.betterfin.ui

import android.app.AlertDialog
import android.content.Context
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.betterfin.showshuffle.ShowPlaylistRepository
import org.jellyfin.androidtv.betterfin.watch.EpisodeJump
import org.jellyfin.androidtv.betterfin.watch.WatchStateRepository
import org.jellyfin.androidtv.ui.playback.PlaybackLauncher
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.koin.java.KoinJavaComponent.inject
import java.util.UUID

object BetterfinActions {
	@JvmStatic
	fun refreshWatchLaterButton(fragment: Fragment, item: BaseItemDto, button: org.jellyfin.androidtv.ui.TextUnderButton) {
		val repo by inject<org.jellyfin.androidtv.betterfin.watchlater.WatchLaterRepository>(org.jellyfin.androidtv.betterfin.watchlater.WatchLaterRepository::class.java)
		fragment.lifecycleScope.launch {
			val saved = repo.contains(item.id)
			button.setLabel(fragment.getString(if (saved) R.string.lbl_remove_from_watch_later else R.string.lbl_save_to_watch_later))
		}
	}

	@JvmStatic
	fun toggleWatchLater(fragment: Fragment, item: BaseItemDto, button: org.jellyfin.androidtv.ui.TextUnderButton) {
		val repo by inject<org.jellyfin.androidtv.betterfin.watchlater.WatchLaterRepository>(org.jellyfin.androidtv.betterfin.watchlater.WatchLaterRepository::class.java)
		fragment.lifecycleScope.launch {
			val saved = repo.contains(item.id)
			val ok = repo.setSaved(item.id, !saved)
			if (ok) button.setLabel(fragment.getString(if (!saved) R.string.lbl_remove_from_watch_later else R.string.lbl_save_to_watch_later))
			else Toast.makeText(fragment.requireContext(), R.string.msg_playlist_update_failed, Toast.LENGTH_LONG).show()
		}
	}

	@JvmStatic
	fun toggleWatchLater(context: Context, item: BaseItemDto) {
		val repo by inject<org.jellyfin.androidtv.betterfin.watchlater.WatchLaterRepository>(org.jellyfin.androidtv.betterfin.watchlater.WatchLaterRepository::class.java)
		ProcessLifecycleOwner.get().lifecycleScope.launch {
			val saved = repo.contains(item.id)
			val ok = repo.setSaved(item.id, !saved)
			Toast.makeText(
				context,
				if (!ok) R.string.msg_playlist_update_failed
				else if (!saved) R.string.lbl_save_to_watch_later
				else R.string.lbl_remove_from_watch_later,
				Toast.LENGTH_SHORT,
			).show()
		}
	}

	@JvmStatic
	fun addItemToPlaylist(context: Context, item: BaseItemDto) {
		val repo by inject<ShowPlaylistRepository>(ShowPlaylistRepository::class.java)
		ProcessLifecycleOwner.get().lifecycleScope.launch {
			val playlists = repo.listPlaylists().filter {
				it.name?.startsWith(org.jellyfin.androidtv.betterfin.watchlater.WatchLaterNames.SERVER_PLAYLIST) != true
			}
			val labels = playlists.map { it.name ?: context.getString(R.string.lbl_playlists) }.toMutableList()
			labels.add(0, context.getString(R.string.lbl_new_playlist))
			AlertDialog.Builder(context)
				.setTitle(R.string.lbl_add_to_playlist)
				.setItems(labels.toTypedArray()) { _, which ->
					ProcessLifecycleOwner.get().lifecycleScope.launch {
						val playlistId = if (which == 0) {
							repo.createPlaylist(item.name ?: context.getString(R.string.lbl_playlists))
						} else {
							playlists.getOrNull(which - 1)?.id
						}
						if (playlistId == null) {
							Toast.makeText(context, R.string.msg_playlist_update_failed, Toast.LENGTH_LONG).show()
							return@launch
						}
						val ok = repo.addItem(playlistId, item.id)
						Toast.makeText(
							context,
							if (ok) R.string.lbl_add_to_playlist else R.string.msg_playlist_update_failed,
							Toast.LENGTH_LONG,
						).show()
					}
				}
				.setNegativeButton(R.string.lbl_cancel, null)
				.show()
		}
	}

	@JvmStatic
	fun addShowToPlaylist(fragment: Fragment, series: BaseItemDto) {
		addShowToPlaylist(fragment.requireContext(), series)
	}

	@JvmStatic
	fun addShowToPlaylist(context: Context, series: BaseItemDto) {
		val repo by inject<ShowPlaylistRepository>(ShowPlaylistRepository::class.java)
		ProcessLifecycleOwner.get().lifecycleScope.launch {
			val playlists = repo.listPlaylists()
			val labels = playlists.map { it.name ?: context.getString(R.string.lbl_playlists) }.toMutableList()
			labels.add(0, context.getString(R.string.lbl_new_playlist))
			AlertDialog.Builder(context)
				.setTitle(R.string.lbl_add_show_to_playlist)
				.setItems(labels.toTypedArray()) { _, which ->
					ProcessLifecycleOwner.get().lifecycleScope.launch {
						val playlistId = if (which == 0) {
							repo.createPlaylist(series.name ?: context.getString(R.string.lbl_show_playlist))
						} else {
							playlists.getOrNull(which - 1)?.id
						}
						if (playlistId == null) {
							Toast.makeText(context, R.string.msg_playlist_update_failed, Toast.LENGTH_LONG).show()
							return@launch
						}
						val ok = repo.addSeries(playlistId, series.id)
						Toast.makeText(
							context,
							if (ok) R.string.msg_show_added_to_playlist else R.string.msg_playlist_update_failed,
							Toast.LENGTH_LONG,
						).show()
					}
				}
				.setNegativeButton(R.string.lbl_cancel, null)
				.show()
		}
	}

	@JvmStatic
	fun resetSeriesForRewatch(fragment: Fragment, series: BaseItemDto, onDone: Runnable = Runnable {}) {
		resetSeriesForRewatch(fragment.requireContext(), series, onDone)
	}

	@JvmStatic
	@JvmOverloads
	fun resetSeriesForRewatch(context: Context, series: BaseItemDto, onDone: Runnable = Runnable {}) {
		val repo by inject<WatchStateRepository>(WatchStateRepository::class.java)
		AlertDialog.Builder(context)
			.setTitle(R.string.lbl_reset_series_rewatch)
			.setMessage(R.string.msg_reset_series_rewatch)
			.setPositiveButton(R.string.lbl_yes) { _, _ ->
				ProcessLifecycleOwner.get().lifecycleScope.launch {
					val ok = repo.resetSeriesForRewatch(series.id)
					Toast.makeText(
						context,
						if (ok) R.string.msg_series_reset else R.string.msg_playlist_update_failed,
						Toast.LENGTH_LONG,
					).show()
					if (ok) onDone.run()
				}
			}
			.setNegativeButton(R.string.lbl_no, null)
			.show()
	}

	@JvmStatic
	fun confirmRemoveFromContinueWatching(context: Context, item: BaseItemDto, onDone: Runnable) {
		val repo by inject<WatchStateRepository>(WatchStateRepository::class.java)
		AlertDialog.Builder(context)
			.setTitle(R.string.lbl_remove_continue_watching_confirm)
			.setMessage(R.string.msg_remove_continue_watching)
			.setPositiveButton(R.string.lbl_yes) { _, _ ->
				ProcessLifecycleOwner.get().lifecycleScope.launch {
					repo.removeFromContinueWatching(item)
					onDone.run()
				}
			}
			.setNegativeButton(R.string.lbl_no, null)
			.show()
	}

	@JvmStatic
	fun confirmRemoveFromContinueWatchingAndReturnHome(
		fragment: Fragment,
		item: BaseItemDto,
	) {
		val navigationRepository by inject<org.jellyfin.androidtv.ui.navigation.NavigationRepository>(
			org.jellyfin.androidtv.ui.navigation.NavigationRepository::class.java
		)
		val customMessageRepository by inject<org.jellyfin.androidtv.data.repository.CustomMessageRepository>(
			org.jellyfin.androidtv.data.repository.CustomMessageRepository::class.java
		)
		confirmRemoveFromContinueWatching(fragment.requireContext(), item) {
			customMessageRepository.pushMessage(org.jellyfin.androidtv.constant.CustomMessage.RefreshHomeRows)
			navigationRepository.navigate(org.jellyfin.androidtv.ui.navigation.Destinations.home, true)
		}
	}

	@JvmStatic
	fun confirmRemoveFromNextUp(context: Context, item: BaseItemDto, onDone: Runnable) {
		val repo by inject<WatchStateRepository>(WatchStateRepository::class.java)
		AlertDialog.Builder(context)
			.setTitle(R.string.lbl_remove_next_up)
			.setMessage(R.string.msg_remove_next_up)
			.setPositiveButton(R.string.lbl_yes) { _, _ ->
				ProcessLifecycleOwner.get().lifecycleScope.launch {
					repo.removeFromNextUp(item)
					onDone.run()
				}
			}
			.setNegativeButton(R.string.lbl_no, null)
			.show()
	}

	@JvmStatic
	fun maybePromptEpisodeJump(
		context: Context,
		items: List<BaseItemDto>,
		position: Long?,
		replace: Boolean,
		itemsPosition: Int,
		shuffle: Boolean,
		proceed: Runnable,
	) {
		val episode = items.getOrNull(itemsPosition) ?: items.firstOrNull()
		if (episode?.type != BaseItemKind.EPISODE || shuffle) {
			proceed.run()
			return
		}
		val repo by inject<WatchStateRepository>(WatchStateRepository::class.java)
		ProcessLifecycleOwner.get().lifecycleScope.launch {
			val jump = repo.detectJump(episode)
			if (jump == null || !jump.shouldPrompt) {
				proceed.run()
				return@launch
			}
			showJumpDialog(context, episode, jump, proceed)
		}
	}

	private fun showJumpDialog(context: Context, episode: BaseItemDto, jump: EpisodeJump, proceed: Runnable) {
		val repo by inject<WatchStateRepository>(WatchStateRepository::class.java)
		AlertDialog.Builder(context)
			.setTitle(R.string.lbl_episode_jump)
			.setMessage(
				if (jump.direction == "forward") R.string.msg_episode_jump_forward
				else R.string.msg_episode_jump_backward
			)
			.setPositiveButton(R.string.lbl_move_watch_spot) { _, _ ->
				ProcessLifecycleOwner.get().lifecycleScope.launch {
					repo.applyJump(episode, jump)
					proceed.run()
				}
			}
			.setNegativeButton(R.string.lbl_keep_watch_spot) { _, _ -> proceed.run() }
			.setNeutralButton(R.string.lbl_cancel, null)
			.show()
	}

	@JvmStatic
	fun shuffleShows(fragment: Fragment, playlist: BaseItemDto) {
		shuffleShows(fragment.requireContext(), playlist)
	}

	@JvmStatic
	fun shuffleShows(context: Context, playlist: BaseItemDto) {
		val repo by inject<ShowPlaylistRepository>(ShowPlaylistRepository::class.java)
		val launcher by inject<PlaybackLauncher>(PlaybackLauncher::class.java)
		ProcessLifecycleOwner.get().lifecycleScope.launch {
			Toast.makeText(context, R.string.msg_building_show_shuffle, Toast.LENGTH_SHORT).show()
			val queue = repo.buildShuffleQueue(playlist.id)
			if (queue.isEmpty()) {
				Toast.makeText(context, R.string.msg_show_shuffle_empty, Toast.LENGTH_LONG).show()
				return@launch
			}
			val watchStore by inject<org.jellyfin.androidtv.betterfin.shuffle.ShowShuffleWatchStore>(
				org.jellyfin.androidtv.betterfin.shuffle.ShowShuffleWatchStore::class.java,
			)
			val resume = watchStore.shuffleResume(playlist.id.toString())
			val resumeEpisode = resume?.let { point ->
				queue.firstOrNull { it.id.toString().equals(point.episodeId, ignoreCase = true) }
					?: repo.getEpisode(point.episodeId)
			}
			if (resume != null && resumeEpisode != null) {
				android.app.AlertDialog.Builder(context)
					.setTitle(R.string.lbl_resume_shuffle_episode)
					.setPositiveButton(R.string.lbl_resume_shuffle_episode) { _, _ ->
						val resumeQueue = listOf(resumeEpisode) + queue.filterNot { it.id == resumeEpisode.id }
						org.jellyfin.androidtv.betterfin.shuffle.ShowShuffleSession.begin(
							playlist.id.toString(),
							resumeEpisode.id.toString(),
							resume.positionTicks / 10_000L,
						)
						watchStore.rememberActiveShuffle(playlist.id.toString(), resumeEpisode.id.toString())
						launcher.launchInternal(context, resumeQueue, null, false, 0, false, skipJumpPrompt = true, isShowShuffle = true)
					}
					.setNegativeButton(R.string.lbl_start_new_shuffle_episode) { _, _ ->
						watchStore.clearShuffleResume(playlist.id.toString())
						org.jellyfin.androidtv.betterfin.shuffle.ShowShuffleSession.begin(playlist.id.toString())
						launcher.launchInternal(context, queue.filterNot { it.id == resumeEpisode.id }.ifEmpty { queue }, 0, false, 0, false, skipJumpPrompt = true, isShowShuffle = true)
					}
					.show()
					.getButton(android.app.AlertDialog.BUTTON_POSITIVE)
					?.requestFocus()
				return@launch
			}
			org.jellyfin.androidtv.betterfin.shuffle.ShowShuffleSession.begin(playlist.id.toString())
			launcher.launchInternal(context, queue, 0, false, 0, false, skipJumpPrompt = true, isShowShuffle = true)
		}
	}

	@JvmStatic
	fun togglePin(fragment: Fragment, playlist: BaseItemDto) {
		togglePin(fragment.requireContext(), playlist)
	}

	@JvmStatic
	fun togglePin(context: Context, playlist: BaseItemDto) {
		val repo by inject<ShowPlaylistRepository>(ShowPlaylistRepository::class.java)
		ProcessLifecycleOwner.get().lifecycleScope.launch {
			val pinned = repo.isPinned(playlist.id)
			val ok = if (pinned) repo.unpinPlaylist(playlist.id) else repo.pinPlaylist(playlist.id)
			Toast.makeText(
				context,
				when {
					!ok -> R.string.msg_playlist_update_failed
					pinned -> R.string.msg_playlist_unpinned
					else -> R.string.msg_playlist_pinned
				},
				Toast.LENGTH_LONG,
			).show()
		}
	}

	@JvmStatic
	fun removeShowFromPlaylist(fragment: Fragment, playlistId: UUID, series: BaseItemDto, onDone: Runnable) {
		removeFromPlaylist(fragment, playlistId, series, onDone)
	}

	@JvmStatic
	fun removeFromPlaylist(fragment: Fragment, playlistId: UUID, item: BaseItemDto, onDone: Runnable) {
		val repo by inject<ShowPlaylistRepository>(ShowPlaylistRepository::class.java)
		fragment.lifecycleScope.launch {
			val ok = repo.removeFromPlaylist(playlistId, item)
			Toast.makeText(
				fragment.requireContext(),
				if (ok) R.string.msg_removed_from_playlist else R.string.msg_playlist_remove_denied,
				Toast.LENGTH_LONG,
			).show()
			if (ok) onDone.run()
		}
	}
}
