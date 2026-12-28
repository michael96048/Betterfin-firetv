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
import org.jellyfin.androidtv.betterfin.recommendations.RecommendationRepository
import org.jellyfin.androidtv.betterfin.showshuffle.ShowPlaylistRepository
import org.jellyfin.androidtv.ui.home.HomeFragmentRow
import org.jellyfin.androidtv.ui.itemhandling.BaseItemDtoBaseRowItem
import org.jellyfin.androidtv.ui.presentation.CardPresenter
import org.jellyfin.androidtv.ui.presentation.MutableObjectAdapter
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

class HomeFragmentRecommendedRow(
	private val scope: CoroutineScope,
) : HomeFragmentRow, KoinComponent {
	private val recommendations by inject<RecommendationRepository>()

	override fun addToRowsAdapter(context: Context, cardPresenter: CardPresenter, rowsAdapter: MutableObjectAdapter<Row>) {
		val adapter = MutableObjectAdapter<Any>(cardPresenter)
		val row = ListRow(HeaderItem(context.getString(R.string.lbl_recommended_for_you)), adapter)
		rowsAdapter.add(row)

		scope.launch {
			fun show(items: List<org.jellyfin.androidtv.betterfin.recommendations.RecommendedItem>) {
				adapter.replaceAll(
					items.map { RecommendedRowItem(it.item, it.reason) },
					areItemsTheSame = { old, new ->
						(old as? RecommendedRowItem)?.baseItem?.id == (new as? RecommendedRowItem)?.baseItem?.id
					},
					areContentsTheSame = { old, new ->
						val previous = old as? RecommendedRowItem
						val next = new as? RecommendedRowItem
						previous?.baseItem?.id == next?.baseItem?.id && previous?.getSubText(context) == next?.getSubText(context)
					},
				)
			}

			val cached = withContext(Dispatchers.IO) {
				recommendations.applyQualityUpgradePins(recommendations.loadCachedRecommendations())
			}
			if (cached.isNotEmpty()) show(cached)

			var latest = cached
			withContext(Dispatchers.IO) {
				recommendations.loadRecommendationsProgressively { result ->
					latest = recommendations.applyQualityUpgradePins(result.items)
					withContext(Dispatchers.Main) {
						if (latest.isNotEmpty()) show(latest)
					}
				}
			}
			if (latest.isEmpty()) {
				val index = rowsAdapter.indexOf(row)
				if (index >= 0) rowsAdapter.removeAt(index)
			}
		}
	}
}

class HomeFragmentPinnedPlaylistsRow(
	private val scope: CoroutineScope,
) : HomeFragmentRow, KoinComponent {
	private val showPlaylists by inject<ShowPlaylistRepository>()

	override fun addToRowsAdapter(context: Context, cardPresenter: CardPresenter, rowsAdapter: MutableObjectAdapter<Row>) {
		val adapter = MutableObjectAdapter<Any>(cardPresenter)
		val row = ListRow(HeaderItem(context.getString(R.string.lbl_pinned_show_playlists)), adapter)
		rowsAdapter.add(row)

		scope.launch {
			val items = withContext(Dispatchers.IO) { showPlaylists.loadPinnedPlaylists() }
			adapter.clear()
			items.forEach { adapter.add(BaseItemDtoBaseRowItem(it)) }
			if (items.isEmpty()) {
				val index = rowsAdapter.indexOf(row)
				if (index >= 0) rowsAdapter.removeAt(index)
			}
		}
	}
}
