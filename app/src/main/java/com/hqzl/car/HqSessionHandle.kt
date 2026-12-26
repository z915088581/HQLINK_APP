package com.hqzl.car

/** Pure holder for the native capability handle; delegates to HqGuard so Java and host tests share it. */
internal object HqSessionHandle {
    var active: Long
        get() = HqGuard.session()
        set(value) { HqGuard.setSession(value) }
}
