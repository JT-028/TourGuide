# Firebase Cloud Functions Setup for TourApp

This guide will help you set up Firebase Cloud Functions to implement reliable "logout from all devices" functionality.

## Prerequisites

1. **Firebase CLI**: Install Firebase CLI
   ```bash
   npm install -g firebase-tools
   ```

2. **Node.js**: Ensure you have Node.js 18+ installed

3. **Firebase Project**: Your Firebase project should be set up with Authentication and Firestore

## Setup Steps

### 1. Initialize Firebase Functions

```bash
# Navigate to the Firebase folder in this repo
cd firebase

# Initialize Firebase (if not already done)
firebase init

# Select Functions when prompted
# Choose TypeScript
# Use ESLint (recommended)
# Install dependencies now
```

### 2. Update Project Configuration

1. **Update `.firebaserc`**:
   ```json
   {
     "projects": {
       "default": "your-actual-project-id"
     }
   }
   ```

2. **Update `functions/firebase.json`** (already created):
   ```json
   {
     "functions": {
       "source": ".",
       "runtime": "nodejs18",
       "predeploy": [
         "npm --prefix \"$RESOURCE_DIR\" run build"
       ]
     }
   }
   ```

### 3. Install Dependencies

```bash
cd functions
npm install
```

### 4. Deploy Cloud Functions

```bash
# Build and deploy
npm run build
firebase deploy --only functions
```

### 5. Update Android App

The Android app has already been updated to use these cloud functions. The following methods are now available:

- `logoutFromAllDevicesViaCloudFunction()`: Logs out from all devices using Admin SDK
- `getUserDevicesViaCloudFunction()`: Gets user's active devices
- `removeDeviceViaCloudFunction(deviceId)`: Removes a specific device

## Cloud Functions Available

### 1. `logoutFromAllDevices`
- **Purpose**: Revokes all refresh tokens for a user
- **Authentication**: Requires user to be authenticated
- **Returns**: Success message with timestamp

### 2. `getUserDevices`
- **Purpose**: Retrieves all active devices for a user
- **Authentication**: Requires user to be authenticated
- **Returns**: List of user's devices

### 3. `removeDevice`
- **Purpose**: Removes a specific device from user's device list
- **Authentication**: Requires user to be authenticated
- **Parameters**: `deviceId` (string)
- **Returns**: Success message

## How It Works

1. **User clicks "Logout All Devices"** in the app
2. **App calls** `logoutFromAllDevicesViaCloudFunction()`
3. **Cloud Function**:
   - Revokes all refresh tokens using Firebase Admin SDK
   - Updates device tracking in Firestore
   - Sends FCM notifications to all devices (backup)
4. **App**:
   - Signs out current user locally
   - Clears local session data
   - Redirects to login screen

## Benefits

✅ **Reliable**: Uses Firebase Admin SDK to revoke tokens at the source  
✅ **Immediate**: No delay - tokens are revoked instantly  
✅ **Cross-Platform**: Works on all devices and platforms  
✅ **Secure**: Server-side operation with proper authentication  
✅ **Fallback**: Includes FCM notifications as backup  
✅ **Monitoring**: Full device tracking and logging  

## Testing

1. **Deploy the functions**:
   ```bash
   firebase deploy --only functions
   ```

2. **Test in your app**:
   - Login from multiple devices
   - Use "Logout All Devices" feature
   - Verify all devices are logged out

3. **Check logs**:
   ```bash
   firebase functions:log
   ```

## Troubleshooting

### Common Issues

1. **"Function not found"**: Ensure functions are deployed
2. **"Permission denied"**: Check Firebase project configuration
3. **"Network error"**: Verify internet connection and Firebase project access
4. **TypeScript compilation errors**: Use the provided `tsconfig.json` with `skipLibCheck: true`

### TypeScript Compilation Errors

If you encounter errors like:
```
Type 'Int32Array' is not generic
```

**Solution**: The provided `tsconfig.json` includes `"skipLibCheck": true` which resolves these Google Cloud Storage type definition conflicts.

### Debug Steps

1. Check Firebase project ID in `.firebaserc`
2. Verify functions are deployed: `firebase functions:list`
3. Check function logs: `firebase functions:log --only logoutFromAllDevices`
4. Test function directly in Firebase Console
5. For TypeScript errors, ensure you're using the provided `tsconfig.json`

## Security Notes

- All functions require user authentication
- Admin SDK operations are server-side only
- Device tracking data is stored securely in Firestore
- FCM tokens are handled securely

## Cost Considerations

- Cloud Functions: Pay per invocation (very low cost)
- Firestore: Pay per read/write operation
- FCM: Free for most use cases

The implementation is designed to be cost-effective for typical app usage patterns.

