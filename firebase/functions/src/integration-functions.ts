// Integration Cloud Functions for TourApp
// These functions facilitate communication between the Android app and the Admin Web Interface

import {onDocumentCreated, onDocumentUpdated, onDocumentWritten} from "firebase-functions/v2/firestore";
import {onCall, HttpsError, onRequest} from "firebase-functions/v2/https";
import * as admin from "firebase-admin";

// Initialize Firebase Admin SDK
admin.initializeApp();
const db = admin.firestore();

/**
 * Helper function to check if a user is an admin
 * @param {string} uid - User ID to check
 * @return {Promise<boolean>} True if user is admin
 */
async function isUserAdmin(uid: string): Promise<boolean> {
  // Prefer custom claims from Auth; fall back to Firestore role
  try {
    const userRecord = await admin.auth().getUser(uid);
    const claims = userRecord.customClaims || {};
    if (claims.admin === true || claims.role === "admin" || claims.role === "super_admin") {
      return true;
    }
  } catch (error) {
    console.error("Error fetching user custom claims:", error);
  }
  try {
    const userDoc = await db.collection("users").doc(uid).get();
    if (!userDoc.exists) {
      return false;
    }
    const role = (userDoc.data()?.role || "").toString().toLowerCase();
    return role === "admin" || role === "super_admin";
  } catch (error) {
    console.error("Error checking admin role in Firestore:", error);
    return false;
  }
}

function hasAdminPrivilegesFromToken(decodedToken: admin.auth.DecodedIdToken): boolean {
  const role = (decodedToken as any).role as string | undefined;
  const adminClaim = (decodedToken as any).admin as boolean | undefined;
  return adminClaim === true || role === "admin" || role === "super_admin";
}


// User Management Functions

/**
 * Create a new user (callable only from admin web)
 * @param {any} data - User data
 * @param {any} context - Function context
 * @return {Promise<any>} Success response
 */
// HTTP function with proper CORS handling
export const createUserHttp = onRequest({
  cors: true
}, async (req: any, res: any) => {
  // Set CORS headers - handle null origin for local file access
  const origin = req.headers.origin || req.headers.referer || '*';
  res.set('Access-Control-Allow-Origin', origin);
  res.set('Access-Control-Allow-Methods', 'GET, POST, OPTIONS');
  res.set('Access-Control-Allow-Headers', 'Content-Type, Authorization');
  res.set('Access-Control-Allow-Credentials', 'true');

  // Handle preflight requests
  if (req.method === 'OPTIONS') {
    res.status(204).send('');
    return;
  }

  if (req.method !== 'POST') {
    res.status(405).send('Method Not Allowed');
    return;
  }

  try {
    const data = req.body;
    const authHeader = req.headers.authorization;
    
    if (!authHeader || !authHeader.startsWith('Bearer ')) {
      res.status(401).json({ error: 'Authentication required' });
      return;
    }

    const token = authHeader.split('Bearer ')[1];
    const decodedToken = await admin.auth().verifyIdToken(token);
    const uid = decodedToken.uid;

    // Enforce admin privileges using custom claims, with Firestore fallback
    if (!hasAdminPrivilegesFromToken(decodedToken) && !(await isUserAdmin(uid))) {
      res.status(403).json({ error: 'Admin privileges required' });
      return;
    }

    console.log("Creating user with data:", { email: data.email, role: data.role, firstName: data.firstName, lastName: data.lastName, phoneNumber: data.phoneNumber });
    
    // Create the user in Firebase Auth
    const userRecord = await admin.auth().createUser({
      email: data.email,
      password: data.password,
      displayName: `${data.firstName} ${data.lastName}`,
    });

    console.log("User created in Auth:", userRecord.uid);

    // Prepare user document data
    const userData: any = {
      uid: userRecord.uid,
      email: data.email,
      firstName: data.firstName,
      lastName: data.lastName,
      role: data.role.toLowerCase(),
      createdAt: admin.firestore.FieldValue.serverTimestamp(),
      createdBy: uid,
      lastLogin: admin.firestore.FieldValue.serverTimestamp(),
    };

    // Add phone number only if provided
    if (data.phoneNumber && data.phoneNumber.trim()) {
      userData.phoneNumber = data.phoneNumber.trim();
    }

    // Add role-specific fields
    if (data.role.toLowerCase() === 'student') {
      if (data.studentId) userData.studentId = data.studentId;
      if (data.course) userData.course = data.course;
      if (data.section) userData.section = data.section;
      if (data.yearLevel) userData.yearLevel = data.yearLevel;
    } else if (data.role.toLowerCase() === 'teacher') {
      if (data.department) userData.department = data.department;
      if (data.specialization) userData.specialization = data.specialization;
    }

    // Create user document in Firestore
    console.log("Creating Firestore document with data:", userData);
    await db.collection("users").doc(userRecord.uid).set(userData);
    console.log("User document created successfully");

    res.status(200).json({ success: true, uid: userRecord.uid });
  } catch (error: any) {
    console.error("Error creating user:", error);
    res.status(500).json({ error: error.message });
  }
});

