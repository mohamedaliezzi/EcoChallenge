package com.ecochallenge.app.util

import com.ecochallenge.app.model.Challenge
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UiKitTest {
    @Test fun daysUntilCountsCalendarDays() {
        assertEquals(0, UiKit.daysUntil("2026-03-28", today = "2026-03-28"))
        assertEquals(2, UiKit.daysUntil("2026-03-30T10:00:00", today = "2026-03-28"))
        assertEquals(-1, UiKit.daysUntil("2025-12-31", today = "2026-01-01"))
        assertNull(UiKit.daysUntil("bientôt", today = "2026-01-01"))
        assertNull(UiKit.daysUntil(null))
    }

    @Test fun formatDateUsesFrenchOrder() {
        assertEquals("31/12/2026", UiKit.formatDate("2026-12-31T23:59:00"))
        assertEquals("", UiKit.formatDate(null))
    }

    @Test fun initialsUseFirstAndLastNames() {
        assertEquals("AM", UiKit.initials("  Amina  Ben Moussa "))
        assertEquals("L", UiKit.initials("Lina"))
        assertEquals("", UiKit.initials(" "))
    }

    @Test fun challengeIsOpenOnBothBoundaries() {
        val challenge = Challenge(id = 1, title = "Tri", startDate = "2026-01-01", endDate = "2026-01-31", status = "ACTIVE")
        assertTrue(challenge.isOpen("2026-01-01"))
        assertTrue(challenge.isOpen("2026-01-31"))
        assertFalse(challenge.isOpen("2026-02-01"))
        assertFalse(challenge.copy(status = "DRAFT").isOpen("2026-01-15"))
    }
}
