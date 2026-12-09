package com.buyless.app.bridge

// The public contract between KiraLah and BuatLah. BuatLah keeps an identical copy of these strings,
// so any change here is a breaking change for BuatLah: bump API_VERSION and keep old columns working.

/**
 * Names shared with BuatLah. Kept in one file so the provider, the broadcaster, the manifest and the
 * tests all read from a single source, and so it is obvious what another app depends on.
 */
object BridgeContract {
    /** Bumped only when a column is removed or changes meaning. New columns do not need a bump. */
    const val API_VERSION = 1

    /** Signature-level permission: only apps signed with the same key as KiraLah can hold it. */
    const val PERMISSION = "com.buyless.app.permission.READ_SPEND_SUMMARY"

    const val AUTHORITY = "com.buyless.app.spendsummary"

    /** The only app the change broadcast is addressed to. */
    const val BUATLAH_PACKAGE = "com.buatlah.app"

    /** Sent when payments or limits change. BuatLah then re-reads what it needs. */
    const val ACTION_SPEND_CHANGED = "com.buyless.app.action.SPEND_CHANGED"
    const val EXTRA_CHANGED_AT = "changed_at"

    // Paths under content://com.buyless.app.spendsummary/
    const val PATH_DAILY = "daily"
    const val PATH_LIMITS = "limits"
    const val PATH_CATEGORIES = "categories"
    const val PATH_META = "meta"

    // Query parameters for PATH_DAILY. Dates are local ISO dates, "2026-12-09"; "to" is inclusive.
    const val PARAM_FROM = "from"
    const val PARAM_TO = "to"

    /** Longest range one daily query may ask for. Stops a bad caller from making KiraLah scan years. */
    const val MAX_DAYS = 400

    val DAILY_COLUMNS = arrayOf("day", "category", "out_sen", "count")
    val LIMIT_COLUMNS = arrayOf("period", "category", "limit_sen", "spent_sen", "period_start", "period_end")
    val CATEGORY_COLUMNS = arrayOf("key", "label")
    val META_COLUMNS = arrayOf("api_version", "week_start", "month_start_day", "zone")
}
