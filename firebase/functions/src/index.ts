import {onCall, HttpsError, onRequest} from "firebase-functions/v2/https";
import {onDocumentDeleted, onDocumentCreated} from "firebase-functions/v2/firestore";
import {getAuth} from "firebase-admin/auth";
import {getFirestore} from "firebase-admin/firestore";
import {getMessaging} from "firebase-admin/messaging";
import { onSchedule } from "firebase-functions/v2/scheduler";
// params import removed; no secrets used

// Re-export all integration functions
export * from "./integration-functions";

// Get services
const auth = getAuth();
const db = getFirestore();
const messaging = getMessaging();

// Email configuration (nodemailer not available in this setup)
// const transporter = nodemailer.createTransporter({
//   service: "gmail",
//   auth: {
//     user: process.env.EMAIL_USER,
//     pass: process.env.EMAIL_PASS,
//   },
// });

/**
 * Cloud Function to logout user from all devices
 * This function revokes all refresh tokens for a user, forcing logout from all devices
 */
export const logoutFromAllDevices = onCall(async (request) => {
  // Check if user is authenticated
  if (!request.auth) {
    throw new HttpsError(
      "unauthenticated",
      "The function must be called while authenticated.",
    );
  }

  const uid = request.auth.uid;
  console.log(`Logout from all devices requested for user: ${uid}`);

  // Revoke all refresh tokens for the user
  await auth.revokeRefreshTokens(uid);
  console.log(`Revoked refresh tokens for user: ${uid}`);
  
  // Set a logout flag in Firestore that devices can check
  const userLogoutRef = db.collection("user_logout_flags").doc(uid);
  await userLogoutRef.set({
    uid: uid,
    logoutRequested: true,
    reason: "password_changed",
    timestamp: new Date(),
    message: "Your password has been changed. For security reasons, you have been logged out from all devices.",
  });
  console.log(`Set logout flag for user: ${uid}`);
  
  // Update device tracking in Firestore
  const userDevicesRef = db.collection("user_devices").doc(uid);
  
  try {
    const userDevicesDoc = await userDevicesRef.get();
    if (userDevicesDoc.exists) {
      const userDeviceInfo = userDevicesDoc.data();
      const activeDevices = userDeviceInfo?.activeDevices || [];
      
      // Mark all devices as inactive
      const updatedDevices = activeDevices.map((device: any) => ({
        ...device,
        isActive: false,
        lastUpdated: new Date(),
      }));
      
      await userDevicesRef.update({
        activeDevices: updatedDevices,
        lastUpdated: new Date(),
      });
      
      console.log(`Marked ${updatedDevices.length} devices as inactive for user: ${uid}`);
    }
  } catch (firestoreError) {
    console.error("Error updating device tracking:", firestoreError);
    // Don't fail the function if device tracking update fails
  }

  // Send FCM notifications to all devices (optional backup)
  try {
    await sendLogoutNotifications(uid);
  } catch (fcmError) {
    console.error("Error sending FCM notifications:", fcmError);
    // Don't fail the function if FCM fails
  }

  console.log(`Successfully logged out user ${uid} from all devices`);
  
  return {
    success: true,
    message: "Logged out from all devices successfully",
  };
});

/**
 * Cloud Function to get user's active devices
 */
export const getUserDevices = onCall(async (request) => {
  if (!request.auth) {
    throw new HttpsError(
      "unauthenticated",
      "The function must be called while authenticated.",
    );
  }

  const uid = request.auth.uid;
  const userDevicesRef = db.collection("user_devices").doc(uid);
  
  const userDevicesDoc = await userDevicesRef.get();
  
  if (!userDevicesDoc.exists) {
    return {
      success: true,
      devices: [],
    };
  }

  const userDeviceInfo = userDevicesDoc.data();
  const activeDevices = userDeviceInfo?.activeDevices || [];

  return {
    success: true,
    devices: activeDevices,
  };
});

/**
 * Cloud Function to remove a specific device
 */
export const removeDevice = onCall(async (request) => {
  if (!request.auth) {
    throw new HttpsError(
      "unauthenticated",
      "The function must be called while authenticated.",
    );
  }

  const uid = request.auth.uid;
  const deviceId = request.data.deviceId;

  if (!deviceId) {
    throw new HttpsError(
      "invalid-argument",
      "Device ID is required",
    );
  }

  const userDevicesRef = db.collection("user_devices").doc(uid);
  
  const userDevicesDoc = await userDevicesRef.get();
  
  if (!userDevicesDoc.exists) {
    throw new HttpsError(
      "not-found",
      "User device tracking not found",
    );
  }

  const userDeviceInfo = userDevicesDoc.data();
  const activeDevices = userDeviceInfo?.activeDevices || [];
  
  // Remove the specified device
  const updatedDevices = activeDevices.filter((device: any) => device.deviceId !== deviceId);
  
  await userDevicesRef.update({
    activeDevices: updatedDevices,
    lastUpdated: new Date(),
  });

  // Also remove from device_sessions collection
  const deviceSessionRef = db.collection("device_sessions").doc(`${uid}_${deviceId}`);
  await deviceSessionRef.delete();

  console.log(`Removed device ${deviceId} for user: ${uid}`);

  return {
    success: true,
    message: `Device ${deviceId} removed successfully`,
  };
});

/**
 * Helper function to send FCM notifications to all user devices
 */
async function sendLogoutNotifications(uid: string) {
  try {
    // Get all active devices for the user
    const userDevicesRef = db.collection("user_devices").doc(uid);
    const userDevicesDoc = await userDevicesRef.get();
    
    if (!userDevicesDoc.exists) {
      console.log("No devices found for user:", uid);
      return;
    }

    const userDeviceInfo = userDevicesDoc.data();
    const activeDevices = userDeviceInfo?.activeDevices || [];
    
    // Send FCM notification to each device
    for (const device of activeDevices) {
      if (device.deviceToken && device.isActive) {
        try {
          const message = {
            token: device.deviceToken,
            notification: {
              title: "Session Terminated",
              body: "Your account has been logged out from all devices for security reasons.",
            },
            data: {
              type: "logout_all_devices",
              reason: "password_changed",
              message: "Your password has been changed. For security reasons, you have been logged out from all devices. Please log in again with your new password.",
              timestamp: Date.now().toString(),
            },
          };

          await messaging.send(message);
          console.log(`Sent logout notification to device: ${device.deviceId}`);
        } catch (fcmError) {
          console.error(`Failed to send notification to device ${device.deviceId}:`, fcmError);
        }
      }
    }
  } catch (error) {
    console.error("Error in sendLogoutNotifications:", error);
    throw error;
  }
}

// Email functions removed due to nodemailer dependency issues
// These would need to be implemented with a different email service

/**
 * Cloud Function to send push notifications to Android devices
 * This function can be called from the Admin Web Interface to send notifications 
 * to specific users or all users of the Android app
 */
