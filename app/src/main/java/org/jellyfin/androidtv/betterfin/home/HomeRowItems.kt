package org.jellyfin.androidtv.betterfin.home

import org.jellyfin.androidtv.ui.presentation.MutableObjectAdapter

object HomeRowItems {
	fun remove(adapter: MutableObjectAdapter<*>?, item: Any): Int {
		if (adapter == null) return -1
		@Suppress("UNCHECKED_CAST")
		val rows = adapter as MutableObjectAdapter<Any>
		val index = rows.indexOf(item)
		if (index < 0) return -1
		rows.removeAt(index)
		return index
	}

	fun restore(adapter: MutableObjectAdapter<*>?, index: Int, item: Any) {
		if (adapter == null || index < 0) return
		@Suppress("UNCHECKED_CAST")
		val rows = adapter as MutableObjectAdapter<Any>
		rows.add(index.coerceAtMost(rows.size()), item)
	}

	fun neighborIndex(removedIndex: Int, sizeAfterRemoval: Int): Int {
		if (sizeAfterRemoval <= 0 || removedIndex < 0) return -1
		return removedIndex.coerceAtMost(sizeAfterRemoval - 1)
	}
}
