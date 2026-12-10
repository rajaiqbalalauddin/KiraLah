package com.buyless.app.data.repo

import android.content.Context
import com.buyless.app.parser.AlertFingerprint
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

/** One alert the user chose to always ignore. sample is the alert as it first arrived, shown in Settings. */
data class IgnoredAlert(val fingerprint: String, val packageName: String, val label: String, val sample: String, val addedAt: Long)

/**
 * Alerts the user said to always ignore. The listener checks [matches] for every parsed money alert,
 * so the set lives in memory and the check is one hash lookup.
 *
 * Stored as a small JSON list in its own prefs file instead of a Room table: it is a short list of
 * user choices, it must be ready before the listener's first alert, and it needs no database migration.
 */
class IgnoredAlertsRepository(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("ignored_alerts", Context.MODE_PRIVATE)

    private val _alerts = MutableStateFlow(load())
    val alerts: StateFlow<List<IgnoredAlert>> = _alerts.asStateFlow()

    @Volatile
    private var fingerprints: Set<String> = _alerts.value.mapTo(HashSet()) { it.fingerprint }

    /** True when this alert has the same shape as one the user ignored. Cheap: one hash lookup. */
    fun matches(packageName: String, text: String): Boolean =
        fingerprints.isNotEmpty() && AlertFingerprint.of(packageName, text) in fingerprints

    /** Remembers this alert's shape. Returns its fingerprint, so matching Quick check items can be cleared too. */
    @Synchronized
    fun add(packageName: String, label: String, text: String): String {
        val fp = AlertFingerprint.of(packageName, text)
        if (fp !in fingerprints) save(_alerts.value + IgnoredAlert(fp, packageName, label, text, System.currentTimeMillis()))
        return fp
    }

    /** Stops ignoring. Only future alerts are affected; nothing ignored earlier comes back. */
    @Synchronized
    fun remove(fingerprint: String) {
        save(_alerts.value.filterNot { it.fingerprint == fingerprint })
    }

    private fun save(list: List<IgnoredAlert>) {
        val arr = JSONArray()
        list.forEach {
            arr.put(
                JSONObject().put("fp", it.fingerprint).put("pkg", it.packageName).put("label", it.label)
                    .put("sample", it.sample).put("at", it.addedAt),
            )
        }
        prefs.edit().putString(KEY, arr.toString()).apply()
        fingerprints = list.mapTo(HashSet()) { it.fingerprint }
        _alerts.value = list
    }

    private fun load(): List<IgnoredAlert> {
        val raw = prefs.getString(KEY, null) ?: return emptyList()
        val arr = runCatching { JSONArray(raw) }.getOrNull() ?: return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            IgnoredAlert(o.optString("fp"), o.optString("pkg"), o.optString("label"), o.optString("sample"), o.optLong("at"))
                .takeIf { it.fingerprint.isNotEmpty() }
        }
    }

    private companion object {
        const val KEY = "alerts"
    }
}
