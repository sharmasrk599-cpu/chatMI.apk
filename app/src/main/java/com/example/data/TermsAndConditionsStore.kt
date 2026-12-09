package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Context.termsDataStore: DataStore<Preferences> by preferencesDataStore(name = "chatmi_terms_prefs")

data class TermsAcceptanceState(
    val acceptedVersion: String = "",
    val acceptedAtMs: Long = 0L
) {
    val isCurrentVersionAccepted: Boolean
        get() = acceptedVersion == SocialMediaTermsCatalog.CURRENT_VERSION
}

data class TermsClause(
    val number: Int,
    val titleEn: String,
    val bodyEn: String,
    val titleHi: String,
    val bodyHi: String
)

class TermsAndConditionsStore(private val appContext: Context) {
    private object Keys {
        val ACCEPTED_VERSION = stringPreferencesKey("accepted_terms_version")
        val ACCEPTED_AT_MS = longPreferencesKey("accepted_terms_at_ms")
    }

    val acceptanceFlow: Flow<TermsAcceptanceState> = appContext.termsDataStore.data
        .catch { emit(emptyPreferences()) }
        .map { prefs ->
            TermsAcceptanceState(
                acceptedVersion = prefs[Keys.ACCEPTED_VERSION] ?: "",
                acceptedAtMs = prefs[Keys.ACCEPTED_AT_MS] ?: 0L
            )
        }

    suspend fun recordAcceptance() {
        appContext.termsDataStore.edit { prefs ->
            prefs[Keys.ACCEPTED_VERSION] = SocialMediaTermsCatalog.CURRENT_VERSION
            prefs[Keys.ACCEPTED_AT_MS] = System.currentTimeMillis()
        }
    }

    fun formatAcceptedDate(timestampMs: Long): String {
        if (timestampMs <= 0L) return ""
        return SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date(timestampMs))
    }
}

object SocialMediaTermsCatalog {
    const val CURRENT_VERSION = "2.0"
    const val EFFECTIVE_DATE_EN = "November 2026"
    const val EFFECTIVE_DATE_HI = "नवंबर 2026"

