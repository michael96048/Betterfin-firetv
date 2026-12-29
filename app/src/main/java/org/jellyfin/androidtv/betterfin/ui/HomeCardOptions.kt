package org.jellyfin.androidtv.betterfin.ui

import android.app.AlertDialog
import android.widget.Toast
import androidx.fragment.app.FragmentActivity
import androidx.leanback.widget.ArrayObjectAdapter
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.auth.repository.SessionRepository
import org.jellyfin.androidtv.betterfin.home.ContinueWatchingRepository
import org.jellyfin.androidtv.betterfin.home.HomeRowSnapshot
import org.jellyfin.androidtv.betterfin.home.HomeSnapshotStore
import org.jellyfin.androidtv.data.repository.ItemMutationRepository
import org.jellyfin.androidtv.ui.itemhandling.BaseRowItem
import org.jellyfin.sdk.model.api.BaseItemDto
import org.koin.java.KoinJavaComponent.inject

object HomeCardOptions {
	fun show(
		activity: FragmentActivity,
		rowItem: BaseRowItem,
		adapter: ArrayObjectAdapter?,
		continueWatchingRow: Boolean,
	) {
		val item = rowItem.baseItem ?: return
		val labels = mutableListOf<String>()
		val played = item.userData?.played == true
		labels += activity.getString(if (played) R.string.lbl_mark_unwatched else R.string.lbl_mark_watched)
		if (continueWatchingRow) {
			labels += activity.getString(R.string.lbl_remove_continue_watching)
		}

		AlertDialog.Builder(activity)
			.setTitle(item.name ?: activity.getString(R.string.lbl_other_options))
			.setItems(labels.toTypedArray()) { _, which ->
				when (labels[which]) {
					activity.getString(R.string.lbl_remove_continue_watching) -> confirmRemove(activity, item, rowItem, adapter)
					else -> markPlayed(activity, item, rowItem, adapter, played = !played, continueWatchingRow)
				}
			}
			.show()
	}

	private fun confirmRemove(
		activity: FragmentActivity,
		item: BaseItemDto,
		rowItem: BaseRowItem,
		adapter: ArrayObjectAdapter?,
	) {
		AlertDialog.Builder(activity)
			.setTitle(R.string.lbl_remove_continue_watching_confirm)
			.setMessage(R.string.msg_remove_continue_watching)
			.setPositiveButton(R.string.lbl_yes) { _, _ ->
				val index = adapter?.indexOf(rowItem) ?: -1
				if (index >= 0) adapter?.removeItems(index, 1)
				persistContinueSnapshot(adapter)
				activity.lifecycleScope.launch {
					val repo by inject<ContinueWatchingRepository>(ContinueWatchingRepository::class.java)
					val ok = repo.removeWithoutMarkingWatched(item)
					if (!ok) {
						if (index >= 0) adapter?.add(index, rowItem)
						persistContinueSnapshot(adapter)
						Toast.makeText(activity, R.string.msg_remove_continue_watching_failed, Toast.LENGTH_LONG).show()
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
		adapter: ArrayObjectAdapter?,
		played: Boolean,
		continueWatchingRow: Boolean,
	) {
		val index = adapter?.indexOf(rowItem) ?: -1
		if (played && continueWatchingRow && index >= 0) adapter?.removeItems(index, 1)
		persistContinueSnapshot(adapter)
		activity.lifecycleScope.launch {
			val mutations by inject<ItemMutationRepository>(ItemMutationRepository::class.java)
			val ok = runCatching { mutations.setPlayed(item.id, played) }.isSuccess
			if (!ok) {
				if (played && continueWatchingRow && index >= 0) adapter?.add(index, rowItem)
				persistContinueSnapshot(adapter)
				Toast.makeText(activity, R.string.msg_mark_watched_failed, Toast.LENGTH_LONG).show()
			}
		}
	}

	private fun persistContinueSnapshot(adapter: ArrayObjectAdapter?) {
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
}
