# TourGuide Firebase backend

Cloud Functions, Firestore rules, indexes, and Storage rules for TourGuide.

Default project ID: `tourapp-69eaf` (see `.firebaserc`).

## Deploy

```bash
cd firebase
npm --prefix functions install
firebase login
firebase deploy
```

Useful subsets:

```bash
firebase deploy --only functions
firebase deploy --only firestore:rules,firestore:indexes
firebase deploy --only storage
```

## Layout

```
firebase/
├── functions/src/          TypeScript Cloud Functions
├── firestore.rules
├── firestore.indexes.json
├── storage.rules
├── firebase.json
└── .firebaserc
```

Node 22 is required (`functions/package.json` `engines.node`).
