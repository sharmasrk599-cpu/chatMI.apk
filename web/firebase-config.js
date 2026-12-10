/**
 * ChatMI Web — Firebase Configuration (https://chatmi.in)
 *
 * Connected to the verified ChatMI Firebase Project:
 *   Project ID:          gen-lang-client-0546869058
 *   Auth Domain:         gen-lang-client-0546869058.firebaseapp.com
 *   Messaging Sender ID: 214979677963
 *   Firestore Database:  ai-studio-android-chatmi-468c313a-b085-403d-8aac-9a7b571f064c
 *
 * Optional runtime override:
 *   Define window.__CHATMI_FIREBASE_CONFIG__ = { ... } before app.js loads.
 *   Only valid Firebase Web API keys (AIza...) and Web App IDs (1:...:web:...) are accepted;
 *   invalid or placeholder values automatically fall back to the verified ChatMI project config.
 *
 * IMPORTANT: Do NOT change `firestoreDatabaseId` — it keeps all existing Login, Registration,
 * Groups, and User Data synced with the ChatMI Android App.
 */

const PLACEHOLDER_PATTERN = /^(YOUR_|REPLACE_|<|PASTE_)/i;
const FIREBASE_API_KEY_PATTERN = /^AIza[0-9A-Za-z_-]{30,}$/;
const FIREBASE_APP_ID_PATTERN = /^\d+:\d+:web:[a-f0-9]+$/i;

const VERIFIED_CHATMI_FIREBASE_CONFIG = Object.freeze({
  apiKey: "AIzaSyAdBbLPJGU6hD81DYm_OgySGehTWDdMyds",
  authDomain: "gen-lang-client-0546869058.firebaseapp.com",
  projectId: "gen-lang-client-0546869058",
  storageBucket: "gen-lang-client-0546869058.firebasestorage.app",
  messagingSenderId: "214979677963",
  appId: "",
  measurementId: ""
});

// Active ChatMI Web App configuration (Firebase Project: gen-lang-client-0546869058)
const FIREBASE_WEB_CONFIG = {
  ...VERIFIED_CHATMI_FIREBASE_CONFIG
};

function cleanValue(value) {
  if (typeof value !== "string") return "";
  const trimmed = value.trim();
  if (!trimmed || PLACEHOLDER_PATTERN.test(trimmed)) return "";
  return trimmed;
}

function cleanApiKey(value) {
  const cleaned = cleanValue(value);
  return FIREBASE_API_KEY_PATTERN.test(cleaned)
    ? cleaned
    : VERIFIED_CHATMI_FIREBASE_CONFIG.apiKey;
}

function cleanAppId(value) {
  const cleaned = cleanValue(value);
  return FIREBASE_APP_ID_PATTERN.test(cleaned) ? cleaned : "";
}

export function resolveFirebaseConfig(overrideObj = null) {
  const runtimeOverride =
    overrideObj && typeof overrideObj === "object"
      ? overrideObj
      : typeof globalThis !== "undefined" &&
          globalThis.__CHATMI_FIREBASE_CONFIG__ &&
          typeof globalThis.__CHATMI_FIREBASE_CONFIG__ === "object"
        ? globalThis.__CHATMI_FIREBASE_CONFIG__
        : {};

  const merged = { ...FIREBASE_WEB_CONFIG, ...runtimeOverride };
  return {
    apiKey: cleanApiKey(merged.apiKey),
    authDomain: cleanValue(merged.authDomain) || VERIFIED_CHATMI_FIREBASE_CONFIG.authDomain,
    projectId: cleanValue(merged.projectId) || VERIFIED_CHATMI_FIREBASE_CONFIG.projectId,
    storageBucket: cleanValue(merged.storageBucket) || VERIFIED_CHATMI_FIREBASE_CONFIG.storageBucket,
    messagingSenderId: cleanValue(merged.messagingSenderId) || VERIFIED_CHATMI_FIREBASE_CONFIG.messagingSenderId,
    appId: cleanAppId(merged.appId),
    measurementId: cleanValue(merged.measurementId)
  };
}

export const CHATMI_CONFIG = {
  domain: "https://chatmi.in",
  appName: "ChatMI",
  androidApkDownloadUrl: "https://github.com/sharmasrk599-cpu/chatmi.apk/releases/latest/download/ChatMI.apk",
  androidReleasesPageUrl: "https://github.com/sharmasrk599-cpu/chatmi.apk/releases",
  bootstrappedAdminEmails: ["bijnor10@gmail.com"],
  firestoreDatabaseId: "ai-studio-android-chatmi-468c313a-b085-403d-8aac-9a7b571f064c",
  firebase: resolveFirebaseConfig()
};

export function getFirebaseInitOptions(config = CHATMI_CONFIG.firebase) {
  const opts = {};
  for (const [key, value] of Object.entries(config)) {
    const cleaned = cleanValue(value);
    if (cleaned) opts[key] = cleaned;
  }
  return opts;
}

export function isFirebaseWebConfigured(config = CHATMI_CONFIG.firebase) {
  const { apiKey, projectId, authDomain } = config;
  return Boolean(FIREBASE_API_KEY_PATTERN.test(apiKey || "") && projectId && authDomain);
}
