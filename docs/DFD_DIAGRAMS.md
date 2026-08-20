# TourGuide System - Data Flow Diagrams (DFD)

This document contains the Data Flow Diagrams (DFD) Level 0 and Level 1 for the TourGuide Android Native and Web Application Tour Traveling Locator for Tourism Students of City College of Angeles.

---

## DFD LEVEL 0 - CONTEXT DIAGRAM

The context diagram shows the TourGuide system as a single process with external entities and their interactions.

**Notation: Gane & Sarson**

- External Entities: Rectangles
- Process: Rounded Rectangle (numbered)
- Data Flows: Labeled arrows

```mermaid
flowchart LR
    %% Left Side - External Entities (Rectangles)
    subgraph USERS[" "]
        direction TB
        STUDENT[Student]
        TEACHER[Teacher]
        ADMIN[Admin]
    end

    %% Center - Main System Process (Rounded Rectangle)
    SYSTEM([0<br/>TOURGUIDE System<br/>Android & Web Application])

    %% Right Side - External Services
    subgraph SERVICES[" "]
        direction TB
        FIREBASE[Firebase Services]
        GOOGLE[Google Maps API]
        TWILIO[Twilio SMS]
        SENDGRID[SendGrid Email]
    end

    %% Student Flows
    STUDENT -->|Login, Join trip,<br/>Chat, Location, SOS| SYSTEM
    SYSTEM -->|Auth response, Trip details,<br/>Messages, Map updates,<br/>Notifications| STUDENT

    %% Teacher Flows
    TEACHER -->|Login, Create/Edit trip,<br/>Update status, Chat,<br/>Classroom, Invitations| SYSTEM
    SYSTEM -->|Auth response, Location data,<br/>Dashboard alerts, Chat history,<br/>Trip monitoring| TEACHER

    %% Admin Flows
    ADMIN -->|Login, User management,<br/>Settings, Backup/Restore,<br/>Audit requests| SYSTEM
    SYSTEM -->|Auth response, User data,<br/>Activity logs, Backup data,<br/>Analytics| ADMIN

    %% System to Services
    SYSTEM <-->|User data, Trips,<br/>Messages, Locations| FIREBASE
    SYSTEM <-->|Places, Directions,<br/>Geocoding| GOOGLE
    SYSTEM -->|Emergency SMS| TWILIO
    SYSTEM -->|Email notifications| SENDGRID

    %% Styling - Gane & Sarson Notation
    style STUDENT fill:#E3F2FD,stroke:#1565C0,stroke-width:3px
    style TEACHER fill:#F3E5F5,stroke:#6A1B9A,stroke-width:3px
    style ADMIN fill:#EDE7F6,stroke:#4527A0,stroke-width:3px
    style SYSTEM fill:#C8E6C9,stroke:#2E7D32,stroke-width:4px
    style FIREBASE fill:#FFE0B2,stroke:#E65100,stroke-width:2px
    style GOOGLE fill:#C8E6C9,stroke:#1E8E3E,stroke-width:2px
    style TWILIO fill:#FFCDD2,stroke:#C62828,stroke-width:2px
    style SENDGRID fill:#BBDEFB,stroke:#0D47A1,stroke-width:2px
    style USERS fill:none,stroke:none
    style SERVICES fill:none,stroke:none
```

---

## DFD LEVEL 1 - DETAILED PROCESS DIAGRAM

Level 1 DFD breaks down the main system into 9 major processes with data stores and detailed data flows.

**Notation: Gane & Sarson**

- External Entities: Rectangles
- Processes: Rounded Rectangles (numbered 1-9)
- Data Stores: Open-ended Rectangles (D1-D7)
- Data Flows: Labeled arrows

