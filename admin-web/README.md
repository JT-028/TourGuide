# TourGuide admin web

Browser dashboard for administrators. It uses the same Firebase project as the Android app.

## Pages

| File | Purpose |
|------|---------|
| `login.html` | Admin sign-in |
| `index.html` / `dashboard.html` | Overview |
| `user-management.html` | List, edit, suspend users |
| `register-users.html` | Create accounts / CSV import |
| `trips-enhanced.html` | Trip list |
| `data-backup.html` | JSON / CSV backup and restore |
| `settings.html` | School and security settings |
| `admin-registration.html` | First-time admin registration |

Widgets under `widgets/` embed Android device status, device management, and notifications into the dashboard.

## Run locally

```bash
cd admin-web
node serve.js
```

Open http://localhost:8080/login.html.

You need an admin account with an `@cca.edu.ph` email.

## Config

```bash
copy js\firebase-config.example.js js\firebase-config.js
```

Then put your Firebase web keys in `js/firebase-config.js`. That file is gitignored — do not commit API keys.

Do not commit `firebase/google-services.json`. The web app uses the Firebase JS SDK config object, not the Android JSON file.
