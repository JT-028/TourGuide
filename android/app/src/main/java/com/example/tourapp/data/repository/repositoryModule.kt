package com.example.tourapp.data.repository

import com.example.tourapp.data.repository.impl.FirebaseTripRepository
import com.example.tourapp.data.repository.impl.FirebaseUserRepository
import com.example.tourapp.data.repository.impl.FirebaseLocationRepository
import com.example.tourapp.data.repository.impl.FirebaseDeviceTrackingRepository
import com.example.tourapp.data.repository.impl.FirebaseGroupRepository
import com.example.tourapp.data.repository.impl.FirebaseAnnouncementRepository
import com.example.tourapp.data.repository.impl.FirebaseCommentRepository
import com.example.tourapp.data.repository.impl.UserRepositoryImpl
import com.example.tourapp.data.repository.GeofenceAlertRepository
import com.example.tourapp.data.repository.AnnouncementAttachmentRepository
import com.example.tourapp.data.network.CloudFunctionsClient
import com.example.tourapp.data.service.AdminSynchronizationService
import com.example.tourapp.domain.repository.TripRepository
import com.example.tourapp.domain.repository.UserRepository
import com.example.tourapp.domain.repository.LocationRepository
import com.example.tourapp.domain.repository.DeviceTrackingRepository
import com.example.tourapp.domain.repository.GroupRepository
import com.example.tourapp.domain.repository.AnnouncementRepository
import com.example.tourapp.domain.repository.CommentRepository
import com.example.tourapp.presentation.group.GroupViewModel
import org.koin.android.ext.koin.androidContext
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage
import org.koin.dsl.module
import com.example.tourapp.presentation.teacher.TeacherViewModel

val repositoryModule = module {
    // Firebase instances
    single { FirebaseAuth.getInstance() }
    single { FirebaseFirestore.getInstance() }
    single { FirebaseStorage.getInstance() }
    
    // Repositories
    single<DeviceTrackingRepository> {
        FirebaseDeviceTrackingRepository(get())
    }
    single { 
        FirebaseUserRepository(get(), get(), get(), get(), androidContext(), get()) 
    }
    single<UserRepository> { UserRepositoryImpl(get()) }
    single<TripRepository> {
        FirebaseTripRepository(
            firestore = get(),
            auth = get()
        )
    }
    single<LocationRepository> { FirebaseLocationRepository(get()) }
    single { GeofenceAlertRepository(get()) }
    single<GroupRepository> { FirebaseGroupRepository(get()) }
    single<AnnouncementRepository> { FirebaseAnnouncementRepository(get()) }
    single<CommentRepository> { FirebaseCommentRepository(get()) }
    single { AnnouncementAttachmentRepository(get()) }
    // Notifications
    single { NotificationRepository(get()) }
    
    // Admin synchronization service (for routing SYNC_DATA tasks)
    single { AdminSynchronizationService(androidContext(), get(), get(), get(), get(), get()) }
    
    // ViewModels
    single { TeacherViewModel(get(), get(), get(), get(), get(), get(), get()) }
    single { GroupViewModel(get(), get(), get(), get(), get()) }
}