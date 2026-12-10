import { initializeApp } from "https://www.gstatic.com/firebasejs/11.0.1/firebase-app.js";
import {
  getAuth,
  GoogleAuthProvider,
  signInWithPopup,
  signInWithRedirect,
  getRedirectResult,
  signOut,
  onAuthStateChanged
} from "https://www.gstatic.com/firebasejs/11.0.1/firebase-auth.js";
import {
  getFirestore,
  collection,
  doc,
  getDoc,
  getDocs,
  setDoc,
  updateDoc,
  addDoc,
  writeBatch,
  query,
  where,
  orderBy,
  limit,
  onSnapshot,
  serverTimestamp,
  increment
} from "https://www.gstatic.com/firebasejs/11.0.1/firebase-firestore.js";
import { CHATMI_CONFIG, getFirebaseInitOptions, isFirebaseWebConfigured } from "./firebase-config.js?v=4.4";

/* ===================== LOCALIZED STRINGS (EN / HI) ===================== */
const STRINGS = {
  en: {
    appName: "ChatMI",
    subtitle: "My Social Group • chatmi.in",
    heroTitle: "Connect up to 20,000 members seamlessly",
    tabSignIn: "Sign In",
    tabSignUp: "Create Account",
    tabForgot: "Forgot Password",
    navHome: "Home",
    navGroups: "Groups",
    navMessages: "Messages",
    navVideoCall: "Video Call",
    navProfile: "Profile",
    tools: "Tools",
    myGroups: "My Groups",
    invitations: "Group Invitations",
    videoTitle: "HD Video Calling",
    videoSub: "1080p Group & Direct Video Calls",
    signinHeading: "Sign In to ChatMI",
    signinDesc: "Log in with your Email ID or Mobile Number and 6-digit numeric password.",
    signinBtn: "Sign In",
    googleSigninBtn: "Continue with Google",
    signupHeading: "Create Your ChatMI Account",
    signupDesc: "Enter only your Username, Email ID, or Mobile Number and a 6-digit numeric password.",
    signupBtn: "Create Account",
    googleSignupBtn: "Sign Up with Google",
    forgotHeading: "Forgot Password & Recovery",
    forgotDesc: "Verify with Google to set a new 6-digit numeric password for your Email ID or Mobile Number.",
    forgotBtn: "Verify & Reset 6-Digit Password"
  },
  hi: {
    appName: "चैटमी (ChatMI)",
    subtitle: "माई सोशल ग्रुप • chatmi.in",
    heroTitle: "20,000 सदस्यों तक सुरक्षित ग्रुप संवाद",
    tabSignIn: "साइन इन",
    tabSignUp: "नया खाता बनाएँ",
    tabForgot: "पासवर्ड भूल गए",
    navHome: "होम",
    navGroups: "ग्रुप",
    navMessages: "संदेश",
    navVideoCall: "वीडियो कॉल",
    navProfile: "प्रोफ़ाइल",
    tools: "मेनू",
    myGroups: "मेरे ग्रुप",
    invitations: "ग्रुप निमंत्रण",
    videoTitle: "HD वीडियो कॉलिंग",
    videoSub: "1080p ग्रुप और प्राइवेट वीडियो कॉल",
    signinHeading: "ChatMI में साइन इन करें",
    signinDesc: "अपने ईमेल आईडी या मोबाइल नंबर और 6 अंकों के पासवर्ड से लॉगिन करें।",
    signinBtn: "साइन इन करें",
    googleSigninBtn: "Google से लॉगिन करें",
    signupHeading: "नया ChatMI खाता बनाएँ",
    signupDesc: "केवल अपना नाम/ईमेल/मोबाइल नंबर और 6 अंकों का संख्यात्मक पासवर्ड दर्ज करें।",
    signupBtn: "नया खाता बनाएँ",
    googleSignupBtn: "Google से साइन अप करें",
    forgotHeading: "पासवर्ड रीसेट और रिकवरी",
    forgotDesc: "नया 6 अंकों का पासवर्ड सेट करने के लिए Google से सत्यापित करें।",
    forgotBtn: "सत्यापित करें और पासवर्ड रीसेट करें"
  }
};

const TERMS_CLAUSES = [
  {
    number: 1,
    titleEn: "Acceptance of Terms & Eligibility",
    bodyEn: "By creating an account, signing in, or using ChatMI (Made in India Social Group & Messaging Platform at chatmi.in), you agree to be legally bound by these Terms & Conditions and our Privacy Policy. You must be at least 13 years old (or have verifiable parental/guardian consent as required under India's Digital Personal Data Protection Act) to use ChatMI.",
    titleHi: "नियमों की स्वीकृति और पात्रता",
    bodyHi: "ChatMI (Made in India सोशल ग्रुप और मैसेजिंग प्लेटफ़ॉर्म — chatmi.in) पर अकाउंट बनाने, साइन-इन करने या इसका उपयोग करने से आप इन नियम व शर्तों और प्राइवेसी पॉलिसी से सहमत होते हैं। सेवा उपयोग करने के लिए आपकी आयु कम से कम 13 वर्ष (या भारतीय DPDP अधिनियम के अनुसार अभिभावक की सहमति) होनी चाहिए।"
  },
  {
    number: 2,
    titleEn: "Account Registration & Security",
    bodyEn: "ChatMI authenticates users securely via Google Sign-In. You are responsible for maintaining the confidentiality of your Google account, 6-digit access PIN, and device access, providing accurate profile information (display name, optional phone number, and profile photo), and all activity conducted through your account.",
    titleHi: "अकाउंट पंजीकरण और सुरक्षा",
    bodyHi: "ChatMI सुरक्षित Google Sign-In द्वारा उपयोगकर्ताओं को प्रमाणित करता है। अपने Google अकाउंट, 6 अंकों के पासवर्ड, डिवाइस सुरक्षा, सही प्रोफ़ाइल जानकारी (नाम, वैकल्पिक मोबाइल नंबर, प्रोफ़ाइल फ़ोटो) और अपने अकाउंट से की जाने वाली सभी गतिविधियों की ज़िम्मेदारी आपकी होगी।"
  },
  {
    number: 3,
    titleEn: "User-Generated Content (UGC) & License",
    bodyEn: "You retain full ownership of all text posts, announcements, images, videos, audio clips, and documents you share on ChatMI. By posting content in a group or direct chat, you grant ChatMI a limited, non-exclusive, revocable license solely to store, transmit, display, and deliver that content to authorized group members.",
    titleHi: "यूज़र कंटेंट (UGC) और अधिकार",
    bodyHi: "ChatMI पर आपके द्वारा साझा की गई सभी पोस्ट, घोषणाएँ, फ़ोटो, वीडियो, ऑडियो और दस्तावेज़ों का स्वामित्व आपके पास ही रहता है। ग्रुप या चैट में कंटेंट पोस्ट करके आप ChatMI को केवल अधिकृत सदस्यों तक उसे सुरक्षित रूप से पहुँचाने और दिखाने की सीमित अनुमति देते हैं।"
  },
  {
    number: 4,
    titleEn: "Community Standards & Zero-Tolerance Policy",
    bodyEn: "ChatMI enforces strict zero tolerance for objectionable content and abusive behavior. You must NOT post, share, or broadcast: (a) hate speech, harassment, bullying, threats, or defamation; (b) pornography, sexually explicit material, or child exploitation (CSAM); (c) fraud, phishing links, malware, spam, or pyramid schemes; (d) fake news inciting violence or unlawful acts; or (e) impersonation of any person or organization.",
    titleHi: "कम्युनिटी गाइडलाइंस और ज़ीरो-टॉलरेंस नीति",
    bodyHi: "ChatMI में आपत्तिजनक सामग्री और दुर्व्यवहार के प्रति सख्त ज़ीरो-टॉलरेंस नीति लागू है। आप निम्न सामग्री पोस्ट या शेयर नहीं कर सकते: (a) नफ़रत फैलाने वाले संदेश, उत्पीड़न, धमकी या मानहानि; (b) अश्लील या अवैध सामग्री; (c) धोखाधड़ी, फ़िशिंग लिंक, मालवेयर या स्पैम; (d) हिंसा भड़काने वाली अफवाहें; या (e) किसी अन्य व्यक्ति/संस्था की नकल।"
  },
  {
    number: 5,
    titleEn: "Private Groups, Invite Codes & QR Access",
    bodyEn: "Groups on ChatMI are private and invite-only. Group Owners and Admins are responsible for managing invite codes, QR codes, posting permissions, member approvals, and enforcing group rules. Sharing private group invite links publicly without admin consent is prohibited.",
    titleHi: "प्राइवेट ग्रुप, इनवाइट कोड और QR एक्सेस",
    bodyHi: "ChatMI के ग्रुप प्राइवेट और इनवाइट-ओनली होते हैं। ग्रुप के एडमिन और ओनर इनवाइट कोड, QR कोड, पोस्टिंग अनुमतियों और सदस्यों के अनुशासन के प्रबंधन के लिए उत्तरदायी हैं। एडमिन की अनुमति के बिना प्राइवेट ग्रुप का इनवाइट लिंक सार्वजनिक रूप से शेयर करना वर्जित है।"
  },
  {
    number: 6,
    titleEn: "HD Video Calling & Audio Conduct",
    bodyEn: "HD Video Calling requires your runtime permission for Camera and Microphone. You agree to behave respectfully during video/audio calls, refrain from recording or broadcasting participants without their explicit consent, and comply with all applicable privacy laws.",
    titleHi: "HD वीडियो कॉलिंग और ऑडियो आचरण",
    bodyHi: "HD वीडियो कॉल के लिए कैमरा और माइक्रोफ़ोन की अनुमति आवश्यक है। वीडियो या ऑडियो कॉल के दौरान सम्मानजनक व्यवहार करना, अन्य प्रतिभागियों की स्पष्ट अनुमति के बिना रिकॉर्डिंग न करना और सभी गोपनीयता कानूनों का पालन करना अनिवार्य है।"
  },
  {
    number: 7,
    titleEn: "Cloud Backup & Selected Post Deletion",
    bodyEn: "If you connect your Gmail Google Drive in the ChatMI mobile app, ChatMI stores backups of your posts exclusively in your personal 'ChatMI Posts Backup' folder using the restricted drive.file scope—ChatMI never accesses your other Drive files. Within groups, only explicitly selected posts that you own (or moderate) can be deleted after confirmation.",
    titleHi: "क्लाउड बैकअप और सेलेक्टेड पोस्ट डिलीशन",
    bodyHi: "यदि आप ChatMI मोबाइल ऐप में अपना Gmail Google Drive कनेक्ट करते हैं, तो ChatMI केवल सीमित drive.file अनुमति के तहत आपके व्यक्तिगत 'ChatMI Posts Backup' फ़ोल्डर में पोस्ट सेव करता है और आपकी अन्य Drive फ़ाइलों तक कभी नहीं पहुँचता। ग्रुप में केवल आपके द्वारा स्पष्ट रूप से चुनी गई पोस्ट्स ही कन्फर्मेशन के बाद डिलीट होंगी।"
  },
  {
    number: 8,
    titleEn: "Phone Contacts & Invitations Privacy",
    bodyEn: "Access to your phonebook contacts is strictly optional and used on-device to help you find registered ChatMI members, add them to groups, or send SMS/share invitations initiated by you. Your contact list is never sold or shared with third-party advertisers.",
    titleHi: "फ़ोन कॉन्टैक्ट्स और इनविटेशन गोपनीयता",
    bodyHi: "आपके फ़ोन कॉन्टैक्ट्स की अनुमति पूरी तरह वैकल्पिक है और केवल आपके डिवाइस पर ChatMI सदस्यों को खोजने, ग्रुप में जोड़ने या आपकी इच्छा से SMS/लिंक इनवाइट भेजने के लिए उपयोग की जाती है। आपकी कॉन्टैक्ट लिस्ट कभी भी किसी थर्ड-पार्टी विज्ञापनदाता को नहीं बेची जाती।"
  },
  {
    number: 9,
    titleEn: "Intellectual Property Rights",
    bodyEn: "You must only share documents, videos, audio files, and images that you own or have legal permission to distribute. Repeated copyright or trademark infringement will result in content removal and permanent account suspension.",
    titleHi: "बौद्धिक संपदा (कॉपीराइट) अधिकार",
    bodyHi: "कृपया केवल वही दस्तावेज़, वीडियो, ऑडियो और फ़ोटो साझा करें जिनका स्वामित्व या कानूनी अधिकार आपके पास है। कॉपीराइट या ट्रेडमार्क के बार-बार उल्लंघन पर कंटेंट हटाया जाएगा और अकाउंट स्थायी रूप से निलंबित किया जा सकता है।"
  },
  {
    number: 10,
    titleEn: "Content Moderation, Reporting & Blocking",
    bodyEn: "Every member can immediately block abusive users or report any violating post via the in-app Report button. Group Moderators, Group Admins, and Platform Administrators review reports promptly and may remove offending posts, revoke group access, or suspend violating accounts within 24 hours.",
    titleHi: "कंटेंट मॉडरेशन, रिपोर्टिंग और ब्लॉकिंग",
    bodyHi: "प्रत्येक सदस्य इन-ऐप Report बटन से किसी भी आपत्तिजनक पोस्ट की शिकायत कर सकता है और किसी भी यूज़र को तुरंत Block कर सकता है। एडमिन और मॉडरेटर शिकायतों की समीक्षा कर 24 घंटे के भीतर आपत्तिजनक कंटेंट हटाने या अकाउंट निलंबित करने की कार्रवाई कर सकते हैं।"
  },
  {
    number: 11,
    titleEn: "App Updates & Service Changes",
    bodyEn: "To protect security and add features, ChatMI may deliver live update alerts and security improvements across web and Android. We reserve the right to update these Terms & Conditions with notice; continued use after updates constitutes acceptance.",
    titleHi: "ऐप अपडेट और सेवा परिवर्तन",
    bodyHi: "सुरक्षा और नए फ़ीचर्स के लिए ChatMI वेब और एंड्रॉयड पर लाइव अपडेट और सुरक्षा सुधार प्रदान कर सकता है। समय-समय पर इन नियम व शर्तों में संशोधन किया जा सकता है जिसकी सूचना दी जाएगी।"
  },
  {
    number: 12,
    titleEn: "Account Deletion, Liability & Grievance Redressal (India)",
    bodyEn: "You may permanently delete your ChatMI account and personal profile data at any time via Profile settings. ChatMI is provided 'as-is' without warranties of uninterrupted availability, and our liability is limited to the maximum extent permitted by law. These Terms are governed by the laws of India and the Information Technology (Intermediary Guidelines) Rules, 2021. Grievance Officer Contact: support@chatmi.in.",
    titleHi: "अकाउंट डिलीशन, दायित्व और शिकायत निवारण (भारत)",
    bodyHi: "आप कभी भी प्रोफ़ाइल सेटिंग्स से अपना अकाउंट और व्यक्तिगत डेटा स्थायी रूप से हटा सकते हैं। ये नियम भारत के कानूनों और सूचना प्रौद्योगिकी (मध्यस्थ दिशानिर्देश) नियम, 2021 के अधीन हैं। किसी भी शिकायत या सहायता के लिए Grievance Officer से संपर्क करें: support@chatmi.in।"
  }
];

