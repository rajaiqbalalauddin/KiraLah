package com.buyless.app.recap

import com.buyless.app.util.Money
import org.json.JSONException
import org.json.JSONObject
import java.time.format.TextStyle
import java.util.Locale

/** What Gemini writes for the recap's "Gemini's take" slide. */
data class RecapAiNote(val headline: String, val body: String, val tip: String)

/**
 * Builds the Gemini request text for a recap and reads the answer back. Pure Kotlin (org.json is
 * available in unit tests), so what leaves the phone and how the answer is cleaned are both tested.
 *
 * Only totals go out: the period, money in and out, category totals, the change from last period,
 * the top merchant names and the busiest weekday. No transaction list, no app balances, no raw alerts.
 */
object RecapAiPrompt {

    /**
     * The facts block sent to Gemini. [label] turns a stored category key ("FOOD", "custom:3") into
     * the name the user sees, so custom categories read naturally in the summary.
     */
    fun facts(d: RecapData, label: (String) -> String): String = buildString {
        appendLine("Period: ${d.periodLabel} (${if (d.isYear) "a full year" else "one month"})")
        appendLine("Spent: ${Money.format(d.spentSen)} across ${d.payments} payments")
        appendLine("Money in: ${Money.format(d.inSen)}")
        appendLine("Daily average spend: ${Money.format(d.dailyAverageSen)}")
        if (!d.isYear) appendLine("No-spend days: ${d.noSpendDays}")
        d.changePercent?.let { appendLine("Change in spending vs previous ${if (d.isYear) "year" else "month"}: ${if (it > 0) "+" else ""}$it%") }
        if (d.categories.isNotEmpty()) {
            appendLine("Spending by category:")
            d.categories.take(MAX_CATEGORIES).forEach { (key, sen) ->
                val share = if (d.spentSen > 0) sen * 100 / d.spentSen else 0
                appendLine("- ${label(key)}: ${Money.format(sen)} ($share%)")
            }
        }
        if (d.topMerchants.isNotEmpty()) {
            appendLine("Most visited places:")
            d.topMerchants.take(MAX_MERCHANTS).forEach { appendLine("- ${it.name}: ${it.visits} visits, ${Money.format(it.spentSen)}") }
        }
        d.busiestDay?.let { appendLine("Busiest spending weekday: ${it.getDisplayName(TextStyle.FULL, Locale.ENGLISH)}") }
        appendLine("Fun label already shown to the user: ${d.personality.title}")
    }.trimEnd()

    fun prompt(facts: String): String = PROMPT_HEAD + "\n\n" + facts

    /**
     * Reads Gemini's JSON answer. Returns null when it is not usable, so the slide is skipped rather
     * than showing half an answer. Each field is trimmed to a length the slide can lay out.
     */
    fun parse(text: String): RecapAiNote? {
        val json = try {
            JSONObject(text.trim().removePrefix("```json").removePrefix("```").removeSuffix("```").trim())
        } catch (e: JSONException) {
            return null
        }
        val headline = clean(json.optString("headline"), MAX_HEADLINE)
        val body = clean(json.optString("summary"), MAX_BODY)
        val tip = clean(json.optString("tip"), MAX_TIP)
        if (headline.isEmpty() || body.isEmpty()) return null
        return RecapAiNote(headline, body, tip)
    }

    /** Collapses whitespace, strips stray markdown, and cuts at the last full word under [max]. */
    private fun clean(raw: String, max: Int): String {
        val s = raw.replace(Regex("[*_#`]"), "").replace(Regex("\\s+"), " ").trim()
        if (s.length <= max) return s
        val cut = s.take(max).substringBeforeLast(' ').trimEnd(',', ';', ':')
        return "$cut..."
    }

    private const val MAX_CATEGORIES = 6
    private const val MAX_MERCHANTS = 3
    const val MAX_HEADLINE = 48
    const val MAX_BODY = 320
    const val MAX_TIP = 140

    private val PROMPT_HEAD = """
        You write the "Gemini's take" card in KiraLah, a personal spending tracker used in Malaysia.
        Using only the facts below, write:
        - headline: 2 to 6 words that capture this period. Playful, not a pun overload.
        - summary: 2 or 3 short sentences about what stood out. Mention real numbers from the facts (RM amounts or percentages).
        - tip: one short, practical, specific idea for next time, based on the biggest category or habit.
        Tone: warm, casual Malaysian English, like a friend who is good with money. No lecturing, no guilt, no emojis.
        Never invent numbers, places or categories that are not in the facts. Amounts are in Malaysian ringgit (RM).
    """.trimIndent()

    /** JSON schema for the answer, so the reply is always three plain strings. */
    const val SCHEMA = """
        {
          "type": "object",
          "properties": {
            "headline": {"type": "string"},
            "summary": {"type": "string"},
            "tip": {"type": "string"}
          },
          "required": ["headline", "summary", "tip"]
        }
    """
}
