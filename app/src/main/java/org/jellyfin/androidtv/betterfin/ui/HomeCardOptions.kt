package org.jellyfin.androidtv.betterfin.ui

import android.app.AlertDialog
import android.widget.Toast
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.auth.repository.SessionRepository
import org.jellyfin.androidtv.betterfin.home.ContinueWatchingRepository
import org.jellyfin.androidtv.betterfin.home.HomeRowItems
import org.jellyfin.androidtv.betterfin.home.HomeRowSnapshot
import org.jellyfin.androidtv.betterfin.home.HomeSnapshotStore
import org.jellyfin.androidtv.betterfin.watchlater.WatchLaterRepository
import org.jellyfin.androidtv.constant.CustomMessage
import org.jellyfin.androidtv.data.repository.CustomMessageRepository
import org.jellyfin.androidtv.data.repository.ItemMutationRepository
import org.jellyfin.androidtv.ui.itemhandling.BaseRowItem
import org.jellyfin.androidtv.ui.presentation.MutableObjectAdapter
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.koin.java.KoinJavaComponent.inject

object HomeCardOptions {
	fun show(
		activity: FragmentActivity,
		rowItem: BaseRowItem,
		adapter: MutableObjectAdapter<*>?,
		continueWatchingRow: Boolean,
	) {
		val item = rowItem.baseItem ?: return
		activity.lifecycleScope.launch {
			val watchLater by inject<WatchLaterRepository>(WatchLaterRepository::class.java)
			val saved = runCatching { watchLater.contains(item.id) }.getOrDefault(false)
			showMenu(activity, item, rowItem, adapter, continueWatchingRow, saved)
		}
	}

	private fun showMenu(
		activity: FragmentActivity,
		item: BaseItemDto,
		rowItem: BaseRowItem,
		adapter: MutableObjectAdapter<*>?,
		continueWatchingRow: Boolean,
		savedToWatchLater: Boolean,
	) {
		val labels = mutableListOf<String>()
		val played = item.userData?.played == true
		labels += activity.getString(if (played) R.string.lbl_mark_unwatched else R.string.lbl_mark_watched)
		if (continueWatchingRow) {
			labels += activity.getString(R.string.lbl_remove_continue_watching)
		}
		if (canOfferWatchLater(item)) {
			labels += activity.getString(
				if (savedToWatchLater) R.string.lbl_remove_from_watch_later else R.string.lbl_save_to_watch_later,
			)
		}
		if (canOfferPlaylist(item)) {
			labels += activity.getString(R.string.lbl_add_to_playlist)
		}

		AlertDialog.Builder(activity)
			.setTitle(item.name ?: activity.getString(R.string.lbl_other_options))
			.setItems(labels.toTypedArray()) { _, which ->
				when (labels[which]) {
					activity.getString(R.string.lbl_remove_continue_watching) -> confirmRemove(activity, item, rowItem, adapter)
					activity.getString(R.string.lbl_save_to_watch_later),
					activity.getString(R.string.lbl_remove_from_watch_later),
					-> BetterfinActions.toggleWatchLater(activity, item)
					activity.getString(R.string.lbl_add_to_playlist) -> BetterfinActions.addItemToPlaylist(activity, item)
					else -> markPlayed(activity, item, rowItem, adapter, played = !played, continueWatchingRow)
				}
			}
			.show()
	}

	private fun canOfferWatchLater(item: BaseItemDto): Boolean = item.type in setOf(
		BaseItemKind.MOVIE,
		BaseItemKind.EPISODE,
		BaseItemKind.SERIES,
		BaseItemKind.SEASON,
		BaseItemKind.VIDEO,
		BaseItemKind.MUSIC_VIDEO,
		BaseItemKind.BOX_SET,
	)

	private fun canOfferPlaylist(item: BaseItemDto): Boolean = item.type !in setOf(
		BaseItemKind.COLLECTION_FOLDER,
		BaseItemKind.USER_VIEW,
		BaseItemKind.PLAYLIST,
	)

	private fun confirmRemove(
		activity: FragmentActivity,
		item: BaseItemDto,
		rowItem: BaseRowItem,
		adapter: MutableObjectAdapter<*>?,
	) {
		AlertDialog.Builder(activity)
			.setTitle(R.string.lbl_remove_continue_watching_confirm)
			.setMessage(R.string.msg_remove_continue_watching)
			.setPositiveButton(R.string.lbl_yes) { _, _ ->
				val index = HomeRowItems.remove(adapter, rowItem)
				persistContinueSnapshot(adapter)
				activity.lifecycleScope.launch {
					val repo by inject<ContinueWatchingRepository>(ContinueWatchingRepository::class.java)
					val ok = repo.removeWithoutMarkingWatched(item)
					if (!ok) {
						HomeRowItems.restore(adapter, index, rowItem)
						persistContinueSnapshot(adapter)
						Toast.makeText(activity, R.string.msg_remove_continue_watching_failed, Toast.LENGTH_LONG).show()
					} else {
						refreshHomeRows()
					}
				}
			}
			.setNegativeButton(R.string.lbl_no, null)
			.show()
	}

	private fun markPlayed(
		activity: FragmentActivity,
		item: BaseItemDto,
		rowItem: BaseRowItem,
		adapter: MutableObjectAdapter<*>?,
		played: Boolean,
		continueWatchingRow: Boolean,
	) {
		val index = if (played && continueWatchingRow) HomeRowItems.remove(adapter, rowItem) else -1
		persistContinueSnapshot(adapter)
		activity.lifecycleScope.launch {
			val mutations by inject<ItemMutationRepository>(ItemMutationRepository::class.java)
			val ok = runCatching { mutations.setPlayed(item.id, played) }.isSuccess
			if (!ok) {
				if (played && continueWatchingRow) HomeRowItems.restore(adapter, index, rowItem)
				persistContinueSnapshot(adapter)
				Toast.makeText(activity, R.string.msg_mark_watched_failed, Toast.LENGTH_LONG).show()
			} else if (continueWatchingRow) {
				refreshHomeRows()
			}
		}
	}

	private fun persistContinueSnapshot(adapter: MutableObjectAdapter<*>?) {
		if (adapter == null) return
		val session by inject<SessionRepository>(SessionRepository::class.java)
		val snapshots by inject<HomeSnapshotStore>(HomeSnapshotStore::class.java)
		val current = session.currentSession.value ?: return
		val items = buildList {
			for (i in 0 until adapter.size()) {
				val row = adapter.get(i) as? BaseRowItem ?: continue
				row.baseItem?.let { add(it) }
			}
		}
		snapshots.writeContinueWatching(
			current.serverId.toString(),
			current.userId.toString(),
			HomeRowSnapshot.encode(items),
		)
	}

	private fun refreshHomeRows() {
		val messages by inject<CustomMessageRepository>(CustomMessageRepository::class.java)
		messages.pushMessage(CustomMessage.RefreshHomeRows)
	}
}