/* ===================== APP STATE ===================== */
const state = {
  lang: localStorage.getItem("chatmi_lang") || "en",
  theme: localStorage.getItem("chatmi_theme") || "light",
  wallpaper: localStorage.getItem("chatmi_wallpaper") || "default",
  user: null,
  profile: null,
  platformConfig: {},
  memberships: [],
  invitations: [],
  notifications: [],
  directory: [],
  activeTab: "messages", // Default post-login landing on Messages
  msgFilter: "unread",
  videoFilter: "all",
  activeGroupId: null,
  activeGroup: null,
  activeMessages: [],
  activeChatTab: "unread",
  replyTarget: null,
  selectedDetailMessage: null,
  unsubs: [],
  chatUnsubs: [],
  pendingSignUp: null,
  videoStream: null,
  videoTimer: null,
  videoSeconds: 0,
  videoFullHd: true,
  videoMicMuted: false,
  videoCamOff: false,
  videoRoomUrl: ""
};

/* ===================== SAFE DOM HELPERS ===================== */
const $ = (id) => document.getElementById(id);
const el = (tag, attrs = {}, children = []) => {
  const node = document.createElement(tag);
  for (const [k, v] of Object.entries(attrs)) {
    if (k === "class") node.className = v;
    else if (k === "text") node.textContent = v;
    else if (k.startsWith("on") && typeof v === "function") node.addEventListener(k.slice(2), v);
    else node.setAttribute(k, v);
  }
  for (const child of children) {
    if (typeof child === "string") node.appendChild(document.createTextNode(child));
    else if (child) node.appendChild(child);
  }
  return node;
};

let toastTimer = null;
function showToast(message) {
  const t = $("toast");
  t.textContent = message;
  t.classList.remove("hidden");
  clearTimeout(toastTimer);
  toastTimer = setTimeout(() => t.classList.add("hidden"), 3000);
}

function getInitials(name = "CM") {
  const parts = String(name).trim().split(/\s+/).filter(Boolean);
  if (parts.length === 0) return "CM";
  if (parts.length === 1) return parts[0].slice(0, 2).toUpperCase();
  return (parts[0][0] + parts[1][0]).toUpperCase();
}

function formatTime(ts) {
  if (!ts) return "";
  const d = typeof ts.toDate === "function" ? ts.toDate() : new Date(ts);
  if (Number.isNaN(d.getTime())) return "";
  return d.toLocaleTimeString([], { hour: "2-digit", minute: "2-digit" });
}

function formatFullTime(ts) {
  if (!ts) return "";
  const d = typeof ts.toDate === "function" ? ts.toDate() : new Date(ts);
  if (Number.isNaN(d.getTime())) return "";
  return d.toLocaleString([], { day: "2-digit", month: "short", hour: "2-digit", minute: "2-digit" });
}

/* ===================== IDENTIFIER & SALTED 6-DIGIT PIN STORE ===================== */
function resolveAuthIdentifier(raw) {
  const trimmed = String(raw || "").trim();
  if (!trimmed) return null;
  if (trimmed.includes("@")) {
    if (!/^[^\s@]+@[^\s@]+\.[^\s@]{2,}$/.test(trimmed)) return null;
    const email = trimmed.toLowerCase();
    return {
      key: email,
      isPhone: false,
      phone: "",
      defaultName: email.split("@")[0] || "ChatMI Member"
    };
  }
  if (!/[a-zA-Z\u0900-\u097F]/.test(trimmed)) {
    const digits = trimmed.replace(/\D/g, "");
    if (digits.length < 10 || digits.length > 15) return null;
    let canonical = digits;
    if (digits.length === 10) canonical = `91${digits}`;
    else if (digits.length === 11 && digits.startsWith("0")) canonical = `91${digits.slice(1)}`;
    const local10 = canonical.startsWith("91") && canonical.length === 12 ? canonical.slice(2) : canonical;
    return {
      key: `phone:${canonical}`,
      isPhone: true,
      phone: local10,
      defaultName: `Member ${local10.slice(-4)}`
    };
  }
  const cleanUser = trimmed.replace(/\s+/g, " ");
  if (cleanUser.length < 3 || cleanUser.length > 40) return null;
  return {
    key: `user:${cleanUser.toLowerCase()}`,
    isPhone: false,
    phone: "",
    defaultName: cleanUser
  };
}

function isValidSixDigitPin(pin) {
  return /^\d{6}$/.test(String(pin || ""));
}

function sha256FallbackHex(ascii) {
  const rightRotate = (value, amount) => (value >>> amount) | (value << (32 - amount));
  const maxWord = Math.pow(2, 32);
  let result = "";
  const words = [];
  const asciiBitLength = ascii.length * 8;
  const hash = sha256FallbackHex.h || [];
  const k = sha256FallbackHex.k || [];
  let primeCounter = k.length;
  const isComposite = {};
  for (let candidate = 2; primeCounter < 64; candidate++) {
    if (!isComposite[candidate]) {
      for (let i = 0; i < 313; i += candidate) isComposite[i] = candidate;
      hash[primeCounter] = (Math.pow(candidate, 0.5) * maxWord) | 0;
      k[primeCounter++] = (Math.pow(candidate, 1 / 3) * maxWord) | 0;
    }
  }
  sha256FallbackHex.h = hash.slice();
  sha256FallbackHex.k = k.slice();
  const h = hash.slice();
  ascii += "\x80";
  while ((ascii.length % 64) - 56) ascii += "\x00";
  for (let i = 0; i < ascii.length; i++) {
    const j = ascii.charCodeAt(i);
    words[i >> 2] |= j << (((3 - i) % 4) * 8);
  }
  words[words.length] = (asciiBitLength / maxWord) | 0;
  words[words.length] = asciiBitLength;
  for (let j = 0; j < words.length;) {
    const w = words.slice(j, (j += 16));
    const oldHash = h.slice(0);
    for (let i = 0; i < 64; i++) {
      const w15 = w[i - 15], w2 = w[i - 2];
      const a = h[0], e = h[4];
      const temp1 = h[7]
        + (rightRotate(e, 6) ^ rightRotate(e, 11) ^ rightRotate(e, 25))
        + ((e & h[5]) ^ (~e & h[6]))
        + k[i]
        + (w[i] = i < 16 ? w[i] : (
          w[i - 16]
          + (rightRotate(w15, 7) ^ rightRotate(w15, 18) ^ (w15 >>> 3))
          + w[i - 7]
          + (rightRotate(w2, 17) ^ rightRotate(w2, 19) ^ (w2 >>> 10))
        ) | 0);
      const temp2 = (rightRotate(a, 2) ^ rightRotate(a, 13) ^ rightRotate(a, 22))
        + ((a & h[1]) ^ (a & h[2]) ^ (h[1] & h[2]));
      h.unshift((temp1 + temp2) | 0);
      h[4] = (h[4] + temp1) | 0;
      h.pop();
    }
    for (let i = 0; i < 8; i++) h[i] = (h[i] + oldHash[i]) | 0;
  }
  for (let i = 0; i < 8; i++) {
    for (let j = 3; j + 1; j--) {
      const b = (h[i] >> (j * 8)) & 255;
      result += (b < 16 ? "0" : "") + b.toString(16);
    }
  }
  return result;
}

async function sha256Hex(text) {
  const str = String(text || "");
  if (globalThis.crypto && globalThis.crypto.subtle && typeof globalThis.crypto.subtle.digest === "function") {
    const data = new TextEncoder().encode(str);
    const buf = await globalThis.crypto.subtle.digest("SHA-256", data);
    return Array.from(new Uint8Array(buf)).map((b) => b.toString(16).padStart(2, "0")).join("");
  }
  const utf8 = unescape(encodeURIComponent(str));
  return sha256FallbackHex(utf8);
}

function getPinVault() {
  try { return JSON.parse(localStorage.getItem("chatmi_pin_vault_v1") || "{}"); }
  catch { return {}; }
}

async function savePinAccount(normalizedKey, pin, googleEmail) {
  const saltBytes = new Uint8Array(16);
  if (globalThis.crypto && typeof globalThis.crypto.getRandomValues === "function") {
    globalThis.crypto.getRandomValues(saltBytes);
  } else {
    for (let i = 0; i < saltBytes.length; i++) saltBytes[i] = Math.floor(Math.random() * 256);
  }
  const salt = Array.from(saltBytes).map((b) => b.toString(16).padStart(2, "0")).join("");
  const hash = await sha256Hex(`${salt}:${normalizedKey}:${pin}`);
  const vault = getPinVault();
  const keyId = await sha256Hex(normalizedKey.toLowerCase());
  vault[keyId] = { salt, hash, email: (googleEmail || "").toLowerCase() };
  localStorage.setItem("chatmi_pin_vault_v1", JSON.stringify(vault));
}

async function hasPinAccount(normalizedKey) {
  const vault = getPinVault();
  const keyId = await sha256Hex(normalizedKey.toLowerCase());
  return Boolean(vault[keyId]);
}

async function verifyPinAccount(normalizedKey, pin) {
  const vault = getPinVault();
  const keyId = await sha256Hex(normalizedKey.toLowerCase());
  const rec = vault[keyId];
  if (!rec) return false;
  const candidate = await sha256Hex(`${rec.salt}:${normalizedKey}:${pin}`);
  return candidate === rec.hash;
}

/* ===================== LOCAL READ TRACKER ===================== */
function getReadSet(groupId) {
  try {
    return new Set(JSON.parse(localStorage.getItem(`chatmi_read_${groupId}`) || "[]"));
  } catch { return new Set(); }
}

function markLocalMessageRead(groupId, msgId) {
  const set = getReadSet(groupId);
  set.add(msgId);
  localStorage.setItem(`chatmi_read_${groupId}`, JSON.stringify(Array.from(set).slice(-300)));
}

/* ===================== FIREBASE INITIALIZATION ===================== */
let auth = null;
let db = null;
const googleProvider = new GoogleAuthProvider();
googleProvider.setCustomParameters({ prompt: "select_account" });

if (isFirebaseWebConfigured()) {
  try {
    const app = initializeApp(getFirebaseInitOptions());
    auth = getAuth(app);
    db = getFirestore(app, CHATMI_CONFIG.firestoreDatabaseId);
  } catch {
    auth = null;
    db = null;
  }
}

function requireFirebaseConfigured(statusEl) {
  if (auth && db) return true;
  setBanner(
    statusEl,
    "error",
    state.lang === "hi"
      ? "अभी सर्वर से जुड़ने में समस्या आ रही है। कृपया कुछ देर बाद पुनः प्रयास करें।"
      : "Unable to connect to ChatMI services right now. Please try again in a moment."
  );
  return false;
}

function setBanner(node, type, message) {
  if (!message) {
    node.classList.add("hidden");
    node.textContent = "";
    return;
  }
  node.className = `status-banner ${type}`;
  node.textContent = message;
}

