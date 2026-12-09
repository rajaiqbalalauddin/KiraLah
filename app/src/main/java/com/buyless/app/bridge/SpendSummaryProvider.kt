package com.buyless.app.bridge

import android.content.ContentProvider
import android.content.ContentValues
import android.content.UriMatcher
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import com.buyless.app.BuylessApp
import com.buyless.app.data.model.CategoryKeys
import com.buyless.app.limits.LimitChecker
import com.buyless.app.limits.LimitPeriods
import com.buyless.app.util.Dates
import com.buyless.app.util.MonthStart
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import java.time.DayOfWeek
import java.time.LocalDate

/**
 * Read-only window into KiraLah's spending for BuatLah. Think of it as a small local API: BuatLah asks
 * "how much went on food today" and gets totals back, never the payments themselves. Merchant names,
 * notification text and balances are not reachable through here by design.
 *
 * Locked by the signature permission in the manifest, so only apps signed with the same key can call it.
 * Every write method throws: the bridge is one-way, KiraLah to BuatLah.
 */
class SpendSummaryProvider : ContentProvider() {

    private val matcher = UriMatcher(UriMatcher.NO_MATCH).apply {
        addURI(BridgeContract.AUTHORITY, BridgeContract.PATH_DAILY, DAILY)
        addURI(BridgeContract.AUTHORITY, BridgeContract.PATH_LIMITS, LIMITS)
        addURI(BridgeContract.AUTHORITY, BridgeContract.PATH_CATEGORIES, CATEGORIES)
        addURI(BridgeContract.AUTHORITY, BridgeContract.PATH_META, META)
    }

    // Providers are created before Application.onCreate, so nothing is touched here. The container is
    // fetched per query, after BuylessApp has finished starting (see BuylessApp.awaitReady).
    override fun onCreate(): Boolean = true

    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, selectionArgs: Array<out String>?, sortOrder: String?): Cursor {
        val match = matcher.match(uri)
        require(match != UriMatcher.NO_MATCH) { "Unknown path: $uri" }
        val app = context!!.applicationContext as BuylessApp
        check(app.awaitReady()) { "KiraLah is still starting" }
        val container = app.container
        val zone = Dates.zone
        // Binder threads may block, and every call is a single small aggregate, so runBlocking is fine here.
        return runBlocking {
            when (match) {
                DAILY -> {
                    val range = BridgeQueries.parseRange(
                        uri.getQueryParameter(BridgeContract.PARAM_FROM),
                        uri.getQueryParameter(BridgeContract.PARAM_TO),
                        LocalDate.now(zone),
                        zone,
                    ) ?: throw IllegalArgumentException("Bad from/to range, use yyyy-MM-dd and at most ${BridgeContract.MAX_DAYS} days")
                    cursor(BridgeContract.DAILY_COLUMNS, container.database.transactionDao().spendByDayAndCategory(range.from, range.to)
                        .map { arrayOf(it.day, it.category, it.outSen, it.count) })
                }
                LIMITS -> {
                    val now = System.currentTimeMillis()
                    val startDay = MonthStart.value
                    val rows = container.limits.spendRows(LimitPeriods.earliestStart(now, zone, startDay))
                    val statuses = LimitChecker.statuses(container.limits.all(), rows, now, zone, startDay)
                    cursor(BridgeContract.LIMIT_COLUMNS, BridgeQueries.limitRows(statuses, zone))
                }
                CATEGORIES -> {
                    val custom = container.database.customCategoryDao().observeAll().first().map { CategoryKeys.custom(it.id) to it.name }
                    cursor(BridgeContract.CATEGORY_COLUMNS, BridgeQueries.categoryRows(custom))
                }
                else -> cursor(
                    BridgeContract.META_COLUMNS,
                    listOf(arrayOf(BridgeContract.API_VERSION, DayOfWeek.MONDAY.name, MonthStart.value, zone.id)),
                )
            }
        }
    }

    /** Builds the cursor in one place so every path returns rows the same way. */
    private fun cursor(columns: Array<String>, rows: List<Array<out Any?>>): Cursor =
        MatrixCursor(columns, rows.size).apply { rows.forEach { addRow(it) } }

    override fun getType(uri: Uri): String = "vnd.android.cursor.dir/vnd.${BridgeContract.AUTHORITY}"

    override fun insert(uri: Uri, values: ContentValues?): Uri = throw UnsupportedOperationException("Read-only")

    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int =
        throw UnsupportedOperationException("Read-only")

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int =
        throw UnsupportedOperationException("Read-only")

    private companion object {
        const val DAILY = 1
        const val LIMITS = 2
        const val CATEGORIES = 3
        const val META = 4
    }
}
