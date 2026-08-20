package com.example.tourapp.domain.repository

import com.example.tourapp.domain.model.Announcement
import kotlinx.coroutines.flow.Flow

interface AnnouncementRepository {
    suspend fun createAnnouncement(announcement: Announcement): Result<String>
    suspend fun getAnnouncementsForGroup(groupId: String): Flow<List<Announcement>>
    suspend fun updateAnnouncement(announcement: Announcement): Result<Unit>
    suspend fun deleteAnnouncement(announcementId: String): Result<Unit>
    suspend fun updateAnnouncementCommentCount(announcementId: String, commentCount: Int): Result<Unit>
}
