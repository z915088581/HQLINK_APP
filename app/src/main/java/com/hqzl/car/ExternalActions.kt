package com.hqzl.car

import android.content.Context
import android.content.Intent
import android.net.Uri

internal fun dialPhone(ctx: Context, phoneIn: String) {
    val phone = phoneIn.filter { it.isDigit() || it == '+' || it == '-' }
    if (phone.isEmpty()) {
        HqControl.toast("暂无联系电话")
        return
    }
    try {
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone"))
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        ctx.startActivity(intent)
    } catch (_: Exception) {
        HqControl.toast("无法打开拨号")
    }
}

internal fun openDealerMap(ctx: Context, dealer: CloudDealer?) {
    val q = when {
        dealer != null && dealer.latitude != null && dealer.longitude != null ->
            "${dealer.latitude},${dealer.longitude}(${Uri.encode(dealer.name)})"
        dealer != null -> Uri.encode("${dealer.name} ${dealer.address}")
        else -> return
    }
    try {
        val uri = Uri.parse("geo:0,0?q=$q")
        val intent = Intent(Intent.ACTION_VIEW, uri)
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        ctx.startActivity(intent)
    } catch (_: Exception) {
        HqControl.toast("无法打开地图")
    }
}

internal fun callDealerService(ctx: Context) {
    val d = HqDealer.state.primary
    if (d == null || d.phone.isEmpty()) {
        HqControl.toast("附近门店电话同步中，请稍后")
        return
    }
    dialPhone(ctx, d.phone)
}