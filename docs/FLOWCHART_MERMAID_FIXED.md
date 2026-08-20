# TourGuide Application System Flowcharts (Mermaid)

This document contains all flowcharts in Mermaid code format. You can render these using:

- VS Code with Mermaid extension
- Mermaid Live Editor (https://mermaid.live)
- Any Markdown viewer that supports Mermaid

---

## PART 1: SYSTEM OVERVIEW FLOWCHART

```mermaid
flowchart TB
    START([System Start]) --> SELECTUSER[/Select User Type/]

    SELECTUSER -->|Student| STUDENTAPP[Student Mobile App]
    SELECTUSER -->|Teacher| TEACHERAPP[Teacher Mobile App]
    SELECTUSER -->|Admin| ADMINWEB[Admin Web Portal]

    STUDENTAPP --> AUTHSTUDENT[Authenticate Student]
    TEACHERAPP --> AUTHTEACHER[Authenticate Teacher]
    ADMINWEB --> AUTHADMIN[Authenticate Admin]

    AUTHSTUDENT --> FIREBASEAUTH[(Firebase Authentication)]
    AUTHTEACHER --> FIREBASEAUTH
    AUTHADMIN --> FIREBASEAUTH

    FIREBASEAUTH --> VERIFIED{Verified?}

    VERIFIED -->|Yes| LOADDATA[Load User Data]
    VERIFIED -->|No| ACCESSDENIED([Access Denied])

    LOADDATA --> FIRESTORE[(Firestore Database)]

    FIRESTORE --> STUDENTDASH[Student Dashboard]
    FIRESTORE --> TEACHERDASH[Teacher Dashboard]
    FIRESTORE --> ADMINDASH[Admin Dashboard]

    STUDENTDASH --> SFEATURES[Student Features]
    TEACHERDASH --> TFEATURES[Teacher Features]
    ADMINDASH --> AFEATURES[Admin Features]

    SFEATURES --> MAPS[Google Maps & Places API]
    SFEATURES --> LOCATION[(Realtime DB - Location Tracking)]
    SFEATURES --> CHAT[(Firestore - Group Chat)]
    SFEATURES --> SOS[Emergency SOS]

    TFEATURES --> TRIPMANAGE[Trip Management]
    TFEATURES --> MONITORING[(Realtime DB - Live Monitoring)]
    TFEATURES --> NOTIFICATIONS[Push Notifications - FCM]

    AFEATURES --> USERMGMT[User Management]
    AFEATURES --> DATABACKUP[/Data Backup & Restore/]
    AFEATURES --> ANALYTICS[Analytics Dashboard]

    SOS --> TWILIOSMS[Twilio SMS Service]
    NOTIFICATIONS --> SENDGRIDEMAIL[SendGrid Email Service]

    TRIPMANAGE --> STORAGE[(Firebase Storage - Trip Media)]
    USERMGMT --> FIRESTORE
    DATABACKUP --> FIRESTORE

    STUDENTDASH -.->|Continue to Details| A((A))
    ADMINDASH -.->|Continue to Details| B((B))

    style START fill:#4CAF50,stroke:#2E7D32
    style ACCESSDENIED fill:#F44336,stroke:#C62828
    style FIREBASEAUTH fill:#FFA726,stroke:#E65100
    style FIRESTORE fill:#FFA726,stroke:#E65100
    style LOCATION fill:#FFA726,stroke:#E65100
    style CHAT fill:#FFA726,stroke:#E65100
    style MONITORING fill:#FFA726,stroke:#E65100
    style STORAGE fill:#FFA726,stroke:#E65100
    style SELECTUSER fill:#42A5F5,stroke:#1565C0
    style DATABACKUP fill:#42A5F5,stroke:#1565C0
    style A fill:#4CAF50,stroke:#2E7D32
    style B fill:#4CAF50,stroke:#2E7D32
```

---

## PART 2: ANDROID APP - AUTHENTICATION FLOW

```mermaid
flowchart TB
    A((A)) --> LAUNCH([App Launch])
    LAUNCH --> SPLASH["Splash Screen - Loading and Auth Check"]

    SPLASH --> FIRST{First Time User?}

    FIRST -->|YES| ONBOARD["Onboarding Screen - App Introduction"]
    FIRST -->|NO| LOGGED
    ONBOARD --> LOGGED

    LOGGED{Already Logged In?}

    LOGGED -->|YES| CHECKROLE
    LOGGED -->|NO| LOGIN[/"Login Screen - Enter Email and Password"/]

    LOGIN --> VALIDEMAIL{"Valid cca.edu.ph email?"}

    VALIDEMAIL -->|NO| ERROR1["Error: Only cca.edu.ph allowed"]
    ERROR1 --> LOGIN

    VALIDEMAIL -->|YES| HASACCOUNT{Has Account?}

    HASACCOUNT -->|NO| C((C))
    HASACCOUNT -->|YES| CHECKROLE

    CHECKROLE{Check User Role}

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
    C((C)) --> ROLESELECT[/Select Role - Student or Teacher/]

    ROLESELECT --> STUDENT_SIGNUP[Student Signup Screen]
    ROLESELECT --> TEACHER_SIGNUP[Teacher Signup Screen]

    STUDENT_SIGNUP --> DETAILS
    TEACHER_SIGNUP --> DETAILS

    DETAILS[/"Enter Details: First Name, Last Name, Email, Password, Phone, Emergency Contact"/]

    DETAILS --> VALIDATE[Validate Input]

    VALIDATE --> VALID{Valid Input?}

    VALID -->|NO| SHOWERROR[Show Error Message]
    SHOWERROR --> DETAILS

    VALID -->|YES| CREATEAUTH[("Create Account in Firebase Auth")]

    CREATEAUTH --> CREATEPROFILE[("Create User Profile in Firestore")]

    CREATEPROFILE --> SUCCESS{Registration Successful?}

    SUCCESS -->|NO| SHOWERROR

    SUCCESS -->|YES| NAVIGATE["Navigate to Role Based Dashboard"]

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
    DASHBOARD --> SELECTTAB[/Select Tab/]

    SELECTTAB -->|Explore| EXPLORE[Explore Tab]
    SELECTTAB -->|Trips| TRIPS[Trips Tab]
    SELECTTAB -->|Classrooms| CLASSROOMS[Classrooms Tab]
    SELECTTAB -->|Profile| PROFILE[Profile Tab]
    SELECTTAB -->|Settings| SETTINGS[Settings]

    EXPLORE --> LANDMARKS["View Nearby Landmarks - Google Places API"]
    LANDMARKS --> LANDMARKDETAIL[Landmark Details]
    LANDMARKDETAIL --> ARNAV["AR Navigation - Live View"]

    TRIPS --> TRIPLIST[View List of Trips]
    TRIPLIST --> SELECTTRIP{Select Trip?}
    SELECTTRIP -->|YES| TRIPDETAILS[Trip Details Screen]

    TRIPDETAILS --> ONGOING{Trip Status ONGOING?}

    ONGOING -->|YES| ACTIVEOPTIONS["Active Trip Options: Group Chat, Locator, SOS Button"]

    ACTIVEOPTIONS --> F((F))
    ACTIVEOPTIONS --> G((G))

    CLASSROOMS --> VIEWCLASSROOMS[View Joined Classrooms]

    PROFILE --> VIEWPROFILE[View/Edit Profile]
    VIEWPROFILE --> PERSONALINFO[Personal Information]
    PERSONALINFO --> CHANGEPASS[Change Password]

    SETTINGS --> APPCONFIG["App Config and Preferences"]

    style D fill:#4CAF50,stroke:#2E7D32,color:#fff
    style F fill:#4CAF50,stroke:#2E7D32,color:#fff
    style G fill:#4CAF50,stroke:#2E7D32,color:#fff
    style DASHBOARD fill:#2196F3,stroke:#1565C0,color:#fff
```

---

## PART 5: TEACHER FLOW

```mermaid
flowchart TB
    E((E)) --> TDASHBOARD[Teacher Dashboard]
    TDASHBOARD --> TSELECTTAB[/Select Tab/]

    TSELECTTAB -->|Dashboard| DASHTAB[Dashboard Tab]
    TSELECTTAB -->|Trips| TRIPSTAB[Trips Tab]
    TSELECTTAB -->|Inbox| INBOXTAB[Inbox Tab]
    TSELECTTAB -->|Profile| PROFILETAB[Profile Tab]
    TSELECTTAB -->|Settings| TSETTINGS[Settings]

    DASHTAB --> OVERVIEW["Overview: Stats and Quick Actions"]

    TRIPSTAB --> TRIPOPTIONS["My Trips, Suggested Trips, Create New"]

    TRIPOPTIONS --> MYTRIPS[View My Trips]
    TRIPOPTIONS --> SUGGESTED[Suggested Trips]
    TRIPOPTIONS --> CREATETRIP[Create New Trip]

    CREATETRIP --> ENTERDETAILS["Enter Trip Details: Name, Description, Date/Time, Location, Geofence, Participants"]

    ENTERDETAILS --> SAVETRIP["Save Trip - Firestore"]

    MYTRIPS --> TTRIPDETAILS[Trip Details Screen]
    SAVETRIP --> TTRIPDETAILS

    TTRIPDETAILS --> EDITTRIP[Edit Trip]
    TTRIPDETAILS --> MANAGETRIP[Manage Trip]

    MANAGETRIP --> ACTIONS["Trip Actions: Start, Monitor, Chat, End, Cancel"]

    ACTIONS --> H((H))

    INBOXTAB --> NOTIFICATIONS["Notifications and Messages"]

    PROFILETAB --> TVIEWPROFILE[View/Edit Profile]

    style E fill:#4CAF50,stroke:#2E7D32,color:#fff
    style H fill:#4CAF50,stroke:#2E7D32,color:#fff
    style TDASHBOARD fill:#9C27B0,stroke:#6A1B9A,color:#fff
```

---

## PART 6: GROUP CHAT FLOW

```mermaid
flowchart TB
    F((F)) --> FTRIPDETAILS[Trip Details]

    FTRIPDETAILS --> OPENCHAT[Open Group Chat]

    OPENCHAT --> CHATSCREEN[Group Chat Screen]

    CHATSCREEN --> MESSAGES[/"Display Messages List"/]
    CHATSCREEN --> INPUT[/"Type message and Send"/]

    CHATSCREEN --> SENDMSG[Send Message]
    CHATSCREEN --> VIEWMSG[View Message]
    CHATSCREEN --> RECEIVEMSG[Receive New Message]
    CHATSCREEN --> BACK[Back]

    SENDMSG --> SAVEFIRESTORE[(Save to Firestore)]
    SAVEFIRESTORE --> PUSHFCM["Push to Participants - FCM"]

    VIEWMSG --> MARKREAD[Mark as Read]

    RECEIVEMSG --> REALTIME["Real-time Update Listener"]
    REALTIME --> UPDATEUI[/"Update UI - Add Message to List"/]

    BACK --> RETURN([Return to Previous Screen])

    style F fill:#4CAF50,stroke:#2E7D32,color:#fff
    style CHATSCREEN fill:#00BCD4,stroke:#00838F,color:#fff
    style SAVEFIRESTORE fill:#FF9800,stroke:#E65100,color:#fff
```

---

## PART 7: STUDENT LOCATOR AND LOCATION TRACKING

```mermaid
flowchart TB
    G((G)) --> JOINTRIP([Student Joins Ongoing Trip])

    JOINTRIP --> REQUESTPERM[/Request Location Permission/]

    REQUESTPERM --> PERMGRANTED{Permission Granted?}

    PERMGRANTED -->|NO| PERMERROR[/"Show Error - Location Required"/]

    PERMGRANTED -->|YES| STARTSERVICE["Start Location Service - Foreground Service"]

    STARTSERVICE --> GETGPS[/"Get GPS Coordinates Every 30 seconds"/]

    GETGPS --> UPLOAD[("Upload to Firebase Realtime Database")]
    UPLOAD --> CHECKGEO
    CHECKGEO --> OUTSIDE
    OUTSIDE -->|YES| SENDALERT
    SENDALERT --> NOTIFY
    OUTSIDE -->|NO| NOTIFY
    NOTIFY -.->|Repeat| GETGPS

    NOTIFY --> OPENLOCATOR["Open Student Locator Map"]

    style G fill:#4CAF50,stroke:#2E7D32,color:#fff
    style STARTSERVICE fill:#F44336,stroke:#C62828,color:#fff
    style UPLOAD fill:#FF9800,stroke:#E65100,color:#fff
```

---

## PART 8: TRIP MONITORING FLOW - TEACHER

```mermaid
flowchart TB
    H((H)) --> OPENMONITOR[Teacher Opens Trip Monitoring]

    OPENMONITOR --> MONITORSCREEN[Trip Monitoring Screen]

    MONITORSCREEN --> MAP["Live Map View - Geofence Area with Student Markers"]
    MONITORSCREEN --> LIST["Participant List - Student Status"]

    MONITORSCREEN --> MREALTIME[Real-time Update]
    MONITORSCREEN --> RECEIVEALERT[Receive Alert]
    MONITORSCREEN --> MACTIONS[Actions]

    MREALTIME --> LISTEN[Listen to Firebase Realtime DB]
    LISTEN --> UPDATEMARKERS[Update Map Markers]

    RECEIVEALERT --> ALERTTYPE{Alert Type?}

    ALERTTYPE -->|GEOFENCE BREACH| SHOWWARNING[Show Warning on Map]
    ALERTTYPE -->|SOS| SHOWSOS["Show SOS Alert with Student Location"]

    SHOWSOS --> SENDSMS["Send SMS to Emergency Contacts - Twilio"]

    MACTIONS --> OPENCHAT2[Open Group Chat]
    MACTIONS --> SENDMESSAGE[Send Message to Student]
    MACTIONS --> ENDTRIP[End Trip]
    MACTIONS --> CANCELTRIP[Cancel Trip]

    ENDTRIP --> UPDATESTATUS["Update Status to COMPLETED - Firestore"]

    style H fill:#4CAF50,stroke:#2E7D32
    style MONITORSCREEN fill:#9C27B0,stroke:#6A1B9A
    style SHOWSOS fill:#F44336,stroke:#C62828
```

---

## PART 9: EMERGENCY SOS FLOW

```mermaid
flowchart TB
    PRESS([Student Presses SOS Button])

    PRESS --> CONFIRM[/"Confirm SOS? YES or NO"/]

    CONFIRM --> CONFIRMED{Confirmed?}

    CONFIRMED -->|NO| CANCEL([Cancel])

    CONFIRMED -->|YES| CAPTURE[/"Capture SOS Data: GPS, Timestamp, Student ID, Trip ID, Battery"/]

    CAPTURE --> SAVESOS[("Save SOS to Firestore")]

    SAVESOS --> SENDPUSH[/"Send Push Notification to Teacher - FCM"/]
    SAVESOS --> SOSSENDSMS[/"Send SMS - Twilio"/]

    SENDPUSH --> TEACHERRECEIVES[/Teacher Receives Alert/]

    SOSSENDSMS --> SMSDETAILS[/"SMS: EMERGENCY! Student needs help at Location"/]

    SMSDETAILS --> EMERGENCYCONTACTS[/"To: Emergency Contact 1 and 2"/]

    TEACHERRECEIVES --> OPENMONITORING["Open Trip Monitoring - Auto-focus on student"]

    OPENMONITORING --> TAKEACTION(["Take Action: Call, Message, or Navigate"])

    style PRESS fill:#F44336,stroke:#C62828,color:#fff
    style CAPTURE fill:#FF9800,stroke:#E65100,color:#fff
    style SAVESOS fill:#FF9800,stroke:#E65100,color:#fff
    style SOSSENDSMS fill:#4CAF50,stroke:#2E7D32,color:#fff
```

---

## PART 10: ADMIN WEBSITE - AUTHENTICATION FLOW

```mermaid
flowchart TB
    B((B)) --> ACCESS([Access Admin Website])

    ACCESS --> LOGINPAGE["Login Page - index.html"]

    LOGINPAGE --> ENTERCREDS[/"Enter Email and Password"/]

    ENTERCREDS --> FORGOT{Forgot Password?}

    FORGOT -->|YES| FORGOTPAGE[Forgot Password Page]
    FORGOTPAGE --> SENDRESET[/"Send Reset Email - Firebase"/]
    SENDRESET --> ENTERCREDS

    FORGOT -->|NO| FIREBASEAUTH[Firebase Authentication]

    FIREBASEAUTH --> AUTHSUCCESS{Auth Successful?}

    AUTHSUCCESS -->|NO| SHOWERROR2[/Show Error Message/]
    SHOWERROR2 --> ENTERCREDS

    AUTHSUCCESS -->|YES| CHECKPERMS[("Check User Permissions: Get document, Verify admin role, Check domain")]

    CHECKPERMS --> ISADMIN{Is Admin User?}

    ISADMIN -->|NO| ACCESSDENIED["Access Denied - Force Logout"]

    ISADMIN -->|YES| REDIRECT["Redirect to Dashboard"]

    REDIRECT --> I((I))

    style B fill:#4CAF50,stroke:#2E7D32,color:#fff
    style I fill:#4CAF50,stroke:#2E7D32,color:#fff
    style LOGINPAGE fill:#673AB7,stroke:#4527A0,color:#fff
    style CHECKPERMS fill:#FF9800,stroke:#E65100,color:#fff
```

---

## PART 11: ADMIN WEBSITE - DASHBOARD AND NAVIGATION

```mermaid
flowchart TB
    I((I)) --> ADASHBOARD[Admin Dashboard]

    ADASHBOARD --> STATS["Statistics: Total Users, Active Trips, Online Users"]
    ADASHBOARD --> FEED["Activity Feed: Recent Logins, Trip Updates"]
    ADASHBOARD --> QUICK["Quick Actions: Add User, View Trips"]

    ADASHBOARD --> USERMGMT[User Management]
    ADASHBOARD --> REGISTER[Register Users]
    ADASHBOARD --> TRIPMGMT[Trip Management]
    ADASHBOARD --> BACKUP[Data Backup]
    ADASHBOARD --> ASETTINGS[Settings]
    ADASHBOARD --> ADMINREG[Admin Register]

    USERMGMT --> J((J))
    REGISTER --> K((K))
    TRIPMGMT --> L((L))
    BACKUP --> M((M))
    ASETTINGS --> N((N))
    ADMINREG --> O((O))

    style I fill:#4CAF50,stroke:#2E7D32,color:#fff
    style J fill:#4CAF50,stroke:#2E7D32,color:#fff
    style K fill:#4CAF50,stroke:#2E7D32,color:#fff
    style L fill:#4CAF50,stroke:#2E7D32,color:#fff
    style M fill:#4CAF50,stroke:#2E7D32,color:#fff
    style N fill:#4CAF50,stroke:#2E7D32,color:#fff
    style O fill:#4CAF50,stroke:#2E7D32,color:#fff
    style ADASHBOARD fill:#673AB7,stroke:#4527A0,color:#fff
```

---

## PART 12: ADMIN - USER MANAGEMENT FLOW

```mermaid
flowchart TB
    J((J)) --> USERMGMTPAGE[User Management Page]

    USERMGMTPAGE --> LOADTABLE["Load Users Table - DataTables with real-time sync"]

    LOADTABLE --> TABLE["Users Table: NAME, EMAIL, ROLE, STATUS, ACTIONS"]

    TABLE --> ROLEFILTER[Filter by Role]
    TABLE --> STATUSFILTER[Filter by Status]
    TABLE --> SEARCH[Search]

    TABLE --> VIEWUSER[View User Details]
    TABLE --> EDITUSER[Edit User]
    TABLE --> DELETEUSER[Delete User]

    VIEWUSER --> MODAL[/"Show Modal: Name, Email, Role, Phone, Emergency Contacts, Created, Last Login"/]

    EDITUSER --> EDITMODAL[Show Edit Modal]
    EDITMODAL --> EDITFIELDS[/"Edit Fields: First Name, Last Name, Phone, Role, Status"/]
    EDITFIELDS --> SAVECHANGES[("Save Changes to Firestore")]
    SAVECHANGES --> SUCCESS1[/Show Success Message/]

    DELETEUSER --> CONFIRMDELETE[Confirm Deletion]
    CONFIRMDELETE --> DELETECONFIRMED{Confirmed?}
    DELETECONFIRMED -->|NO| CANCELDELETE([Cancel])
    DELETECONFIRMED -->|YES| DELETEFROM[("Delete From Firebase Auth and Firestore")]
    DELETEFROM --> SUCCESS2[/Show Success Message/]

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

    SINGLE --> FILLFORM[/"Fill Form: First Name, Last Name, Email, Password, Role, Phone"/]

    BULK --> UPLOADCSV[/"Upload CSV: Required Columns - email, firstName, lastName, role, password"/]

    FILLFORM --> RVALIDEMAIL{"Valid cca.edu.ph?"}

    RVALIDEMAIL -->|NO| EMAILERROR[/"Show Error - Invalid Email"/]
    EMAILERROR --> FILLFORM

    RVALIDEMAIL -->|YES| RCREATEACCOUNT[("Create Account: Firebase Auth and Firestore Profile")]

    UPLOADCSV --> PARSECSV["Parse and Validate CSV Data"]
    PARSECSV --> PREVIEW[/Show Preview Table/]
    PREVIEW --> ALLVALID{All Valid?}

    ALLVALID -->|NO| HIGHLIGHT[/Highlight Invalid Rows/]
    HIGHLIGHT --> UPLOADCSV

    ALLVALID -->|YES| BULKCREATE[("Bulk Create Accounts - Loop through valid rows")]

    BULKCREATE --> PROGRESS[/Show Progress Bar/]

    RCREATEACCOUNT --> SENDEMAIL[/"Send Welcome Email - optional"/]

    SENDEMAIL --> SUMMARY
    PROGRESS --> SUMMARY[/"Show Success Summary: X users created successfully"/]

    style K fill:#4CAF50,stroke:#2E7D32,color:#fff
    style REGISTERPAGE fill:#673AB7,stroke:#4527A0,color:#fff
    style RCREATEACCOUNT fill:#FF9800,stroke:#E65100,color:#fff
    style BULKCREATE fill:#FF9800,stroke:#E65100,color:#fff
```

---

## PART 14: ADMIN - TRIP MANAGEMENT FLOW

```mermaid
flowchart TB
    L((L)) --> TRIPMGMTPAGE[Trip Management Page]

    TRIPMGMTPAGE --> LOADTRIPS["Load Trips Table - Real-time sync with Firestore"]

    LOADTRIPS --> TRIPSTABLE["Trips Table: TRIP NAME, DATE, TEACHER, STATUS, ACTIONS"]

    TRIPSTABLE --> STATUSF[Status Filter]
    TRIPSTABLE --> DATERANGE[Date Range]
    TRIPSTABLE --> SEARCHTRIP[Search]
    TRIPSTABLE --> NEWTRIP["+ New Trip"]

    TRIPSTABLE --> VIEWDETAILS[View Details]
    TRIPSTABLE --> TEDITTRIP[Edit Trip]
    TRIPSTABLE --> TCREATETRIP[Create New Trip]
    TRIPSTABLE --> DELETECANCEL["Delete/Cancel"]
    TRIPSTABLE --> ANALYTICS[View Analytics]

    VIEWDETAILS --> DETAILMODAL[/"Modal: Name, Dates, Location, Teacher, Students, Status"/]

    TEDITTRIP --> TEDITFORM[/"Edit Form: Trip Name, Dates, Location, Geofence, Status"/]
    TEDITFORM --> TSAVETRIP[("Save to Firestore")]
    TSAVETRIP --> NOTIFYPARTICIPANTS[/"Notify Participants - FCM"/]

    TCREATETRIP --> TCREATEFORM[/"Create Form: Trip Name, Description, Start/End, Location, Assign Teacher"/]
    TCREATEFORM --> TSAVETRIP

    DELETECANCEL --> CONFIRMACTION[Confirm Action]
    CONFIRMACTION --> ACTIONCONFIRMED{Confirmed?}
    ACTIONCONFIRMED -->|NO| CANCELACTION([Cancel])
    ACTIONCONFIRMED -->|YES| UPDATECANCEL[("Update Status to CANCELLED or DELETE")]

    ANALYTICS --> SHOWANALYTICS[/"Show: Attendees, Duration, Distance, Incidents"/]

    UPDATECANCEL --> SYNC["Sync to All Platforms: Firebase to Mobile App"]
    NOTIFYPARTICIPANTS --> SYNC

    style L fill:#4CAF50,stroke:#2E7D32,color:#fff
    style TRIPMGMTPAGE fill:#673AB7,stroke:#4527A0,color:#fff
    style TSAVETRIP fill:#FF9800,stroke:#E65100,color:#fff
```

---

## PART 15A: ADMIN - DATA BACKUP FLOW

```mermaid
flowchart TB
    M((M)) --> BACKUPPAGE[Data Backup Page]

    BACKUPPAGE --> CREATEBACKUP[Create Backup]
    BACKUPPAGE --> RESTOREBACKUP[Restore Backup]
    BACKUPPAGE --> HISTORY[Backup History]

    CREATEBACKUP --> SELECTTYPE[/"Select: Full Backup, Users Only, Trips Only - Format: JSON or CSV"/]

    SELECTTYPE --> FETCHDATA[(Fetch Data from Firestore)]
    FETCHDATA --> GENERATEFILE[/"Generate File JSON/CSV"/]
    GENERATEFILE --> SAVESTORAGE[(Save to Firebase Storage)]
    SAVESTORAGE --> DOWNLOAD[/Download to Local/]

    RESTOREBACKUP --> SELECTBACKUP[/Select Backup from History/]
    SELECTBACKUP --> CONFIRMRESTORE[Confirm Restore]
    CONFIRMRESTORE --> RESTORECONFIRMED{Confirmed?}
    RESTORECONFIRMED -->|NO| CANCELRESTORE([Cancel])
    RESTORECONFIRMED -->|YES| RESTOREDATA[(Restore Data to Firestore)]
    RESTOREDATA --> RESTORESUCCESS[/Show Success Message/]

    HISTORY --> VIEWLIST[/"View List of Past Backups: Date/Time, Size, Type, Status"/]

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

    SCHOOL --> SCHOOLCONFIG[/"Edit: Name, Address, Contact, Logo"/]

    SECURITY --> SECURITYCONFIG[/"Configure: Password Policies, 2FA, IP Allowlist"/]

    NOTIF --> NOTIFCONFIG[/"Set: Email Alerts, Push Enabled"/]

    SESSION --> SESSIONCONFIG[/"Set: Minutes of Inactivity, Auto Logout"/]

    AUTOBACKUP --> BACKUPCONFIG[/"Configure: Enable, Daily/Weekly, Time"/]

    SCHOOLCONFIG --> SAVESETTINGS[(Save to Firestore)]
    SECURITYCONFIG --> SAVESETTINGS
    NOTIFCONFIG --> SAVESETTINGS
    SESSIONCONFIG --> SAVESETTINGS
    BACKUPCONFIG --> SAVESETTINGS

    SAVESETTINGS --> SETTINGSSAVED([Settings Saved Successfully])

    style N fill:#4CAF50,stroke:#2E7D32,color:#fff
    style SETTINGSPAGE fill:#673AB7,stroke:#4527A0,color:#fff
    style SAVESETTINGS fill:#FF9800,stroke:#E65100,color:#fff
```

---

## PART 16: ADMIN REGISTRATION FLOW

```mermaid
flowchart TB
    O((O)) --> ADMINREGPAGE[Admin Registration Page]

    ADMINREGPAGE --> AFILLFORM[/"Fill Admin Form: First Name, Last Name, Email, Password, Role"/]

    AFILLFORM --> SELECTROLE[/Select Admin Role/]

    SELECTROLE --> SUPERADMIN["Super Admin - Full Access + Admin Management"]
    SELECTROLE --> ADMINROLE["Admin - Full Panel Access"]
    SELECTROLE --> MODERATOR["Moderator - View-Only Access"]

    SUPERADMIN --> AVALIDATE[Validate Input]
    ADMINROLE --> AVALIDATE
    MODERATOR --> AVALIDATE

    AVALIDATE --> AISVALID{Valid Input?}

    AISVALID -->|NO| ASHOWERROR[/Show Error/]
    ASHOWERROR --> AFILLFORM

    AISVALID -->|YES| CHECKSUPERADMIN{Current User is Super Admin?}

    CHECKSUPERADMIN -->|NO| AACCESSDENIED["Access Denied - Only Super Admin can create admin accounts"]

    CHECKSUPERADMIN -->|YES| CREATEADMIN[("Create Admin Account: Firebase Auth and Firestore with admin role")]

    CREATEADMIN --> SENDINVITE[/Send Invitation Email/]

    SENDINVITE --> ASUCCESS([Admin Created Successfully])

    style O fill:#4CAF50,stroke:#2E7D32,color:#fff
    style ADMINREGPAGE fill:#673AB7,stroke:#4527A0,color:#fff
    style CREATEADMIN fill:#FF9800,stroke:#E65100,color:#fff
```

---

## COMPLETE SYSTEM FLOW (OVERVIEW)

```mermaid
flowchart TB
    START([TourGuide System Start])

    START --> SELECTPLATFORM[/Select Platform/]

    SELECTPLATFORM -->|Mobile App| MOBILEAUTH[Mobile Authentication]
    SELECTPLATFORM -->|Web Portal| WEBAUTH[Admin Web Authentication]

    MOBILEAUTH --> FIREBASEAUTH[(Firebase Authentication)]
    WEBAUTH --> FIREBASEAUTH

    FIREBASEAUTH --> MOBILEROLE{User Role?}
    FIREBASEAUTH --> ADMINVERIFY{Admin?}

    MOBILEROLE -->|Student| STUDENTDASH[Student Dashboard]
    MOBILEROLE -->|Teacher| TEACHERDASH[Teacher Dashboard]

    ADMINVERIFY -->|Yes| ADMINDASH[Admin Dashboard]
    ADMINVERIFY -->|No| DENIED([Access Denied])

    STUDENTDASH --> SFEATURES[/"Student Features:<br/>Explore, Trips, Classrooms"/]
    TEACHERDASH --> TFEATURES[/"Teacher Features:<br/>Dashboard, Trips, Inbox"/]
    ADMINDASH --> AFEATURES[/"Admin Features:<br/>Users, Trips, Backup, Settings"/]

    SFEATURES --> STUDENTACTIONS[Student Actions]
    TFEATURES --> TEACHERACTIONS[Teacher Actions]
    AFEATURES --> ADMINACTIONS[Admin Actions]

    STUDENTACTIONS --> VIEWTRIPS[View Trips]
    STUDENTACTIONS --> CHAT[(Group Chat - Firestore)]
    STUDENTACTIONS --> LOCATION[(Share Location - Realtime DB)]
    STUDENTACTIONS --> SOS[Emergency SOS]

    TEACHERACTIONS --> CREATETRIP[Create Trip]
    TEACHERACTIONS --> MONITOR[(Monitor Students - Realtime DB)]
    TEACHERACTIONS --> TCHAT[(Trip Chat - Firestore)]
    TEACHERACTIONS --> ALERTS[/Receive Alerts - FCM/]

    ADMINACTIONS --> USERMGMT[(User Management - Firestore)]
    ADMINACTIONS --> TRIPMGMT[(Trip Management - Firestore)]
    ADMINACTIONS --> BACKUP[/Data Backup & Restore/]
    ADMINACTIONS --> SETTINGS[System Settings]

    VIEWTRIPS --> FIRESTORE[(Firestore Database)]
    CREATETRIP --> FIRESTORE

    SOS --> TWILIO[Twilio SMS Service]
    ALERTS --> FCM[Firebase Cloud Messaging]

    CHAT --> FIRESTORE
    TCHAT --> FIRESTORE
    LOCATION --> REALTIMEDB[(Firebase Realtime DB)]
    MONITOR --> REALTIMEDB

    USERMGMT --> SENDGRID[SendGrid Email Service]
    BACKUP --> FIRESTORE
    TRIPMGMT --> STORAGE[(Firebase Storage)]

    VIEWTRIPS --> MAPS[Google Maps & Places API]
    MONITOR --> MAPS

    style START fill:#4CAF50,stroke:#2E7D32
    style DENIED fill:#F44336,stroke:#C62828
    style FIREBASEAUTH fill:#FF9800,stroke:#E65100
    style FIRESTORE fill:#FF9800,stroke:#E65100
    style REALTIMEDB fill:#FF9800,stroke:#E65100
    style STORAGE fill:#FF9800,stroke:#E65100
    style CHAT fill:#FF9800,stroke:#E65100
    style TCHAT fill:#FF9800,stroke:#E65100
    style LOCATION fill:#FF9800,stroke:#E65100
    style MONITOR fill:#FF9800,stroke:#E65100
    style USERMGMT fill:#FF9800,stroke:#E65100
    style TRIPMGMT fill:#FF9800,stroke:#E65100
    style STUDENTDASH fill:#2196F3,stroke:#1565C0
    style TEACHERDASH fill:#9C27B0,stroke:#6A1B9A
    style ADMINDASH fill:#673AB7,stroke:#4527A0
    style SFEATURES fill:#42A5F5,stroke:#1976D2
    style TFEATURES fill:#AB47BC,stroke:#7B1FA2
    style AFEATURES fill:#7E57C2,stroke:#5E35B1
    style SELECTPLATFORM fill:#42A5F5,stroke:#1565C0
    style BACKUP fill:#42A5F5,stroke:#1565C0
    style ALERTS fill:#42A5F5,stroke:#1565C0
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

- **Green circles** = Connectors (link between flowcharts)
- **Blue boxes** = Student-related screens
- **Purple boxes** = Admin/Teacher screens
- **Orange boxes** = Firebase/Database operations
- **Red boxes** = Critical actions (SOS, Delete, Location Service)