```mermaid
flowchart LR
    %% External Entities - Rectangles (User Actors)
    subgraph ENTITIES[" "]
        direction TB
        STUDENT[Student]
        TEACHER[Teacher]
        ADMIN[Admin]
    end

    %% Core Processes - Rounded Rectangles
    subgraph CORE["Core Processes"]
        direction TB
        P1([1<br/>Authentication<br/>& Registration])
        P2([2<br/>Trip<br/>Management])
        P3([3<br/>Location<br/>Tracking])
        P4([4<br/>Group Chat<br/>& Messaging])
        P5([5<br/>Emergency<br/>SOS])
    end

    %% Admin & Support Processes - Rounded Rectangles
    subgraph SUPPORT["Admin & Support Processes"]
        direction TB
        P6([6<br/>User<br/>Management])
        P7([7<br/>Monitoring<br/>& Alerts])
        P8([8<br/>Data Backup<br/>& Restore])
        P9([9<br/>Push<br/>Notifications])
    end

    %% Data Stores - Open-ended Rectangles (using trapezoid approximation)
    subgraph DATASTORES["Data Stores"]
        direction TB
        DS1[/D1: User Accounts - Firebase Auth/]
        DS2[/D2: Trips Database - Firestore/]
        DS3[/D3: Location Data - Realtime DB/]
        DS4[/D4: Messages - Firestore/]
        DS5[/D5: User Profiles - Firestore/]
        DS6[/D6: System Logs - Firestore/]
        DS7[/D7: Media Storage - Firebase Storage/]
    end

    %% External Service Entities - Rectangles
    subgraph SERVICES[" "]
        direction TB
        FIREBASE[Firebase Services]
        GOOGLE[Google Maps API]
        TWILIO[Twilio SMS]
        SENDGRID[SendGrid Email]
    end

    %% Student to Processes
    STUDENT -->|Login| P1
    STUDENT -->|Join trip| P2
    STUDENT -->|GPS data| P3
    STUDENT -->|Chat| P4
    STUDENT -->|SOS| P5
    P1 -->|Auth status| STUDENT
    P2 -->|Trip info| STUDENT
    P3 -->|Confirmation| STUDENT
    P4 -->|Messages| STUDENT
    P9 -->|Notifications| STUDENT

    %% Teacher to Processes
    TEACHER -->|Login| P1
    TEACHER -->|Create trip| P2
    TEACHER -->|Monitor| P7
    TEACHER -->|Chat| P4
    P1 -->|Auth status| TEACHER
    P2 -->|Confirmation| TEACHER
    P7 -->|Live data| TEACHER
    P4 -->|Messages| TEACHER
    P9 -->|Alerts| TEACHER

    %% Admin to Processes
    ADMIN -->|Login| P1
    ADMIN -->|Manage users| P6
    ADMIN -->|Backup/Restore| P8
    P1 -->|Auth status| ADMIN
    P6 -->|User data| ADMIN
    P8 -->|Files| ADMIN
    P9 -->|Notifications| ADMIN

    %% Process to Data Store
    P1 <-->|Credentials| DS1
    P1 <-->|Profiles| DS5
    P2 <-->|Trip data| DS2
    P2 <-->|Media| DS7
    P3 <-->|Location| DS3
    P4 <-->|Messages| DS4
    P5 <-->|Contacts| DS5
    P5 -->|SOS logs| DS6
    P6 <-->|Users| DS1
    P6 <-->|Profiles| DS5
    P6 -->|Activity| DS6
    P7 <-->|Locations| DS3
    P7 <-->|Trips| DS2
    P7 -->|Alerts| DS6
    P8 <-->|All data| DS2 
    P8 <-->|Profiles| DS5
    P8 <-->|Logs| DS6
    P9 <-->|Settings| DS5
    P9 -->|Sent logs| DS6

    %% Inter-Process
    P1 -.->|User data| P2
    P1 -.->|Role| P6
    P2 -.->|Trip info| P7
    P2 -.->|Participants| P3
    P2 -.->|Group| P4
    P3 -.->|Updates| P7
    P4 -.->|New msg| P9
    P5 -.->|Alert| P9
    P7 -.->|Triggers| P9

    %% Processes to External Services
    P1 <-->|Authentication requests| FIREBASE
    P2 <-->|Trip data sync| FIREBASE
    P3 <-->|Location updates| FIREBASE
    P4 <-->|Message sync| FIREBASE
    P2 -->|Places search| GOOGLE
    P7 -->|Map display| GOOGLE
    P5 -->|Emergency SMS| TWILIO
    P6 -->|Account emails| SENDGRID
    P9 -->|Notification emails| SENDGRID

%% Styling - Gane & Sarson Notation
    style STUDENT fill:#E3F2FD,stroke:#1565C0,stroke-width:3px
    style TEACHER fill:#F3E5F5,stroke:#6A1B9A,stroke-width:3px
    style ADMIN fill:#EDE7F6,stroke:#4527A0,stroke-width:3px

    style P1 fill:#C8E6C9,stroke:#2E7D32,stroke-width:2px
    style P2 fill:#C8E6C9,stroke:#2E7D32,stroke-width:2px
    style P3 fill:#C8E6C9,stroke:#2E7D32,stroke-width:2px
    style P4 fill:#C8E6C9,stroke:#2E7D32,stroke-width:2px
    style P5 fill:#FFCDD2,stroke:#C62828,stroke-width:2px
    style P6 fill:#BBDEFB,stroke:#1565C0,stroke-width:2px
    style P7 fill:#FFE0B2,stroke:#E65100,stroke-width:2px
    style P8 fill:#BBDEFB,stroke:#1565C0,stroke-width:2px
    style P9 fill:#FFE0B2,stroke:#E65100,stroke-width:2px

    style DS1 fill:#FFF9C4,stroke:#F57F17,stroke-width:2px
    style DS2 fill:#FFF9C4,stroke:#F57F17,stroke-width:2px
    style DS3 fill:#FFF9C4,stroke:#F57F17,stroke-width:2px
    style DS4 fill:#FFF9C4,stroke:#F57F17,stroke-width:2px
    style DS5 fill:#FFF9C4,stroke:#F57F17,stroke-width:2px
    style DS6 fill:#FFF9C4,stroke:#F57F17,stroke-width:2px
    style DS7 fill:#FFF9C4,stroke:#F57F17,stroke-width:2px

    style FIREBASE fill:#FFE0B2,stroke:#E65100,stroke-width:2px
    style GOOGLE fill:#C8E6C9,stroke:#1E8E3E,stroke-width:2px
    style TWILIO fill:#FFCDD2,stroke:#C62828,stroke-width:2px
    style SENDGRID fill:#BBDEFB,stroke:#0D47A1,stroke-width:2px

    style ENTITIES fill:#F5F5F5,stroke:#757575,stroke-width:2px,stroke-dasharray: 5 5
    style SERVICES fill:#F5F5F5,stroke:#757575,stroke-width:2px,stroke-dasharray: 5 5
    style DATASTORES fill:#FFFDE7,stroke:#F9A825,stroke-width:2px,stroke-dasharray: 5 5
```