export const sendAdminNotification = onCall(async (request) => {
  if (!request.auth) {
    throw new HttpsError(
      "unauthenticated",
      "The function must be called while authenticated.",
    );
  }

  // Verify if the user is an admin
  try {
    const userDoc = await db.collection("users").doc(request.auth.uid).get();
    if (!userDoc.exists) {
      throw new HttpsError("permission-denied", "User not found");
    }
    
    const userData = userDoc.data();
    if (!userData || (userData.role !== "admin" && userData.role !== "ADMIN")) {
      throw new HttpsError("permission-denied", "Admin privileges required");
    }
  } catch (error: any) {
    console.error("Error verifying admin status:", error);
    throw new HttpsError("internal", "Failed to verify admin status");
  }

  const {
    title,
    message,
    priority,
    topic,
    userIds,
    action,
    data,
  } = request.data;

  if (!title || !message) {
    throw new HttpsError(
      "invalid-argument",
      "Title and message are required",
    );
  }

  try {
    let sentCount = 0;
    let failedCount = 0;
    const notificationResults = [];

    // Case 1: Send to specific users
    if (userIds && Array.isArray(userIds) && userIds.length > 0) {
      console.log(`Sending notification to ${userIds.length} specific users`);
      
      for (const userId of userIds) {
        try {
          // Get all devices for this user
          const userDevicesRef = db.collection("user_devices").doc(userId);
          const userDevicesDoc = await userDevicesRef.get();
          
          if (!userDevicesDoc.exists) {
            console.log(`No devices found for user: ${userId}`);
            continue;
          }
          
          const userDeviceInfo = userDevicesDoc.data();
          const activeDevices = userDeviceInfo?.activeDevices || [];
          
          // Send to each active device
          for (const device of activeDevices) {
            if (device.deviceToken && device.isActive) {
              try {
                const fcmMessage = {
                  token: device.deviceToken,
                  notification: {
                    title: title,
                    body: message,
                  },
                  data: {
                    ...data,
                    title: title,
                    message: message,
                    priority: priority || "normal",
                    action: action || "OPEN_APP",
                    sentBy: request.auth.uid,
                    sentAt: Date.now().toString(),
                  },
                };
                
                await messaging.send(fcmMessage);
                sentCount++;
                notificationResults.push({
                  userId: userId,
                  deviceId: device.deviceId,
                  status: "sent",
                });
                
                console.log(`Sent notification to user ${userId} device ${device.deviceId}`);
                
                // Also record the notification in Firestore
                await db.collection("notifications").add({
                  title: title,
                  message: message,
                  priority: priority || "normal",
                  action: action || "OPEN_APP",
                  recipientId: userId,
                  senderId: request.auth.uid,
                  type: "ADMIN_NOTIFICATION",
                  timestamp: new Date(),
                  isRead: false,
                  data: data || {},
                });
              } catch (fcmError: any) {
                console.error(`Failed to send notification to user ${userId} device ${device.deviceId}:`, fcmError);
                failedCount++;
                notificationResults.push({
                  userId: userId,
                  deviceId: device.deviceId,
                  status: "failed",
                  error: fcmError.message || "Unknown FCM error",
                });
              }
            }
          }
        } catch (userError) {
          console.error(`Error processing user ${userId}:`, userError);
          failedCount++;
        }
      }
    }
    // Case 2: Send to a topic (all users or a specific group)
    else if (topic) {
      console.log(`Sending notification to topic: ${topic}`);
      
      try {
        const fcmMessage = {
          topic: topic,
          notification: {
            title: title,
            body: message,
          },
          data: {
            ...data,
            title: title,
            message: message,
            priority: priority || "normal",
            action: action || "OPEN_APP",
            sentBy: request.auth.uid,
            sentAt: Date.now().toString(),
          },
        };
        
        const response = await messaging.send(fcmMessage);
        sentCount = 1; // Count as one successful topic delivery
        
        console.log(`Sent notification to topic ${topic}: ${response}`);
        
        // Also record the notification in Firestore for reporting
        await db.collection("admin_notifications").add({
          title: title,
          message: message,
          priority: priority || "normal",
          action: action || "OPEN_APP",
          topic: topic,
          senderId: request.auth.uid,
          type: "TOPIC_NOTIFICATION",
          timestamp: new Date(),
          data: data || {},
        });
      } catch (topicError) {
        console.error(`Failed to send notification to topic ${topic}:`, topicError);
        failedCount = 1;
      }
    }
    // Case 3: Send to all users (fallback if neither userIds nor topic specified)
    else {
      console.log("Sending notification to all users");
      
      try {
        // Send to "all-users" topic (assuming devices are subscribed)
        const fcmMessage = {
          topic: "all-users",
          notification: {
            title: title,
            body: message,
          },
          data: {
            ...data,
            title: title,
            message: message,
            priority: priority || "normal",
            action: action || "OPEN_APP",
            sentBy: request.auth.uid,
            sentAt: Date.now().toString(),
          },
        };
        
        const response = await messaging.send(fcmMessage);
        sentCount = 1; // Count as one successful topic delivery
        
        console.log(`Sent notification to all users: ${response}`);
        
        // Also record the notification in Firestore
        await db.collection("admin_notifications").add({
          title: title,
          message: message,
          priority: priority || "normal",
          action: action || "OPEN_APP",
          topic: "all-users",
          senderId: request.auth.uid,
          type: "BROADCAST_NOTIFICATION",
          timestamp: new Date(),
          data: data || {},
        });
      } catch (broadcastError) {
        console.error("Failed to broadcast notification:", broadcastError);
        failedCount = 1;
      }
    }

    return {
      success: true,
      sent: sentCount,
      failed: failedCount,
      results: notificationResults,
    };
  } catch (error: any) {
    console.error("Error sending notifications:", error);
    throw new HttpsError("internal", `Failed to send notifications: ${error.message || "Unknown error"}`);
  }
});

/**
 * Cloud Function trigger to clean up Firebase Auth account when pending_teachers document is deleted
 */
export const cleanupRejectedTeacher = onDocumentDeleted("pending_teachers/{docId}", async (event) => {
  const docId = event.params.docId;
  const deletedData = event.data?.data();
  
  if (!deletedData) {
    console.log(`No data found for deleted pending_teachers document: ${docId}`);
    return;
  }
  
  const uid = deletedData.uid;
  const status = deletedData.status;
  
  if (!uid) {
    console.log(`No UID found in deleted pending_teachers document: ${docId}`);
    return;
  }
  
  // Only clean up if the status was "rejected"
  if (status === "rejected") {
    try {
      console.log(`Cleaning up Firebase Auth account for rejected teacher: ${uid}`);
      
      // Delete the Firebase Auth account
      await auth.deleteUser(uid);
      console.log(`Successfully deleted Firebase Auth account for UID: ${uid}`);
      
      // Log the cleanup event
      await db.collection("system_events").add({
        eventType: "REJECTED_TEACHER_CLEANUP",
        targetUserId: uid,
        timestamp: new Date(),
        description: `Automatically cleaned up Firebase Auth account for rejected teacher: ${uid}`,
        details: {
          docId: docId,
          status: status,
          email: deletedData.email,
          firstName: deletedData.firstName,
          lastName: deletedData.lastName,
        },
      });
      
      console.log(`Successfully cleaned up rejected teacher account: ${uid}`);
    } catch (error: any) {
      console.error(`Error cleaning up Firebase Auth account for UID ${uid}:`, error);
      
      // If it's a user not found error, that's actually okay - the account was already cleaned up
      if (error.code === "auth/user-not-found") {
        console.log(`Firebase Auth account for UID ${uid} was already deleted or never existed`);
        
        // Still log the event
        await db.collection("system_events").add({
          eventType: "REJECTED_TEACHER_CLEANUP",
          targetUserId: uid,
          timestamp: new Date(),
          description: `Firebase Auth account for rejected teacher was already cleaned up: ${uid}`,
          details: {
            docId: docId,
            status: status,
            email: deletedData.email,
            firstName: deletedData.firstName,
            lastName: deletedData.lastName,
            note: "Account was already deleted or never existed",
          },
        });
      } else {
        // Log the error for manual cleanup
        await db.collection("system_events").add({
          eventType: "REJECTED_TEACHER_CLEANUP_ERROR",
          targetUserId: uid,
          timestamp: new Date(),
          description: `Failed to clean up Firebase Auth account for rejected teacher: ${uid}`,
          error: error.message,
          details: {
            docId: docId,
            status: status,
            email: deletedData.email,
            firstName: deletedData.firstName,
            lastName: deletedData.lastName,
          },
        });
      }
    }
  } else {
    console.log(`Skipping cleanup for pending_teachers document ${docId} with status: ${status}`);
  }
});