// Callable function version with admin enforcement
export const createUser = onCall({
  cors: ['http://localhost:8000', 'http://127.0.0.1:8000', 'null']
}, async (request: any) => {
  const data = request.data;
  const context = request;
  // Verify authentication
  if (!context.auth) {
    throw new HttpsError(
      "unauthenticated",
      "Authentication required",
    );
  }

  // Enforce admin privileges via custom claims, fallback to Firestore role
  const claims = context.auth.token || {};
  const isAdminClaim = claims.admin === true || claims.role === 'admin' || claims.role === 'super_admin';
  if (!isAdminClaim) {
    const allowed = await isUserAdmin(context.auth.uid);
    if (!allowed) {
      throw new HttpsError(
        "permission-denied",
        "Admin privileges required",
      );
    }
  }

  const { 
    email, 
    password, 
    role, 
    firstName, 
    lastName, 
    phoneNumber,
    // Student fields
    studentId,
    course,
    section,
    yearLevel,
    // Teacher fields
    department,
    specialization
  } = data;

  try {
    console.log("Creating user with data:", { email, role, firstName, lastName, phoneNumber });
    
    // Create the user in Firebase Auth
    const userRecord = await admin.auth().createUser({
      email,
      password,
      displayName: `${firstName} ${lastName}`,
    });

    console.log("User created in Auth:", userRecord.uid);

    // Prepare user document data
    const userData: any = {
      uid: userRecord.uid,
      email,
      firstName,
      lastName,
      role: role.toLowerCase(), // Standardize to lowercase
      createdAt: admin.firestore.FieldValue.serverTimestamp(),
      createdBy: context.auth.uid,
      lastLogin: admin.firestore.FieldValue.serverTimestamp(),
    };

    // Add phone number only if provided
    if (phoneNumber && phoneNumber.trim()) {
      userData.phoneNumber = phoneNumber.trim();
    }

    // Add role-specific fields
    if (role.toLowerCase() === 'student') {
      if (studentId) userData.studentId = studentId;
      if (course) userData.course = course;
      if (section) userData.section = section;
      if (yearLevel) userData.yearLevel = yearLevel;
    } else if (role.toLowerCase() === 'teacher') {
      if (department) userData.department = department;
      if (specialization) userData.specialization = specialization;
    }
    // Admin users don't need additional fields

    // Create user document in Firestore
    console.log("Creating Firestore document with data:", userData);
    await db.collection("users").doc(userRecord.uid).set(userData);
    console.log("User document created successfully");

    // Return success
    return { success: true, uid: userRecord.uid };
  } catch (error: any) {
    console.error("Error creating user:", error);
    throw new HttpsError("internal", error.message);
  }
});

/**
 * Update user role (callable only from admin web)
 * @param {any} data - Update data
 * @param {any} context - Function context
 * @return {Promise<any>} Success response
 */
