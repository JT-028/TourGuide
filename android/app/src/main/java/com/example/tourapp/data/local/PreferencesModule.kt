package com.example.tourapp.data.local

import com.example.tourapp.data.preferences.PreferencesManager
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module

val preferencesModule = module {
    single { PreferencesManager(androidContext()) }
} 