/**
 * Cloud Function to force sync of all data between Android app and Admin website
 * This can be triggered from the Admin website to ensure data consistency
 */
export const forceSyncAppData = onCall(async (request) => {
  if (!request.auth) {
    throw new HttpsError(
      "unauthenticated",
      "The function must be called while authenticated.",
    );
  }

  // Verify if the user is an admin
  try {
    const userDoc = await db.collection("users").doc(request.auth.uid).get();
    if (!userDoc.exists) {
      throw new HttpsError("permission-denied", "User not found");
    }
    
    const userData = userDoc.data();
    if (!userData || (userData.role !== "admin" && userData.role !== "ADMIN")) {
      throw new HttpsError("permission-denied", "Admin privileges required");
    }
  } catch (error: any) {
    console.error("Error verifying admin status:", error);
    throw new HttpsError("internal", "Failed to verify admin status");
  }

  const {syncType, targetUserIds} = request.data;

  try {
    // Record the sync request
    const syncRequestRef = await db.collection("sync_requests").add({
      requestedBy: request.auth.uid,
      timestamp: new Date(),
      syncType: syncType || "full",
      targetUserIds: targetUserIds || [],
      status: "in_progress",
    });

    // Process different sync types
    let result;
    
    switch (syncType) {
      case "user_data":
        result = await syncUserData(targetUserIds, syncRequestRef.id);
        break;
      case "trip_data":
        result = await syncTripData(targetUserIds, syncRequestRef.id);
        break;
      case "location_data":
        result = await syncLocationData(syncRequestRef.id);
        break;
      case "device_data":
        result = await syncDeviceData(targetUserIds, syncRequestRef.id);
        break;
      case "full":
      default:
        // Perform all sync operations
        const userData = await syncUserData(targetUserIds, syncRequestRef.id);
        const tripData = await syncTripData(targetUserIds, syncRequestRef.id);
        const locationData = await syncLocationData(syncRequestRef.id);
        const deviceData = await syncDeviceData(targetUserIds, syncRequestRef.id);
        
        result = {
          userData,
          tripData,
          locationData,
          deviceData,
        };
        break;
    }

    // Update the sync request status
    await syncRequestRef.update({
      status: "completed",
      completedAt: new Date(),
      result: result,
    });

    // Create a system event for auditing
    await db.collection("system_events").add({
      eventType: "DATA_SYNC",
      initiatedBy: request.auth.uid,
      timestamp: new Date(),
      description: `Admin-initiated data sync: ${syncType || "full"}`,
      syncRequestId: syncRequestRef.id,
      details: {
        syncType: syncType || "full",
        targetUserIds: targetUserIds || [],
      },
    });

    // Send notification to targeted devices
    if (targetUserIds && Array.isArray(targetUserIds) && targetUserIds.length > 0) {
      for (const userId of targetUserIds) {
        await notifyUserToSync(userId, syncType || "full", syncRequestRef.id);
      }
    } else {
      // Send to all-users topic
      await messaging.send({
        topic: "all-users",
        notification: {
          title: "Data Synchronization",
          body: "Please sync your app to get the latest updates",
        },
        data: {
          syncType: syncType || "full",
          syncRequestId: syncRequestRef.id,
          action: "SYNC_DATA",
          sentBy: request.auth.uid,
          sentAt: Date.now().toString(),
        },
      });
    }

    return {
      success: true,
      syncRequestId: syncRequestRef.id,
      result: result,
    };
  } catch (error: any) {
    console.error("Error forcing data sync:", error);
    throw new HttpsError("internal", `Failed to sync data: ${error.message || "Unknown error"}`);
  }
});

// Helper function to sync user data
async function syncUserData(targetUserIds: string[] | null, syncRequestId: string) {
  try {
    let usersSnapshot;
    
    // If specific users are targeted, filter the query
    if (targetUserIds && Array.isArray(targetUserIds) && targetUserIds.length > 0) {
      // Due to Firestore limitations on "in" queries, we might need to batch
      // Only process up to 10 users at a time (Firestore limit)
      const batchedIds = targetUserIds.length > 10 ? targetUserIds.slice(0, 10) : targetUserIds;
      usersSnapshot = await db.collection("users")
        .where("uid", "in", batchedIds)
        .get();
    } else {
      usersSnapshot = await db.collection("users").get();
    }
    
    // Create a sync batch
    let processedCount = 0;
    
    // Process in batches due to Firebase limits
    const batch = db.batch();
    
    usersSnapshot.forEach((doc) => {
      // Add sync flag to each user
      batch.update(doc.ref, {
        _lastSynced: new Date(),
        _syncRequestId: syncRequestId,
        _needsSync: true,
      });
      
      processedCount++;
    });
    
    await batch.commit();
    
    return {
      processedCount,
      success: true,
    };
  } catch (error: any) {
    console.error("Error syncing user data:", error);
    return {
      error: error.message,
      success: false,
    };
  }
}

// Helper function to sync trip data
async function syncTripData(targetUserIds: string[] | null, syncRequestId: string) {
  try {
    let tripsSnapshot;
    
    // If specific users are targeted, filter by teacher or participants
    if (targetUserIds && Array.isArray(targetUserIds) && targetUserIds.length > 0) {
      // Due to Firestore limitations on "in" queries, we might need to batch
      // Only process up to 10 users at a time (Firestore limit)
      const batchedIds = targetUserIds.length > 10 ? targetUserIds.slice(0, 10) : targetUserIds;
      tripsSnapshot = await db.collection("trips")
        .where("teacherId", "in", batchedIds)
        .get();
    } else {
      tripsSnapshot = await db.collection("trips").get();
    }
    
    // Create a sync batch
    let processedCount = 0;
    
    // Process in batches due to Firebase limits
    const batch = db.batch();
    
    tripsSnapshot.forEach((doc) => {
      // Add sync flag to each trip
      batch.update(doc.ref, {
        _lastSynced: new Date(),
        _syncRequestId: syncRequestId,
        _needsSync: true,
      });
      
      processedCount++;
    });
    
    await batch.commit();
    
    return {
      processedCount,
      success: true,
    };
  } catch (error: any) {
    console.error("Error syncing trip data:", error);
    return {
      error: error.message,
      success: false,
    };
  }
}

