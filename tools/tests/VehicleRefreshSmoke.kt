package com.hqzl.car

import com.hqzl.car.VehicleRefresh.Section
import com.hqzl.car.VehicleRefresh.Status

fun main() {
    val scopeA = Any()
    val scopeB = Any()
    val refresh = VehicleRefresh()
    val payloads = mutableListOf<String>()
    fun complete(batch: VehicleRefresh.Batch, skip: Set<Section> = emptySet(), failed: Set<Section> = emptySet()) {
        for (section in Section.entries.filterNot { it in skip }) {
            check(refresh.finish(batch, section, section !in failed) { payloads += section.name })
        }
    }

    check(refresh.status == Status.IDLE)
    check(refresh.begin(null, false) == null)
    val first = checkNotNull(refresh.begin(scopeA, false))
    check(refresh.accepts(first) && refresh.status == Status.LOADING)
    check(refresh.begin(scopeA, false) == null)
    check(refresh.finish(first, Section.TRIPS, true) { payloads += "early-list" })
    check(refresh.status == Status.LOADING)
    check(!refresh.finish(first, Section.TRIPS, true) { error("Duplicate TRIPS applied") })
    complete(first, skip = setOf(Section.TRIPS))
    check(refresh.status == Status.CURRENT && refresh.accepts(first))
    check(payloads.size == Section.entries.size)
    check(refresh.begin(scopeA, false) == null)
    check(!refresh.timeout(first))

    val forced = checkNotNull(refresh.begin(scopeA, true))
    check(!refresh.accepts(first) && refresh.accepts(forced))
    check(!refresh.finish(first, Section.SNAPSHOT, true) { error("Stale callback applied") })
    check(!refresh.timeout(first) && refresh.status == Status.LOADING)
    check(refresh.finish(forced, Section.SNAPSHOT, true) { payloads += "fresh-snapshot" })
    complete(forced, skip = setOf(Section.SNAPSHOT), failed = setOf(Section.TRIPS))
    check(refresh.status == Status.PARTIAL && "fresh-snapshot" in payloads)
    check(refresh.begin(scopeA, false) == null)

    val failed = checkNotNull(refresh.begin(scopeA, true))
    complete(failed, failed = Section.entries.toSet())
    check(refresh.status == Status.FAILED)
    check(refresh.begin(scopeA, false) == null)

    val timed = checkNotNull(refresh.begin(scopeA, true))
    check(refresh.finish(timed, Section.LOCATION, true) { payloads += "retained-location" })
    check(refresh.timeout(timed))
    check(refresh.status == Status.PARTIAL && "retained-location" in payloads)
    check(!refresh.timeout(timed))
    check(!refresh.accepts(timed))
    check(!refresh.finish(timed, Section.PROFILE, true) { error("Post-timeout callback applied") })
    check(refresh.begin(scopeA, false) == null)

    val oldScope = checkNotNull(refresh.begin(scopeA, true))
    check(refresh.begin(null, false) == null)
    check(refresh.status == Status.IDLE && !refresh.accepts(oldScope))
    val newScope = checkNotNull(refresh.begin(scopeB, false))
    check(!refresh.finish(oldScope, Section.WEEK, false) { error("Previous session callback applied") })
    check(!refresh.timeout(oldScope) && refresh.status == Status.LOADING)
    complete(newScope)
    check(refresh.status == Status.CURRENT && refresh.accepts(newScope))

    val switched = checkNotNull(refresh.begin(scopeA, false))
    check(!refresh.accepts(newScope) && refresh.accepts(switched))
    check(refresh.timeout(switched) && refresh.status == Status.FAILED)
    val vinA = "SYNTHETIC00000001"
    val vinB = "SYNTHETIC00000002"
    val fence = VehicleSelectionFence(vinA)
    check(fence.matches(vinA) && !fence.matches(vinB))
    fence.published(vinB)
    check(fence.matches(vinB) && !fence.matches(vinA))
    check(chooseReadVehicle(null, vinA, vinB, null) == vinA)
    check(chooseReadVehicle(vinB, vinA, vinB, null) == vinB)
    check(chooseReadVehicle(vinB, vinA, null, vinB) == null)
    check(chooseReadVehicle(null, null, null, vinA) == vinA)
    println("PASS refresh coordination: scope, ordering, partial/failure, completion, timeout")
}
