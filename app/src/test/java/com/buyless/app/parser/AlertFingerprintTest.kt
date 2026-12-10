package com.buyless.app.parser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

// "Always ignore" must catch the same alert with new numbers, and nothing else.
class AlertFingerprintTest {

    private val tng = "my.com.tngdigital.ewallet"

    @Test fun sameWordingDifferentNumbersMatch() {
        assertEquals(
            AlertFingerprint.of(tng, "Reload successful. RM50.00 has been added. Ref 123456 on 09/12/2026 10:15"),
            AlertFingerprint.of(tng, "Reload successful. RM1,250.00 has been added. Ref 998877 on 10/12/2026 21:03"),
        )
    }

    @Test fun caseAndSpacingDoNotMatter() {
        assertEquals(AlertFingerprint.of(tng, "Cashback  RM2 received"), AlertFingerprint.of(tng, "cashback rm5 Received "))
    }

    @Test fun differentMerchantDoesNotMatch() {
        assertNotEquals(AlertFingerprint.of(tng, "You paid RM15.90 to Netflix"), AlertFingerprint.of(tng, "You paid RM15.90 to Spotify"))
    }

    @Test fun differentAppDoesNotMatch() {
        assertNotEquals(AlertFingerprint.of(tng, "Payment RM5 successful"), AlertFingerprint.of("com.maybank2u.life", "Payment RM5 successful"))
    }
}