// Helper function to sync location data
async function syncLocationData(syncRequestId: string) {
  try {
    const locationsSnapshot = await db.collection("locations").get();
    
    // Create a sync batch
    let processedCount = 0;
    
    // Process in batches due to Firebase limits
    const batch = db.batch();
    
    locationsSnapshot.forEach((doc) => {
      // Add sync flag to each location
      batch.update(doc.ref, {
        _lastSynced: new Date(),
        _syncRequestId: syncRequestId,
        _needsSync: true,
      });
      
      processedCount++;
    });
    
    await batch.commit();
    
    return {
      processedCount,
      success: true,
    };
  } catch (error: any) {
    console.error("Error syncing location data:", error);
    return {
      error: error.message,
      success: false,
    };
  }
}

// Helper function to sync device data
async function syncDeviceData(targetUserIds: string[] | null, syncRequestId: string) {
  try {
    // If specific users are targeted, get their devices
    if (targetUserIds && Array.isArray(targetUserIds) && targetUserIds.length > 0) {
      // Process each user's devices
      let processedCount = 0;
      
      for (const userId of targetUserIds) {
        const userDevicesDoc = await db.collection("user_devices").doc(userId).get();
        
        if (userDevicesDoc.exists) {
          await userDevicesDoc.ref.update({
            _lastSynced: new Date(),
            _syncRequestId: syncRequestId,
            _needsSync: true,
          });
          
          processedCount++;
        }
      }
      
      return {
        processedCount,
        success: true,
      };
    } else {
      // Process all devices
      const devicesSnapshot = await db.collection("user_devices").get();
      let processedCount = 0;
      
      // Process in batches due to Firebase limits
      const batch = db.batch();
      
      devicesSnapshot.forEach((doc) => {
        // Add sync flag to each device document
        batch.update(doc.ref, {
          _lastSynced: new Date(),
          _syncRequestId: syncRequestId,
          _needsSync: true,
        });
        
        processedCount++;
      });
      
      await batch.commit();
      
      return {
        processedCount,
        success: true,
      };
    }
  } catch (error: any) {
    console.error("Error syncing device data:", error);
    return {
      error: error.message,
      success: false,
    };
  }
}

// Helper function to notify a specific user to sync their app
async function notifyUserToSync(userId: string, syncType: string, syncRequestId: string) {
  try {
    // Get user devices
    const userDevicesDoc = await db.collection("user_devices").doc(userId).get();
    
    if (!userDevicesDoc.exists) {
      console.log(`No devices found for user: ${userId}`);
      return;
    }
    
    const userDeviceInfo = userDevicesDoc.data();
    const activeDevices = userDeviceInfo?.activeDevices || [];
    
    // Send to each active device
    for (const device of activeDevices) {
      if (device.deviceToken && device.isActive) {
        try {
          const fcmMessage = {
            token: device.deviceToken,
            notification: {
              title: "Data Synchronization",
              body: "Please sync your app to get the latest updates",
            },
            data: {
              syncType: syncType,
              syncRequestId: syncRequestId,
              action: "SYNC_DATA",
              timestamp: Date.now().toString(),
            },
          };
          
          await messaging.send(fcmMessage);
          console.log(`Sent sync notification to user ${userId} device ${device.deviceId}`);
        } catch (fcmError: any) {
          console.error(`Failed to send notification to user ${userId} device ${device.deviceId}:`, fcmError);
        }
      }
    }
  } catch (error: any) {
    console.error(`Error notifying user ${userId} to sync:`, error);
  }
}

/**
 * Cloud Function to list all available backups
 * This is used by the admin interface to show available backups
 */
export const listBackups = onCall(async (request) => {
  if (!request.auth) {
    throw new HttpsError(
      "unauthenticated",
      "The function must be called while authenticated.",
    );
  }

  // Verify if the user is an admin
  try {
    const userDoc = await db.collection("users").doc(request.auth.uid).get();
    if (!userDoc.exists) {
      throw new HttpsError("permission-denied", "User not found");
    }
    
    const userData = userDoc.data();
    if (!userData || (userData.role !== "admin" && userData.role !== "ADMIN")) {
      throw new HttpsError("permission-denied", "Admin privileges required");
    }
  } catch (error: any) {
    console.error("Error verifying admin status:", error);
    throw new HttpsError("internal", "Failed to verify admin status");
  }

  try {
    // Get all backup records
    const backupsSnapshot = await db.collection("backups")
      .orderBy("timestamp", "desc")
      .get();

    interface BackupRecord {
      id: string;
      timestamp: any;
      createdBy: string;
      type: string;
      status: string;
      collections?: string[];
      fileUrl?: string;
      size?: number;
      completedAt?: any;
      [key: string]: any;
    }

    const backups: BackupRecord[] = [];
    
    backupsSnapshot.forEach((doc) => {
      const data = doc.data();
      backups.push({
        id: doc.id,
        timestamp: data.timestamp || new Date(),
        createdBy: data.createdBy || "unknown",
        type: data.type || "unknown",
        status: data.status || "unknown",
        collections: data.collections || [],
        fileUrl: data.fileUrl,
        size: data.size,
        completedAt: data.completedAt,
        ...data,
      });
    });

    return {
      success: true,
      backups: backups,
    };
  } catch (error: any) {
    console.error("Error listing backups:", error);
    throw new HttpsError("internal", `Failed to list backups: ${error.message || "Unknown error"}`);
  }
});