export const updateUserRole = onCall({
  cors: ['http://localhost:8000', 'http://127.0.0.1:8000', 'null']
}, async (request: any) => {
  const data = request.data;
  const context = request;
  // Verify admin privileges
  if (!context.auth) {
    throw new HttpsError(
      "unauthenticated",
      "Authentication required",
    );
  }

  if (!(await isUserAdmin(context.auth.uid))) {
    throw new HttpsError(
      "permission-denied",
      "Admin privileges required",
    );
  }

  const { userId, newRole } = data;

  try {
    // Update user document in Firestore
    await db.collection("users").doc(userId).update({
      role: newRole.toLowerCase(), // Standardize to lowercase
      updatedAt: admin.firestore.FieldValue.serverTimestamp(),
      updatedBy: context.auth.uid,
    });

    // Create notification for the user
    await db.collection("notifications").add({
      title: "Role Updated",
      message: `Your role has been updated to ${newRole}`,
      type: "USER_UPDATE",
      recipientId: userId,
      senderId: context.auth.uid,
      timestamp: admin.firestore.FieldValue.serverTimestamp(),
      isRead: false,
    });

    // Return success
    return { success: true };
  } catch (error: any) {
    console.error("Error updating user role:", error);
    throw new HttpsError("internal", error.message);
  }
});

/**
 * Delete user (callable only from admin web)
 * @param {any} data - Delete data
 * @param {any} context - Function context
 * @return {Promise<any>} Success response
 */
// HTTP version of deleteUser with proper CORS handling
export const deleteUserHttp = onRequest({
  cors: true
}, async (req: any, res: any) => {
  // Set CORS headers - handle null origin for local file access
  const origin = req.headers.origin || req.headers.referer || '*';
  res.set('Access-Control-Allow-Origin', origin);
  res.set('Access-Control-Allow-Methods', 'GET, POST, OPTIONS');
  res.set('Access-Control-Allow-Headers', 'Content-Type, Authorization');
  res.set('Access-Control-Allow-Credentials', 'true');

  // Handle preflight requests
  if (req.method === 'OPTIONS') {
    res.status(204).send('');
    return;
  }

  if (req.method !== 'POST') {
    res.status(405).send('Method Not Allowed');
    return;
  }

  try {
    const data = req.body;
    const authHeader = req.headers.authorization;
    
    if (!authHeader || !authHeader.startsWith('Bearer ')) {
      res.status(401).json({ error: 'Authentication required' });
      return;
    }

    const token = authHeader.split('Bearer ')[1];
    const decodedToken = await admin.auth().verifyIdToken(token);
    const uid = decodedToken.uid;

    // Check admin privileges
    if (!(await isUserAdmin(uid))) {
      res.status(403).json({ error: 'Admin privileges required' });
      return;
    }

    const { userId } = data;
    if (!userId) {
      res.status(400).json({ error: 'User ID is required' });
      return;
    }

    console.log(`Deleting user: ${userId}`);

    // Delete user from Firestore first
    await db.collection("users").doc(userId).delete();
    console.log(`Deleted user document: ${userId}`);

    // Delete user from Firebase Auth
    await admin.auth().deleteUser(userId);
    console.log(`Deleted user from Auth: ${userId}`);

    res.status(200).json({ success: true, message: 'User deleted successfully' });
  } catch (error: any) {
    console.error("Error deleting user:", error);
    res.status(500).json({ error: error.message });
  }
});

// Keep the original callable function as backup
export const deleteUser = onCall({
  cors: ['http://localhost:8000', 'http://127.0.0.1:8000', 'null']
}, async (request: any) => {
  const data = request.data;
  const context = request;
  // Verify admin privileges
  if (!context.auth) {
    throw new HttpsError(
      "unauthenticated",
      "Authentication required",
    );
  }

  if (!(await isUserAdmin(context.auth.uid))) {
    throw new HttpsError(
      "permission-denied",
      "Admin privileges required",
    );
  }

  const { userId } = data;

  if (!userId) {
    throw new HttpsError(
      "invalid-argument",
      "User ID is required",
    );
  }

  try {
    // Get user data before deletion for logging
    const userDoc = await db.collection("users").doc(userId).get();
    if (!userDoc.exists) {
      throw new HttpsError(
        "not-found",
        "User not found",
      );
    }

    const userData = userDoc.data();
    
    // Delete user from Firebase Authentication
    await admin.auth().deleteUser(userId);
    console.log(`Deleted user from Firebase Auth: ${userId}`);

    // Delete user document from Firestore
    await db.collection("users").doc(userId).delete();
    console.log(`Deleted user document from Firestore: ${userId}`);

    // Log the deletion event
    await db.collection("system_events").add({
      eventType: "USER_DELETED",
      targetUserId: userId,
      timestamp: admin.firestore.FieldValue.serverTimestamp(),
      description: `User deleted by admin: ${userData?.firstName} ${userData?.lastName} (${userData?.email})`,
      details: {
        deletedBy: context.auth.uid,
        userEmail: userData?.email,
        userRole: userData?.role,
        userFirstName: userData?.firstName,
        userLastName: userData?.lastName,
      },
    });

    // Return success
    return { success: true, message: "User deleted successfully from both Authentication and Firestore" };
  } catch (error: any) {
    console.error("Error deleting user:", error);
    throw new HttpsError("internal", error.message);
  }
});

