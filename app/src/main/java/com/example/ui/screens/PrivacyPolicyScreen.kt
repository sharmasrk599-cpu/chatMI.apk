package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.ChildCare
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

internal data class PrivacyPolicySection(
    val number: Int,
    val icon: ImageVector,
    val titleEn: String,
    val titleHi: String,
    val bodyEn: String,
    val bodyHi: String
)

object ChatmiPrivacyPolicyCatalog {
    const val APP_BRAND = "ChatMI"
    const val POLICY_VERSION = "1.0"
    const val LAST_UPDATED = "December 2026"
    const val CONTACT_EMAIL = "BIJNOR10@gmail.com"
    const val PUBLIC_PATH = "/privacy-policy"

    internal val sections: List<PrivacyPolicySection> = listOf(
        PrivacyPolicySection(
            number = 1,
            icon = Icons.Default.AccountCircle,
            titleEn = "1. User Account & Mobile Number Privacy",
            titleHi = "1. यूज़र अकाउंट और मोबाइल नंबर की गोपनीयता",
            bodyEn = "ChatMI uses Google Sign-In (via Firebase Authentication) to authenticate your account securely. Your Google email address and optional mobile phone number are stored in private, owner-only profile records separated from the public member directory. Other ChatMI users cannot view your private email address. You control whether your mobile number is visible to group members from your Profile settings—when disabled, your phone number stays hidden or masked.",
            bodyHi = "ChatMI आपके अकाउंट की सुरक्षित पहचान के लिए Google Sign-In (Firebase Authentication) का उपयोग करता है। आपका Google ईमेल और वैकल्पिक मोबाइल नंबर पब्लिक डायरेक्टरी से अलग, केवल आपके लिए सुरक्षित (owner-only) प्राइवेट प्रोफ़ाइल में स्टोर किए जाते हैं। अन्य यूज़र आपका निजी ईमेल नहीं देख सकते। आप अपनी Profile सेटिंग्स से नियंत्रित कर सकते हैं कि आपका मोबाइल नंबर ग्रुप सदस्यों को दिखे या छुपा रहे।"
        ),
        PrivacyPolicySection(
            number = 2,
            icon = Icons.Default.Info,
            titleEn = "2. Personal Information Collection & Usage",
            titleHi = "2. व्यक्तिगत जानकारी का संग्रह और उपयोग",
            bodyEn = "We collect only the minimum information needed to provide ChatMI's social messaging features:\n• Account details: Google User ID, display name, email address, and optional profile photo.\n• Optional contact details: Country dial code, phone number, and bio ('About') that you choose to enter.\n• App activity: Group memberships, messages, announcements, read receipts, notification preferences, wallpaper preferences, and installed app version.\n\nWe use this data strictly to deliver group and direct messaging, send notifications you opt into, prevent spam or abuse, support admin moderation, and keep the app reliable.",
            bodyHi = "हम केवल उतनी ही न्यूनतम जानकारी एकत्र करते हैं जो ChatMI की सोशल मैसेजिंग सेवा चलाने के लिए आवश्यक है:\n• अकाउंट विवरण: Google User ID, डिस्प्ले नाम, ईमेल और वैकल्पिक प्रोफ़ाइल फोटो।\n• वैकल्पिक संपर्क विवरण: देश कोड, मोबाइल नंबर और बायो ('About') जो आप स्वयं दर्ज करते हैं।\n• ऐप गतिविधि: ग्रुप सदस्यता, मैसेज, घोषणाएं, रीड-रिसीप्ट, नोटिफिकेशन/वॉलपेपर सेटिंग्स और ऐप वर्ज़न।\n\nइस डेटा का उपयोग केवल चैटिंग, ग्रुप प्रबंधन, नोटिफिकेशन, सुरक्षा मॉडरेशन और ऐप को बेहतर चलाने के लिए किया जाता है।"
        ),
        PrivacyPolicySection(
            number = 3,
            icon = Icons.Default.Forum,
            titleEn = "3. Chat Messages, Photos, Videos & Document Privacy",
            titleHi = "3. चैट मैसेज, फोटो, वीडियो और डॉक्यूमेंट की गोपनीयता",
            bodyEn = "Groups in ChatMI are private and invite-only. Your text messages, announcements, photos, videos, audio clips, and shared documents are accessible only to active members of that specific group (and to platform administrators solely when a message is reported for safety review).\n\nImportant transparency note: ChatMI does NOT currently use end-to-end encryption (E2EE). Messages and attachments are protected in transit over HTTPS/TLS and stored securely in Google Cloud Firestore with strict access rules, rather than end-to-end device-only keys.\n\nIf you optionally enable Google Drive Backup in Settings, your posts are exported directly to your own personal Gmail Google Drive folder ('Chatmi Posts Backup'). Only posts you explicitly select for deletion are removed.",
            bodyHi = "ChatMI के ग्रुप प्राइवेट और इनवाइट-आधारित होते हैं। आपके टेक्स्ट मैसेज, फोटो, वीडियो, ऑडियो और डॉक्यूमेंट केवल उसी ग्रुप के सक्रिय सदस्यों को दिखाई देते हैं (तथा रिपोर्ट किए जाने पर सुरक्षा जांच के लिए एडमिन देख सकते हैं)।\n\nस्पष्ट पारदर्शिता सूचना: ChatMI में वर्तमान में एंड-टू-एंड एन्क्रिप्शन (E2EE) लागू नहीं है। इसके बजाय आपके मैसेज और फ़ाइलें इंटरनेट पर HTTPS/TLS एन्क्रिप्शन और Google Cloud Firestore के सुरक्षित एक्सेस रूल्स द्वारा संरक्षित रहती हैं।\n\nयदि आप Settings में वैकल्पिक Google Drive बैकअप चालू करते हैं, तो आपकी पोस्ट सीधे आपके अपने Gmail के Google Drive फ़ोल्डर में सेव होती हैं।"
        ),
        PrivacyPolicySection(
            number = 4,
            icon = Icons.Default.Lock,
            titleEn = "4. Data Storage & Security",
            titleHi = "4. डेटा स्टोरेज और सुरक्षा",
            bodyEn = "Your account records, groups, and messages are stored on Google Cloud / Firebase Firestore infrastructure using TLS/HTTPS encryption in transit and Google-managed encryption at rest. Strict server-side Firestore Security Rules verify authentication and group membership on every read and write operation. Downloaded media previews and caches are kept inside ChatMI's app-private storage on your device and can be cleared anytime from Settings > Local Media Cache. While we apply strong technical safeguards, no internet service can guarantee 100% absolute security.",
            bodyHi = "आपका अकाउंट, ग्रुप और चैट डेटा Google Cloud / Firebase Firestore पर स्टोर होता है, जहाँ ट्रांसमिशन के दौरान HTTPS/TLS एन्क्रिप्शन और सर्वर पर एन्क्रिप्शन-एट-रेस्ट लागू रहता है। हर रीड/राइट अनुरोध पर सख्त सर्वर-साइड Firestore Security Rules यूज़र की पहचान और ग्रुप सदस्यता की जांच करते हैं। डिवाइस पर कैश्ड मीडिया को आप Settings > Local Media Cache से कभी भी साफ कर सकते हैं।"
        ),
        PrivacyPolicySection(
            number = 5,
            icon = Icons.Default.Mic,
            titleEn = "5. Microphone, Camera & Media Permissions",
            titleHi = "5. माइक्रोफ़ोन, कैमरा और मीडिया अनुमतियाँ",
            bodyEn = "ChatMI requests device permissions only when you actively use the corresponding feature:\n• Microphone (RECORD_AUDIO): Used strictly when you tap the voice-to-text microphone in chat or participate in an HD video/audio call. ChatMI never records audio in the background.\n• Camera (CAMERA): Used strictly when scanning a group QR invite code or when your camera is active during an HD video call.\n• Photos, Videos & Documents: ChatMI uses Android's zero-permission Photo Picker and Storage Access Framework (Document Picker). We do NOT request broad device storage permissions.\n• Contacts (Optional - READ_CONTACTS): Requested only after an explicit in-app disclosure. Contact names and phone numbers are read locally on your device to help you invite friends and are never uploaded to our servers.\n• Notifications (POST_NOTIFICATIONS): Used to deliver group messages, announcements, and alerts according to your quiet-hours preferences.",
            bodyHi = "ChatMI डिवाइस की अनुमतियाँ केवल तभी मांगता है जब आप संबंधित फ़ीचर का उपयोग करते हैं:\n• माइक्रोफ़ोन (RECORD_AUDIO): केवल चैट में बोलकर टाइप करने (Voice Typing) या HD वीडियो/ऑडियो कॉल के दौरान उपयोग होता है। बैकग्राउंड में कभी रिकॉर्डिंग नहीं होती।\n• कैमरा (CAMERA): केवल ग्रुप QR कोड स्कैन करने या HD वीडियो कॉल के दौरान उपयोग होता है।\n• फोटो, वीडियो और डॉक्यूमेंट: बिना ब्रॉड स्टोरेज परमिशन वाले Android Photo Picker और Document Picker का उपयोग किया जाता है।\n• कॉन्टैक्ट्स (वैकल्पिक - READ_CONTACTS): स्पष्ट पूर्व-सूचना के बाद ही लिया जाता है और केवल आपके डिवाइस पर दोस्तों को खोजने/इनवाइट करने के लिए उपयोग होता है — कॉन्टैक्ट्स कभी सर्वर पर अपलोड नहीं होते।\n• नोटिफिकेशन: आपकी पसंद के अनुसार मैसेज और ग्रुप अलर्ट दिखाने के लिए।"
        ),
        PrivacyPolicySection(
            number = 6,
            icon = Icons.Default.Share,
            titleEn = "6. Data Sharing with Third Parties",
            titleHi = "6. तीसरे पक्ष के साथ डेटा साझा करना",
            bodyEn = "We do NOT sell, rent, or trade your personal information, phone number, contacts, or chat content to advertisers, marketers, or data brokers.\n\nWe share technical data only in these limited cases:\n• Core cloud infrastructure: Google Firebase (Authentication and Cloud Firestore) processes data strictly to operate ChatMI.\n• User-authorized Google Drive Backup: If you explicitly connect Google Drive, backup files are uploaded directly to your own Drive account under Google's privacy terms.\n• Legal compliance & safety: We may disclose information when required by applicable Indian law (including the IT Act, 2000 and Digital Personal Data Protection Act, 2023), court order, or to protect users from severe harm or abuse.",
            bodyHi = "हम आपकी व्यक्तिगत जानकारी, मोबाइल नंबर, कॉन्टैक्ट्स या चैट सामग्री को किसी विज्ञापनदाता या डेटा ब्रोकर को कभी नहीं बेचते और न ही किराए पर देते हैं।\n\nसीमित तकनीकी परिस्थितियाँ जहाँ डेटा प्रोसेस होता है:\n• क्लाउड इंफ्रास्ट्रक्चर: Google Firebase (Authentication और Cloud Firestore) केवल ChatMI ऐप चलाने के लिए।\n• यूज़र द्वारा चुना गया Google Drive बैकअप: यदि आप स्वयं Drive कनेक्ट करते हैं, तो बैकअप सीधे आपके Drive में सेव होता है।\n• कानूनी बाध्यता और सुरक्षा: भारतीय कानून (IT Act 2000, DPDP Act 2023) या न्यायालय के आदेश पर अथवा गंभीर दुरुपयोग रोकने हेतु।"
        ),
        PrivacyPolicySection(
            number = 7,
            icon = Icons.Default.DeleteForever,
            titleEn = "7. Account Deletion & Data Deletion Process",
            titleHi = "7. अकाउंट और डेटा डिलीट करने की प्रक्रिया",
            bodyEn = "You have full control to delete your ChatMI account and associated personal data at any time:\n• In-App Instant Deletion: Open ChatMI → Profile tab → scroll down → tap 'Delete Account' and confirm. This deletes your private user profile (email, phone number, settings), public directory profile, notifications, and active group memberships.\n• Email Deletion Request: If you cannot access the app, email BIJNOR10@gmail.com from your registered Gmail address with the subject 'ChatMI Account Deletion Request'. Verified requests are completed within 7 business days.\n• Local Data & Drive Backups: Uninstalling ChatMI removes all local device cache. Any backups you saved to your own Google Drive remain under your control in Google Drive and can be deleted there anytime.",
            bodyHi = "आप किसी भी समय अपना ChatMI अकाउंट और व्यक्तिगत डेटा स्थायी रूप से डिलीट कर सकते हैं:\n• ऐप के भीतर तुरंत डिलीट करें: ChatMI खोलें → Profile टैब → नीचे 'Delete Account' पर टैप करें और पुष्टि करें। इससे आपकी निजी प्रोफ़ाइल (ईमेल, फोन नंबर, सेटिंग्स), पब्लिक प्रोफ़ाइल, नोटिफिकेशन और ग्रुप सदस्यता हट जाती है।\n• ईमेल द्वारा अनुरोध: यदि ऐप उपलब्ध न हो, तो अपने रजिस्टर्ड ईमेल से BIJNOR10@gmail.com पर 'ChatMI Account Deletion Request' लिखकर भेजें। सत्यापित अनुरोध 7 कार्यदिवसों में पूरे किए जाते हैं।\n• लोकल कैश व Drive बैकअप: ऐप अनइंस्टॉल करने से डिवाइस का कैश हट जाता है, और आपके Google Drive में सेव बैकअप आपके नियंत्रण में रहते हैं।"
        ),
        PrivacyPolicySection(
            number = 8,
            icon = Icons.Default.ChildCare,
            titleEn = "8. Children's Privacy",
            titleHi = "8. बच्चों की गोपनीयता (Children's Privacy)",
            bodyEn = "ChatMI is designed for users aged 13 years and older (or users who have verifiable parental or legal guardian consent where required by applicable law, including India's Digital Personal Data Protection Act, 2023). We do not knowingly collect personal information from children under 13. ChatMI enforces zero tolerance for child sexual abuse or exploitation (CSAE). If you are a parent or guardian and believe your child has created an account or shared personal information without consent, please email BIJNOR10@gmail.com immediately so we can promptly review and delete the account and data.",
            bodyHi = "ChatMI 13 वर्ष या उससे अधिक आयु के यूज़र्स के लिए बनाया गया है (या भारतीय DPDP अधिनियम 2023 के अनुसार माता-पिता/अभिभावक की सत्यापित सहमति के साथ)। हम जानबूझकर 13 वर्ष से कम आयु के बच्चों का व्यक्तिगत डेटा एकत्र नहीं करते। यदि किसी माता-पिता या अभिभावक को लगे कि उनके बच्चे ने बिना सहमति अकाउंट बना लिया है, तो कृपया तुरंत BIJNOR10@gmail.com पर संपर्क करें ताकि हम उस अकाउंट और डेटा को शीघ्र डिलीट कर सकें।"
        ),
        PrivacyPolicySection(
            number = 9,
            icon = Icons.Default.Email,
            titleEn = "9. Contact Information for Privacy Queries",
            titleHi = "9. गोपनीयता प्रश्नों के लिए संपर्क जानकारी",
            bodyEn = "If you have any questions, privacy requests, grievance reports, or data deletion inquiries regarding ChatMI, please contact our Privacy & Grievance Support:\n\n• Application Name: ChatMI (My Social Group)\n• Privacy Contact Email: BIJNOR10@gmail.com\n• Public Privacy Policy Path: /privacy-policy\n• Response Commitment: Within 7 business days\n\nWe may update this Privacy Policy periodically as features evolve. Material changes will be reflected with a new 'Last Updated' date on this page and in the app.",
            bodyHi = "यदि ChatMI की गोपनीयता नीति, डेटा सुरक्षा, शिकायत निवारण या डेटा हटाने के संबंध में आपका कोई प्रश्न है, तो कृपया हमसे संपर्क करें:\n\n• ऐप का नाम: ChatMI (My Social Group)\n• प्राइवेसी संपर्क ईमेल: BIJNOR10@gmail.com\n• पब्लिक वेब पेज: /privacy-policy\n• उत्तर देने की समय-सीमा: 7 कार्यदिवसों के भीतर\n\nसमय-समय पर फ़ीचर्स के अनुसार इस नीति में सुधार किया जा सकता है, जिसकी अपडेट तिथि इस पेज पर दिखाई जाएगी।"
        )
    )