export const getAppStatistics = onCall(async (request) => {
  if (!request.auth) {
    throw new HttpsError(
      "unauthenticated",
      "The function must be called while authenticated.",
    );
  }

  // Verify if the user is an admin
  try {
    const userDoc = await db.collection("users").doc(request.auth.uid).get();
    if (!userDoc.exists) {
      throw new HttpsError("permission-denied", "User not found");
    }
    
    const userData = userDoc.data();
    if (!userData || (userData.role !== "admin" && userData.role !== "ADMIN")) {
      throw new HttpsError("permission-denied", "Admin privileges required");
    }
  } catch (error: any) {
    console.error("Error verifying admin status:", error);
    throw new HttpsError("internal", "Failed to verify admin status");
  }

  try {
    // Get count of active devices
    const deviceSessionsSnapshot = await db.collection("device_sessions")
      .where("isActive", "==", true)
      .get();
    
    const activeDevicesCount = deviceSessionsSnapshot.size;
    
    // Get count of users by role
    const usersSnapshot = await db.collection("users").get();
    let studentCount = 0;
    let teacherCount = 0;
    let adminCount = 0;
    let otherCount = 0;
    
    usersSnapshot.forEach((doc) => {
      const userData = doc.data();
      const role = userData.role ? userData.role.toLowerCase() : "other";
      
      if (role === "student") studentCount++;
      else if (role === "teacher" || role === "faculty") teacherCount++;
      else if (role === "admin") adminCount++;
      else otherCount++;
    });
    
    // Get recent system events
    const recentEventsSnapshot = await db.collection("system_events")
      .orderBy("timestamp", "desc")
      .limit(10)
      .get();
    
    interface SystemEvent {
      eventType: string;
      userId?: string;
      description: string;
      timestamp: any;
      [key: string]: any;
    }
    
    const recentEvents: Array<SystemEvent & {id: string}> = [];
    recentEventsSnapshot.forEach((doc) => {
      const docData = doc.data() as SystemEvent;
      recentEvents.push({
        id: doc.id,
        ...docData,
      });
    });
    
    // Get app version distribution
    interface VersionDistribution {
      [version: string]: number;
    }
    
    const versionDistribution: VersionDistribution = {};
    deviceSessionsSnapshot.forEach((doc) => {
      const data = doc.data();
      if (data.appVersion) {
        const version = String(data.appVersion);
        versionDistribution[version] = (versionDistribution[version] || 0) + 1;
      }
    });
    
    return {
      success: true,
      statistics: {
        activeDevices: activeDevicesCount,
        users: {
          total: usersSnapshot.size,
          students: studentCount,
          teachers: teacherCount,
          admins: adminCount,
          other: otherCount,
        },
        recentEvents: recentEvents,
        versionDistribution: versionDistribution,
      },
    };
  } catch (error: any) {
    console.error("Error getting app statistics:", error);
    throw new HttpsError("internal", `Failed to get app statistics: ${error.message}`);
  }
});

/**
 * Scheduled purge of unverified Firebase Auth accounts and matching pending documents.
 * Runs daily; delete window configurable via maxAgeHours.
 */
export const purgeUnverifiedAuthUsers = onSchedule("every 24 hours", async () => {
    const authSvc = getAuth();
    const dbSvc = getFirestore();

    const maxAgeHours = 24; // only purge accounts older than this
    const cutoffMs = Date.now() - maxAgeHours * 60 * 60 * 1000;

    let nextPageToken: string | undefined = undefined;
    let deletedCount = 0;

    do {
      const result = await authSvc.listUsers(1000, nextPageToken);
      for (const user of result.users) {
        try {
          if (!user.email || user.emailVerified) continue;

          const createdMs = new Date(user.metadata.creationTime).getTime();
          if (isNaN(createdMs) || createdMs > cutoffMs) continue;

          // Safeguard: never purge accounts with admin role in Firestore
          try {
            const userDoc = await dbSvc.collection("users").doc(user.uid).get();
            if (userDoc.exists) {
              const role = (userDoc.data()?.role ?? "").toLowerCase();
              if (role === "admin") {
                // Skip deletion for admin accounts even if unverified
                continue;
              }
            }
          } catch (_) {
            // If Firestore lookup fails, proceed cautiously (no-op)
          }

          // Best-effort cleanup of pending docs keyed by email
          const email = user.email;
          await dbSvc.collection("pending_users").doc(email).delete().catch(() => {});
          await dbSvc.collection("pending_teachers").doc(email).delete().catch(() => {});

          await authSvc.deleteUser(user.uid);
          deletedCount++;
        } catch (err) {
          console.error("purgeUnverifiedAuthUsers error for", user.uid, err);
        }
      }
      nextPageToken = result.pageToken;
    } while (nextPageToken);

    console.log(`purgeUnverifiedAuthUsers completed. Deleted: ${deletedCount}`);
  }
);

/**
 * Manual on-demand purge trigger (admin only).
 */
export const purgeUnverifiedAuthUsersNow = onCall(async (request) => {
  if (!request.auth) {
    throw new HttpsError("unauthenticated", "Must be authenticated.");
  }

  const dbSvc = getFirestore();
  const callerDoc = await dbSvc.collection("users").doc(request.auth.uid).get();
  if (!callerDoc.exists || (callerDoc.data()?.role ?? "").toLowerCase() !== "admin") {
    throw new HttpsError("permission-denied", "Admin privileges required.");
  }

  const authSvc = getAuth();
  let nextPageToken: string | undefined = undefined;
  let deletedCount = 0;

  do {
    const result = await authSvc.listUsers(1000, nextPageToken);
    for (const user of result.users) {
      try {
        if (!user.email || user.emailVerified) continue;
        await dbSvc.collection("pending_users").doc(user.email).delete().catch(() => {});
        await dbSvc.collection("pending_teachers").doc(user.email).delete().catch(() => {});
        await authSvc.deleteUser(user.uid);
        deletedCount++;
      } catch (err) {
        console.error("purgeUnverifiedAuthUsersNow error for", user.uid, err);
      }
    }
    nextPageToken = result.pageToken;
  } while (nextPageToken);

  return {success: true, deleted: deletedCount};
});

/**
 * Cancel a pending signup: removes pending_users/pending_teachers doc and deletes the Auth user.
 * Allowed for the signed-in user themselves (matching email) or admins.
 */
export const cancelPendingSignup = onCall(async (request) => {
  if (!request.auth) {
    throw new HttpsError("unauthenticated", "Must be authenticated.");
  }

  const email = (request.data?.email as string | undefined)?.trim();
  if (!email) {
    throw new HttpsError("invalid-argument", "Email is required.");
  }

  const dbSvc = getFirestore();
  const authSvc = getAuth();

  // Check permission: caller email matches or is admin
  const callerUid = request.auth.uid;
  const callerEmail = (request.auth.token?.email as string | undefined) || "";
  let isAdmin = false;
  try {
    const callerDoc = await dbSvc.collection("users").doc(callerUid).get();
    isAdmin = (callerDoc.data()?.role ?? "").toLowerCase() === "admin";
  } catch (_) {}

  if (!isAdmin && callerEmail.toLowerCase() !== email.toLowerCase()) {
    throw new HttpsError("permission-denied", "Not allowed to cancel this signup.");
  }

  try {
    // Best-effort delete pending docs
    await dbSvc.collection("pending_users").doc(email).delete().catch(() => {});
    await dbSvc.collection("pending_teachers").doc(email).delete().catch(() => {});

    // Find Auth user by email and delete
    // listUsers does not filter by email; use getUserByEmail which throws if not found
    try {
      const userRec = await authSvc.getUserByEmail(email);
      // Only delete if not verified
      if (!userRec.emailVerified) {
        await authSvc.deleteUser(userRec.uid);
      }
    } catch (e: any) {
      // user-not-found is fine; ignore
      if (e?.code !== "auth/user-not-found") {
        console.error("cancelPendingSignup getUserByEmail error", e);
      }
    }

    await dbSvc.collection("system_events").add({
      type: "signup_cancelled",
      message: `Cancelled signup for ${email}`,
      timestamp: new Date(),
      user: callerUid,
    });

    return {success: true};
  } catch (err: any) {
    console.error("cancelPendingSignup error", err);
    throw new HttpsError("internal", err?.message || "Failed to cancel pending signup");
  }
});