// Approve teacher request and migrate to users collection
export const approveTeacher = onCall({
  cors: ['http://localhost:8000', 'http://127.0.0.1:8000', 'null']
}, async (request: any) => {
  const context = request;
  const data = request.data || {};

  if (!context.auth) {
    throw new HttpsError(
      "unauthenticated",
      "Authentication required",
    );
  }

  if (!(await isUserAdmin(context.auth.uid))) {
    throw new HttpsError(
      "permission-denied",
      "Admin privileges required",
    );
  }

  const email = data.email as string;
  if (!email) {
    throw new HttpsError(
      "invalid-argument",
      "Email is required",
    );
  }

  try {
    const pendingRef = db.collection("pending_teachers").doc(email);
    const pendingSnap = await pendingRef.get();
    if (!pendingSnap.exists) {
      throw new HttpsError(
        "not-found",
        "Pending teacher not found",
      );
    }

    const teacherData = pendingSnap.data() || {};
    const status = (teacherData["status"] as string) || "pending_approval";
    if (status === "rejected") {
      throw new HttpsError(
        "failed-precondition",
        "Teacher request already rejected",
      );
    }

    // Ensure we have an Auth user; create one if missing
    let targetUid = teacherData["uid"] as (string | undefined);
    let authUser: admin.auth.UserRecord | null = null;
    try {
      if (targetUid) {
        authUser = await admin.auth().getUser(targetUid);
      } else {
        authUser = await admin.auth().getUserByEmail(email);
        targetUid = authUser.uid;
      }
    } catch (err) {
      authUser = null;
    }

    if (!authUser) {
      // Create Auth user if missing; set a random temp password
      const tempPassword = Math.random().toString(36).slice(-12) + Math.random().toString(36).slice(-4);
      const created = await admin.auth().createUser({
        email,
        displayName: `${(teacherData["firstName"] as string) || ""} ${(teacherData["lastName"] as string) || ""}`.trim(),
        emailVerified: true,
        password: tempPassword,
      });
      targetUid = created.uid;
      authUser = created;
      // Log creation for traceability; admin should instruct teacher to reset password
      await db.collection("system_events").add({
        eventType: "TEACHER_AUTH_USER_CREATED",
        initiatedBy: context.auth.uid,
        targetUserId: targetUid,
        targetEmail: email,
        timestamp: admin.firestore.FieldValue.serverTimestamp(),
        description: "Auth user created during approval; teacher should reset password.",
      });
    } else if (!authUser.emailVerified) {
      // Since admin is approving, mark email as verified to allow login
      await admin.auth().updateUser(authUser.uid, { emailVerified: true });
    }

    const userId = targetUid as string;

    // Prepare user document
    const firstName = (teacherData["firstName"] as string) || "";
    const lastName = (teacherData["lastName"] as string) || "";
    const phoneNumber = (teacherData["phoneNumber"] as string) || "";
    const department = (teacherData["department"] as string) || "";
    const specialization = (teacherData["specialization"] as string) || "";

    await db.collection("users").doc(userId).set({
      uid: userId,
      email,
      firstName,
      lastName,
      phoneNumber,
      role: "teacher",
      department,
      specialization,
      createdAt: admin.firestore.FieldValue.serverTimestamp(),
      lastLogin: admin.firestore.FieldValue.serverTimestamp(),
      isEmailVerified: true,
    }, { merge: true });

    await pendingRef.delete();

    await db.collection("system_events").add({
      eventType: "TEACHER_REQUEST_APPROVED_AND_MIGRATED",
      initiatedBy: context.auth.uid,
      targetUserId: userId,
      targetEmail: email,
      timestamp: admin.firestore.FieldValue.serverTimestamp(),
      description: `Teacher approved and migrated: ${firstName} ${lastName} (${email})`,
      details: {
        department,
        specialization,
      },
    });

    return { success: true, userId };
  } catch (error: any) {
    console.error("Error approving teacher:", error);
    if (error instanceof HttpsError) {
      throw error;
    }
    throw new HttpsError("internal", error.message || "Unknown error");
  }
});

