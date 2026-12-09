package com.example.data

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import android.util.Log
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class DeviceContact(
    val id: String,
    val name: String,
    val phoneNumber: String,
    val normalizedTail10: String
)

object DeviceContactsHelper {
    private const val TAG = "DeviceContactsHelper"

    fun hasContactsPermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun normalizePhoneTail10(raw: String): String {
        val digits = raw.filter { it.isDigit() }
        if (digits.length < 6) return ""
        return if (digits.length > 10) digits.takeLast(10) else digits
    }

    suspend fun loadPhoneContacts(context: Context): List<DeviceContact> = withContext(Dispatchers.IO) {
        if (!hasContactsPermission(context)) return@withContext emptyList()
        val results = LinkedHashMap<String, DeviceContact>()
        try {
            val projection = arrayOf(
                ContactsContract.CommonDataKinds.Phone._ID,
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                ContactsContract.CommonDataKinds.Phone.NUMBER
            )
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                projection,
                null,
                null,
                "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} ASC"
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone._ID)
                val nameIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                val numIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                while (cursor.moveToNext() && results.size < 1000) {
                    val rawNum = if (numIdx >= 0) cursor.getString(numIdx).orEmpty().trim() else ""
                    val tail10 = normalizePhoneTail10(rawNum)
                    if (tail10.isBlank()) continue
                    if (results.containsKey(tail10)) continue
                    val id = if (idIdx >= 0) cursor.getString(idIdx).orEmpty() else tail10
                    val name = if (nameIdx >= 0) cursor.getString(nameIdx).orEmpty().trim() else ""
                    results[tail10] = DeviceContact(
                        id = "${id}_$tail10",
                        name = name.ifBlank { rawNum },
                        phoneNumber = rawNum,
                        normalizedTail10 = tail10
                    )
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to read device contacts: ${e.message}")
        }
        results.values.toList()
    }

    /**
     * Resolves a single contact chosen via Android's zero-permission Phone Contact Picker.
     */
    suspend fun resolvePickedPhoneContact(context: Context, contactUri: Uri): DeviceContact? = withContext(Dispatchers.IO) {
        try {
            val projection = arrayOf(
                ContactsContract.CommonDataKinds.Phone._ID,
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                ContactsContract.CommonDataKinds.Phone.NUMBER
            )
            context.contentResolver.query(contactUri, projection, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone._ID)
                    val nameIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                    val numIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                    val rawNum = if (numIdx >= 0) cursor.getString(numIdx).orEmpty().trim() else ""
                    val name = if (nameIdx >= 0) cursor.getString(nameIdx).orEmpty().trim() else rawNum
                    val tail = normalizePhoneTail10(rawNum)
                    if (rawNum.isNotBlank()) {
                        return@withContext DeviceContact(
                            id = if (idIdx >= 0) cursor.getString(idIdx).orEmpty().ifBlank { tail } else tail,
                            name = name.ifBlank { rawNum },
                            phoneNumber = rawNum,
                            normalizedTail10 = tail
                        )
                    }
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to resolve picked contact: ${e.message}")
        }
        null
    }

    fun buildInviteMessage(
        inviterName: String,
        groupName: String? = null,
        inviteCode: String? = null
    ): String {
        val sender = inviterName.ifBlank { "Your friend" }
        return if (!groupName.isNullOrBlank() && !inviteCode.isNullOrBlank()) {
            "Namaste! $sender has invited you to join the private group \"$groupName\" on Chatmi.\n" +
                "Invite Code: $inviteCode\n" +
                "Join Link: https://chatmi.app/join/$inviteCode"
        } else {
            "Namaste! $sender invited you to chat and join groups on Chatmi (My Social Group). Install Chatmi and connect with us!"
        }
    }

    /**
     * Zero-permission SMS composer intent (does NOT require SEND_SMS permission).
     */
    fun sendSmsInvite(
        context: Context,
        phoneNumber: String,
        message: String,
        onError: (String) -> Unit
    ) {
        val dialable = phoneNumber.filter { it.isDigit() || it == '+' }
        if (dialable.count { it.isDigit() } < 4) {
            onError("Invalid phone number for SMS invite")
            return
        }
        try {
            val intent = Intent(Intent.ACTION_SENDTO).apply {
                data = Uri.parse("smsto:$dialable")
                putExtra("sms_body", message)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Exception) {
            shareInviteText(context, "Invite to Chatmi", message, onError)
        }
    }

    /**
     * Standard Android share sheet (works with WhatsApp, SMS, Telegram, Email, etc.).
     */
    fun shareInviteText(
        context: Context,
        title: String,
        message: String,
        onError: (String) -> Unit
    ) {
        try {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, title)
                putExtra(Intent.EXTRA_TEXT, message)
            }
            val chooser = Intent.createChooser(intent, title).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        } catch (_: Exception) {
            onError("Unable to open share options")
        }
    }
}