// Also clean up trip subcollections and related chat on trip delete
export const cascadeDeleteTripData = onDocumentDeleted("trips/{tripId}", async (event) => {
  const tripId = event.params.tripId;
  try {
    console.log(`Cascade delete: trips/${tripId}/participants and related group chat`);

    // Delete participants subcollection
    const participantsRef = db.collection("trips").doc(tripId).collection("participants");
    const participantsSnapshot = await participantsRef.get();

    let batch = db.batch();
    let opCount = 0;
    const limit = 450;

    for (const doc of participantsSnapshot.docs) {
      batch.delete(doc.ref);
      opCount++;
      if (opCount >= limit) {
        await batch.commit();
        batch = db.batch();
        opCount = 0;
      }
    }

    if (opCount > 0) {
      await batch.commit();
    }

    console.log(`Cascade deleted ${participantsSnapshot.size} participants for trip ${tripId}`);

    // NEW: Delete top-level locations for this trip
    const locationsSnapshot = await db.collection("locations").where("tripId", "==", tripId).get();
    {
      let locBatch = db.batch();
      let locOps = 0;
      const locLimit = 450;
      for (const doc of locationsSnapshot.docs) {
        locBatch.delete(doc.ref);
        locOps++;
        if (locOps >= locLimit) {
          await locBatch.commit();
          locBatch = db.batch();
          locOps = 0;
        }
      }
      if (locOps > 0) {
        await locBatch.commit();
      }
    }
    console.log(`Cascade deleted ${locationsSnapshot.size} locations for trip ${tripId}`);

    // NEW: Delete any other subcollections under the trip document
    const tripDocRef = db.collection("trips").doc(tripId);
    const subcollections = await tripDocRef.listCollections();
    for (const subcol of subcollections) {
      if (subcol.id === "participants") continue; // already handled above
      const subSnap = await subcol.get();
      let subBatch = db.batch();
      let subOps = 0;
      const subLimit = 450;
      for (const doc of subSnap.docs) {
        subBatch.delete(doc.ref);
        subOps++;
        if (subOps >= subLimit) {
          await subBatch.commit();
          subBatch = db.batch();
          subOps = 0;
        }
      }
      if (subOps > 0) {
        await subBatch.commit();
      }
      console.log(`Cascade deleted ${subSnap.size} docs from trips/${tripId}/${subcol.id}`);
    }

    // Delete related group chat document (if exists). Our other function will cascade messages.
    const chatDocRef = db.collection("group_chats").doc(tripId);
    const chatDoc = await chatDocRef.get();
    if (chatDoc.exists) {
      await chatDocRef.delete();
      console.log(`Deleted related group chat document for trip ${tripId}`);
    } else {
      console.log(`No related group chat document found for trip ${tripId}`);
    }
  } catch (error: any) {
    console.error(`Cascade delete failed for trip ${tripId}:`, error);
  }
});

// Twilio secrets configuration (supports Firebase v2 secrets or environment variables)
// Twilio secrets removed; using FCM-only notification flow

// Twilio helper functions removed; using FCM-only workflow for alerts

