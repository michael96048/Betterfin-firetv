package org.jellyfin.androidtv.di

import org.jellyfin.androidtv.betterfin.trial.AmazonIapController
import org.jellyfin.androidtv.betterfin.trial.LifetimeStore
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module

val storeModule = module {
	single<LifetimeStore> { AmazonIapController(androidContext(), get(), get()) }
}