/* ===================== THEME & LANGUAGE ===================== */
function applyTheme(theme) {
  state.theme = theme === "dark" ? "dark" : "light";
  document.body.dataset.theme = state.theme;
  localStorage.setItem("chatmi_theme", state.theme);
  document.querySelectorAll(".theme-choice").forEach((b) => {
    b.classList.toggle("active", b.dataset.themeChoice === state.theme);
  });
}

function applyWallpaper(wall) {
  state.wallpaper = wall || "default";
  localStorage.setItem("chatmi_wallpaper", state.wallpaper);
  $("chat-messages-stream").dataset.wallpaper = state.wallpaper;
  document.querySelectorAll(".wall-choice").forEach((b) => {
    b.classList.toggle("active", b.dataset.wall === state.wallpaper);
  });
}

function applyLanguage(lang) {
  state.lang = lang === "hi" ? "hi" : "en";
  localStorage.setItem("chatmi_lang", state.lang);
  document.documentElement.lang = state.lang;
  const s = STRINGS[state.lang];
  $("auth-app-name").textContent = s.appName;
  $("auth-subtitle").textContent = s.subtitle;
  $("auth-hero-title").textContent = s.heroTitle;
  $("tab-label-signin").textContent = s.tabSignIn;
  $("tab-label-signup").textContent = s.tabSignUp;
  $("tab-label-forgot").textContent = s.tabForgot;

  const authTextMap = [
    ["signin-heading", s.signinHeading],
    ["signin-desc", s.signinDesc],
    ["signin-submit-btn", s.signinBtn],
    ["google-signin-btn", s.googleSigninBtn],
    ["signup-heading", s.signupHeading],
    ["signup-desc", s.signupDesc],
    ["signup-submit-btn", s.signupBtn],
    ["google-signup-btn", s.googleSignupBtn],
    ["forgot-heading", s.forgotHeading],
    ["forgot-desc", s.forgotDesc],
    ["forgot-submit-btn", s.forgotBtn]
  ];
  authTextMap.forEach(([id, txt]) => {
    const node = $(id);
    if (!node) return;
    node.textContent = txt;
    if (node.tagName === "BUTTON") delete node.dataset.origLabel;
  });

  document.querySelectorAll("[data-i18n]").forEach((node) => {
    const key = node.dataset.i18n;
    if (s[key]) node.textContent = s[key];
  });
  document.querySelectorAll("[data-lang]").forEach((b) => {
    b.classList.toggle("active", b.dataset.lang === state.lang);
  });
  document.querySelectorAll(".app-lang-choice").forEach((b) => {
    b.classList.toggle("active", b.dataset.appLang === state.lang);
  });
  renderBottomTermsSection();
}

function renderBottomTermsSection() {
  const list = $("site-terms-list");
  if (!list) return;
  const hi = state.lang === "hi";
  const badge = $("site-terms-badge");
  const title = $("site-terms-title");
  const sub = $("site-terms-subtitle");
  const copy = $("site-terms-copyright");
  const griev = $("site-terms-grievance");
  if (badge) badge.textContent = hi ? "कानूनी • संस्करण 2.0 • प्रभावी नवंबर 2026" : "Legal • Version 2.0 • Effective November 2026";
  if (title) title.textContent = hi ? "ChatMI — संपूर्ण नियम एवं शर्तें" : "ChatMI — Complete Terms & Conditions";
  if (sub) sub.textContent = hi
    ? "ChatMI वेब (chatmi.in) और ChatMI एंड्रॉयड एप्लिकेशन के सभी उपयोगकर्ताओं पर लागू।"
    : "Applicable to all users of ChatMI Web (chatmi.in) and the ChatMI Android Application.";
  if (copy) copy.textContent = hi
    ? "© 2026 ChatMI (chatmi.in) • भारत में निर्मित • सर्वाधिकार सुरक्षित।"
    : "© 2026 ChatMI (chatmi.in) • Made in India • All Rights Reserved.";
  if (griev) griev.textContent = hi
    ? "शिकायत अधिकारी एवं सहायता: support@chatmi.in"
    : "Grievance Officer & Support: support@chatmi.in";

  list.replaceChildren(
    ...TERMS_CLAUSES.map((c) =>
      el("article", { class: "terms-clause-card" }, [
        el("h3", { text: `${c.number}. ${hi ? c.titleHi : c.titleEn}` }),
        el("p", { text: hi ? c.bodyHi : c.bodyEn })
      ])
    )
  );
}

/* ===================== AUTH FLOWS ===================== */
const PENDING_REDIRECT_KEY = "chatmi_pending_redirect_auth_v1";

function setButtonBusy(btn, busy, busyLabel) {
  if (!btn) return;
  if (busy) {
    if (!btn.dataset.origLabel) btn.dataset.origLabel = btn.textContent;
    btn.disabled = true;
    btn.textContent = busyLabel;
  } else {
    btn.disabled = false;
    if (btn.dataset.origLabel) btn.textContent = btn.dataset.origLabel;
  }
}

function formatWebAuthError(err) {
  const code = String(err?.code || "");
  const hi = state.lang === "hi";
  if (code === "auth/popup-closed-by-user" || code === "auth/cancelled-popup-request") {
    return hi
      ? "Google साइन-इन विंडो बंद हो गई। खाता पूरा करने के लिए कृपया फिर से क्लिक करें और Google अकाउंट चुनें।"
      : "Google Sign-In window was closed. Please click again and select a Google account to finish.";
  }
  if (code === "auth/unauthorized-domain") {
    return hi
      ? "अभी इस डोमेन पर साइन-इन अस्थायी रूप से उपलब्ध नहीं है। कृपया कुछ देर बाद पुनः प्रयास करें या ChatMI Android ऐप का उपयोग करें।"
      : "Sign-in is temporarily unavailable on this domain. Please try again shortly or use the ChatMI Android app.";
  }
  if (code === "auth/invalid-api-key" || code.includes("api-key-not-valid")) {
    return hi
      ? "लॉगिन सेवा अस्थायी रूप से उपलब्ध नहीं है। कृपया पेज रीफ़्रेश करें और पुनः प्रयास करें।"
      : "Authentication service is temporarily unavailable. Please refresh the page and try again.";
  }
  if (code === "auth/network-request-failed") {
    return hi
      ? "इंटरनेट कनेक्शन नहीं मिल रहा है। कृपया नेटवर्क जाँचें और पुनः प्रयास करें।"
      : "Network error. Please check your internet connection and try again.";
  }
  if (code === "auth/too-many-requests") {
    return hi
      ? "बहुत अधिक प्रयास किए गए हैं। कृपया कुछ मिनट बाद पुनः प्रयास करें।"
      : "Too many sign-in attempts. Please wait a moment and try again.";
  }
  return hi
    ? "साइन-इन पूरा नहीं हो सका। कृपया पुनः प्रयास करें।"
    : "Could not complete sign-in. Please try again.";
}

async function performGooglePopup(redirectMeta = null, loginHint = "") {
  const customParams = { prompt: "select_account" };
  if (typeof loginHint === "string" && loginHint.includes("@")) {
    customParams.login_hint = loginHint.trim().toLowerCase();
  }
  googleProvider.setCustomParameters(customParams);
  try {
    const result = await signInWithPopup(auth, googleProvider);
    return result.user;
  } catch (err) {
    if (
      err?.code === "auth/popup-blocked" ||
      err?.code === "auth/operation-not-supported-in-this-environment"
    ) {
      if (redirectMeta) {
        try {
          sessionStorage.setItem(PENDING_REDIRECT_KEY, JSON.stringify(redirectMeta));
        } catch {}
      }
      await signInWithRedirect(auth, googleProvider);
      return null;
    }
    throw err;
  }
}

async function ensureUserBootstrap(firebaseUser) {
  const uid = firebaseUser.uid;
  const userRef = doc(db, "users", uid);
  const pubRef = doc(db, "public_profiles", uid);
  const existing = await getDoc(userRef);
  const pending = state.pendingSignUp;
  state.pendingSignUp = null;

  const email = firebaseUser.email || "";
  const isBootAdmin = CHATMI_CONFIG.bootstrappedAdminEmails.includes(email.toLowerCase());
  const role = isBootAdmin ? "SUPER_ADMIN" : "MEMBER";
  const displayName = (pending?.displayName || firebaseUser.displayName || email.split("@")[0] || "ChatMI Member").slice(0, 80);
  const phoneNumber = (pending?.phone || "").replace(/\D/g, "").slice(0, 15);
  const maskedPhone = phoneNumber.length >= 4 ? `+91 ${phoneNumber}` : "";

  const batch = writeBatch(db);
  if (!existing.exists()) {
    batch.set(userRef, {
      userId: uid,
      displayName,
      email,
      countryCode: "+91",
      phoneNumber,
      about: "Hey there! I am using ChatMI.",
      photoUrl: (firebaseUser.photoURL || "").slice(0, 900),
      role,
      accountStatus: "ACTIVE",
      language: state.lang,
      themeMode: state.theme.toUpperCase(),
      readReceiptsEnabled: true,
      showPhoneToMembers: true,
      blockedUserIds: [],
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp()
    });
  } else if (pending?.phone) {
    batch.update(userRef, { phoneNumber, updatedAt: serverTimestamp() });
  }

  const existingPub = await getDoc(pubRef);
  if (!existingPub.exists()) {
    batch.set(pubRef, {
      userId: uid,
      displayName,
      about: "Hey there! I am using ChatMI.",
      photoUrl: (firebaseUser.photoURL || "").slice(0, 900),
      phoneMasked: maskedPhone,
      role,
      accountStatus: "ACTIVE",
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp()
    });
  }

  const settingsRef = doc(db, "users", uid, "settings", "preferences");
  const existingSettings = await getDoc(settingsRef);
  if (!existingSettings.exists()) {
    batch.set(settingsRef, {
      userId: uid,
      notificationsEnabled: true,
      quietHoursEnabled: false,
      quietStartHour: 22,
      quietEndHour: 7,
      importantAnnouncementsOnly: false,
      readReceiptsEnabled: true,
      autoDownloadMedia: true,
      compressMediaOnUpload: true,
      language: state.lang === "hi" ? "hi" : "en",
      themeMode: state.theme === "dark" ? "DARK" : "LIGHT",
      updatedAt: serverTimestamp()
    });
  }
  await batch.commit();
}

/* ===================== REALTIME FIRESTORE LISTENERS ===================== */
function clearSubscriptions() {
  state.unsubs.forEach((u) => { try { u(); } catch {} });
  state.unsubs = [];
  clearChatSubscriptions();
}

function clearChatSubscriptions() {
  state.chatUnsubs.forEach((u) => { try { u(); } catch {} });
  state.chatUnsubs = [];
}

function startUserSubscriptions(uid) {
  clearSubscriptions();

  // 1. User Profile
  state.unsubs.push(
    onSnapshot(doc(db, "users", uid), (snap) => {
      if (snap.exists()) {
        state.profile = { id: snap.id, ...snap.data() };
        renderProfile();
        renderHome();
      }
    })
  );

  // 2. Platform Config (Android APK download URL & updates — matches Android platform_config/settings)
  state.unsubs.push(
    onSnapshot(doc(db, "platform_config", "settings"), (snap) => {
      state.platformConfig = snap.exists() ? snap.data() : {};
      renderAndroidDownloadBanner();
    }, () => {})
  );

  // 3. Memberships (Joined Groups)
  state.unsubs.push(
    onSnapshot(
      query(collection(db, "users", uid, "memberships"), orderBy("updatedAt", "desc")),
      (snap) => {
        state.memberships = snap.docs.map((d) => ({ id: d.id, ...d.data() }));
        renderHome();
        renderGroups();
        renderMessagesList();
        renderVideoHub();
      },
      () => {
        // Fallback without orderBy if index or timestamp is pending
        state.unsubs.push(
          onSnapshot(collection(db, "users", uid, "memberships"), (s2) => {
            state.memberships = s2.docs.map((d) => ({ id: d.id, ...d.data() }));
            renderHome();
            renderGroups();
            renderMessagesList();
            renderVideoHub();
          })
        );
      }
    )
  );

  // 4. Pending Group Invitations
  state.unsubs.push(
    onSnapshot(collection(db, "users", uid, "invitations"), (snap) => {
      state.invitations = snap.docs
        .map((d) => ({ id: d.id, ...d.data() }))
        .filter((inv) => inv.status === "PENDING");
      renderHome();
    }, () => {})
  );

  // 5. Notifications / Alerts
  state.unsubs.push(
    onSnapshot(
      query(collection(db, "users", uid, "notifications"), limit(50)),
      (snap) => {
        state.notifications = snap.docs.map((d) => ({ id: d.id, ...d.data() }));
      },
      () => {}
    )
  );

  // 6. Public Directory (Members for Contacts / Video Call / Bulk — must filter accountStatus == ACTIVE per rules)
  state.unsubs.push(
    onSnapshot(
      query(collection(db, "public_profiles"), where("accountStatus", "==", "ACTIVE"), limit(200)),
      (snap) => {
        state.directory = snap.docs
          .map((d) => ({ id: d.id, ...d.data() }))
          .filter((p) => (p.userId || p.id) !== uid && p.accountStatus !== "SUSPENDED");
        renderVideoHub();
      },
      () => {}
    )
  );
}

