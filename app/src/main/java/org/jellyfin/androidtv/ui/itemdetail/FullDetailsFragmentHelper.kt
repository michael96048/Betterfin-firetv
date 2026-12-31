package org.jellyfin.androidtv.ui.itemdetail

import android.content.ActivityNotFoundException
import android.content.Intent
import android.app.AlertDialog
import android.view.View
import android.widget.Toast
import androidx.core.net.toUri
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.data.model.DataRefreshService
import org.jellyfin.androidtv.data.repository.ItemMutationRepository
import org.jellyfin.androidtv.data.repository.ItemRepository
import org.jellyfin.androidtv.ui.navigation.Destinations
import org.jellyfin.androidtv.ui.navigation.NavigationRepository
import org.jellyfin.androidtv.util.TimeUtils
import org.jellyfin.androidtv.util.apiclient.getSeriesOverview
import org.jellyfin.androidtv.util.popupMenu
import org.jellyfin.androidtv.util.sdk.TrailerUtils
import org.jellyfin.androidtv.util.sdk.compat.canResume
import org.jellyfin.androidtv.util.sdk.compat.copyWithUserData
import org.jellyfin.androidtv.util.showIfNotEmpty
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.api.client.exception.ApiClientException
import org.jellyfin.sdk.api.client.extensions.libraryApi
import org.jellyfin.sdk.api.client.extensions.liveTvApi
import org.jellyfin.sdk.api.client.extensions.tvShowsApi
import org.jellyfin.sdk.api.client.extensions.userLibraryApi
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.MediaType
import org.jellyfin.sdk.model.api.SeriesTimerInfoDto
import org.jellyfin.sdk.model.extensions.ticks
import org.jellyfin.sdk.model.serializer.toUUID
import org.koin.android.ext.android.inject
import timber.log.Timber
import java.time.Instant
import java.util.UUID
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

fun FullDetailsFragment.deleteItem(
	api: ApiClient,
	item: BaseItemDto,
	dataRefreshService: DataRefreshService,
	navigationRepository: NavigationRepository,
) = lifecycleScope.launch {
	Timber.i("Deleting item ${item.name} (id=${item.id})")

	try {
		withContext(Dispatchers.IO) {
			api.libraryApi.deleteItem(item.id)
		}
	} catch (error: ApiClientException) {
		Timber.e(error, "Failed to delete item ${item.name} (id=${item.id})")
		Toast.makeText(
			context,
			getString(R.string.item_deletion_failed, item.name),
			Toast.LENGTH_LONG
		).show()
		return@launch
	}

	dataRefreshService.lastDeletedItemId = item.id

	if (navigationRepository.canGoBack) navigationRepository.goBack()
	else navigationRepository.navigate(Destinations.home)

	Toast.makeText(context, getString(R.string.item_deleted, item.name), Toast.LENGTH_LONG).show()
}

fun FullDetailsFragment.showDetailsMenu(
	view: View,
	baseItemDto: BaseItemDto,
) {
	lifecycleScope.launch {
		val repo by inject<org.jellyfin.androidtv.betterfin.watchlater.WatchLaterRepository>()
		val saved = runCatching { repo.contains(baseItemDto.id) }.getOrDefault(false)
		showDetailsMenu(view, baseItemDto, saved)
	}
}

private fun FullDetailsFragment.showDetailsMenu(
	view: View,
	baseItemDto: BaseItemDto,
	savedToWatchLater: Boolean,
) = popupMenu(requireContext(), view) {
	// for each button check if it exists (not-null) and is invisible (overflow prevention)
	if (queueButton?.isVisible == false) {
		item(getString(R.string.lbl_add_to_queue)) { addItemToQueue() }
	}

	if (shuffleButton?.isVisible == false) {
		item(getString(R.string.lbl_shuffle_all)) { shufflePlay() }
	}

	if (removeContinueWatchingButton?.isVisible == false) {
		item(getString(R.string.lbl_remove_continue_watching)) {
			org.jellyfin.androidtv.betterfin.ui.BetterfinActions.confirmRemoveFromContinueWatchingAndReturnHome(this@showDetailsMenu, baseItemDto)
		}
	}

	if (trailerButton?.isVisible == false) {
		item(getString(R.string.lbl_trailer_action)) { playTrailers() }
	}

	if (parentsGuideButton?.isVisible == false) {
		item(getString(R.string.lbl_parents_guide)) { showParentsGuide() }
	}

	if (favButton?.isVisible == false) {
		val favoriteStringRes = when (baseItemDto.userData?.isFavorite) {
			true -> R.string.lbl_remove_favorite
			else -> R.string.lbl_add_favorite
		}

		item(getString(favoriteStringRes)) { toggleFavorite() }
	}

	if (goToSeriesButton?.isVisible == false) {
		item(getString(R.string.lbl_goto_series)) { gotoSeries() }
	}

	item(getString(if (savedToWatchLater) R.string.lbl_remove_from_watch_later else R.string.lbl_save_to_watch_later)) {
		org.jellyfin.androidtv.betterfin.ui.BetterfinActions.toggleWatchLater(requireContext(), baseItemDto)
	}
	item(getString(R.string.lbl_add_to_playlist)) {
		org.jellyfin.androidtv.betterfin.ui.BetterfinActions.addItemToPlaylist(requireContext(), baseItemDto)
	}

	if (baseItemDto.type == BaseItemKind.SERIES) {
		item(getString(R.string.lbl_add_show_to_playlist)) {
			org.jellyfin.androidtv.betterfin.ui.BetterfinActions.addShowToPlaylist(this@showDetailsMenu, baseItemDto)
		}
		item(getString(R.string.lbl_reset_series_rewatch)) {
			org.jellyfin.androidtv.betterfin.ui.BetterfinActions.resetSeriesForRewatch(this@showDetailsMenu, baseItemDto)
		}
	}

}.showIfNotEmpty()

