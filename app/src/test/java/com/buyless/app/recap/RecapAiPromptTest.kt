package com.buyless.app.recap

import com.buyless.app.data.model.Category
import com.buyless.app.data.model.Direction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

// Checks what the Gemini recap sends out and how its answer is cleaned before it reaches a slide.
class RecapAiPromptTest {

    private val zone = ZoneId.of("Asia/Kuala_Lumpur")

    private fun tx(sen: Long, merchant: String, cat: String, day: Int, dir: Direction = Direction.OUT) =
        RecapTx(sen, dir, merchant, cat, "MAE", LocalDateTime.of(2026, 9, day, 12, 0).atZone(zone).toInstant().toEpochMilli())

    private val recap = RecapBuilder.build(
        listOf(
            tx(1250, "Kedai Kopi Ali", Category.FOOD.name, 1),
            tx(1300, "Kedai Kopi Ali", Category.FOOD.name, 8),
            tx(5000, "Gym", "custom:3", 10),
            tx(240000, "Salary", Category.INCOME.name, 25, Direction.IN),
        ),
        "September 2026", isYear = false,
        periodStart = LocalDate.of(2026, 9, 1), periodEnd = LocalDate.of(2026, 9, 30),
        previousSpentSen = 10000, zone = zone, today = LocalDate.of(2026, 10, 5),
    )

    private val facts = RecapAiPrompt.facts(recap) { if (it == "custom:3") "Fitness" else it.lowercase() }

    @Test fun factsCarryTotalsAndCustomCategoryNames() {
        assertTrue(facts.contains("Spent: RM 75.50 across 3 payments"))
        assertTrue(facts.contains("- Fitness: RM 50.00 (66%)"))
        assertTrue(facts.contains("- food: RM 25.50 (33%)"))
        assertTrue(facts.contains("Change in spending vs previous month: -24%"))
        assertTrue(facts.contains("Kedai Kopi Ali: 2 visits"))
    }

    @Test fun factsLeaveOutRawKeysAndIncomeRows() {
        assertFalse(facts.contains("custom:3"))
        assertFalse(facts.contains("Salary"))
    }

    @Test fun parsesAnswer() {
        val note = RecapAiPrompt.parse("""{"headline":"Kopi month","summary":"You spent RM 75.50.","tip":"Try a home brew."}""")
        assertEquals(RecapAiNote("Kopi month", "You spent RM 75.50.", "Try a home brew."), note)
    }

    @Test fun stripsCodeFenceAndMarkdown() {
        val note = RecapAiPrompt.parse("```json\n{\"headline\":\"**Kopi** month\",\"summary\":\"Nice  \\n work.\",\"tip\":\"\"}\n```")
        assertNotNull(note)
        assertEquals("Kopi month", note!!.headline)
        assertEquals("Nice work.", note.body)
        assertEquals("", note.tip)
    }

    @Test fun rejectsBrokenOrEmptyAnswers() {
        assertNull(RecapAiPrompt.parse("not json"))
        assertNull(RecapAiPrompt.parse("""{"headline":"","summary":"x","tip":"y"}"""))
        assertNull(RecapAiPrompt.parse("""{"headline":"x","tip":"y"}"""))
    }

    @Test fun cutsLongTextAtAWord() {
        val long = "word ".repeat(200)
        val note = RecapAiPrompt.parse("""{"headline":"h","summary":"$long","tip":"t"}""")!!
        assertTrue(note.body.length <= RecapAiPrompt.MAX_BODY + 3)
        assertTrue(note.body.endsWith("word..."))
    }
}