// Backfill missing Auth accounts and align Firestore users/{uid}
export const backfillAuthForUser = onCall({
  cors: ['http://localhost:8000', 'http://127.0.0.1:8000', 'null']
}, async (request: any) => {
  const context = request;
  const data = request.data || {};

  if (!context.auth) {
    throw new HttpsError('unauthenticated', 'Authentication required');
  }
  if (!(await isUserAdmin(context.auth.uid))) {
    throw new HttpsError('permission-denied', 'Admin privileges required');
  }

  const emailInput = (data.email as string || '').trim().toLowerCase();
  if (!emailInput) {
    throw new HttpsError('invalid-argument', 'Email is required');
  }

  try {
    // Locate existing Firestore user document by email
    const snap = await db.collection('users').where('email', '==', emailInput).limit(1).get();
    if (snap.empty) {
      throw new HttpsError('not-found', 'User Firestore document not found for provided email');
    }
    const oldDoc = snap.docs[0];
    const userData = oldDoc.data() || {};

    // Try to find an Auth user by email
    let authUser: admin.auth.UserRecord | null = null;
    try {
      authUser = await admin.auth().getUserByEmail(emailInput);
    } catch (e) {
      authUser = null;
    }

    let createdAuthUser = false;
    if (!authUser) {
      // Create the Auth user with a temporary password and verified email
      const tempPassword = Math.random().toString(36).slice(-12) + Math.random().toString(36).slice(-4);
      const displayName = `${(userData['firstName'] as string) || ''} ${(userData['lastName'] as string) || ''}`.trim();
      const created = await admin.auth().createUser({
        email: emailInput,
        displayName,
        emailVerified: true,
        password: tempPassword,
      });
      authUser = created;
      createdAuthUser = true;

      await db.collection('system_events').add({
        eventType: 'TEACHER_AUTH_USER_CREATED',
        initiatedBy: context.auth.uid,
        targetUserId: created.uid,
        targetEmail: emailInput,
        timestamp: admin.firestore.FieldValue.serverTimestamp(),
        description: 'Auth user created during backfill; user should reset password.',
      });
    } else if (!authUser.emailVerified) {
      await admin.auth().updateUser(authUser.uid, { emailVerified: true });
    }

    const targetUid = authUser!.uid;

    // Align Firestore document to users/{targetUid}
    const newRef = db.collection('users').doc(targetUid);
    const oldRef = oldDoc.ref;

    await newRef.set({
      ...userData,
      uid: targetUid,
      email: emailInput,
      isEmailVerified: true,
      lastLogin: admin.firestore.FieldValue.serverTimestamp(),
    }, { merge: true });

    if (oldRef.id !== targetUid) {
      await oldRef.delete();
    }

    await db.collection('system_events').add({
      eventType: 'AUTH_BACKFILL_FOR_USER',
      initiatedBy: context.auth.uid,
      targetUserId: targetUid,
      targetEmail: emailInput,
      previousDocId: oldRef.id,
      createdAuthUser,
      timestamp: admin.firestore.FieldValue.serverTimestamp(),
      description: 'Auth backfilled; Firestore user doc aligned to uid.',
    });

    return { success: true, userId: targetUid, createdAuthUser };
  } catch (error: any) {
    console.error('Backfill error:', error);
    if (error instanceof HttpsError) {
      throw error;
    }
    throw new HttpsError('internal', error.message || 'Unknown error');
  }
});

// Backup Functions

