# TourApp Entity Relationship Diagram (Mermaid)

## Visual ERD using Mermaid Syntax

```mermaid
erDiagram
    USER {
        string uid PK
        string email
        string password
        string role
        string firstName
        string lastName
        string phoneNumber
        string profileImageUrl
        string course
        string section
        string yearLevel
        string studentId
        string department
        string specialization
        timestamp createdAt
        timestamp lastLogin
        boolean isEmailVerified
        array passwordHistory
        array emergencyContacts
    }
    
    TRIP {
        string id PK
        string title
        string description
        string destination
        date startDate
        date endDate
        string teacherId FK
        string status
        array students
        array pendingInvites
        array acceptedStudents
        array rejectedStudents
        object geofence
        array emergencyContacts
        timestamp createdAt
        timestamp updatedAt
    }
    
    GROUP {
        string id PK
        string name
        string description
        string teacherId FK
        string teacherName
        string groupCode
        timestamp createdAt
        timestamp updatedAt
        array studentIds
        array pendingInvites
        boolean isActive
        string subject
        string semester
        string yearLevel
    }
    
    LOCATION_DATA {
        string locationId PK
        string tripId FK
        string userId FK
        double latitude
        double longitude
        long timestamp
        float accuracy
        int batteryLevel
        boolean isSynced
    }
    
    MESSAGE {
        string id PK
        string senderId FK
        string senderName
        string senderLocation
        string content
        timestamp timestamp
        boolean isRead
        string senderAvatar
        string type
        timestamp editedAt
        boolean isEdited
        string replyTo
        map reactions
        array attachments
        boolean isDeleted
        map readBy
    }
    
    ANNOUNCEMENT {
        string id PK
        string groupId FK
        string authorId FK
        string authorName
        string authorEmail
        string authorAvatar
        string content
        array attachments
        long timestamp
        int commentCount
        boolean isEdited
        long editedAt
        boolean isDeleted
    }
    
    COMMENT {
        string id PK
        string announcementId FK
        string authorId FK
        string authorName
        string authorEmail
        string authorAvatar
        string content
        long timestamp
        boolean isEdited
        long editedAt
    }
    
    APP_NOTIFICATION {
        string id PK
        string title
        string message
        string type
        string recipientId FK
        string recipientRole
        string senderId FK
        boolean isRead
        timestamp timestamp
        map data
        timestamp readAt
        timestamp expiresAt
    }
    
    DEVICE_SESSION {
        string deviceId PK
        string deviceToken
        string deviceName
        string platform
        string appVersion
        timestamp lastActive
        timestamp loginTime
        boolean isActive
    }
    
    USER_DEVICE_INFO {
        string userId PK
        array activeDevices
        timestamp lastUpdated
    }
    
    GROUP_INVITATION {
        string id PK
        string groupId FK
        string groupName
        string groupCode
        string teacherId FK
        string teacherName
        string studentId FK
        string studentName
        string studentEmail
        string status
        timestamp sentAt
        timestamp respondedAt
        string message
    }
    
    EMERGENCY_CONTACT {
        string name
        string relationship
        string phoneNumber
        boolean isLocal
    }
    
    GEOFENCE_DATA {
        double latitude
        double longitude
        float radius
    }
    
    MESSAGE_ATTACHMENT {
        string id
        string type
        string url
        string name
        long size
        string thumbnailUrl
    }
    
    ANNOUNCEMENT_ATTACHMENT {
        string id
        string type
        string url
        string name
        long size
        string thumbnailUrl
    }
    
    PASSWORD_HISTORY_ENTRY {
        string passwordHash
        timestamp changedAt
    }

    %% Relationships
    USER ||--o{ TRIP : "creates"
    USER ||--o{ GROUP : "creates"
    USER ||--o{ LOCATION_DATA : "generates"
    USER ||--o{ MESSAGE : "sends"
    USER ||--o{ ANNOUNCEMENT : "creates"
    USER ||--o{ COMMENT : "creates"
    USER ||--o{ APP_NOTIFICATION : "receives"
    USER ||--|| USER_DEVICE_INFO : "has"
    USER ||--o{ GROUP_INVITATION : "receives"
    USER ||--o{ EMERGENCY_CONTACT : "has"
    USER ||--o{ PASSWORD_HISTORY_ENTRY : "has"
    
    TRIP ||--o{ LOCATION_DATA : "tracks"
    TRIP }o--o{ USER : "participants"
    TRIP ||--o{ EMERGENCY_CONTACT : "has"
    TRIP ||--|| GEOFENCE_DATA : "defines"
    
    GROUP ||--o{ ANNOUNCEMENT : "contains"
    GROUP ||--o{ GROUP_INVITATION : "sends"
    GROUP }o--o{ USER : "members"
    
    ANNOUNCEMENT ||--o{ COMMENT : "receives"
    ANNOUNCEMENT ||--o{ ANNOUNCEMENT_ATTACHMENT : "has"
    
    MESSAGE ||--o{ MESSAGE_ATTACHMENT : "has"
    
    USER_DEVICE_INFO ||--o{ DEVICE_SESSION : "tracks"
    
    GROUP_INVITATION }o--|| GROUP : "belongs_to"
    GROUP_INVITATION }o--|| USER : "invites"
```

## Key Relationships Summary

### Primary Relationships:
1. **User → Trip**: Teachers create trips, students participate
2. **User → Group**: Teachers create groups, students join
3. **Trip → LocationData**: Real-time location tracking during trips
4. **Group → Announcement**: Group communication
5. **Announcement → Comment**: Discussion on announcements
6. **User → Message**: Chat communication
7. **User → AppNotification**: System notifications

### Cardinalities:
- **One-to-Many**: User creates multiple trips/groups/announcements
- **Many-to-Many**: Students participate in multiple trips, belong to multiple groups
- **One-to-One**: User has one device info record
- **One-to-Many**: Trip tracks multiple location records

### Data Flow:
1. **Authentication**: User login with role-based access
2. **Trip Management**: Teacher creates → Students join → Location tracking
3. **Group Management**: Teacher creates → Students join → Announcements → Comments
4. **Communication**: Messages and notifications flow between users
5. **Safety**: Emergency contacts and geofencing for trip security






