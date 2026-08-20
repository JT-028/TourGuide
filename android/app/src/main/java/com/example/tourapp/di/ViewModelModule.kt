package com.example.tourapp.di

import com.example.tourapp.ui.auth.AuthViewModel
import com.example.tourapp.presentation.location.LocationViewModel
import com.example.tourapp.presentation.group.GroupViewModel
import org.koin.android.ext.koin.androidContext
import org.koin.androidx.viewmodel.dsl.viewModel
import org.koin.dsl.module

val viewModelModule = module {
    viewModel { AuthViewModel(get(), get(), androidContext()) }
    viewModel { LocationViewModel(get(), get()) }
    viewModel { 
        GroupViewModel(
            groupRepository = get(),
            userRepository = get(),
            announcementRepository = get(),
            commentRepository = get(),
            attachmentRepository = get()
        )
    }
} 