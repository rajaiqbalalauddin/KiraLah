package com.buyless.app.split

/**
 * Rules for the "how many people?" counter shown after a scan.
 *
 * Kept apart from the ViewModel and free of Android types so the naming and limits can be unit
 * tested without a device. The count always includes "Me".
 */
object PartySize {
    /** "Just me" is allowed: it is still useful to check a receipt you paid alone. */
    const val MIN = 1

    /** Enough for a big makan table; more than this is almost certainly a mis-tap. */
    const val MAX = 20

    /** A split nearly always has at least one other person, so start there. */
    const val DEFAULT = 2

    // "Person 2", "person 12" and so on. Matches what placeholderName() produces.
    private val PLACEHOLDER = Regex("""^person\s+(\d+)$""", RegexOption.IGNORE_CASE)

    /** Clamps a count from the buttons into the allowed range. */
    fun clamp(count: Int): Int = count.coerceIn(MIN, MAX)

    /**
     * Starting count after a scan. People carried over from the last bill are kept (the same friends
     * often eat together again), but a bill with only "Me" starts at DEFAULT.
     */
    fun initial(current: Int): Int = clamp(maxOf(current, DEFAULT))

    /** True for a name the counter made up, so the board can ask the user to rename it. */
    fun isPlaceholderName(name: String): Boolean = PLACEHOLDER.matches(name.trim())

    /**
     * The next free stand-in name. Numbering starts at 2 because "Me" is person 1, and gaps are
     * filled first so removing "Person 3" and adding again gives "Person 3", not "Person 5".
     */
    fun placeholderName(taken: Collection<String>): String {
        val used = taken.mapNotNull { PLACEHOLDER.matchEntire(it.trim())?.groupValues?.get(1)?.toIntOrNull() }.toSet()
        var n = 2
        while (n in used) n++
        return "Person $n"
    }
}