/**
 * Create a full backup of the database
 * @param {any} data - Backup data
 * @param {any} context - Function context
 * @return {Promise<any>} Success response
 */
export const createFullBackup = onCall({
  cors: ['http://localhost:8000', 'http://127.0.0.1:8000', 'null']
}, async (request: any) => {
  const context = request;
  // Verify admin privileges
  if (!context.auth) {
    throw new HttpsError(
      "unauthenticated",
      "Authentication required",
    );
  }

  if (!(await isUserAdmin(context.auth.uid))) {
    throw new HttpsError(
      "permission-denied",
      "Admin privileges required",
    );
  }

  try {
    // Collections to backup
    const collections = ["users", "trips", "locations", "announcements", "messages", "groups", "comments"];
    const backupData: any = {
      metadata: {
        timestamp: admin.firestore.FieldValue.serverTimestamp(),
        createdBy: context.auth.uid,
        version: "1.0",
      },
    };

    // Create backup record first to get an ID
    const backupRef = await db.collection("backups").add({
      timestamp: admin.firestore.FieldValue.serverTimestamp(),
      createdBy: context.auth.uid,
      type: "full",
      status: "in_progress",
      collections: collections,
    });

    // Process each collection
    for (const collection of collections) {
      const snapshot = await db.collection(collection).get();
      backupData[collection] = [];

      snapshot.forEach((doc) => {
        backupData[collection].push({
          id: doc.id,
          ...doc.data(),
        });
      });

      // Update progress in the backup record
      await backupRef.update({
        [`progress.${collection}`]: "completed",
      });
    }

    // Convert data to JSON
    const backupJson = JSON.stringify(backupData);

    // Store in Firebase Storage
    const fileName = `backups/${backupRef.id}.json`;
    const file = admin.storage().bucket().file(fileName);
    await file.save(backupJson, {
      contentType: "application/json",
      metadata: {
        contentType: "application/json",
        metadata: {
          backupId: backupRef.id,
          createdBy: context.auth.uid,
          timestamp: new Date().toISOString(),
        },
      },
    });

    // Update backup record with completion status and URL
    await backupRef.update({
      status: "completed",
      fileUrl: `gs://${file.bucket.name}/${fileName}`,
      size: backupJson.length,
      completedAt: admin.firestore.FieldValue.serverTimestamp(),
    });

    return {
      success: true,
      backupId: backupRef.id,
      fileUrl: `gs://${file.bucket.name}/${fileName}`,
    };
  } catch (error: any) {
    console.error("Backup error:", error);
    throw new HttpsError("internal", error.message);
  }
});

/**
 * Restore from a backup
 * @param {any} data - Restore data
 * @param {any} context - Function context
 * @return {Promise<any>} Success response
 */
