# TourApp Algorithm & Architecture Report

## Concept Diagram (Mermaid)
```mermaid
flowchart TD
  subgraph Clients
    A[Android App]
    C[Admin Web]
  end

  subgraph Firebase
    B[Firebase Auth]
    D[Firestore]
    E[Cloud Functions]
    F[Storage]
    G[FCM]
  end

  A <--> B
  C <--> B
  A -->|read/write| D
  C -->|listen/write| D
  E <--> D
  E -->|admin ops & orchestration| D
  E -->|backup artifacts| F
  E -->|mentions & trip updates| G
  G --> H[Mobile/Web Clients]
  D -->|real-time updates| A
  D -->|real-time updates| C
```

## Abstract
This report summarizes the algorithms and architecture of TourApp spanning Android, Admin Web, and Firebase. It details real-time chat, offline-resilient location tracking, automated trip notifications, user governance, and backup/restore.

## System Overview
- Android: Compose UI, Group Chat, Location foreground service, Trip views.
- Admin Web: Real-time tables/maps, user CRUD/approval, backup/import/export.
- Firebase: Auth for identity/claims; Firestore as shared state; Cloud Functions for admin-only operations and triggers; Storage for media/backups; FCM for notifications.

## Core Algorithms
- Location Tracking: Foreground service samples every ~10s; buffered in Room; batch flush to `trips/{tripId}/participants/{uid}` (real-time) and `locations` (historical), then mark synced.
- Group Chat: `group_chats/{tripId}/messages` with `mentions`, `reactions`, `readBy`, and soft-deletes (`isDeleted=true`). Mentions resolved via name-matching; notifications created for mentioned users.
- Trip Automation: On create, notify all admins; on status change, notify teacher and accepted students; append `trip_logs`.
- User Governance: Admin-only create/update/delete; teacher approval migrates from `pending_teachers`; backfill aligns `users/{uid}` to Auth; role standardization trigger.
- Backup/Restore: Full snapshot of key collections; store artifact and record in `backups`; restore merges entries with error capture.

## Data & Security
- Collections: `users`, `trips`, `group_chats/*/messages`, `locations`, `notifications`, `backups`, `system_events`, `trip_logs`, `pending_users`, `pending_teachers`.
- Rules: Sender-only edits and soft-deletes; members/admin update reactions and read receipts; message hard deletes disallowed.

## Consistency & Complexity
- Real-time listeners on Firestore; offline buffering for locations.
- Complexity: mention resolution ~O(M+N); notification fan-out ~O(R); backups ~O(Σ|Ci|).

## Code Citations
- Chat: `app/src/main/java/.../GroupChatRepository.kt`, `Message.kt`, `GroupChatScreen.kt`, `InboxViewModel.kt`, `firestore.rules`.
- Location: `LocationTrackingService.kt`, `FirebaseLocationRepository.kt`, `LocationDatabase.kt`, `LocationViewModel.kt`.
- Admin Web: `TOURAPP - ADMIN WEB/js/real-time-sync.js`, `user-management-advanced.js`, `data-backup-enhanced.js`.
- Cloud Functions: `functions/src/integration-functions.ts` (user CRUD, teacher approval, backfill, backup/restore, trip notifications, role standardization).