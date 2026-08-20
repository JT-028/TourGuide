package com.example.tourapp.di

import android.content.Context
import androidx.room.Room
import com.example.tourapp.data.local.LocationDatabase
import com.example.tourapp.data.repository.LocationRepository
import com.example.tourapp.presentation.location.LocationViewModel
import com.example.tourapp.presentation.location.LocationSettingsViewModel
import com.example.tourapp.data.preferences.OnboardingState
import com.example.tourapp.data.preferences.PreferencesManager
import com.example.tourapp.data.preferences.LocationSettingsManager
import com.example.tourapp.presentation.teacher.TeacherViewModel
import com.example.tourapp.presentation.student.StudentViewModel
import com.example.tourapp.ui.onboarding.OnboardingViewModel
import com.example.tourapp.domain.repository.TripRepository
import com.example.tourapp.domain.repository.UserRepository
import com.example.tourapp.domain.repository.LocationRepository as LocationRepositoryInterface
import com.example.tourapp.data.repository.impl.FirebaseTripRepository
import com.example.tourapp.data.repository.impl.FirebaseUserRepository
import com.example.tourapp.data.repository.impl.FirebaseLocationRepository
import com.example.tourapp.data.repository.impl.FirebaseDeviceTrackingRepository
import com.example.tourapp.data.repository.GeofenceAlertRepository
import com.example.tourapp.data.network.CloudFunctionsClient
import com.example.tourapp.domain.repository.DeviceTrackingRepository
import com.example.tourapp.domain.repository.GroupRepository
import com.example.tourapp.data.repository.impl.FirebaseGroupRepository
import com.example.tourapp.presentation.group.GroupViewModel
import com.example.tourapp.ui.inbox.InboxViewModel
import com.example.tourapp.util.ThemeManager
import com.example.tourapp.presentation.theme.ThemeViewModel
import com.example.tourapp.presentation.profile.ProfileViewModel
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage
import org.koin.android.ext.koin.androidContext
import org.koin.androidx.viewmodel.dsl.viewModel
import org.koin.dsl.module
import org.koin.core.qualifier.named
import org.koin.dsl.factory
import javax.inject.Singleton

val appModule = module {
    // Firebase
    single { FirebaseFirestore.getInstance() }
    single { FirebaseAuth.getInstance() }
    single { FirebaseStorage.getInstance() }
    
    // Network
    single { CloudFunctionsClient(get()) }

    // Room Database
    single {
        Room.databaseBuilder(
            androidContext(),
            LocationDatabase::class.java,
            "tour_app_database"
        ).build()
    }

    // Repositories
    single<TripRepository> {
        FirebaseTripRepository(get(), get())
    }
    single<DeviceTrackingRepository> {
        FirebaseDeviceTrackingRepository(get())
    }
    single<UserRepository> {
        FirebaseUserRepository(get(), get(), get(), get(), androidContext(), get())
    }
    single<LocationRepositoryInterface> { 
        FirebaseLocationRepository(get())
    }
    single { GeofenceAlertRepository(get()) }
    single<GroupRepository> { FirebaseGroupRepository(get()) }

    // Data
    single { PreferencesManager(androidContext()) }
    single { OnboardingState(androidContext()) }
    single { LocationSettingsManager(androidContext()) }
    
    // ViewModels
        single { TeacherViewModel(get(), get(), get(), get(), get(), get(), get()) }
    viewModel { StudentViewModel(androidContext() as android.app.Application, get(), get(), get(), get()) }
    viewModel { OnboardingViewModel(get()) }
    viewModel { InboxViewModel() }
    viewModel {
        LocationViewModel(androidContext() as android.app.Application, get())
    }
    viewModel { ProfileViewModel(get(), get()) }
    
    single { ThemeManager(androidContext()) }
    
    viewModel {
        ThemeViewModel(androidContext() as android.app.Application, get())
    }
    
    viewModel {
        LocationSettingsViewModel(androidContext() as android.app.Application)
    }
    
    
    viewModel {
        com.example.tourapp.presentation.landmark.LandmarkDetailViewModel(androidContext() as android.app.Application)
    }
    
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