export const onEmergencyAlertMessage = onDocumentCreated("group_chats/{tripId}/messages/{messageId}", async (event: any) => {
  try {
    const snap = event.data;
    if (!snap) {
      console.log("No snapshot in onEmergencyAlertMessage event");
      return;
    }

    const messageData = snap.data() as any;
    const type = messageData?.type;
    if (type !== "EMERGENCY_ALERT") {
      return; // Not an emergency alert
    }

    const tripId = event.params.tripId as string;
    const messageId = event.params.messageId as string;
    const senderId = messageData?.senderId as string | undefined;
    const senderName = messageData?.senderName as string | undefined;
    const content = messageData?.content as string | "";

    // Resolve Twilio credentials (Firebase secrets or environment variables)
    // Twilio credentials removed; using FCM-only notifications

    // Fetch trip information and emergency contacts
    const tripDoc = await db.collection("trips").doc(tripId).get();
    if (!tripDoc.exists) {
      console.warn(`Trip ${tripId} not found for SOS`);
      return;
    }
    const tripTitle = tripDoc.get("title") || "Trip";
    // const emergencyContacts = (tripDoc.get("emergencyContacts") as any[]) || [];

    // Fetch last known location for sender if available
    let locString = "Location not available";
    let mapsLink = "";
    if (senderId) {
      try {
        const participantDoc = await db
          .collection("trips")
          .doc(tripId)
          .collection("participants")
          .doc(senderId)
          .get();
        const loc = participantDoc.get("location") as any | undefined;
        if (loc && typeof loc.latitude === "number" && typeof loc.longitude === "number") {
          const lat = loc.latitude;
          const lng = loc.longitude;
          mapsLink = `https://maps.google.com/?q=${lat},${lng}`;
          const ts = typeof loc.timestamp === "number" ? new Date(loc.timestamp).toISOString() : "recent";
          locString = `Last known at ${lat}, ${lng} (updated ${ts})`;
        }
      } catch (e) {
        console.warn("Failed to fetch participant location:", e);
      }
    }

    // const voiceMessage = `Emergency alert for ${tripTitle}. ${senderName ? senderName + " " : ""}reports: ${content}. ${locString}. ${mapsLink ? "Map: " + mapsLink : ""}`;

    // Send FCM alerts to the trip teacher's devices instead of external SMS
    const teacherId = tripDoc.get("teacherId") as string | undefined;

    if (!teacherId) {
      console.warn(`No teacherId found on trip ${tripId}; skipping FCM alert`);
    } else {
      try {
        const userDevicesDoc = await db.collection("user_devices").doc(teacherId).get();
        const activeDevices = (userDevicesDoc.data()?.activeDevices || []).filter((d: any) => d?.deviceToken && d?.isActive);

        const title = `SOS: ${tripTitle}`;
        const body = `${senderName || "A participant"} triggered SOS. ${content ? content + " " : ""}${locString}${mapsLink ? " " + mapsLink : ""}`.trim();

        let sentCount = 0;
        for (const device of activeDevices) {
          try {
            const fcmMessage = {
              token: device.deviceToken,
              android: {
                // Ensure the message is delivered with urgency
                priority: "high" as const,
                notification: {
                  // Route auto-posted notifications to the high-importance safety channel
                  channelId: "safety_alerts",
                },
              },
              notification: {
                title,
                body,
              },
              data: {
                title,
                message: body,
                type: "EMERGENCY",
                priority: "urgent",
                action: "EMERGENCY",
                tripId,
                sentBy: senderId || "",
                recipientId: teacherId,
                sentAt: Date.now().toString(),
              },
            } as any;
            await messaging.send(fcmMessage);
            sentCount++;
          } catch (fcmErr: any) {
            console.error(`Failed to send SOS FCM to device ${device.deviceId}`, fcmErr);
          }
        }

        // Also record a teacher-facing notification in Firestore for UI visibility
        try {
          await db.collection("notifications").add({
            tripId,
            fromUserId: senderId || null,
            toUserId: teacherId,
            title,
            message: body,
            type: "EMERGENCY",
            priority: "URGENT",
            timestamp: new Date(),
            isRead: false,
          });
        } catch (notifErr) {
          console.warn("Failed to create teacher notification for SOS:", notifErr);
        }

        console.log(`SOS processed for trip ${tripId}, message ${messageId}. FCM sent to ${sentCount} teacher devices`);
      } catch (deviceErr: any) {
        console.error("Error fetching teacher devices for SOS FCM:", deviceErr);
      }
    }

    // Acknowledge to the sender (student) that SOS has been received
    if (senderId) {
      try {
        const senderDevicesDoc = await db.collection("user_devices").doc(senderId).get();
        const senderDevices = (senderDevicesDoc.data()?.activeDevices || []).filter((d: any) => d?.deviceToken && d?.isActive);

        const ackTitle = `SOS Received`;
        const ackBody = `Your emergency alert for ${tripTitle} was sent. Help is on the way.`;

        for (const device of senderDevices) {
          try {
            const fcmMessage = {
              token: device.deviceToken,
              android: {
                priority: "high" as const,
                notification: { channelId: "safety_alerts" },
              },
              notification: { title: ackTitle, body: ackBody },
              data: {
                title: ackTitle,
                message: ackBody,
                type: "EMERGENCY",
                priority: "urgent",
                action: "EMERGENCY",
                tripId,
                recipientId: senderId,
                sentAt: Date.now().toString(),
              },
            } as any;
            await messaging.send(fcmMessage);
          } catch (fcmErr: any) {
            console.error(`Failed to send SOS ACK FCM to sender device ${device.deviceId}`, fcmErr);
          }
        }

        // Also record a student-facing notification in Firestore
        try {
          await db.collection("notifications").add({
            tripId,
            fromUserId: senderId,
            toUserId: senderId,
            title: ackTitle,
            message: ackBody,
            type: "EMERGENCY",
            priority: "URGENT",
            timestamp: new Date(),
            isRead: false,
          });
        } catch (notifErr) {
          console.warn("Failed to create student ACK notification for SOS:", notifErr);
        }
      } catch (deviceErr: any) {
        console.error("Error fetching sender devices for SOS ACK FCM:", deviceErr);
      }
    }

    // Notify admins via notifications collection (web console visibility)
    try {
      const notification = {
        type: "EMERGENCY",
        title: `SOS: ${tripTitle}`,
        content: `${senderName || "A participant"} triggered SOS. ${content}`,
        tripId,
        severity: "CRITICAL",
        createdAt: new Date(),
        isRead: false,
        targetRole: "ADMIN",
      };
      await db.collection("notifications").add(notification);
    } catch (notifErr) {
      console.warn("Failed to create admin notification for SOS:", notifErr);
    }
  } catch (error) {
    console.error("Error in onEmergencyAlertMessage:", error);
  }
});
// ... existing code ...
// Firestore trigger: when a geofence alert is created, notify both teacher and student via FCM and create notifications
export const onGeofenceAlertCreated = onDocumentCreated("geofence_alerts/{alertId}", async (event: any) => {
  try {
    const snap = event.data;
    if (!snap) return;

    const alert = snap.data() as any;
    const tripId = String(alert?.tripId || "");
    const studentId = String(alert?.studentId || "");
    const alertType = String(alert?.alertType || "WARNING");
    const message = String(alert?.message || "Geofence alert");

    if (!tripId || !studentId) {
      console.warn("onGeofenceAlertCreated: Missing tripId or studentId on alert");
      return;
    }

    const tripDoc = await db.collection("trips").doc(tripId).get();
    if (!tripDoc.exists) {
      console.warn(`onGeofenceAlertCreated: Trip ${tripId} not found`);
      return;
    }

    const teacherId = tripDoc.get("teacherId") as string | undefined;
    const tripTitle = tripDoc.get("title") || "Trip";
    const title = alertType === "CRITICAL" || alertType === "EMERGENCY"
      ? `🚨 Safety Alert: ${tripTitle}`
      : `⚠️ Safety Alert: ${tripTitle}`;

    // Send to teacher devices (critical alert, high priority)
    if (teacherId) {
      try {
        const teacherDevicesDoc = await db.collection("user_devices").doc(teacherId).get();
        let teacherDevices = (teacherDevicesDoc.data()?.activeDevices || []).filter((d: any) => d?.deviceToken && d?.isActive);
        console.log(`Geofence alert: sending to ${teacherDevices.length} teacher device(s) for teacherId=${teacherId}, tripId=${tripId}, studentId=${studentId}`);

        // Fallback: query device_sessions if user_devices has no active tokens
        if (!teacherDevices.length) {
          const sessionsSnap = await db.collection("device_sessions")
            .where("userId", "==", teacherId)
            .where("isActive", "==", true)
            .get();
          const sessionDevices = sessionsSnap.docs.map(doc => doc.data()).filter((d: any) => d?.deviceToken);
          console.log(`Fallback device_sessions found ${sessionDevices.length} active teacher device(s)`);
          teacherDevices = sessionDevices;
        }

        for (const device of teacherDevices) {
          try {
            const fcmMessage = {
              token: device.deviceToken,
              android: { priority: "high" as const, notification: { channelId: "safety_alerts" } },
              notification: { title, body: message },
              data: {
                type: "SAFETY_ALERT",
                priority: "urgent",
                action: "SAFETY_ALERT",
                tripId,
                studentId,
                recipientId: teacherId,
                sentAt: Date.now().toString(),
              },
            } as any;
            const messageId = await messaging.send(fcmMessage);
            console.log(`FCM sent to teacher deviceId=${device.deviceId || 'unknown'} msgId=${messageId}`);
          } catch (err) {
            console.error("FCM to teacher device failed", err);
          }
        }

        // Record a teacher-facing notification
        await db.collection("notifications").add({
          tripId,
          fromUserId: studentId,
          toUserId: teacherId,
          title,
          message,
          type: "SAFETY_ALERT",
          priority: alertType === "CRITICAL" || alertType === "EMERGENCY" ? "URGENT" : "NORMAL",
          timestamp: new Date(),
          isRead: false,
        });
      } catch (e) {
        console.error("Teacher notification flow failed", e);
      }
    }

    // Send to student devices (ack + guidance)
    try {
      const studentDevicesDoc = await db.collection("user_devices").doc(studentId).get();
      const studentDevices = (studentDevicesDoc.data()?.activeDevices || []).filter((d: any) => d?.deviceToken && d?.isActive);
      console.log(`Geofence alert: sending to ${studentDevices.length} student device(s) for studentId=${studentId}, tripId=${tripId}`);

      const ackTitle = "You’re outside the safety zone";
      const ackBody = "Go back to the group immediately.";

      for (const device of studentDevices) {
        try {
          const fcmMessage = {
            token: device.deviceToken,
            android: { priority: "high" as const, notification: { channelId: "safety_alerts" } },
            notification: { title: ackTitle, body: ackBody },
            data: {
              type: "SAFETY_ALERT",
              priority: "urgent",
              action: "SAFETY_ALERT",
              tripId,
              studentId,
              recipientId: studentId,
              sentAt: Date.now().toString(),
            },
          } as any;
          const messageId = await messaging.send(fcmMessage);
          console.log(`FCM sent to student deviceId=${device.deviceId || 'unknown'} msgId=${messageId}`);
        } catch (err) {
          console.error("FCM to student device failed", err);
        }
      }

      // Record a student-facing notification
      await db.collection("notifications").add({
        tripId,
        fromUserId: studentId,
        toUserId: studentId,
        title: ackTitle,
        message: ackBody,
        type: "SAFETY_ALERT",
        priority: "URGENT",
        timestamp: new Date(),
        isRead: false,
      });
    } catch (e) {
      console.error("Student notification flow failed", e);
    }

    console.log(`onGeofenceAlertCreated processed for trip ${tripId}, student ${studentId}`);
  } catch (error: any) {
    console.error("Error processing geofence alert create:", error);
  }
});

