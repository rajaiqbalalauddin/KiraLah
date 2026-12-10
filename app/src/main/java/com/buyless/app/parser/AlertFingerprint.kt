package com.buyless.app.parser

/**
 * Turns an alert into a key that stays the same when only its numbers change, so "Always ignore"
 * covers the next "Reload RM20 successful" as well as the RM50 one the user tapped on.
 *
 * Pure Kotlin so it is unit tested. Numbers (amounts, dates, times, reference and account numbers)
 * become "#", along with month names, AM/PM and weekdays that sit next to them; case and spacing
 * are evened out. Words, including merchant names, are kept, so ignoring
 * "You paid RM# to Netflix" never hides a payment to anyone else.
 */
object AlertFingerprint {
    // "1,284.60", "12:30", "09/12/2026" and "1234" all collapse to one "#".
    private val numberRun = Regex("""\d+(?:[.,:/\-]\d+)*""")
    private val spaces = Regex("""\s+""")

    // Month names (English and Malay), only when they sit next to a masked number, so "09 Dec" and
    // "5 Jan" match while a merchant called "Mac" or a word like "may" is left alone.
    private const val MONTH = "jan(?:uary)?|feb(?:ruary)?|mar(?:ch)?|mac|apr(?:il)?|may|mei|june?|july?|jul|aug(?:ust)?|ogos?|sept?(?:ember)?|oct(?:ober)?|okt(?:ober)?|nov(?:ember)?|dec(?:ember)?|dis(?:ember)?"
    private val monthAfter = Regex("""#[\s\-/]?(?:$MONTH)\b""")
    private val monthBefore = Regex("""\b(?:$MONTH)[\s\-/]?#""")
    // "10:15 AM" vs "3:00 PM", and "Mon, 9 Dec" vs "Fri, 5 Jan".
    private val meridiem = Regex("""#\s?(?:am|pm|a\.m\.|p\.m\.)(?![a-z])""")
    private val weekday = Regex("""\b(?:mon|tue|tues|wed|thu|thur|thurs|fri|sat|sun)(?:day|nesday|rsday|urday)?,?\s?#""")

    fun of(packageName: String, text: String): String {
        var masked = numberRun.replace(text.lowercase(), "#")
        masked = monthAfter.replace(masked, "#")
        masked = monthBefore.replace(masked, "#")
        masked = numberRun.replace(masked, "#")
        masked = meridiem.replace(masked, "#")
        masked = weekday.replace(masked, "#")
        // Neighbouring masks ("# #" from "9 Dec 2026") collapse, so date layouts line up.
        masked = Regex("""#(?:[\s,/\-]*#)+""").replace(masked, "#")
        return packageName + "|" + spaces.replace(masked, " ").trim()
    }
}
