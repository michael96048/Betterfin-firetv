package org.jellyfin.androidtv

import android.app.Application
import android.content.Context
import org.jellyfin.androidtv.betterfin.bandwidth.LowBandwidthStore
import org.jellyfin.androidtv.betterfin.errors.AutoErrorReporter
import org.jellyfin.androidtv.preference.UserPreferences
import org.jellyfin.androidtv.telemetry.TelemetryService
import org.koin.android.ext.android.getKoin
import org.koin.core.context.GlobalContext

class JellyfinApplication : Application() {
	override fun attachBaseContext(base: Context?) {
		super.attachBaseContext(base)
		TelemetryService.init(this)
	}

	override fun onCreate() {
		super.onCreate()
		runCatching {
			val preferences = GlobalContext.getOrNull()?.get<UserPreferences>() ?: return@runCatching
			LowBandwidthStore.active = preferences[UserPreferences.lowBandwidthMode]
		}
		runCatching {
			getKoin().get<org.jellyfin.androidtv.betterfin.search.SearchIndexCoordinator>().start()
		}
		runCatching {
			getKoin().get<org.jellyfin.androidtv.betterfin.trial.AmazonIapController>().start()
		}
		val previous = Thread.getDefaultUncaughtExceptionHandler()
		Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
			runCatching {
				getKoin().get<AutoErrorReporter>().report(throwable)
			}
			previous?.uncaughtException(thread, throwable)
		}
	}
}
