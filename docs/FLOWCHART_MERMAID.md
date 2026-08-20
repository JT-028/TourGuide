# TourGuide Application System Flowcharts (Mermaid)

This document contains all flowcharts in Mermaid code format. You can render these using:

- VS Code with Mermaid extension
- Mermaid Live Editor (https://mermaid.live)
- Any Markdown viewer that supports Mermaid

---

## PART 1: SYSTEM OVERVIEW FLOWCHART

```mermaid
flowchart TB
    subgraph Users["👥 USERS"]
        USER[User]
    end

    USER --> STUDENT[Student<br/>Mobile App]
    USER --> TEACHER[Teacher<br/>Mobile App]
    USER --> ADMIN[Admin<br/>Web Portal]

    STUDENT --> FIREBASE
    TEACHER --> FIREBASE
    ADMIN --> FIREBASE

    subgraph FIREBASE["☁️ FIREBASE BACKEND"]
        AUTH[Authentication]
        FIRESTORE[Firestore<br/>Database]
        RTDB[Realtime DB<br/>Live Tracking]
        FCM[Cloud Messaging<br/>FCM]
        STORAGE[Storage]
    end

    FIREBASE --> GOOGLE[Google Maps<br/>Places API]
    FIREBASE --> TWILIO[Twilio<br/>SMS SOS]
    FIREBASE --> SENDGRID[SendGrid<br/>Emails]

    STUDENT -.->|Continue| A((A))
    ADMIN -.->|Continue| B((B))

    style FIREBASE fill:#FFA726,stroke:#E65100
    style Users fill:#42A5F5,stroke:#1565C0
    style A fill:#4CAF50,stroke:#2E7D32,color:#fff
    style B fill:#4CAF50,stroke:#2E7D32,color:#fff
```

---

## PART 2: ANDROID APP - AUTHENTICATION FLOW

```mermaid
flowchart TB
    A((A)) --> LAUNCH[App Launch]
    LAUNCH --> SPLASH[Splash Screen<br/>Loading & Auth Check]

    SPLASH --> FIRST{First Time<br/>User?}

    FIRST -->|YES| ONBOARD[Onboarding Screen<br/>App Introduction]
    FIRST -->|NO| LOGGED
    ONBOARD --> LOGGED

    LOGGED{Already<br/>Logged In?}

    LOGGED -->|YES| CHECKROLE
    LOGGED -->|NO| LOGIN[Login Screen<br/>Email/Password]

    LOGIN --> VALIDEMAIL{@cca.edu.ph<br/>email?}

    VALIDEMAIL -->|NO| ERROR1[Error: Only<br/>@cca.edu.ph allowed]
    ERROR1 --> LOGIN

    VALIDEMAIL -->|YES| HASACCOUNT{Has<br/>Account?}

    HASACCOUNT -->|NO| C((C))
    HASACCOUNT -->|YES| CHECKROLE

    CHECKROLE{Check User<br/>Role}

    CHECKROLE -->|STUDENT| D((D))
    CHECKROLE -->|TEACHER| E((E))

    style A fill:#4CAF50,stroke:#2E7D32,color:#fff
    style C fill:#4CAF50,stroke:#2E7D32,color:#fff
    style D fill:#4CAF50,stroke:#2E7D32,color:#fff
    style E fill:#4CAF50,stroke:#2E7D32,color:#fff
    style SPLASH fill:#2196F3,stroke:#1565C0,color:#fff
    style LOGIN fill:#2196F3,stroke:#1565C0,color:#fff
```

---

## PART 3: ANDROID APP - REGISTRATION FLOW

```mermaid
flowchart TB
    C((C)) --> ROLESELECT[Role Selection Screen]

    ROLESELECT --> STUDENT_SIGNUP[Student Signup Screen]
    ROLESELECT --> TEACHER_SIGNUP[Teacher Signup Screen]

    STUDENT_SIGNUP --> DETAILS
    TEACHER_SIGNUP --> DETAILS

    DETAILS[Enter Details<br/>• First Name<br/>• Last Name<br/>• Email<br/>• Password<br/>• Phone Number<br/>• Emergency Contact]

    DETAILS --> VALIDATE[Validate Input]

    VALIDATE --> VALID{Valid<br/>Input?}

    VALID -->|NO| SHOWERROR[Show Error Message]
    SHOWERROR --> DETAILS

    VALID -->|YES| CREATEAUTH[Create Account<br/>Firebase Auth]

    CREATEAUTH --> CREATEPROFILE[Create User Profile<br/>Firestore]

    CREATEPROFILE --> SUCCESS{Registration<br/>Successful?}

    SUCCESS -->|NO| SHOWERROR

    SUCCESS -->|YES| NAVIGATE[Navigate to Role<br/>Based Dashboard]

    NAVIGATE --> D((D))
    NAVIGATE --> E((E))

    style C fill:#4CAF50,stroke:#2E7D32,color:#fff
    style D fill:#4CAF50,stroke:#2E7D32,color:#fff
    style E fill:#4CAF50,stroke:#2E7D32,color:#fff
    style CREATEAUTH fill:#FF9800,stroke:#E65100,color:#fff
    style CREATEPROFILE fill:#FF9800,stroke:#E65100,color:#fff
```

---

## PART 4: STUDENT FLOW

```mermaid
flowchart TB
    D((D)) --> DASHBOARD[Student Dashboard]

    subgraph TABS["Dashboard Tabs"]
        EXPLORE[Explore Tab]
        TRIPS[Trips Tab]
        CLASSROOMS[Classrooms Tab]
        PROFILE[Profile Tab]
    end

    DASHBOARD --> EXPLORE
    DASHBOARD --> TRIPS
    DASHBOARD --> CLASSROOMS
    DASHBOARD --> PROFILE
    DASHBOARD --> SETTINGS[Settings]

    EXPLORE --> LANDMARKS[View Nearby Landmarks<br/>Google Places API]
    LANDMARKS --> LANDMARKDETAIL[Landmark Details]
    LANDMARKDETAIL --> ARNAV[AR Navigation<br/>Live View]

    TRIPS --> TRIPLIST[View List of Trips]
    TRIPLIST --> SELECTTRIP{Select<br/>Trip?}
    SELECTTRIP -->|YES| TRIPDETAILS[Trip Details Screen]

    TRIPDETAILS --> ONGOING{Trip Status =<br/>ONGOING?}

    ONGOING -->|YES| ACTIVEOPTIONS[Active Trip Options<br/>• Group Chat<br/>• Locator<br/>• SOS Button]

    ACTIVEOPTIONS --> F((F))
    ACTIVEOPTIONS --> G((G))

    CLASSROOMS --> VIEWCLASSROOMS[View Joined Classrooms]

    PROFILE --> VIEWPROFILE[View/Edit Profile]
    VIEWPROFILE --> PERSONALINFO[Personal Information]
    PERSONALINFO --> CHANGEPASS[Change Password]

    SETTINGS --> APPCONFIG[App Config & Preferences]

    style D fill:#4CAF50,stroke:#2E7D32,color:#fff
    style F fill:#4CAF50,stroke:#2E7D32,color:#fff
    style G fill:#4CAF50,stroke:#2E7D32,color:#fff
    style DASHBOARD fill:#2196F3,stroke:#1565C0,color:#fff
```

---

## PART 5: TEACHER FLOW

```mermaid
flowchart TB
    E((E)) --> DASHBOARD[Teacher Dashboard]

    subgraph TABS["Dashboard Tabs"]
        DASHTAB[Dashboard Tab]
        TRIPSTAB[Trips Tab]
        INBOXTAB[Inbox Tab]
        PROFILETAB[Profile Tab]
    end

    DASHBOARD --> DASHTAB
    DASHBOARD --> TRIPSTAB
    DASHBOARD --> INBOXTAB
    DASHBOARD --> PROFILETAB
    DASHBOARD --> SETTINGS[Settings]

    DASHTAB --> OVERVIEW[Overview<br/>• Stats<br/>• Quick Actions]

    TRIPSTAB --> TRIPOPTIONS[• My Trips<br/>• Suggested Trips<br/>• Create New]

    TRIPOPTIONS --> MYTRIPS[View My Trips]
    TRIPOPTIONS --> SUGGESTED[Suggested Trips]
    TRIPOPTIONS --> CREATETRIP[Create New Trip]

    CREATETRIP --> ENTERDETAILS[Enter Trip Details<br/>• Trip Name<br/>• Description<br/>• Date/Time<br/>• Location<br/>• Geofence<br/>• Participants]

    ENTERDETAILS --> SAVETRIP[Save Trip<br/>Firestore]

    MYTRIPS --> TRIPDETAILS[Trip Details Screen]
    SAVETRIP --> TRIPDETAILS

    TRIPDETAILS --> EDITTRIP[Edit Trip]
    TRIPDETAILS --> MANAGETRIP[Manage Trip]

    MANAGETRIP --> ACTIONS[Trip Actions<br/>• Start Trip<br/>• Monitor<br/>• Group Chat<br/>• End Trip<br/>• Cancel Trip]

    ACTIONS --> H((H))

    INBOXTAB --> NOTIFICATIONS[Notifications & Messages]

    PROFILETAB --> VIEWPROFILE[View/Edit Profile]

    style E fill:#4CAF50,stroke:#2E7D32,color:#fff
    style H fill:#4CAF50,stroke:#2E7D32,color:#fff
    style DASHBOARD fill:#9C27B0,stroke:#6A1B9A,color:#fff
```

---

## PART 6: GROUP CHAT FLOW

```mermaid
flowchart TB
    F((F)) --> TRIPDETAILS[Trip Details]

    TRIPDETAILS --> OPENCHAT[Open Group Chat]

    OPENCHAT --> CHATSCREEN[Group Chat Screen]

    subgraph CHATUI["Chat Interface"]
        MESSAGES[Messages List<br/>User1: Hello<br/>User2: Hi there!<br/>User1: Ready to go?]
        INPUT[Type message... SEND]
    end

    CHATSCREEN --> MESSAGES
    CHATSCREEN --> INPUT

    CHATSCREEN --> SENDMSG[Send Message]
    CHATSCREEN --> VIEWMSG[View Message]
    CHATSCREEN --> RECEIVEMSG[Receive New Message]
    CHATSCREEN --> BACK[Back]

    SENDMSG --> SAVEFIRESTORE[Save to Firestore]
    SAVEFIRESTORE --> PUSHFCM[Push to Participants<br/>FCM]

    VIEWMSG --> MARKREAD[Mark as Read]

    RECEIVEMSG --> REALTIME[Real-time Update<br/>Listener]
    REALTIME --> UPDATEUI[Update UI<br/>Add Message to List]

    BACK --> RETURN[Return to Previous Screen]

    style F fill:#4CAF50,stroke:#2E7D32,color:#fff
    style CHATSCREEN fill:#00BCD4,stroke:#00838F,color:#fff
    style SAVEFIRESTORE fill:#FF9800,stroke:#E65100,color:#fff
```

---

## PART 7: STUDENT LOCATOR & LOCATION TRACKING

```mermaid
flowchart TB
    G((G)) --> JOINTRIP[Student Joins Ongoing Trip]

    JOINTRIP --> REQUESTPERM[Request Location Permission]

    REQUESTPERM --> PERMGRANTED{Permission<br/>Granted?}

    PERMGRANTED -->|NO| PERMERROR[Show Error<br/>Location Required]

    PERMGRANTED -->|YES| STARTSERVICE[Start Location Service<br/>Foreground Service]

    STARTSERVICE --> TRACKLOOP

    subgraph TRACKLOOP["Location Tracking Loop"]
        GETGPS[Get GPS Coordinates<br/>Every 30 seconds]
        UPLOAD[Upload to Firebase<br/>Realtime Database<br/>/trips/tripId/participants/userId]
        CHECKGEO[Check Geofence Boundary]
        OUTSIDE{Outside<br/>Geofence?}
        SENDALERT[Send Geofence<br/>Breach Alert FCM]
        NOTIFY[Notify Teacher]
    end

    GETGPS --> UPLOAD
    UPLOAD --> CHECKGEO
    CHECKGEO --> OUTSIDE
    OUTSIDE -->|YES| SENDALERT
    SENDALERT --> NOTIFY
    OUTSIDE -->|NO| NOTIFY
    NOTIFY -.->|Repeat| GETGPS

    TRACKLOOP --> OPENLOCATOR[Open Student Locator Map<br/>See other participants]

    style G fill:#4CAF50,stroke:#2E7D32,color:#fff
    style STARTSERVICE fill:#F44336,stroke:#C62828,color:#fff
    style UPLOAD fill:#FF9800,stroke:#E65100,color:#fff
```

---

## PART 8: TRIP MONITORING FLOW (TEACHER)

```mermaid
flowchart TB
    H((H)) --> OPENMONITOR[Teacher Opens Trip Monitoring]

    OPENMONITOR --> MONITORSCREEN[Trip Monitoring Screen]

    subgraph MAPVIEW["Live Map View"]
        MAP[Geofence Area with<br/>📍Student1<br/>📍Student2<br/>📍Student3<br/>⚠️Student4 Outside]
    end

    subgraph LISTVIEW["Participant List"]
        LIST[✅ Student1 - Inside<br/>✅ Student2 - Inside<br/>✅ Student3 - Inside<br/>⚠️ Student4 - OUTSIDE]
    end

    MONITORSCREEN --> MAPVIEW
    MONITORSCREEN --> LISTVIEW

    MONITORSCREEN --> REALTIME[Real-time Update]
    MONITORSCREEN --> RECEIVEALERT[Receive Alert]
    MONITORSCREEN --> ACTIONS[Actions]

    REALTIME --> LISTEN[Listen to Firebase Realtime DB]
    LISTEN --> UPDATEMARKERS[Update Map Markers]

    RECEIVEALERT --> ALERTTYPE{Alert Type?}

    ALERTTYPE -->|GEOFENCE BREACH| SHOWWARNING[Show Warning on Map]
    ALERTTYPE -->|SOS| SHOWSOS[Show SOS Alert +<br/>Student Location]

    SHOWSOS --> SENDSMS[Send SMS to<br/>Emergency Contacts<br/>Twilio]

    ACTIONS --> OPENCHAT[Open Group Chat]
    ACTIONS --> SENDMESSAGE[Send Message to Student]
    ACTIONS --> ENDTRIP[End Trip]
    ACTIONS --> CANCELTRIP[Cancel Trip]

    ENDTRIP --> UPDATESTATUS[Update Status to<br/>COMPLETED Firestore]

    style H fill:#4CAF50,stroke:#2E7D32,color:#fff
    style MONITORSCREEN fill:#9C27B0,stroke:#6A1B9A,color:#fff
    style SHOWSOS fill:#F44336,stroke:#C62828,color:#fff
```

---

## PART 9: EMERGENCY SOS FLOW

```mermaid
flowchart TB
    PRESS[Student Presses SOS Button]

    PRESS --> CONFIRM[Confirm SOS?<br/>YES / NO]

    CONFIRM --> CONFIRMED{Confirmed?}

    CONFIRMED -->|NO| CANCEL[Cancel]

    CONFIRMED -->|YES| CAPTURE[Capture SOS Data<br/>• Current GPS Location<br/>• Timestamp<br/>• Student ID<br/>• Trip ID<br/>• Battery Level]

    CAPTURE --> SAVESOS[Save SOS to Firestore<br/>Create SOS Document]

    SAVESOS --> SENDPUSH[Send Push Notification<br/>to Teacher FCM]
    SAVESOS --> SENDSMS[Send SMS Twilio]

    SENDPUSH --> TEACHERRECEIVES[Teacher Receives Alert]

    SENDSMS --> SMSDETAILS[SMS Message:<br/>EMERGENCY!<br/>Student Name needs help<br/>at Location<br/>Map: Link]

    SMSDETAILS --> EMERGENCYCONTACTS[To:<br/>• Emergency Contact 1<br/>• Emergency Contact 2]

    TEACHERRECEIVES --> OPENMONITORING[Open Trip Monitoring<br/>Auto-focus on student]

    OPENMONITORING --> TAKEACTION[Take Action:<br/>• Call Student<br/>• Send Message<br/>• Navigate to Location]

    style PRESS fill:#F44336,stroke:#C62828,color:#fff
    style CAPTURE fill:#FF9800,stroke:#E65100,color:#fff
    style SAVESOS fill:#FF9800,stroke:#E65100,color:#fff
    style SENDSMS fill:#4CAF50,stroke:#2E7D32,color:#fff
```

---

## PART 10: ADMIN WEBSITE - AUTHENTICATION FLOW

```mermaid
flowchart TB
    B((B)) --> ACCESS[Access Admin Website]

    ACCESS --> LOGINPAGE[Login Page<br/>index.html]

    LOGINPAGE --> ENTERCREDS[Enter Email & Password]

    ENTERCREDS --> FORGOT{Forgot<br/>Password?}

    FORGOT -->|YES| FORGOTPAGE[Forgot Password Page]
    FORGOTPAGE --> SENDRESET[Send Reset Email<br/>Firebase]
    SENDRESET --> ENTERCREDS

    FORGOT -->|NO| FIREBASEAUTH[Firebase Authentication]

    FIREBASEAUTH --> AUTHSUCCESS{Auth<br/>Successful?}

    AUTHSUCCESS -->|NO| SHOWERROR[Show Error Message]
    SHOWERROR --> ENTERCREDS

    AUTHSUCCESS -->|YES| CHECKPERMS[Check User Permissions<br/>1. Get user document<br/>2. Verify role = admin<br/>3. Check email domain]

    CHECKPERMS --> ISADMIN{Is Admin<br/>User?}

    ISADMIN -->|NO| ACCESSDENIED[Access Denied<br/>Force Logout]

    ISADMIN -->|YES| REDIRECT[Redirect to Dashboard<br/>dashboard.html]

    REDIRECT --> I((I))

    style B fill:#4CAF50,stroke:#2E7D32,color:#fff
    style I fill:#4CAF50,stroke:#2E7D32,color:#fff
    style LOGINPAGE fill:#673AB7,stroke:#4527A0,color:#fff
    style CHECKPERMS fill:#FF9800,stroke:#E65100,color:#fff
```

---

## PART 11: ADMIN WEBSITE - DASHBOARD & NAVIGATION

```mermaid
flowchart TB
    I((I)) --> DASHBOARD[Admin Dashboard]

    subgraph DASHCONTENT["Dashboard Content"]
        STATS[Statistics<br/>• Total Users<br/>• Active Trips<br/>• Online Users]
        FEED[Activity Feed<br/>• Recent Logins<br/>• Trip Updates]
        QUICK[Quick Actions<br/>• Add User<br/>• View Trips]
    end

    DASHBOARD --> STATS
    DASHBOARD --> FEED
    DASHBOARD --> QUICK

    subgraph SIDEBAR["Sidebar Menu"]
        USERMGMT[User Management]
        REGISTER[Register Users]
        TRIPMGMT[Trip Management]
        BACKUP[Data Backup]
        SETTINGS[Settings]
        ADMINREG[Admin Register]
    end

    DASHBOARD --> USERMGMT
    DASHBOARD --> REGISTER
    DASHBOARD --> TRIPMGMT
    DASHBOARD --> BACKUP
    DASHBOARD --> SETTINGS
    DASHBOARD --> ADMINREG

    USERMGMT --> J((J))
    REGISTER --> K((K))
    TRIPMGMT --> L((L))
    BACKUP --> M((M))
    SETTINGS --> N((N))
    ADMINREG --> O((O))

    style I fill:#4CAF50,stroke:#2E7D32,color:#fff
    style J fill:#4CAF50,stroke:#2E7D32,color:#fff
    style K fill:#4CAF50,stroke:#2E7D32,color:#fff
    style L fill:#4CAF50,stroke:#2E7D32,color:#fff
    style M fill:#4CAF50,stroke:#2E7D32,color:#fff
    style N fill:#4CAF50,stroke:#2E7D32,color:#fff
    style O fill:#4CAF50,stroke:#2E7D32,color:#fff
    style DASHBOARD fill:#673AB7,stroke:#4527A0,color:#fff
```

---

## PART 12: ADMIN - USER MANAGEMENT FLOW

```mermaid
flowchart TB
    J((J)) --> USERMGMTPAGE[User Management Page]

    USERMGMTPAGE --> LOADTABLE[Load Users Table<br/>DataTables with real-time sync]

    LOADTABLE --> TABLE[Users Table<br/>NAME | EMAIL | ROLE | STATUS | ACTIONS]

    subgraph FILTERS["Filters & Search"]
        ROLEFILTER[Filter by Role]
        STATUSFILTER[Filter by Status]
        SEARCH[Search]
    end

    TABLE --> FILTERS

    TABLE --> VIEWUSER[View User Details]
    TABLE --> EDITUSER[Edit User]
    TABLE --> DELETEUSER[Delete User]

    VIEWUSER --> MODAL[Show Modal<br/>• Name<br/>• Email<br/>• Role<br/>• Phone<br/>• Emergency Contacts<br/>• Created<br/>• Last Login]

    EDITUSER --> EDITMODAL[Show Edit Modal]
    EDITMODAL --> EDITFIELDS[Edit Fields<br/>• First Name<br/>• Last Name<br/>• Phone<br/>• Role<br/>• Status]
    EDITFIELDS --> SAVECHANGES[Save Changes<br/>Firestore]
    SAVECHANGES --> SUCCESS1[Show Success Message]

    DELETEUSER --> CONFIRMDELETE[Confirm Deletion]
    CONFIRMDELETE --> DELETECONFIRMED{Confirmed?}
    DELETECONFIRMED -->|NO| CANCELDELETE[Cancel]
    DELETECONFIRMED -->|YES| DELETEFROM[Delete From<br/>• Firebase Auth<br/>• Firestore]
    DELETEFROM --> SUCCESS2[Show Success Message]

    style J fill:#4CAF50,stroke:#2E7D32,color:#fff
    style USERMGMTPAGE fill:#673AB7,stroke:#4527A0,color:#fff
    style SAVECHANGES fill:#FF9800,stroke:#E65100,color:#fff
    style DELETEFROM fill:#F44336,stroke:#C62828,color:#fff
```

---

## PART 13: ADMIN - REGISTER USERS FLOW

```mermaid
flowchart TB
    K((K)) --> REGISTERPAGE[Register Users Page]

    REGISTERPAGE --> SINGLE[Single User Registration]
    REGISTERPAGE --> BULK[Bulk Import CSV File]

    SINGLE --> FILLFORM[Fill Form:<br/>• First Name<br/>• Last Name<br/>• Email<br/>• Password<br/>• Role<br/>• Phone opt]

    BULK --> UPLOADCSV[Upload CSV:<br/>Required Columns:<br/>email, firstName,<br/>lastName, role, password]

    FILLFORM --> VALIDEMAIL{Valid<br/>@cca.edu.ph?}

    VALIDEMAIL -->|NO| EMAILERROR[Show Error<br/>Invalid Email]
    EMAILERROR --> FILLFORM

    VALIDEMAIL -->|YES| CREATEACCOUNT[Create Account<br/>1. Firebase Auth<br/>2. Firestore Profile]

    UPLOADCSV --> PARSECSV[Parse & Validate CSV Data]
    PARSECSV --> PREVIEW[Show Preview Table]
    PREVIEW --> ALLVALID{All Valid?}

    ALLVALID -->|NO| HIGHLIGHT[Highlight Invalid Rows]
    HIGHLIGHT --> UPLOADCSV

    ALLVALID -->|YES| BULKCREATE[Bulk Create Accounts<br/>Loop through valid rows]

    BULKCREATE --> PROGRESS[Show Progress Bar]

    CREATEACCOUNT --> SENDEMAIL[Send Welcome Email opt]

    SENDEMAIL --> SUMMARY
    PROGRESS --> SUMMARY[Show Success Summary<br/>X users created successfully]

    style K fill:#4CAF50,stroke:#2E7D32,color:#fff
    style REGISTERPAGE fill:#673AB7,stroke:#4527A0,color:#fff
    style CREATEACCOUNT fill:#FF9800,stroke:#E65100,color:#fff
    style BULKCREATE fill:#FF9800,stroke:#E65100,color:#fff
```

---

## PART 14: ADMIN - TRIP MANAGEMENT FLOW

```mermaid
flowchart TB
    L((L)) --> TRIPMGMTPAGE[Trip Management Page]

    TRIPMGMTPAGE --> LOADTRIPS[Load Trips Table<br/>Real-time sync with Firestore]

    LOADTRIPS --> TRIPSTABLE[Trips Table<br/>TRIP NAME | DATE | TEACHER | STATUS | ACTIONS]

    subgraph TRIPFILTERS["Filters"]
        STATUSF[Status Filter]
        DATERANGE[Date Range]
        SEARCHTRIP[Search]
        NEWTRIP[+ New Trip]
    end

    TRIPSTABLE --> TRIPFILTERS

    TRIPSTABLE --> VIEWDETAILS[View Details]
    TRIPSTABLE --> EDITTRIP[Edit Trip]
    TRIPSTABLE --> CREATETRIP[Create New Trip]
    TRIPSTABLE --> DELETECANCEL[Delete/Cancel]
    TRIPSTABLE --> ANALYTICS[View Analytics]

    VIEWDETAILS --> DETAILMODAL[Modal:<br/>• Name<br/>• Dates<br/>• Location<br/>• Teacher<br/>• Students<br/>• Status]

    EDITTRIP --> EDITFORM[Edit Form<br/>• Trip Name<br/>• Dates<br/>• Location<br/>• Geofence<br/>• Status]
    EDITFORM --> SAVETRIP[Save Firestore]
    SAVETRIP --> NOTIFYPARTICIPANTS[Notify Participants FCM]

    CREATETRIP --> CREATEFORM[Create Form<br/>• Trip Name<br/>• Description<br/>• Start/End<br/>• Location<br/>• Assign Teacher]
    CREATEFORM --> SAVETRIP

    DELETECANCEL --> CONFIRMACTION[Confirm Action]
    CONFIRMACTION --> ACTIONCONFIRMED{Confirmed?}
    ACTIONCONFIRMED -->|NO| CANCELACTION[Cancel]
    ACTIONCONFIRMED -->|YES| UPDATECANCEL[Update Status to<br/>CANCELLED or DELETE]

    ANALYTICS --> SHOWANALYTICS[Show:<br/>• Attendees<br/>• Duration<br/>• Distance<br/>• Incidents]

    UPDATECANCEL --> SYNC[Sync to All Platforms<br/>Firebase → Mobile App]
    NOTIFYPARTICIPANTS --> SYNC

    style L fill:#4CAF50,stroke:#2E7D32,color:#fff
    style TRIPMGMTPAGE fill:#673AB7,stroke:#4527A0,color:#fff
    style SAVETRIP fill:#FF9800,stroke:#E65100,color:#fff
```

---

## PART 15A: ADMIN - DATA BACKUP FLOW

```mermaid
flowchart TB
    M((M)) --> BACKUPPAGE[Data Backup Page]

    BACKUPPAGE --> CREATEBACKUP[Create Backup]
    BACKUPPAGE --> RESTOREBACKUP[Restore Backup]
    BACKUPPAGE --> HISTORY[Backup History]

    CREATEBACKUP --> SELECTTYPE[Select:<br/>• Full Backup<br/>• Users Only<br/>• Trips Only<br/><br/>Format:<br/>• JSON<br/>• CSV]

    SELECTTYPE --> FETCHDATA[Fetch Data from Firestore]
    FETCHDATA --> GENERATEFILE[Generate File JSON/CSV]
    GENERATEFILE --> SAVESTORAGE[Save to Firebase Storage]
    SAVESTORAGE --> DOWNLOAD[Download to Local]

    RESTOREBACKUP --> SELECTBACKUP[Select Backup from History]
    SELECTBACKUP --> CONFIRMRESTORE[Confirm Restore]
    CONFIRMRESTORE --> RESTORECONFIRMED{Confirmed?}
    RESTORECONFIRMED -->|NO| CANCELRESTORE[Cancel]
    RESTORECONFIRMED -->|YES| RESTOREDATA[Restore Data to Firestore]
    RESTOREDATA --> RESTORESUCCESS[Show Success Message]

    HISTORY --> VIEWLIST[View List of Past Backups<br/>• Date/Time<br/>• Size<br/>• Type<br/>• Status]

    style M fill:#4CAF50,stroke:#2E7D32,color:#fff
    style BACKUPPAGE fill:#673AB7,stroke:#4527A0,color:#fff
    style SAVESTORAGE fill:#FF9800,stroke:#E65100,color:#fff
    style RESTOREDATA fill:#FF9800,stroke:#E65100,color:#fff
```

---

## PART 15B: ADMIN - SETTINGS FLOW

```mermaid
flowchart TB
    N((N)) --> SETTINGSPAGE[Settings Page]

    SETTINGSPAGE --> SCHOOL[School Info]
    SETTINGSPAGE --> SECURITY[Security Settings]
    SETTINGSPAGE --> NOTIF[Notification Settings]
    SETTINGSPAGE --> SESSION[Session Timeout]
    SETTINGSPAGE --> AUTOBACKUP[Auto Backup]

    SCHOOL --> SCHOOLCONFIG[• Name<br/>• Address<br/>• Contact<br/>• Logo]

    SECURITY --> SECURITYCONFIG[• Password Policies<br/>• 2FA<br/>• IP Allowlist]

    NOTIF --> NOTIFCONFIG[• Email Alerts<br/>• Push Enabled]

    SESSION --> SESSIONCONFIG[• Minutes of Inactivity<br/>• Auto Logout]

    AUTOBACKUP --> BACKUPCONFIG[• Enable<br/>• Daily/Weekly<br/>• Time]

    SCHOOLCONFIG --> SAVESETTINGS[Save to Firestore]
    SECURITYCONFIG --> SAVESETTINGS
    NOTIFCONFIG --> SAVESETTINGS
    SESSIONCONFIG --> SAVESETTINGS
    BACKUPCONFIG --> SAVESETTINGS

    SAVESETTINGS --> SETTINGSSAVED[Settings Saved Successfully]

    style N fill:#4CAF50,stroke:#2E7D32,color:#fff
    style SETTINGSPAGE fill:#673AB7,stroke:#4527A0,color:#fff
    style SAVESETTINGS fill:#FF9800,stroke:#E65100,color:#fff
```

---

## PART 16: ADMIN REGISTRATION FLOW

```mermaid
flowchart TB
    O((O)) --> ADMINREGPAGE[Admin Registration Page]

    ADMINREGPAGE --> FILLFORM[Fill Admin Form<br/>• First Name<br/>• Last Name<br/>• Email<br/>• Password<br/>• Role]

    FILLFORM --> SELECTROLE[Select Admin Role]

    subgraph ROLES["Admin Roles"]
        SUPERADMIN[Super Admin<br/>Full Access + Admin Management]
        ADMIN[Admin<br/>Full Panel Access]
        MODERATOR[Moderator<br/>View-Only Access]
    end

    SELECTROLE --> SUPERADMIN
    SELECTROLE --> ADMIN
    SELECTROLE --> MODERATOR

    SUPERADMIN --> VALIDATE
    ADMIN --> VALIDATE
    MODERATOR --> VALIDATE

    VALIDATE[Validate Input]

    VALIDATE --> ISVALID{Valid<br/>Input?}

    ISVALID -->|NO| SHOWERROR[Show Error]
    SHOWERROR --> FILLFORM

    ISVALID -->|YES| CHECKSUPERADMIN{Current User is<br/>Super Admin?}

    CHECKSUPERADMIN -->|NO| ACCESSDENIED[Access Denied<br/>Only Super Admin can<br/>create admin accounts]

    CHECKSUPERADMIN -->|YES| CREATEADMIN[Create Admin Account<br/>1. Firebase Auth<br/>2. Firestore with admin role]

    CREATEADMIN --> SENDINVITE[Send Invitation Email]

    SENDINVITE --> SUCCESS[Admin Created Successfully]

    style O fill:#4CAF50,stroke:#2E7D32,color:#fff
    style ADMINREGPAGE fill:#673AB7,stroke:#4527A0,color:#fff
    style CREATEADMIN fill:#FF9800,stroke:#E65100,color:#fff
```

---

## COMPLETE SYSTEM FLOW (OVERVIEW)

```mermaid
flowchart LR
    subgraph MOBILE["📱 Mobile App"]
        direction TB
        MA[Authentication] --> MS[Student Flow]
        MA --> MT[Teacher Flow]
        MS --> MC[Chat/Location]
        MT --> MM[Monitoring]
    end

    subgraph ADMIN["🖥️ Admin Web"]
        direction TB
        AA[Authentication] --> AD[Dashboard]
        AD --> AU[Users]
        AD --> AT[Trips]
        AD --> AB[Backup]
        AD --> AS[Settings]
    end

    subgraph FIREBASE["☁️ Firebase"]
        direction TB
        AUTH[Auth]
        FS[Firestore]
        RT[Realtime DB]
        FCM[FCM]
        ST[Storage]
    end

    MOBILE <--> FIREBASE
    ADMIN <--> FIREBASE

    style MOBILE fill:#2196F3,stroke:#1565C0
    style ADMIN fill:#673AB7,stroke:#4527A0
    style FIREBASE fill:#FF9800,stroke:#E65100
```

---

# CONNECTOR REFERENCE TABLE

| Connector | Description                      | From → To          |
| --------- | -------------------------------- | ------------------ |
| **(A)**   | System Overview → Android Auth   | Part 1 → Part 2    |
| **(B)**   | System Overview → Admin Web Auth | Part 1 → Part 10   |
| **(C)**   | Android Auth → Registration      | Part 2 → Part 3    |
| **(D)**   | Auth/Registration → Student Flow | Part 2,3 → Part 4  |
| **(E)**   | Auth/Registration → Teacher Flow | Part 2,3 → Part 5  |
| **(F)**   | Student Flow → Group Chat        | Part 4 → Part 6    |
| **(G)**   | Student Flow → Location Tracking | Part 4 → Part 7    |
| **(H)**   | Teacher Flow → Trip Monitoring   | Part 5 → Part 8    |
| **(I)**   | Admin Auth → Dashboard           | Part 10 → Part 11  |
| **(J)**   | Dashboard → User Management      | Part 11 → Part 12  |
| **(K)**   | Dashboard → Register Users       | Part 11 → Part 13  |
| **(L)**   | Dashboard → Trip Management      | Part 11 → Part 14  |
| **(M)**   | Dashboard → Data Backup          | Part 11 → Part 15A |
| **(N)**   | Dashboard → Settings             | Part 11 → Part 15B |
| **(O)**   | Dashboard → Admin Registration   | Part 11 → Part 16  |

---

# HOW TO USE THESE DIAGRAMS

## Option 1: Mermaid Live Editor

1. Go to https://mermaid.live
2. Copy the code between the \`\`\`mermaid and \`\`\` tags
3. Paste into the editor
4. Download as PNG or SVG

## Option 2: VS Code

1. Install "Markdown Preview Mermaid Support" extension
2. Open this file
3. Press Ctrl+Shift+V to preview

## Option 3: Export for Thesis

1. Use Mermaid Live Editor to export as high-resolution PNG
2. Set background to white for printing
3. Each diagram fits on letter-size paper in landscape orientation

## Color Legend

- 🟢 **Green circles** = Connectors (link between flowcharts)
- 🔵 **Blue boxes** = Student-related screens
- 🟣 **Purple boxes** = Admin/Teacher screens
- 🟠 **Orange boxes** = Firebase/Database operations
- 🔴 **Red boxes** = Critical actions (SOS, Delete, Location Service)
