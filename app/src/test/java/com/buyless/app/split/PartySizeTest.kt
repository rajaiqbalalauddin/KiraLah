package com.buyless.app.split

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// Counter limits and stand-in names for the bill split people counter.
class PartySizeTest {

    @Test fun clampsToRange() {
        assertEquals(PartySize.MIN, PartySize.clamp(0))
        assertEquals(PartySize.MIN, PartySize.clamp(-3))
        assertEquals(5, PartySize.clamp(5))
        assertEquals(PartySize.MAX, PartySize.clamp(99))
    }

    @Test fun startsAtTwoButKeepsBiggerTables() {
        assertEquals(2, PartySize.initial(1))
        assertEquals(2, PartySize.initial(2))
        assertEquals(6, PartySize.initial(6))
        assertEquals(PartySize.MAX, PartySize.initial(40))
    }

    @Test fun firstPlaceholderIsPersonTwo() {
        assertEquals("Person 2", PartySize.placeholderName(listOf("Me")))
    }

    @Test fun placeholderFillsGaps() {
        assertEquals("Person 3", PartySize.placeholderName(listOf("Me", "Person 2", "Person 4")))
        assertEquals("Person 5", PartySize.placeholderName(listOf("Me", "Person 2", "Person 3", "person 4")))
    }

    @Test fun realNamesDoNotBlockNumbers() {
        assertEquals("Person 2", PartySize.placeholderName(listOf("Me", "Aiman", "Personal Chef")))
    }

    @Test fun recognisesPlaceholders() {
        assertTrue(PartySize.isPlaceholderName("Person 2"))
        assertTrue(PartySize.isPlaceholderName(" person 11 "))
        assertFalse(PartySize.isPlaceholderName("Person"))
        assertFalse(PartySize.isPlaceholderName("Personal 2"))
        assertFalse(PartySize.isPlaceholderName("Aiman"))
    }
}
