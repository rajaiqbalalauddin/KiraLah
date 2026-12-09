package com.buyless.app.bridge

import android.content.Context
import android.content.Intent
import androidx.room.InvalidationTracker
import com.buyless.app.data.db.BuylessDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.launch

/**
 * Tells BuatLah "spending changed, read again" so its money habits update without polling.
 *
 * Why it watches the database instead of hooking each save: payments are added, edited, deleted,
 * restored by Undo and paired as transfers in many places. Room's invalidation tracker sees all of them,
 * so nothing can be missed. Changes are debounced so a burst (a transfer and its stand-in) sends one
 * broadcast, not three.
 *
 * The broadcast carries no amounts. It is addressed to BuatLah's package only, and BuatLah must hold
 * the signature permission to receive it, so no other app can listen in.
 */
class SpendBroadcaster(private val context: Context, private val database: BuylessDatabase, private val scope: CoroutineScope) {

    private val changes = MutableSharedFlow<Unit>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)

    private val observer = object : InvalidationTracker.Observer(arrayOf("transactions", "spending_limits")) {
        override fun onInvalidated(tables: Set<String>) {
            changes.tryEmit(Unit)
        }
    }

    @OptIn(FlowPreview::class)
    fun start() {
        database.invalidationTracker.addObserver(observer)
        scope.launch {
            changes.debounce(DEBOUNCE_MS).collect { send() }
        }
    }

    private fun send() {
        val intent = Intent(BridgeContract.ACTION_SPEND_CHANGED)
            .setPackage(BridgeContract.BUATLAH_PACKAGE)
            .putExtra(BridgeContract.EXTRA_CHANGED_AT, System.currentTimeMillis())
        // Sending to a package that is not installed is a no-op, so no install check is needed.
        context.sendBroadcast(intent, BridgeContract.PERMISSION)
    }

    private companion object {
        const val DEBOUNCE_MS = 1_500L
    }
}