---

## DFD PROCESS DESCRIPTIONS

### Process 1: Authentication & Registration

- **Input:** Login credentials, registration data
- **Output:** Authentication status, user tokens
- **Description:** Handles user login, registration, and session management using Firebase Authentication. Validates email domains (cca.edu.ph) and assigns user roles.

### Process 2: Trip Management

- **Input:** Trip details, participant lists, trip updates
- **Output:** Trip confirmation, trip data
- **Description:** Manages creation, editing, and deletion of trips. Handles trip status updates (upcoming, ongoing, completed), participant management, and trip scheduling.

### Process 3: Location Tracking

- **Input:** GPS coordinates from students
- **Output:** Location confirmation, location history
- **Description:** Captures and stores real-time location data from students during active trips. Uses Firebase Realtime Database for live updates and geofencing.

### Process 4: Group Chat & Messaging

- **Input:** Text messages, media files
- **Output:** Delivered messages, message history
- **Description:** Facilitates real-time group communication within trips. Stores messages in Firestore and supports text and media sharing.

### Process 5: Emergency SOS

- **Input:** SOS button press, student location
- **Output:** SOS confirmation, emergency alerts
- **Description:** Processes emergency situations. Triggers SMS notifications to teachers and emergency contacts via Twilio, logs incidents, and displays alerts on monitoring dashboard.