/* ===================== RENDERERS ===================== */
function renderAndroidDownloadBanner() {
  const url = state.platformConfig.updateUrl || CHATMI_CONFIG.androidApkDownloadUrl || "";
  const targets = [
    [$("android-download-banner"), $("android-download-link")],
    [$("auth-android-download-banner"), $("auth-android-download-link")]
  ];
  targets.forEach(([banner, link]) => {
    if (!banner || !link) return;
    if (url && url.startsWith("https://")) {
      link.href = url;
      banner.classList.remove("hidden");
    } else {
      banner.classList.add("hidden");
    }
  });
}

function updateUnreadBadges() {
  const totalUnread = state.memberships.reduce((acc, m) => acc + Number(m.unreadCount || 0), 0);
  [$("rail-badge-home"), $("bottom-badge-home")].forEach((b) => {
    if (totalUnread > 0) {
      b.textContent = totalUnread > 99 ? "99+" : String(totalUnread);
      b.classList.remove("hidden");
    } else {
      b.classList.add("hidden");
    }
  });
}

function buildGroupCard(m) {
  const unread = Number(m.unreadCount || 0);
  const topRow = el("div", { class: "group-row-top" }, [
    el("strong", { text: m.groupName || "Group" }),
    el("span", { class: "muted-xs", text: formatTime(m.updatedAt || m.joinedAt) })
  ]);
  const previewRow = el("div", { class: "row-between" }, [
    el("span", {
      class: "group-row-preview",
      text: m.lastMessagePreview || m.groupDescription || "Tap to open chat"
    }),
    unread > 0 ? el("span", { class: "unread-pill", text: unread > 99 ? "99+" : String(unread) }) : null
  ]);
  const metaRow = el("div", { class: "row-gap-xs" }, [
    el("span", { class: "pill", text: m.role || "MEMBER" }),
    el("span", { class: "muted-xs", text: `${m.memberCount || 1} members` })
  ]);

  return el(
    "div",
    {
      class: `group-row${unread > 0 ? " has-unread" : ""}`,
      onclick: () => openGroupChat(m.groupId || m.id)
    },
    [
      el("div", { class: "avatar", text: getInitials(m.groupName) }),
      el("div", { class: "group-row-body" }, [topRow, previewRow, metaRow])
    ]
  );
}

function renderHome() {
  updateUnreadBadges();
  const name = state.profile?.displayName || state.user?.displayName || "Member";
  $("home-greeting").textContent = state.lang === "hi" ? `नमस्ते, ${name}` : `Namaste, ${name}`;

  // Compact single-line unread rows directly below header (NO Unread/All tab buttons!)
  const unreadGroups = state.memberships.filter((m) => Number(m.unreadCount || 0) > 0);
  const unreadBox = $("home-unread-list");
  unreadBox.replaceChildren();
  if (unreadGroups.length > 0) {
    unreadBox.classList.remove("hidden");
    unreadGroups.forEach((m) => {
      const row = el(
        "div",
        { class: "unread-row", onclick: () => openGroupChat(m.groupId || m.id) },
        [
          el("span", { class: "unread-dot" }),
          el("span", {
            class: "unread-line",
            text: `${m.groupName} • ${m.lastMessagePreview || "New message"}`
          }),
          el("span", { class: "muted-xs", text: formatTime(m.updatedAt) }),
          el("span", { class: "unread-pill", text: String(m.unreadCount) })
        ]
      );
      unreadBox.appendChild(row);
    });
  } else {
    unreadBox.classList.add("hidden");
  }

  // Invitations
  const invWrap = $("home-invitations-wrap");
  const invList = $("home-invitations-list");
  invList.replaceChildren();
  if (state.invitations.length > 0) {
    invWrap.classList.remove("hidden");
    $("home-invitations-badge").textContent = `${state.invitations.length} Pending`;
    state.invitations.forEach((inv) => {
      const card = el("div", { class: "card-box stack-sm" }, [
        el("strong", { text: inv.groupName || "Private Group" }),
        el("p", { class: "muted-xs", text: `Invited by ${inv.invitedByName || "Admin"}` }),
        el("div", { class: "row-gap" }, [
          el("button", {
            type: "button",
            class: "btn-primary sm-btn flex-1",
            text: "Accept & Join",
            onclick: () => acceptInvitation(inv)
          }),
          el("button", {
            type: "button",
            class: "btn-outline sm-btn flex-1",
            text: "Decline",
            onclick: () => declineInvitation(inv)
          })
        ])
      ]);
      invList.appendChild(card);
    });
  } else {
    invWrap.classList.add("hidden");
  }

  // My Groups
  $("home-groups-badge").textContent = `${state.memberships.length} Joined`;
  const list = $("home-groups-list");
  list.replaceChildren();
  if (state.memberships.length === 0) {
    list.appendChild(el("div", {
      class: "empty-card",
      text: "No groups yet. Open Tools → Create Group or Join via Invite Code to get started."
    }));
  } else {
    state.memberships.forEach((m) => list.appendChild(buildGroupCard(m)));
  }
}

function renderGroups() {
  const q = ($("groups-search-input").value || "").trim().toLowerCase();
  const filtered = state.memberships.filter((m) =>
    !q || (m.groupName || "").toLowerCase().includes(q) || (m.groupDescription || "").toLowerCase().includes(q)
  );
  const list = $("groups-list");
  list.replaceChildren();
  if (filtered.length === 0) {
    list.appendChild(el("div", { class: "empty-card", text: "No matching groups found." }));
  } else {
    filtered.forEach((m) => list.appendChild(buildGroupCard(m)));
  }
}

function renderMessagesList() {
  const q = ($("msg-search-input").value || "").trim().toLowerCase();
  const matches = state.memberships.filter((m) =>
    !q || (m.groupName || "").toLowerCase().includes(q) || (m.lastMessagePreview || "").toLowerCase().includes(q)
  );
  const unread = matches.filter((m) => Number(m.unreadCount || 0) > 0);
  const read = matches.filter((m) => Number(m.unreadCount || 0) === 0);

  $("msg-unread-count").textContent = String(unread.length);
  $("msg-read-count").textContent = String(read.length);

  const visible = state.msgFilter === "unread" ? unread : read;
  const list = $("messages-list");
  list.replaceChildren();
  if (visible.length === 0) {
    list.appendChild(el("div", {
      class: "empty-card",
      text: state.msgFilter === "unread" ? "All caught up! No unread conversations." : "No read conversations yet."
    }));
  } else {
    visible.forEach((m) => list.appendChild(buildGroupCard(m)));
  }
}

function renderVideoHub() {
  const q = ($("video-search-input").value || "").trim().toLowerCase();
  const showGroups = state.videoFilter === "all" || state.videoFilter === "groups";
  const showContacts = state.videoFilter === "all" || state.videoFilter === "contacts";
  $("video-groups-section").classList.toggle("hidden", !showGroups);
  $("video-contacts-section").classList.toggle("hidden", !showContacts);

  const gList = $("video-groups-list");
  gList.replaceChildren();
  const groups = state.memberships.filter((m) => !q || (m.groupName || "").toLowerCase().includes(q));
  if (groups.length === 0) {
    gList.appendChild(el("div", { class: "empty-card", text: "No groups available for video calling yet." }));
  } else {
    groups.forEach((m) => {
      const row = el("div", { class: "group-row" }, [
        el("div", { class: "avatar", text: getInitials(m.groupName) }),
        el("div", { class: "group-row-body" }, [
          el("strong", { text: m.groupName || "Group" }),
          el("span", { class: "muted-xs", text: `${m.memberCount || 1} members • Group HD Room` })
        ]),
        el("button", {
          type: "button",
          class: "call-circle-btn",
          title: "Start Group Video Call",
          text: "📹",
          onclick: () => openHdVideoRoom(m.groupId || m.id, m.groupName || "Group Call")
        })
      ]);
      gList.appendChild(row);
    });
  }

  const cList = $("video-contacts-list");
  cList.replaceChildren();
  const contacts = state.directory.filter((c) => !q || (c.displayName || "").toLowerCase().includes(q));
  if (contacts.length === 0) {
    cList.appendChild(el("div", { class: "empty-card", text: "No ChatMI contacts found yet." }));
  } else {
    contacts.slice(0, 20).forEach((member) => {
      const uid = member.userId || member.id;
      const name = member.displayName || "ChatMI Member";
      const row = el("div", { class: "group-row" }, [
        el("div", { class: "avatar", text: getInitials(name) }),
        el("div", { class: "group-row-body" }, [
          el("strong", { text: name }),
          el("span", { class: "muted-xs", text: member.about || member.phoneMasked || "1-to-1 HD Video Call" })
        ]),
        el("button", {
          type: "button",
          class: "call-circle-btn",
          title: `Video call ${name}`,
          text: "📹",
          onclick: () => startDirectChatAndCall(member)
        })
      ]);
      cList.appendChild(row);
    });
  }
}

function renderProfile() {
  const p = state.profile;
  if (!p) return;
  const isAdmin = p.role === "ADMIN" || p.role === "SUPER_ADMIN" ||
    CHATMI_CONFIG.bootstrappedAdminEmails.includes((p.email || "").toLowerCase());
  $("profile-admin-btn").classList.toggle("hidden", !isAdmin);
  $("profile-role-badge").textContent = p.role || "MEMBER";
  $("profile-avatar").textContent = getInitials(p.displayName);
  $("profile-email-display").textContent = p.email || state.user?.email || "";
  $("profile-name").value = p.displayName || "";
  $("profile-country").value = p.countryCode || "+91";
  $("profile-phone").value = p.phoneNumber || "";
  $("profile-about").value = p.about || "";
  $("profile-show-phone").checked = p.showPhoneToMembers !== false;
}

/* ===================== GROUP CHAT & FULL-SCREEN MESSAGE DETAILS ===================== */
function openGroupChat(groupId) {
  clearChatSubscriptions();
  state.activeGroupId = groupId;
  state.replyTarget = null;
  updateReplyBanner();

  const pane = $("chat-pane");
  pane.classList.remove("empty-state-pane");
  pane.classList.add("mobile-open");
  $("chat-empty-placeholder").classList.add("hidden");
  $("chat-active-shell").classList.remove("hidden");

  const mem = state.memberships.find((m) => (m.groupId || m.id) === groupId);
  $("chat-group-name").textContent = mem?.groupName || "Group Chat";
  $("chat-avatar").textContent = getInitials(mem?.groupName || "GR");
  $("chat-group-meta").textContent = `${mem?.memberCount || 1} members`;

  // Subscribe to group doc
  state.chatUnsubs.push(
    onSnapshot(doc(db, "groups", groupId), (snap) => {
      if (snap.exists()) {
        state.activeGroup = { id: snap.id, ...snap.data() };
        $("chat-group-name").textContent = state.activeGroup.name || "Group";
        $("chat-group-meta").textContent = `${state.activeGroup.memberCount || 1} members • Code: ${state.activeGroup.inviteCode || "Private"}`;
      }
    }, () => {})
  );

  // Subscribe to messages (filter by groupId per Firestore Security Rules, with index-free fallback)
  const applyMessagesSnapshot = (snap, sortClientSide = false) => {
    const msgs = snap.docs
      .map((d) => ({ id: d.id, ...d.data() }))
      .filter((m) => !m.deleted);
    if (sortClientSide) {
      msgs.sort((a, b) => {
        const ta = typeof a.createdAt?.toMillis === "function" ? a.createdAt.toMillis() : 0;
        const tb = typeof b.createdAt?.toMillis === "function" ? b.createdAt.toMillis() : 0;
        return ta - tb;
      });
    }
    state.activeMessages = msgs;
    renderChatMessages();
  };

  state.chatUnsubs.push(
    onSnapshot(
      query(collection(db, "groups", groupId, "messages"), where("groupId", "==", groupId), orderBy("createdAt", "asc"), limit(150)),
      (snap) => applyMessagesSnapshot(snap, false),
      () => {
        state.chatUnsubs.push(
          onSnapshot(
            query(collection(db, "groups", groupId, "messages"), where("groupId", "==", groupId), limit(150)),
            (snap2) => applyMessagesSnapshot(snap2, true),
            (err2) => showToast(err2.message || "Unable to load messages")
          )
        );
      }
    )
  );

  // Reset unread badge on membership
  if (state.user && mem && Number(mem.unreadCount || 0) > 0) {
    updateDoc(doc(db, "users", state.user.uid, "memberships", groupId), {
      unreadCount: 0,
      updatedAt: serverTimestamp()
    }).catch(() => {});
  }
}

