# TourApp Entity Relationship Diagram

## Overview
This document presents the Entity Relationship Diagram (ERD) for the TourApp Android application, showing the data models, their attributes, and relationships.

## Entity Relationship Diagram

```
┌─────────────────────────────────────────────────────────────────────────────────────────────────┐
│                                    TOURAPP DATABASE SCHEMA                                      │
└─────────────────────────────────────────────────────────────────────────────────────────────────┘

┌─────────────────┐    ┌─────────────────┐    ┌─────────────────┐
│      USER       │    │      TRIP       │    │     GROUP       │
├─────────────────┤    ├─────────────────┤    ├─────────────────┤
│ uid (PK)        │    │ id (PK)         │    │ id (PK)         │
│ email           │    │ title           │    │ name            │
│ password        │    │ description     │    │ description     │
│ role            │    │ destination     │    │ teacherId (FK)  │
│ firstName       │    │ startDate       │    │ teacherName     │
│ lastName        │    │ endDate         │    │ groupCode       │
│ phoneNumber     │    │ teacherId (FK)  │    │ createdAt       │
│ profileImageUrl │    │ status          │    │ updatedAt       │
│ course          │    │ students[]      │    │ studentIds[]    │
│ section         │    │ pendingInvites[]│    │ pendingInvites[]│
│ yearLevel       │    │ acceptedStudents│    │ isActive        │
│ studentId       │    │ rejectedStudents│    │ subject         │
│ department      │    │ geofence        │    │ semester        │
│ specialization  │    │ emergencyContacts│   │ yearLevel       │
│ createdAt       │    │ createdAt       │    └─────────────────┘
│ lastLogin       │    │ updatedAt       │             │
│ isEmailVerified │    └─────────────────┘             │
│ passwordHistory │             │                      │
│ emergencyContacts│            │                      │
└─────────────────┘             │                      │
         │                      │                      │
         │                      │                      │
         │              ┌───────▼───────┐              │
         │              │   LOCATION    │              │
         │              │     DATA      │              │
         │              ├───────────────┤              │
         │              │ locationId(PK)│              │
         │              │ tripId (FK)   │              │
         │              │ userId (FK)   │              │
         │              │ latitude      │              │
         │              │ longitude     │              │
         │              │ timestamp     │              │
         │              │ accuracy      │              │
         │              │ batteryLevel  │              │
         │              │ isSynced      │              │
         │              └───────────────┘              │
         │                                             │
         │                                             │
         │    ┌─────────────────┐                     │
         │    │    MESSAGE      │                     │
         │    ├─────────────────┤                     │
         │    │ id (PK)         │                     │
         │    │ senderId (FK)   │                     │
         │    │ senderName      │                     │
         │    │ senderLocation  │                     │
         │    │ content         │                     │
         │    │ timestamp       │                     │
         │    │ isRead          │                     │
         │    │ senderAvatar    │                     │
         │    │ type            │                     │
         │    │ editedAt        │                     │
         │    │ isEdited        │                     │
         │    │ replyTo         │                     │
         │    │ reactions       │                     │
         │    │ attachments[]   │                     │
         │    │ isDeleted       │                     │
         │    │ readBy          │                     │
         │    └─────────────────┘                     │
         │                                             │
         │                                             │
         │    ┌─────────────────┐                     │
         │    │ ANNOUNCEMENT    │◄────────────────────┘
         │    ├─────────────────┤
         │    │ id (PK)         │
         │    │ groupId (FK)    │
         │    │ authorId (FK)   │
         │    │ authorName      │
         │    │ authorEmail     │
         │    │ authorAvatar    │
         │    │ content         │
         │    │ attachments[]   │
         │    │ timestamp       │
         │    │ commentCount    │
         │    │ isEdited        │
         │    │ editedAt        │
         │    │ isDeleted       │
         │    └─────────────────┘
         │             │
         │             │
         │    ┌────────▼────────┐
         │    │    COMMENT      │
         │    ├─────────────────┤
         │    │ id (PK)         │
         │    │ announcementId  │
         │    │ authorId (FK)   │
         │    │ authorName      │
         │    │ authorEmail     │
         │    │ authorAvatar    │
         │    │ content         │
         │    │ timestamp       │
         │    │ isEdited        │
         │    │ editedAt        │
         │    └─────────────────┘
         │
         │
         │    ┌─────────────────┐
         │    │ APP_NOTIFICATION│
         │    ├─────────────────┤
         │    │ id (PK)         │
         │    │ title           │
         │    │ message         │
         │    │ type            │
         │    │ recipientId (FK)│
         │    │ recipientRole   │
         │    │ senderId (FK)   │
         │    │ isRead          │
         │    │ timestamp       │
         │    │ data            │
         │    │ readAt          │
         │    │ expiresAt       │
         │    └─────────────────┘
         │
         │
         │    ┌─────────────────┐
         │    │ DEVICE_SESSION  │
         │    ├─────────────────┤
         │    │ deviceId (PK)   │
         │    │ deviceToken     │
         │    │ deviceName      │
         │    │ platform        │
         │    │ appVersion      │
         │    │ lastActive      │
         │    │ loginTime       │
         │    │ isActive        │
         │    └─────────────────┘
         │
         │
         │    ┌─────────────────┐
         │    │ USER_DEVICE_INFO│
         │    ├─────────────────┤
         │    │ userId (PK)     │
         │    │ activeDevices[] │
         │    │ lastUpdated     │
         │    └─────────────────┘
         │
         │
         │    ┌─────────────────┐
         │    │GROUP_INVITATION │
         │    ├─────────────────┤
         │    │ id (PK)         │
         │    │ groupId (FK)    │
         │    │ groupName       │
         │    │ groupCode       │
         │    │ teacherId (FK)  │
         │    │ teacherName     │
         │    │ studentId (FK)  │
         │    │ studentName     │
         │    │ studentEmail    │
         │    │ status          │
         │    │ sentAt          │
         │    │ respondedAt     │
         │    │ message         │
         │    └─────────────────┘
```