fun FullDetailsFragment.createFakeSeriesTimerBaseItemDto(timer: SeriesTimerInfoDto) = BaseItemDto(
	id = requireNotNull(timer.id).toUUID(),
	type = BaseItemKind.FOLDER,
	mediaType = MediaType.UNKNOWN,
	seriesTimerId = timer.id,
	name = timer.name,
	overview = timer.getSeriesOverview(requireContext()),
)

fun FullDetailsFragment.toggleFavorite() {
	val itemMutationRepository by inject<ItemMutationRepository>()
	val dataRefreshService by inject<DataRefreshService>()

	lifecycleScope.launch {
		val userData = itemMutationRepository.setFavorite(
			item = mBaseItem.id,
			favorite = !(mBaseItem.userData?.isFavorite ?: false)
		)
		mBaseItem = mBaseItem.copyWithUserData(userData)
		favButton.isActivated = userData.isFavorite
		dataRefreshService.lastFavoriteUpdate = Instant.now()
	}
}

fun FullDetailsFragment.togglePlayed() {
	val itemMutationRepository by inject<ItemMutationRepository>()
	val dataRefreshService by inject<DataRefreshService>()

	lifecycleScope.launch {
		val userData = itemMutationRepository.setPlayed(
			item = mBaseItem.id,
			played = !(mBaseItem.userData?.played ?: false)
		)
		mBaseItem = mBaseItem.copyWithUserData(userData)
		mWatchedToggleButton.isActivated = userData.played

		// Adjust resume
		mResumeButton?.apply {
			isVisible = mBaseItem.canResume
		}

		// Force lists to re-fetch
		dataRefreshService.lastPlayback = Instant.now()
		when (mBaseItem.type) {
			BaseItemKind.MOVIE -> dataRefreshService.lastMoviePlayback = Instant.now()
			BaseItemKind.EPISODE -> dataRefreshService.lastTvPlayback = Instant.now()
			else -> Unit
		}

		showMoreButtonIfNeeded()
	}
}

fun FullDetailsFragment.maybeShowLowQualityPrompt(item: BaseItemDto) {
	if (!org.jellyfin.androidtv.betterfin.quality.LowQualityDetector.isLowQualityCamMovie(item)) return
	if (lowQualityPromptItemId == item.id.toString()) return
	lowQualityPromptItemId = item.id.toString()
	val watchRepository by inject<org.jellyfin.androidtv.betterfin.quality.QualityUpgradeWatchRepository>()
	val alreadyWatching = watchRepository.isWatching(item.id.toString())
	AlertDialog.Builder(requireContext())
		.setTitle(R.string.msg_low_quality_cam)
		.setMessage(
			if (alreadyWatching) getString(R.string.msg_low_quality_already_watching)
			else getString(R.string.msg_low_quality_prompt)
		)
		.setPositiveButton(R.string.lbl_watch_now) { _, _ -> play(item, 0, false) }
		.setNegativeButton(R.string.lbl_remind_full_quality) { _, _ ->
			watchRepository.watch(item.id.toString())
			Toast.makeText(requireContext(), R.string.msg_low_quality_reminder_saved, Toast.LENGTH_LONG).show()
		}
		.show()
}

