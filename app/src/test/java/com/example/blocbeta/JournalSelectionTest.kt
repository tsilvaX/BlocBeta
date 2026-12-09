package com.example.blocbeta

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class JournalSelectionTest {
    private fun climb(id: Long, status: String, photo: String? = null) =
        Climb(id = id, name = "Climb $id", grade = 4, status = status, notes = "", photoName = photo)

    @Test
    fun activePhotoTakesPriorityOverNewerSend() {
        val recent = listOf(climb(3, "Completed", "recent.jpg"), climb(2, "In progress", "project.jpg"))
        assertEquals(2L, featuredClimb(recent)?.id)
    }

    @Test
    fun fallsBackToMostRecentPhotoWhenNoActivePhotoExists() {
        val recent = listOf(climb(4, "In progress"), climb(3, "Completed", "recent.jpg"), climb(1, "Gave up", "old.jpg"))
        assertEquals(3L, featuredClimb(recent)?.id)
    }

    @Test
    fun photoFreeJournalDoesNotInventAFeaturedClimb() {
        assertNull(featuredClimb(listOf(climb(1, "In progress"), climb(2, "Completed", ""))))
        assertNull(featuredClimb(emptyList()))
    }
}