    fun buildPlainTextSummary(isHindi: Boolean): String {
        return buildString {
            appendLine("$APP_BRAND — ${if (isHindi) "गोपनीयता नीति (Privacy Policy)" else "Privacy Policy"}")
            appendLine("Version $POLICY_VERSION • Last Updated: $LAST_UPDATED")
            appendLine("Contact: $CONTACT_EMAIL")
            appendLine()
            sections.forEach { sec ->
                appendLine(if (isHindi) sec.titleHi else sec.titleEn)
                appendLine(if (isHindi) sec.bodyHi else sec.bodyEn)
                appendLine()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivacyPolicyScreen(
    initialHindi: Boolean = false,
    onBack: () -> Unit,
    onShowFeedback: (String) -> Unit
) {
    val context = LocalContext.current
    var isHindi by remember(initialHindi) { mutableStateOf(initialHindi) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (isHindi) "ChatMI गोपनीयता नीति" else "ChatMI Privacy Policy",
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("privacy_policy_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(
                                ClipData.newPlainText(
                                    "ChatMI Privacy Policy",
                                    ChatmiPrivacyPolicyCatalog.buildPlainTextSummary(isHindi)
                                )
                            )
                            onShowFeedback(
                                if (isHindi) "गोपनीयता नीति कॉपी हो गई" else "Privacy Policy copied"
                            )
                        },
                        modifier = Modifier.testTag("privacy_policy_copy_all_button")
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = "Copy Privacy Policy")
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Professional Brand & Transparency Summary Banner
            item {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                    ),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth().testTag("privacy_policy_header_card")
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.primary,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.size(42.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.PrivacyTip,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isHindi) "ChatMI गोपनीयता नीति" else "ChatMI Privacy Policy",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = "Version ${ChatmiPrivacyPolicyCatalog.POLICY_VERSION} • Updated ${ChatmiPrivacyPolicyCatalog.LAST_UPDATED}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                )
                            }
                        }

                        Text(
                            text = if (isHindi) {
                                "हम आपकी प्राइवेसी का सम्मान करते हैं। नीचे स्पष्ट रूप से बताया गया है कि ChatMI कौन-सा डेटा उपयोग करता है, इसे कैसे सुरक्षित रखता है और आप अपना अकाउंट कभी भी कैसे डिलीट कर सकते हैं।"
                            } else {
                                "Your privacy matters at ChatMI. Below is a clear, honest explanation of what information ChatMI uses, how it is protected with HTTPS/TLS and Firestore security rules, and how you stay in full control of your data."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )

                        // Language Switcher inside Privacy Policy screen
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = !isHindi,
                                onClick = { isHindi = false },
                                label = { Text("English") },
                                modifier = Modifier.testTag("privacy_lang_en_chip")
                            )
                            FilterChip(
                                selected = isHindi,
                                onClick = { isHindi = true },
                                label = { Text("हिन्दी") },
                                modifier = Modifier.testTag("privacy_lang_hi_chip")
                            )
                        }
                    }
                }
            }

            // Key Highlights Strip
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(
                                imageVector = Icons.Default.VerifiedUser,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = if (isHindi) "मुख्य बिंदु एक नज़र में" else "Privacy at a Glance",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = if (isHindi) {
                                "• आपका डेटा कभी बेचा या विज्ञापनदाताओं को साझा नहीं किया जाता।\n• HTTPS/TLS और Firebase सुरक्षा रूल्स लागू हैं (एंड-टू-एंड एन्क्रिप्शन अभी लागू नहीं है)।\n• मीडिया के लिए शून्य-परमिशन Photo Picker; कॉन्टैक्ट्स केवल डिवाइस पर और वैकल्पिक।\n• Profile > Delete Account से कभी भी अकाउंट डिलीट करें।"
                            } else {
                                "• Never sold or shared with ad networks or data brokers.\n• Protected via HTTPS/TLS in transit & Firestore security rules at rest (not end-to-end encrypted).\n• Zero-permission Photo Picker for media; optional local-only Contacts access.\n• Delete your account & personal data anytime in Profile > Delete Account."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // All 9 Detailed Privacy Policy Sections
            itemsIndexed(ChatmiPrivacyPolicyCatalog.sections) { _, section ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(16.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("privacy_section_${section.number}")
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.size(34.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = section.icon,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Text(
                                text = if (isHindi) section.titleHi else section.titleEn,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Text(
                            text = if (isHindi) section.bodyHi else section.bodyEn,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Direct Contact Actions Card
            item {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
                    ),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = if (isHindi) "प्राइवेसी टीम से संपर्क करें" else "Contact Privacy Support",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Email: ${ChatmiPrivacyPolicyCatalog.CONTACT_EMAIL}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    val emailIntent = Intent(Intent.ACTION_SENDTO).apply {
                                        data = Uri.parse("mailto:${ChatmiPrivacyPolicyCatalog.CONTACT_EMAIL}")
                                        putExtra(Intent.EXTRA_SUBJECT, "ChatMI Privacy Query")
                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    }
                                    runCatching { context.startActivity(emailIntent) }
                                        .onFailure {
                                            onShowFeedback("Please email ${ChatmiPrivacyPolicyCatalog.CONTACT_EMAIL}")
                                        }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("privacy_email_support_button")
                            ) {
                                Icon(Icons.Default.Email, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (isHindi) "ईमेल भेजें" else "Email Support")
                            }
                            OutlinedButton(
                                onClick = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(
                                        ClipData.newPlainText(
                                            "ChatMI Privacy Contact",
                                            ChatmiPrivacyPolicyCatalog.CONTACT_EMAIL
                                        )
                                    )
                                    onShowFeedback(
                                        if (isHindi) "ईमेल कॉपी हो गया" else "Contact email copied"
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("privacy_copy_email_button")
                            ) {
                                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (isHindi) "ईमेल कॉपी करें" else "Copy Email")
                            }
                        }
                    }
                }
            }
        }
    }
}
