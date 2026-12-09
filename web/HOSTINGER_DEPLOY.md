# ChatMI (`chatmi.in`) — Hostinger Deployment Guide

Your complete, zero-build **Responsive Web Version** of ChatMI is ready in the `/web` folder and connects live to the exact same Firebase project and Cloud Firestore database as your ChatMI Android App.

## Files to Upload to Hostinger (`public_html/`)
- `index.html`
- `styles.css`
- `app.js`
- `firebase-config.js`
- `.htaccess` (enables HTTPS redirect, clean URLs, security headers & GZIP compression)

---

## Step 1: Add Web App in Firebase Console (1 Minute)
1. Open [Firebase Console](https://console.firebase.google.com) and select project **`gen-lang-client-0546869058`**.
2. Go to **Project Settings → Your apps → Add app → Web (`</>`)** and name it **ChatMI Web**.
3. Copy your Web `apiKey` and `appId` into `web/firebase-config.js`.
4. Go to **Authentication → Settings → Authorized domains** and add:
   - `chatmi.in`
   - `www.chatmi.in`

## Step 2: Upload to Hostinger (hPanel)
1. Log in to **Hostinger hPanel** → select domain **`chatmi.in`**.
2. Open **Files → File Manager → `public_html`**.
3. Delete any default `default.php` placeholder file if present.
4. Upload all files from the `/web` folder (`index.html`, `styles.css`, `app.js`, `firebase-config.js`, `.htaccess`) directly inside `public_html/`.
5. Ensure **SSL Certificate** is active under **Security → SSL** in hPanel.

## Step 3: Verify Live on Mobile & Desktop
- Open `https://chatmi.in` on both your phone and desktop browser.
- Sign Up / Sign In — your groups, messages, read receipts, video calls, and profile sync live with your **ChatMI Android App**.
- Optional: Add your `ChatMI.apk` download link in **Profile → Admin Dashboard** (or `androidApkDownloadUrl` in `firebase-config.js`) to display the **Download ChatMI for Android** banner on `chatmi.in`.