    val clauses: List<TermsClause> = listOf(
        TermsClause(
            number = 1,
            titleEn = "Acceptance of Terms & Eligibility",
            bodyEn = "By creating an account, signing in, or using Chatmi (Made in India Social Group & Messaging Platform), you agree to be legally bound by these Terms & Conditions and our Privacy Policy. You must be at least 13 years old (or have verifiable parental/guardian consent as required under India's Digital Personal Data Protection Act) to use Chatmi.",
            titleHi = "नियमों की स्वीकृति और पात्रता",
            bodyHi = "Chatmi (Made in India सोशल ग्रुप और मैसेजिंग ऐप) पर अकाउंट बनाने, साइन-इन करने या इसका उपयोग करने से आप इन नियम व शर्तों और प्राइवेसी पॉलिसी से सहमत होते हैं। ऐप उपयोग करने के लिए आपकी आयु कम से कम 13 वर्ष (या भारतीय DPDP अधिनियम के अनुसार अभिभावक की सहमति) होनी चाहिए।"
        ),
        TermsClause(
            number = 2,
            titleEn = "Account Registration & Security",
            bodyEn = "Chatmi authenticates users securely via Google Sign-In. You are responsible for maintaining the confidentiality of your Google account and device access, providing accurate profile information (display name, optional phone number, and profile photo), and all activity conducted through your account.",
            titleHi = "अकाउंट पंजीकरण और सुरक्षा",
            bodyHi = "Chatmi सुरक्षित Google Sign-In द्वारा उपयोगकर्ताओं को प्रमाणित करता है। अपने Google अकाउंट, डिवाइस सुरक्षा, सही प्रोफ़ाइल जानकारी (नाम, वैकल्पिक मोबाइल नंबर, प्रोफ़ाइल फ़ोटो) और अपने अकाउंट से की जाने वाली सभी गतिविधियों की ज़िम्मेदारी आपकी होगी।"
        ),
        TermsClause(
            number = 3,
            titleEn = "User-Generated Content (UGC) & License",
            bodyEn = "You retain full ownership of all text posts, announcements, images, videos, audio clips, and documents you share on Chatmi. By posting content in a group or direct chat, you grant Chatmi a limited, non-exclusive, revocable license solely to store, transmit, display, and deliver that content to authorized group members.",
            titleHi = "यूज़र कंटेंट (UGC) और अधिकार",
            bodyHi = "Chatmi पर आपके द्वारा साझा की गई सभी पोस्ट, घोषणाएँ, फ़ोटो, वीडियो, ऑडियो और दस्तावेज़ों का स्वामित्व आपके पास ही रहता है। ग्रुप या चैट में कंटेंट पोस्ट करके आप Chatmi को केवल अधिकृत सदस्यों तक उसे सुरक्षित रूप से पहुँचाने और दिखाने की सीमित अनुमति देते हैं।"
        ),
        TermsClause(
            number = 4,
            titleEn = "Community Standards & Zero-Tolerance Policy",
            bodyEn = "Chatmi enforces strict zero tolerance for objectionable content and abusive behavior. You must NOT post, share, or broadcast: (a) hate speech, harassment, bullying, threats, or defamation; (b) pornography, sexually explicit material, or child exploitation (CSAM); (c) fraud, phishing links, malware, spam, or pyramid schemes; (d) fake news inciting violence or unlawful acts; or (e) impersonation of any person or organization.",
            titleHi = "कम्युनिटी गाइडलाइंस और ज़ीरो-टॉलरेंस नीति",
            bodyHi = "Chatmi में आपत्तिजनक सामग्री और दुर्व्यवहार के प्रति सख्त ज़ीरो-टॉलरेंस नीति लागू है। आप निम्न सामग्री पोस्ट या शेयर नहीं कर सकते: (a) नफ़रत फैलाने वाले संदेश, उत्पीड़न, धमकी या मानहानि; (b) अश्लील या अवैध सामग्री; (c) धोखाधड़ी, फ़िशिंग लिंक, मालवेयर या स्पैम; (d) हिंसा भड़काने वाली अफवाहें; या (e) किसी अन्य व्यक्ति/संस्था की नकल।"
        ),
        TermsClause(
            number = 5,
            titleEn = "Private Groups, Invite Codes & QR Access",
            bodyEn = "Groups on Chatmi are private and invite-only. Group Owners and Admins are responsible for managing invite codes, QR codes, posting permissions, member approvals, and enforcing group rules. Sharing private group invite links publicly without admin consent is prohibited.",
            titleHi = "प्राइवेट ग्रुप, इनवाइट कोड और QR एक्सेस",
            bodyHi = "Chatmi के ग्रुप प्राइवेट और इनवाइट-ओनली होते हैं। ग्रुप के एडमिन और ओनर इनवाइट कोड, QR कोड, पोस्टिंग अनुमतियों और सदस्यों के अनुशासन के प्रबंधन के लिए उत्तरदायी हैं। एडमिन की अनुमति के बिना प्राइवेट ग्रुप का इनवाइट लिंक सार्वजनिक रूप से शेयर करना वर्जित है।"
        ),
        TermsClause(
            number = 6,
            titleEn = "HD Video Calling & Audio Conduct",
            bodyEn = "HD Video Calling requires your runtime permission for Camera and Microphone. You agree to behave respectfully during video/audio calls, refrain from recording or broadcasting participants without their explicit consent, and comply with all applicable privacy laws.",
            titleHi = "HD वीडियो कॉलिंग और ऑडियो आचरण",
            bodyHi = "HD वीडियो कॉल के लिए कैमरा और माइक्रोफ़ोन की अनुमति आवश्यक है। वीडियो या ऑडियो कॉल के दौरान सम्मानजनक व्यवहार करना, अन्य प्रतिभागियों की स्पष्ट अनुमति के बिना रिकॉर्डिंग न करना और सभी गोपनीयता कानूनों का पालन करना अनिवार्य है।"
        ),
        TermsClause(
            number = 7,
            titleEn = "Google Drive Backup & Selected Post Deletion",
            bodyEn = "If you connect your Gmail Google Drive, Chatmi stores backups of your posts exclusively in your personal 'Chatmi Posts Backup' folder using the restricted drive.file scope—Chatmi never accesses your other Drive files. Within groups, only explicitly selected posts that you own (or moderate) can be deleted after confirmation.",
            titleHi = "Google Drive बैकअप और सेलेक्टेड पोस्ट डिलीशन",
            bodyHi = "यदि आप अपना Gmail Google Drive कनेक्ट करते हैं, तो Chatmi केवल सीमित drive.file अनुमति के तहत आपके व्यक्तिगत 'Chatmi Posts Backup' फ़ोल्डर में पोस्ट सेव करता है और आपकी अन्य Drive फ़ाइलों तक कभी नहीं पहुँचता। ग्रुप में केवल आपके द्वारा स्पष्ट रूप से चुनी गई (selected) पोस्ट्स ही कन्फर्मेशन के बाद डिलीट होंगी।"
        ),
        TermsClause(
            number = 8,
            titleEn = "Phone Contacts & Invitations Privacy",
            bodyEn = "Access to your phonebook contacts is strictly optional and used on-device to help you find registered Chatmi members, add them to groups, or send SMS/share invitations initiated by you. Your contact list is never sold or shared with third-party advertisers.",
            titleHi = "फ़ोन कॉन्टैक्ट्स और इनविटेशन गोपनीयता",
            bodyHi = "आपके फ़ोन कॉन्टैक्ट्स की अनुमति पूरी तरह वैकल्पिक है और केवल आपके डिवाइस पर Chatmi सदस्यों को खोजने, ग्रुप में जोड़ने या आपकी इच्छा से SMS/लिंक इनवाइट भेजने के लिए उपयोग की जाती है। आपकी कॉन्टैक्ट लिस्ट कभी भी किसी थर्ड-पार्टी विज्ञापनदाता को नहीं बेची जाती।"
        ),
        TermsClause(
            number = 9,
            titleEn = "Intellectual Property Rights",
            bodyEn = "You must only share documents, videos, audio files, and images that you own or have legal permission to distribute. Repeated copyright or trademark infringement will result in content removal and permanent account suspension.",
            titleHi = "बौद्धिक संपदा (कॉपीराइट) अधिकार",
            bodyHi = "कृपया केवल वही दस्तावेज़, वीडियो, ऑडियो और फ़ोटो साझा करें जिनका स्वामित्व या कानूनी अधिकार आपके पास है। कॉपीराइट या ट्रेडमार्क के बार-बार उल्लंघन पर कंटेंट हटाया जाएगा और अकाउंट स्थायी रूप से निलंबित किया जा सकता है।"
        ),
        TermsClause(
            number = 10,
            titleEn = "Content Moderation, Reporting & Blocking",
            bodyEn = "Every member can immediately block abusive users or report any violating post via the in-app Report button. Group Moderators, Group Admins, and Platform Administrators review reports promptly and may remove offending posts, revoke group access, or suspend violating accounts within 24 hours.",
            titleHi = "कंटेंट मॉडरेशन, रिपोर्टिंग और ब्लॉकिंग",
            bodyHi = "प्रत्येक सदस्य इन-ऐप Report बटन से किसी भी आपत्तिजनक पोस्ट की शिकायत कर सकता है और किसी भी यूज़र को तुरंत Block कर सकता है। एडमिन और मॉडरेटर शिकायतों की समीक्षा कर 24 घंटे के भीतर आपत्तिजनक कंटेंट हटाने या अकाउंट निलंबित करने की कार्रवाई कर सकते हैं।"
        ),
        TermsClause(
            number = 11,
            titleEn = "App Updates & Service Changes",
            bodyEn = "To protect security and add features, Chatmi may deliver live update alerts and security improvements. We reserve the right to update these Terms & Conditions with in-app notice; continued use after updates constitutes acceptance.",
            titleHi = "ऐप अपडेट और सेवा परिवर्तन",
            bodyHi = "सुरक्षा और नए फ़ीचर्स के लिए Chatmi लाइव ऐप अपडेट और सुरक्षा सुधार प्रदान कर सकता है। समय-समय पर इन नियम व शर्तों में संशोधन किया जा सकता है जिसकी सूचना ऐप में दी जाएगी।"
        ),
        TermsClause(
            number = 12,
            titleEn = "Account Deletion, Liability & Grievance Redressal (India)",
            bodyEn = "You may permanently delete your Chatmi account and personal profile data at any time via Profile > Delete Account. Chatmi is provided 'as-is' without warranties of uninterrupted availability, and our liability is limited to the maximum extent permitted by law. These Terms are governed by the laws of India and the Information Technology (Intermediary Guidelines) Rules, 2021. Grievance Officer Contact: support@chatmi.app.",
            titleHi = "अकाउंट डिलीशन, दायित्व और शिकायत निवारण (भारत)",
            bodyHi = "आप कभी भी Profile > Delete Account से अपना अकाउंट और व्यक्तिगत डेटा स्थायी रूप से हटा सकते हैं। ये नियम भारत के कानूनों और सूचना प्रौद्योगिकी (मध्यस्थ दिशानिर्देश) नियम, 2021 के अधीन हैं। किसी भी शिकायत या सहायता के लिए Grievance Officer से संपर्क करें: support@chatmi.app।"
        )
    )

    fun buildPlainTextSummary(isHindi: Boolean): String = buildString {
        appendLine(if (isHindi) "Chatmi - सोशल मीडिया नियम एवं शर्तें (v$CURRENT_VERSION)" else "Chatmi - Social Media Terms & Conditions (v$CURRENT_VERSION)")
        appendLine(if (isHindi) "प्रभावी तिथि: $EFFECTIVE_DATE_HI" else "Effective Date: $EFFECTIVE_DATE_EN")
        appendLine("==================================================")
        clauses.forEach { c ->
            appendLine()
            appendLine("${c.number}. ${if (isHindi) c.titleHi else c.titleEn}")
            appendLine(if (isHindi) c.bodyHi else c.bodyEn)
        }
    }
}