export const restoreFromBackup = onCall({
  cors: ['http://localhost:8000', 'http://127.0.0.1:8000', 'null']
}, async (request: any) => {
  const data = request.data;
  const context = request;
  // Verify admin privileges
  if (!context.auth) {
    throw new HttpsError(
      "unauthenticated",
      "Authentication required",
    );
  }

  if (!(await isUserAdmin(context.auth.uid))) {
    throw new HttpsError(
      "permission-denied",
      "Admin privileges required",
    );
  }

  const { backupId } = data;

  try {
    // Get backup record
    const backupDoc = await db.collection("backups").doc(backupId).get();
    if (!backupDoc.exists) {
      throw new Error("Backup not found");
    }

    const backupData = backupDoc.data();
    const fileName = `backups/${backupId}.json`;

    // Get file from storage
    const [fileContents] = await admin.storage().bucket().file(fileName).download();
    const backupJson = JSON.parse(fileContents.toString());

    // Create restore record
    const restoreRef = await db.collection("restores").add({
      timestamp: admin.firestore.FieldValue.serverTimestamp(),
      backupId: backupId,
      restoredBy: context.auth.uid,
      status: "in_progress",
    });

    // Process each collection
    const collections = backupData?.collections || Object.keys(backupJson).filter((key) => key !== "metadata");

    for (const collection of collections) {
      // Skip metadata
      if (collection === "metadata") continue;

      const collectionData = backupJson[collection];
      if (!Array.isArray(collectionData)) continue;

      // Use batched writes for better performance
      const batches = [];
      let currentBatch = db.batch();
      let operationCount = 0;

      for (const item of collectionData) {
        const { id, ...data } = item;
        const docRef = db.collection(collection).doc(id);

        currentBatch.set(docRef, data);
        operationCount++;

        // Firestore batches are limited to 500 operations
        if (operationCount >= 450) {
          batches.push(currentBatch);
          currentBatch = db.batch();
          operationCount = 0;
        }
      }

      // Add the last batch if it has operations
      if (operationCount > 0) {
        batches.push(currentBatch);
      }

      // Commit all batches
      for (const batch of batches) {
        await batch.commit();
      }

      // Update progress
      await restoreRef.update({
        [`progress.${collection}`]: "completed",
        [`stats.${collection}`]: collectionData.length,
      });
    }

    // Update restore record with completion status
    await restoreRef.update({
      status: "completed",
      completedAt: admin.firestore.FieldValue.serverTimestamp(),
    });

    // Update the backup record with restore information
    await db.collection("backups").doc(backupId).update({
      lastRestored: admin.firestore.FieldValue.serverTimestamp(),
      lastRestoredBy: context.auth.uid,
      restoreId: restoreRef.id,
    });

    return {
      success: true,
      restoreId: restoreRef.id,
    };
  } catch (error: any) {
    console.error("Restore error:", error);
    throw new HttpsError("internal", error.message);
  }
});

// Trip Management Functions

/**
 * Triggers when a new trip is created to notify all admin users
 */
export const onNewTripCreated = onDocumentCreated("trips/{tripId}", async (event) => {
    const tripData = event.data?.data();
    const tripId = event.params.tripId;

    if (!tripData || !event.data?.ref) {
      console.log("No trip data or ref found");
      return;
    }

    try {
      // Get all admin users
      const adminsSnapshot = await db.collection("users")
        .where("role", "in", ["admin", "ADMIN"])
        .get();

      // Create notifications for all admins
      const batch = db.batch();

      adminsSnapshot.forEach((adminDoc) => {
        const notificationRef = db.collection("notifications").doc();
        batch.set(notificationRef, {
          title: "New Trip Created",
          message: `A new trip "${tripData.title}" to ${tripData.destination} has been created`,
          type: "TRIP_UPDATE",
          recipientId: adminDoc.id,
          tripId: tripId,
          senderId: tripData.teacherId || "system",
          timestamp: admin.firestore.FieldValue.serverTimestamp(),
          isRead: false,
        });
      });

      // Update the trip with notification status
      batch.update(event.data.ref, {
        adminNotified: true,
      });

      await batch.commit();
      return { success: true };
    } catch (error: any) {
      console.error("Error creating trip notifications:", error);
      return { success: false, error: error.message };
    }
  });

/**
 * Sync trip status changes
 */
export const syncTripStatus = onDocumentUpdated("trips/{tripId}", async (event) => {
    const tripId = event.params.tripId;
    const before = event.data?.before.data();
    const after = event.data?.after.data();

    if (!before || !after) {
      console.log("No before or after data found");
      return;
    }

    // Check if status has changed
    if (before.status === after.status) {
      return null; // No status change
    }

    try {
      // Create notifications for trip members
      const batch = db.batch();
      
      // Notify teacher
      if (after.teacherId) {
        const teacherNotificationRef = db.collection("notifications").doc();
        batch.set(teacherNotificationRef, {
          title: "Trip Status Changed",
          message: `Trip "${after.title}" status changed from ${before.status} to ${after.status}`,
          type: "TRIP_UPDATE",
          recipientId: after.teacherId,
          tripId: tripId,
          senderId: "system",
          timestamp: admin.firestore.FieldValue.serverTimestamp(),
          isRead: false,
        });
      }

      // Notify accepted students
      if (after.acceptedStudents && Array.isArray(after.acceptedStudents)) {
        for (const studentId of after.acceptedStudents) {
          const studentNotificationRef = db.collection("notifications").doc();
          batch.set(studentNotificationRef, {
            title: "Trip Status Changed",
            message: `Trip "${after.title}" status changed from ${before.status} to ${after.status}`,
            type: "TRIP_UPDATE",
            recipientId: studentId,
            tripId: tripId,
            senderId: "system",
            timestamp: admin.firestore.FieldValue.serverTimestamp(),
            isRead: false,
          });
        }
      }

      // Log the status change
      const logRef = db.collection("trip_logs").doc();
      batch.set(logRef, {
        tripId: tripId,
        previousStatus: before.status,
        newStatus: after.status,
        changedBy: after.updatedBy || "system",
        timestamp: admin.firestore.FieldValue.serverTimestamp(),
      });

      await batch.commit();
      return { success: true };
    } catch (error: any) {
      console.error("Error processing trip status change:", error);
      return { success: false, error: error.message };
    }
  });

