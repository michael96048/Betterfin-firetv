package org.jellyfin.androidtv.di

import org.jellyfin.androidtv.betterfin.trial.LifetimeStore
import org.jellyfin.androidtv.betterfin.trial.NoOpLifetimeStore
import org.koin.dsl.module

val storeModule = module {
	single<LifetimeStore> { NoOpLifetimeStore() }
}
