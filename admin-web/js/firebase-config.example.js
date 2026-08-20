// Copy this file to firebase-config.js and fill in values from Firebase Console.
// firebase-config.js is gitignored — never commit real API keys.

const firebaseConfig = {
    apiKey: "YOUR_FIREBASE_WEB_API_KEY",
    authDomain: "your-project-id.firebaseapp.com",
    projectId: "your-project-id",
    storageBucket: "your-project-id.firebasestorage.app",
    messagingSenderId: "YOUR_SENDER_ID",
    appId: "YOUR_WEB_APP_ID"
};

firebase.initializeApp(firebaseConfig);

const auth = firebase.auth();
const db = firebase.firestore();
const storage = firebase.storage();

let functions = null;
try {
    if (typeof firebase.functions === 'function') {
        functions = firebase.functions();
    }
} catch (error) {
    console.log('Firebase Functions not available on this page');
}

const usersCollection = db.collection('users');
const tripsCollection = db.collection('trips');
const messagesCollection = db.collection('messages');
const locationsCollection = db.collection('locations');

window.firebaseServices = {
    auth,
    db,
    storage,
    functions,
    usersCollection,
    tripsCollection,
    messagesCollection,
    locationsCollection
};