## Key Relationships

### 1. User Relationships
- **User** → **Trip**: One-to-Many (Teacher creates multiple trips)
- **User** → **Group**: One-to-Many (Teacher creates multiple groups)
- **User** → **LocationData**: One-to-Many (User generates multiple location records)
- **User** → **Message**: One-to-Many (User sends multiple messages)
- **User** → **Announcement**: One-to-Many (User creates multiple announcements)
- **User** → **Comment**: One-to-Many (User creates multiple comments)
- **User** → **AppNotification**: One-to-Many (User receives multiple notifications)
- **User** → **UserDeviceInfo**: One-to-One (User has device information)

### 2. Trip Relationships
- **Trip** → **LocationData**: One-to-Many (Trip has multiple location records)
- **Trip** → **User**: Many-to-Many (Students participate in trips)

### 3. Group Relationships
- **Group** → **Announcement**: One-to-Many (Group has multiple announcements)
- **Group** → **GroupInvitation**: One-to-Many (Group has multiple invitations)
- **Group** → **User**: Many-to-Many (Students belong to groups)

### 4. Announcement Relationships
- **Announcement** → **Comment**: One-to-Many (Announcement has multiple comments)

### 5. Device Relationships
- **UserDeviceInfo** → **DeviceSession**: One-to-Many (User has multiple device sessions)

## Data Storage

### Firebase Firestore Collections
- `users` - User profiles and authentication data
- `trips` - Trip information and management
- `groups` - Group management for classes
- `group_invitations` - Group invitation system
- `announcements` - Group announcements
- `comments` - Comments on announcements
- `messages` - Chat messages
- `notifications` - App notifications
- `user_devices` - Device tracking information

### Local SQLite Database (Room)
- `locations` - Local storage for location data before sync

## User Roles
- **ADMIN**: Full system access, user management
- **TEACHER/FACULTY**: Create trips, manage groups, send announcements
- **STUDENT**: Participate in trips, join groups, receive notifications

## Key Features
- **Real-time Location Tracking**: GPS coordinates with battery and accuracy data
- **Geofencing**: Virtual boundaries for trip safety
- **Group Management**: Class-based organization with invitation system
- **Messaging System**: Real-time chat with attachments and reactions
- **Notification System**: Push notifications for important updates
- **Emergency Contacts**: Safety feature for trip participants
- **Device Management**: Multi-device login tracking






