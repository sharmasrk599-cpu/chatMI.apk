# Deploying ChatMI Web (`chatmi.in`) on Hostinger

The ready-to-upload Hostinger package is **`chatmi-hostinger-deploy.zip`** (built from `/web`).

## What Is Pre-Configured
- `firebase-config.js` is already wired to the verified ChatMI Firebase project (`gen-lang-client-0546869058`) and shared Cloud Firestore database (`ai-studio-android-chatmi-468c313a-b085-403d-8aac-9a7b571f064c`).
- `.htaccess` enforces HTTPS, canonical `chatmi.in`, SPA clean URLs (`/join/CODE`, `/messages`, `/groups`, `/video`, `/profile`), Google Sign-In popup headers, MIME types, and blocks direct access to hidden files.
- Zero developer warning banners or debug text appear on the public website.

## Step 1 — Upload to Hostinger (`public_html/`)
1. Open **Hostinger hPanel → Websites → `chatmi.in` → File Manager → `public_html/`**.
2. Remove any old files or default `default.php` inside `public_html/`.
3. Upload **`chatmi-hostinger-deploy.zip`** and click **Extract** directly into `public_html/` (ensure `index.html`, `styles.css`, `app.js`, `firebase-config.js`, and `.htaccess` sit directly in `public_html/`).
4. Enable **Free SSL (HTTPS)** in **hPanel → Security → SSL** and click **Flush Cache** in Hostinger hPanel if LiteSpeed Cache is enabled.

## Step 2 — Authorize `chatmi.in` in Firebase Console (One-Time)
1. Open [Firebase Console](https://console.firebase.google.com/) → project **`gen-lang-client-0546869058`**.
2. Go to **Authentication → Settings → Authorized domains** and add:
   - `chatmi.in`
   - `www.chatmi.in`
3. *(Optional)* If you later register a Web App under Project Settings for Analytics, paste its `appId` into `firebase-config.js`. Auth and Firestore already work without it.
