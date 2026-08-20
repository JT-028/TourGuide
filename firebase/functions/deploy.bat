@echo off
echo 🚀 Starting Firebase Functions deployment...

REM Check if Firebase CLI is installed
firebase --version >nul 2>&1
if errorlevel 1 (
    echo ❌ Firebase CLI is not installed. Please install it first:
    echo npm install -g firebase-tools
    pause
    exit /b 1
)

REM Check if user is logged in
firebase projects:list >nul 2>&1
if errorlevel 1 (
    echo ❌ Please login to Firebase first:
    echo firebase login
    pause
    exit /b 1
)

REM Install dependencies
echo 📦 Installing dependencies...
npm install

REM Build the project
echo 🔨 Building TypeScript...
npm run build

REM Deploy functions
echo 🚀 Deploying functions...
firebase deploy --only functions

echo ✅ Deployment complete!
echo 📋 Your functions are now available at:
echo    - Core Device Management:
echo      - logoutFromAllDevices
echo      - getUserDevices
echo      - removeDevice
echo.
echo    - Admin-Android Integration:
echo      - sendAdminNotification
echo      - getAppStatistics
echo      - forceSyncAppData
echo      - listBackups
echo.
echo    - User Management:
echo      - createUser
echo      - updateUserRole
echo      - deleteUser
echo.
echo    - Backup and Restore:
echo      - createFullBackup
echo      - restoreFromBackup
echo.
echo    - Classroom Management:
echo      - sendClassroomInvitation
echo      - sendClassroomInvitations
echo.
echo 🔍 You can see all deployed functions in the Firebase Console
pause
