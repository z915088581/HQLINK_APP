package com.hqzl.car

/** Main-thread reducer. Its opaque scope is never serialized and does not contain credentials. */
internal class VehicleRefresh {
    enum class Section { PROFILE, SNAPSHOT, LOCATION, STATS, HISTORY, WEEK, TRIPS }
    enum class Status { IDLE, LOADING, CURRENT, PARTIAL, FAILED }
    class Batch internal constructor()

    private var scope: Any? = null
    private var current: Batch? = null
    private val results = mutableMapOf<Section, Boolean>()
    private var expired = false
    var status = Status.IDLE
        private set

    fun begin(scope: Any?, force: Boolean): Batch? {
        if (scope == null) {
            this.scope = null
            current = null
            results.clear()
            expired = false
            status = Status.IDLE
            return null
        }
        if (this.scope == scope && !force && current != null) return null
        this.scope = scope
        results.clear()
        expired = false
        status = Status.LOADING
        return Batch().also { current = it }
    }

    fun accepts(batch: Batch): Boolean = current === batch && !expired
    fun finished(section: Section): Boolean = results.containsKey(section)

    fun finish(batch: Batch, section: Section, success: Boolean, apply: () -> Unit = {}): Boolean {
        if (!accepts(batch) || results.containsKey(section)) return false
        results[section] = success
        if (success) apply()
        settle()
        return true
    }

    fun timeout(batch: Batch): Boolean {
        if (!accepts(batch) || status != Status.LOADING) return false
        expired = true
        for (section in Section.entries) results.putIfAbsent(section, false)
        settle()
        return true
    }

    private fun settle() {
        if (results.size != Section.entries.size) return
        status = when (results.count { it.value }) {
            Section.entries.size -> Status.CURRENT
            0 -> Status.FAILED
            else -> Status.PARTIAL
        }
    }
}

/** Expected read-side selection. A change from another part of the app fences old callbacks. */
internal class VehicleSelectionFence(private var expected: String) {
    fun matches(value: String): Boolean = expected == value
    fun published(value: String) { expected = value }
}

internal fun chooseReadVehicle(
    requested: String?,
    profile: String?,
    lookup: String?,
    known: String?,
    lookupPreferred: Boolean = false,
): String? {
    // Preserve an explicit choice only if this session's responses confirm that VIN.
    if (requested != null) return requested.takeIf { it.length == 17 && (it == profile || it == lookup) }
    val candidate = lookup?.takeIf { it.length == 17 }
    if (lookupPreferred && candidate != null) return candidate
    return listOfNotNull(profile, candidate, known).firstOrNull { it.length == 17 }
}