// User Authentication Functions

/**
 * Process email verification status changes
 */
export const processEmailVerification = onDocumentUpdated("pending_users/{userId}", async (event) => {
  const pendingDocId = event.params.userId; // Pending doc ID (email in Android app)
  const before = event.data?.before.data();
  const after = event.data?.after.data();

  if (!before || !after) {
    console.log("processEmailVerification: No before or after data found");
    return null;
  }

  // Proceed only when verification flips to true
  if (!before.isEmailVerified && after.isEmailVerified) {
    try {
      // Ensure we have the Firebase Auth UID stored in the pending doc
      const uid = (after.uid || "").toString();
      if (!uid) {
        console.error(
          `processEmailVerification: Missing uid in pending_users/${pendingDocId}, cannot migrate to users by UID.`
        );
        return { success: false, error: "Missing uid in pending user document" };
      }

      // Prepare data for users collection
      const userData = {
        ...after,
        verifiedAt: admin.firestore.FieldValue.serverTimestamp(),
        isEmailVerified: true,
      };

      // Create/update users/{uid} to keep consistency with Android app expectations
      await db.collection("users").doc(uid).set(userData);

      // Notify admins about new verified user
      const adminsSnapshot = await db.collection("users")
        .where("role", "in", ["admin", "ADMIN"])
        .get();

      const batch = db.batch();
      adminsSnapshot.forEach((adminDoc) => {
        const notificationRef = db.collection("notifications").doc();
        batch.set(notificationRef, {
          title: "New User Verified",
          message: `User ${after.firstName} ${after.lastName} (${after.email}) has verified their email`,
          type: "USER_UPDATE",
          recipientId: adminDoc.id,
          userId: uid,
          senderId: "system",
          timestamp: admin.firestore.FieldValue.serverTimestamp(),
          isRead: false,
        });
      });

      await batch.commit();

      // Delete the pending user document to prevent duplicate migrations
      await db.collection("pending_users").doc(pendingDocId).delete();

      console.log(
        `processEmailVerification: Migrated pending_users/${pendingDocId} to users/${uid} and deleted pending doc.`
      );
      return { success: true };
    } catch (error: any) {
      console.error("processEmailVerification: Error processing email verification:", error);
      return { success: false, error: error.message };
    }
  }

  return null; // No change to email verification status
});

/**
 * Role standardization and synchronization
 */
export const standardizeUserRole = onDocumentWritten("users/{userId}", async (event) => {
    // Skip if document was deleted
    if (!event.data?.after.exists) {
      return null;
    }
    
    const userData = event.data?.after.data();
    
    if (!userData) {
      console.log("No user data found");
      return;
    }
    
    // Check if role needs standardization
    let role = userData.role;
    let needsUpdate = false;
    
    // Convert role to lowercase for standardization
    if (typeof role === "string" && role !== role.toLowerCase()) {
      role = role.toLowerCase();
      needsUpdate = true;
    }
    
    // Map Android enum values to web string values
    if (role === "STUDENT") role = "student";
    if (role === "FACULTY") role = "teacher";
    if (role === "ADMIN") role = "admin";
    
    if (needsUpdate) {
      try {
        await event.data?.after.ref.update({
          role: role,
          _lastRoleStandardized: admin.firestore.FieldValue.serverTimestamp(),
        });
      } catch (error: any) {
        console.error("Error standardizing user role:", error);
      }
    }
    
    return null;
  });