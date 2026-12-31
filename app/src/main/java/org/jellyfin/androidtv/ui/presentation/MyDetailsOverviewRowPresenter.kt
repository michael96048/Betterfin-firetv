package org.jellyfin.androidtv.ui.presentation

import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.leanback.widget.RowPresenter
import org.jellyfin.androidtv.betterfin.DetailsHeaderImage
import org.jellyfin.androidtv.ui.DetailRowView
import org.jellyfin.androidtv.ui.itemdetail.MyDetailsOverviewRow
import org.jellyfin.androidtv.util.InfoLayoutHelper
import org.jellyfin.androidtv.util.MarkdownRenderer
import org.jellyfin.sdk.model.api.BaseItemKind

class MyDetailsOverviewRowPresenter(
	private val markdownRenderer: MarkdownRenderer,
) : RowPresenter() {
	class ViewHolder(
		private val detailRowView: DetailRowView,
		private val markdownRenderer: MarkdownRenderer,
	) : RowPresenter.ViewHolder(detailRowView) {
		private val binding get() = detailRowView.binding

		fun setItem(row: MyDetailsOverviewRow) {
			setTitle(org.jellyfin.androidtv.betterfin.watchlater.WatchLaterNames.displayName(row.item.name))

			InfoLayoutHelper.addInfoRow(view.context, row.item, row.item.mediaSources?.getOrNull(row.selectedMediaSourceIndex), binding.fdMainInfoRow, false)
			binding.fdGenreRow.text = row.item.genres?.joinToString(" / ")
			val lowQuality = row.item.type == BaseItemKind.MOVIE &&
				org.jellyfin.androidtv.betterfin.quality.LowQualityDetector.isLowQualityCamMovie(row.item)
			binding.fdLowQualityBanner.isVisible = lowQuality
			binding.fdLowQualityBanner.text = if (lowQuality) {
				view.context.getString(org.jellyfin.androidtv.R.string.msg_low_quality_cam)
			} else {
				null
			}

			binding.infoTitle1.text = row.infoItem1?.label
			binding.infoValue1.text = row.infoItem1?.value

			binding.infoTitle2.text = row.infoItem2?.label
			binding.infoValue2.text = row.infoItem2?.value

			binding.infoTitle3.text = row.infoItem3?.label
			binding.infoValue3.text = row.infoItem3?.value

			binding.mainImage.setImageDrawable(null)
			binding.mainImage.background = null
			binding.mainImage.visibility = View.GONE
			binding.headerLogo.setImageDrawable(null)
			binding.headerLogo.background = null
			binding.headerLogo.visibility = View.GONE
			binding.headerLogo.scaleType = android.widget.ImageView.ScaleType.FIT_START
			val logoBlurHash = row.item.imageBlurHashes
				?.get(org.jellyfin.sdk.model.api.ImageType.LOGO)
				?.values
				?.firstOrNull()
			val logoLoad = DetailsHeaderImage.logoLoad(row.imageDrawable, logoBlurHash)
			binding.fdTitle.visibility = View.VISIBLE
			if (!logoLoad.url.isNullOrBlank()) {
				binding.headerLogo.load(logoLoad.url, logoLoad.blurHash, null, 1.0, 0) { loaded ->
					val showLogo = DetailsHeaderImage.visibleAfterLoad(logoLoad.url, loaded)
					binding.headerLogo.visibility = if (showLogo) View.VISIBLE else View.GONE
					binding.fdTitle.visibility = if (DetailsHeaderImage.showTitle(logoLoad.url, loaded)) View.VISIBLE else View.GONE
					if (!showLogo) binding.headerLogo.setImageDrawable(null)
				}
			}

			setSummary(row.summary)

			if (row.item.type == BaseItemKind.PERSON) {
				binding.fdSummaryText.maxLines = 9
				binding.fdGenreRow.isVisible = false
			}

			binding.fdButtonRow.removeAllViews()
			for (button in row.actions) {
				val parent = button.parent
				if (parent is ViewGroup) parent.removeView(button)

				binding.fdButtonRow.addView(button)
			}
		}

		fun setTitle(title: String?) {
			binding.fdTitle.text = title
		}

		fun setSummary(summary: String?) {
			binding.fdSummaryText.text = summary?.let { markdownRenderer.toMarkdownSpanned(it) }
		}

		fun setInfoValue3(text: String?) {
			binding.infoValue3.text = text
		}
	}

	var viewHolder: ViewHolder? = null
		private set

	init {
		syncActivatePolicy = SYNC_ACTIVATED_CUSTOM
	}

	override fun createRowViewHolder(parent: ViewGroup): ViewHolder {
		val view = DetailRowView(parent.context)
		viewHolder = ViewHolder(view, markdownRenderer)
		return viewHolder!!
	}

	override fun onBindRowViewHolder(viewHolder: RowPresenter.ViewHolder, item: Any) {
		super.onBindRowViewHolder(viewHolder, item)
		if (item !is MyDetailsOverviewRow) return
		if (viewHolder !is ViewHolder) return

		viewHolder.setItem(item)
	}

	override fun onSelectLevelChanged(holder: RowPresenter.ViewHolder) = Unit
}
