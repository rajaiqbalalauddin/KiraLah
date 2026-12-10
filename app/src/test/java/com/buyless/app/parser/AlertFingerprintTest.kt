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

    @Test fun differentMonthAndAmPmMatch() {
        assertEquals(
            AlertFingerprint.of(tng, "Paid RM12.00 to Netflix on Mon, 09 Dec 2026 10:15 AM"),
            AlertFingerprint.of(tng, "Paid RM15.90 to Netflix on Fri, 5 Jan 2027 3:00 PM"),
        )
        assertEquals(
            AlertFingerprint.of(tng, "Bayaran RM5 pada 12 Ogos 2026"),
            AlertFingerprint.of(tng, "Bayaran RM8 pada 3 Dis 2026"),
        )
    }

    @Test fun wordsThatLookLikeMonthsStayWhenAlone() {
        assertNotEquals(AlertFingerprint.of(tng, "Paid RM5 to Mac Store"), AlertFingerprint.of(tng, "Paid RM5 to Apple Store"))
    }
}