/**
 * Scheduled cleanup for old location documents to prevent the collection from growing unbounded.
 * Retention: 48 hours (configurable).
 */
export const cleanupOldLocationsDaily = onSchedule({
  schedule: "every 24 hours",
  timeZone: "Etc/UTC",
}, async (event) => {
  try {
    const retentionMs = 48 * 60 * 60 * 1000; // 48 hours
    const cutoff = Date.now() - retentionMs;
    console.log(`[cleanupOldLocationsDaily] Starting cleanup. Cutoff=${new Date(cutoff).toISOString()}`);

    const batchSize = 300;
    let totalDeleted = 0;
    while (true) {
      const qs = await db.collection("locations")
        .where("timestamp", "<", cutoff)
        .orderBy("timestamp", "asc")
        .limit(batchSize)
        .get();
      if (qs.empty) break;
      const batch = db.batch();
      qs.docs.forEach((doc) => batch.delete(doc.ref));
      await batch.commit();
      totalDeleted += qs.size;
      console.log(`[cleanupOldLocationsDaily] Deleted batch of ${qs.size}. Total=${totalDeleted}`);
      // Yield between batches to avoid contention
      await new Promise((r) => setTimeout(r, 250));
    }

    console.log(`[cleanupOldLocationsDaily] Completed. Total deleted=${totalDeleted}`);
  } catch (err) {
    console.error("[cleanupOldLocationsDaily] Error during cleanup", err);
    throw err;
  }
});

/**
 * Cloud Function trigger: Send FCM push notification when a notification document is created
 * This ensures all notifications (geofence alerts, trip updates, etc.) trigger push notifications
 */
export const onNotificationCreated = onDocumentCreated("notifications/{notificationId}", async (event: any) => {
  try {
    const notificationData = event.data?.data();
    if (!notificationData) {
      console.log("No notification data found");
      return;
    }

    const toUserId = notificationData.toUserId;
    const title = notificationData.title || "TourApp Notification";
    const message = notificationData.message || "";
    const type = notificationData.type || "GENERAL";
    const priority = notificationData.priority || "NORMAL";
    const tripId = notificationData.tripId || "";

    if (!toUserId) {
      console.log("No target user ID in notification");
      return;
    }

    console.log(`Sending FCM notification to user ${toUserId}: ${title}`);

    // Get user's devices from user_devices collection (same pattern as geofence alerts)
    const userDevicesDoc = await db.collection("user_devices").doc(toUserId).get();
    let devices = (userDevicesDoc.data()?.activeDevices || []).filter((d: any) => d?.deviceToken && d?.isActive);
    console.log(`Found ${devices.length} active device(s) in user_devices for userId=${toUserId}`);

    // Fallback: check device_sessions collection
    if (!devices.length) {
      const sessionsSnap = await db.collection("device_sessions")
        .where("userId", "==", toUserId)
        .where("isActive", "==", true)
        .get();
      devices = sessionsSnap.docs.map(doc => doc.data()).filter((d: any) => d?.deviceToken);
      console.log(`Fallback device_sessions found ${devices.length} active device(s)`);
    }

    // Last fallback: check users collection for direct FCM token
    if (!devices.length) {
      const userDoc = await db.collection("users").doc(toUserId).get();
      if (userDoc.exists) {
        const userData = userDoc.data();
        const fcmToken = userData?.fcmToken || userData?.deviceToken;
        if (fcmToken) {
          devices = [{ deviceToken: fcmToken }];
          console.log(`Found FCM token in users collection for userId=${toUserId}`);
        }
      }
    }

    if (!devices.length) {
      console.log(`No FCM tokens found for user ${toUserId}`);
      return;
    }

    // Determine notification channel based on type
    let channelId = "general_notifications";
    if (type === "SAFETY_ALERT" || type === "EMERGENCY") {
      channelId = "safety_alerts";
    } else if (type === "TRIP_UPDATE") {
      channelId = "trip_updates";
    } else if (type === "CHAT") {
      channelId = "chat_messages";
    }

    // Send FCM to all active devices
    let sentCount = 0;
    for (const device of devices) {
      try {
        const fcmMessage: any = {
          token: device.deviceToken,
          notification: {
            title: title,
            body: message,
          },
          data: {
            type: type,
            tripId: tripId,
            notificationId: event.params.notificationId,
            priority: priority,
            click_action: "FLUTTER_NOTIFICATION_CLICK",
          },
          android: {
            priority: priority === "URGENT" || priority === "HIGH" ? "high" : "normal",
            notification: {
              channelId: channelId,
              priority: priority === "URGENT" ? "max" : priority === "HIGH" ? "high" : "default",
              defaultSound: true,
              defaultVibrateTimings: true,
            },
          },
        };

        const response = await messaging.send(fcmMessage);
        console.log(`FCM notification sent to device ${device.deviceId || 'unknown'}: ${response}`);
        sentCount++;
      } catch (deviceError: any) {
        console.error(`FCM send failed for device ${device.deviceId || 'unknown'}:`, deviceError.message);
      }
    }

    console.log(`FCM notification sent to ${sentCount}/${devices.length} devices for user ${toUserId}`);

    // Mark notification as sent
    await event.data?.ref.update({
      fcmSent: sentCount > 0,
      fcmSentAt: new Date(),
      fcmSentCount: sentCount,
    });

  } catch (error: any) {
    console.error("Error sending FCM notification:", error);
    // Don't throw - we don't want to retry failed notifications
  }
});

// Cloud Vision Landmark Detection proxy
export const detectLandmark = onRequest({ cors: true }, async (req: any, res: any) => {
  try {
    const imageBase64 = (req.body?.imageBase64 || "").toString();
    if (!imageBase64) {
      res.status(400).json({ error: "imageBase64 required" });
      return;
    }
    // Lazy import to reduce cold start size
    const vision = await import("@google-cloud/vision");
    const client = new (vision as any).ImageAnnotatorClient();
    const [result] = await client.landmarkDetection({ image: { content: Buffer.from(imageBase64, "base64") } });
    const annotations = (result.landmarkAnnotations || []) as Array<any>;
    if (!annotations.length) {
      res.json({ name: null });
      return;
    }
    const top = annotations[0];
    const name = (top.description || "").toString();
    const loc = (top.locations && top.locations[0] && top.locations[0].latLng) || undefined;
    const lat = loc?.latitude ?? null;
    const lng = loc?.longitude ?? null;
    res.json({ name, lat, lng });
  } catch (err) {
    console.error("detectLandmark error", err);
    res.status(500).json({ error: "vision_error" });
  }
});