function renderChatMessages() {
  const stream = $("chat-messages-stream");
  stream.replaceChildren();
  const readSet = getReadSet(state.activeGroupId);
  const myUid = state.user?.uid;

  const list = state.activeMessages.filter((msg) => {
    const isRead = msg.senderId === myUid || readSet.has(msg.id);
    return state.activeChatTab === "unread" ? !isRead : isRead;
  });

  if (list.length === 0) {
    stream.appendChild(el("div", {
      class: "empty-card",
      text: state.activeChatTab === "unread"
        ? "No unread messages in this group. Switch to Read tab to view history."
        : "No messages yet. Write a message below to start the conversation."
    }));
    return;
  }

  list.forEach((msg) => {
    const mine = msg.senderId === myUid;
    const isAnnouncement = msg.contentType === "ANNOUNCEMENT";
    const children = [];
    if (!mine) {
      children.push(el("span", {
        class: "msg-sender",
        text: `${msg.senderName || "Member"}${isAnnouncement ? " • Announcement" : ""}`
      }));
    }
    const replyLabel = msg.replyToSnippet
      ? `${msg.replyToSenderName ? `${msg.replyToSenderName}: ` : ""}${msg.replyToSnippet}`
      : (msg.replyToPreview || "");
    if (replyLabel) {
      children.push(el("div", { class: "msg-reply-ref", text: `↩ ${replyLabel}` }));
    }
    children.push(el("div", { class: "msg-text", text: msg.text || msg.attachmentName || "(Media)" }));
    children.push(el("span", { class: "msg-meta", text: `${formatTime(msg.createdAt)} • ✓✓ ${msg.readCount || 1}` }));

    const bubble = el(
      "article",
      {
        class: `msg-bubble${mine ? " mine" : ""}${isAnnouncement ? " announcement" : ""}`,
        onclick: () => openFullScreenMessageDetails(msg)
      },
      children
    );
    stream.appendChild(bubble);
  });
  stream.scrollTop = stream.scrollHeight;
}

async function openFullScreenMessageDetails(msg) {
  state.selectedDetailMessage = msg;
  if (state.activeGroupId) {
    markLocalMessageRead(state.activeGroupId, msg.id);
    recordFirestoreReadReceipt(state.activeGroupId, msg.id);
  }
  $("detail-avatar").textContent = getInitials(msg.senderName || "U");
  $("detail-sender-name").textContent = msg.senderName || "Member";
  $("detail-timestamp").textContent = formatFullTime(msg.createdAt);
  $("detail-role-pill").textContent = msg.senderRole || "MEMBER";
  $("detail-text").textContent = msg.text || msg.attachmentName || "";
  $("detail-receipts-panel").classList.add("hidden");
  $("msg-detail-overlay").classList.remove("hidden");
  renderChatMessages();
}

async function recordFirestoreReadReceipt(groupId, messageId) {
  if (!state.user || !db) return;
  try {
    const receiptRef = doc(db, "groups", groupId, "messages", messageId, "receipts", state.user.uid);
    const snap = await getDoc(receiptRef);
    if (!snap.exists()) {
      const userName = (state.profile?.displayName || state.user.displayName || "Member").slice(0, 80);
      await setDoc(receiptRef, {
        groupId,
        messageId,
        userId: state.user.uid,
        userName,
        status: "READ",
        readAt: serverTimestamp(),
        downloaded: false,
        progressPercent: 100,
        completed: true,
        updatedAt: serverTimestamp()
      });
    }
  } catch { /* ignore if rules disallow */ }
}

function buildMessagePayload({
  groupId,
  senderRole = "MEMBER",
  text = "",
  isAnnouncement = false,
  replyTarget = null,
  forwardedFromGroup = "",
  memberCount = 1
}) {
  const validRole = ["OWNER", "ADMIN", "MODERATOR", "MEMBER"].includes(senderRole) ? senderRole : "MEMBER";
  const senderName = (state.profile?.displayName || state.user?.displayName || "Member").slice(0, 80);
  const payload = {
    groupId,
    senderId: state.user.uid,
    senderName,
    senderRole: validRole,
    contentType: isAnnouncement ? "ANNOUNCEMENT" : "TEXT",
    text: String(text || "").trim().slice(0, 4000),
    formattedStyle: isAnnouncement ? "URGENT" : "NORMAL",
    pinned: false,
    urgent: Boolean(isAnnouncement),
    deliveredCount: 1,
    readCount: 1,
    downloadCount: 0,
    watchedCount: 0,
    completedWatchCount: 0,
    listenedCount: 0,
    completedListenCount: 0,
    totalMembersSnapshot: Math.min(50000, Math.max(1, Math.round(Number(memberCount) || 1))),
    deleted: false,
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp()
  };
  if (replyTarget?.id) {
    payload.replyToMessageId = String(replyTarget.id).slice(0, 128);
    payload.replyToSenderName = String(replyTarget.senderName || "Member").slice(0, 80);
    payload.replyToSnippet = String(replyTarget.text || "").slice(0, 200);
  }
  if (forwardedFromGroup) {
    payload.forwardedFromGroup = String(forwardedFromGroup).slice(0, 100);
  }
  return payload;
}

function updateReplyBanner() {
  const banner = $("reply-banner");
  if (!state.replyTarget) {
    banner.classList.add("hidden");
    return;
  }
  $("reply-banner-sender").textContent = `Replying to ${state.replyTarget.senderName || "Member"}`;
  $("reply-banner-text").textContent = (state.replyTarget.text || "").slice(0, 80);
  banner.classList.remove("hidden");
}

async function sendCurrentChatMessage(text, isAnnouncement) {
  if (!state.activeGroupId || !state.user) return;
  const clean = text.trim();
  if (!clean) return;
  const mem = state.memberships.find((m) => (m.groupId || m.id) === state.activeGroupId);

  try {
    const msgRef = await addDoc(
      collection(db, "groups", state.activeGroupId, "messages"),
      buildMessagePayload({
        groupId: state.activeGroupId,
        senderRole: mem?.role || "MEMBER",
        text: clean,
        isAnnouncement,
        replyTarget: state.replyTarget,
        memberCount: state.activeGroup?.memberCount || mem?.memberCount || 1
      })
    );
    markLocalMessageRead(state.activeGroupId, msgRef.id);
    await updateDoc(doc(db, "users", state.user.uid, "memberships", state.activeGroupId), {
      lastMessagePreview: clean.slice(0, 120),
      updatedAt: serverTimestamp()
    }).catch(() => {});
    state.replyTarget = null;
    updateReplyBanner();
    state.activeChatTab = "read";
    document.querySelectorAll("[data-chat-tab]").forEach((b) => {
      b.classList.toggle("active", b.dataset.chatTab === "read");
    });
    renderChatMessages();
  } catch (err) {
    showToast(err.message || "Could not send message");
  }
}

/* ===================== GROUP ACTIONS (CREATE, INVITE, DIRECT CHAT) ===================== */
function generateInviteCode() {
  const chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
  let code = "";
  const arr = crypto.getRandomValues(new Uint8Array(8));
  for (let i = 0; i < 8; i++) code += chars[arr[i] % chars.length];
  return code;
}

async function createNewGroup(name, description, rules, maxMembers) {
  const cleanName = name.trim().slice(0, 80);
  if (cleanName.length < 2) {
    showToast("Group name must be at least 2 characters");
    return;
  }
  const cleanDesc = description.trim().slice(0, 400);
  const cleanRules = rules.trim().slice(0, 600);
  const uid = state.user.uid;
  const displayName = (state.profile?.displayName || state.user.displayName || "Owner").slice(0, 80);
  const groupRef = doc(collection(db, "groups"));
  const groupId = groupRef.id;
  const inviteCode = generateInviteCode();
  const batch = writeBatch(db);

  batch.set(groupRef, {
    name: cleanName,
    description: cleanDesc,
    rulesText: cleanRules,
    category: "Community",
    ownerId: uid,
    ownerName: displayName,
    inviteCode,
    inviteEnabled: true,
    approvalRequired: false,
    postingMode: "ALL_MEMBERS",
    allowReplies: true,
    allowDownloads: true,
    memberCount: 1,
    maxMembers: Math.min(50000, Math.max(10, Math.round(Number(maxMembers) || 20000))),
    messageCount: 0,
    announcementCount: 0,
    documentCount: 0,
    mediaCount: 0,
    discoverable: false,
    status: "ACTIVE",
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp()
  });

  batch.set(doc(db, "groups", groupId, "members", uid), {
    groupId,
    userId: uid,
    displayName,
    role: "OWNER",
    status: "ACTIVE",
    muted: false,
    joinedAt: serverTimestamp(),
    updatedAt: serverTimestamp()
  });

  batch.set(doc(db, "users", uid, "memberships", groupId), {
    groupId,
    userId: uid,
    groupName: cleanName,
    groupDescription: cleanDesc,
    role: "OWNER",
    muted: false,
    urgentOnly: false,
    memberCount: 1,
    unreadCount: 0,
    lastMessagePreview: "Group created",
    joinedAt: serverTimestamp(),
    updatedAt: serverTimestamp()
  });

  batch.set(doc(db, "invite_codes", inviteCode), {
    code: inviteCode,
    groupId,
    groupName: cleanName,
    groupDescription: cleanDesc,
    ownerId: uid,
    enabled: true,
    approvalRequired: false,
    updatedAt: serverTimestamp()
  });

  try {
    await batch.commit();
    closeModal();
    showToast(`Group created! Invite code: ${inviteCode}`);
    openGroupChat(groupId);
  } catch (err) {
    showToast(err.message || "Could not create group");
  }
}

