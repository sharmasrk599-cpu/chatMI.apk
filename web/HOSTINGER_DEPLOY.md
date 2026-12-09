# Deploying ChatMI Web (`chatmi.in`) on Hostinger

The ready-to-upload Hostinger package is **`chatmi-hostinger-deploy.zip`** (built from the `/web` directory). It contains all verified static files plus `.htaccess` configured for Hostinger Apache / LiteSpeed.

## Files Included in `chatmi-hostinger-deploy.zip`
- `index.html` — Responsive ChatMI Web App (Mobile & Desktop)
- `styles.css` — Material 3 Light & Dark Themes + Chat Wallpapers
- `app.js` — Real-time Firebase Auth, Cloud Firestore Sync, Routing & 1080p HD Video Room
- `firebase-config.js` — Firebase Web SDK & Android APK Download Link configuration
- `.htaccess` — HTTPS force redirect, `www` -> `chatmi.in`, SPA clean URL routing (`/join/CODE`, `/messages`, `/groups`, `/video`, `/profile`), MIME types, COOP header for Google Sign-In popup, GZIP & cache rules
- `favicon.svg`, `og-banner.svg`, `manifest.webmanifest`, `robots.txt` — Zero-404 brand, PWA, and crawler assets

## Step 1 — Add Your Firebase Web App Credentials
1. Open [Firebase Console](https://console.firebase.google.com/) and select project **`gen-lang-client-0546869058`**.
2. Go to **Project Settings → Your apps → Add app → Web (`</>`)** and register `chatmi.in`.
3. Copy `apiKey` and `appId` into `firebase-config.js` (replacing `REPLACE_WITH_FIREBASE_WEB_API_KEY` and `REPLACE_WITH_FIREBASE_WEB_APP_ID`).
4. In **Firebase Console → Authentication → Settings → Authorized domains**, add:
   - `chatmi.in`
   - `www.chatmi.in`

## Step 2 — Upload to Hostinger (`public_html/`)
1. Log in to **Hostinger hPanel → Websites → `chatmi.in` → File Manager**.
2. Open **`public_html/`** and remove any default Hostinger `default.php` placeholder file.
3. Upload **`chatmi-hostinger-deploy.zip`** and click **Extract** directly into `public_html/` (ensure `index.html` and `.htaccess` sit directly inside `public_html/`, not inside a nested subfolder).
4. If you edited `firebase-config.js` after extracting, save it directly in File Manager.
5. Enable **Free SSL (HTTPS)** in **hPanel → Security → SSL**.

## Step 3 — Verify Live Deployment
- Visit `https://chatmi.in` — Auth screen loads cleanly with Hindi/English toggle and Android APK download button.
- Visit `https://chatmi.in/join/TESTCODE` — Loads the app cleanly without 404 or missing CSS/JS.
- Sign in with Google / Create Account and verify real-time sync with your ChatMI Android app.
