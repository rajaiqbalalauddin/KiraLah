package com.buyless.app.parser

/**
 * Turns an alert into a key that stays the same when only its numbers change, so "Always ignore"
 * covers the next "Reload RM20 successful" as well as the RM50 one the user tapped on.
 *
 * Pure Kotlin so it is unit tested. Numbers (amounts, dates, times, reference and account numbers)
 * become "#"; case and spacing are evened out. Words, including merchant names, are kept, so ignoring
 * "You paid RM# to Netflix" never hides a payment to anyone else.
 */
object AlertFingerprint {
    // "1,284.60", "12:30", "09/12/2026" and "1234" all collapse to one "#".
    private val numberRun = Regex("""\d+(?:[.,:/\-]\d+)*""")
    private val spaces = Regex("""\s+""")

    fun of(packageName: String, text: String): String {
        val masked = numberRun.replace(text.lowercase(), "#")
        return packageName + "|" + spaces.replace(masked, " ").trim()
    }
}
