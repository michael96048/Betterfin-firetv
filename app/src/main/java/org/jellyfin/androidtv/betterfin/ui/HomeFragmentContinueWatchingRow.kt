package org.jellyfin.androidtv.betterfin.ui

import android.content.Context
import androidx.leanback.widget.HeaderItem
import androidx.leanback.widget.ListRow
import androidx.leanback.widget.Row
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.auth.repository.SessionRepository
import org.jellyfin.androidtv.betterfin.home.ContinueWatchingRepository
import org.jellyfin.androidtv.betterfin.home.HomeRowSnapshot
import org.jellyfin.androidtv.betterfin.home.HomeSnapshotHydration
import org.jellyfin.androidtv.betterfin.home.HomeSnapshotStore
import org.jellyfin.androidtv.ui.home.HomeFragmentRow
import org.jellyfin.androidtv.ui.itemhandling.BaseItemDtoBaseRowItem
import org.jellyfin.androidtv.ui.presentation.CardPresenter
import org.jellyfin.androidtv.ui.presentation.MutableObjectAdapter
import org.jellyfin.sdk.model.api.BaseItemDto
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

class HomeFragmentContinueWatchingRow(
	private val scope: CoroutineScope,
) : HomeFragmentRow, KoinComponent {
	private val continueWatching by inject<ContinueWatchingRepository>()
	private val snapshots by inject<HomeSnapshotStore>()
	private val sessionRepository by inject<SessionRepository>()
	private var adapter: MutableObjectAdapter<Any>? = null
	private var row: ListRow? = null
	private var rowsAdapter: MutableObjectAdapter<Row>? = null

	override fun addToRowsAdapter(context: Context, cardPresenter: CardPresenter, rowsAdapter: MutableObjectAdapter<Row>) {
		val adapter = MutableObjectAdapter<Any>(cardPresenter)
		val row = ListRow(HeaderItem(context.getString(R.string.lbl_continue_watching)), adapter)
		this.adapter = adapter
		this.row = row
		this.rowsAdapter = rowsAdapter
		rowsAdapter.add(row)
		reload(hydrate = true)
	}

	fun reload(hydrate: Boolean = false) {
		val adapter = adapter ?: return
		val row = row ?: return
		val rowsAdapter = rowsAdapter ?: return
		scope.launch {
			fun show(items: List<BaseItemDto>) {
				adapter.replaceAll(
					items.map { item ->
						BaseItemDtoBaseRowItem(
							item,
							preferParentThumb = false,
							staticHeight = true,
							preferSeriesPoster = item.type == org.jellyfin.sdk.model.api.BaseItemKind.EPISODE,
						)
					},
					areItemsTheSame = { old, new ->
						(old as? BaseItemDtoBaseRowItem)?.baseItem?.id == (new as? BaseItemDtoBaseRowItem)?.baseItem?.id
					},
					areContentsTheSame = { old, new ->
						(old as? BaseItemDtoBaseRowItem)?.baseItem == (new as? BaseItemDtoBaseRowItem)?.baseItem
					},
				)
			}

			val session = sessionRepository.currentSession.value
			if (hydrate && session != null) {
				val hydrated = HomeSnapshotHydration.safeApply(
					continueJson = snapshots.readContinueWatching(session.serverId.toString(), session.userId.toString()),
					recommendedJson = null,
				)
				if (hydrated.continueWatching.isNotEmpty()) show(hydrated.continueWatching)
			}

			val loaded = withContext(Dispatchers.IO) {
				runCatching { continueWatching.loadUnified() }.getOrNull()
			}
			if (loaded?.ok == true) {
				show(loaded.items)
				session?.let {
					snapshots.writeContinueWatching(
						it.serverId.toString(),
						it.userId.toString(),
						HomeRowSnapshot.encode(loaded.items),
					)
				}
			}

			if (adapter.size() == 0) {
				val index = rowsAdapter.indexOf(row)
				if (index >= 0) rowsAdapter.removeAt(index)
			} else if (rowsAdapter.indexOf(row) < 0) {
				rowsAdapter.add(0, row)
			}
		}
	}
}
