package com.buyless.app.ui.activity

import org.junit.Assert.assertEquals
import org.junit.Test

// Which categories the Spending chart stacks, and in what order.
class ChartStackKeysTest {

    @Test fun biggestFirstThenOtherLast() {
        val keys = chartStackKeys(mapOf("OTHER" to 9_000L, "FOOD" to 5_000L, "custom:2" to 7_000L))
        assertEquals(listOf("custom:2", "FOOD", "OTHER"), keys)
    }

    @Test fun beyondFiveFoldsIntoOther() {
        val totals = (1..7).associate { "custom:$it" to it * 100L }
        assertEquals(listOf("custom:7", "custom:6", "custom:5", "custom:4", "custom:3", "OTHER"), chartStackKeys(totals))
    }

    @Test fun noOtherWhenNotNeeded() {
        assertEquals(listOf("FOOD", "BILLS"), chartStackKeys(mapOf("FOOD" to 2L, "BILLS" to 1L)))
    }

    @Test fun emptyWhenNoSpending() {
        assertEquals(emptyList<String>(), chartStackKeys(emptyMap()))
    }
}
