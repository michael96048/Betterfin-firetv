package org.jellyfin.androidtv.di

import androidx.lifecycle.ProcessLifecycleOwner
import coil3.ImageLoader
import coil3.annotation.ExperimentalCoilApi
import coil3.gif.AnimatedImageDecoder
import coil3.gif.GifDecoder
import coil3.network.NetworkFetcher
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.serviceLoaderEnabled
import coil3.svg.SvgDecoder
import coil3.util.Logger
import okio.Path.Companion.toPath
import org.jellyfin.androidtv.BuildConfig
import org.jellyfin.androidtv.auth.repository.ServerRepository
import org.jellyfin.androidtv.auth.repository.UserRepository
import org.jellyfin.androidtv.auth.repository.UserRepositoryImpl
import org.jellyfin.androidtv.data.eventhandling.SocketHandler
import org.jellyfin.androidtv.data.model.DataRefreshService
import org.jellyfin.androidtv.data.repository.CustomMessageRepository
import org.jellyfin.androidtv.data.repository.CustomMessageRepositoryImpl
import org.jellyfin.androidtv.data.repository.ExternalAppRepository
import org.jellyfin.androidtv.data.repository.ItemMutationRepository
import org.jellyfin.androidtv.data.repository.ItemMutationRepositoryImpl
import org.jellyfin.androidtv.data.repository.NotificationsRepository
import org.jellyfin.androidtv.data.repository.NotificationsRepositoryImpl
import org.jellyfin.androidtv.data.repository.UserViewsRepository
import org.jellyfin.androidtv.data.repository.UserViewsRepositoryImpl
import org.jellyfin.androidtv.data.service.BackgroundService
import org.jellyfin.androidtv.integration.dream.DreamViewModel
import org.jellyfin.androidtv.ui.InteractionTrackerViewModel
import org.jellyfin.androidtv.ui.itemhandling.ItemLauncher
import org.jellyfin.androidtv.ui.navigation.Destinations
import org.jellyfin.androidtv.ui.navigation.NavigationRepository
import org.jellyfin.androidtv.ui.navigation.NavigationRepositoryImpl
import org.jellyfin.androidtv.ui.playback.PlaybackControllerContainer
import org.jellyfin.androidtv.ui.playback.external.DefaultExternalPlayerApi
import org.jellyfin.androidtv.ui.playback.external.ExternalPlayerApi
import org.jellyfin.androidtv.ui.playback.external.MpvExternalPlayerApi
import org.jellyfin.androidtv.ui.playback.external.MxExternalPlayerApi
import org.jellyfin.androidtv.ui.playback.external.VimuExternalPlayerApi
import org.jellyfin.androidtv.ui.playback.external.VlcExternalPlayerApi
import org.jellyfin.androidtv.ui.playback.nextup.NextUpViewModel
import org.jellyfin.androidtv.ui.playback.segment.MediaSegmentRepository
import org.jellyfin.androidtv.ui.playback.segment.MediaSegmentRepositoryImpl
import org.jellyfin.androidtv.ui.playback.stillwatching.StillWatchingViewModel
import org.jellyfin.androidtv.ui.player.photo.PhotoPlayerViewModel
import org.jellyfin.androidtv.ui.search.SearchRepository
import org.jellyfin.androidtv.ui.search.SearchRepositoryImpl
import org.jellyfin.androidtv.ui.search.SearchViewModel
import org.jellyfin.androidtv.ui.settings.compat.SettingsViewModel
import org.jellyfin.androidtv.ui.settings.screen.library.SettingsLibrariesScreenViewModel
import org.jellyfin.androidtv.ui.startup.ServerAddViewModel
import org.jellyfin.androidtv.ui.startup.StartupViewModel
import org.jellyfin.androidtv.ui.startup.UserLoginViewModel
import org.jellyfin.androidtv.ui.v2.NavigationViewModel
import org.jellyfin.androidtv.util.AndroidVersion
import org.jellyfin.androidtv.util.KeyProcessor
import org.jellyfin.androidtv.util.MarkdownRenderer
import org.jellyfin.androidtv.util.PlaybackHelper
import org.jellyfin.androidtv.util.apiclient.ReportingHelper
import org.jellyfin.androidtv.util.coil.CoilTimberLogger
import org.jellyfin.androidtv.util.coil.createCoilConnectivityChecker
import org.jellyfin.androidtv.util.sdk.SdkPlaybackHelper
import org.jellyfin.sdk.android.androidDevice
import org.jellyfin.sdk.api.client.HttpClientOptions
import org.jellyfin.sdk.api.okhttp.OkHttpFactory
import org.jellyfin.sdk.createJellyfin
import org.jellyfin.sdk.model.ClientInfo
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.viewModel
import org.koin.core.qualifier.named
import org.koin.dsl.bind
import org.koin.dsl.module
import org.jellyfin.sdk.Jellyfin as JellyfinSdk

