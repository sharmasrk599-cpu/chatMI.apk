/**
 * ChatMI Web Configuration — https://chatmi.in (Hostinger Production)
 * Connects directly to the ChatMI Firebase project (gen-lang-client-0546869058)
 * and Cloud Firestore database shared with the ChatMI Android app.
 */
export const CHATMI_CONFIG = {
  domain: "https://chatmi.in",
  appName: "ChatMI",
  androidApkDownloadUrl: "https://github.com/sharmasrk599-cpu/chatmi.apk/releases/latest/download/ChatMI.apk",
  androidReleasesPageUrl: "https://github.com/sharmasrk599-cpu/chatmi.apk/releases",
  bootstrappedAdminEmails: ["bijnor10@gmail.com"],
  firestoreDatabaseId: "ai-studio-android-chatmi-468c313a-b085-403d-8aac-9a7b571f064c",
  firebase: {
    apiKey: "AIzaSyAdBbLPJGU6hD81DYm_OgySGehTWDdMyds",
    authDomain: "gen-lang-client-0546869058.firebaseapp.com",
    projectId: "gen-lang-client-0546869058",
    storageBucket: "gen-lang-client-0546869058.firebasestorage.app",
    messagingSenderId: "214979677963",
    // Optional: Add your Firebase Web App ID (1:214979677963:web:...) here only if enabling Analytics.
    // Firebase Auth & Cloud Firestore operate with the verified project credentials above without a fake appId.
    appId: ""
  }
};

export function getFirebaseInitOptions() {
  const opts = {};
  for (const [k, v] of Object.entries(CHATMI_CONFIG.firebase)) {
    if (typeof v === "string" && v.trim() !== "") {
      opts[k] = v.trim();
    }
  }
  return opts;
}

export function isFirebaseWebConfigured() {
  const { apiKey, projectId, authDomain } = CHATMI_CONFIG.firebase;
  return Boolean(
    apiKey &&
    projectId &&
    authDomain &&
    !apiKey.startsWith("YOUR_") &&
    !apiKey.startsWith("REPLACE_")
  );
}
