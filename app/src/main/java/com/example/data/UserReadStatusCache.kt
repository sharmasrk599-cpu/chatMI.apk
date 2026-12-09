package com.example.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Lightweight per-user local cache of opened/read group message IDs with live reactive updates.
 * Strictly isolated by authenticated userId + groupId so switching accounts
 * never leaks another user's read status. Works alongside Firestore receipts
 * for instant Home & Group tab synchronization without manual refresh.
 */
object UserReadStatusCache {

    private const val MAX_CACHED_IDS_PER_GROUP = 500

    // Live in-memory snapshot keyed by "$userId|$groupId" so Home Page unread counts update immediately
    private val _liveReadIds = MutableStateFlow<Map<String, Set<String>>>(emptyMap())
    val liveReadIds: StateFlow<Map<String, Set<String>>> = _liveReadIds.asStateFlow()

    fun compositeKey(userId: String, groupId: String): String = "$userId|$groupId"

    private fun prefsName(userId: String): String {
        val safeUid = userId.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(64)
        return "chatmi_read_cache_$safeUid"
    }

    private fun groupKey(groupId: String): String = "read_ids_$groupId"

    fun loadReadMessageIds(context: Context, userId: String, groupId: String): Set<String> {
        if (userId.isBlank() || groupId.isBlank()) return emptySet()
        val prefs = context.getSharedPreferences(prefsName(userId), Context.MODE_PRIVATE)
        val raw = prefs.getString(groupKey(groupId), "").orEmpty()
        val loaded = if (raw.isBlank()) emptySet() else raw.split(",").filter { it.isNotBlank() }.toSet()
        if (loaded.isNotEmpty()) {
            val key = compositeKey(userId, groupId)
            _liveReadIds.update { current ->
                val existing = current[key].orEmpty()
                if (loaded.all { it in existing }) current else current + (key to (existing + loaded))
            }
        }
        return loaded
    }

    fun hydrateGroupsIntoMemory(context: Context, userId: String, groupIds: Collection<String>) {
        if (userId.isBlank() || groupIds.isEmpty()) return
        val prefs = context.getSharedPreferences(prefsName(userId), Context.MODE_PRIVATE)
        val updates = mutableMapOf<String, Set<String>>()
        for (groupId in groupIds) {
            if (groupId.isBlank()) continue
            val raw = prefs.getString(groupKey(groupId), "").orEmpty()
            if (raw.isNotBlank()) {
                val ids = raw.split(",").filter { it.isNotBlank() }.toSet()
                if (ids.isNotEmpty()) {
                    updates[compositeKey(userId, groupId)] = ids
                }
            }
        }
        if (updates.isNotEmpty()) {
            _liveReadIds.update { current ->
                val next = current.toMutableMap()
                updates.forEach { (k, v) ->
                    next[k] = next[k].orEmpty() + v
                }
                next
            }
        }
    }

    fun saveReadMessageIds(context: Context, userId: String, groupId: String, ids: Set<String>) {
        if (userId.isBlank() || groupId.isBlank()) return
        val prefs = context.getSharedPreferences(prefsName(userId), Context.MODE_PRIVATE)
        val trimmed = ids.filter { it.isNotBlank() }.takeLast(MAX_CACHED_IDS_PER_GROUP)
        prefs.edit().putString(groupKey(groupId), trimmed.joinToString(",")).apply()
        val key = compositeKey(userId, groupId)
        val trimmedSet = trimmed.toSet()
        _liveReadIds.update { current ->
            val merged = current[key].orEmpty() + trimmedSet
            if (merged == current[key]) current else current + (key to merged)
        }
    }

    fun addReadMessageIds(context: Context, userId: String, groupId: String, newIds: Collection<String>) {
        if (userId.isBlank() || groupId.isBlank() || newIds.isEmpty()) return
        val existing = loadReadMessageIds(context, userId, groupId)
        val merged = existing + newIds
        saveReadMessageIds(context, userId, groupId, merged)
    }
}