val defaultDeviceInfo = named("defaultDeviceInfo")

val appModule = module {
	// SDK
	single(defaultDeviceInfo) { androidDevice(get()) }
	single { OkHttpFactory() }
	single { HttpClientOptions() }
	single {
		createJellyfin {
			context = androidContext()

			// Add client info
			val clientName = buildString {
				append("Betterfin")
				if (BuildConfig.DEBUG) append(" (debug)")
			}
			clientInfo = ClientInfo(clientName, BuildConfig.VERSION_NAME)
			deviceInfo = get(defaultDeviceInfo)

			// Change server version
			minimumServerVersion = ServerRepository.minimumServerVersion

			// Use our own shared factory instance
			apiClientFactory = get<OkHttpFactory>()
			socketConnectionFactory = get<OkHttpFactory>()
		}
	}

	single {
		// Create an empty API instance, the actual values are set by the SessionRepository
		get<JellyfinSdk>().createApi(httpClientOptions = get<HttpClientOptions>())
	}

	single { SocketHandler(get(), get(), get(), get(), get(), get(), get(), get(), ProcessLifecycleOwner.get().lifecycle) }

	// Coil (images)
	single {
		val okHttpFactory = get<OkHttpFactory>()
		val httpClientOptions = get<HttpClientOptions>()

		@OptIn(ExperimentalCoilApi::class)
		OkHttpNetworkFetcherFactory(
			callFactory = { okHttpFactory.createClient(httpClientOptions) },
			connectivityChecker = ::createCoilConnectivityChecker,
		)
	}

	single {
		ImageLoader.Builder(androidContext()).apply {
			serviceLoaderEnabled(false)
			logger(CoilTimberLogger(if (BuildConfig.DEBUG) Logger.Level.Warn else Logger.Level.Error))
			memoryCache {
				coil3.memory.MemoryCache.Builder()
					.maxSizePercent(androidContext(), 0.25)
					.build()
			}
			diskCache {
				coil3.disk.DiskCache.Builder()
					.directory(androidContext().cacheDir.resolve("betterfin_image_cache").absolutePath.toPath())
					.maxSizeBytes(200L * 1024L * 1024L)
					.build()
			}

			components {
				add(get<NetworkFetcher.Factory>())

				if (AndroidVersion.isAtLeastP) add(AnimatedImageDecoder.Factory())
				else add(GifDecoder.Factory())
				add(SvgDecoder.Factory())
			}
		}.build()
	}

	// Non API related
	single { DataRefreshService() }
	single { PlaybackControllerContainer() }
	single { InteractionTrackerViewModel(get(), get()) }

	single<UserRepository> { UserRepositoryImpl() }
	single<UserViewsRepository> { UserViewsRepositoryImpl(get()) }
	single<NotificationsRepository> { NotificationsRepositoryImpl(get(), get()) }
	single<ItemMutationRepository> { ItemMutationRepositoryImpl(get(), get()) }
	single<CustomMessageRepository> { CustomMessageRepositoryImpl() }
	single<NavigationRepository> { NavigationRepositoryImpl(Destinations.home) }
	single<SearchRepository> { SearchRepositoryImpl(get()) }
	single { org.jellyfin.androidtv.betterfin.search.SearchIndexStore(androidContext()) }
	single { org.jellyfin.androidtv.betterfin.search.SearchIndexRepository(get(), get()) }
	single { org.jellyfin.androidtv.betterfin.search.SearchIndexCoordinator(get(), get(), get()) }
	single { org.jellyfin.androidtv.betterfin.prefs.BetterfinDisplayPreferences(get()) }
	single { org.jellyfin.androidtv.betterfin.shuffle.ShowShuffleHistoryStore(androidContext()) }
	single { org.jellyfin.androidtv.betterfin.shuffle.ShowShuffleWatchStore(androidContext()) }
	single { org.jellyfin.androidtv.betterfin.showshuffle.ShowPlaylistRepository(get(), get(), get()) }
	single { org.jellyfin.androidtv.betterfin.api.BetterfinApiClient() }
	single {
		org.jellyfin.androidtv.betterfin.trial.TrialRepository(
			androidContext(),
			get(),
			enforceTrial = org.jellyfin.androidtv.BuildConfig.TRIAL_GATE,
		)
	}
	single { org.jellyfin.androidtv.betterfin.profile.WhoWatchingStore(androidContext()) }
	single { org.jellyfin.androidtv.betterfin.profile.AutoSignInStore(androidContext()) }
	single { org.jellyfin.androidtv.betterfin.profile.ProfilePictureStore(androidContext()) }
	single { org.jellyfin.androidtv.betterfin.watchlater.WatchLaterRepository(get()) }
	single { org.jellyfin.androidtv.betterfin.home.HomeRowPreferencesStore(androidContext()) }
	single { org.jellyfin.androidtv.betterfin.home.HomeSnapshotStore(androidContext()) }
	single { org.jellyfin.androidtv.betterfin.home.ContinueWatchingRepository(get(), get(), get()) }
	single { org.jellyfin.androidtv.betterfin.errors.AutoErrorReporter(get(), get()) }
	single { org.jellyfin.androidtv.betterfin.watch.WatchStateRepository(get(), get(), get()) }
	single { org.jellyfin.androidtv.betterfin.watch.ShuffleWatchStateRepository(get(), get(), get()) }
	single {
		org.jellyfin.androidtv.betterfin.recommendations.RecommendationCacheRepository(
			org.jellyfin.androidtv.betterfin.recommendations.SharedPreferencesRecommendationCacheStore(androidContext()),
		)
	}
	single { org.jellyfin.androidtv.betterfin.quality.QualityUpgradeWatchRepository(androidContext(), get()) }
	single { org.jellyfin.androidtv.betterfin.recommendations.RecommendationRepository(get(), get(), get(), get()) }
	single { org.jellyfin.androidtv.betterfin.quality.AutoQualityMonitor() }
	single<MediaSegmentRepository> { MediaSegmentRepositoryImpl(get(), get()) }
	single<ExternalAppRepository> { ExternalAppRepository(get(), getAll(), get<DefaultExternalPlayerApi>()) }

	// External player APIs
	single { VlcExternalPlayerApi() } bind ExternalPlayerApi::class
	single { MxExternalPlayerApi() } bind ExternalPlayerApi::class
	single { MpvExternalPlayerApi() } bind ExternalPlayerApi::class
	single { VimuExternalPlayerApi() } bind ExternalPlayerApi::class
	single { DefaultExternalPlayerApi() }

	viewModel { StartupViewModel(get(), get(), get(), get()) }
	viewModel { UserLoginViewModel(get(), get(), get(), get(defaultDeviceInfo)) }
	viewModel { ServerAddViewModel(get()) }
	viewModel { NextUpViewModel(get(), get(), get()) }
	viewModel { StillWatchingViewModel(get(), get(), get(), get()) }
	viewModel { PhotoPlayerViewModel(get(), get()) }
	viewModel { SearchViewModel(get(), get()) }
	viewModel { DreamViewModel(get(), get(), get(), get(), get()) }
	viewModel { SettingsViewModel() }
	viewModel { SettingsLibrariesScreenViewModel(get()) }
	viewModel { NavigationViewModel(get(), get()) }

	single { BackgroundService(get(), get(), get(), get(), get()) }

	single { MarkdownRenderer(get()) }
	single { ItemLauncher() }
	single { KeyProcessor() }
	single { ReportingHelper(get(), get(), get(), get(), get()) }
	single<PlaybackHelper> { SdkPlaybackHelper(get(), get(), get(), get()) }
}