fun FullDetailsFragment.showParentsGuide() {
	val guide = org.jellyfin.androidtv.betterfin.parents.ParentsGuide.build(mBaseItem)
	val message = buildString {
		appendLine(getString(R.string.lbl_parents_guide_rating, guide.ratingLabel))
		appendLine(guide.ratingExplanation)
		guide.customRatingNote?.let {
			appendLine()
			appendLine(it)
		}
		appendLine()
		appendLine(getString(R.string.lbl_parents_guide_genres, guide.genres.ifEmpty { listOf(getString(R.string.lbl_none)) }.joinToString(", ")))
		appendLine(getString(R.string.lbl_parents_guide_tags, guide.tags.ifEmpty { listOf(getString(R.string.lbl_none)) }.joinToString(", ")))
		guide.imdbGuideUrl?.let { url ->
			appendLine()
			appendLine(getString(R.string.lbl_parents_guide_imdb))
			append(url)
		}
	}

	val dialog = AlertDialog.Builder(requireContext())
		.setTitle(R.string.lbl_parents_guide)
		.setMessage(message)
		.setPositiveButton(R.string.lbl_ok, null)

	if (guide.imdbGuideUrl != null) {
		dialog.setNeutralButton(R.string.lbl_open_in_browser) { _, _ ->
			try {
				startActivity(Intent(Intent.ACTION_VIEW, guide.imdbGuideUrl.toUri()))
			} catch (exception: ActivityNotFoundException) {
				Timber.w(exception, "Unable to open parental guide link")
				Toast.makeText(requireContext(), R.string.msg_no_browser_handler, Toast.LENGTH_LONG).show()
			} catch (exception: SecurityException) {
				Timber.w(exception, "Unable to open parental guide link")
				Toast.makeText(requireContext(), R.string.msg_no_browser_handler, Toast.LENGTH_LONG).show()
			}
		}
	}

	dialog.show()
}

fun FullDetailsFragment.playTrailers() {
	if (TrailerUtils.hasLocalTrailers(mBaseItem)) {
		lifecycleScope.launch {
			val api by inject<ApiClient>()

			try {
				val trailers = withContext(Dispatchers.IO) {
					api.userLibraryApi.getLocalTrailers(mBaseItem.id).content
				}
				if (trailers.isEmpty()) {
					Toast.makeText(requireContext(), R.string.msg_video_playback_error, Toast.LENGTH_LONG).show()
					return@launch
				}
				play(trailers, 0, false)
			} catch (exception: ApiClientException) {
				Timber.e(exception, "Error retrieving trailers for playback")
				Toast.makeText(
					requireContext(),
					getString(R.string.msg_video_playback_error),
					Toast.LENGTH_LONG
				).show()
			}
		}
		return
	}

	val url = TrailerUtils.firstRemoteTrailerUrl(mBaseItem)
	if (url.isNullOrBlank()) {
		Toast.makeText(requireContext(), R.string.msg_no_trailer_handler, Toast.LENGTH_LONG).show()
		return
	}

	try {
		startActivity(Intent(Intent.ACTION_VIEW, url.toUri()))
	} catch (exception: ActivityNotFoundException) {
		Timber.w(exception, "Unable to open external trailer")
		Toast.makeText(requireContext(), R.string.msg_no_trailer_handler, Toast.LENGTH_LONG).show()
	} catch (exception: SecurityException) {
		Timber.w(exception, "Unable to open external trailer")
		Toast.makeText(requireContext(), R.string.msg_no_trailer_handler, Toast.LENGTH_LONG).show()
	}
}

fun FullDetailsFragment.getItem(id: UUID, callback: (item: BaseItemDto?) -> Unit) {
	val api by inject<ApiClient>()

	lifecycleScope.launch {
		val response = try {
			withContext(Dispatchers.IO) {
				api.userLibraryApi.getItem(id).content
			}
		} catch (err: ApiClientException) {
			Timber.w(err, "Failed to get item $id")
			null
		}

		callback(response)
	}
}

fun FullDetailsFragment.populatePreviousButton() {
	if (mBaseItem.type != BaseItemKind.EPISODE) return

	val api by inject<ApiClient>()

	lifecycleScope.launch {
		val siblings = withContext(Dispatchers.IO) {
			api.tvShowsApi.getEpisodes(
				seriesId = requireNotNull(mBaseItem.seriesId),
				adjacentTo = mBaseItem.id,
			).content
		}

		val currentIndex = siblings.items.indexOfFirst { it.id == mBaseItem.id }
		val previousItem = siblings.items.getOrNull(currentIndex - 1)?.id

		mPrevItemId = previousItem
		mPrevButton.isVisible = previousItem != null

		showMoreButtonIfNeeded()
	}
}

fun FullDetailsFragment.getNextUpEpisode(callback: (BaseItemDto?) -> Unit) {
	lifecycleScope.launch {
		val nextUpEpisode = getNextUpEpisode()
		callback(nextUpEpisode)
	}
}

