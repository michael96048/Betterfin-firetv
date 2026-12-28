package org.jellyfin.androidtv.betterfin.ui

import android.content.Context
import org.jellyfin.androidtv.ui.itemhandling.BaseItemDtoBaseRowItem
import org.jellyfin.androidtv.util.apiclient.JellyfinImage
import org.jellyfin.androidtv.util.apiclient.itemBackdropImages
import org.jellyfin.androidtv.util.apiclient.itemImages
import org.jellyfin.androidtv.util.apiclient.seriesPrimaryImage
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.ImageType
import org.jellyfin.androidtv.constant.ImageType as BaseRowImageType

class RecommendedRowItem(
	item: BaseItemDto,
	private val reason: String,
) : BaseItemDtoBaseRowItem(item) {
	override fun getSubText(context: Context): String? = reason.ifBlank { super.getSubText(context) }

	override fun getImage(imageType: BaseRowImageType): JellyfinImage? {
		val item = baseItem ?: return super.getImage(imageType)
		return item.itemImages[ImageType.PRIMARY]
			?: item.itemImages[ImageType.THUMB]
			?: item.itemBackdropImages.firstOrNull()
			?: item.seriesPrimaryImage
			?: super.getImage(imageType)
	}
}