### Process 6: User Management

- **Input:** User CRUD operations, role assignments
- **Output:** User data, operation confirmations
- **Description:** Admin-exclusive process for managing user accounts, updating profiles, assigning roles, and monitoring user activity across the system.

### Process 7: Monitoring & Alerts

- **Input:** Location data, trip status, geofence breaches
- **Output:** Live monitoring dashboard, alert notifications
- **Description:** Provides real-time monitoring for teachers. Tracks student locations, detects geofence violations, and generates alerts for various trip events.

### Process 8: Data Backup & Restore

- **Input:** Backup requests, restore commands
- **Output:** Backup files, restore confirmations
- **Description:** Admin tool for backing up and restoring system data including trips, users, and logs. Supports JSON export/import functionality.

### Process 9: Push Notifications

- **Input:** Notification triggers, user preferences
- **Output:** Push notifications, email alerts
- **Description:** Sends notifications via Firebase Cloud Messaging (FCM) and email via SendGrid. Handles trip updates, chat messages, SOS alerts, and system announcements.

---

## DATA STORE DESCRIPTIONS

### D1: User Accounts (Firebase Auth)

- **Contents:** User credentials, authentication tokens, email verification status
- **Access:** Processes 1, 6

### D2: Trips Database (Firestore)

- **Contents:** Trip details, schedules, locations, geofences, participant lists, trip status
- **Access:** Processes 2, 7, 8

### D3: Location Data (Realtime DB)

- **Contents:** Real-time GPS coordinates, location history, timestamps
- **Access:** Processes 3, 7

### D4: Messages (Firestore)

- **Contents:** Chat messages, timestamps, sender info, media references
- **Access:** Process 4

### D5: User Profiles (Firestore)

- **Contents:** User information, roles, contact details, preferences, emergency contacts
- **Access:** Processes 1, 5, 6, 8, 9

### D6: System Logs (Firestore)

- **Contents:** Activity logs, SOS incidents, alerts history, audit trails
- **Access:** Processes 5, 6, 7, 8, 9

### D7: Media Storage (Firebase Storage)

- **Contents:** Trip photos, chat media files, user profile pictures
- **Access:** Process 2

---

## EXTERNAL ENTITIES

### Student

- **Role:** Mobile app user (student role)
- **Interactions:** Login, join trips, share location, chat, trigger SOS
- **Data Provided:** Credentials, location, messages, SOS alerts
- **Data Received:** Authentication, trip info, messages, notifications, alerts

### Teacher

- **Role:** Mobile app user (teacher role)
- **Interactions:** Login, create trips, monitor students, chat, receive alerts
- **Data Provided:** Credentials, trip data, messages, monitoring requests
- **Data Received:** Authentication, student locations, alerts, trip updates, messages

### Admin

- **Role:** Web portal user (admin role)
- **Interactions:** Login, manage users, configure system, backup/restore data
- **Data Provided:** Credentials, user management commands, system settings, backup requests
- **Data Received:** Authentication, user data, system logs, backup files, analytics

---

## NOTES

- **Adaptive Layout:** Diagrams use top-to-bottom (TB) flowchart orientation for better readability
- **Color Coding:**
  - External Entities: Blue (Student), Purple (Teacher), Deep Purple (Admin)
  - Processes: Green (standard processes), Red (emergency SOS), Orange (monitoring/notifications)
  - Data Stores: Yellow/cream background with orange borders
- **Data Flow Labels:** All arrows are labeled with specific data descriptions
- **Process Numbering:** Follows standard DFD convention with numbered circles
- **Data Store Numbering:** Uses D1-D7 convention with descriptive names and technology stack

---

## RENDERING INSTRUCTIONS

To view these diagrams:

1. Use Mermaid Live Editor: https://mermaid.live
2. VS Code with Mermaid extension
3. GitHub markdown viewer (supports Mermaid)
4. Any markdown viewer with Mermaid support

For thesis documentation:

- Export diagrams as PNG or SVG from Mermaid Live Editor
- Recommended size: 1920x1080 or higher for clarity
- Use landscape orientation for better flow visualization