suspend fun FullDetailsFragment.getNextUpEpisode(): BaseItemDto? {
	val api by inject<ApiClient>()

	try {
		val episodes = withContext(Dispatchers.IO) {
			api.tvShowsApi.getNextUp(
				seriesId = mBaseItem.seriesId ?: mBaseItem.id,
				fields = ItemRepository.itemFields,
				limit = 1,
			).content
		}
		return episodes.items.firstOrNull()
	} catch (err: ApiClientException) {
		Timber.w(err, "Failed to get next up items")
		return null
	}
}

fun FullDetailsFragment.resumePlayback(v: View) {
	if (mBaseItem.type != BaseItemKind.SERIES) {
		val pos = (mBaseItem.userData?.playbackPositionTicks?.ticks
			?: Duration.ZERO) - resumePreroll.milliseconds
		play(mBaseItem, pos.inWholeMilliseconds, false)
		return
	}

	lifecycleScope.launch {
		val nextUpEpisode = getNextUpEpisode()
		if (nextUpEpisode == null) {
			Toast.makeText(
				requireContext(),
				getString(R.string.msg_video_playback_error),
				Toast.LENGTH_LONG
			).show()
		} else if (nextUpEpisode.userData?.playbackPositionTicks == 0L) {
			play(nextUpEpisode, 0, false)
		} else {
			showResumeMenu(v, nextUpEpisode)
		}
	}
}

fun FullDetailsFragment.showResumeMenu(
	view: View,
	nextUpEpisode: BaseItemDto
) = popupMenu(requireContext(), view) {
	val pos = (nextUpEpisode.userData?.playbackPositionTicks?.ticks
		?: Duration.ZERO) - resumePreroll.milliseconds
	item(
		getString(
			R.string.lbl_resume_from,
			TimeUtils.formatMillis(pos.inWholeMilliseconds)
		)
	) {
		play(nextUpEpisode, pos.inWholeMilliseconds, false)
	}
	item(getString(R.string.lbl_from_beginning)) {
		play(nextUpEpisode, 0, false)
	}
}.showIfNotEmpty()

fun FullDetailsFragment.getLiveTvSeriesTimer(
	id: String,
	callback: (timer: SeriesTimerInfoDto) -> Unit,
) {
	val api by inject<ApiClient>()

	lifecycleScope.launch {
		runCatching {
			withContext(Dispatchers.IO) {
				api.liveTvApi.getSeriesTimer(id).content
			}
		}.onSuccess { timer ->
			callback(timer)
		}
	}
}

fun FullDetailsFragment.getLiveTvProgram(
	id: UUID,
	callback: (program: BaseItemDto) -> Unit,
) {
	val api by inject<ApiClient>()

	lifecycleScope.launch {
		runCatching {
			withContext(Dispatchers.IO) {
				api.liveTvApi.getProgram(id.toString()).content
			}
		}.onSuccess { program ->
			callback(program)
		}
	}
}

fun FullDetailsFragment.createLiveTvSeriesTimer(
	seriesTimer: SeriesTimerInfoDto,
	callback: () -> Unit,
) {
	val api by inject<ApiClient>()

	lifecycleScope.launch {
		runCatching {
			withContext(Dispatchers.IO) {
				api.liveTvApi.createSeriesTimer(seriesTimer)
			}
		}.onSuccess {
			callback()
		}
	}
}

fun FullDetailsFragment.getLiveTvDefaultTimer(
	id: UUID,
	callback: (seriesTimer: SeriesTimerInfoDto) -> Unit,
) {
	val api by inject<ApiClient>()

	lifecycleScope.launch {
		runCatching {
			withContext(Dispatchers.IO) {
				api.liveTvApi.getDefaultTimer(id.toString()).content
			}
		}.onSuccess { seriesTimer ->
			callback(seriesTimer)
		}
	}
}

fun FullDetailsFragment.cancelLiveTvSeriesTimer(
	timerId: String,
	callback: () -> Unit,
) {
	val api by inject<ApiClient>()

	lifecycleScope.launch {
		runCatching {
			withContext(Dispatchers.IO) {
				api.liveTvApi.cancelTimer(timerId)
			}
		}.onSuccess {
			callback()
		}
	}
}

fun FullDetailsFragment.getLiveTvChannel(
	id: UUID,
	callback: (channel: BaseItemDto) -> Unit,
) {
	val api by inject<ApiClient>()

	lifecycleScope.launch {
		runCatching {
			withContext(Dispatchers.IO) {
				api.liveTvApi.getChannel(id).content
			}
		}.onSuccess { channel ->
			callback(channel)
		}
	}
}
