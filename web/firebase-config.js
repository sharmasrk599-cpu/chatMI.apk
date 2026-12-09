/**
 * ChatMI Web Configuration for https://chatmi.in (Hostinger Deployment)
 *
 * Setup (takes 1 minute before uploading to Hostinger public_html):
 * 1. Open Firebase Console -> Project "gen-lang-client-0546869058" -> Project Settings -> Your apps -> Add Web App ("ChatMI Web").
 * 2. Copy your Web `apiKey` and `appId` into the fields below.
 * 3. In Firebase Console -> Authentication -> Settings -> Authorized domains, add:
 *      - chatmi.in
 *      - www.chatmi.in
 * 4. Upload all files from this /web folder into Hostinger hPanel -> File Manager -> public_html/
 */
export const CHATMI_CONFIG = {
  domain: "https://chatmi.in",
  appName: "ChatMI",
  androidApkDownloadUrl: "https://github.com/sharmasrk599-cpu/chatmi.apk/releases/latest/download/ChatMI.apk",
  androidReleasesPageUrl: "https://github.com/sharmasrk599-cpu/chatmi.apk/releases",
  bootstrappedAdminEmails: ["bijnor10@gmail.com"],
  firestoreDatabaseId: "ai-studio-android-chatmi-468c313a-b085-403d-8aac-9a7b571f064c",
  firebase: {
    apiKey: "YOUR_FIREBASE_WEB_API_KEY",
    authDomain: "gen-lang-client-0546869058.firebaseapp.com",
    projectId: "gen-lang-client-0546869058",
    storageBucket: "gen-lang-client-0546869058.firebasestorage.app",
    messagingSenderId: "214979677963",
    appId: "YOUR_FIREBASE_WEB_APP_ID"
  }
};

export function isFirebaseWebConfigured() {
  const { apiKey, appId } = CHATMI_CONFIG.firebase;
  return Boolean(
    apiKey &&
    appId &&
    !apiKey.startsWith("YOUR_") &&
    !appId.startsWith("YOUR_")
  );
}
