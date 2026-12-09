package com.example

import com.example.data.GoogleDriveBackupHelper
import com.example.data.GroupMessage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GoogleDriveBackupHelperTest {

    @Test
    fun buildPostsBackupDocument_includesOnlyActivePostsAndEmail() {
        val posts = listOf(
            GroupMessage(
                id = "m1",
                senderId = "u1",
                senderName = "Sushil",
                senderRole = "ADMIN",
                contentType = "TEXT",
                text = "Welcome to Chatmi India!",
                deleted = false
            ),
            GroupMessage(
                id = "m2",
                senderId = "u2",
                senderName = "Ravi",
                contentType = "TEXT",
                text = "Deleted message should be skipped",
                deleted = true
            ),
            GroupMessage(
                id = "m3",
                senderId = "u1",
                senderName = "Sushil",
                contentType = "DOCUMENT",
                text = "Notice attached",
                attachmentName = "Notice.pdf",
                attachmentSizeBytes = 2048L,
                deleted = false
            )
        )

        val doc = GoogleDriveBackupHelper.buildPostsBackupDocument(
            groupName = "Bijnor Community",
            userEmail = "BIJNOR10@gmail.com",
            posts = posts
        )

        assertTrue(doc.contains("BIJNOR10@gmail.com"))
        assertTrue(doc.contains("Bijnor Community"))
        assertTrue(doc.contains("Total Posts : 2"))
        assertTrue(doc.contains("Welcome to Chatmi India!"))
        assertTrue(doc.contains("Notice.pdf"))
        assertFalse(doc.contains("Deleted message should be skipped"))
    }

    @Test
    fun filterDeletableSelectedIds_strictlyAllowsOnlySelectedAuthorizedPosts() {
        val messages = listOf(
            GroupMessage(id = "p1", senderId = "me", text = "My post 1", deleted = false),
            GroupMessage(id = "p2", senderId = "me", text = "My post 2", deleted = false),
            GroupMessage(id = "p3", senderId = "other", text = "Other user post", deleted = false),
            GroupMessage(id = "p4", senderId = "me", text = "Already deleted", deleted = true)
        )

        // Regular member selects p1, p3, and p4 -> ONLY p1 is deletable; unselected p2 is never deleted
        val memberDeletable = GoogleDriveBackupHelper.filterDeletableSelectedIds(
            messages = messages,
            selectedIds = setOf("p1", "p3", "p4"),
            currentUserId = "me",
            canModerate = false
        )
        assertEquals(listOf("p1"), memberDeletable)

        // Moderator selects p1 and p3 -> ONLY p1 and p3 are deletable; unselected p2 stays untouched
        val modDeletable = GoogleDriveBackupHelper.filterDeletableSelectedIds(
            messages = messages,
            selectedIds = setOf("p1", "p3"),
            currentUserId = "me",
            canModerate = true
        )
        assertEquals(listOf("p1", "p3"), modDeletable)

        // Empty selection -> nothing can ever be deleted
        val emptyDeletable = GoogleDriveBackupHelper.filterDeletableSelectedIds(
            messages = messages,
            selectedIds = emptySet(),
            currentUserId = "me",
            canModerate = true
        )
        assertTrue(emptyDeletable.isEmpty())
    }
}
