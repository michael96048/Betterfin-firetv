package org.jellyfin.androidtv.betterfin.ui

import android.content.Context
import org.jellyfin.androidtv.ui.itemhandling.BaseItemDtoBaseRowItem
import org.jellyfin.sdk.model.api.BaseItemDto

class RecommendedRowItem(
	item: BaseItemDto,
	private val reason: String,
) : BaseItemDtoBaseRowItem(item) {
	override fun getSubText(context: Context): String? = reason.ifBlank { super.getSubText(context) }
}