async function joinGroupByInviteCode(rawInput) {
  const cleanCode = String(rawInput || "").trim().replace(/^.*\/join\//i, "").replace(/[^A-Za-z0-9]/g, "").toUpperCase();
  if (cleanCode.length < 4) {
    showToast("Please enter a valid invite code");
    return;
  }
  try {
    const snap = await getDoc(doc(db, "invite_codes", cleanCode));
    if (!snap.exists() || snap.data().enabled === false) {
      showToast("Invalid or disabled invite code");
      return;
    }
    const rec = snap.data();
    const uid = state.user.uid;
    const displayName = (state.profile?.displayName || state.user.displayName || "Member").slice(0, 80);
    const batch = writeBatch(db);
    batch.set(doc(db, "groups", rec.groupId, "members", uid), {
      groupId: rec.groupId,
      userId: uid,
      displayName,
      inviteCodeUsed: cleanCode,
      role: "MEMBER",
      status: "ACTIVE",
      muted: false,
      joinedAt: serverTimestamp(),
      updatedAt: serverTimestamp()
    });
    batch.set(doc(db, "users", uid, "memberships", rec.groupId), {
      groupId: rec.groupId,
      userId: uid,
      groupName: (rec.groupName || "Group").slice(0, 100),
      groupDescription: (rec.groupDescription || "").slice(0, 500),
      role: "MEMBER",
      muted: false,
      urgentOnly: false,
      memberCount: 1,
      unreadCount: 0,
      lastMessagePreview: "Joined via invite code",
      joinedAt: serverTimestamp(),
      updatedAt: serverTimestamp()
    });
    batch.update(doc(db, "groups", rec.groupId), { memberCount: increment(1), updatedAt: serverTimestamp() });
    await batch.commit();
    closeModal();
    showToast(`Joined ${rec.groupName}!`);
    openGroupChat(rec.groupId);
  } catch (err) {
    showToast(err.message || "Could not join group");
  }
}

async function acceptInvitation(inv) {
  const uid = state.user.uid;
  const displayName = (state.profile?.displayName || state.user.displayName || "Member").slice(0, 80);
  const batch = writeBatch(db);
  batch.set(doc(db, "groups", inv.groupId, "members", uid), {
    groupId: inv.groupId,
    userId: uid,
    displayName,
    role: "MEMBER",
    status: "ACTIVE",
    muted: false,
    joinedAt: serverTimestamp(),
    updatedAt: serverTimestamp()
  });
  batch.set(doc(db, "users", uid, "memberships", inv.groupId), {
    groupId: inv.groupId,
    userId: uid,
    groupName: (inv.groupName || "Group").slice(0, 100),
    groupDescription: (inv.groupDescription || "").slice(0, 500),
    role: "MEMBER",
    muted: false,
    urgentOnly: false,
    memberCount: Math.max(1, Number(inv.memberCount) || 1),
    unreadCount: 0,
    lastMessagePreview: "Joined group",
    joinedAt: serverTimestamp(),
    updatedAt: serverTimestamp()
  });
  batch.update(doc(db, "users", uid, "invitations", inv.groupId), { status: "ACCEPTED", updatedAt: serverTimestamp() });
  try {
    await batch.commit();
    showToast(`Joined ${inv.groupName}`);
    openGroupChat(inv.groupId);
  } catch (err) {
    showToast(err.message || "Could not accept invitation");
  }
}

async function declineInvitation(inv) {
  await updateDoc(doc(db, "users", state.user.uid, "invitations", inv.groupId), {
    status: "DECLINED",
    updatedAt: serverTimestamp()
  });
  showToast("Invitation declined");
}

function startDirectChatAndCall(member) {
  const targetId = member.userId || member.id;
  const pair = [state.user.uid, targetId].sort().join("_");
  openHdVideoRoom(`direct_${pair}`, member.displayName || "Direct HD Call");
}

/* ===================== 1080p HD VIDEO CALL ROOM ===================== */
function buildHdRoomUrl(groupId, fullHd) {
  const clean = String(groupId).replace(/[^A-Za-z0-9]/g, "").slice(0, 28) || "Room";
  const res = fullHd ? 1080 : 720;
  return `https://meet.jit.si/ChatmiHD_${clean}#config.resolution=${res}&config.constraints.video.height.ideal=${res}`;
}

async function startCameraPreview() {
  stopCameraPreview();
  if (state.videoCamOff || !navigator.mediaDevices?.getUserMedia) {
    $("video-camera-fallback").classList.remove("hidden");
    return;
  }
  try {
    const stream = await navigator.mediaDevices.getUserMedia({
      video: { width: { ideal: state.videoFullHd ? 1920 : 1280 }, height: { ideal: state.videoFullHd ? 1080 : 720 } },
      audio: true
    });
    state.videoStream = stream;
    $("local-camera-video").srcObject = stream;
    $("video-camera-fallback").classList.add("hidden");
    stream.getAudioTracks().forEach((t) => { t.enabled = !state.videoMicMuted; });
  } catch {
    $("video-fallback-msg").textContent = "Allow camera & microphone permission in your browser for live HD preview";
    $("video-camera-fallback").classList.remove("hidden");
  }
}

function stopCameraPreview() {
  if (state.videoStream) {
    state.videoStream.getTracks().forEach((t) => t.stop());
    state.videoStream = null;
  }
  $("local-camera-video").srcObject = null;
}

function openHdVideoRoom(roomId, title) {
  state.videoSeconds = 0;
  state.videoFullHd = true;
  state.videoMicMuted = false;
  state.videoCamOff = false;
  state.videoRoomUrl = buildHdRoomUrl(roomId, true);

  $("video-room-title").textContent = title;
  $("video-res-badge").textContent = "1080p HD";
  $("video-res-toggle").textContent = "1080p";
  $("video-join-live-link").href = state.videoRoomUrl;
  $("video-timer-badge").textContent = "🔒 00:00";
  $("call-mic-btn").classList.remove("off");
  $("call-cam-btn").classList.remove("off");
  $("video-room-overlay").classList.remove("hidden");

  clearInterval(state.videoTimer);
  state.videoTimer = setInterval(() => {
    state.videoSeconds += 1;
    const m = String(Math.floor(state.videoSeconds / 60)).padStart(2, "0");
    const s = String(state.videoSeconds % 60).padStart(2, "0");
    $("video-timer-badge").textContent = `🔒 ${m}:${s}`;
  }, 1000);

  startCameraPreview();
}

function closeHdVideoRoom() {
  clearInterval(state.videoTimer);
  stopCameraPreview();
  $("video-room-overlay").classList.add("hidden");
}

/* ===================== MODAL SHEETS ===================== */
function openModal(title, contentNodes) {
  $("modal-title").textContent = title;
  const body = $("modal-body");
  body.replaceChildren(...contentNodes);
  $("modal-backdrop").classList.remove("hidden");
}

function closeModal() {
  $("modal-backdrop").classList.add("hidden");
}

function openToolsSheet() {
  const unreadAlerts = state.notifications.filter((n) => !n.read).length;
  openModal(state.lang === "hi" ? "चैटमी टूल्स और शॉर्टकट" : "ChatMI Tools & Shortcuts", [
    el("button", { class: "list-action-row", onclick: () => { closeModal(); openCreateGroupModal(); } }, [
      el("span", { text: "＋ Create Group (Up to 20,000 members)" }), el("span", { text: "›" })
    ]),
    el("button", { class: "list-action-row", onclick: () => { closeModal(); openJoinByCodeModal(); } }, [
      el("span", { text: "🔗 Join via Invite Code / Link" }), el("span", { text: "›" })
    ]),
    el("button", { class: "list-action-row", onclick: () => { closeModal(); openContactsModal(); } }, [
      el("span", { text: "📇 Contact List • Chat & Video Call" }), el("span", { text: "›" })
    ]),
    el("button", { class: "list-action-row", onclick: () => { closeModal(); openBulkMessageModal(); } }, [
      el("span", { text: "📢 Bulk Message (Up to 200 Contacts)" }), el("span", { text: "›" })
    ]),
    el("button", { class: "list-action-row", onclick: () => { closeModal(); openAlertsModal(); } }, [
      el("span", { text: `🔔 Alerts & Notifications${unreadAlerts > 0 ? ` (${unreadAlerts} new)` : ""}` }),
      el("span", { text: "›" })
    ])
  ]);
}

function openCreateGroupModal() {
  const nameIn = el("input", { type: "text", placeholder: "e.g., Community Updates", maxlength: "80", required: "" });
  const descIn = el("textarea", { rows: "2", placeholder: "What is this private group about?", maxlength: "400" });
  const rulesIn = el("textarea", { rows: "2", placeholder: "Be respectful, no spam.", maxlength: "600" });
  const maxIn = el("input", { type: "number", value: "20000", min: "10", max: "20000" });

  const form = el("form", {
    class: "stack-md",
    onsubmit: (e) => {
      e.preventDefault();
      if (!nameIn.value.trim()) { showToast("Group name is required"); return; }
      createNewGroup(nameIn.value, descIn.value, rulesIn.value, maxIn.value);
    }
  }, [
    el("label", { class: "field" }, [el("span", { text: "Group Name *" }), nameIn]),
    el("label", { class: "field" }, [el("span", { text: "Description" }), descIn]),
    el("label", { class: "field" }, [el("span", { text: "Group Rules" }), rulesIn]),
    el("label", { class: "field" }, [el("span", { text: "Max Members (Up to 20,000)" }), maxIn]),
    el("button", { type: "submit", class: "btn-primary full-btn", text: "Create Private Group" })
  ]);
  openModal("Create Private Group", [form]);
}

function openJoinByCodeModal() {
  const codeIn = el("input", { type: "text", placeholder: "Enter 8-character invite code or link" });
  const form = el("form", {
    class: "stack-md",
    onsubmit: (e) => {
      e.preventDefault();
      joinGroupByInviteCode(codeIn.value);
    }
  }, [
    el("p", { class: "muted-xs", text: "Paste an invite code or chatmi.in/join/CODE link." }),
    el("label", { class: "field" }, [el("span", { text: "Invite Code / Link" }), codeIn]),
    el("button", { type: "submit", class: "btn-primary full-btn", text: "Join Group" })
  ]);
  openModal("Join via Invite Code", [form]);
}

function openContactsModal() {
  const nodes = state.directory.length === 0
    ? [el("div", { class: "empty-card", text: "No members found in directory yet." })]
    : state.directory.map((m) => {
      const name = m.displayName || "ChatMI Member";
      return el("div", { class: "group-row" }, [
        el("div", { class: "avatar", text: getInitials(name) }),
        el("div", { class: "group-row-body" }, [
          el("strong", { text: name }),
          el("span", { class: "muted-xs", text: m.about || m.phoneMasked || "ChatMI Member" })
        ]),
        el("button", {
          type: "button",
          class: "btn-tonal sm-btn",
          text: "📹 Call",
          onclick: () => { closeModal(); startDirectChatAndCall(m); }
        })
      ]);
    });
  openModal(`Member Contacts (${state.directory.length})`, nodes);
}

function openBulkMessageModal() {
  const msgIn = el("textarea", { rows: "3", placeholder: "Write a message to broadcast to selected groups (up to 200)...", maxlength: "2000" });
  const selected = new Set();
  const list = el("div", { class: "stack-xs" }, state.memberships.slice(0, 200).map((m) => {
    const id = m.groupId || m.id;
    const cb = el("input", { type: "checkbox", onchange: () => { if (cb.checked) selected.add(id); else selected.delete(id); } });
    return el("label", { class: "checkbox-row card-box" }, [cb, el("span", { text: m.groupName || "Group" })]);
  }));

  const sendBtn = el("button", {
    type: "button",
    class: "btn-primary full-btn",
    text: "Send Bulk Broadcast",
    onclick: async () => {
      const txt = msgIn.value.trim();
      if (!txt || selected.size === 0) { showToast("Select at least 1 group and enter a message"); return; }
      let sent = 0;
      for (const gId of selected) {
        const mem = state.memberships.find((m) => (m.groupId || m.id) === gId);
        try {
          await addDoc(
            collection(db, "groups", gId, "messages"),
            buildMessagePayload({
              groupId: gId,
              senderRole: mem?.role || "MEMBER",
              text: txt,
              memberCount: mem?.memberCount || 1
            })
          );
          sent += 1;
        } catch {}
      }
      closeModal();
      showToast(`Broadcast delivered to ${sent}/${selected.size} groups`);
    }
  });
  openModal("Bulk Broadcast (Up to 200)", [msgIn, list, sendBtn]);
}

function openAlertsModal() {
  const nodes = state.notifications.length === 0
    ? [el("div", { class: "empty-card", text: "You're all caught up! No new alerts." })]
    : state.notifications.map((n) => el("div", { class: "card-box stack-xs" }, [
      el("strong", { text: n.title || "Notification" }),
      el("p", { class: "muted-xs", text: n.body || "" })
    ]));
  openModal("Alerts & Notifications", nodes);
}

function openAdminDashboardModal() {
  const urlIn = el("input", {
    type: "url",
    value: state.platformConfig.updateUrl || CHATMI_CONFIG.androidApkDownloadUrl || "",
    placeholder: "https://.../ChatMI.apk"
  });
  const verCodeIn = el("input", { type: "number", value: String(state.platformConfig.latestVersionCode || 2) });
  const verNameIn = el("input", { type: "text", value: state.platformConfig.latestVersionName || "1.1" });
  const notesIn = el("textarea", { rows: "2", value: state.platformConfig.updateNotes || "New ChatMI mobile update available." });

  const form = el("form", {
    class: "stack-md",
    onsubmit: async (e) => {
      e.preventDefault();
      const cleanUrl = urlIn.value.trim();
      if (cleanUrl && !cleanUrl.startsWith("https://")) {
        showToast("Download URL must start with https://");
        return;
      }
      try {
        await setDoc(doc(db, "platform_config", "settings"), {
          maxFileSizeMb: Math.min(2048, Math.max(1, Math.round(Number(state.platformConfig.maxFileSizeMb) || 25))),
          maxGroupMembers: Math.min(50000, Math.max(10, Math.round(Number(state.platformConfig.maxGroupMembers) || 20000))),
          notificationBatchWindowSec: Math.min(3600, Math.max(1, Math.round(Number(state.platformConfig.notificationBatchWindowSec) || 10))),
          allowPublicGroupCreation: state.platformConfig.allowPublicGroupCreation ?? true,
          latestVersionCode: Math.min(999999, Math.max(1, Math.round(Number(verCodeIn.value) || 2))),
          latestVersionName: (verNameIn.value.trim() || "1.1").slice(0, 32),
          updateTitle: "ChatMI Mobile Update",
          updateNotes: notesIn.value.trim().slice(0, 1000),
          updateUrl: cleanUrl.slice(0, 1000),
          forceUpdate: Boolean(state.platformConfig.forceUpdate),
          autoUpdateEnabled: state.platformConfig.autoUpdateEnabled ?? true,
          updatePublishedAt: serverTimestamp(),
          updatedBy: state.user.uid,
          updatedAt: serverTimestamp()
        }, { merge: true });
        showToast("Update & APK link published live!");
        closeModal();
      } catch (err) {
        showToast(err.message || "Admin write failed");
      }
    }
  }, [
    el("div", { class: "card-box row-between" }, [
      el("span", { text: `Joined Groups: ${state.memberships.length}` }),
      el("span", { text: `Directory Members: ${state.directory.length + 1}` })
    ]),
    el("h4", { text: "Publish Android APK / App Update Link" }),
    el("div", { class: "row-gap" }, [
      el("label", { class: "field flex-1" }, [el("span", { text: "Version Code" }), verCodeIn]),
      el("label", { class: "field flex-1" }, [el("span", { text: "Version Name" }), verNameIn])
    ]),
    el("label", { class: "field" }, [el("span", { text: "HTTPS APK / Play Store Download URL" }), urlIn]),
    el("label", { class: "field" }, [el("span", { text: "What's New" }), notesIn]),
    el("button", { type: "submit", class: "btn-primary full-btn", text: "Publish Update & Homepage Download Link" })
  ]);
  openModal("Admin Dashboard", [form]);
}

function openLegalModal(type) {
  const hi = state.lang === "hi";
  if (type === "privacy") {
    openModal(hi ? "ChatMI प्राइवेसी पॉलिसी (chatmi.in)" : "ChatMI Privacy Policy (chatmi.in)", [
      el("p", { text: "ChatMI (chatmi.in) collects only the account profile, private group messages, and settings required to deliver secure real-time group messaging and HD video calling." }),
      el("p", { text: "All private groups are invite-only and protected by Cloud Firestore Zero-Trust Security Rules. We never sell your phone number, contacts, or messages to third parties." }),
      el("p", { class: "muted-xs", text: "Contact: support@chatmi.in • Domain: https://chatmi.in" })
    ]);
  } else {
    openModal(
      hi ? "ChatMI — संपूर्ण नियम एवं शर्तें (v2.0)" : "ChatMI — Complete Terms & Conditions (v2.0)",
      [
        el("p", { class: "muted-xs", text: hi ? "प्रभावी तिथि: नवंबर 2026 • chatmi.in" : "Effective Date: November 2026 • chatmi.in" }),
        ...TERMS_CLAUSES.map((c) =>
          el("div", { class: "terms-clause-card" }, [
            el("h3", { text: `${c.number}. ${hi ? c.titleHi : c.titleEn}` }),
            el("p", { text: hi ? c.bodyHi : c.bodyEn })
          ])
        )
      ]
    );
  }
}

/* ===================== TAB SWITCHING & SPA ROUTING ===================== */
const VALID_TABS = new Set(["home", "groups", "messages", "video", "profile"]);
const PENDING_JOIN_CODE_KEY = "chatmi_pending_join_code_v1";

function switchTab(tab, syncUrl = true) {
  const safeTab = VALID_TABS.has(tab) ? tab : "messages";
  state.activeTab = safeTab;
  document.querySelectorAll(".tab-panel").forEach((p) => p.classList.add("hidden"));
  $(`tab-${safeTab}`).classList.remove("hidden");
  document.querySelectorAll(".nav-item").forEach((b) => {
    b.classList.toggle("active", b.dataset.tab === safeTab);
  });
  if (syncUrl && state.user) {
    const targetPath = safeTab === "messages" ? "/" : `/${safeTab}`;
    if (window.location.pathname !== targetPath) {
      window.history.pushState({ tab: safeTab }, "", targetPath);
    }
  }
}

function parseRoutePath(pathname) {
  const clean = String(pathname || "/").replace(/\/+$/, "") || "/";
  const joinMatch = clean.match(/^\/join\/([A-Za-z0-9]{4,32})$/i);
  if (joinMatch) return { type: "join", code: joinMatch[1].toUpperCase() };
  if (clean === "/") return { type: "root" };
  const slug = clean.slice(1).toLowerCase();
  if (VALID_TABS.has(slug)) return { type: "tab", tab: slug };
  if (slug === "privacy" || slug === "terms") return { type: "legal", legal: slug };
  if (slug === "login" || slug === "signin" || slug === "signup" || slug === "register") {
    return { type: "auth", mode: slug === "signup" || slug === "register" ? "signup" : "signin" };
  }
  return { type: "notfound" };
}

function setAuthMode(mode) {
  document.querySelectorAll("[data-auth-mode]").forEach((b) => {
    const active = b.dataset.authMode === mode;
    b.classList.toggle("active", active);
    b.setAttribute("aria-selected", String(active));
  });
  $("form-signin").classList.toggle("hidden", mode !== "signin");
  $("form-signup").classList.toggle("hidden", mode !== "signup");
  $("form-forgot").classList.toggle("hidden", mode !== "forgot");
}

function applyInitialRoutePreAuth() {
  const route = parseRoutePath(window.location.pathname);
  if (route.type === "join") {
    try { sessionStorage.setItem(PENDING_JOIN_CODE_KEY, route.code); } catch {}
    showToast(
      state.lang === "hi"
        ? `ग्रुप कोड ${route.code} से जुड़ने के लिए साइन इन करें।`
        : `Sign in to join group invite code ${route.code}.`
    );
  } else if (route.type === "legal") {
    openLegalModal(route.legal);
  } else if (route.type === "auth") {
    setAuthMode(route.mode);
  } else if (route.type === "notfound") {
    window.history.replaceState({}, "", "/");
  }
}

/* ===================== EVENT WIRING ===================== */
function bindEvents() {
  // Language buttons (Auth & Profile)
  document.querySelectorAll("[data-lang]").forEach((b) => {
    b.addEventListener("click", () => applyLanguage(b.dataset.lang));
  });
  document.querySelectorAll(".app-lang-choice").forEach((b) => {
    b.addEventListener("click", () => applyLanguage(b.dataset.appLang));
  });
  document.querySelectorAll(".theme-choice").forEach((b) => {
    b.addEventListener("click", () => applyTheme(b.dataset.themeChoice));
  });
  document.querySelectorAll(".wall-choice").forEach((b) => {
    b.addEventListener("click", () => applyWallpaper(b.dataset.wall));
  });

  // Legal modal triggers
  document.querySelectorAll(".open-privacy-btn").forEach((b) => b.addEventListener("click", () => openLegalModal("privacy")));
  document.querySelectorAll(".open-terms-btn").forEach((b) => b.addEventListener("click", () => openLegalModal("terms")));
  $("modal-close-btn").addEventListener("click", closeModal);
  $("modal-backdrop").addEventListener("click", (e) => { if (e.target === $("modal-backdrop")) closeModal(); });

  // Auth mode switcher
  document.querySelectorAll("[data-auth-mode]").forEach((btn) => {
    btn.addEventListener("click", () => setAuthMode(btn.dataset.authMode));
  });

  // 6-digit numeric PIN input filtering + counter + eye toggle
  [
    ["signin-pin", "signin-pin-count"],
    ["signup-pin", "signup-pin-count"],
    ["forgot-pin", "forgot-pin-count"]
  ].forEach(([inId, countId]) => {
    const input = $(inId);
    input.addEventListener("input", () => {
      input.value = input.value.replace(/\D/g, "").slice(0, 6);
      $(countId).textContent = `${input.value.length}/6 digits (numbers 0–9 only)`;
    });
  });

  document.querySelectorAll(".toggle-pin").forEach((btn) => {
    btn.addEventListener("click", () => {
      const target = $(btn.dataset.target);
      target.type = target.type === "password" ? "text" : "password";
    });
  });

  // SIGN UP SUBMIT (ONLY Email/Mobile + 6-digit numeric PIN + Google Verification)
  $("form-signup").addEventListener("submit", async (e) => {
    e.preventDefault();
    const status = $("signup-status");
    const submitBtn = $("signup-submit-btn");
    setBanner(status, "", "");
    if (!requireFirebaseConfigured(status)) return;
    const resolved = resolveAuthIdentifier($("signup-identifier").value);
    const pin = $("signup-pin").value;
    if (!resolved) {
      setBanner(
        status,
        "error",
        state.lang === "hi"
          ? "कृपया मान्य ईमेल आईडी या 10 अंकों का मोबाइल नंबर दर्ज करें।"
          : "Please enter a valid Email ID or 10-digit Mobile Number."
      );
      return;
    }
    if (!isValidSixDigitPin(pin)) {
      setBanner(
        status,
        "error",
        state.lang === "hi"
          ? "कृपया ठीक 6 अंकों का संख्यात्मक पासवर्ड (0–9) दर्ज करें।"
          : "Please enter an exact 6-digit numeric password (0–9)."
      );
      return;
    }
    if (!$("signup-terms").checked) {
      $("signup-terms").checked = true;
    }

    const pendingMeta = {
      displayName: resolved.defaultName,
      phone: resolved.phone,
      pinKey: resolved.key,
      pin
    };
    state.pendingSignUp = { displayName: resolved.defaultName, phone: resolved.phone };
    setButtonBusy(submitBtn, true, state.lang === "hi" ? "खाता बन रहा है..." : "Creating Account...");
    try {
      const user = await performGooglePopup(pendingMeta, !resolved.isPhone && resolved.key.includes("@") ? resolved.key : "");
      if (user) {
        await savePinAccount(resolved.key, pin, user.email || "");
        showToast(state.lang === "hi" ? "ChatMI खाता सफलतापूर्वक बन गया!" : "Account created on ChatMI!");
      }
    } catch (err) {
      state.pendingSignUp = null;
      setBanner(status, "error", formatWebAuthError(err));
    } finally {
      setButtonBusy(submitBtn, false);
    }
  });

  // SIGN IN SUBMIT
  $("form-signin").addEventListener("submit", async (e) => {
    e.preventDefault();
    const status = $("signin-status");
    const submitBtn = $("signin-submit-btn");
    setBanner(status, "", "");
    if (!requireFirebaseConfigured(status)) return;
    const resolved = resolveAuthIdentifier($("signin-identifier").value);
    const pin = $("signin-pin").value;
    if (!resolved) {
      setBanner(status, "error", state.lang === "hi" ? "कृपया मान्य ईमेल आईडी या 10 अंकों का मोबाइल नंबर दर्ज करें।" : "Please enter a valid Email ID or 10-digit Mobile Number.");
      return;
    }
    if (!isValidSixDigitPin(pin)) {
      setBanner(status, "error", state.lang === "hi" ? "कृपया अपना 6 अंकों का संख्यात्मक पासवर्ड दर्ज करें।" : "Please enter your 6-digit numeric password.");
      return;
    }
    if (!(await hasPinAccount(resolved.key))) {
      setBanner(status, "error", state.lang === "hi" ? "इस ब्राउज़र पर अभी खाता पंजीकृत नहीं है। 'नया खाता बनाएँ' या Google से लॉगिन चुनें।" : "No account registered on this browser yet. Tap Create Account or Continue with Google.");
      return;
    }
    if (!(await verifyPinAccount(resolved.key, pin))) {
      setBanner(status, "error", state.lang === "hi" ? "ईमेल/मोबाइल नंबर या 6 अंकों का पासवर्ड गलत है।" : "Incorrect Email/Mobile or 6-digit password. Tap Forgot Password to reset.");
      return;
    }
    setButtonBusy(submitBtn, true, state.lang === "hi" ? "लॉगिन हो रहा है..." : "Signing In...");
    try {
      await performGooglePopup(null, !resolved.isPhone && resolved.key.includes("@") ? resolved.key : "");
    } catch (err) {
      setBanner(status, "error", formatWebAuthError(err));
    } finally {
      setButtonBusy(submitBtn, false);
    }
  });

  // FORGOT PASSWORD SUBMIT
  $("form-forgot").addEventListener("submit", async (e) => {
    e.preventDefault();
    const status = $("forgot-status");
    const submitBtn = $("forgot-submit-btn");
    setBanner(status, "", "");
    if (!requireFirebaseConfigured(status)) return;
    const resolved = resolveAuthIdentifier($("forgot-identifier").value);
    const newPin = $("forgot-pin").value;
    if (!resolved) { setBanner(status, "error", "Enter your registered Email ID or 10-digit Mobile Number."); return; }
    if (!isValidSixDigitPin(newPin)) { setBanner(status, "error", "Enter a new exact 6-digit numeric password (0–9)."); return; }
    setButtonBusy(submitBtn, true, state.lang === "hi" ? "सत्यापित हो रहा है..." : "Verifying...");
    try {
      const user = await performGooglePopup({ pinKey: resolved.key, pin: newPin }, !resolved.isPhone && resolved.key.includes("@") ? resolved.key : "");
      if (user) {
        await savePinAccount(resolved.key, newPin, user.email || "");
        setBanner(status, "success", "New 6-digit password saved! Signed in.");
      }
    } catch (err) {
      setBanner(status, "error", formatWebAuthError(err));
    } finally {
      setButtonBusy(submitBtn, false);
    }
  });

  // Direct Google Sign-In / Sign-Up buttons
  [$("google-signin-btn"), $("google-signup-btn")].forEach((btn) => {
    btn.addEventListener("click", async () => {
      const isSignUpBtn = btn.id === "google-signup-btn";
      const status = isSignUpBtn ? $("signup-status") : $("signin-status");
      setBanner(status, "", "");
      if (!requireFirebaseConfigured(status)) return;
      let pendingMeta = null;
      if (isSignUpBtn) {
        if (!$("signup-terms").checked) $("signup-terms").checked = true;
        const optResolved = resolveAuthIdentifier($("signup-identifier").value);
        const optPin = $("signup-pin").value;
        if (optResolved) {
          state.pendingSignUp = { displayName: optResolved.defaultName, phone: optResolved.phone };
          pendingMeta = {
            displayName: optResolved.defaultName,
            phone: optResolved.phone,
            pinKey: isValidSixDigitPin(optPin) ? optResolved.key : null,
            pin: isValidSixDigitPin(optPin) ? optPin : null
          };
        }
      }
      setButtonBusy(btn, true, state.lang === "hi" ? "Google से जुड़ रहा है..." : "Connecting with Google...");
      try {
        const user = await performGooglePopup(pendingMeta);
        if (user && pendingMeta?.pinKey && pendingMeta?.pin) {
          await savePinAccount(pendingMeta.pinKey, pendingMeta.pin, user.email || "");
        }
      } catch (err) {
        state.pendingSignUp = null;
        setBanner(status, "error", formatWebAuthError(err));
      } finally {
        setButtonBusy(btn, false);
      }
    });
  });

  // Navigation items (Rail + Bottom Bar)
  document.querySelectorAll(".nav-item").forEach((btn) => {
    btn.addEventListener("click", () => switchTab(btn.dataset.tab));
  });

  // Home buttons
  $("home-tools-btn").addEventListener("click", openToolsSheet);
  $("home-search-btn").addEventListener("click", () => {
    switchTab("groups");
    $("groups-search-wrap").classList.remove("hidden");
    $("groups-search-input").focus();
  });

  // Groups buttons
  $("groups-search-toggle").addEventListener("click", () => {
    $("groups-search-wrap").classList.toggle("hidden");
    if (!$("groups-search-wrap").classList.contains("hidden")) $("groups-search-input").focus();
  });
  $("groups-search-input").addEventListener("input", renderGroups);
  $("groups-join-btn").addEventListener("click", openJoinByCodeModal);
  $("groups-contacts-btn").addEventListener("click", openContactsModal);
  $("groups-fab-create").addEventListener("click", openCreateGroupModal);

  // Messages buttons
  $("msg-search-toggle").addEventListener("click", () => {
    $("msg-search-wrap").classList.toggle("hidden");
    if (!$("msg-search-wrap").classList.contains("hidden")) $("msg-search-input").focus();
  });
  $("msg-search-input").addEventListener("input", renderMessagesList);
  $("msg-qr-btn").addEventListener("click", openJoinByCodeModal);
  $("msg-contacts-btn").addEventListener("click", openContactsModal);
  $("msg-bulk-btn").addEventListener("click", openBulkMessageModal);
  $("msg-fab-create").addEventListener("click", openCreateGroupModal);
  document.querySelectorAll("[data-msg-filter]").forEach((b) => {
    b.addEventListener("click", () => {
      state.msgFilter = b.dataset.msgFilter;
      document.querySelectorAll("[data-msg-filter]").forEach((x) => x.classList.toggle("active", x === b));
      renderMessagesList();
    });
  });

  // Chat pane buttons
  $("chat-back-btn").addEventListener("click", () => $("chat-pane").classList.remove("mobile-open"));
  $("chat-video-btn").addEventListener("click", () => {
    if (state.activeGroupId) openHdVideoRoom(state.activeGroupId, state.activeGroup?.name || "Group HD Call");
  });
  $("chat-invite-btn").addEventListener("click", () => {
    const code = state.activeGroup?.inviteCode;
    if (!code) { showToast("Invite code unavailable"); return; }
    const link = `${CHATMI_CONFIG.domain}/join/${code}`;
    navigator.clipboard?.writeText(link).catch(() => {});
    showToast(`Invite Code: ${code} (link copied)`);
  });
  document.querySelectorAll("[data-chat-tab]").forEach((b) => {
    b.addEventListener("click", () => {
      state.activeChatTab = b.dataset.chatTab;
      document.querySelectorAll("[data-chat-tab]").forEach((x) => x.classList.toggle("active", x === b));
      renderChatMessages();
    });
  });
  $("reply-banner-close").addEventListener("click", () => { state.replyTarget = null; updateReplyBanner(); });
  $("chat-composer").addEventListener("submit", async (e) => {
    e.preventDefault();
    const input = $("composer-input");
    const txt = input.value;
    if (!txt.trim()) return;
    input.value = "";
    await sendCurrentChatMessage(txt, $("composer-announce").checked);
    $("composer-announce").checked = false;
  });

  // Full-Screen Message Details actions
  $("msg-detail-close").addEventListener("click", () => $("msg-detail-overlay").classList.add("hidden"));
  $("detail-copy-btn").addEventListener("click", () => {
    navigator.clipboard?.writeText(state.selectedDetailMessage?.text || "").catch(() => {});
    showToast("Message copied!");
  });
  $("detail-reply-btn").addEventListener("click", () => {
    state.replyTarget = state.selectedDetailMessage;
    updateReplyBanner();
    $("msg-detail-overlay").classList.add("hidden");
    $("composer-input").focus();
  });
  $("detail-forward-btn").addEventListener("click", () => {
    const msg = state.selectedDetailMessage;
    $("msg-detail-overlay").classList.add("hidden");
    const nodes = state.memberships.map((m) => el("button", {
      type: "button",
      class: "list-action-row",
      onclick: async () => {
        try {
          await addDoc(
            collection(db, "groups", m.groupId || m.id, "messages"),
            buildMessagePayload({
              groupId: m.groupId || m.id,
              senderRole: m.role || "MEMBER",
              text: msg?.text || "",
              forwardedFromGroup: state.activeGroup?.name || "Group",
              memberCount: m.memberCount || 1
            })
          );
          closeModal();
          showToast(`Forwarded to ${m.groupName}`);
        } catch (err) {
          showToast(err.message || "Could not forward message");
        }
      }
    }, [el("span", { text: m.groupName || "Group" }), el("span", { text: "↪" })]));
    openModal("Forward Message To", nodes);
  });
  $("msg-detail-receipts-btn").addEventListener("click", async () => {
    const panel = $("detail-receipts-panel");
    const list = $("detail-receipts-list");
    panel.classList.toggle("hidden");
    if (panel.classList.contains("hidden") || !state.selectedDetailMessage || !state.activeGroupId) return;
    list.replaceChildren(el("span", { class: "muted-xs", text: "Loading receipts..." }));
    try {
      const snap = await getDocs(
        query(
          collection(db, "groups", state.activeGroupId, "messages", state.selectedDetailMessage.id, "receipts"),
          where("groupId", "==", state.activeGroupId),
          where("messageId", "==", state.selectedDetailMessage.id),
          limit(100)
        )
      );
      list.replaceChildren();
      if (snap.empty) {
        list.appendChild(el("span", { class: "muted-xs", text: "No receipts recorded yet." }));
      } else {
        snap.docs.forEach((d) => {
          const r = d.data();
          list.appendChild(el("div", { class: "row-between" }, [
            el("span", { text: `✓✓ ${r.userName || r.displayName || "Member"}` }),
            el("span", { class: "muted-xs", text: formatFullTime(r.readAt || r.updatedAt) })
          ]));
        });
      }
    } catch {
      list.replaceChildren(el("span", { class: "muted-xs", text: "Read receipts unavailable." }));
    }
  });

  // Video Hub & Call Room controls
  $("video-search-toggle").addEventListener("click", () => {
    $("video-search-wrap").classList.toggle("hidden");
    if (!$("video-search-wrap").classList.contains("hidden")) $("video-search-input").focus();
  });
  $("video-search-input").addEventListener("input", renderVideoHub);
  $("video-contacts-btn").addEventListener("click", openContactsModal);
  $("video-instant-btn").addEventListener("click", () => {
    const roomId = `Instant_${(state.user?.uid || "web").slice(0, 10)}_${Date.now().toString().slice(-5)}`;
    openHdVideoRoom(roomId, `${state.profile?.displayName || "My"}'s HD Call`);
  });
  $("video-join-btn").addEventListener("click", () => {
    const input = el("input", { type: "text", placeholder: "Paste HD call link or room code" });
    openModal("Join HD Video Call", [
      el("form", {
        class: "stack-md",
        onsubmit: (e) => {
          e.preventDefault();
          const v = input.value.trim();
          closeModal();
          if (v.startsWith("https://")) window.open(v, "_blank", "noopener,noreferrer");
          else if (v) openHdVideoRoom(v, `Room ${v}`);
        }
      }, [input, el("button", { type: "submit", class: "btn-primary full-btn", text: "Join Room" })])
    ]);
  });
  document.querySelectorAll("[data-video-filter]").forEach((b) => {
    b.addEventListener("click", () => {
      state.videoFilter = b.dataset.videoFilter;
      document.querySelectorAll("[data-video-filter]").forEach((x) => x.classList.toggle("active", x === b));
      renderVideoHub();
    });
  });
  $("video-res-toggle").addEventListener("click", () => {
    state.videoFullHd = !state.videoFullHd;
    $("video-res-badge").textContent = state.videoFullHd ? "1080p HD" : "720p HD";
    $("video-res-toggle").textContent = state.videoFullHd ? "1080p" : "720p";
    startCameraPreview();
  });
  $("video-copy-link-btn").addEventListener("click", () => {
    navigator.clipboard?.writeText(state.videoRoomUrl).catch(() => {});
    showToast("HD Video Call link copied!");
  });
  $("call-mic-btn").addEventListener("click", () => {
    state.videoMicMuted = !state.videoMicMuted;
    $("call-mic-btn").classList.toggle("off", state.videoMicMuted);
    state.videoStream?.getAudioTracks().forEach((t) => { t.enabled = !state.videoMicMuted; });
  });
  $("call-cam-btn").addEventListener("click", () => {
    state.videoCamOff = !state.videoCamOff;
    $("call-cam-btn").classList.toggle("off", state.videoCamOff);
    startCameraPreview();
  });
  $("call-end-btn").addEventListener("click", closeHdVideoRoom);

  // Profile Form & Controls
  $("profile-form").addEventListener("submit", async (e) => {
    e.preventDefault();
    if (!state.user) return;
    const displayName = $("profile-name").value.trim().slice(0, 80);
    const countryCode = $("profile-country").value.trim().slice(0, 8) || "+91";
    const phoneNumber = $("profile-phone").value.replace(/\D/g, "").slice(0, 15);
    const about = $("profile-about").value.trim().slice(0, 300);
    const showPhoneToMembers = $("profile-show-phone").checked;
    if (!displayName) { showToast("Display name cannot be empty"); return; }

    try {
      const batch = writeBatch(db);
      batch.update(doc(db, "users", state.user.uid), {
        displayName, countryCode, phoneNumber, about, showPhoneToMembers, updatedAt: serverTimestamp()
      });
      batch.update(doc(db, "public_profiles", state.user.uid), {
        displayName,
        about,
        phoneMasked: showPhoneToMembers && phoneNumber.length >= 4 ? `${countryCode} ${phoneNumber}` : "",
        updatedAt: serverTimestamp()
      });
      await batch.commit();
      showToast("Profile updated!");
    } catch (err) {
      showToast(err.message || "Could not save profile");
    }
  });
  $("profile-admin-btn").addEventListener("click", openAdminDashboardModal);
  $("profile-alerts-btn").addEventListener("click", openAlertsModal);
  $("profile-signout-btn").addEventListener("click", async () => {
    clearSubscriptions();
    if (auth) await signOut(auth);
  });
}

/* ===================== BOOTSTRAP & SPA ROUTER ===================== */
applyTheme(state.theme);
applyWallpaper(state.wallpaper);
applyLanguage(state.lang);
renderAndroidDownloadBanner();
bindEvents();
applyInitialRoutePreAuth();

window.addEventListener("popstate", () => {
  const route = parseRoutePath(window.location.pathname);
  if (route.type === "legal") {
    openLegalModal(route.legal);
    return;
  }
  if (!state.user) {
    if (route.type === "auth") setAuthMode(route.mode);
    return;
  }
  if (route.type === "tab") {
    switchTab(route.tab, false);
  } else if (route.type === "join") {
    window.history.replaceState({}, "", "/");
    joinGroupByInviteCode(route.code);
  } else {
    switchTab("messages", false);
  }
});

if (auth) {
  getRedirectResult(auth)
    .then(async (res) => {
      const raw = sessionStorage.getItem(PENDING_REDIRECT_KEY);
      sessionStorage.removeItem(PENDING_REDIRECT_KEY);
      if (res?.user && raw) {
        try {
          const meta = JSON.parse(raw);
          if (meta.displayName || meta.phone) {
            state.pendingSignUp = { displayName: meta.displayName, phone: meta.phone };
          }
          if (meta.pinKey && meta.pin) {
            await savePinAccount(meta.pinKey, meta.pin, res.user.email || "");
          }
        } catch {}
      }
    })
    .catch((err) => {
      sessionStorage.removeItem(PENDING_REDIRECT_KEY);
      setBanner($("signup-status"), "error", formatWebAuthError(err));
    });

  onAuthStateChanged(auth, async (user) => {
    state.user = user;
    if (!user) {
      clearSubscriptions();
      $("app-shell").classList.add("hidden");
      $("auth-view").classList.remove("hidden");
      return;
    }
    try {
      await ensureUserBootstrap(user);
    } catch (err) {
      showToast(err.message || "Profile sync warning");
    }
    $("auth-view").classList.add("hidden");
    $("app-shell").classList.remove("hidden");

    const route = parseRoutePath(window.location.pathname);
    const initialTab = route.type === "tab" ? route.tab : "messages";
    switchTab(initialTab, false);
    if (route.type === "legal") openLegalModal(route.legal);
    startUserSubscriptions(user.uid);

    // Handle /join/<CODE> deep links (either direct or captured before login)
    let pendingCode = route.type === "join" ? route.code : null;
    try {
      const stored = sessionStorage.getItem(PENDING_JOIN_CODE_KEY);
      if (!pendingCode && stored) pendingCode = stored;
      sessionStorage.removeItem(PENDING_JOIN_CODE_KEY);
    } catch {}
    if (pendingCode) {
      window.history.replaceState({}, "", "/");
      joinGroupByInviteCode(pendingCode);
    } else if (route.type === "notfound" || route.type === "auth") {
      window.history.replaceState({}, "", "/");
    }
  });
}
