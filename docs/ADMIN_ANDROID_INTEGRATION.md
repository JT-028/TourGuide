# TourApp Admin-Android Integration

This document provides an overview of the integration between the TourApp Android application and the Admin Web Interface. The integration allows administrators to manage user accounts, monitor device usage, send notifications, and ensure data consistency across platforms.

## Architecture Overview

The integration uses Firebase as the central hub for communication between the Android app and Admin Web Interface:

```
┌──────────────┐         ┌──────────────┐         ┌──────────────┐
│  Android App  │◄────────│   Firebase   │◄────────│  Admin Web   │
└──────────────┘         └──────────────┘         └──────────────┘
     ▲                         ▲                        ▲
     │                         │                        │
     └─────────────────────────┴────────────────────────┘
            Data Synchronization & Notifications
```

## Key Integration Features

### 1. User Account Management

- Create new user accounts from Admin Web Interface
- Update user roles and permissions
- Monitor user activity across platforms
- Synchronize user data between platforms

### 2. Device Management

- Track active devices for each user
- Remote logout functionality
- Monitor app version distribution
- Device activity tracking

### 3. Notifications System

- Send targeted notifications to specific users
- Send broadcast notifications to all users
- Topic-based notifications for groups
- Priority-based notification system

### 4. Data Synchronization

- Force sync between platforms
- Automatic data consistency checks
- Backup and restore functionality
- Real-time data updates

### 5. Trip Management

- Trip status updates and notifications
- Participant management
- Trip data synchronization
- Trip logs and history

## Cloud Functions

The integration is powered by Firebase Cloud Functions:

### Admin-Android Integration Functions

- `sendAdminNotification` - Send push notifications to Android devices
- `getAppStatistics` - Get Android app usage statistics
- `forceSyncAppData` - Force data synchronization between platforms
- `listBackups` - List all available backups

### User Management Functions

- `createUser` - Create a new user account
- `updateUserRole` - Update a user's role
- `getUserDevices` - Get all devices associated with a user
- `removeDevice` - Remove a device from user's account
- `logoutFromAllDevices` - Force logout from all devices

### Backup and Restore Functions

- `createFullBackup` - Create a full backup of all data
- `restoreFromBackup` - Restore data from a backup

### Classroom Functions

- `sendClassroomInvitation` - Send invitation to a student
- `sendClassroomInvitations` - Send invitations to multiple students

## Data Models

### User Device Model

```json
{
  "userId": "user123",
  "activeDevices": [
    {
      "deviceId": "device123",
      "deviceName": "Samsung Galaxy S21",
      "deviceModel": "SM-G991B",
      "osVersion": "Android 12",
      "appVersion": "1.2.0",
      "deviceToken": "fcm-token-xyz",
      "isActive": true,
      "lastLogin": "2023-07-15T10:30:00Z",
      "lastUpdated": "2023-07-15T10:30:00Z",
      "ipAddress": "192.168.1.100"
    }
  ],
  "lastUpdated": "2023-07-15T10:30:00Z"
}
```

### Notification Model

```json
{
  "title": "Important Update",
  "message": "Please update your app to the latest version",
  "priority": "high",
  "recipientId": "user123",
  "senderId": "admin456",
  "type": "ADMIN_NOTIFICATION",
  "timestamp": "2023-07-15T10:30:00Z",
  "isRead": false,
  "data": {
    "action": "OPEN_APP",
    "url": "/settings"
  }
}
```

### Sync Request Model

```json
{
  "requestedBy": "admin456",
  "timestamp": "2023-07-15T10:30:00Z",
  "syncType": "full",
  "targetUserIds": ["user123", "user456"],
  "status": "completed",
  "completedAt": "2023-07-15T10:35:00Z"
}
```

## Security

All integration functions implement strict security rules:

1. All API calls require authentication
2. Admin functions verify admin privileges
3. User-specific functions verify user ownership
4. Rate limiting is implemented to prevent abuse
5. All API calls are logged for audit purposes

## Implementation Details

### Android App Integration

The Android app implements:

- FCM for receiving notifications
- Automatic data synchronization
- User session management
- Device registration system

### Admin Web Integration

The Admin Web Interface implements:

- Dashboard for monitoring Android app usage
- Notification management system
- User and device management interface
- Data synchronization controls
- Backup and restore functionality

## Testing the Integration

To verify the integration is working:

1. Deploy the Firebase Cloud Functions
2. Login to the Admin Web Interface
3. Navigate to the Android App Status widget
4. Send a test notification to a device
5. Verify the notification is received on the Android app
6. Force a data sync and verify consistency

## Troubleshooting

Common integration issues and solutions:

- **Notifications not delivered**: Check FCM token validity and network connectivity
- **Data not syncing**: Check Firebase security rules and network connectivity
- **User not appearing in admin**: Verify user role is set correctly
- **Device not showing up**: Ensure device registration completed successfully

## References

- [Firebase Cloud Messaging Documentation](https://firebase.google.com/docs/cloud-messaging)
- [Firebase Cloud Functions Documentation](https://firebase.google.com/docs/functions)
- [Firebase Firestore Documentation](https://firebase.google.com/docs/firestore)