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
import org.jellyfin.androidtv.betterfin.watchlater.WatchLaterRepository
import org.jellyfin.androidtv.ui.home.HomeFragmentRow
import org.jellyfin.androidtv.ui.itemhandling.BaseItemDtoBaseRowItem
import org.jellyfin.androidtv.ui.presentation.CardPresenter
import org.jellyfin.androidtv.ui.presentation.MutableObjectAdapter
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

class HomeFragmentWatchLaterRow(
	private val scope: CoroutineScope,
) : HomeFragmentRow, KoinComponent {
	private val watchLater by inject<WatchLaterRepository>()

	override fun addToRowsAdapter(context: Context, cardPresenter: CardPresenter, rowsAdapter: MutableObjectAdapter<Row>) {
		val adapter = MutableObjectAdapter<Any>(cardPresenter)
		val row = ListRow(HeaderItem(context.getString(R.string.lbl_watch_later)), adapter)
		rowsAdapter.add(row)
		scope.launch {
			val items = withContext(Dispatchers.IO) { watchLater.items() }
			adapter.replaceAll(items.map { BaseItemDtoBaseRowItem(it) })
		}
	}
}
